import { useCallback, useEffect, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import {
  AUDIT_WRITE_ROLES, advanceStage, createAudit, createFinding,
  downloadAuditBrief, downloadAuditReport, downloadFindingBrief,
  getAiReadiness, getAuditDetail, getAuditOverview, getFinding,
  getTraceability, listAudits, listFindings, listWorkpapers,
  openCapFinding, recordWorkpaperResult, updateAudit, updateFinding,
  verifyCloseFinding,
} from '../services/internalAuditApi';

/* Internal Audits & Assurance Management — Figma "Internal Audits Dark/Light". */
const TABS=['Audit Plan & Schedule','Findings & Non-Conformities (NCR)','Control Testing & Fieldwork','GRC Traceability & Audit Log'];
const STAGES=[['PLANNED','Planned'],['FIELDWORK','Fieldwork'],['DRAFT_REPORT','Draft report'],['MANAGEMENT_RESPONSE','Management response'],['CLOSED','Closed']];
const classClass=(c)=>c==='MAJOR_NCR'?'is-red':c==='MINOR_NCR'?'is-amber':'is-blue';
const statusClass=(s)=>s==='OPEN'?'is-red':s==='CAP_IN_PROGRESS'?'is-amber':s==='PENDING_VERIFICATION'?'is-blue':'is-green';
const resultClass=(r)=>r==='PASS'?'is-green':r==='FAIL'?'is-red':r==='PARTIAL'?'is-amber':'is-blue';

function Modal({title,subtitle,onClose,children,wide,header,className}){
  return(<div className="cmp-overlay" role="presentation" onClick={onClose}>
    <div className={`cmp-modal${wide?' cmp-modal--wide':''}${className?' '+className:''}`} role="dialog" aria-modal="true" aria-label={title} onClick={(e)=>e.stopPropagation()}>
      <button type="button" className="cmp-modal__x" aria-label="Close" onClick={onClose}>×</button>
      {header}<h2>{title}</h2>{subtitle&&<p className="cmp-modal__sub">{subtitle}</p>}{children}
    </div></div>);
}

export default function InternalAuditsPage(){
  const {hasRole}=useAuth(); const canWrite=hasRole(...AUDIT_WRITE_ROLES);
  const [tab,setTab]=useState(0); const [ov,setOv]=useState(null);
  const [audits,setAudits]=useState([]); const [findings,setFindings]=useState([]);
  const [workpapers,setWorkpapers]=useState([]); const [trace,setTrace]=useState(null);
  const [error,setError]=useState(''); const [notice,setNotice]=useState(''); const [busy,setBusy]=useState('');
  const [q,setQ]=useState(''); const [stage,setStage]=useState('ALL'); const [framework,setFramework]=useState('ALL');
  const [fq,setFq]=useState(''); const [fclass,setFclass]=useState('ALL'); const [fstatus,setFstatus]=useState('ALL');
  const [wpAudit,setWpAudit]=useState('ALL');
  const [scheduleOpen,setScheduleOpen]=useState(false);
  const [form,setForm]=useState({title:'',framework:'',stage:'',leadAuditor:'',targetDate:'',scope:''});
  const [readiness,setReadiness]=useState(null);
  const [detail,setDetail]=useState(null);
  const [finding,setFinding]=useState(null);
  const [fedit,setFedit]=useState({status:'',rootCause:'',auditorNotes:''});
  const [quickLog,setQuickLog]=useState(null);
  const [qform,setQform]=useState({title:'',classification:'',controlRef:'',targetAssetOrPolicy:''});

  const loadOv=useCallback(()=>getAuditOverview().then(setOv).catch(()=>{}),[]);
  const loadAudits=useCallback(()=>listAudits({q,stage,framework}).then(setAudits).catch(()=>setError('Could not load audits.')),[q,stage,framework]);
  const loadFindings=useCallback(()=>listFindings({q:fq,classification:fclass,status:fstatus}).then(setFindings).catch(()=>{}),[fq,fclass,fstatus]);
  const loadWp=useCallback(()=>listWorkpapers(wpAudit==='ALL'?undefined:wpAudit).then(setWorkpapers).catch(()=>{}),[wpAudit]);
  const loadTrace=useCallback(()=>getTraceability().then(setTrace).catch(()=>{}),[]);
  const loadAllAudits=useCallback(()=>listAudits({}).then(setAudits).catch(()=>{}),[]);
  useEffect(()=>{loadOv();loadTrace();},[loadOv,loadTrace]);
  useEffect(()=>{loadAudits();},[loadAudits]);
  useEffect(()=>{loadFindings();},[loadFindings]);
  useEffect(()=>{loadWp();},[loadWp]);
  const refresh=()=>{loadOv();loadAudits();loadFindings();loadWp();loadTrace();};

  async function act(key,fn,done){setBusy(key);setError('');setNotice('');
    try{const r=await fn();if(done)setNotice(done(r));refresh();return r;}
    catch(e){setError(e?.response?.data?.message||'Something went wrong. Please try again.');return null;}
    finally{setBusy('');}}

  async function openAudit(id){try{setDetail(await getAuditDetail(id));}catch{setError('Could not load audit details.');}}
  async function openFinding(id){try{const f=await getFinding(id);setFinding(f);
    setFedit({status:f.status||'',rootCause:f.rootCause||'',auditorNotes:f.auditorNotes||''});}
    catch{setError('Could not load finding details.');}}

  async function saveSchedule(e){e.preventDefault();
    const r=await act('sched',()=>createAudit({title:form.title.trim(),framework:form.framework,
      stage:form.stage||null,leadAuditor:form.leadAuditor.trim(),targetDate:form.targetDate,scope:form.scope.trim()}),
      (a)=>`Audit ${a.auditCode} scheduled.`);
    if(r){setScheduleOpen(false);setForm({title:'',framework:'',stage:'',leadAuditor:'',targetDate:'',scope:''});}}

  async function saveQuickLog(e){e.preventDefault();
    const r=await act('quick',()=>createFinding({auditId:quickLog.id,title:qform.title.trim(),
      classification:qform.classification,controlRef:qform.controlRef.trim(),
      targetAssetOrPolicy:qform.targetAssetOrPolicy.trim()||null}),
      (f)=>`Finding ${f.findingCode} logged.`);
    if(r){setQuickLog(null);setQform({title:'',classification:'',controlRef:'',targetAssetOrPolicy:''});
      if(detail)openAudit(detail.audit.id);}}

  const o=ov||{};
  const kpis=[
    ['Active & Planned Audits',`${o.activePlannedAudits??0}`,`${o.fieldworkCount??0} currently in Fieldwork`],
    ['Open Non-Conformities',`${o.openNonConformities??0}`,`${o.majorNcrOpen??0} Major | ${o.minorNcrOpen??0} Minor | ${o.ofiOpen??0} OFI`],
    ['Audit Readiness Score',`${o.auditReadinessScore??0}%`,'ISO 27001 & PCI-DSS v4.0'],
    ['Controls Tested (YTD)',`${o.controlsTestedCount??0} / ${o.totalWorkpapersCount??0}`,`${o.passRatePct??0}% pass rate`],
    ['Findings Linked to CAP',`${o.findingsLinkedToCap??0}`,`${o.pendingVerificationCount??0} pending verification`],
    ['Next Certification Audit',`${o.nextCertificationDays??0} d`,'ISO 27001 Stage 2 Surveillance'],
  ];

  return(<div className="cmp-page">
    <div className="cmp-head"><div>
      <h1>Internal Audits &amp; Assurance Management</h1>
      <p>Annual audit universe, ISO/IEC 27001:2022 &amp; PCI-DSS v4.0 internal audits, non-conformity (NCR) management, and CAP verification.</p>
    </div><div className="cmp-head__btns">
      <button type="button" className="cmp-btn" disabled={busy==='exp'} onClick={()=>act('exp',downloadAuditReport)}><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M12 16V5"/><path d="m7 9 5-5 5 5"/><path d="M4 16v3a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-3"/></svg> Export Audit Report</button>
      <button type="button" className="cmp-btn" disabled={busy==='ai'}
        onClick={async()=>{const r=await act('ai',getAiReadiness);if(r)setReadiness(r);}}><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="#22e2be" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="9"/><path d="M12 7l1.2 3.3L16.5 11l-3.3 1.2L12 15.5l-1.2-3.3L7.5 11l3.3-.7Z"/></svg> AI Audit Readiness</button>
      {canWrite&&<button type="button" className="cmp-btn cmp-btn--primary" onClick={()=>setScheduleOpen(true)}>+ Schedule New Audit</button>}
    </div></div>
    {notice&&<p className="cmp-notice" role="status">{notice}</p>}
    {error&&<p className="cmp-error" role="alert">{error}</p>}

    <section className="cmp-kpis aud-kpis" aria-label="Audit KPIs">
      {kpis.map(([label,value,caption])=>(
        <article key={label} className="cmp-card cmp-kpi"><span className="cmp-kpi__label">{label}</span>
        <strong>{value}</strong><span className="cmp-kpi__caption">{caption}</span></article>))}
    </section>

    <section className="cmp-panels aud-panels">
      <article className="cmp-card cmp-panel"><h2>Audit Lifecycle Pipeline</h2>
        {STAGES.map(([stage,label])=>{const s=(o.lifecyclePipeline||[]).find((x)=>x.stage===stage)||{stage,label,count:0,percentage:0};return(<div key={s.stage} className="aud-meter"><span>{s.label}</span><b>{s.count} ({s.percentage}%)</b>
          <span className="cmp-bar"><span className="cmp-bar__fill is-green" style={{width:`${s.percentage}%`}}/></span></div>);})}
        
      </article>
      <article className="cmp-card cmp-panel"><h2>Findings &amp; Non-Conformities (NCR)</h2>
        <div className="aud-ncr">
          <div className="aud-ncr__tile"><strong>{o.majorNcrOpen??0}</strong><span>Major NCR (Open)</span></div>
          <div className="aud-ncr__tile"><strong>{o.minorNcrOpen??0}</strong><span>Minor NCR (Open)</span></div>
          <div className="aud-ncr__tile"><strong>{o.ofiOpen??0}</strong><span>OFI (Open)</span></div>
          <div className="aud-ncr__tile"><strong>{o.closedVerifiedCount??0}</strong><span>Closed / Verified</span></div>
        </div>
        <div className="aud-meter"><span>ISO/IEC 27001:2022 Coverage</span><b>{o.isoCoveragePct??0}%</b>
          <span className="cmp-bar"><span className="cmp-bar__fill is-green" style={{width:`${o.isoCoveragePct??0}%`}}/></span></div>
        <div className="aud-meter"><span>PCI-DSS v4.0 Coverage</span><b>{o.pciCoveragePct??0}%</b>
          <span className="cmp-bar"><span className="cmp-bar__fill is-green" style={{width:`${o.pciCoveragePct??0}%`}}/></span></div>
      </article>
      <article className="cmp-card cmp-panel"><h2>Audit Watchlist &amp; AI Assurance Advisor</h2>
        <div className="cmp-alerts">{(o.watchlistAlerts||[]).map((a,i)=>(
          <button key={`${a.findingCode}-${i}`} type="button"
            className={`cmp-alert evd-alert ${a.severity==='CRITICAL'||a.severity==='HIGH'?'is-red':a.severity==='MEDIUM'?'is-amber':'is-blue'}`}
            onClick={()=>a.findingId&&openFinding(a.findingId)}>
            <strong>{a.title}</strong><span>{a.message}</span></button>))}
          {!o.watchlistAlerts?.length&&<p className="cmp-muted">No watchlist alerts yet.</p>}</div>
      </article>
    </section>

    <div className="cmp-tabs aud-tabs" role="tablist" aria-label="Audit sections">
      {TABS.map((t,i)=>(<button key={t} type="button" role="tab" aria-selected={tab===i} className={tab===i?'active':''} onClick={()=>setTab(i)}>
        {tab===i&&<span className="cmp-tabs__dot" aria-hidden="true"/>}{t}</button>))}
    </div>

    {tab===0&&(<section className="cmp-card cmp-tablecard">
      <div className="cmp-filters">
        <label className="cmp-search"><input type="search" value={q} placeholder="Search Audit ID, title, lead auditor," aria-label="Search audits" onChange={(e)=>setQ(e.target.value)}/></label>
        <select aria-label="Filter by stage" value={stage} onChange={(e)=>setStage(e.target.value)}>
          <option value="ALL">All Stage</option>{STAGES.map(([v,l])=><option key={v} value={v}>{l}</option>)}</select>
        <select aria-label="Filter by framework" value={framework} onChange={(e)=>setFramework(e.target.value)}>
          <option value="ALL">All Frameworks</option><option value="ISO_27001_2022">ISO 27001:2022</option>
          <option value="PCI_DSS_V4">PCI-DSS v4.0</option><option value="INTEGRATED">Integrated</option></select>
        <button type="button" className="cmp-reset" onClick={()=>{setQ('');setStage('ALL');setFramework('ALL');}}><svg viewBox="0 0 24 24" width="19" height="19" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M3.5 4.5h15l-5.7 6.8v5.2l-3.6 1.8v-7L3.5 4.5Z"/><circle cx="17.5" cy="17.5" r="4.2" fill="#081a2e"/><path d="m15.9 15.9 3.2 3.2m0-3.2-3.2 3.2"/></svg> Reset</button>
      </div>
      <div className="cmp-tablewrap"><table className="cmp-table ctl-table">
        <thead><tr><th>AUDIT ID &amp; TITLE</th><th>FRAMEWORK &amp; SCOPE</th><th>LEAD AUDITOR</th><th>STAGE</th><th>PROGRESS</th><th>FINDINGS SUMMARY</th><th>TARGET DATE</th><th>ACTION</th></tr></thead>
        <tbody>{audits.map((a)=>(<tr key={a.id}>
          <td><div className="cmp-mono">{a.auditCode}</div><div className="cmp-celltitle">{a.title}</div></td>
          <td><span className={`cmp-pill ${a.framework==='PCI_DSS_V4'?'is-amber':'is-green'}`}>{a.frameworkLabel}</span>
            <div className="cmp-muted">{a.scope}</div></td>
          <td>{a.leadAuditor}</td>
          <td><span className={`cmp-pill ${a.stage==='CLOSED'?'is-green':a.stage==='FIELDWORK'?'is-blue':'is-amber'}`}>{a.stageLabel}</span></td>
          <td><div>Done {a.progressPct}%</div><span className="cmp-bar aud-progress"><span className="cmp-bar__fill is-green" style={{width:`${a.progressPct}%`}}/></span></td>
          <td><span className="cmp-pills">
            {a.majorCount>0&&<span className="cmp-pill is-red">{a.majorCount} Maj</span>}
            {a.minorCount>0&&<span className="cmp-pill is-amber">{a.minorCount} Min</span>}
            {a.ofiCount>0&&<span className="cmp-pill is-blue">{a.ofiCount} OFI</span>}
            {!a.majorCount&&!a.minorCount&&!a.ofiCount&&<span className="cmp-pill is-green">✓ Clean</span>}</span></td>
          <td>{a.targetDate}</td>
          <td><button type="button" className="cmp-btn ctl-inspect" onClick={()=>openAudit(a.id)}>Inspect</button></td>
        </tr>))}
        {!audits.length&&<tr><td colSpan="8" className="cmp-empty">No audits yet.</td></tr>}</tbody>
      </table></div>
    </section>)}

    {tab===1&&(<section className="cmp-card cmp-tablecard aud-findings">
      <div className="cmp-cardhead--row aud-cardhead"><div className="cmp-cardhead"><h2>Audit Findings &amp; Non-Conformities (NCR) Register</h2>
      <p>Track Major NCRs, Minor NCRs, and Opportunities for Improvement (OFI) through CAP closure</p></div>
      <div className="cmp-filters aud-filters">
        <label className="cmp-search"><input type="search" value={fq} placeholder="Search FND ID, Audit, Control, Asset..." aria-label="Search findings" onChange={(e)=>setFq(e.target.value)}/></label>
        <select aria-label="Filter by classification" value={fclass} onChange={(e)=>setFclass(e.target.value)}>
          <option value="ALL">All Classification</option><option value="MAJOR_NCR">Major NCR</option>
          <option value="MINOR_NCR">Minor NCR</option><option value="OFI">OFI</option></select>
        <select aria-label="Filter by status" value={fstatus} onChange={(e)=>setFstatus(e.target.value)}>
          <option value="ALL">All Status</option><option value="OPEN">Open</option><option value="CAP_IN_PROGRESS">CAP In Progress</option>
          <option value="PENDING_VERIFICATION">Pending Verification</option><option value="CLOSED">Closed</option></select>
      </div></div>
      <div className="cmp-tablewrap"><table className="cmp-table ctl-table">
        <thead><tr><th>FINDING ID &amp; TITLE</th><th>CLASSIFICATION</th><th>AUDIT &amp; CONTROL</th><th>TARGET ASSET / POLICY</th><th>LINKED RISK &amp; CAP</th><th>STATUS</th><th>ACTIONS</th></tr></thead>
        <tbody>{findings.map((f)=>(<tr key={f.id}>
          <td><div className="cmp-mono">{f.findingCode}</div><div className="cmp-celltitle">{f.title}</div></td>
          <td><span className={`cmp-pill ${classClass(f.classification)}`}>{f.classificationLabel}</span></td>
          <td><div>{f.auditCode}</div><div className="cmp-muted">{f.controlRef}</div></td>
          <td>{f.targetAssetOrPolicy||'—'}</td>
          <td><span className="cmp-pills">
            {f.linkedRiskCode&&<span className="cmp-pill is-red">{f.linkedRiskCode}</span>}
            {f.linkedCapCode&&<span className="cmp-pill is-blue">{f.linkedCapCode}</span>}
            {!f.linkedRiskCode&&!f.linkedCapCode&&<span className="cmp-muted">None</span>}</span></td>
          <td><span className={`cmp-pill ${statusClass(f.status)}`}>{f.statusLabel}</span></td>
          <td><span className="aud-actions">
            {canWrite&&f.status==='OPEN'&&!f.linkedCapCode&&<button type="button" className="cmp-btn ctl-inspect" disabled={busy===`cap-${f.id}`}
              onClick={()=>act(`cap-${f.id}`,()=>openCapFinding(f.id),(r)=>`CAP task ${r.linkedCapCode||''} opened.`)}>Open CAP</button>}
            {canWrite&&f.status==='PENDING_VERIFICATION'&&<button type="button" className="cmp-btn cmp-btn--primary" disabled={busy===`vc-${f.id}`}
              onClick={()=>act(`vc-${f.id}`,()=>verifyCloseFinding(f.id),()=>`${f.findingCode} verified and closed.`)}>Verify &amp; Close</button>}
            <button type="button" className="cmp-btn ctl-inspect" onClick={()=>openFinding(f.id)}>Inspect</button></span></td>
        </tr>))}
        {!findings.length&&<tr><td colSpan="7" className="cmp-empty">No findings yet.</td></tr>}</tbody>
      </table></div>
    </section>)}

    {tab===2&&(<section className="cmp-card cmp-tablecard aud-testing">
      <div className="cmp-cardhead--row aud-cardhead"><div className="cmp-cardhead">
        <h2>Control Testing &amp; Fieldwork Workpapers</h2>
        <p>Execute live control sampling tests — clicking &apos;Fail (Log NCR)&apos; automatically creates a finding in the NCR Register.</p></div>
        <select aria-label="Filter by audit" value={wpAudit} onChange={(e)=>setWpAudit(e.target.value)}>
          <option value="ALL">All Active Audits</option>
          {audits.map((a)=><option key={a.id} value={a.id}>{a.auditCode}</option>)}</select></div>
      <div className="cmp-tablewrap"><table className="cmp-table ctl-table">
        <thead><tr><th>CONTROL ID &amp; TITLE</th><th>LINKED AUDIT</th><th>EVIDENCE ARTIFACT</th><th>SAMPLING METHOD</th><th>TEST RESULT</th><th>LIVE FIELDWORK ACTION</th></tr></thead>
        <tbody>{workpapers.map((w)=>(<tr key={w.id}>
          <td><span className={`cmp-pill ${w.controlCode?.startsWith('PCI')?'is-amber':'is-green'}`}>{w.controlCode}</span><div className="cmp-celltitle aud-wptitle">{w.controlTitle}</div></td>
          <td className="cmp-mono aud-teal">{w.auditCode}</td>
          <td>{w.evidenceCode?<span className="cmp-pill is-blue">▤ {w.evidenceCode}</span>:'—'}</td><td>{w.samplingMethod}</td>
          <td><span className={`cmp-pill ${resultClass(w.testResult)}`}>• {w.testResultLabel}</span></td>
          <td>{canWrite&&<span className="aud-actions">
            <button type="button" className="cmp-btn aud-passbtn" disabled={busy===`wp-${w.id}`}
              onClick={()=>act(`wp-${w.id}`,()=>recordWorkpaperResult(w.id,{result:'PASS'}),()=>`${w.controlCode} marked Pass.`)}>Pass</button>
            <button type="button" className="cmp-btn aud-failbtn" disabled={busy===`wp-${w.id}`}
              onClick={()=>act(`wp-${w.id}`,()=>recordWorkpaperResult(w.id,{result:'FAIL'}),
                (r)=>r.autoCreatedFinding?`Fail recorded — finding ${r.autoCreatedFinding.findingCode} logged.`:'Fail recorded.')}>Fail (Log NCR)</button>
          </span>}</td>
        </tr>))}
        {!workpapers.length&&<tr><td colSpan="6" className="cmp-empty">No workpapers yet.</td></tr>}</tbody>
      </table></div>
    </section>)}

    {tab===3&&(<>
      <section className="cmp-card cmp-tablecard aud-trace">
        <div className="cmp-cardhead"><h2>End-to-End GRC Assurance Traceability Matrix</h2>
        <p>Full lineage: Audit ID → Finding / NCR → Control (ISO/PCI) → Target → Risk Register → CAP → Evidence Verification</p></div>
        <div className="cmp-tablewrap"><table className="cmp-table ctl-table">
          <thead><tr><th>AUDIT ID</th><th>FINDING / NCR</th><th>CONTROL (ISO / PCI)</th><th>TARGET (ASSET / POLICY / VENDOR)</th><th>RISK REGISTER</th><th>CAP ID</th><th>EVIDENCE VERIFICATION</th></tr></thead>
          <tbody>{(trace?.matrix||[]).map((f)=>(<tr key={f.id}>
            <td className="cmp-mono aud-teal">{f.auditCode}</td>
            <td><span className="cmp-mono aud-teal">{f.findingCode}</span> <span className={`cmp-pill ${classClass(f.classification)}`}>{f.classificationLabel}</span></td>
            <td>{f.controlRef?<span className="cmp-pill is-green">{f.controlRef}</span>:'—'}</td><td>{f.targetAssetOrPolicy?<span className="cmp-pill aud-target">{f.targetAssetOrPolicy}</span>:'—'}</td>
            <td>{f.linkedRiskCode?<span className="cmp-pill is-red">{f.linkedRiskCode}</span>:'—'}</td>
            <td>{f.linkedCapCode?<span className="cmp-pill is-blue">{f.linkedCapCode}</span>:'—'}</td>
            <td>{f.linkedEvidenceCode?<><span className="cmp-pill is-blue">▤ {f.linkedEvidenceCode}</span> <span className={f.status==='CLOSED'?'aud-closed':'aud-open'}>({f.statusLabel})</span></>:'Pending Evidence'}</td></tr>))}
          {!trace?.matrix?.length&&<tr><td colSpan="7" className="cmp-empty">No traceability rows yet.</td></tr>}</tbody>
        </table></div>
      </section>
      <section className="cmp-card cmp-tablecard aud-logcard">
        <div className="cmp-cardhead"><h2>Assurance &amp; Audit Governance Log</h2>
        <p>Live timestamped log of scheduled audits, stage transitions, control tests, NCRs, CAP escalations, and closures</p></div>
        {(trace?.governanceLog||[]).map((g,i)=>(
          <div key={g.id||i} className="aud-log">
            <span>{[g.title,g.detail].filter(Boolean).join(' — ')||'—'}</span>
            <span className="cmp-muted">{g.createdAt?new Date(g.createdAt).toISOString().slice(0,16).replace('T',' '):''}</span></div>))}
        {!trace?.governanceLog?.length&&<p className="cmp-empty">No governance log entries yet.</p>}
      </section>
    </>)}

    {scheduleOpen&&(<Modal title="Schedule New Internal Audit" subtitle="Add a new assurance engagement to the 2026 Enterprise Audit Universe" onClose={()=>setScheduleOpen(false)}>
      <form className="cmp-form" onSubmit={saveSchedule}>
        <label>Audit Title<input required value={form.title} placeholder="e.g. Cloud Kubernetes & Container Security Audit" onChange={(e)=>setForm({...form,title:e.target.value})}/></label>
        <div className="cmp-form__row">
          <label>Framework<select required value={form.framework} onChange={(e)=>setForm({...form,framework:e.target.value})}>
            <option value="">Choose framework</option><option value="ISO_27001_2022">ISO 27001:2022</option>
            <option value="PCI_DSS_V4">PCI-DSS v4.0</option><option value="INTEGRATED">Integrated</option></select></label>
          <label>Initial Stage<select value={form.stage} onChange={(e)=>setForm({...form,stage:e.target.value})}>
            <option value="">Choose stage</option>{STAGES.map(([v,l])=><option key={v} value={v}>{l}</option>)}</select></label>
        </div>
        <div className="cmp-form__row">
          <label>Lead Auditor<input required value={form.leadAuditor} placeholder="e.g. Adham Shehata" onChange={(e)=>setForm({...form,leadAuditor:e.target.value})}/></label>
          <label>Target Completion Date<input required type="date" value={form.targetDate} onChange={(e)=>setForm({...form,targetDate:e.target.value})}/></label>
        </div>
        <label>Audit Scope &amp; Objectives<textarea required rows="3" value={form.scope}
          placeholder="Define in-scope systems, Annex A controls, or PCI requirements..." onChange={(e)=>setForm({...form,scope:e.target.value})}/></label>
        <div className="cmp-form__btns"><button type="button" className="cmp-btn" onClick={()=>setScheduleOpen(false)}>Cancel</button>
        <button type="submit" className="cmp-btn cmp-btn--primary" disabled={busy==='sched'}>+ Schedule Audit</button></div>
      </form></Modal>)}

    {readiness&&(<Modal title="AI Audit Readiness Scanner" subtitle="Pre-certification readiness evaluation for ISO/IEC 27001:2022 & PCI-DSS v4.0" onClose={()=>setReadiness(null)}>
      <div className="cmp-detail">
        <div className="aud-scorecard">
          <div><span>Certification Readiness Score</span><strong>{readiness.certificationReadinessScore}%</strong></div>
          <div className="aud-scorecard__next"><span>Next Audit: <b>{readiness.nextAuditDays} Days</b></span><small>{readiness.nextAuditLabel}</small></div>
        </div>
        <h4>Critical Certification Blockers</h4>
        {(readiness.blockers||[]).map((b,i)=>(
          <div key={`${b.findingCode}-${i}`} className="aud-blocker">
            <span><strong>{b.findingCode}</strong> ({b.referenceTag}): {b.summary}</span>
            {b.findingId&&<button type="button" className="cmp-btn cmp-btn--primary aud-pillbtn"
              onClick={()=>{setReadiness(null);openFinding(b.findingId);}}>Inspect Blocker</button>}</div>))}
        {!readiness.blockers?.length&&<p className="cmp-muted">No critical blockers.</p>}
        <div className="cmp-form__btns"><button type="button" className="cmp-btn" onClick={()=>setReadiness(null)}>Cancel</button></div>
      </div></Modal>)}

    {detail&&(<Modal title={detail.audit.title}
      subtitle={`Lead auditor: ${detail.audit.leadAuditor}  •  Target: ${detail.audit.targetDate}`}
      header={<div className="cmp-pills aud-modalhead"><span className="aud-teal aud-code">{detail.audit.auditCode}</span>
        <span className={`cmp-pill ${detail.audit.framework==='PCI_DSS_V4'?'is-amber':'is-green'}`}>{detail.audit.frameworkLabel}</span>
        <span className="cmp-pill is-blue">• {detail.audit.stageLabel}</span></div>}
      onClose={()=>setDetail(null)} wide>
      <div className="cmp-detail aud-detail">
        <div className="cmp-cardhead--row"><h4>Audit lifecycle stage (click step to update)</h4><span className="aud-teal">{detail.audit.stageLabel}</span></div>
        <div className="aud-stepper">{STAGES.map(([v,l],i)=>(
          <button key={v} type="button" disabled={!canWrite||busy==='stage'}
            className={`aud-step${detail.audit.stage===v?' active':''}`}
            onClick={async()=>{const a=detail.audit;
              const r=await act('stage',()=>updateAudit(a.id,{title:a.title,framework:a.framework,scope:a.scope,
                leadAuditor:a.leadAuditor,stage:v,targetDate:a.targetDate}),()=>`Stage updated to ${l}.`);
              if(r)openAudit(a.id);}} ><span className="aud-step__num">{i+1}</span>{l}</button>))}</div>
        <div className="aud-section"><h4>Audit scope &amp; fieldwork progress</h4>
          <p className="cmp-muted">{detail.audit.scope}</p>
          <div className="cmp-cardhead--row"><span>Completion progress</span><b className="aud-teal">{detail.audit.progressPct}%</b></div>
          <span className="cmp-bar aud-progressbar"><span className="cmp-bar__fill is-green" style={{width:`${detail.audit.progressPct}%`}}/></span></div>
        <div className="aud-section"><div className="cmp-cardhead--row"><h4>Findings under this audit ({detail.findings.length})</h4>
          {canWrite&&<button type="button" className="cmp-btn" onClick={()=>setQuickLog(detail.audit)}>Quick log finding (NCR)</button>}</div>
        {detail.findings.map((f)=>(
          <div key={f.id} className="aud-findingrow">
            <div className="cmp-cardhead--row"><span><span className="cmp-mono aud-teal">{f.findingCode}</span> <span className={`cmp-pill ${classClass(f.classification)}`}>{f.classificationLabel}</span></span>
            <span className={`cmp-pill ${statusClass(f.status)}`}>• {f.statusLabel}</span></div>
            <p>{f.title}</p></div>))}
        {!detail.findings.length&&<p className="cmp-muted">No findings under this audit yet.</p>}</div>
        <div className="cmp-form__btns aud-footer">
          <button type="button" className="cmp-btn" disabled={busy==='brief'} onClick={()=>act('brief',()=>downloadAuditBrief(detail.audit.id))}>Export audit brief (.md)</button>
          {canWrite&&<button type="button" className="cmp-btn cmp-btn--primary" disabled={busy==='adv'}
            onClick={async()=>{const r=await act('adv',()=>advanceStage(detail.audit.id),(a)=>`Advanced to ${a.stageLabel}.`);
              if(r)openAudit(detail.audit.id);}}>Advance stage</button>}
        </div>
      </div></Modal>)}

    {quickLog&&(<Modal title="Quick log finding (NCR)" subtitle={`Audit: ${quickLog.auditCode}`} onClose={()=>setQuickLog(null)}>
      <form className="cmp-form" onSubmit={saveQuickLog}>
        <label>Finding Title<input required value={qform.title} placeholder="e.g. DLP not deployed on CDE endpoints" onChange={(e)=>setQform({...qform,title:e.target.value})}/></label>
        <div className="cmp-form__row">
          <label>Classification<select required value={qform.classification} onChange={(e)=>setQform({...qform,classification:e.target.value})}>
            <option value="">Choose classification</option><option value="MAJOR_NCR">Major NCR</option>
            <option value="MINOR_NCR">Minor NCR</option><option value="OFI">OFI</option></select></label>
          <label>Control Ref<input required value={qform.controlRef} placeholder="e.g. ISO-A.8.12" onChange={(e)=>setQform({...qform,controlRef:e.target.value})}/></label>
        </div>
        <label>Target Asset / Policy<input value={qform.targetAssetOrPolicy} placeholder="e.g. DB-CardVault" onChange={(e)=>setQform({...qform,targetAssetOrPolicy:e.target.value})}/></label>
        <div className="cmp-form__btns"><button type="button" className="cmp-btn" onClick={()=>setQuickLog(null)}>Cancel</button>
        <button type="submit" className="cmp-btn cmp-btn--primary" disabled={busy==='quick'}>Log Finding</button></div>
      </form></Modal>)}

    {finding&&(<Modal title={finding.title}
      subtitle={<>Audit: <span className="aud-teal">{finding.auditCode}</span>  •  Control: {finding.controlRef}</>}
      header={<div className="cmp-pills aud-modalhead"><span className="aud-teal aud-code">{finding.findingCode}</span>
        <span className={`cmp-pill ${classClass(finding.classification)}`}>{finding.classificationLabel}</span>
        <span className={`cmp-pill ${statusClass(finding.status)}`}>• {finding.statusLabel}</span></div>}
      onClose={()=>setFinding(null)} wide>
      <div className="cmp-detail aud-detail">
        <div className="aud-section"><h4>Finding status &amp; GRC linkage</h4>
        <div className="cmp-form">
          <label>Workflow status<select value={fedit.status} disabled={!canWrite} onChange={(e)=>setFedit({...fedit,status:e.target.value})}>
            <option value="OPEN">Open</option><option value="CAP_IN_PROGRESS">CAP In Progress</option>
            <option value="PENDING_VERIFICATION">Pending Verification</option><option value="CLOSED">Closed</option></select></label>
        </div>
        <div className="cmp-pills">
          {finding.targetAssetOrPolicy&&<span className="cmp-pill ctl-grey">Target: {finding.targetAssetOrPolicy}</span>}
          <span className="cmp-pill is-green">{finding.controlRef}</span>
          {finding.linkedRiskCode&&<span className="cmp-pill is-red">Risk: {finding.linkedRiskCode}</span>}
          {finding.linkedCapCode&&<span className="cmp-pill is-blue">CAP: {finding.linkedCapCode}</span>}
          {finding.linkedEvidenceCode&&<span className="cmp-pill is-blue">Evidence: {finding.linkedEvidenceCode}</span>}
        </div></div>
        <div className="aud-section"><h4>Root cause analysis &amp; auditor notes</h4>
        <div className="cmp-form">
          <label>Root cause<textarea rows="2" value={fedit.rootCause} disabled={!canWrite} onChange={(e)=>setFedit({...fedit,rootCause:e.target.value})}/></label>
          <label>Auditor notes &amp; management response<textarea rows="2" value={fedit.auditorNotes} disabled={!canWrite} onChange={(e)=>setFedit({...fedit,auditorNotes:e.target.value})}/></label>
        </div>
        {canWrite&&<button type="button" className="cmp-btn cmp-btn--primary" disabled={busy==='save'}
          onClick={async()=>{const r=await act('save',()=>updateFinding(finding.id,fedit),()=>'Notes saved.');if(r)setFinding(r);}}>Save notes</button>}</div>
        <div className="cmp-form__btns aud-footer">
          <span className="aud-actions">
          {canWrite&&!finding.linkedCapCode&&<button type="button" className="cmp-btn" disabled={busy==='cap'}
            onClick={async()=>{const r=await act('cap',()=>openCapFinding(finding.id),(x)=>`CAP task ${x.linkedCapCode||''} created.`);if(r)setFinding(r);}}>Create CAP task</button>}
          {canWrite&&finding.status!=='CLOSED'&&<button type="button" className="cmp-btn cmp-btn--primary" disabled={busy==='vc'}
            onClick={async()=>{const r=await act('vc',()=>verifyCloseFinding(finding.id),()=>'NCR verified and closed.');if(r)setFinding(r);}}>Verify evidence &amp; close NCR</button>}</span>
          <button type="button" className="cmp-btn" disabled={busy==='brief'} onClick={()=>act('brief',()=>downloadFindingBrief(finding.id))}>Export NCR brief (.md)</button>
        </div>
      </div></Modal>)}
  </div>);
}
