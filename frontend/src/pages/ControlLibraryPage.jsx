import { useCallback, useEffect, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import {
  CONTROL_WRITE_ROLES, attachEvidence, createControl, downloadCatalog, downloadSoa,
  createControlCap, getControl, getControlOverview, getSoaSummary, listAttributes, listControls, updateControl,
  listCrossRows, listSoa, toggleApplicability,
} from '../services/controlLibraryApi';

/* Control Library (Annex A) — Figma sections "Control Library (Annex A)" dark+light. */
const TABS = ['Annex A Master Catalog', 'Statement of Applicability (SoA)', 'Cross-Framework Mapping', 'Control Attributes Matrix'];
const THEMES = [['A5_ORGANIZATIONAL','A.5 Organizational'],['A6_PEOPLE','A.6 People'],['A7_PHYSICAL','A.7 Physical'],['A8_TECHNOLOGICAL','A.8 Technological']];
const STATUSES = [['Implemented','Implemented'],['PARTIAL','Partial'],['NOT_IMPLEMENTED','Not Implemented']];
const REASONS = [['REGULATORY','Regulatory'],['RISK_ASSESSMENT','Risk Assessment'],['CONTRACTUAL','Contractual'],['BUSINESS_REQ','Business Need'],['NOT_APPLICABLE','Not Applicable']];
const statusClass=(s)=>s==='Implemented'?'is-green':s==='PARTIAL'?'is-amber':'is-red';
const effClass=(s)=>s==='EFFECTIVE'?'cmp-green':s==='PARTIALLY_EFFECTIVE'?'cmp-amber':'cmp-red';
const themeTone=['is-blue','is-green','is-green','is-amber'];

function Modal({title,subtitle,onClose,children,wide,header}){
  return(<div className="cmp-overlay" role="presentation" onClick={onClose}>
    <div className={`cmp-modal ctl-modal${wide?' cmp-modal--wide':''}`} role="dialog" aria-modal="true" aria-label={title} onClick={(e)=>e.stopPropagation()}>
      <button type="button" className="cmp-modal__x" aria-label="Close" onClick={onClose}>×</button>
      {header||(<><h2>{title}</h2>{subtitle&&<p className="cmp-modal__sub">{subtitle}</p>}</>)}
      <div className="ctl-modal__divider"/>{children}
    </div></div>);
}
function Pager({page,totalPages,total,size,onPage,label}){
  const from=total? page*size+1:0, to=Math.min(total,(page+1)*size);
  const nums=[...new Set([0,1,2,totalPages-1].filter((n)=>n>=0&&n<totalPages))].sort((a,b)=>a-b);
  return(<div className="cmp-tablefoot ctl-tablefoot"><span>Showing {from} to {to} of {total} {label}</span>
    <span className="cmp-pager"><button type="button" disabled={page<=0} onClick={()=>onPage(page-1)}>‹ Previous</button>
    {nums.map((n,i)=>(<span key={n}>{i>0&&n>nums[i-1]+1&&<span className="cmp-muted">… </span>}
      <button type="button" className={n===page?'active':''} onClick={()=>onPage(n)}>{n+1}</button></span>))}
    <button type="button" disabled={page>=totalPages-1} onClick={()=>onPage(page+1)}>Next</button></span></div>);
}

export default function ControlLibraryPage(){
  const {hasRole}=useAuth(); const canWrite=hasRole(...CONTROL_WRITE_ROLES);
  const [tab,setTab]=useState(0); const [ov,setOv]=useState(null);
  const [catalog,setCatalog]=useState(null); const [soa,setSoa]=useState(null);
  const [cross,setCross]=useState([]); const [attrs,setAttrs]=useState([]);
  const [error,setError]=useState(''); const [notice,setNotice]=useState(''); const [busy,setBusy]=useState('');
  const [q,setQ]=useState(''); const [status,setStatus]=useState('ALL');
  const [applicable,setApplicable]=useState('ALL'); const [theme,setTheme]=useState('ALL');
  const [page,setPage]=useState(0);
  const [soaQ,setSoaQ]=useState(''); const [reason,setReason]=useState('ALL'); const [soaPage,setSoaPage]=useState(0);
  const [aType,setAType]=useState('ALL'); const [aConcept,setAConcept]=useState('ALL'); const [aDomain,setADomain]=useState('ALL');
  const [addOpen,setAddOpen]=useState(false);
  const [form,setForm]=useState({controlCode:'',title:'',theme:'',owner:'',implementationStatus:'',pciDssMapping:'',nistCsfMapping:'',descriptionGuidance:''});
  const [detail,setDetail]=useState(null); const [evName,setEvName]=useState(''); const [evType,setEvType]=useState('POLICY'); const [edit,setEdit]=useState(null);
  const [summary,setSummary]=useState(null);

  const loadOv=useCallback(()=>getControlOverview().then(setOv).catch(()=>{}),[]);
  const loadCatalog=useCallback(()=>listControls({q,status,applicable:applicable==='ALL'?undefined:applicable==='true',theme,page,size:10}).then(setCatalog).catch(()=>setError('Could not load controls.')),[q,status,applicable,theme,page]);
  const loadSoa=useCallback(()=>listSoa({q:soaQ,reason,page:soaPage,size:10}).then(setSoa).catch(()=>{}),[soaQ,reason,soaPage]);
  const loadCross=useCallback(()=>listCrossRows({}).then(setCross).catch(()=>{}),[]);
  const loadAttrs=useCallback(()=>listAttributes({controlType:aType,cybersecurityConcept:aConcept,securityDomain:aDomain}).then(setAttrs).catch(()=>{}),[aType,aConcept,aDomain]);
  useEffect(()=>{loadOv();loadCross();},[loadOv,loadCross]);
  useEffect(()=>{loadCatalog();},[loadCatalog]);
  useEffect(()=>{loadSoa();},[loadSoa]);
  useEffect(()=>{loadAttrs();},[loadAttrs]);
  const refresh=()=>{loadOv();loadCatalog();loadSoa();loadCross();loadAttrs();};

  async function act(key,fn,done){setBusy(key);setError('');setNotice('');
    try{const r=await fn();if(done)setNotice(done(r));refresh();return r;}
    catch(e){setError(e?.response?.data?.message||'Something went wrong. Please try again.');return null;}
    finally{setBusy('');}}

  async function saveControl(e){e.preventDefault();
    const r=await act('add',()=>createControl({controlCode:form.controlCode.trim(),title:form.title.trim(),theme:form.theme,
      owner:form.owner.trim()||null,applicable:true,
      implementationStatus:form.implementationStatus||null,
      pciDssMapping:form.pciDssMapping.trim()||null,nistCsfMapping:form.nistCsfMapping.trim()||null,
      descriptionGuidance:form.descriptionGuidance.trim()||null}),
      ()=>'Control saved.');
    if(r){setAddOpen(false);setForm({controlCode:'',title:'',theme:'',owner:'',implementationStatus:'',pciDssMapping:'',nistCsfMapping:'',descriptionGuidance:''});}}

  async function openDetail(id){try{const d=await getControl(id);setDetail(d);
    setEdit({applicable:String(d.control.applicable),implementationStatus:d.control.implementationStatus||'',
      effectiveness:d.control.effectiveness||'',justificationNotes:d.control.justificationNotes||''});}
    catch{setError('Could not load control details.');}}
  async function saveDetail(){const c=detail.control;
    const r=await act('save',()=>updateControl(c.id,{controlCode:c.controlCode,title:c.title,theme:c.theme,
      owner:c.owner||null,applicable:edit.applicable==='true',
      implementationStatus:edit.implementationStatus||null,effectiveness:edit.effectiveness||null,
      justificationReason:c.justificationReason||null,justificationNotes:edit.justificationNotes.trim()||null,
      descriptionGuidance:c.descriptionGuidance||null,pciDssMapping:c.pciDssMapping||null,
      nistCsfMapping:c.nistCsfMapping||null,lastReviewedDate:c.lastReviewedDate||null}),
      ()=>'Changes saved.');
    if(r)openDetail(c.id);}
  async function openSummary(){try{setSummary(await getSoaSummary());}catch{setError('Could not load SoA summary.');}}

  const o=ov||{};
  const kpis=[
    ['Total Controls',`${o.totalControls??0}`,'ISO 27001:2022 Annex A',''],
    ['Implemented',`${o.implementedCount??0}`,`${o.implementedReadinessPct??0}% readiness`,'cmp-green'],
    ['Partial Implementation',`${o.partialCount??0}`,'In remediation','cmp-amber'],
    ['Not Implemented / Gaps',`${o.notImplementedCount??0}`,'Requires CAP','cmp-red'],
    ['Excluded (N/A)',`${o.excludedCount??0}`,'Justified in SoA',''],
    ['Evidence Linked',`${o.evidenceLinkedPct??0}%`,`${o.evidenceArtifactsCount??0} artifacts linked`,''],
  ];
  const reasonPills=[['ALL',`All (${soa?.totalControls??0})`],
    ...REASONS.slice(0,3).map(([v,l])=>[v,`${l} (${soa?.reasonCounts?.[v]??0})`])];

  return(<div className="cmp-page">
    <div className="cmp-head"><div>
      <h1>Control Library (Annex A)</h1>
      <p>Centralized ISO/IEC 27001:2022 Annex A control catalog, Statement of Applicability (SoA), cross-framework mappings, and implementation governance.</p>
    </div><div className="cmp-head__btns">
      <button type="button" className="cmp-btn" disabled={busy==='exp'} onClick={()=>act('exp',downloadCatalog)}>Export CSV</button>
      <button type="button" className="cmp-btn" onClick={openSummary}>Generate SoA Report</button>
      {canWrite&&<button type="button" className="cmp-btn cmp-btn--primary" onClick={()=>setAddOpen(true)}>+ Add Control</button>}
    </div></div>
    {notice&&<p className="cmp-notice" role="status">{notice}</p>}
    {error&&<p className="cmp-error" role="alert">{error}</p>}

    <section className="cmp-kpis ctl-kpis" aria-label="Control library KPIs">
      {kpis.map(([label,value,caption,tone])=>(
        <article key={label} className="cmp-card cmp-kpi"><span className="cmp-kpi__label">{label}</span>
        <strong>{value}</strong><span className={`cmp-kpi__caption ${tone}`}>{caption}</span></article>))}
    </section>

    <section className="ctl-themes">
      <h2>ISO/IEC 27001:2022 ANNEX A THEMES (click card to filter catalog)</h2>
      <div className="ctl-themegrid">
        {(o.themes||[]).map((t,i)=>(
          <button key={t.theme} type="button" className="ctl-theme" onClick={()=>{setTheme(t.theme);setTab(0);setPage(0);}}>
            <span className="ctl-theme__top"><span className="ctl-theme__code">{t.code}</span><span className="ctl-theme__count">{t.isoTotalControls} in ISO 27001</span></span>
            <span className="ctl-theme__name">{t.label.replace(/^A\.\d\s/,'')}</span>
            <span className="ctl-theme__meta"><span>{t.implementedCount}/{t.catalogTotal} catalog implemented</span><b>{t.readinessPct}%</b></span>
            <span className="cmp-bar"><span className="cmp-bar__fill ctl-theme__bar" style={{width:`${t.readinessPct}%`}}/></span>
          </button>))}
        {!o.themes?.length&&<p className="cmp-muted">No theme data yet.</p>}
      </div>
    </section>

    <div className="cmp-tabs ctl-tabs" role="tablist" aria-label="Control library sections">
      {TABS.map((t,i)=>(<button key={t} type="button" role="tab" aria-selected={tab===i} className={tab===i?'active':''} onClick={()=>setTab(i)}>
        {tab===i&&<span className="cmp-tabs__dot" aria-hidden="true"/>}{t}</button>))}
    </div>

    {tab===0&&(<section className="cmp-card cmp-tablecard">
      <div className="cmp-filters">
        <label className="cmp-search"><svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" aria-hidden="true"><circle cx="11" cy="11" r="7" /><path d="m20 20-3.5-3.5" /></svg><input type="search" value={q} placeholder="Search ID, title, owner, PCI, asset..." aria-label="Search controls" onChange={(e)=>{setQ(e.target.value);setPage(0);}}/></label>
        <select aria-label="Filter by status" value={status} onChange={(e)=>{setStatus(e.target.value);setPage(0);}}>
          <option value="ALL">All Status</option>{STATUSES.map(([v,l])=><option key={v} value={v}>{l}</option>)}</select>
        <select aria-label="Filter by applicability" value={applicable} onChange={(e)=>{setApplicable(e.target.value);setPage(0);}}>
          <option value="ALL">All Applicability</option><option value="true">Applicable</option><option value="false">Excluded (N/A)</option></select>
        <select aria-label="Filter by theme" value={theme} onChange={(e)=>{setTheme(e.target.value);setPage(0);}}>
          <option value="ALL">All Theme</option>{THEMES.map(([v,l])=><option key={v} value={v}>{l}</option>)}</select>
        <button type="button" className="cmp-reset" onClick={()=>{setQ('');setStatus('ALL');setApplicable('ALL');setTheme('ALL');setPage(0);}}><svg viewBox="0 0 24 24" width="19" height="19" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M3.5 4.5h15l-5.7 6.8v5.2l-3.6 1.8v-7L3.5 4.5Z"/><circle cx="17.5" cy="17.5" r="4.2" fill="#081a2e"/><path d="m15.9 15.9 3.2 3.2m0-3.2-3.2 3.2"/></svg> Reset</button>
      </div>
      <div className="cmp-tablewrap"><table className="cmp-table ctl-table">
        <thead><tr><th>CONTROL ID</th><th>CONTROL TITLE &amp; THEME</th><th>APPLICABILITY</th><th>IMPLEMENTATION STATUS</th><th>EFFECTIVENESS</th><th>CONTROL OWNER</th><th>LINKED RISKS / ASSETS</th><th>EVIDENCE</th><th>ACTION</th></tr></thead>
        <tbody>{(catalog?.content||[]).map((c)=>(<tr key={c.id}>
          <td className="cmp-mono">{c.controlCode}</td>
          <td><div className="cmp-celltitle">{c.title}</div><div className="cmp-muted">{c.themeCode} {c.themeLabel?.replace(/^A\.\d\s/,'')}</div></td>
          <td><span className={`cmp-pill ${c.applicable?'is-blue':'is-amber'}`}>{c.applicable?'Applicable':'Excluded'}</span></td>
          <td><span className={`cmp-pill ${statusClass(c.implementationStatus)}`}>● {c.implementationStatusLabel}</span></td>
          <td className={effClass(c.effectiveness)}>{c.effectivenessLabel||'—'}</td>
          <td>{c.owner||'—'}</td>
          <td><span className="cmp-pills">{(c.linkedRisks||[]).map((r)=><span key={r} className="cmp-pill is-red">{r}</span>)}
            {(c.linkedAssets||[]).map((a)=><span key={a} className="cmp-pill ctl-grey">{a}</span>)}</span></td>
          <td>📎 {c.evidenceCount} files</td>
          <td><button type="button" className="cmp-btn ctl-inspect" onClick={()=>openDetail(c.id)}>Inspect</button></td>
        </tr>))}
        {!catalog?.content?.length&&<tr><td colSpan="9" className="cmp-empty">No controls yet.</td></tr>}</tbody>
      </table></div>
      <Pager page={page} totalPages={catalog?.totalPages??0} total={catalog?.totalElements??0} size={10} onPage={setPage} label="controls"/>
    </section>)}

    {tab===1&&(<section className="cmp-card cmp-tablecard">
      <div className="cmp-cardhead--row"><div className="cmp-cardhead">
        <h2>Statement of Applicability (SoA) — ISO/IEC 27001:2022</h2>
        <p>Toggle control applicability live to update scope justifications and recalculate readiness metrics.</p></div>
        <button type="button" className="cmp-btn cmp-btn--primary" disabled={busy==='soa'} onClick={()=>act('soa',downloadSoa)}>Download SoA (CSV)</button></div>
      <div className="ctl-pills ctl-soarow">
        <label className="cmp-search ctl-soasearch"><svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" aria-hidden="true"><circle cx="11" cy="11" r="7" /><path d="m20 20-3.5-3.5" /></svg><input type="search" value={soaQ} placeholder="Filter by ID, Title, or Justification..." aria-label="Filter SoA" onChange={(e)=>{setSoaQ(e.target.value);setSoaPage(0);}}/></label>
        <span className="ctl-soapills">{reasonPills.map(([v,l])=>(<button key={v} type="button" className={reason===v?'active':''} onClick={()=>{setReason(v);setSoaPage(0);}}>{l}</button>))}</span>
      </div>
      <div className="cmp-tablewrap"><table className="cmp-table ctl-table ctl-soatable">
        <thead><tr><th>CONTROL ID</th><th>CONTROL TITLE</th><th>APPLICABLE (YES / NO)</th><th>JUSTIFICATION REASON</th><th>JUSTIFICATION NOTES</th><th>IMPLEMENTATION STATUS</th><th>LAST REVIEWED</th></tr></thead>
        <tbody>{(soa?.content||[]).map((c)=>(<tr key={c.id}>
          <td className="cmp-mono">{c.controlCode}</td><td className="cmp-celltitle">{c.title}</td>
          <td><button type="button" role="switch" aria-checked={c.applicable} aria-label={`Applicable ${c.controlCode}`}
            className={`ctl-switch${c.applicable?' on':''}`} disabled={!canWrite||busy===`tg-${c.id}`}
            onClick={()=>act(`tg-${c.id}`,()=>toggleApplicability(c.id,{applicable:!c.applicable}),()=>`${c.controlCode} applicability updated.`)}>
            <span/></button></td>
          <td>{c.justificationReasonLabel||'—'}</td><td>{c.justificationNotes||'—'}</td>
          <td><span className={`cmp-pill ${statusClass(c.implementationStatus)}`}>● {c.implementationStatusLabel}</span></td>
          <td>{c.lastReviewedDate||'—'}</td></tr>))}
        {!soa?.content?.length&&<tr><td colSpan="7" className="cmp-empty">No controls yet.</td></tr>}</tbody>
      </table></div>
      <Pager page={soaPage} totalPages={soa?.totalPages??0} total={soa?.totalElements??0} size={10} onPage={setSoaPage} label="controls"/>
    </section>)}

    {tab===2&&(<section className="cmp-card cmp-tablecard">
      <div className="cmp-cardhead"><h2>Cross-Framework Control Mapping (ISO 27001 ↔ PCI-DSS v4.0 ↔ NIST CSF 2.0)</h2>
      <p>Leverage Shared Evidence Reuse across overlapping requirements to eliminate duplicate audit collection</p></div>
      <div className="cmp-tablewrap"><table className="cmp-table ctl-table">
        <thead><tr><th>ANNEX A CONTROL</th><th>CONTROL TITLE</th><th>PCI-DSS V4.0 MAPPING</th><th>NIST CSF 2.0 SUBCATEGORY</th><th>SHARED EVIDENCE REUSE</th><th>IMPLEMENTATION STATUS</th></tr></thead>
        <tbody>{cross.map((r)=>(<tr key={r.id}>
          <td className="cmp-mono">{r.controlCode}</td><td className="cmp-celltitle">{r.title}</td>
          <td>{r.pciDssMapping?<span className="cmp-pill is-amber">{r.pciDssMapping}</span>:'—'}</td>
          <td>{r.nistCsfMapping?<span className="cmp-pill is-blue">{r.nistCsfMapping}</span>:'—'}</td>
          <td><span className="cmp-pill is-green">🔗 Shared Evidence{r.sharedEvidenceCount?` (${r.sharedEvidenceCount})`:''}</span></td>
          <td><span className={`cmp-pill ${statusClass(r.implementationStatus)}`}>● {r.implementationStatusLabel||r.implementationStatus}</span></td>
        </tr>))}
        {!cross.length&&<tr><td colSpan="6" className="cmp-empty">No mappings yet.</td></tr>}</tbody>
      </table></div>
    </section>)}

    {tab===3&&(<section className="cmp-card cmp-tablecard">
      <div className="cmp-cardhead--row"><div className="cmp-cardhead"><h2>ISO/IEC 27001:2022 Official Control Attributes Matrix</h2>
      <p>Filter Annex A controls by Control Type, Cybersecurity Concept, and Security Domain</p></div>
      <div className="cmp-filters ctl-attrfilters">
        <select aria-label="Filter by control type" value={aType} onChange={(e)=>setAType(e.target.value)}>
          <option value="ALL">All Control Type</option>{['PREVENTIVE','DETECTIVE','CORRECTIVE'].map((v)=><option key={v} value={v}>{v[0]+v.slice(1).toLowerCase()}</option>)}</select>
        <select aria-label="Filter by cybersecurity concept" value={aConcept} onChange={(e)=>setAConcept(e.target.value)}>
          <option value="ALL">All Cybersecurity Concept</option>{['IDENTIFY','PROTECT','DETECT','RESPOND','RECOVER'].map((v)=><option key={v} value={v}>{v[0]+v.slice(1).toLowerCase()}</option>)}</select>
        <select aria-label="Filter by security domain" value={aDomain} onChange={(e)=>setADomain(e.target.value)}>
          <option value="ALL">All Security Domain</option>
          <option value="GOVERNANCE_ECOSYSTEM">Governance &amp; Ecosystem</option><option value="PROTECTION">Protection</option>
          <option value="DEFENCE">Defence</option><option value="RESILIENCE">Resilience</option></select>
      </div></div>
      <div className="cmp-tablewrap"><table className="cmp-table ctl-table ctl-attrtable">
        <thead><tr><th>CONTROL ID</th><th>CONTROL TITLE</th><th>CONTROL TYPE</th><th>INFOSEC PROPERTIES</th><th>CYBERSECURITY CONCEPT</th><th>OPERATIONAL CAPABILITY</th><th>SECURITY DOMAIN</th></tr></thead>
        <tbody>{attrs.map((r)=>(<tr key={r.id}>
          <td className="cmp-mono">{r.controlCode}</td><td className="cmp-celltitle">{r.title}</td>
          <td className="cmp-muted">{r.controlTypeLabel||'—'}</td>
          <td className="ctl-infosec">{r.infosecProperties||'—'}</td>
          <td>{r.cybersecurityConceptLabel?<span className={`cmp-pill ${['IDENTIFY','PROTECT'].includes(r.cybersecurityConcept)?'is-green':'is-blue'}`}>{r.cybersecurityConceptLabel}</span>:'—'}</td>
          <td>{r.operationalCapability||'—'}</td><td>{r.securityDomainLabel||'—'}</td></tr>))}
        {!attrs.length&&<tr><td colSpan="7" className="cmp-empty">No controls yet.</td></tr>}</tbody>
      </table></div>
    </section>)}

    {addOpen&&(<Modal title="Add Annex A / custom control" subtitle="Register a new control into the live control library and SoA" onClose={()=>setAddOpen(false)}>
      <form className="cmp-form" onSubmit={saveControl}>
        <div className="cmp-form__row">
          <label>Control ID<input required value={form.controlCode} placeholder="e.g. A.8.32" onChange={(e)=>setForm({...form,controlCode:e.target.value})}/></label>
          <label>Annex A theme<select required value={form.theme} onChange={(e)=>setForm({...form,theme:e.target.value})}>
            <option value="" disabled>Choose theme</option>{THEMES.map(([v,l])=><option key={v} value={v}>{l}</option>)}</select></label>
        </div>
        <label>Control title<input required value={form.title} placeholder="e.g. Change management" onChange={(e)=>setForm({...form,title:e.target.value})}/></label>
        <div className="cmp-form__row">
          <label>Implementation status<select value={form.implementationStatus} onChange={(e)=>setForm({...form,implementationStatus:e.target.value})}>
            <option value="">Choose status</option>{STATUSES.map(([v,l])=><option key={v} value={v}>{l}</option>)}</select></label>
          <label>Control owner<input value={form.owner} placeholder="e.g. DevSecOps" onChange={(e)=>setForm({...form,owner:e.target.value})}/></label>
        </div>
        <div className="cmp-form__row">
          <label>PCI-DSS v4.0 mapping<input value={form.pciDssMapping} placeholder="e.g. Req 6.5.1" onChange={(e)=>setForm({...form,pciDssMapping:e.target.value})}/></label>
          <label>NIST CSF 2.0 mapping<input value={form.nistCsfMapping} placeholder="e.g. PR.PS-02" onChange={(e)=>setForm({...form,nistCsfMapping:e.target.value})}/></label>
        </div>
        <label>Control description &amp; guidance
          <textarea rows="3" value={form.descriptionGuidance} placeholder="Control objective and implementation guidance..." onChange={(e)=>setForm({...form,descriptionGuidance:e.target.value})}/></label>
        <div className="cmp-form__btns"><button type="button" className="cmp-btn" onClick={()=>setAddOpen(false)}>Cancel</button>
        <button type="submit" className="cmp-btn cmp-btn--primary" disabled={busy==='add'}>+ Add to catalog</button></div>
      </form></Modal>)}

    {detail&&edit&&(<Modal title={`${detail.control.controlCode} ${detail.control.title}`} onClose={()=>setDetail(null)} wide
      header={(<div className="ctl-detailhead">
        <div className="ctl-detailhead__badges"><span className="cmp-pill is-green">{detail.control.controlCode}</span>
        <span className="ctl-detailhead__theme">{detail.control.themeLabel} controls</span></div>
        <h2>{detail.control.title}</h2>
        <p className="cmp-modal__sub">Control owner: {detail.control.owner||'—'} &nbsp;•&nbsp; Last reviewed: {detail.control.lastReviewedDate||'—'}</p>
      </div>)}>
      <div className="cmp-detail ctl-detail">
        <section className="ctl-detail__card">
          <h4>Official control description &amp; guidance</h4>
          <p>{detail.control.descriptionGuidance||'—'}</p>
        </section>
        <section className="ctl-detail__card">
          <h4>Live governance &amp; SoA controls</h4>
          <div className="cmp-form__row">
            <label>Applicability<select value={edit.applicable} disabled={!canWrite} onChange={(e)=>setEdit({...edit,applicable:e.target.value})}>
              <option value="true">Applicable</option><option value="false">Excluded</option></select></label>
            <label>Implementation status<select value={edit.implementationStatus} disabled={!canWrite} onChange={(e)=>setEdit({...edit,implementationStatus:e.target.value})}>
              <option value="">Choose status</option>{STATUSES.map(([v,l])=><option key={v} value={v}>{l}</option>)}</select></label>
          </div>
          <label>Control effectiveness<select value={edit.effectiveness} disabled={!canWrite} onChange={(e)=>setEdit({...edit,effectiveness:e.target.value})}>
            <option value="">Choose effectiveness</option>
            <option value="EFFECTIVE">Effective</option><option value="PARTIALLY_EFFECTIVE">Partially Effective</option>
            <option value="NOT_EFFECTIVE">Not Effective</option></select></label>
          <label>SoA justification notes<textarea rows="2" value={edit.justificationNotes} disabled={!canWrite}
            onChange={(e)=>setEdit({...edit,justificationNotes:e.target.value})}/></label>
        </section>
        <section className="ctl-detail__card">
          <h4>Linked GRC context</h4>
          <div className="cmp-form__row">
            <div><span className="ctl-detail__label">Linked risks</span>
              <span className="cmp-pills">{(detail.control.linkedRisks||[]).map((r)=><span key={r} className="cmp-pill is-red">● {r}</span>)}
              {!detail.control.linkedRisks?.length&&<span className="cmp-muted">—</span>}</span></div>
            <div><span className="ctl-detail__label">Linked assets</span>
              <span className="cmp-pills">{(detail.control.linkedAssets||[]).map((a)=><span key={a} className="cmp-pill is-blue">{a}</span>)}
              {!detail.control.linkedAssets?.length&&<span className="cmp-muted">—</span>}</span></div>
          </div>
          <span className="ctl-detail__label">Cross-framework mappings</span>
          <span className="cmp-pills">
            {detail.control.pciDssMapping&&<span className="cmp-pill is-amber">PCI-DSS v4.0: {detail.control.pciDssMapping}</span>}
            {detail.control.nistCsfMapping&&<span className="cmp-pill is-green">NIST CSF 2.0: {detail.control.nistCsfMapping}</span>}
            {!detail.control.pciDssMapping&&!detail.control.nistCsfMapping&&<span className="cmp-muted">—</span>}
          </span>
        </section>
        <section className="ctl-detail__card">
          <h4>Evidence artifacts ({detail.evidence.length})</h4>
          {detail.evidence.map((ev)=>(<div key={ev.id} className="ctl-evrow">
            <span className="ctl-evrow__icon" aria-hidden="true">▤</span>
            <span className="ctl-evrow__main"><strong>{ev.documentName}</strong>
            <span className="cmp-muted">{ev.typeLabel||ev.type||'Document'} • Uploaded {ev.uploadedDate||'—'}</span></span>
            <span className={`cmp-pill ${ev.status==='VERIFIED'?'is-green':'is-amber'}`}>{ev.statusLabel}</span></div>))}
          {!detail.evidence.length&&<p className="cmp-muted">No evidence attached yet.</p>}
          {canWrite&&(<div className="ctl-attach">
            <input value={evName} placeholder="Document name (e.g. Audit_Proof.pdf)" aria-label="Evidence document name" onChange={(e)=>setEvName(e.target.value)}/>
            <select aria-label="Evidence type" value={evType} onChange={(e)=>setEvType(e.target.value)}>
              <option value="POLICY">Policy</option><option value="PROCEDURE">Procedure</option>
              <option value="SCREENSHOT">Screenshot</option><option value="REPORT">Report</option>
              <option value="CERTIFICATE">Certificate</option><option value="OTHER">Other</option></select>
            <button type="button" className="cmp-btn cmp-btn--primary" disabled={!evName.trim()||busy==='ev'}
              onClick={async()=>{const r=await act('ev',()=>attachEvidence(detail.control.id,{documentName:evName.trim(),type:evType}),()=>'Evidence attached.');
                if(r){setEvName('');openDetail(detail.control.id);}}}>+ Attach evidence</button>
          </div>)}
        </section>
        <div className="cmp-form__btns ctl-detail__btns">
          {canWrite?<button type="button" className="cmp-btn" disabled={busy==='cap'}
            onClick={()=>act('cap',()=>createControlCap(detail.control.id),()=>'CAP task created.')}>+ Create CAP task</button>:<span/>}
          {canWrite&&<button type="button" className="cmp-btn cmp-btn--primary" disabled={busy==='save'} onClick={saveDetail}>Save changes</button>}
        </div>
      </div></Modal>)}

    {summary&&(<Modal title="Statement of applicability (SoA) executive summary"
      subtitle="● ISO/IEC 27001:2022 audit sign-off snapshot" onClose={()=>setSummary(null)}>
      <div className="ctl-soatiles">
        <div className="ctl-soatile"><span>Applicable controls</span><strong>{summary.applicableCount} / {summary.totalControls}</strong></div>
        <div className="ctl-soatile"><span>Excluded (justified)</span><strong>{summary.excludedCount}</strong></div>
        <div className="ctl-soatile"><span>Implementation rate</span><strong>{summary.implementationRatePct}%</strong></div>
      </div>
      <section className="ctl-detail__card ctl-breakdown">
        <h4>Breakdown by Annex A theme</h4>
        {(summary.themeBreakdown||[]).map((t)=>(<div key={t.theme} className="ctl-breakdown__row">
          <span><strong>{t.code}</strong>&nbsp;&nbsp;{t.label.replace(/^A\.\d\s/,'')} controls</span>
          <span className="cmp-muted">{t.implementedCount}/{t.catalogTotal} implemented (<span className={t.excludedCount?'ctl-excluded':''}>{t.excludedCount} excluded</span>)</span></div>))}
      </section>
      <div className="ctl-callout"><span aria-hidden="true">✓</span><span>Ready for external ISO/IEC 27001:2022 certification audit sign-off<br/>(Generated {summary.generatedDate}.)</span></div>
      <div className="cmp-form__btns"><button type="button" className="cmp-btn" onClick={()=>setSummary(null)}>Cancel</button>
      <button type="button" className="cmp-btn cmp-btn--primary" disabled={busy==='soa'} onClick={()=>act('soa',downloadSoa)}>Download full SoA (CSV)</button></div>
    </Modal>)}
  </div>);
}
