import { useCallback, useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { RISK_WRITE_ROLES, createRisk, deleteRisk, downloadRiskCsv, updateRisk } from '../services/riskService';
import { addRiskComment, assignRisk, getAiCorrelation, getRiskDetail, getRiskRegister, resolveRisk } from '../services/riskRegisterApi.jsx';
import Alert from '../components/Alert';
import Button from '../components/Button';
import Spinner from '../components/Spinner';
import RiskFormModal from '../components/risk/RiskFormModal';
import { ArrowLeftIcon, CheckCircleIcon, ExportIcon, EyeIcon, FolderChartIcon, PencilIcon, PlusIcon, RefreshIcon, ResetIcon, SearchIcon, SparkIcon, TrashIcon, WarningTriangleIcon } from '../admin/icons';
import { SampleTag } from '../components/risk/RiskBits';
import { LEVELS, LEVEL_LABELS, STATUSES, STATUS_LABELS, TREATMENTS, TREATMENT_LABELS } from '../utils/risk';

const dash = (v) => (v === null || v === undefined || v === '' ? '–' : v);
const pct = (v) => `${Number(v || 0).toFixed(1).replace(/\.0$/, '')}%`;
const money = (v) => (v == null || v === '' ? '–' : `$${Number(v).toLocaleString()}`);

function LevelPill({ level }) {
  if (!level) return '–';
  return <span className={`rr-level rr-level--${level.toLowerCase()}`}><span aria-hidden="true">●</span> {LEVEL_LABELS[level] || level}</span>;
}
function ScoreBadgeCell({ score, level }) {
  return <span className={`rr-score-cell rr-score-cell--${String(level || '').toLowerCase()}`}>{score}</span>;
}
function StatusPill({ status }) {
  return <span className={`rr-status rr-status--${String(status || '').toLowerCase()}`}><span aria-hidden="true">●</span> {STATUS_LABELS[status] || dash(status)}</span>;
}
function EffectivenessPill({ risk }) {
  const label = risk.controlEffectivenessLabel || risk.controlEffectiveness;
  if (!label) return '–';
  const tone = String(risk.controlEffectiveness || label).toLowerCase().includes('partial') ? 'partial' : String(risk.controlEffectiveness || label).toLowerCase().includes('ineffective') ? 'ineffective' : 'effective';
  return <span className={`rr-effectiveness rr-effectiveness--${tone}`}>{label}</span>;
}

function DetailItem({ label, children, wide }) {
  return <div className={`rr-detail-item${wide ? ' rr-detail-item--wide' : ''}`}><span>{label}</span><strong>{children}</strong></div>;
}

function RiskView({ detail, canEdit, onBack, onEdit, onDelete, onResolve, onAssign, onComment, busy }) {
  const risk = detail.risk;
  const [panel, setPanel] = useState('');
  const [owner, setOwner] = useState(risk.owner || '');
  const [actionOwner, setActionOwner] = useState(risk.actionOwner || '');
  const [comment, setComment] = useState('');
  useEffect(() => { setOwner(risk.owner || ''); setActionOwner(risk.actionOwner || ''); }, [risk]);
  return (
    <section className="page page--wide rr-page" aria-labelledby="risk-view-title">
      <header className="rr-view-head">
        <div className="rr-view-title">
          <div><button type="button" className="rr-back-link" onClick={onBack}><ArrowLeftIcon /> Back to Risk Register</button><h1 id="risk-view-title" className="page__title">Risk: {risk.title}</h1><p className="rr-view-meta"><span className={`rr-level rr-level--${String(risk.inherentLevel || '').toLowerCase()}`}><span aria-hidden="true">●</span> Inherent: {LEVEL_LABELS[risk.inherentLevel] || risk.inherentLevel}</span></p></div>
        </div>
        {canEdit && <div className="dash-actions"><button type="button" className="a-btn" onClick={() => onEdit(risk)}><PencilIcon /> Edit</button><button type="button" className="a-btn rr-btn-danger" onClick={() => onDelete(risk)}><TrashIcon /> Delete</button></div>}
      </header>

      <div className="card panel rr-card"><h2>Risk Identification &amp; Detection Information</h2><div className="rr-detail-grid rr-detail-grid--figma">
        <DetailItem label="Risk ID:">{risk.code}</DetailItem><DetailItem label="Risk Title:">{dash(risk.title)}</DetailItem>
        <DetailItem label="Domain / Category:">{dash(risk.category)}</DetailItem><DetailItem label="Risk Owner:">{dash(risk.owner)}</DetailItem>
        <DetailItem label="Threat Source:">{dash(risk.threatSource)}</DetailItem><DetailItem label="Detection Source:">{dash(risk.detectionSource)}</DetailItem>
        <DetailItem label="Affected Asset:">{dash(risk.affectedAsset)}</DetailItem><span aria-hidden="true" />
        <DetailItem label="Description & Threat Vector:" wide>{dash(risk.description)}</DetailItem>
      </div></div>

      <div className="card panel rr-card"><h2>Risk Assessment Scores</h2><div className="rr-score-grid">
        <div className="rr-score-box"><div className="rr-score-box__head"><span>INHERENT ASSESSMENT</span><span className={`rr-level rr-level--${String(risk.inherentLevel || '').toLowerCase()}`}>{LEVEL_LABELS[risk.inherentLevel]} (Score: {risk.inherentScore})</span></div><p>Likelihood: {risk.likelihood} <span className="rr-score-sep">|</span> Impact: {risk.impact} <span className="rr-score-sep">|</span> Score: <b className={`rr-text-${String(risk.inherentLevel || '').toLowerCase()}`}>{risk.inherentScore}</b></p></div>
        <div className="rr-score-box"><div className="rr-score-box__head"><span>RESIDUAL ASSESSMENT</span><span className={`rr-level rr-level--${String(risk.residualLevel || '').toLowerCase()}`}>{LEVEL_LABELS[risk.residualLevel]} (Score: {risk.residualScore})</span></div><p>Likelihood: {risk.residualLikelihood} <span className="rr-score-sep">|</span> Impact: {risk.residualImpact} <span className="rr-score-sep">|</span> Score: <b className={`rr-text-${String(risk.residualLevel || '').toLowerCase()}`}>{risk.residualScore}</b></p></div>
      </div></div>

      <div className="card panel rr-card"><h2>Existing Controls &amp; Effectiveness</h2><div className="rr-detail-grid">
        <DetailItem label="Existing Controls" wide>{dash(risk.existingControls)}</DetailItem>
        <DetailItem label="Control Effectiveness">{risk.controlEffectivenessLabel || dash(risk.controlEffectiveness)}</DetailItem>
      </div></div>

      <div className="card panel rr-card"><h2>Treatment &amp; Mitigation Plan</h2><div className="rr-detail-grid">
        <DetailItem label="Response Strategy">{TREATMENT_LABELS[risk.treatment] || dash(risk.treatment)}</DetailItem>
        <DetailItem label="Action Plan ID">{dash(risk.actionPlanId)}</DetailItem>
        <DetailItem label="Action Owner">{dash(risk.actionOwner)}</DetailItem>
        <DetailItem label="Risk Status"><StatusPill status={risk.status} /></DetailItem>
        <DetailItem label="Target Date">{dash(risk.treatmentDueDate)}</DetailItem>
        <DetailItem label="Review Schedule">{dash(risk.reviewFrequencyLabel || risk.reviewFrequency)}{risk.nextReviewDate ? ` (Next: ${risk.nextReviewDate})` : ''}</DetailItem>
        <DetailItem label="Mitigation Summary" wide>{dash(risk.mitigationSummary)}</DetailItem>
        <DetailItem label="Notes / Comments" wide>{dash(risk.notes)}</DetailItem>
      </div></div>

      <div className="card panel rr-card rr-ai-recs"><h2 className="rr-ai-recs__title"><span className="rr-ai-recs__icon"><SparkIcon /></span> AI Recommendations</h2>
        {detail.aiRecommendations?.length ? <ul className="rr-ai-recs__list">{detail.aiRecommendations.map((r) => <li key={r}>{r}</li>)}</ul> : <p className="muted">No AI recommendations returned for this risk.</p>}
      </div>

      <div className="rr-view-actions">
        {canEdit && <button type="button" className="a-btn a-btn--primary" disabled={busy || risk.status === 'CLOSED'} onClick={onResolve}>Mark as Resolved</button>}
        {canEdit && <button type="button" className="a-btn" onClick={() => setPanel(panel === 'assign' ? '' : 'assign')}>Assign to Team</button>}
        <button type="button" className="a-btn" onClick={() => setPanel(panel === 'comment' ? '' : 'comment')}>Add Comment</button>
      </div>

      {panel && <div className="card panel rr-card">
        {panel === 'comment' && (detail.comments?.length ? <ul className="rr-comments">{detail.comments.map((c) => <li key={c.id}><strong>{c.authorName}</strong><span>{c.body}</span><small>{c.createdAt ? new Date(c.createdAt).toLocaleString() : ''}</small></li>)}</ul> : <p className="muted">No comments yet.</p>)}
        {panel === 'assign' && canEdit && <form className="rr-inline-form" onSubmit={(e) => { e.preventDefault(); onAssign(owner, actionOwner); }}><label>Risk Owner<input className="text-input" value={owner} onChange={(e) => setOwner(e.target.value)} required /></label><label>Action Owner<input className="text-input" value={actionOwner} onChange={(e) => setActionOwner(e.target.value)} /></label><button className="a-btn a-btn--primary" disabled={busy}>Save Assignment</button></form>}
        {panel === 'comment' && <form className="rr-inline-form" onSubmit={async (e) => { e.preventDefault(); if (await onComment(comment)) setComment(''); }}><label className="rr-inline-form__wide">Comment<textarea className="text-input text-input--area" value={comment} onChange={(e) => setComment(e.target.value)} required maxLength={2000} /></label><button className="a-btn a-btn--primary" disabled={busy || !comment.trim()}>Post Comment</button></form>}
      </div>}
    </section>
  );
}

export default function RisksPage() {
  const { hasRole } = useAuth();
  const canEdit = hasRole(...RISK_WRITE_ROLES);
  const [params, setParams] = useSearchParams();
  const [state, setState] = useState({ status: 'loading', risks: [], kpis: null, total: 0, totalPages: 0, error: '' });
  const [editing, setEditing] = useState(null);
  const [deleting, setDeleting] = useState(null);
  const [detail, setDetail] = useState(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [notice, setNotice] = useState('');
  const [exporting, setExporting] = useState(false);
  const [busy, setBusy] = useState(false);
  const [selected, setSelected] = useState(() => new Set());
  const [ai, setAi] = useState(null);
  const [aiPanel, setAiPanel] = useState('');

  const q = params.get('q') || '';
  const inherentLevel = params.get('level') || '';
  const statusFilter = params.get('status') || '';
  const treatment = params.get('treatment') || '';
  const page = Math.max(0, Number(params.get('page') || 0));

  const setParam = (key, value, resetPage = true) => {
    const next = new URLSearchParams(params);
    if (value) next.set(key, value); else next.delete(key);
    if (resetPage) next.delete('page');
    setParams(next, { replace: true });
  };

  const load = useCallback(async () => {
    try {
      const data = await getRiskRegister({ q, inherentLevel, status: statusFilter, treatment, page, size: 10 });
      setState({ status: 'ready', risks: data.content || [], kpis: data.kpis, total: data.totalElements || 0, totalPages: data.totalPages || 0, error: '' });
    } catch (err) {
      setState((s) => ({ ...s, status: s.risks.length ? 'ready' : 'error', error: err.message || 'Could not load the risk register.' }));
    }
  }, [q, inherentLevel, statusFilter, treatment, page]);

  useEffect(() => { load(); }, [load]);
  useEffect(() => { getAiCorrelation().then(setAi).catch(() => setAi({ identifiedVectors: 0, headline: '', attackPaths: [], unavailable: true })); }, []);

  const kpis = state.kpis || {};
  const latest = state.risks.map((r) => r.updatedAt).filter(Boolean).sort().at(-1);
  const hasSample = state.risks.some((r) => r.sample);

  async function openRisk(risk) {
    setDetailLoading(true); setNotice('');
    try { setDetail(await getRiskDetail(risk.id)); }
    catch (err) { setDetail({ risk, aiRecommendations: [], comments: [] }); setNotice(err.message || 'Full risk detail could not be loaded.'); }
    finally { setDetailLoading(false); }
  }
  async function refreshDetail(id) { try { setDetail(await getRiskDetail(id)); } catch { /* keep current detail */ } }

  async function save(body) {
    if (editing === 'new') { const created = await createRisk(body); setNotice(`${created.code} created.`); }
    else { const updated = await updateRisk(editing.id, body); setNotice(`${updated.code} saved.`); if (detail?.risk.id === updated.id) await refreshDetail(updated.id); }
    setEditing(null); await load();
  }
  async function remove() {
    setBusy(true);
    try { await deleteRisk(deleting.id); setNotice(`${deleting.code} deleted.`); setDeleting(null); setEditing(null); setDetail(null); await load(); }
    catch (err) { setNotice(err.message || 'The risk could not be deleted.'); }
    finally { setBusy(false); }
  }
  async function exportCsv() {
    setExporting(true);
    try { await downloadRiskCsv(); } catch (err) { setState((s) => ({ ...s, error: err.message || 'Export failed.' })); } finally { setExporting(false); }
  }
  async function act(fn, message) {
    setBusy(true);
    try { await fn(); if (message) setNotice(message); await refreshDetail(detail.risk.id); await load(); return true; }
    catch (err) { setNotice(err.message || 'The action could not be completed.'); return false; }
    finally { setBusy(false); }
  }

  const toggle = (id) => setSelected((s) => { const n = new Set(s); if (n.has(id)) n.delete(id); else n.add(id); return n; });
  const allSelected = state.risks.length > 0 && state.risks.every((r) => selected.has(r.id));

  const modal = editing && <RiskFormModal risk={editing === 'new' ? null : editing} canEdit={canEdit} onClose={() => setEditing(null)} onSave={save} onDelete={() => setDeleting(editing)} />;
  const deleteModal = deleting && (
    <div className="modal-overlay" role="dialog" aria-modal="true" aria-labelledby="delete-risk-title">
      <div className="modal-card rr-delete-modal">
        <h2 id="delete-risk-title">Are you sure you want to delete this risk ?</h2>
        <div className="rr-delete-meta"><span>Risk: {deleting.title}</span><span className={`rr-level rr-level--${String(deleting.inherentLevel || '').toLowerCase()}`}>Inherent: {LEVEL_LABELS[deleting.inherentLevel] || deleting.inherentLevel}</span></div>
        <div className="rr-delete-actions"><button type="button" className="a-btn" onClick={() => setDeleting(null)} disabled={busy}>Cancel</button><button type="button" className="a-btn rr-btn-delete" onClick={remove} disabled={busy}>{busy ? 'Deleting…' : 'Delete'}</button></div>
      </div>
    </div>
  );

  if (detailLoading) return <section className="page page--wide rr-page"><div className="card--center"><Spinner size={24} label="Loading risk" /></div></section>;
  if (detail) return <>{notice && <div className="rr-floating-notice"><Alert variant="success">{notice}</Alert></div>}<RiskView detail={detail} canEdit={canEdit} busy={busy} onBack={() => setDetail(null)} onEdit={setEditing} onDelete={setDeleting} onResolve={() => act(() => resolveRisk(detail.risk.id), `${detail.risk.code} resolved.`)} onAssign={(owner, actionOwner) => act(() => assignRisk(detail.risk.id, { owner, actionOwner }), 'Risk assignment saved.')} onComment={(body) => act(() => addRiskComment(detail.risk.id, body), 'Comment added.')} />{modal}{deleteModal}</>;

  const kpiCards = [
    { icon: <FolderChartIcon />, label: 'Total Tracked', value: kpis.totalTracked ?? state.total, delta: `↑ +${kpis.addedThisWeek ?? 0} this wk`, tone: 'total', bar: 100 },
    { icon: <WarningTriangleIcon />, label: 'Critical / High', value: kpis.criticalHighCount ?? 0, delta: `↗ ${pct(kpis.criticalHighPercentage)}`, tone: 'danger', bar: kpis.criticalHighPercentage ?? 0 },
    { icon: <RefreshIcon />, label: 'In Remediation', value: kpis.inRemediationCount ?? 0, delta: `→ ${pct(kpis.inRemediationPercentage)}`, tone: 'info', bar: kpis.inRemediationPercentage ?? 0 },
    { icon: <CheckCircleIcon />, label: 'Closed / Mitigated', value: kpis.closedMitigatedCount ?? 0, delta: `◎ ${pct(kpis.closedMitigatedPercentage)}`, tone: 'closed', bar: kpis.closedMitigatedPercentage ?? 0 },
  ];

  return (
    <section className="page page--wide rr-page" aria-labelledby="risks-title">
      <header className="dash-head rr-head">
        <div><p className="rr-eyebrow">SecOps Oversight{latest ? ` • Updated ${new Date(latest).toLocaleDateString()}` : ''}</p><h1 id="risks-title" className="page__title">Risk Register</h1><p className="muted">Manage and monitor all identified risks across enterprise telemetry.</p></div>
        <div className="dash-actions"><button type="button" className="a-btn" onClick={exportCsv} disabled={exporting}><ExportIcon /> Export</button>{canEdit && <button type="button" id="new-risk" className="a-btn a-btn--primary" onClick={() => setEditing('new')}><PlusIcon /> Add Risk</button>}</div>
      </header>

      {hasSample && <Alert variant="info">Showing <strong>sample data</strong> for demonstration. Rows marked “Sample” will be replaced by your real register.</Alert>}
      {notice && <Alert variant="success">{notice}</Alert>}
      {state.error && state.status === 'ready' && <Alert>{state.error}</Alert>}

      <div className="rr-kpis">{kpiCards.map((k) => <article className="card rr-kpi" key={k.label}><div className="rr-kpi__top"><span className="rr-kpi__label">{k.label}</span><span className={`rr-kpi__icon rr-kpi__icon--${k.tone}`}>{k.icon}</span></div><div className="rr-kpi__mid"><strong>{k.value}</strong><small className={`rr-kpi__delta--${k.tone}`}>{k.delta}</small></div><div className="rr-kpi__bar" aria-hidden="true"><span className={`rr-kpi__bar-fill rr-kpi__bar-fill--${k.tone}`} style={{ width: `${Math.min(100, Math.max(0, Number(k.bar) || 0))}%` }} /></div></article>)}</div>

      <div className="card panel rr-filter-panel"><div className="rr-filters" role="search">
        <label className="rr-search"><SearchIcon /><input type="search" placeholder="Search risks by CVE, name, or target asset…" aria-label="Filter risks" value={q} onChange={(e) => setParam('q', e.target.value)} /></label>
        <select className="select-input" aria-label="Inherent rating" value={inherentLevel} onChange={(e) => setParam('level', e.target.value)}><option value="">All Inherent Rating</option>{LEVELS.map((l) => <option key={l} value={l}>{LEVEL_LABELS[l]}</option>)}</select>
        <select className="select-input" aria-label="Status" value={statusFilter} onChange={(e) => setParam('status', e.target.value)}><option value="">All Statuses</option>{STATUSES.map((s) => <option key={s} value={s}>{STATUS_LABELS[s]}</option>)}</select>
        <select className="select-input" aria-label="Strategy" value={treatment} onChange={(e) => setParam('treatment', e.target.value)}><option value="">All Strategy</option>{TREATMENTS.map((t) => <option key={t} value={t}>{TREATMENT_LABELS[t]}</option>)}</select>
        <button type="button" className="rr-reset" onClick={() => setParams({}, { replace: true })}><ResetIcon /> Reset</button>
      </div></div>

      <div className="card panel rr-table-panel">
        {state.status === 'loading' && <div className="card--center"><Spinner size={24} label="Loading risks" /></div>}
        {state.status === 'error' && <div className="stack"><Alert>{state.error}</Alert><Button variant="secondary" onClick={load}>Try again</Button></div>}
        {state.status === 'ready' && <>
          {selected.size > 0 && <p className="muted rr-count" aria-live="polite">{selected.size} selected</p>}
          {state.risks.length === 0 ? <p className="muted empty-note">No risks match these filters.</p> : (
            <div className="rr-table-scroll"><table className="rr-table">
              <thead><tr>
                <th><input type="checkbox" aria-label="Select all risks" checked={allSelected} onChange={(e) => setSelected(e.target.checked ? new Set(state.risks.map((r) => r.id)) : new Set())} /></th>
                {['Risk ID','Risk Title','Risk Description','Risk Category','Detection Source','Threat Source','Affected Asset','Business Service','Vulnerability Ref','Risk Owner'].map((h) => <th key={h}>{h}</th>)}
                <th className="rr-th-inherent">Inherent L</th><th className="rr-th-inherent">Inherent I</th><th className="rr-th-inherent">Inherent Score</th><th className="rr-th-inherent">Inherent Level</th>
                <th>Mapped Controls</th><th>Control Effectiveness</th>
                <th className="rr-th-residual">Residual L</th><th className="rr-th-residual">Residual I</th><th className="rr-th-residual">Residual Score</th><th className="rr-th-residual">Residual Level</th>
                {['Within Appetite?','Est. Financial Exp.','Treatment Strategy','Remediation Plan ID','Mitigation Action Summary','Risk Status','Treatment Due Date','Review Date','Actions'].map((h) => <th key={h}>{h}</th>)}
              </tr></thead>
              <tbody>{state.risks.map((r) => <tr key={r.id}>
                <td><input type="checkbox" aria-label={`Select ${r.code}`} checked={selected.has(r.id)} onChange={() => toggle(r.id)} /></td>
                <td><button type="button" className="risk-code rr-code" onClick={() => openRisk(r)}>{r.code}</button></td>
                <td className="rr-cell-title"><strong>{r.title}</strong>{r.sample && <SampleTag />}</td>
                <td className="rr-cell-wide">{dash(r.description)}</td><td>{dash(r.category)}</td><td className="rr-cell-wide">{dash(r.detectionSource)}</td><td className="rr-cell-wide">{dash(r.threatSource)}</td><td>{dash(r.affectedAsset)}</td><td>{dash(r.businessService)}</td><td>{dash(r.vulnerabilityRef)}</td><td>{dash(r.owner)}</td>
                <td className="rr-num">{r.likelihood}</td><td className="rr-num">{r.impact}</td><td className="rr-num"><ScoreBadgeCell score={r.inherentScore} level={r.inherentLevel} /></td><td><LevelPill level={r.inherentLevel} /></td>
                <td className="rr-cell-wide">{dash(r.existingControls)}</td><td><EffectivenessPill risk={r} /></td>
                <td className="rr-num">{r.residualLikelihood}</td><td className="rr-num">{r.residualImpact}</td><td className="rr-num"><ScoreBadgeCell score={r.residualScore} level={r.residualLevel} /></td><td><LevelPill level={r.residualLevel} /></td>
                <td>{r.withinAppetite == null ? '–' : r.withinAppetite ? 'Yes' : 'No'}</td><td>{money(r.estimatedFinancialExposure)}</td><td>{TREATMENT_LABELS[r.treatment] || dash(r.treatment)}</td><td>{dash(r.actionPlanId)}</td><td className="rr-cell-wide">{dash(r.mitigationSummary)}</td><td><StatusPill status={r.status} /></td><td>{dash(r.treatmentDueDate)}</td><td>{dash(r.reviewFrequencyLabel || r.reviewFrequency)}</td>
                <td><button type="button" className="rr-icon-btn" onClick={() => openRisk(r)} aria-label={`View ${r.code}`}><EyeIcon /></button></td>
              </tr>)}</tbody>
            </table></div>
          )}
          <div className="rr-pagination"><p className="rr-formula rr-formula--inline"><strong>Risk Score Formula:</strong> Likelihood (1–5) × Impact (1–5) <span>|</span> Ratings: <b className="rr-text-critical">Critical (16–25)</b>, <b className="rr-text-high">High (10–15)</b>, <b className="rr-text-medium">Medium (5–9)</b>, <b className="rr-text-low">Low (1–4)</b></p><span className="rr-pagination__spacer" /><span className="muted">Showing {state.total === 0 ? 0 : page * 10 + 1} to {page * 10 + state.risks.length} of {state.total} risks</span><button type="button" className="rr-page-btn" disabled={page === 0} onClick={() => setParam('page', String(page - 1), false)}>‹ Previous</button>{Array.from({ length: state.totalPages || 1 }, (_, i) => i).filter((i) => i === 0 || i === (state.totalPages || 1) - 1 || Math.abs(i - page) <= 1).map((i, idx, arr) => <span key={i} className="rr-page-wrap">{idx > 0 && arr[idx - 1] < i - 1 && <span className="muted">…</span>}<button type="button" className={`rr-page-btn${i === page ? ' rr-page-btn--active' : ''}`} aria-current={i === page ? 'page' : undefined} onClick={() => setParam('page', String(i), false)}>{i + 1}</button></span>)}<button type="button" className="rr-page-btn" disabled={page + 1 >= (state.totalPages || 1)} onClick={() => setParam('page', String(page + 1), false)}>Next ›</button></div>
        </>}
      </div>

      <div className="card panel rr-ai-card">
        <div className="rr-ai-card__body"><h2 className="rr-ai-recs__title"><span className="rr-ai-recs__icon"><SparkIcon /></span> AI Automated Correlation <span className="rr-active-badge">Active Scanner</span></h2><p>{ai?.headline || (ai?.unavailable ? 'AI correlation is currently unavailable.' : 'AI is identifying lateral-movement attack paths across the current risk register.')}</p>
        {aiPanel && ai?.attackPaths?.length > 0 && <ul className="rr-attack-paths">{ai.attackPaths.map((p) => <li key={`${p.riskId}-${p.riskCode}`}><strong>{p.riskCode} · {p.riskTitle}</strong><span>{aiPanel === 'fix' ? p.recommendedFix : p.vectorSummary}</span>{p.affectedAsset && <small>{p.affectedAsset}</small>}</li>)}</ul>}
        {aiPanel && !ai?.attackPaths?.length && <p className="muted">No attack paths returned by the scanner.</p>}</div>
        <div className="dash-actions"><button type="button" className="a-btn" onClick={() => setAiPanel(aiPanel === 'path' ? '' : 'path')}>View Attack Path</button><button type="button" className="a-btn a-btn--primary" onClick={() => setAiPanel(aiPanel === 'fix' ? '' : 'fix')}>Generate Fix</button></div>
      </div>
      {modal}{deleteModal}
    </section>
  );
}
