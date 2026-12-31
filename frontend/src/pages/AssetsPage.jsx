import { useCallback, useEffect, useMemo, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { ASSET_WRITE_ROLES, createAsset, createBusinessService, downloadAssetCsv, getAsset, getAssetOverview, getGovernance, listAssets, listBusinessServices, listDependencies, listExposure, updateAsset } from '../services/assetApi';

const TYPES=[['SERVER_CLOUD','Servers & Cloud Hosts'],['WEB_API_APP','Web & API Applications'],['CORPORATE_ENDPOINT','Corporate Endpoints'],['NETWORK_FIREWALL','Network & Firewalls'],['MANAGED_DATABASE','Managed Databases']];
const CRIT=[['CRITICAL','Critical (Tier 1)'],['HIGH','High (Tier 2)'],['MEDIUM','Medium (Tier 3)'],['LOW','Low (Tier 4)']];
const ENVS=['PRODUCTION','STAGING','DEVELOPMENT','DR','CORPORATE'];
const STATUSES=['ACTIVE','MAINTENANCE','PLANNED','UNDER_REVIEW','RETIRED'];
const CLASS=[['PUBLIC','Public'],['INTERNAL','Internal'],['INTERNAL_RESTRICTED','Internal Restricted'],['CONFIDENTIAL','Confidential'],['HIGHLY_CONFIDENTIAL_PII','Highly Confidential (PII)'],['RESTRICTED_PCI_DSS','Restricted / PCI-DSS']];
const TABS=['Asset Inventory','Business Services','Service Dependencies','Risk & Exposure','Lifecycle & Governance'];
const dash=v=>v==null||v===''?'–':v;
const money=v=>v==null?'–':'$'+Number(v).toLocaleString('en-US');
const title=s=>s?s.toLowerCase().replace(/_/g,' ').replace(/\b\w/g,c=>c.toUpperCase()):'–';
const critClass=c=>({CRITICAL:'crit',HIGH:'high',MEDIUM:'med',LOW:'low'}[c]||'low');

function pageNumbers(page,total){if(total<=5)return Array.from({length:total},(_,i)=>i);const nums=[0,1,2];if(page>2&&page<total-1)nums.push('…',page);nums.push('…',total-1);return [...new Set(nums)];}
function CveBadge({a}){const n=a.openCveCount||0;if(!n)return <span className="as-badge as-badge--green">0 CVEs</span>;const sev=a.highestCveSeverity;const cls=sev==='CRITICAL'||sev==='HIGH'?'red':sev==='MEDIUM'?'amber':'green';return <span className={`as-badge as-badge--${cls}`}>{n} {title(sev)}</span>;}

export default function AssetsPage(){
 const {hasRole}=useAuth(); const canEdit=hasRole(...ASSET_WRITE_ROLES);
 const [tab,setTab]=useState(0); const [overview,setOverview]=useState(null); const [services,setServices]=useState([]);
 const [assets,setAssets]=useState({content:[],page:0,totalPages:0,totalElements:0});
 const [deps,setDeps]=useState([]); const [exposure,setExposure]=useState([]); const [gov,setGov]=useState(null);
 const [q,setQ]=useState(''); const [type,setType]=useState(''); const [crit,setCrit]=useState(''); const [env,setEnv]=useState(''); const [page,setPage]=useState(0);
 const [svcCrit,setSvcCrit]=useState(''); const [modal,setModal]=useState(null); const [view,setView]=useState(null);
 const [notice,setNotice]=useState(''); const [error,setError]=useState(''); const [busy,setBusy]=useState(false);

 const loadAssets=useCallback(async()=>{try{setAssets(await listAssets({q,type,criticality:crit,environment:env,page,size:6}));}catch{setError('Could not load assets.');}},[q,type,crit,env,page]);
 const loadAll=useCallback(async()=>{try{const [o,s,d,e,g]=await Promise.all([getAssetOverview(),listBusinessServices(),listDependencies(),listExposure(),getGovernance()]);setOverview(o);setServices(s);setDeps(d);setExposure(e);setGov(g);}catch{setError('Could not load asset data.');}},[]);
 useEffect(()=>{loadAll();},[loadAll]); useEffect(()=>{loadAssets();},[loadAssets]);
 const refresh=async()=>{await Promise.all([loadAll(),loadAssets()]);};

 const kpis=overview?[
  ['Total Assets',overview.totalAssets,'All cataloged items'],['Critical Assets',overview.criticalAssets,'Tier 1 business impact'],
  ['Internet-Facing',overview.internetFacingAssets,'Public perimeter exposure'],['Unmanaged',overview.unmanagedAssets,'Missing EDR / CMDB sync'],
  ['Business Services',overview.businessServicesCount,'Core revenue streams'],['Open CVE Assets',overview.openCveAssets,'Known vulnerability exposure']]:[];
 const govRows=overview?[['Ownership Assigned',overview.governance.ownershipAssigned],['Data Classification Applied',overview.governance.dataClassificationApplied],['Inventory Reviewed & Attested',overview.governance.inventoryReviewedAttested]]:[];
 const filteredServices=useMemo(()=>services.filter(s=>!svcCrit||s.criticality===svcCrit),[services,svcCrit]);

 async function openView(a){try{const d=await getAsset(a.id);setView(d.asset);}catch{setView(a);}}
 async function saveAsset(body,id){setBusy(true);try{if(id){await updateAsset(id,body);setNotice('Asset updated.');}else{const r=await createAsset(body);setNotice(`${r.code} created.`);}setModal(null);setView(null);await refresh();}catch(e){setError(e?.response?.data?.message||'Could not save asset.');}finally{setBusy(false);}}
 async function saveService(body){setBusy(true);try{const r=await createBusinessService(body);setNotice(`${r.code} created.`);setModal(null);await refresh();}catch(e){setError(e?.response?.data?.message||'Could not save service.');}finally{setBusy(false);}}

 return <div className="as-page">
  <div className="as-head"><div><h1>Assets &amp; Business Services</h1><p>Centralized asset inventory, business-service dependencies, ownership and exposure intelligence.</p></div>
   <div className="as-head__btns"><button className="a-btn" onClick={()=>downloadAssetCsv().catch(()=>setError('Export failed.'))}><svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true"><path d="M12 15V4m0 0L8 8m4-4 4 4"/><path d="M4 16v3a1 1 0 0 0 1 1h14a1 1 0 0 0 1-1v-3"/></svg> Export Inventory</button>
   {canEdit&&<><button className="a-btn" onClick={()=>setModal('service')}>+ Add Business Service</button><button className="a-btn a-btn--primary" onClick={()=>setModal('asset')}>+ Add New Asset</button></>}</div></div>
  {notice&&<p className="as-notice" role="status">{notice}</p>}{error&&<p className="as-error" role="alert">{error}</p>}
  <section className="as-kpis">{kpis.map(([l,v,s])=><article key={l} className="as-kpi"><span>{l}</span><strong>{v}</strong><small>{s}</small></article>)}</section>
  <section className="as-panels">
   <article className="as-panel"><h2>Asset Distribution by Type</h2>{overview?.distributionByType?.map(d=><div key={d.type} className="as-bar-block"><div className="as-bar-head"><span>{d.label}</span><b>{d.percentage}% ({d.count})</b></div><div className="as-bar"><i style={{width:`${d.percentage}%`}}/></div></div>)}</article>
   <article className="as-panel as-panel--criticality"><h2>Business Criticality</h2><div className="as-tiles">{CRIT.map(([k,l])=><div key={k} className={`as-tile as-tile--${critClass(k)}`}><span className={`as-dot as-dot--${critClass(k)}`}/><span className="as-tile__label">{l}</span><strong>{overview?.byCriticality?.[k]??0}</strong><small>{{CRITICAL:'Critical assets',HIGH:'High criticality',MEDIUM:'Medium criticality',LOW:'Low criticality'}[k]}</small></div>)}</div></article>
   <article className="as-panel"><h2>Asset Governance &amp; Exposure</h2>{govRows.map(([l,m])=><div key={l} className="as-bar-block"><div className="as-bar-head"><span>{l}</span><b>{m.percentage}% ({m.count}/{m.total})</b></div><div className="as-bar"><i style={{width:`${m.percentage}%`}}/></div></div>)}<p className="as-muted as-footnote">Governance metrics are based on the completeness of asset records, automated discovery sync, and quarterly GRC review schedules.</p></article>
  </section>
  <nav className="as-tabs" aria-label="Assets sections">{TABS.map((t,i)=><button key={t} className={tab===i?'active':''} onClick={()=>setTab(i)}>{tab===i&&<span className="as-dot as-dot--low"/>}{t}</button>)}</nav>

  {tab===0&&<>
   <section className="as-panel as-filter-panel">
   <div className="as-filters"><span className="as-search"><svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true"><circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/></svg><input type="search" aria-label="Search assets" placeholder="Search name, ID, owner, IP, or service..." value={q} onChange={e=>{setQ(e.target.value);setPage(0);}}/></span>
    <select aria-label="Asset type" value={type} onChange={e=>{setType(e.target.value);setPage(0);}}><option value="">All Asset Types</option>{TYPES.map(([v,l])=><option key={v} value={v}>{l}</option>)}</select>
    <select aria-label="Criticality" value={crit} onChange={e=>{setCrit(e.target.value);setPage(0);}}><option value="">All Criticality</option>{CRIT.map(([v,l])=><option key={v} value={v}>{l}</option>)}</select>
    <select aria-label="Environment" value={env} onChange={e=>{setEnv(e.target.value);setPage(0);}}><option value="">All Environments</option>{ENVS.map(v=><option key={v} value={v}>{title(v)}</option>)}</select>
    <button className="a-btn as-reset" onClick={()=>{setQ('');setType('');setCrit('');setEnv('');setPage(0);}}><svg viewBox="0 0 24 24" width="19" height="19" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M3.5 4.5h15l-5.7 6.8v5.2l-3.6 1.8v-7L3.5 4.5Z"/><circle cx="17.5" cy="17.5" r="4.2" fill="#081a2e"/><path d="m15.9 15.9 3.2 3.2m0-3.2-3.2 3.2"/></svg> Reset</button></div>
   </section>
   <section className="as-panel as-table-panel">
   <div className="as-table-wrap"><table className="as-table"><thead><tr>{['ASSET ID / NAME','TYPE / CATEGORY','LOCATION','BUSINESS SERVICE','OWNER / DEPT','ASSET STATUS','ASSET VALUATION','DATA CLASSIFICATION','EXPOSURE','OPEN CVES','ACTION'].map(h=><th key={h}>{h}</th>)}</tr></thead>
   <tbody>{assets.content.map(a=><tr key={a.id}><td><span className="as-code">{a.code}</span><br/>{a.name}</td><td>{a.assetTypeLabel}<br/><small>{a.category}</small></td><td>{dash(a.location)}</td><td>{dash(a.businessServiceName)}</td><td>{dash(a.owner)}<br/><small>{dash(a.department)}</small></td>
    <td><span className={`as-pill as-pill--${a.status==='ACTIVE'?'green':a.status==='MAINTENANCE'?'amber':'grey'}`}>● {title(a.status)}</span></td><td>{money(a.valuationUsd)}</td><td>{dash(a.dataClassificationLabel)}</td><td>{a.internetFacing?'Internet-facing':'Internal Only'}</td><td><CveBadge a={a}/></td>
    <td><button className="as-eye" aria-label={`View ${a.code}`} onClick={()=>openView(a)}><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" strokeWidth="1.8" aria-hidden="true"><path d="M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12Z"/><circle cx="12" cy="12" r="3"/></svg></button></td></tr>)}
    {!assets.content.length&&<tr><td colSpan="11">No assets match.</td></tr>}</tbody></table></div>
   <div className="as-pager"><span className="as-showing">Showing <b>{assets.content.length}</b> of <b>{assets.totalElements}</b> registered enterprise assets</span>
    <span className="as-pager__btns"><button disabled={page<=0} onClick={()=>setPage(page-1)}>‹ Previous</button>{pageNumbers(page,assets.totalPages||1).map((n,i)=>n==='…'?<span key={'e'+i} className="as-ellipsis">...</span>:<button key={n} className={n===page?'active':''} onClick={()=>setPage(n)}>{n+1}</button>)}<button disabled={page>=(assets.totalPages||1)-1} onClick={()=>setPage(page+1)}>Next ›</button></span></div>
   </section></>}

  {tab===1&&<><div className="as-tab-head"><div><h2>Business Service Catalogue</h2><p>Business capabilities and the technical assets that enable them</p></div>
   <select aria-label="Service criticality" value={svcCrit} onChange={e=>setSvcCrit(e.target.value)}><option value="">All Service Criticalities</option>{CRIT.map(([v,l])=><option key={v} value={v}>{l}</option>)}</select></div>
   <div className="as-svc-grid">{filteredServices.map(s=><article key={s.id} className="as-svc">
    <div className="as-svc__top"><h3>{s.name}</h3><span className={`as-pill as-pill--${critClass(s.criticality)==='crit'?'red':critClass(s.criticality)==='high'?'orange':'amber'}`}>{title(s.criticality)}</span></div>
    <p className="as-svc__code">{s.code} · {dash(s.businessUnit)}</p>
    <p className="as-svc__desc">{dash(s.description)}</p>
    <div className="as-svc__meta">
     <div><span>Business Owner</span><b>{dash(s.owner)}</b></div>
     <div><span>Supporting Assets</span><b>{s.supportingAssetsCount} assets</b></div>
     <div><span>Availability</span><b>{dash(s.availabilityTarget)}</b></div>
     <div><span>Service Status</span><b className="as-teal">{s.status==='ACTIVE'?'Active (sample)':title(s.status)}</b></div>
    </div></article>)}
    {!filteredServices.length&&<p className="as-muted">No business services.</p>}</div></>}

  {tab===2&&<><section className="as-panel as-dep-panel"><h2>Business Service Dependency Mapping</h2>
   <p className="as-muted as-sub">Illustrative relationship view. Relationships should be validated using architecture records, CMDB data and service-owner confirmation.</p>
   <div className="as-dep-map">
    {deps.length?<>
    <div className="as-dep-col">{[...new Map(deps.map(d=>[d.assetCode,[d.assetName,`${d.assetCode} · ${dash(d.relationship)}`]])).values()].slice(0,3).map(([n,s])=><div key={n} className="as-node"><b>{n}</b><small>{s}</small></div>)}</div>
    <div className="as-supports"><svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M7 7h11m0 0-3-3m3 3-3 3M17 17H6m0 0 3 3m-3-3 3-3"/></svg><span>Supports</span></div>
    <div className="as-dep-col">{[...new Map(deps.map(d=>[d.businessServiceName,[d.businessServiceName,`${dash(d.businessServiceCode)} · ${title(d.criticality)} business service`]])).values()].slice(0,3).map(([n,s])=><div key={n} className="as-node"><b>{n}</b><small>{s}</small></div>)}</div>
   <p className="as-callout"><b>Example dependency chain:</b> Customer checkout → Public Web Application → Payment API → Application Server → Payment Database. A confirmed outage or compromise may affect payment processing. Validate each dependency before using it for formal risk decisions.</p></>:<p className="as-muted as-dep-empty">No service dependencies yet. Dependencies appear here once assets are mapped to business services.</p>}</div></section>
   <section className="as-panel as-dep-panel as-mt"><h2>Service Dependency Register</h2><p className="as-muted as-sub">Formal relationships between business services and supporting digital assets.</p>
   <div className="as-table-wrap"><table className="as-table as-dep-table"><thead><tr>{['Business Service','Supporting Asset','Relationship','Criticality'].map(h=><th key={h}>{h}</th>)}</tr></thead>
   <tbody>{deps.map(d=><tr key={d.id}><td>{d.businessServiceName}</td><td>{d.assetName}</td><td>{dash(d.relationship)}</td><td><span className={`as-wide-badge as-wide-badge--${critClass(d.criticality)}`}>{title(d.criticality)}</span></td></tr>)}
   {!deps.length&&<tr><td colSpan="4">No service dependencies yet.</td></tr>}</tbody></table></div></section></>}

  {tab===3&&<><div className="as-tab-head"><div><h2>Asset Risk &amp; Exposure Overview</h2><p>Connect technical findings to asset context and business-service impact.</p></div></div>
   <section className="as-panel as-table-panel">
   <div className="as-table-wrap"><table className="as-table"><thead><tr>{['Asset / Finding','Technical Exposure','Business Context','Priority'].map(h=><th key={h}>{h}</th>)}</tr></thead>
   <tbody>{exposure.map(e=><tr key={e.assetId}><td>{e.assetName}<br/><small>{e.assetCode} · {dash(e.findingHighlight)}</small></td><td>{dash(e.technicalExposure)}</td><td>{dash(e.businessContext)}</td>
   <td><span className={`as-wide-badge as-wide-badge--${critClass(e.priority)}`}>{title(e.priority)}</span></td></tr>)}
   {!exposure.length&&<tr><td colSpan="4">No exposure items.</td></tr>}</tbody></table></div></section>
   <p className="as-callout as-mt">Risk priority shown here is illustrative. A production implementation should calculate business risk using documented methodology, asset criticality, exploitability, exposure, data sensitivity, control effectiveness and validated service dependencies. CVSS severity alone is not enterprise business risk.</p></>}

  {tab===4&&<><div className="as-tab-head"><h2>Asset Lifecycle &amp; Governance</h2><span className="as-policy">Policy Reference: {gov?.policyReference||'ISO-27001-A.8.1'}</span></div>
   <section className="as-life-grid">
    <article className="as-panel"><h2>Lifecycle Stages</h2><ul className="as-stages">{(gov?.lifecycleStages?.length?gov.lifecycleStages:[
     {stage:'REQUESTED',label:'Requested / Planned',description:'Business need, sponsor and budget recorded'},
     {stage:'ACQUIRED',label:'Acquired / Provisioned',description:'Asset ID, owner, configuration and supplier captured'},
     {stage:'IN_SERVICE',label:'In Service',description:'Classification, service mapping and control baseline maintained'},
     {stage:'UNDER_REVIEW',label:'Under Review / Maintenance',description:'Periodic reassessment, patching and ownership validation'},
     {stage:'RETIRED',label:'Retired / Disposed',description:'Access revoked, data securely disposed and record retained'}]).map(s=><li key={s.stage}><span className="as-dot as-dot--low"/><div><b>{s.label}</b><p>{s.description}</p></div></li>)}</ul></article>
    <article className="as-panel"><h2>Governance Checklist</h2>
     {[['Named asset owner',gov?.checklist?.ownershipAssigned],['Business service mapped',gov?.checklist?.businessServiceMapped],['Data classification assigned',gov?.checklist?.dataClassificationApplied],['Review date current',gov?.checklist?.inventoryReviewedAttested]].map(([l,m])=>m&&<div key={l} className="as-bar-block"><div className="as-bar-head"><span>{l}</span><b>{m.count} / {m.total}</b></div><div className="as-bar"><i style={{width:`${m.percentage}%`}}/></div></div>)}
     <p className="as-callout"><b>Suggested governance rules:</b> assign an accountable owner, classify information, map critical assets to services, define review frequency, record lifecycle status and preserve change history.</p></article>
   </section>
   <section className="as-panel as-mt"><h2>Recommended Asset Record Fields</h2>
    <div className="as-fields-grid">{[['IDENTIFICATION','Asset ID, name, type, description'],['OWNERSHIP','Owner, custodian, department'],['TECHNICAL CONTEXT','Hostname, IP, OS, product/version'],['BUSINESS CONTEXT','Service, criticality, RTO / RPO'],['INFORMATION','Classification, sensitivity, location'],['SECURITY CONTEXT','Exposure, CVEs, risks, controls']].map(([l,v])=><div key={l} className="as-field-card"><span>{l}</span><b>{v}</b></div>)}</div>
   </section></>}

  {modal==='asset'&&<AssetForm services={services} busy={busy} onClose={()=>setModal(null)} onSave={b=>saveAsset(b)}/>}
  {modal==='edit'&&view&&<AssetForm services={services} busy={busy} asset={view} onClose={()=>setModal(null)} onSave={b=>saveAsset(b,view.id)}/>}
  {modal==='service'&&<ServiceForm busy={busy} onClose={()=>setModal(null)} onSave={saveService}/>}
  {view&&modal!=='edit'&&<div className="as-overlay" role="dialog" aria-modal="true" aria-label="View asset"><div className="as-modal as-modal--view">
   <button className="as-x" aria-label="Close" onClick={()=>setView(null)}>×</button>
   <div className="as-modal__head"><h2>{view.name} <span className={`as-pill as-pill--${view.status==='ACTIVE'?'green':view.status==='MAINTENANCE'?'amber':'grey'}`}>{title(view.status)}</span> <span className={`as-pill as-pill--${critClass(view.criticality)==='crit'?'red':critClass(view.criticality)==='high'?'orange':'amber'}`}>{view.criticalityLabel}</span></h2>
   <p className="as-muted">Asset Identifier: {view.code}</p></div>
   <div className="as-view-grid">
    <div className="as-view-card"><h3>Classification &amp; Custody</h3><dl><dt>Asset ID</dt><dd>{view.code}</dd><dt>Type</dt><dd>{view.assetTypeLabel}</dd><dt>Category</dt><dd>{view.category}</dd><dt>Designated Owner</dt><dd>{dash(view.owner)}</dd><dt>Department</dt><dd>{dash(view.department)}</dd></dl></div>
    <div className="as-view-card"><h3>Infrastructure &amp; Value</h3><dl><dt>Location</dt><dd>{dash(view.location)}</dd><dt>Status</dt><dd className="as-green">{title(view.status)}</dd><dt>Asset Valuation</dt><dd>{view.valuationUsd==null?'–':money(view.valuationUsd)+' USD'}</dd><dt>Criticality</dt><dd className={critClass(view.criticality)==='crit'?'as-red':''}>{view.criticalityLabel}</dd><dt>Data Classification</dt><dd>{dash(view.dataClassificationLabel)}</dd></dl></div>
    <div className="as-view-card"><h3>Perimeter &amp; Telemetry</h3><dl><dt>Environment</dt><dd>{title(view.environment)}</dd><dt>Hostname / IP</dt><dd>{dash(view.hostnameOrIp)}</dd><dt>Internet Exposure</dt><dd>{view.internetFacing?'Yes (Public Gateway Route)':'No (Internal Only)'}</dd><dt>Business Service</dt><dd>{dash(view.businessServiceName)}</dd><dt>Open Vulnerabilities</dt><dd><CveBadge a={view}/></dd></dl></div>
   </div>
   <div className="as-modal__foot"><button className="a-btn" onClick={()=>setView(null)}>Close</button>
   {canEdit&&<button className="a-btn a-btn--primary" onClick={()=>setModal('edit')}><svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true"><path d="M17 3a2.8 2.8 0 1 1 4 4L8 20l-5 1 1-5L17 3Z"/></svg> Edit Asset</button>}</div>
  </div></div>}
 </div>;
}

function AssetForm({services,busy,onClose,onSave,asset}){
 const [f,setF]=useState(asset?{name:asset.name,assetType:asset.assetType,category:asset.category,status:asset.status,owner:asset.owner||'',department:asset.department||'',location:asset.location||'',valuationUsd:asset.valuationUsd??'',criticality:asset.criticality,businessServiceId:asset.businessServiceId??'',dataClassification:asset.dataClassification||'',environment:asset.environment,hostnameOrIp:asset.hostnameOrIp||'',internetFacing:asset.internetFacing,description:asset.description||''}
 :{name:'',assetType:'',category:'',status:'',owner:'',department:'',location:'',valuationUsd:'',criticality:'',businessServiceId:'',dataClassification:'',environment:'',hostnameOrIp:'',internetFacing:false,description:''});
 const set=(k,v)=>setF(s=>({...s,[k]:v}));
 const submit=e=>{e.preventDefault();onSave({...f,valuationUsd:f.valuationUsd===''?null:Number(f.valuationUsd),businessServiceId:f.businessServiceId===''?null:Number(f.businessServiceId),status:f.status||null,dataClassification:f.dataClassification||null});};
 return <div className="as-overlay" role="dialog" aria-modal="true"><form className="as-modal as-modal--wide" onSubmit={submit}>
  <button type="button" className="as-x" aria-label="Close" onClick={onClose}>×</button>
  <div className="as-modal__head"><h2>{asset?'Edit Asset':'Register New Asset'}</h2><p className="as-muted">Add a physical, cloud, or logical asset to the enterprise GRC inventory.</p></div>
  <div className="as-form-grid">
   <label>Asset ID (Auto-generated)<input disabled value={asset?asset.code:'Auto-generated'}/></label>
   <label className="span2">Asset Name<input required placeholder="e.g. Auth-Token-Broker-Prod" value={f.name} onChange={e=>set('name',e.target.value)}/></label>
   <label>Asset Type<select required value={f.assetType} onChange={e=>set('assetType',e.target.value)}><option value="">Choose asset type</option>{TYPES.map(([v,l])=><option key={v} value={v}>{l}</option>)}</select></label>
   <label>Asset Category<input required placeholder="e.g. Identity Management" value={f.category} onChange={e=>set('category',e.target.value)}/></label>
   <label>Asset Status<select value={f.status} onChange={e=>set('status',e.target.value)}><option value="">Choose status</option>{STATUSES.map(v=><option key={v} value={v}>{title(v)}</option>)}</select></label>
   <label>Primary Asset Owner<input placeholder="e.g. Jane Doe (Security Lead)" value={f.owner} onChange={e=>set('owner',e.target.value)}/></label>
   <label>Business Department<input placeholder="e.g. Infrastructure & Core Sec" value={f.department} onChange={e=>set('department',e.target.value)}/></label>
   <label>Location / Region<input placeholder="e.g. AWS us-east-2" value={f.location} onChange={e=>set('location',e.target.value)}/></label>
   <label>Asset Valuation ($ USD)<input type="number" min="0" placeholder="e.g. 1500000" value={f.valuationUsd} onChange={e=>set('valuationUsd',e.target.value)}/></label>
   <label>Business Criticality<select required value={f.criticality} onChange={e=>set('criticality',e.target.value)}><option value="">Choose criticality</option>{CRIT.map(([v,l])=><option key={v} value={v}>{l}</option>)}</select></label>
   <label>Mapped Business Service<select value={f.businessServiceId} onChange={e=>set('businessServiceId',e.target.value)}><option value="">Choose business service</option>{services.map(s=><option key={s.id} value={s.id}>{s.name}</option>)}</select></label>
   <label>Data Classification<select value={f.dataClassification} onChange={e=>set('dataClassification',e.target.value)}><option value="">Choose classification</option>{CLASS.map(([v,l])=><option key={v} value={v}>{l}</option>)}</select></label>
   <label>Environment<select required value={f.environment} onChange={e=>set('environment',e.target.value)}><option value="">Choose environment</option>{ENVS.map(v=><option key={v} value={v}>{title(v)}</option>)}</select></label>
   <label>Hostname / IP Address<input placeholder="e.g. auth-broker.int.truvia.net" value={f.hostnameOrIp} onChange={e=>set('hostnameOrIp',e.target.value)}/></label>
   <fieldset><legend>Internet Exposure</legend><label className="as-radio"><input type="radio" name="exp" checked={!f.internetFacing} onChange={()=>set('internetFacing',false)}/> No (Internal Only)</label>
   <label className="as-radio"><input type="radio" name="exp" checked={f.internetFacing} onChange={()=>set('internetFacing',true)}/> Yes (Public/Gateway)</label></fieldset>
   <label className="span3">Asset Description &amp; Scope<textarea placeholder="Brief technical context, service architecture role, and data handling requirements..." value={f.description} onChange={e=>set('description',e.target.value)}/></label>
  </div>
  <div className="as-modal__foot"><button type="button" className="a-btn" onClick={onClose}>Close</button><button className="a-btn a-btn--primary" disabled={busy}>Save Asset</button></div>
 </form></div>;
}

function ServiceForm({busy,onClose,onSave}){
 const [f,setF]=useState({name:'',owner:'',businessUnit:'',criticality:'',availabilityTarget:'',description:''});
 const set=(k,v)=>setF(s=>({...s,[k]:v}));
 return <div className="as-overlay" role="dialog" aria-modal="true"><form className="as-modal" onSubmit={e=>{e.preventDefault();onSave(f);}}>
  <button type="button" className="as-x" aria-label="Close" onClick={onClose}>×</button>
  <div className="as-modal__head"><h2>Create Business Service</h2><p className="as-muted">Define a business capability or revenue stream mapping multiple underlying assets.</p></div>
  <div className="as-form-grid as-form-grid--2">
   <label>Service ID<input disabled value="Auto-generated"/></label>
   <label>Service Name<input required placeholder="e.g. Automated Claims Clearing" value={f.name} onChange={e=>set('name',e.target.value)}/></label>
   <label>Business Service Owner<input required placeholder="e.g. Victoria Sterling (VP Product)" value={f.owner} onChange={e=>set('owner',e.target.value)}/></label>
   <label>Business Unit / Department<input required placeholder="e.g. Merchant Settlements" value={f.businessUnit} onChange={e=>set('businessUnit',e.target.value)}/></label>
   <label>Criticality Tier<select required value={f.criticality} onChange={e=>set('criticality',e.target.value)}><option value="">Choose criticality tier</option>{[['CRITICAL','Tier 1 - Mission Critical'],['HIGH','Tier 2 - Business Critical'],['MEDIUM','Tier 3 - Business Important'],['LOW','Tier 4 - Supporting']].map(([v,l])=><option key={v} value={v}>{l}</option>)}</select></label>
   <label>Availability Target / SLA<input required placeholder="e.g. 99.99% Uptime, RTO < 1h" value={f.availabilityTarget} onChange={e=>set('availabilityTarget',e.target.value)}/></label>
   <label className="span2">Business Purpose &amp; Impact Description<textarea placeholder="Explain customer impact, regulatory scope, and direct financial exposure if this service suffers downtime or security compromise..." value={f.description} onChange={e=>set('description',e.target.value)}/></label>
  </div>
  <div className="as-modal__foot"><button type="button" className="a-btn" onClick={onClose}>Close</button><button className="a-btn a-btn--primary" disabled={busy}>Save Service</button></div>
 </form></div>;
}
