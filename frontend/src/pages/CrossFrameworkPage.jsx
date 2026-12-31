import { useCallback, useEffect, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import {
  CROSS_WRITE_ROLES,
  analyzeOverlap,
  compareFrameworks,
  createUcm,
  downloadCrossWalk,
  getCrossOverview,
  getUcm,
  listCascades,
  listSharedEvidence,
  listUcms,
  updateUcm,
  verifyEvidence,
} from '../services/crossFrameworkApi';

/* Cross-Framework Mapping & Control Harmonization — Figma section node 874-21958
   ("Cross Framwork Mapping" [sic], dark frames; light uses the project light theme). */

const TABS = [
  'Unified Cross-Walk Matrix',
  'Framework-to-Framework Cross-Walk',
  'Shared Evidence & Reuse',
  'PenTest, SOC & Risk Cascade',
];
const FRAMEWORKS = [
  ['ISO_27001', 'ISO/IEC 27001:2022'],
  ['PCI_DSS', 'PCI-DSS v4.0'],
  ['NIST_CSF', 'NIST CSF 2.0'],
  ['SOC_2', 'SOC 2 Type II'],
  ['CIS_V8', 'CIS Controls v8'],
];
const STATUS_OPTIONS = [
  ['HARMONIZED', 'Harmonized'],
  ['PARTIAL_GAP', 'Partial Gap'],
  ['CASCADING_FAIL', 'Cascading Fail'],
  ['PENDING_VERIFICATION', 'Pending Verification'],
];
const EQUIV_OPTIONS = [
  ['EXACT_1_TO_1', 'Exact 1:1'],
  ['SUPERSET', 'Superset'],
  ['PARTIAL_OVERLAP', 'Partial Overlap'],
];
const DOMAINS = ['Access Control', 'AppSec & Vuln Mgmt', 'Cryptography', 'Logging & SOC', 'Resilience & IR'];

const statusClass = (s) => (s === 'HARMONIZED' || s === 'VERIFIED' ? 'is-green' : s === 'CASCADING_FAIL' || s === 'FLAGGED_GAP' ? 'is-red' : s === 'PENDING_VERIFICATION' ? 'is-blue' : 'is-amber');
const equivClass = (e) => (e === 'EXACT_1_TO_1' ? 'is-green' : e === 'SUPERSET' ? 'is-blue' : 'is-amber');
const barTones = ['is-teal', 'is-amber', 'is-blue', 'is-purple', 'is-green'];

function SparkleIcon() {
  return (
    <svg width="15" height="15" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
      <path d="M12 2l1.8 6.2L20 10l-6.2 1.8L12 18l-1.8-6.2L4 10l6.2-1.8L12 2zM19 15l.9 3.1L23 19l-3.1.9L19 23l-.9-3.1L15 19l3.1-.9L19 15z" />
    </svg>
  );
}
function SearchIcon() {
  return (
    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" aria-hidden="true">
      <circle cx="11" cy="11" r="7" /><path d="m20 20-3.5-3.5" />
    </svg>
  );
}
function ResetIcon() { return (<svg viewBox="0 0 24 24" width="19" height="19" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M3.5 4.5h15l-5.7 6.8v5.2l-3.6 1.8v-7L3.5 4.5Z"/><circle cx="17.5" cy="17.5" r="4.2" fill="#081a2e"/><path d="m15.9 15.9 3.2 3.2m0-3.2-3.2 3.2"/></svg>); }
function Bar({ pct, tone }) {
  return (
    <span className="cmp-bar" aria-hidden="true">
      <span className={`cmp-bar__fill xfw-fill ${tone}`} style={{ width: `${Math.max(0, Math.min(100, pct ?? 0))}%` }} />
    </span>
  );
}
function Modal({ title, subtitle, onClose, children, wide, header }) {
  return (
    <div className="cmp-overlay" role="presentation" onClick={onClose}>
      <div className={`cmp-modal xfw-modal${wide ? ' cmp-modal--wide' : ''}`} role="dialog" aria-modal="true" aria-label={title} onClick={(e) => e.stopPropagation()}>
        <button type="button" className="cmp-modal__x" aria-label="Close" onClick={onClose}>×</button>
        {header || (<><h2>{title}</h2>{subtitle && <p className="cmp-modal__sub">{subtitle}</p>}</>)}
        <div className="xfw-modal__divider" />
        {children}
      </div>
    </div>
  );
}

const EMPTY_FORM = {
  domain: '', title: '', deltaGapNote: '', iso27001Clause: '', pciDssReq: '', nistCsfSubcat: '',
  soc2Criteria: '', cisV8Control: '', equivalenceType: '', primaryEvidenceCode: '', owner: '',
  autoLink: true, aiMonitor: true,
};

export default function CrossFrameworkPage() {
  const { hasRole } = useAuth();
  const canWrite = hasRole(...CROSS_WRITE_ROLES);
  const [tab, setTab] = useState(0);
  const [overview, setOverview] = useState(null);
  const [ucms, setUcms] = useState(null);
  const [evidence, setEvidence] = useState([]);
  const [cascades, setCascades] = useState(null);
  const [compare, setCompare] = useState(null);
  const [source, setSource] = useState('ISO_27001');
  const [target, setTarget] = useState('PCI_DSS');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [busy, setBusy] = useState('');

  const [q, setQ] = useState('');
  const [status, setStatus] = useState('ALL');
  const [framework, setFramework] = useState('ALL');
  const [domain, setDomain] = useState('ALL');
  const [equivalence, setEquivalence] = useState('ALL');

  const [mapOpen, setMapOpen] = useState(false);
  const [editing, setEditing] = useState(null);
  const [form, setForm] = useState(EMPTY_FORM);
  const [aiOpen, setAiOpen] = useState(false);
  const [aiForm, setAiForm] = useState({ knownGap: '', clauseText: '' });
  const [aiResult, setAiResult] = useState(null);
  const [detail, setDetail] = useState(null);

  const loadOverview = useCallback(() => getCrossOverview().then(setOverview).catch(() => {}), []);
  const loadUcms = useCallback(
    () => listUcms({ q, status, framework, domain, equivalence, page: 0, size: 50 }).then(setUcms).catch(() => setError('Could not load unified controls.')),
    [q, status, framework, domain, equivalence],
  );
  const loadEvidence = useCallback(() => listSharedEvidence().then(setEvidence).catch(() => {}), []);
  const loadCascades = useCallback(() => listCascades().then(setCascades).catch(() => {}), []);
  const loadCompare = useCallback(() => compareFrameworks(source, target).then(setCompare).catch(() => {}), [source, target]);

  useEffect(() => { loadOverview(); loadEvidence(); loadCascades(); }, [loadOverview, loadEvidence, loadCascades]);
  useEffect(() => { loadUcms(); }, [loadUcms]);
  useEffect(() => { loadCompare(); }, [loadCompare]);

  const refreshAll = () => { loadOverview(); loadUcms(); loadEvidence(); loadCascades(); loadCompare(); };

  async function act(key, fn, done) {
    setBusy(key); setError(''); setNotice('');
    try {
      const res = await fn();
      if (done) setNotice(done(res));
      refreshAll();
      return res;
    } catch (e) {
      setError(e?.response?.data?.message || 'Something went wrong. Please try again.');
      return null;
    } finally {
      setBusy('');
    }
  }

  const resetFilters = () => { setQ(''); setStatus('ALL'); setFramework('ALL'); setDomain('ALL'); setEquivalence('ALL'); };

  async function openDetail(id) {
    try {
      setDetail(await getUcm(id));
    } catch {
      setError('Could not load unified control details.');
    }
  }

  function openEdit(u) {
    setEditing(u);
    setForm({
      ...EMPTY_FORM, domain: u.domain || '', title: u.title || '', deltaGapNote: u.deltaGapNote || '',
      iso27001Clause: u.iso27001Clause || '', pciDssReq: u.pciDssReq || '', nistCsfSubcat: u.nistCsfSubcat || '',
      soc2Criteria: u.soc2Criteria || '', cisV8Control: u.cisV8Control || '',
      equivalenceType: u.equivalenceType || '', primaryEvidenceCode: u.primaryEvidenceCode || '',
    });
    setDetail(null);
    setMapOpen(true);
  }

  async function saveUcm(e) {
    e.preventDefault();
    const body = {
      title: form.title.trim(), domain: form.domain, iso27001Clause: form.iso27001Clause.trim() || null,
      pciDssReq: form.pciDssReq.trim() || null, nistCsfSubcat: form.nistCsfSubcat.trim() || null,
      soc2Criteria: form.soc2Criteria.trim() || null, cisV8Control: form.cisV8Control.trim() || null,
      equivalenceType: form.equivalenceType,
      harmonizationStatus: editing?.harmonizationStatus || 'PENDING_VERIFICATION',
      deltaGapNote: form.deltaGapNote.trim() || null,
      primaryEvidenceCode: form.primaryEvidenceCode.trim() || null,
    };
    const res = await act('map', () => (editing ? updateUcm(editing.id, body) : createUcm(body)),
      () => (editing ? 'Unified control updated.' : 'Unified control mapped.'));
    if (res) { setMapOpen(false); setEditing(null); setForm(EMPTY_FORM); }
  }

  async function runAi(e) {
    e.preventDefault();
    setBusy('ai'); setError('');
    try {
      setAiResult(await analyzeOverlap({ knownGap: aiForm.knownGap.trim() || null, clauseText: aiForm.clauseText.trim() || null }));
    } catch (err) {
      setError(err?.response?.data?.message || 'AI harmonizer could not analyze this clause.');
    } finally {
      setBusy('');
    }
  }

  const ov = overview || {};
  const kpis = [
    { label: 'Unified Control Groups (UCM)', value: `${ov.ucmCount ?? 0}`, caption: `Covering ${ov.totalClausesCovered ?? 0} framework clauses` },
    { label: 'Evidence Reuse Efficiency', value: `${ov.evidenceReuseEfficiencyPct ?? 0}%`, caption: `${ov.avgReuseMultiplier ?? 0}x avg reuse multiplier` },
    { label: 'Audit Hours Saved (Annual)', value: `${(ov.auditHoursSaved ?? 0).toLocaleString()} hrs`, caption: `$${Math.round((ov.estimatedSavingsUsd ?? 0) / 1000)}K estimated audit savings` },
    { label: 'Cascading Multi-Framework Gaps', value: `${ov.cascadingGapsCount ?? 0}`, caption: 'Impact across 4+ frameworks' },
    { label: 'ISO 27001 ↔ PCI-DSS Overlap', value: `${ov.isoPciOverlapPct ?? 0}%`, caption: `${ov.totalClausesCovered ?? 0} shared control mappings` },
    { label: 'Live PenTest / SOC Signals', value: `${ov.liveSignalsCount ?? 0}`, caption: 'Auto-correlated to UCMs' },
  ];
  const tiles = [
    [ov.harmonizedCount ?? 0, 'Harmonized & Compliant', 'is-green'],
    [ov.partialGapCount ?? 0, 'Partial Overlap Gap', 'is-amber'],
    [ov.cascadingFailCount ?? 0, 'Cascading Non-Compliance', 'is-red'],
    [ov.pendingVerificationCount ?? 0, 'Pending Verification', 'is-blue'],
  ];
  const equivBars = [
    ['Exact 1:1 Equivalence', ov.exactEquivCount ?? 0, ov.exactEquivPct ?? 0, 'is-green'],
    ['Superset Coverage', ov.supersetCount ?? 0, ov.supersetPct ?? 0, 'is-blue'],
    ['Partial Overlap', ov.partialOverlapCount ?? 0, ov.partialOverlapPct ?? 0, 'is-amber'],
  ];

  const filters = (
    <div className="cmp-filters">
      <label className="cmp-search">
        <SearchIcon />
        <input type="search" value={q} placeholder="Search UCM, ISO, PCI, NIST, SOC..." aria-label="Search unified controls" onChange={(e) => setQ(e.target.value)} />
      </label>
      <select aria-label="Filter by status" value={status} onChange={(e) => setStatus(e.target.value)}>
        <option value="ALL">All Status</option>
        {STATUS_OPTIONS.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
      </select>
      <select aria-label="Filter by framework" value={framework} onChange={(e) => setFramework(e.target.value)}>
        <option value="ALL">All Framework</option>
        {FRAMEWORKS.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
      </select>
      <select aria-label="Filter by domain" value={domain} onChange={(e) => setDomain(e.target.value)}>
        <option value="ALL">All Domain</option>
        {DOMAINS.map((d) => <option key={d} value={d}>{d}</option>)}
      </select>
      <select aria-label="Filter by equivalence" value={equivalence} onChange={(e) => setEquivalence(e.target.value)}>
        <option value="ALL">All Equivalence</option>
        {EQUIV_OPTIONS.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
      </select>
      <button type="button" className="cmp-reset" onClick={resetFilters}><ResetIcon /> Reset</button>
    </div>
  );

  return (
    <div className="cmp-page">
      <div className="cmp-head">
        <div>
          <h1>Cross-Framework Mapping &amp; Control Harmonization</h1>
          <p>Unified control cross-walk across ISO/IEC 27001:2022, PCI-DSS v4.0, NIST CSF 2.0, SOC 2 Type II, and CIS Controls v8 — linking shared evidence, PenTest findings, and SOC telemetry.</p>
        </div>
        <div className="cmp-head__btns">
          <button type="button" className="cmp-btn" disabled={busy === 'export'} onClick={() => act('export', downloadCrossWalk)}>Export Cross-Walk (CSV)</button>
          <button type="button" className="cmp-btn" onClick={() => { setAiResult(null); setAiOpen(true); }}>
            <span className="cmp-spark"><SparkleIcon /></span> AI Control Harmonizer
          </button>
          {canWrite && (
            <button type="button" className="cmp-btn cmp-btn--primary" onClick={() => { setEditing(null); setForm(EMPTY_FORM); setMapOpen(true); }}>
              + Map Unified Control
            </button>
          )}
        </div>
      </div>

      {notice && <p className="cmp-notice" role="status">{notice}</p>}
      {error && <p className="cmp-error" role="alert">{error}</p>}

      <section className="cmp-kpis" aria-label="Cross-framework KPIs">
        {kpis.map((k) => (
          <article key={k.label} className="cmp-card cmp-kpi">
            <span className="cmp-kpi__label">{k.label}</span>
            <strong>{k.value}</strong>
            <span className="cmp-kpi__caption">{k.caption}</span>
          </article>
        ))}
      </section>

      <section className="cmp-panels">
        <article className="cmp-card cmp-panel">
          <h2>Framework Harmonization &amp; Coverage</h2>
          {(ov.frameworkCoverage || []).map((f, i) => (
            <div key={f.framework} className="cmp-meter">
              <span>{f.label}</span>
              <Bar pct={f.harmonizedPct} tone={barTones[i]} />
              <b>{f.mappedUcmCount} UCM ({f.harmonizedPct}%)</b>
            </div>
          ))}
          {!ov.frameworkCoverage?.length && <p className="cmp-muted">No framework coverage data yet.</p>}
        </article>

        <article className="cmp-card cmp-panel xfw-equiv">
          <h2>Implement Once, Comply Many Equiv Mix</h2>
          <div className="xfw-tiles xfw-tiles--2">
            {tiles.map(([n, label]) => (
              <div key={label} className="xfw-tile xfw-tile--plain"><strong>{n}</strong><span>{label}</span></div>
            ))}
          </div>
          {equivBars.map(([label, n, pct]) => (
            <div key={label} className="xfw-equivbar">
              <div className="xfw-equivbar__row"><span>{label}</span><b>{n} ({pct}%)</b></div>
              <Bar pct={pct} tone="is-green" />
            </div>
          ))}
        </article>

        <article className="cmp-card cmp-panel">
          <h2>Cascading Gap &amp; AI Harmonization Alerts</h2>
          <div className="cmp-alerts">
            {(ov.alerts || []).map((a, i) => (
              <div key={`${a.title}-${i}`} className={`cmp-alert ${a.severity === 'CRITICAL' || a.severity === 'HIGH' ? 'is-red' : a.severity === 'MEDIUM' ? 'is-amber' : 'is-blue'}`}>
                <strong>[{a.alertType}] {a.title}</strong>
                <span>{a.message}</span>
              </div>
            ))}
            {!ov.alerts?.length && <p className="cmp-muted">No harmonization alerts yet.</p>}
          </div>
        </article>
      </section>

      <div className="cmp-tabs" role="tablist" aria-label="Cross-framework sections">
        {TABS.map((t, i) => (
          <button key={t} type="button" role="tab" aria-selected={tab === i} className={tab === i ? 'active' : ''} onClick={() => setTab(i)}>
            {tab === i && <span className="cmp-tabs__dot" aria-hidden="true" />}{t}
          </button>
        ))}
      </div>

      {tab === 0 && (
        <section className="cmp-card cmp-tablecard">
          {filters}
          <div className="cmp-tablewrap">
            <table className="cmp-table xfw-table">
              <thead>
                <tr>
                  <th>UCM ID &amp; TITLE</th><th>DOMAIN</th><th>ISO/IEC 27001:2022</th><th>PCI-DSS V4.0</th>
                  <th>NIST CSF 2.0</th><th>SOC 2 TYPE II</th><th>CIS V8</th><th>EQUIVALENCE</th>
                  <th>SHARED EVIDENCE &amp; REUSE</th><th>LINKED SIGNALS / RISK</th><th>HARMONIZED STATUS</th>
                </tr>
              </thead>
              <tbody>
                {(ucms?.content || []).map((u) => (
                  <tr key={u.id} className="xfw-row" onClick={() => openDetail(u.id)}>
                    <td><div className="cmp-mono">{u.ucmCode}</div><div className="cmp-celltitle">{u.title}</div></td>
                    <td>{u.domain}</td>
                    <td>{u.iso27001Clause ? <span className="cmp-pill is-green">{u.iso27001Clause}</span> : '—'}</td>
                    <td>{u.pciDssReq ? <span className="cmp-pill is-amber">{u.pciDssReq}</span> : '—'}</td>
                    <td>{u.nistCsfSubcat ? <span className="cmp-pill is-blue">{u.nistCsfSubcat}</span> : '—'}</td>
                    <td>{u.soc2Criteria ? <span className="cmp-pill xfw-purple">{u.soc2Criteria}</span> : '—'}</td>
                    <td className="cmp-muted">{u.cisV8Control || '—'}</td>
                    <td><span className={`cmp-pill ${equivClass(u.equivalenceType)}`}>{u.equivalenceTypeLabel}</span></td>
                    <td>{u.primaryEvidenceCode ? <span className="cmp-pill is-green">{u.primaryEvidenceCode} {u.mappedFrameworksCount}.0x</span> : '—'}</td>
                    <td className="cmp-muted">—</td>
                    <td><span className={`cmp-dot ${statusClass(u.harmonizationStatus)}`}>●</span> {u.harmonizationStatusLabel}</td>
                  </tr>
                ))}
                {!ucms?.content?.length && <tr><td colSpan="11" className="cmp-empty">No unified controls yet.</td></tr>}
              </tbody>
            </table>
          </div>
        </section>
      )}

      {tab === 1 && (
        <section className="cmp-card cmp-tablecard">
          <div className="xfw-compare-head">
            <div className="cmp-cardhead">
              <h2>Framework-to-Framework Cross-Walk Comparator</h2>
              <p>Select any Source Framework and Target Framework to evaluate direct clause mappings, overlap %, and delta gap requirements</p>
            </div>
            <div className="xfw-compare-controls">
              <label>Source Framework:
                <select value={source} onChange={(e) => setSource(e.target.value)}>
                  {FRAMEWORKS.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
                </select>
              </label>
              <button type="button" className="xfw-swap" aria-label="Swap frameworks" onClick={() => { setSource(target); setTarget(source); }}>⇄</button>
              <label>Target Framework:
                <select value={target} onChange={(e) => setTarget(e.target.value)}>
                  {FRAMEWORKS.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
                </select>
              </label>
            </div>
          </div>
          <div className="xfw-banner">
            <div>
              <strong>{compare?.sourceLabel} ⇄ {compare?.targetLabel}</strong>
              <span>Direct clause-to-clause harmonization powered by TRUVIA Unified Control Model</span>
            </div>
            <div className="xfw-banner__stats">
              <span>Direct Overlap<b className="cmp-green">{compare?.directOverlapPct ?? 0}%</b></span>
              <span>Mapped Pairs<b className="xfw-blue">{compare?.mappedPairsCount ?? 0}</b></span>
              <span>Delta Gaps<b className="cmp-amber">{compare?.deltaGapsCount ?? 0}</b></span>
            </div>
          </div>
          <div className="xfw-cards">
            {(compare?.pairs || []).map((p) => (
              <article key={p.ucmId} className="xfw-pair">
                <div>
                  <span className="xfw-pair__fw">{compare.sourceLabel}</span>
                  <span className="cmp-pill is-green">{p.sourceClause}</span>
                  <div className="cmp-celltitle">{p.title}</div>
                </div>
                <div className="xfw-pair__mid">
                  <span className={`cmp-pill ${equivClass(p.equivalenceType)}`}>{p.equivalenceTypeLabel}</span>
                  <span aria-hidden="true">⇄</span>
                </div>
                <div>
                  <span className="xfw-pair__fw">{compare.targetLabel}</span>
                  <span className="cmp-pill is-amber">{p.targetClause}</span>
                  <div><span className={`cmp-dot ${statusClass(p.harmonizationStatus)}`}>●</span> {p.harmonizationStatusLabel}</div>
                </div>
                <div className="xfw-pair__note">
                  <span>DELTA GAP &amp; HARMONIZATION NOTE</span>
                  <p>{p.deltaGapNote || '—'}</p>
                </div>
                <button type="button" className="xfw-inspect" onClick={() => openDetail(p.ucmId)}>Inspect UCM</button>
              </article>
            ))}
            {!compare?.pairs?.length && <p className="cmp-empty">No mapped pairs yet.</p>}
          </div>
        </section>
      )}

      {tab === 2 && (
        <section className="cmp-card cmp-tablecard">
          <div className="cmp-tablewrap">
            <table className="cmp-table xfw-evidence">
              <thead>
                <tr>
                  <th>EVIDENCE ID &amp; ARTIFACT TITLE</th><th>LINKED UCMS</th><th>FRAMEWORKS SATISFIED</th>
                  <th>REUSE MULTIPLIER</th><th>OWNER</th><th>VERIFICATION STATUS</th><th>ACTION</th>
                </tr>
              </thead>
              <tbody>
                {evidence.map((ev) => (
                  <tr key={ev.id}>
                    <td><div className="cmp-mono xfw-evdcode">{ev.evidenceCode}</div><div className="cmp-celltitle">{ev.artifactTitle}</div></td>
                    <td><span className="cmp-pills">{(ev.linkedUcms || []).map((u) => <span key={u} className="cmp-pill is-blue">{u}</span>)}</span></td>
                    <td><span className="cmp-pills">{(ev.frameworksSatisfied || []).map((f) => <span key={f} className="cmp-pill is-green">{f}</span>)}</span></td>
                    <td><span className="xfw-reuse">{Number(ev.reuseMultiplier ?? 0).toFixed(1)}x ({(ev.frameworksSatisfied || []).length} Standards)</span></td>
                    <td>{ev.owner}</td>
                    <td><span className={`cmp-pill ${ev.verificationStatus === 'VERIFIED' ? 'is-green' : ev.verificationStatus === 'FLAGGED_GAP' ? 'is-red' : 'is-amber'}`}>● {ev.verificationStatusLabel}</span></td>
                    <td>
                      {ev.verificationStatus === 'VERIFIED'
                        ? <span className="cmp-green">✓ Harmonized</span>
                        : canWrite && (
                          <button type="button" className="cmp-btn cmp-btn--primary xfw-verify" disabled={busy === `ev-${ev.id}`}
                            onClick={() => act(`ev-${ev.id}`, () => verifyEvidence(ev.id), () => `${ev.evidenceCode} verified and harmonized.`)}>
                            Verify &amp; Harmonize
                          </button>
                        )}
                    </td>
                  </tr>
                ))}
                {!evidence.length && <tr><td colSpan="7" className="cmp-empty">No shared evidence yet.</td></tr>}
              </tbody>
            </table>
          </div>
        </section>
      )}

      {tab === 3 && (
        <>
        <section className="cmp-card cmp-tablecard">
          <div className="cmp-cardhead">
            <h2>PenTest, SOC &amp; Risk Multi-Framework Cascade Correlation</h2>
            <p>End-to-end lineage from Offensive PenTest Findings &amp; Defensive SOC Detections → UCM → Cascaded Standards → Risk Register &amp; CAP</p>
          </div>
          <div className="cmp-tablewrap">
            <table className="cmp-table xfw-cascade">
              <thead>
                <tr>
                  <th>FINDING / DETECTION ID</th><th>SOURCE TELEMETRY</th><th>UNIFIED CONTROL (UCM)</th>
                  <th>CASCADED FRAMEWORK VIOLATIONS</th><th>RISK REGISTER &amp; CAP</th>
                </tr>
              </thead>
              <tbody>
                {(cascades?.correlations || []).map((c) => (
                  <tr key={c.id}>
                    <td><span className="cmp-mono xfw-evdcode">{c.findingCode}</span></td>
                    <td><span className="cmp-pill is-red xfw-source">{c.sourceTelemetry}</span></td>
                    <td><span className="xfw-ucm">{c.ucmCode}</span></td>
                    <td><span className="cmp-pills">{(c.cascadedViolations || []).map((v) => (
                      v.startsWith('CIS')
                        ? <span key={v} className="xfw-cis">{v}</span>
                        : <span key={v} className={`cmp-pill ${v.startsWith('ISO') ? 'is-green' : v.startsWith('PCI') ? 'is-amber' : v.startsWith('NIST') ? 'xfw-purple' : 'is-blue'}`}>{v}</span>
                    ))}</span></td>
                    <td>{(c.riskCode || c.capCode)
                      ? <span className="xfw-reuse">{[c.riskCode, c.capCode].filter(Boolean).join(' • ')}</span>
                      : '—'}</td>
                  </tr>
                ))}
                {!cascades?.correlations?.length && <tr><td colSpan="5" className="cmp-empty">No cascade correlations yet.</td></tr>}
              </tbody>
            </table>
          </div>
        </section>
        <section className="cmp-card cmp-tablecard xfw-logcard">
          <div className="cmp-cardhead">
            <h2>Live Harmonization &amp; Governance Audit Log</h2>
            <p>Timestamped trail of AI harmonizer merges, evidence verifications, custom mappings, and CAP escalations</p>
          </div>
          <div className="xfw-log">
            {(cascades?.auditLog || []).slice(0, 4).map((a, i) => (
              <div key={a.id || i} className="xfw-log__row">
                <span>{[a.title, a.detail].filter(Boolean).join(' — ')}</span>
                <span className="cmp-muted">{a.createdAt ? new Date(a.createdAt).toISOString().slice(0, 16).replace('T', ' ') : ''}</span>
              </div>
            ))}
            {!cascades?.auditLog?.length && <p className="cmp-muted">No audit log entries yet.</p>}
          </div>
        </section>
        </>
      )}

      {mapOpen && (
        <Modal
          title="Map Unified Control (UCM)"
          subtitle="Create a harmonized control mapping across ISO 27001, PCI-DSS v4.0, NIST CSF 2.0, SOC 2, and CIS v8"
          onClose={() => setMapOpen(false)} wide
        >
          <form className="cmp-form" onSubmit={saveUcm}>
            <label>Unified Control Title
              <input required value={form.title} placeholder="e.g. Container Image Signing & Kubernetes Admission Control" onChange={(e) => setForm({ ...form, title: e.target.value })} />
            </label>
            <div className="cmp-form__row">
              <label>Control Domain
                <select required value={form.domain} onChange={(e) => setForm({ ...form, domain: e.target.value })}>
                  <option value="" disabled>Choose domain</option>
                  {DOMAINS.map((d) => <option key={d} value={d}>{d}</option>)}
                </select>
              </label>
              <label>Equivalence Type
                <select required value={form.equivalenceType} onChange={(e) => setForm({ ...form, equivalenceType: e.target.value })}>
                  <option value="" disabled>Choose equivalence</option>
                  {EQUIV_OPTIONS.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
                </select>
              </label>
            </div>
            <div className="cmp-form__row">
              <label>ISO/IEC 27001:2022 Clause
                <input value={form.iso27001Clause} placeholder="e.g. ISO-A.8.9" onChange={(e) => setForm({ ...form, iso27001Clause: e.target.value })} />
              </label>
              <label>PCI-DSS v4.0 Requirement
                <input value={form.pciDssReq} placeholder="e.g. PCI-Req-2.2.1" onChange={(e) => setForm({ ...form, pciDssReq: e.target.value })} />
              </label>
            </div>
            <div className="cmp-form__row">
              <label>NIST CSF 2.0 Subcategory
                <input value={form.nistCsfSubcat} placeholder="e.g. NIST-PR.PS-02" onChange={(e) => setForm({ ...form, nistCsfSubcat: e.target.value })} />
              </label>
              <label>SOC 2 Type II Criteria
                <input value={form.soc2Criteria} placeholder="e.g. SOC2-CC7.1" onChange={(e) => setForm({ ...form, soc2Criteria: e.target.value })} />
              </label>
            </div>
            <div className="cmp-form__row">
              <label>CIS Controls v8
                <input value={form.cisV8Control} placeholder="e.g. CIS-4.1" onChange={(e) => setForm({ ...form, cisV8Control: e.target.value })} />
              </label>
              <label>Primary Shared Evidence ID
                <input value={form.primaryEvidenceCode} placeholder="e.g. EVD-007" onChange={(e) => setForm({ ...form, primaryEvidenceCode: e.target.value })} />
              </label>
            </div>
            <div className="cmp-form__btns">
              <button type="button" className="cmp-btn" onClick={() => setMapOpen(false)}>Cancel</button>
              <button type="submit" className="cmp-btn cmp-btn--primary" disabled={busy === 'map'}>+ Save Unified Mapping</button>
            </div>
          </form>
        </Modal>
      )}

      {aiOpen && (
        <Modal
          title="AI Control Harmonizer & Gap-to-UCM Correlator"
          subtitle="Select a framework gap or paste a custom regulatory requirement to discover UCM mappings & reuse savings"
          onClose={() => setAiOpen(false)} wide
        >
          <form className="cmp-form" onSubmit={runAi}>
            <label>Select Known Framework Gap / Audit Observation
              <select value={aiForm.knownGap} onChange={(e) => setAiForm({ ...aiForm, knownGap: e.target.value })}>
                <option value="">Choose a known gap</option>
                {(overview?.alerts || []).map((a, i) => (
                  <option key={i} value={a.title}>{a.title}</option>
                ))}
              </select>
            </label>
            <label>Or Paste Custom Regulatory / Auditor Clause Text
              <textarea rows="4" value={aiForm.clauseText} placeholder="Paste any ISO, PCI-DSS, NIST, SOC 2, or CIS control requirement to analyze semantic overlap..." onChange={(e) => setAiForm({ ...aiForm, clauseText: e.target.value })} />
            </label>
            <button type="submit" className="cmp-btn cmp-btn--primary xfw-analyze" disabled={busy === 'ai'}>
              Analyze Semantic Overlap &amp; Reuse Multiplier
            </button>
          </form>
          {aiResult && (
            <div className="xfw-ai-card">
              <div className="xfw-ai-card__top">
                <span className="xfw-ai-card__match">
                  Recommended UCM Match: {aiResult.matchedUcmCode} ({aiResult.semanticConfidencePct}% Semantic Confidence)
                </span>
                <span className="cmp-pill is-green">+{aiResult.estimatedAuditHoursSavedPerYear} audit hrs/yr</span>
              </div>
              <div className="xfw-ai-card__title">{aiResult.matchedTitle}</div>
              <span className="cmp-pills">
                {(aiResult.mappedClauses || []).map((c) => (
                  <span key={c} className={`cmp-pill ${c.startsWith('ISO') ? 'is-green' : c.startsWith('PCI') ? 'is-amber' : c.startsWith('NIST') ? 'xfw-purple' : c.startsWith('SOC') ? 'is-blue' : 'ctl-grey'}`}>{c}</span>
                ))}
              </span>
              {aiResult.primaryEvidenceCode && (
                <div className="xfw-ai-card__evd"><span className="cmp-pill is-blue">▤ {aiResult.primaryEvidenceCode}</span></div>
              )}
              <div className="cmp-form__btns">
                <button type="button" className="cmp-btn" onClick={() => { setAiOpen(false); openDetail(aiResult.matchedUcmId); }}>
                  Inspect {aiResult.matchedUcmCode}
                </button>
                <button type="button" className="cmp-btn cmp-btn--primary" onClick={() => { setAiOpen(false); openDetail(aiResult.matchedUcmId); }}>
                  Apply AI Mapping
                </button>
              </div>
            </div>
          )}
        </Modal>
      )}

      {detail && (
        <Modal
          title="Unified Control Details"
          onClose={() => setDetail(null)} wide
          header={(
            <>
              <div className="xfw-detail__badges">
                <span className="xfw-ucm">{detail.ucmCode}</span>
                <span className={`cmp-pill ${equivClass(detail.equivalenceType)}`}>{detail.equivalenceTypeLabel}</span>
                <span className={`cmp-pill ${statusClass(detail.harmonizationStatus)}`}>● {detail.harmonizationStatusLabel}</span>
              </div>
              <h2 className="xfw-detail__title">{detail.title}</h2>
              <p className="cmp-modal__sub">
                Domain: {detail.domain} &nbsp;•&nbsp; Reuse Multiplier: <span className="xfw-ucm">{detail.mappedFrameworksCount}.0x</span>
              </p>
            </>
          )}
        >
          <div className="xfw-detail">
            <section className="xfw-detail__card">
              <h4>5-FRAMEWORK HARMONIZED CLAUSE CROSS-WALK</h4>
              <div className="xfw-detail__grid">
                <div className="xfw-detail__tile"><strong>ISO/IEC 27001:2022</strong><span>{detail.iso27001Clause || '—'}</span></div>
                <div className="xfw-detail__tile"><strong>PCI-DSS v4.0</strong><span>{detail.pciDssReq || '—'}</span></div>
                <div className="xfw-detail__tile"><strong>NIST CSF 2.0</strong><span>{detail.nistCsfSubcat || '—'}</span></div>
                <div className="xfw-detail__tile"><strong>SOC 2 Type II &amp; CIS v8</strong><span>{[detail.soc2Criteria, detail.cisV8Control].filter(Boolean).join(' • ') || '—'}</span></div>
              </div>
            </section>
            <section className="xfw-detail__card">
              <h4>DELTA GAP ANALYSIS &amp; HARMONIZED STATUS</h4>
              <p className="cmp-muted">{detail.deltaGapNote || '—'}</p>
              <label className="xfw-detail__status">Overall Harmonized Status
                <select
                  value={detail.harmonizationStatus || ''}
                  disabled={!canWrite || busy === 'detail-status'}
                  onChange={(e) => act('detail-status', () => updateUcm(detail.id, {
                    title: detail.title, domain: detail.domain, iso27001Clause: detail.iso27001Clause,
                    pciDssReq: detail.pciDssReq, nistCsfSubcat: detail.nistCsfSubcat, soc2Criteria: detail.soc2Criteria,
                    cisV8Control: detail.cisV8Control, equivalenceType: detail.equivalenceType,
                    harmonizationStatus: e.target.value, deltaGapNote: detail.deltaGapNote,
                    primaryEvidenceCode: detail.primaryEvidenceCode,
                  }), () => `${detail.ucmCode} status updated.`).then((res) => { if (res) setDetail(res); })}
                >
                  {STATUS_OPTIONS.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
                </select>
              </label>
            </section>
            <section className="xfw-detail__card">
              <h4>LINKED SHARED EVIDENCE (CLICK TO TOGGLE VERIFY / FLAG)</h4>
              {evidence.filter((ev) => ev.evidenceCode === detail.primaryEvidenceCode || (ev.linkedUcms || []).includes(detail.ucmCode)).map((ev) => (
                <button
                  key={ev.id} type="button" className="xfw-detail__evd"
                  disabled={!canWrite || ev.verificationStatus === 'VERIFIED' || busy === `ev-${ev.id}`}
                  onClick={() => act(`ev-${ev.id}`, () => verifyEvidence(ev.id), () => `${ev.evidenceCode} verified.`)}
                >
                  <span><span className="xfw-ucm">{ev.evidenceCode}</span><span className="xfw-detail__evdtitle">{ev.artifactTitle}</span></span>
                  <span className={`cmp-pill ${ev.verificationStatus === 'VERIFIED' ? 'xfw-verified' : 'is-amber'}`}>{ev.verificationStatusLabel}</span>
                </button>
              ))}
              {!evidence.some((ev) => ev.evidenceCode === detail.primaryEvidenceCode || (ev.linkedUcms || []).includes(detail.ucmCode)) && (
                <p className="cmp-muted">No linked shared evidence.</p>
              )}
            </section>
            <section className="xfw-detail__card">
              <h4>LINKED PENTEST / SOC TELEMETRY &amp; RISK REGISTER</h4>
              <div className="xfw-detail__tele">
                {(cascades?.correlations || []).filter((c) => c.ucmCode === detail.ucmCode).map((c) => (
                  <span key={c.id} className="cmp-pill is-red">🛡 {c.findingCode}</span>
                ))}
                <span className="cmp-muted">
                  {(cascades?.correlations || []).some((c) => c.ucmCode === detail.ucmCode && c.capCode)
                    ? `Linked CAP: ${(cascades.correlations.find((c) => c.ucmCode === detail.ucmCode && c.capCode) || {}).capCode}`
                    : 'No active remediation CAP assigned.'}
                </span>
              </div>
            </section>
            <div className="xfw-detail__btns">
              <button type="button" className="cmp-btn" onClick={() => setNotice(`Remediation CAP for ${detail.ucmCode} is managed from Remediation & CAP.`)}>Open Remediation CAP</button>
              <button
                type="button" className="cmp-btn"
                onClick={() => {
                  const text = `# ${detail.ucmCode} — ${detail.title}\n\nDomain: ${detail.domain}\nEquivalence: ${detail.equivalenceTypeLabel}\nStatus: ${detail.harmonizationStatusLabel}\n\nISO/IEC 27001:2022: ${detail.iso27001Clause || '—'}\nPCI-DSS v4.0: ${detail.pciDssReq || '—'}\nNIST CSF 2.0: ${detail.nistCsfSubcat || '—'}\nSOC 2 Type II: ${detail.soc2Criteria || '—'}\nCIS Controls v8: ${detail.cisV8Control || '—'}\n\nDelta gap: ${detail.deltaGapNote || '—'}\nPrimary evidence: ${detail.primaryEvidenceCode || '—'}\n`;
                  const url = URL.createObjectURL(new Blob([text], { type: 'text/markdown' }));
                  const a = document.createElement('a');
                  a.href = url; a.download = `${detail.ucmCode}-harmonization-brief.md`; a.click();
                  URL.revokeObjectURL(url);
                }}
              >
                Download UCM Harmonization Brief (.md)
              </button>
            </div>
          </div>
        </Modal>
      )}
    </div>
  );
}

