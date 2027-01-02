import { useCallback, useEffect, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import {
  EVIDENCE_WRITE_ROLES, approveOverride, createArtifact, downloadEvidencePack,
  getArtifact, getEvidenceOverview, getPackages, linkCap, listAiQueue,
  listArtifacts, listSchedules, requestResubmission, runAiVerifier,
  triggerCollection, updateArtifact, verifyWithAi,
} from '../services/evidenceApi';

/* Evidence Repository & AI Verification — Figma "Evidence Repository Dark/Light". */
const TABS=['Evidence Catalog','AI Verification Queue','Evidence Freshness & Schedule','Audit Packages & Cross-Mapping'];
const reviewClass=(s)=>s==='APPROVED'?'is-green':s==='PENDING_REVIEW'?'is-amber':s==='EXPIRED'?'is-red':'is-blue';
const aiClass=(s)=>s==='VERIFIED'?'is-green':s==='PENDING'?'is-amber':'is-blue';
const ctlClass=(c)=>c.startsWith('PCI')?'is-amber':'is-green';

function Modal({title,subtitle,onClose,children,wide}){
  return(<div className="cmp-overlay" role="presentation" onClick={onClose}>
    <div className={`cmp-modal${wide?' cmp-modal--wide':''}`} role="dialog" aria-modal="true" aria-label={title} onClick={(e)=>e.stopPropagation()}>
      <button type="button" className="cmp-modal__x" aria-label="Close" onClick={onClose}>×</button>
      <h2>{title}</h2>{subtitle&&<p className="cmp-modal__sub">{subtitle}</p>}{children}
    </div></div>);
}

export default function EvidencePage(){
  const {hasRole}=useAuth(); const canWrite=hasRole(...EVIDENCE_WRITE_ROLES);
  const [tab,setTab]=useState(0); const [ov,setOv]=useState(null);
  const [catalog,setCatalog]=useState(null); const [queue,setQueue]=useState([]);
  const [schedules,setSchedules]=useState([]); const [packages,setPackages]=useState(null);
  const [error,setError]=useState(''); const [notice,setNotice]=useState(''); const [busy,setBusy]=useState('');
  const [q,setQ]=useState(''); const [status,setStatus]=useState('ALL');
  const [framework,setFramework]=useState('ALL'); const [collection,setCollection]=useState('ALL');
  const [uploadOpen,setUploadOpen]=useState(false);
  const [form,setForm]=useState({title:'',fileName:'',fileType:'',frameworkScope:'',collectionMethod:'',linkedControls:'',linkedAsset:'',owner:'',validUntil:''});
  const [detail,setDetail]=useState(null);
  const [review,setReview]=useState({reviewStatus:'',reviewerNotes:''});

  const loadOv=useCallback(()=>getEvidenceOverview().then(setOv).catch(()=>{}),[]);
  const loadCatalog=useCallback(()=>listArtifacts({q,status,framework,collectionMethod:collection,page:0,size:50}).then(setCatalog).catch(()=>setError('Could not load evidence.')),[q,status,framework,collection]);
  const loadQueue=useCallback(()=>listAiQueue().then(setQueue).catch(()=>{}),[]);
  const loadSched=useCallback(()=>listSchedules().then(setSchedules).catch(()=>{}),[]);
  const loadPkg=useCallback(()=>getPackages().then(setPackages).catch(()=>{}),[]);
  useEffect(()=>{loadOv();loadQueue();loadSched();loadPkg();},[loadOv,loadQueue,loadSched,loadPkg]);
  useEffect(()=>{loadCatalog();},[loadCatalog]);
  const refresh=()=>{loadOv();loadCatalog();loadQueue();loadSched();loadPkg();};

  async function act(key,fn,done){setBusy(key);setError('');setNotice('');
    try{const r=await fn();if(done)setNotice(done(r));refresh();return r;}
    catch(e){setError(e?.response?.data?.message||'Something went wrong. Please try again.');return null;}
    finally{setBusy('');}}

  async function openDetail(id){try{const d=await getArtifact(id);setDetail(d);
    setReview({reviewStatus:d.artifact.reviewStatus||'',reviewerNotes:d.artifact.reviewerNotes||''});}
    catch{setError('Could not load evidence details.');}}

  async function saveUpload(e){e.preventDefault();
    const r=await act('up',()=>createArtifact({title:form.title.trim(),fileName:form.fileName.trim(),
      fileType:form.fileType||null,frameworkScope:form.frameworkScope||null,
      collectionMethod:form.collectionMethod||null,linkedControls:form.linkedControls.trim()||null,
      linkedAsset:form.linkedAsset.trim()||null,owner:form.owner.trim(),validUntil:form.validUntil}),
      ()=>'Evidence uploaded and AI check started.');
    if(r){setUploadOpen(false);setForm({title:'',fileName:'',fileType:'',frameworkScope:'',collectionMethod:'',linkedControls:'',linkedAsset:'',owner:'',validUntil:''});}}

  const o=ov||{};
  const kpis=[
    ['Total Evidence Artifacts',`${o.totalArtifacts??0}`,'Across 93 ISO & 12 PCI Reqs'],
    ['Approved & Verified',`${o.approvedVerifiedPct??0}%`,'Audit-ready artifacts'],
    ['Pending Review',`${o.pendingReviewCount??0}`,'Awaiting GRC / Auditor sign-off'],
    ['AI Validation Alerts',`${o.aiValidationAlertsCount??0}`,'Failed automated checks'],
    ['Expiring Soon (30d)',`${o.expiringSoon30dCount??0}`,'Require periodic refresh'],
    ['Multi-Framework Reuse',`${o.multiFrameworkReusePct??0}%`,'Shared across ISO & PCI'],
  ];
  const coverage=[
    ['ISO 27001:2022 Annex A',o.isoCoveragePct??0],['PCI-DSS v4.0 Core Requirements',o.pciCoveragePct??0],
    ['Automated Collector Feeds (SIEM/AWS)',o.automatedCollectorPct??0],['Manual Uploads (GRC / Owners)',o.manualUploadsPct??0],
  ];
  const freshness=[
    [o.freshValidCount??0,'Fresh / Valid Artifacts','is-green'],[o.expiringSoon30dCount??0,'Expiring < 30 Days','is-amber'],
    [o.expiredStaleCount??0,'Expired / Stale','is-red'],[o.automatedSyncActiveCount??0,'Automated Sync Active','is-blue'],
  ];

  return(<div className="cmp-page">
    <div className="cmp-head"><div>
      <h1>Evidence Repository &amp; AI Verification</h1>
      <p>Centralized audit artifacts, automated AI evidence validation, freshness tracking, and multi-framework reuse (ISO 27001 &amp; PCI-DSS).</p>
    </div><div className="cmp-head__btns">
      <button type="button" className="cmp-btn" disabled={busy==='exp'} onClick={()=>act('exp',()=>downloadEvidencePack('ALL'))}><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M12 16V5"/><path d="m7 9 5-5 5 5"/><path d="M4 16v3a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-3"/></svg> Export Evidence Pack (CSV)</button>
      {canWrite&&<button type="button" className="cmp-btn" disabled={busy==='run'}
        onClick={()=>act('run',runAiVerifier,(r)=>`AI Verifier scanned ${r.scannedArtifacts} artifacts: ${r.verifiedCount} verified, ${r.flaggedCount} flagged, ${r.expiredCount} expired.`)}><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="#22e2be" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="9"/><path d="M12 7l1.2 3.3L16.5 11l-3.3 1.2L12 15.5l-1.2-3.3L7.5 11l3.3-.7Z"/></svg> Run AI Verifier</button>}
      {canWrite&&<button type="button" className="cmp-btn cmp-btn--primary" onClick={()=>setUploadOpen(true)}>+ Upload Evidence</button>}
    </div></div>
    {notice&&<p className="cmp-notice" role="status">{notice}</p>}
    {error&&<p className="cmp-error" role="alert">{error}</p>}

    <section className="cmp-kpis evd-kpis" aria-label="Evidence KPIs">
      {kpis.map(([label,value,caption])=>(
        <article key={label} className="cmp-card cmp-kpi"><span className="cmp-kpi__label">{label}</span>
        <strong>{value}</strong><span className="cmp-kpi__caption">{caption}</span></article>))}
    </section>

    <section className="cmp-panels evd-panels">
      <article className="cmp-card cmp-panel"><h2>Evidence Coverage by Framework</h2>
        {coverage.map(([label,pct])=>(<div key={label} className="evd-meter"><span>{label}</span>
          <span className="cmp-bar"><span className="cmp-bar__fill is-green" style={{width:`${pct}%`}}/></span><b>{pct}%</b></div>))}
      </article>
      <article className="cmp-card cmp-panel"><h2>Freshness &amp; Collection Health</h2>
        <div className="evd-tiles">{freshness.map(([n,label,tone])=>(
          <div key={label} className={`evd-tile ${tone}`}><strong>{n}</strong><span>{label}</span></div>))}</div>
        <p className="evd-legend"><span className="is-green">●</span> Valid <span className="is-amber">●</span> Refresh Due <span className="is-red">●</span> Stale <span className="is-blue">●</span> API Sync</p>
      </article>
      <article className="cmp-card cmp-panel"><h2>AI Evidence Validator &amp; Risk Queue</h2>
        <div className="cmp-alerts">{(o.alerts||[]).map((a,i)=>(
          <button key={`${a.evidenceCode}-${i}`} type="button"
            className={`cmp-alert evd-alert ${a.severity==='CRITICAL'||a.severity==='HIGH'?'is-red':a.severity==='MEDIUM'?'is-amber':'is-blue'}`}
            onClick={()=>a.artifactId&&openDetail(a.artifactId)}>
            <strong>[{a.alertType}] {a.title}</strong><span>{a.message}</span></button>))}
          {!o.alerts?.length&&<p className="cmp-muted">No AI evidence alerts yet.</p>}</div>
      </article>
    </section>

    <div className="cmp-tabs evd-tabs" role="tablist" aria-label="Evidence sections">
      {TABS.map((t,i)=>(<button key={t} type="button" role="tab" aria-selected={tab===i} className={tab===i?'active':''} onClick={()=>setTab(i)}>
        {tab===i&&<span className="cmp-tabs__dot" aria-hidden="true"/>}{t}</button>))}
    </div>

    {tab===0&&(<section className="cmp-card cmp-tablecard">
      <div className="cmp-filters">
        <label className="cmp-search"><input type="search" value={q} placeholder="Search ID, title, control, asset, owner..." aria-label="Search evidence" onChange={(e)=>setQ(e.target.value)}/></label>
        <select aria-label="Filter by status" value={status} onChange={(e)=>setStatus(e.target.value)}>
          <option value="ALL">All Status</option><option value="APPROVED">Approved</option><option value="PENDING_REVIEW">Pending Review</option>
          <option value="AI_FLAGGED">AI Flagged</option><option value="RESUBMISSION_REQUESTED">Resubmission Requested</option><option value="EXPIRED">Expired</option></select>
        <select aria-label="Filter by framework" value={framework} onChange={(e)=>setFramework(e.target.value)}>
          <option value="ALL">All Framework</option><option value="BOTH_ISO_PCI">Both (ISO 27001 &amp; PCI-DSS)</option>
          <option value="ISO_27001">ISO 27001:2022</option><option value="PCI_DSS">PCI-DSS v4.0</option></select>
        <select aria-label="Filter by collection" value={collection} onChange={(e)=>setCollection(e.target.value)}>
          <option value="ALL">All Collection</option><option value="AUTOMATED">Automated</option><option value="MANUAL">Manual</option></select>
        <button type="button" className="cmp-reset" onClick={()=>{setQ('');setStatus('ALL');setFramework('ALL');setCollection('ALL');}}><svg viewBox="0 0 24 24" width="19" height="19" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M3.5 4.5h15l-5.7 6.8v5.2l-3.6 1.8v-7L3.5 4.5Z"/><circle cx="17.5" cy="17.5" r="4.2" fill="#081a2e"/><path d="m15.9 15.9 3.2 3.2m0-3.2-3.2 3.2"/></svg> Reset</button>
      </div>
      <div className="cmp-tablewrap"><table className="cmp-table ctl-table">
        <thead><tr><th>EVIDENCE ID &amp; ARTIFACT NAME</th><th>LINKED CONTROLS</th><th>LINKED ASSET / SERVICE</th><th>OWNER</th><th>AI CHECK STATUS</th><th>REVIEW STATUS</th><th>VALID UNTIL</th><th aria-label="Action"/></tr></thead>
        <tbody>{(catalog?.content||[]).map((a)=>(<tr key={a.id}>
          <td><div className="cmp-mono">{a.evidenceCode}</div><div className="cmp-celltitle">{a.title}</div>
            <div className="cmp-muted">{a.fileName} • {a.collectionMethodLabel}</div></td>
          <td><span className="cmp-pills">{(a.linkedControls||[]).map((c)=><span key={c} className={`cmp-pill ${ctlClass(c)}`}>{c}</span>)}</span></td>
          <td><div>{a.linkedAsset||'—'}</div><div className="cmp-muted">{a.linkedService||''}</div></td>
          <td>{a.owner}</td>
          <td><span className={`cmp-pill ${aiClass(a.aiCheckStatus)}`}>{a.aiCheckStatusLabel}</span></td>
          <td><span className={`cmp-pill ${reviewClass(a.reviewStatus)}`}>{a.reviewStatusLabel}</span></td>
          <td>{a.validUntil}</td>
          <td><button type="button" className="cmp-btn ctl-inspect" onClick={()=>openDetail(a.id)}>Inspect</button></td>
        </tr>))}
        {!catalog?.content?.length&&<tr><td colSpan="8" className="cmp-empty">No evidence artifacts yet.</td></tr>}</tbody>
      </table></div>
    </section>)}

    {tab===1&&(<section className="cmp-card cmp-tablecard">
      <div className="cmp-cardhead--row"><div className="cmp-cardhead">
        <h2>AI Verification Queue &amp; Automated Findings</h2>
        <p>Review artifacts flagged by the AI Evidence Validator or awaiting manual GRC analyst sign-off</p></div>
        {canWrite&&<button type="button" className="cmp-btn" disabled={busy==='run'}
          onClick={()=>act('run',runAiVerifier,(r)=>`AI checks re-run: ${r.verifiedCount} verified, ${r.flaggedCount} flagged.`)}><svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#22e2be" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M12 3l1.7 4.6L18 9l-4.3 1.4L12 15l-1.7-4.6L6 9l4.3-1.4Z"/><path d="M19 15l.8 2.2L22 18l-2.2.8L19 21l-.8-2.2L16 18l2.2-.8Z"/></svg> Re-Run AI Checks</button>}</div>
      <div className="evd-queue">{queue.map((a)=>(
        <article key={a.id} className="evd-card">
          <div className="evd-card__top"><span className="evd-code">{a.evidenceCode}</span><span className={`cmp-pill ${reviewClass(a.reviewStatus)}`}>● {a.reviewStatusLabel}</span></div>
          <h3>{a.title}</h3>
          <span className="cmp-pills">{(a.linkedControls||[]).map((c)=><span key={c} className={`cmp-pill ${ctlClass(c)}`}>{c}</span>)}
            {a.linkedAsset&&<span className="cmp-pill ctl-grey">{a.linkedAsset}</span>}</span>
          <div className="evd-finding"><div className="evd-finding__head"><strong>AI Validator Finding</strong><span>Confidence: {a.aiConfidencePct}%</span></div>
          <p>{a.aiFindingSummary||'—'}</p></div>
          {canWrite&&<div className="evd-card__btns">
            <button type="button" className="cmp-btn cmp-btn--primary" disabled={busy===`ap-${a.id}`}
              onClick={()=>act(`ap-${a.id}`,()=>approveOverride(a.id),()=>`${a.evidenceCode} approved.`)}>Approve Override</button>
            <button type="button" className="cmp-btn" disabled={busy===`rs-${a.id}`}
              onClick={()=>act(`rs-${a.id}`,()=>requestResubmission(a.id),()=>`Resubmission requested for ${a.evidenceCode}.`)}>Request Resubmission</button>
            <button type="button" className="cmp-btn" disabled={busy===`cap-${a.id}`}
              onClick={()=>act(`cap-${a.id}`,()=>linkCap(a.id),(r)=>`CAP task ${r.linkedCapCode||''} opened.`)}>+ Open CAP Task</button>
          </div>}
        </article>))}
        {!queue.length&&<p className="cmp-empty">No artifacts in the AI verification queue.</p>}</div>
    </section>)}

    {tab===2&&(<section className="cmp-card cmp-tablecard">
      <div className="cmp-cardhead"><h2>Recurring Evidence Freshness &amp; Collection Schedule</h2>
      <p>Automated API collectors and manual periodic attestation cycles across ISO 27001 and PCI-DSS</p></div>
      <div className="cmp-tablewrap"><table className="cmp-table ctl-table">
        <thead><tr><th>SCHEDULE ID &amp; ARTIFACT</th><th>CADENCE</th><th>CONTROLS COVERED</th><th>COLLECTION SOURCE</th><th>NEXT DUE DATE</th><th>DAYS REMAINING</th><th>ACTION</th></tr></thead>
        <tbody>{schedules.map((s)=>(<tr key={s.id}>
          <td><div className="cmp-mono">{s.scheduleCode}</div><div className="cmp-celltitle">{s.artifactTitle}</div></td>
          <td>{s.cadenceLabel}</td>
          <td><span className="cmp-pills">{(s.controlsCovered||[]).map((c)=><span key={c} className={`cmp-pill ${ctlClass(c)}`}>{c}</span>)}</span></td>
          <td>{s.collectionSource}</td><td>{s.nextDueDate}</td>
          <td><span className={`cmp-pill ${s.overdue?'is-red':s.daysRemaining<=30?'is-amber':'is-green'}`}>{s.daysRemaining}d remaining</span></td>
          <td>{canWrite&&<button type="button" className="cmp-btn ctl-inspect" disabled={busy===`tr-${s.id}`}
            onClick={()=>act(`tr-${s.id}`,()=>triggerCollection(s.id),()=>`Collection triggered for ${s.scheduleCode}.`)}>Trigger Collection</button>}</td>
        </tr>))}
        {!schedules.length&&<tr><td colSpan="7" className="cmp-empty">No collection schedules yet.</td></tr>}</tbody>
      </table></div>
    </section>)}

    {tab===3&&(<>
      <section className="cmp-card cmp-tablecard">
        <div className="cmp-cardhead"><h2>Pre-Built Audit Evidence Bundles</h2>
        <p>Auditor-ready evidence packages compiled with SHA-256 manifests and control mappings</p></div>
        <div className="evd-bundles">{(packages?.bundles||[]).map((b)=>(
          <article key={b.packageCode} className="evd-bundle">
            <span className="evd-bundle__top"><span className="cmp-mono">{b.packageCode}</span>
              <strong className={b.readinessPct>=85?'cmp-green':b.readinessPct>=70?'cmp-amber':'cmp-red'}>{b.readinessPct}%</strong></span>
            <h3>{b.title}</h3><p className="cmp-muted">{b.subtitle}</p>
            <p>{b.verifiedArtifactsCount} Verified Artifacts</p>
            <button type="button" className="cmp-btn" disabled={busy===`pkg-${b.packageCode}`}
              onClick={()=>act(`pkg-${b.packageCode}`,()=>downloadEvidencePack(b.packageCode.replace('PKG-','')))}>Generate Package CSV</button>
          </article>))}
          {!packages?.bundles?.length&&<p className="cmp-empty">No audit bundles yet.</p>}</div>
      </section>
      <section className="cmp-card cmp-tablecard">
        <div className="cmp-cardhead"><h2>Multi-Framework Evidence Cross-Mapping (&quot;Collect Once, Comply Many&quot;)</h2>
        <p>Single verified artifacts satisfying overlapping ISO/IEC 27001:2022 and PCI-DSS v4.0 requirements</p></div>
        <div className="cmp-tablewrap"><table className="cmp-table ctl-table">
          <thead><tr><th>EVIDENCE ID &amp; ARTIFACT</th><th>ISO 27001:2022 CONTROLS</th><th>PCI-DSS V4.0 REQUIREMENTS</th><th>LINKED ASSET</th><th>REVIEW STATUS</th></tr></thead>
          <tbody>{(packages?.crossMappings||[]).map((r)=>(<tr key={r.id}>
            <td><div className="cmp-mono">{r.evidenceCode}</div><div className="cmp-celltitle">{r.title}</div></td>
            <td><span className="cmp-pills">{(r.isoControls||[]).map((c)=><span key={c} className="cmp-pill is-green">{c}</span>)}</span></td>
            <td><span className="cmp-pills">{(r.pciRequirements||[]).map((c)=><span key={c} className="cmp-pill is-amber">{c}</span>)}</span></td>
            <td>{r.linkedAsset||'—'}</td>
            <td><span className={`cmp-pill ${reviewClass(r.reviewStatus)}`}>{r.reviewStatusLabel}</span></td></tr>))}
          {!packages?.crossMappings?.length&&<tr><td colSpan="5" className="cmp-empty">No cross-mapped evidence yet.</td></tr>}</tbody>
        </table></div>
      </section>
    </>)}

    {uploadOpen&&(<Modal title="Upload New Audit Evidence" subtitle="Artifact will be hashed (SHA-256) and automatically scanned by the AI Evidence Validator" onClose={()=>setUploadOpen(false)}>
      <form className="cmp-form" onSubmit={saveUpload}>
        <label>Artifact Title<input required value={form.title} placeholder="e.g. Production KMS Key Rotation Audit Log Q4" onChange={(e)=>setForm({...form,title:e.target.value})}/></label>
        <div className="cmp-form__row">
          <label>File Name<input required value={form.fileName} placeholder="e.g. KMS_KeyRotation_Q4.pdf" onChange={(e)=>setForm({...form,fileName:e.target.value})}/></label>
          <label>File Type<select value={form.fileType} onChange={(e)=>setForm({...form,fileType:e.target.value})}>
            <option value="">Choose file type</option><option value="PDF_DOCUMENT">PDF Document</option><option value="CSV_SPREADSHEET">CSV Spreadsheet</option>
            <option value="LOG_FILE">Log File</option><option value="JSON_CONFIG">JSON Config</option><option value="IMAGE_SCREENSHOT">Image / Screenshot</option><option value="OTHER">Other</option></select></label>
        </div>
        <div className="cmp-form__row">
          <label>Framework Scope<select value={form.frameworkScope} onChange={(e)=>setForm({...form,frameworkScope:e.target.value})}>
            <option value="">Choose framework</option><option value="BOTH_ISO_PCI">Both (ISO 27001 &amp; PCI-DSS)</option>
            <option value="ISO_27001">ISO 27001:2022</option><option value="PCI_DSS">PCI-DSS v4.0</option></select></label>
          <label>Collection Method<select value={form.collectionMethod} onChange={(e)=>setForm({...form,collectionMethod:e.target.value})}>
            <option value="">Choose collection</option><option value="MANUAL">Manual Upload</option><option value="AUTOMATED">Automated</option></select></label>
        </div>
        <div className="cmp-form__row">
          <label>Linked Control IDs (comma-separated)<input value={form.linkedControls} placeholder="e.g. ISO-A.8.24, PCI-Req-3.5" onChange={(e)=>setForm({...form,linkedControls:e.target.value})}/></label>
          <label>Linked Asset / Service<input value={form.linkedAsset} placeholder="e.g. DB-CardVault" onChange={(e)=>setForm({...form,linkedAsset:e.target.value})}/></label>
        </div>
        <div className="cmp-form__row">
          <label>Evidence Owner<input required value={form.owner} placeholder="e.g. Cloud Security" onChange={(e)=>setForm({...form,owner:e.target.value})}/></label>
          <label>Valid Until (Expiration Date)<input required type="date" value={form.validUntil} onChange={(e)=>setForm({...form,validUntil:e.target.value})}/></label>
        </div>
        <div className="cmp-form__btns"><button type="button" className="cmp-btn" onClick={()=>setUploadOpen(false)}>Cancel</button>
        <button type="submit" className="cmp-btn cmp-btn--primary" disabled={busy==='up'}>+ Upload &amp; Run AI Check</button></div>
      </form></Modal>)}

    {detail&&(<Modal title={detail.artifact.title}
      subtitle={`Owner: ${detail.artifact.owner} • ${detail.artifact.collectionMethodLabel} collection`}
      onClose={()=>setDetail(null)} wide>
      <div className="cmp-detail">
        <div className="cmp-pills"><span className="cmp-pill is-blue">{detail.artifact.evidenceCode}</span>
          <span className={`cmp-pill ${reviewClass(detail.artifact.reviewStatus)}`}>{detail.artifact.reviewStatusLabel}</span></div>
        <h4>File integrity &amp; metadata</h4>
        <div className="cmp-detail__box">
          <div>Filename: {detail.artifact.fileName}</div>
          <div>Size / version: {detail.artifact.fileSizeLabel||'—'} ({detail.artifact.versionLabel||'—'})</div>
          <div>Uploaded: {detail.artifact.uploadedDate||'—'}</div>
          <div>Valid until: {detail.artifact.validUntil}</div>
          <div className="evd-hash">SHA-256: {detail.artifact.sha256Hash||'—'}</div>
        </div>
        <h4>AI evidence verification breakdown (confidence: {detail.artifact.aiConfidencePct}%)</h4>
        <p className="cmp-muted">{detail.artifact.aiFindingSummary||'—'}</p>
        {detail.aiChecks.map((c)=>(<div key={c.label} className="cmp-evidence"><span>{c.label}</span>
          <span className={c.passed?'cmp-green':'cmp-red'}>{c.passed?'✓ Pass':'Fail'}</span></div>))}
        <h4>GRC cross-module linkage</h4>
        <p>Linked controls: <span className="cmp-pills">{(detail.artifact.linkedControls||[]).map((c)=><span key={c} className={`cmp-pill ${ctlClass(c)}`}>{c}</span>)}</span></p>
        <p>Linked asset &amp; service: {detail.artifact.linkedAsset||'—'} ({detail.artifact.linkedService||'—'})</p>
        <p>Linked risk IDs: <span className="cmp-pills">{(detail.artifact.linkedRisks||[]).map((r)=><span key={r} className="cmp-pill is-red">{r}</span>)}</span></p>
        <h4>Auditor review &amp; sign-off</h4>
        <div className="cmp-form">
          <label>Review status<select value={review.reviewStatus} disabled={!canWrite} onChange={(e)=>setReview({...review,reviewStatus:e.target.value})}>
            <option value="APPROVED">Approved</option><option value="PENDING_REVIEW">Pending Review</option>
            <option value="AI_FLAGGED">AI flagged</option><option value="RESUBMISSION_REQUESTED">Resubmission Requested</option>
            <option value="EXPIRED">Expired</option></select></label>
          <label>Reviewer notes<textarea rows="2" value={review.reviewerNotes} disabled={!canWrite}
            onChange={(e)=>setReview({...review,reviewerNotes:e.target.value})}/></label>
        </div>
        <div className="cmp-form__btns">
          {canWrite&&<button type="button" className="cmp-btn" disabled={busy==='vai'}
            onClick={async()=>{const r=await act('vai',()=>verifyWithAi(detail.artifact.id),()=>'AI verification finished.');if(r)setDetail(r);}}>Verify With AI</button>}
          {canWrite&&<button type="button" className="cmp-btn" disabled={busy==='cap'}
            onClick={()=>act('cap',()=>linkCap(detail.artifact.id),(r)=>`CAP task ${r.linkedCapCode||''} linked.`)}>+ Link To CAP Task</button>}
          <button type="button" className="cmp-btn" disabled={busy==='exp'} onClick={()=>act('exp',()=>downloadEvidencePack('ALL'))}>Download Metadata</button>
          {canWrite&&<button type="button" className="cmp-btn cmp-btn--primary" disabled={busy==='save'}
            onClick={()=>act('save',()=>updateArtifact(detail.artifact.id,review),()=>'Notes saved.')}>Save Notes</button>}
        </div>
        <h4>Audit trail history</h4>
        {detail.auditTrail.map((t)=>(<p key={t.id} className="cmp-muted">• {t.createdAt?new Date(t.createdAt).toLocaleString():''} — {t.eventText}</p>))}
        {!detail.auditTrail.length&&<p className="cmp-muted">No audit trail entries yet.</p>}
      </div></Modal>)}
  </div>);
}
