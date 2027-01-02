import { useCallback, useEffect, useRef, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import {
  COMPLIANCE_WRITE_ROLES,
  addEvidence,
  createControl,
  downloadComplianceReport,
  escalateToCap,
  getChecklist,
  getComplianceOverview,
  getControl,
  listControls,
  listCrossMappings,
  listOpenGaps,
  markRemediated,
  runAiGapMapper,
  toggleChecklistItem,
  updateControl,
  uploadEvidence,
} from '../services/complianceApi';

/* Compliance (ISO 27001 & PCI-DSS) — matched to Figma sections
   "Compliance (ISO/PCI) Dark" (979-26873) and "Compliance (ISO/PCI) Light" (979-24054).
   Same layout/content in both modes; colours switch with the app theme. */

const TABS = [
  'Framework & Gap Register',
  'ISO ↔ PCI Cross-Mapping',
  'Open Gaps & Remediation (CAP)',
  'Audit Readiness Checklist',
];

const STATUS_OPTIONS = [
  ['COMPLIANT', 'Compliant'],
  ['PARTIAL', 'Partial'],
  ['NON_COMPLIANT', 'Non-Compliant'],
];
const FRAMEWORK_OPTIONS = [
  ['ISO_27001_2022', 'ISO 27001:2022'],
  ['PCI_DSS_V4', 'PCI-DSS v4.0'],
];
const SEVERITY_OPTIONS = [
  ['CRITICAL', 'Critical'],
  ['HIGH', 'High'],
  ['MEDIUM', 'Medium'],
  ['LOW', 'Low'],
];
const VERIFICATION_OPTIONS = [
  ['VERIFIED', 'Verified (Auditor Ready)'],
  ['PENDING_REVIEW', 'Pending Review'],
  ['REJECTED', 'Rejected'],
];

const statusClass = (s) => (s === 'COMPLIANT' ? 'is-green' : s === 'PARTIAL' ? 'is-amber' : 'is-red');
const severityClass = (s) => (s === 'CRITICAL' ? 'is-red' : s === 'HIGH' ? 'is-orange' : s === 'MEDIUM' ? 'is-amber' : 'is-green');
const frameworkClass = (f) => (f === 'ISO_27001_2022' ? 'is-green' : 'is-amber');
const barClass = (pct, forced) => forced || (pct >= 80 ? 'is-green' : pct >= 65 ? 'is-amber' : 'is-red');
const alertClass = (sev) => (sev === 'CRITICAL' || sev === 'HIGH' ? 'is-red' : sev === 'MEDIUM' ? 'is-amber' : 'is-blue');
const alertTag = (t) => (t === 'CVE_VIOLATION' ? '[CVE Violation]' : t === 'AI_EVIDENCE_ALERT' ? '[AI Evidence Alert]' : '[Audit Milestone]');

function UploadIcon() {
  return (
    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M12 16V4m0 0 4 4m-4-4L8 8" /><path d="M4 16v3a1 1 0 0 0 1 1h14a1 1 0 0 0 1-1v-3" />
    </svg>
  );
}
function DownloadIcon() {
  return (
    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M12 4v12m0 0 4-4m-4 4-4-4" /><path d="M4 16v3a1 1 0 0 0 1 1h14a1 1 0 0 0 1-1v-3" />
    </svg>
  );
}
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
function DocIcon() {
  return (
    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M6 2h8l4 4v16H6z" /><path d="M14 2v4h4" />
    </svg>
  );
}

function Progress({ pct, tone }) {
  return (
    <span className="cmp-bar" aria-hidden="true">
      <span className={`cmp-bar__fill ${barClass(pct, tone)}`} style={{ width: `${Math.max(0, Math.min(100, pct ?? 0))}%` }} />
    </span>
  );
}

function Modal({ title, subtitle, onClose, children, wide }) {
  return (
    <div className="cmp-overlay" role="presentation" onClick={onClose}>
      <div className={`cmp-modal${wide ? ' cmp-modal--wide' : ''}`} role="dialog" aria-modal="true" aria-label={title} onClick={(e) => e.stopPropagation()}>
        <button type="button" className="cmp-modal__x" aria-label="Close" onClick={onClose}>×</button>
        <h2>{title}</h2>
        {subtitle && <p className="cmp-modal__sub">{subtitle}</p>}
        {children}
      </div>
    </div>
  );
}

const EMPTY_FORM = {
  controlCode: '', framework: '', title: '', domain: '', severity: '', status: '',
  owner: '', linkedAssets: '', businessServiceName: '', gapDescription: '',
};

export default function CompliancePage() {
  const { hasRole } = useAuth();
  const canWrite = hasRole(...COMPLIANCE_WRITE_ROLES);

  const [tab, setTab] = useState(0);
  const [overview, setOverview] = useState(null);
  const [controls, setControls] = useState(null);
  const [mappings, setMappings] = useState(null);
  const [gaps, setGaps] = useState(null);
  const [checklist, setChecklist] = useState(null);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [busy, setBusy] = useState('');

  const [q, setQ] = useState('');
  const [status, setStatus] = useState('ALL');
  const [framework, setFramework] = useState('ALL');
  const [severity, setSeverity] = useState('ALL');
  const [page, setPage] = useState(0);

  const [logOpen, setLogOpen] = useState(false);
  const [form, setForm] = useState(EMPTY_FORM);
  const [uploadOpen, setUploadOpen] = useState(false);
  const [upload, setUpload] = useState({ controlId: '', artifactName: '', verificationStatus: 'VERIFIED', file: null });
  const [detail, setDetail] = useState(null);
  const [detailStatus, setDetailStatus] = useState('');
  const [evidenceName, setEvidenceName] = useState('');
  const fileRef = useRef(null);

  const loadOverview = useCallback(() => getComplianceOverview().then(setOverview).catch(() => {}), []);
  const loadControls = useCallback(
    () => listControls({ q, status, framework, severity, page, size: 10 }).then(setControls).catch(() => setError('Could not load compliance controls.')),
    [q, status, framework, severity, page],
  );
  const loadMappings = useCallback(() => listCrossMappings().then(setMappings).catch(() => {}), []);
  const [gapPage, setGapPage] = useState(0);
  const loadGaps = useCallback(() => listOpenGaps({ page: gapPage, size: 7 }).then(setGaps).catch(() => {}), [gapPage]);
  const loadChecklist = useCallback(() => getChecklist().then(setChecklist).catch(() => {}), []);

  useEffect(() => { loadOverview(); loadMappings(); loadGaps(); loadChecklist(); }, [loadOverview, loadMappings, loadGaps, loadChecklist]);
  useEffect(() => { loadControls(); }, [loadControls]);

  const refreshAll = () => { loadOverview(); loadControls(); loadMappings(); loadGaps(); loadChecklist(); };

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

  const resetFilters = () => { setQ(''); setStatus('ALL'); setFramework('ALL'); setSeverity('ALL'); setPage(0); };

  async function openDetail(id) {
    setError('');
    try {
      const d = await getControl(id);
      setDetail(d);
      setDetailStatus(d.control.status);
      setEvidenceName('');
    } catch {
      setError('Could not load control details.');
    }
  }

  async function saveGap(e) {
    e.preventDefault();
    const linked = form.linkedAssets.trim();
    const res = await act('log', () => createControl({
      controlCode: form.controlCode.trim(),
      framework: form.framework,
      title: form.title.trim(),
      domain: form.domain.trim(),
      severity: form.severity,
      status: form.status,
      owner: form.owner.trim() || null,
      linkedAssets: linked || null,
      businessServiceName: form.businessServiceName.trim() || null,
      gapDescription: form.gapDescription.trim() || null,
    }), () => 'Compliance gap saved to register.');
    if (res) { setLogOpen(false); setForm(EMPTY_FORM); }
  }

  async function saveUpload(e) {
    e.preventDefault();
    const fd = new FormData();
    fd.append('controlId', upload.controlId);
    fd.append('artifactName', upload.artifactName.trim());
    fd.append('verificationStatus', upload.verificationStatus);
    if (upload.file) fd.append('file', upload.file);
    const res = await act('upload', () => uploadEvidence(fd), () => 'Evidence uploaded and linked.');
    if (res) { setUploadOpen(false); setUpload({ controlId: '', artifactName: '', verificationStatus: 'VERIFIED', file: null }); }
  }

  async function saveDetail() {
    if (!detail) return;
    const c = detail.control;
    const res = await act('detail', () => updateControl(c.id, {
      controlCode: c.controlCode, framework: c.framework, title: c.title, domain: c.domain,
      themeGroup: c.themeGroup, status: detailStatus, severity: c.severity, owner: c.owner,
      linkedRiskCode: c.linkedRiskCode, linkedCveId: c.linkedCveId, linkedAssets: c.linkedAssets,
      businessServiceId: c.businessServiceId, businessServiceName: c.businessServiceName,
      gapDescription: c.gapDescription, capTaskCode: c.capTaskCode, targetClosureDate: c.targetClosureDate,
    }), () => 'Control assessment saved.');
    if (res) setDetail(null);
  }

  const ov = overview || {};
  const kpis = [
    { label: 'Overall Compliance Score', value: `${ov.overallComplianceScore ?? 0}%`, caption: 'Combined ISO 27001 & PCI-DSS' },
    { label: 'ISO 27001:2022 Status', value: `${ov.iso27001Score ?? 0}%`, caption: `${ov.isoImplementedCount ?? 0}/${ov.isoTotalCount ?? 0} Controls Implemented` },
    { label: 'PCI-DSS v4.0 Status', value: `${ov.pciDssScore ?? 0}%`, caption: `${ov.pciOpenGapsCount ?? 0} Open Compliance Gaps` },
    {
      label: 'Open Compliance Gaps', value: `${ov.openComplianceGaps ?? 0}`,
      caption: (<><span className="cmp-red">{ov.openCriticalGaps ?? 0} Critical</span><span className="cmp-amber">{ov.openHighGaps ?? 0} High</span></>),
    },
    { label: 'Verified Evidence', value: `${ov.verifiedEvidencePercentage ?? 0}%`, caption: `${ov.pendingReviewEvidenceCount ?? 0} Evidence Pending Review` },
    {
      label: 'Active Remediation CAPs', value: `${ov.activeRemediationCaps ?? 0} Tasks`,
      caption: (<><span className="cmp-red">{ov.overdueCapsCount ?? 0} Overdue</span><span className="cmp-green">{ov.onTrackCapsCount ?? 0} On Track</span></>),
    },
  ];

  const pciTones = ['is-green', 'is-amber', 'is-red', 'is-blue', 'is-blue', 'is-amber'];
  const controlRows = controls?.content || [];
  const total = controls?.totalElements ?? 0;
  const totalPages = controls?.totalPages ?? 1;
  const from = total === 0 ? 0 : page * 10 + 1;
  const to = Math.min(total, page * 10 + controlRows.length);
  const pageNums = [...new Set([0, 1, 2].filter((n) => n < totalPages))];

  return (
    <div className="cmp-page">
      <div className="cmp-head">
        <div>
          <h1>Compliance (ISO 27001 &amp; PCI-DSS)</h1>
          <p>Unified compliance posture, gap analysis, cross-framework control mapping, and audit readiness across ISO/IEC 27001:2022 and PCI-DSS v4.0.</p>
        </div>
        <div className="cmp-head__btns">
          {canWrite && (
            <button type="button" className="cmp-btn" onClick={() => setUploadOpen(true)}><UploadIcon /> Upload Evidence</button>
          )}
          <button type="button" className="cmp-btn" disabled={busy === 'export'} onClick={() => act('export', downloadComplianceReport)}>
            <DownloadIcon /> Export Report (CSV)
          </button>
          {canWrite && (
            <button
              type="button" className="cmp-btn" disabled={busy === 'ai'}
              onClick={() => act('ai', runAiGapMapper, (r) => `AI Gap Mapper scanned ${r.scannedControls} controls and generated ${r.generatedAlerts} alerts.`)}
            >
              <span className="cmp-spark"><SparkleIcon /></span> Run AI Gap Mapper
            </button>
          )}
          {canWrite && (
            <button type="button" className="cmp-btn cmp-btn--primary" onClick={() => setLogOpen(true)}>+ Log Compliance Gap</button>
          )}
        </div>
      </div>

      {notice && <p className="cmp-notice" role="status">{notice}</p>}
      {error && <p className="cmp-error" role="alert">{error}</p>}

      <section className="cmp-kpis" aria-label="Compliance KPIs">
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
          <h2>ISO 27001:2022 Themes Readiness</h2>
          <p className="cmp-panel__sub">Annex A Category Breakdown</p>
          {(ov.isoThemesReadiness || []).map((t) => (
            <div key={t.themeGroup} className="cmp-meter">
              <span>{t.label} ({t.totalControls})</span>
              <Progress pct={t.readinessPercentage} tone="is-green" />
              <b>{t.readinessPercentage}%</b>
            </div>
          ))}
          {!ov.isoThemesReadiness?.length && <p className="cmp-muted">No ISO theme data yet.</p>}
        </article>

        <article className="cmp-card cmp-panel">
          <h2>PCI-DSS v4.0 Core Requirements</h2>
          <p className="cmp-panel__sub">Categorized by 12 Core Domains</p>
          {(ov.pciRequirementsReadiness || []).map((t, i) => (
            <div key={t.themeGroup} className="cmp-meter">
              <span>{t.label.replace(/^Req ([\d–-]+) /, 'Req $1: ')}</span>
              <Progress pct={t.readinessPercentage} tone={pciTones[i]} />
              <b>{t.readinessPercentage}%</b>
            </div>
          ))}
          {!ov.pciRequirementsReadiness?.length && <p className="cmp-muted">No PCI requirement data yet.</p>}
        </article>

        <article className="cmp-card cmp-panel">
          <h2>Audit Readiness &amp; AI Queue</h2>
          <p className="cmp-panel__sub">Continuous anomaly detection</p>
          <div className="cmp-meter cmp-meter--score">
            <span>External Audit Readiness Score</span>
            <Progress pct={ov.externalAuditReadinessScore ?? 0} tone="is-green" />
            <b>{ov.externalAuditReadinessScore ?? 0}%</b>
          </div>
          <div className="cmp-alerts">
            {(ov.aiAlerts || []).map((a) => (
              <button
                key={a.id} type="button" className={`cmp-alert ${alertClass(a.severity)}`}
                onClick={() => a.controlId && openDetail(a.controlId)}
              >
                <strong>{alertTag(a.alertType)} {a.title}</strong>
                <span>{a.message}</span>
              </button>
            ))}
            {!ov.aiAlerts?.length && <p className="cmp-muted">No AI alerts yet.</p>}
          </div>
        </article>
      </section>

      <div className="cmp-tabs" role="tablist" aria-label="Compliance sections">
        {TABS.map((t, i) => (
          <button key={t} type="button" role="tab" aria-selected={tab === i} className={tab === i ? 'active' : ''} onClick={() => setTab(i)}>
            {tab === i && <span className="cmp-tabs__dot" aria-hidden="true" />}{t}
          </button>
        ))}
      </div>

      {tab === 0 && (
        <section className="cmp-card cmp-tablecard">
          <div className="cmp-filters">
            <label className="cmp-search">
              <SearchIcon />
              <input
                type="search" value={q} placeholder="Search ID, control, owner, asset, risk..."
                aria-label="Search controls"
                onChange={(e) => { setQ(e.target.value); setPage(0); }}
              />
            </label>
            <select aria-label="Filter by status" value={status} onChange={(e) => { setStatus(e.target.value); setPage(0); }}>
              <option value="ALL">All Status</option>
              {STATUS_OPTIONS.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
            </select>
            <select aria-label="Filter by framework" value={framework} onChange={(e) => { setFramework(e.target.value); setPage(0); }}>
              <option value="ALL">All Framework</option>
              {FRAMEWORK_OPTIONS.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
            </select>
            <select aria-label="Filter by priority" value={severity} onChange={(e) => { setSeverity(e.target.value); setPage(0); }}>
              <option value="ALL">All Priority</option>
              {SEVERITY_OPTIONS.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
            </select>
            <button type="button" className="cmp-reset" onClick={resetFilters}><ResetIcon /> Reset</button>
          </div>

          <div className="cmp-tablewrap">
            <table className="cmp-table">
              <thead>
                <tr>
                  <th>CONTROL / REQ ID</th><th>FRAMEWORK</th><th>TITLE &amp; DOMAIN</th><th>STATUS</th>
                  <th>GAP SEVERITY</th><th>LINKED RISK / CVE</th><th>LINKED ASSETS</th><th>EVIDENCE</th>
                  <th>OWNER</th><th>ACTION</th>
                </tr>
              </thead>
              <tbody>
                {controlRows.map((c) => (
                  <tr key={c.id}>
                    <td className="cmp-mono">{c.controlCode}</td>
                    <td><span className={`cmp-pill ${frameworkClass(c.framework)}`}>{c.frameworkLabel}</span></td>
                    <td><div className="cmp-celltitle">{c.title}</div><div className="cmp-muted">{c.domain}</div></td>
                    <td><span className={`cmp-dot ${statusClass(c.status)}`}>●</span> {c.statusLabel}</td>
                    <td><span className={`cmp-pill ${severityClass(c.severity)}`}>{c.severityLabel}</span></td>
                    <td>
                      <span className="cmp-pills">
                        {c.linkedRiskCode && <span className="cmp-pill is-blue">{c.linkedRiskCode}</span>}
                        {c.linkedCveId && <span className="cmp-pill is-red">{c.linkedCveId}</span>}
                        {!c.linkedRiskCode && !c.linkedCveId && <span className="cmp-muted">None</span>}
                      </span>
                    </td>
                    <td>{c.linkedAssets || '—'}</td>
                    <td>{c.evidenceCount} files</td>
                    <td>{c.owner || '—'}</td>
                    <td><button type="button" className="cmp-inspect" onClick={() => openDetail(c.id)}>Inspect</button></td>
                  </tr>
                ))}
                {!controlRows.length && (
                  <tr><td colSpan="10" className="cmp-empty">No compliance controls yet.</td></tr>
                )}
              </tbody>
            </table>
          </div>

          <div className="cmp-pager">
            <span>Showing {from} to {to} of {total} controls</span>
            <span className="cmp-pager__btns">
              <button type="button" disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</button>
              {pageNums.map((n) => (
                <button key={n} type="button" className={page === n ? 'active' : ''} onClick={() => setPage(n)}>{n + 1}</button>
              ))}
              {totalPages > 3 && <span aria-hidden="true">...</span>}
              <button type="button" disabled={page >= totalPages - 1} onClick={() => setPage(page + 1)}>Next</button>
            </span>
          </div>
        </section>
      )}

      {tab === 1 && (
        <section className="cmp-card cmp-tablecard">
          <div className="cmp-cardhead">
            <h2>ISO/IEC 27001:2022 ↔ PCI-DSS v4.0 Cross-Mapping Matrix</h2>
            <p>“Collect Once, Comply Many” — Shared evidence artifacts mapped across overlapping control objectives</p>
          </div>
          <div className="cmp-tablewrap">
            <table className="cmp-table cmp-table--mapping">
              <colgroup><col className="c1" /><col className="c2" /><col className="c3" /><col className="c4" /><col className="c5" /></colgroup>
              <thead>
                <tr>
                  <th>ISO 27001:2022 CONTROL</th><th>PCI-DSS V4.0 REQUIREMENT</th>
                  <th>CONTROL OBJECTIVE</th><th>SHARED EVIDENCE ARTIFACTS</th><th>COVERAGE STATUS</th>
                </tr>
              </thead>
              <tbody>
                {(mappings?.items || []).map((m) => (
                  <tr key={m.id}>
                    <td><span className="cmp-pill is-green">{m.isoControlCode}{m.isoControlLabel ? ` (${m.isoControlLabel})` : ''}</span></td>
                    <td><span className="cmp-pill is-amber">{m.pciRequirementLabel}</span></td>
                    <td>{m.controlObjective}</td>
                    <td>{m.sharedEvidenceArtifacts}</td>
                    <td><span className={`cmp-pill ${statusClass(m.coverageStatus)}`}>● {m.coverageStatusLabel}</span></td>
                  </tr>
                ))}
                {!mappings?.items?.length && (
                  <tr><td colSpan="5" className="cmp-empty">No cross-mappings yet.</td></tr>
                )}
              </tbody>
            </table>
          </div>
          <div className="cmp-pager">
            <span>
              Showing {mappings?.totalMapped ?? 0} mapped controls • <span className="cmp-dot is-green">●</span> {mappings?.compliantCount ?? 0} Compliant •{' '}
              <span className="cmp-dot is-amber">●</span> {mappings?.partialCount ?? 0} Partial •{' '}
              <span className="cmp-dot is-red">●</span> {mappings?.nonCompliantCount ?? 0} Non-Compliant
            </span>
            <span>Artifact Mapping Version: {mappings?.mappingVersion || '2024.4'} (Aligned with ISO 27001:2022 &amp; PCI-DSS v4.0.1)</span>
          </div>
        </section>
      )}

      {tab === 2 && (
        <section className="cmp-card cmp-tablecard">
          <div className="cmp-cardhead cmp-cardhead--row">
            <div>
              <h2>Open Compliance Gaps &amp; Remediation (CAP)</h2>
              <p>All Partial and Non-Compliant requirements tracked through formal Risk Register and Corrective Action Plans</p>
            </div>
            <div className="cmp-tracking">
              <span>Tracking:&nbsp; {gaps?.activeTasks ?? 0} Active Tasks</span>
              <span className="cmp-red">{gaps?.criticalCount ?? 0} Critical</span>
              <span className="cmp-amber">{gaps?.highCount ?? 0} High</span>
              <span>{gaps?.mediumCount ?? 0} Medium</span>
            </div>
          </div>
          <div className="cmp-tablewrap">
            <table className="cmp-table">
              <thead>
                <tr>
                  <th>CONTROL ID</th><th>GAP DESCRIPTION</th><th>BUSINESS SERVICE IMPACTED</th>
                  <th>LINKED RISK ID</th><th>CAP TASK ID</th><th>TARGET CLOSURE</th><th>ACTION</th>
                </tr>
              </thead>
              <tbody>
                {(gaps?.content || []).map((c) => (
                  <tr key={c.id}>
                    <td>
                      <div className="cmp-mono">{c.controlCode}</div>
                      <span className={`cmp-pill cmp-pill--rect ${severityClass(c.severity)}`}>{c.severityLabel}</span>
                    </td>
                    <td className="cmp-gapdesc">{c.gapDescription || c.title}</td>
                    <td>{c.businessServiceName || '—'}</td>
                    <td>{c.linkedRiskCode ? <span className="cmp-pill is-blue">{c.linkedRiskCode}</span> : '—'}</td>
                    <td>{c.capTaskCode ? <span className="cmp-pill is-blue">{c.capTaskCode}</span> : '—'}</td>
                    <td>{c.targetClosureDate ? <span className="cmp-pill is-amber">{c.targetClosureDate}</span> : '—'}</td>
                    <td>
                      {canWrite && (
                        <button
                          type="button" className="cmp-inspect" disabled={busy === `rem-${c.id}`}
                          onClick={() => act(`rem-${c.id}`, () => markRemediated(c.id), () => `${c.controlCode} marked remediated.`)}
                        >
                          Mark Remediated
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
                {!gaps?.content?.length && (
                  <tr><td colSpan="7" className="cmp-empty">No open compliance gaps.</td></tr>
                )}
              </tbody>
            </table>
          </div>
          <div className="cmp-pager">
            <span>Showing <b>{gaps?.content?.length ?? 0}</b> of <b>{gaps?.totalElements ?? 0}</b> items</span>
            <span className="cmp-pager__btns">
              <button type="button" disabled={gapPage === 0} onClick={() => setGapPage(gapPage - 1)}>‹ Previous</button>
              {[0, 1, 2].filter((n) => n < (gaps?.totalPages ?? 1)).map((n) => (
                <button key={n} type="button" className={gapPage === n ? 'active' : ''} onClick={() => setGapPage(n)}>{n + 1}</button>
              ))}
              {(gaps?.totalPages ?? 1) > 3 && <span aria-hidden="true">...</span>}
              <button type="button" disabled={gapPage >= (gaps?.totalPages ?? 1) - 1} onClick={() => setGapPage(gapPage + 1)}>Next ›</button>
            </span>
          </div>
        </section>
      )}

      {tab === 3 && (
        <section className="cmp-card cmp-tablecard">
          <div className="cmp-cardhead cmp-cardhead--row">
            <div>
              <h2>External Audit Readiness Checklist (ISO 27001 &amp; PCI-DSS QSA)</h2>
              <p>Interactive pre-audit verification — checking items dynamically updates the global Audit Readiness Score</p>
            </div>
            <div className="cmp-overall">
              <span>Overall Readiness</span>
              <b>{checklist?.overallReadinessPercentage ?? 0}%</b>
              <Progress pct={checklist?.overallReadinessPercentage ?? 0} tone="is-green" />
            </div>
          </div>
          <div className="cmp-checkgrid">
            {(checklist?.categories || []).map((cat) => (
              <article key={cat.category} className="cmp-checkcard">
                <div className="cmp-checkcard__head">
                  <h3>{cat.label}</h3>
                  <span className="cmp-donepill">{cat.completedCount}/{cat.totalCount} Done</span>
                </div>
                {cat.items.map((item) => (
                  <label key={item.id} className="cmp-checkitem">
                    <input
                      type="checkbox" checked={item.completed} disabled={!canWrite || busy === `chk-${item.id}`}
                      onChange={(e) => act(`chk-${item.id}`, () => toggleChecklistItem(item.id, e.target.checked))}
                    />
                    <span>{item.title}</span>
                  </label>
                ))}
                {!cat.items.length && <p className="cmp-muted">No checklist items yet.</p>}
              </article>
            ))}
            {!checklist?.categories?.length && <p className="cmp-muted">No audit readiness checklist yet.</p>}
          </div>
        </section>
      )}

      {logOpen && (
        <Modal title="Log New Compliance Gap / Requirement" subtitle="Register an ISO 27001:2022 or PCI-DSS v4.0 control assessment" onClose={() => setLogOpen(false)}>
          <form className="cmp-form" onSubmit={saveGap}>
            <div className="cmp-form__row">
              <label>Control / Req ID
                <input required value={form.controlCode} placeholder="e.g. PCI-Req-11.5" onChange={(e) => setForm({ ...form, controlCode: e.target.value })} />
              </label>
              <label>Framework
                <select required value={form.framework} onChange={(e) => setForm({ ...form, framework: e.target.value })}>
                  <option value="" disabled>Choose framework</option>
                  {FRAMEWORK_OPTIONS.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
                </select>
              </label>
            </div>
            <label>Control Title
              <input required value={form.title} placeholder="e.g. File Integrity Monitoring on CDE Servers" onChange={(e) => setForm({ ...form, title: e.target.value })} />
            </label>
            <div className="cmp-form__row">
              <label>Domain
                <input required value={form.domain} placeholder="e.g. A.8 Technological / Req 11" onChange={(e) => setForm({ ...form, domain: e.target.value })} />
              </label>
              <label>Gap Severity
                <select required value={form.severity} onChange={(e) => setForm({ ...form, severity: e.target.value })}>
                  <option value="" disabled>Choose severity</option>
                  {SEVERITY_OPTIONS.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
                </select>
              </label>
            </div>
            <div className="cmp-form__row">
              <label>Status
                <select required value={form.status} onChange={(e) => setForm({ ...form, status: e.target.value })}>
                  <option value="" disabled>Choose status</option>
                  {STATUS_OPTIONS.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
                </select>
              </label>
              <label>Control Owner
                <input value={form.owner} placeholder="e.g. SecOps Lead" onChange={(e) => setForm({ ...form, owner: e.target.value })} />
              </label>
            </div>
            <label>Linked Assets &amp; Business Service
              <input value={form.linkedAssets} placeholder="e.g. API-Payment-Srv (Online Checkout)" onChange={(e) => setForm({ ...form, linkedAssets: e.target.value })} />
            </label>
            <label>Gap Description
              <textarea rows="3" value={form.gapDescription} placeholder="Describe the compliance gap and remediation requirement..." onChange={(e) => setForm({ ...form, gapDescription: e.target.value })} />
            </label>
            <div className="cmp-form__btns">
              <button type="button" className="cmp-btn" onClick={() => setLogOpen(false)}>Cancel</button>
              <button type="submit" className="cmp-btn cmp-btn--primary" disabled={busy === 'log'}>+ Save to Register</button>
            </div>
          </form>
        </Modal>
      )}

      {uploadOpen && (
        <Modal title="Upload Compliance Evidence" subtitle="Attach audit artifacts directly to an ISO 27001 or PCI-DSS requirement" onClose={() => setUploadOpen(false)}>
          <form className="cmp-form" onSubmit={saveUpload}>
            <label>Target Control / Requirement
              <select required value={upload.controlId} onChange={(e) => setUpload({ ...upload, controlId: e.target.value })}>
                <option value="" disabled>Choose control</option>
                {controlRows.map((c) => <option key={c.id} value={c.id}>{c.controlCode} — {c.title}</option>)}
              </select>
            </label>
            <label>Evidence Artifact Name
              <input required value={upload.artifactName} placeholder="e.g. AES256_KeyRotation_AuditLog_Q4.pdf" onChange={(e) => setUpload({ ...upload, artifactName: e.target.value })} />
            </label>
            <div>
              <span className="cmp-form__label">Artifact File</span>
              <button type="button" className="cmp-dropzone" onClick={() => fileRef.current?.click()}>
                <UploadIcon />
                <span>{upload.file ? upload.file.name : 'Click to browse or drag and drop'}</span>
                <small>PDF, PNG, JPG, or CSV up to 25MB</small>
              </button>
              <input
                ref={fileRef} type="file" hidden accept=".pdf,.png,.jpg,.jpeg,.csv"
                onChange={(e) => setUpload({ ...upload, file: e.target.files?.[0] || null })}
              />
            </div>
            <label>Verification Status
              <select value={upload.verificationStatus} onChange={(e) => setUpload({ ...upload, verificationStatus: e.target.value })}>
                {VERIFICATION_OPTIONS.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
              </select>
            </label>
            <div className="cmp-form__btns">
              <button type="button" className="cmp-btn" onClick={() => setUploadOpen(false)}>Cancel</button>
              <button type="submit" className="cmp-btn cmp-btn--primary" disabled={busy === 'upload'}><UploadIcon /> Upload &amp; Link Evidence</button>
            </div>
          </form>
        </Modal>
      )}

      {detail && (
        <Modal title="Compliance Gap Details" onClose={() => setDetail(null)} wide>
          <div className="cmp-detail">
            <div className="cmp-pills">
              <span className="cmp-pill is-blue">{detail.control.controlCode}</span>
              <span className={`cmp-pill ${frameworkClass(detail.control.framework)}`}>{detail.control.frameworkLabel}</span>
              <span className={`cmp-pill ${severityClass(detail.control.severity)}`}>{detail.control.severityLabel} Priority</span>
            </div>
            <h3>{detail.control.title}</h3>
            <p className="cmp-muted">Domain: {detail.control.domain} • Owner: {detail.control.owner || '—'}</p>

            <div className="cmp-detail__statusrow">
              <label>Compliance Status (Live Update)
                <select value={detailStatus} disabled={!canWrite} onChange={(e) => setDetailStatus(e.target.value)}>
                  {STATUS_OPTIONS.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
                </select>
              </label>
              {canWrite && (
                <button
                  type="button" className="cmp-btn cmp-btn--primary" disabled={busy === 'escalate'}
                  onClick={async () => {
                    const res = await act('escalate', () => escalateToCap(detail.control.id, {}), () => 'Escalated to CAP task.');
                    if (res) openDetail(detail.control.id);
                  }}
                >
                  + Escalate to CAP Task
                </button>
              )}
            </div>

            <h4>Requirement &amp; Gap Description</h4>
            <div className="cmp-detail__box">
              {detail.control.gapDescription || '—'}
              {detail.control.linkedCveId && <> <span className="cmp-pill is-red">{detail.control.linkedCveId}</span></>}
            </div>

            <h4>Cross-Module GRC Traceability</h4>
            <div className="cmp-trace">
              <div><span>Linked Assets</span><span className="cmp-pills">{detail.control.linkedAssets ? <span className="cmp-pill is-green">{detail.control.linkedAssets}</span> : '—'}</span></div>
              <div><span>Business Service</span><span className="cmp-link">{detail.control.businessServiceName ? `${detail.control.businessServiceName} ↗` : '—'}</span></div>
              <div>
                <span>Risk Register &amp; CVEs</span>
                <span className="cmp-pills">
                  {detail.control.linkedRiskCode && <span className="cmp-pill is-blue">{detail.control.linkedRiskCode}</span>}
                  {detail.control.linkedCveId && <span className="cmp-pill is-red">{detail.control.linkedCveId}</span>}
                  {!detail.control.linkedRiskCode && !detail.control.linkedCveId && '—'}
                </span>
              </div>
              <div><span>Remediation CAP</span><span className="cmp-pills">{detail.control.capTaskCode ? <span className="cmp-pill is-blue">{detail.control.capTaskCode}</span> : '—'}</span></div>
            </div>

            <h4>Attached Evidence ({detail.evidence?.length ?? 0})</h4>
            {(detail.evidence || []).map((ev) => (
              <div key={ev.id} className="cmp-evidence">
                <DocIcon />
                <span>{ev.artifactName}</span>
                <span className={`cmp-pill ${ev.verificationStatus === 'VERIFIED' ? 'is-green' : ev.verificationStatus === 'REJECTED' ? 'is-red' : 'is-amber'}`}>
                  ● {ev.verificationStatusLabel}
                </span>
              </div>
            ))}
            {canWrite && (
              <div className="cmp-add-evidence">
                <input
                  value={evidenceName} placeholder="Add evidence filename (e.g. Audit_Log_Q4.pdf)"
                  aria-label="Add evidence filename"
                  onChange={(e) => setEvidenceName(e.target.value)}
                />
                <button
                  type="button" className="cmp-btn cmp-btn--primary" disabled={!evidenceName.trim() || busy === 'add-ev'}
                  onClick={async () => {
                    const res = await act('add-ev', () => addEvidence(detail.control.id, { artifactName: evidenceName.trim(), verificationStatus: 'PENDING_REVIEW' }));
                    if (res) openDetail(detail.control.id);
                  }}
                >
                  + Add
                </button>
              </div>
            )}

            <div className="cmp-form__btns">
              <button type="button" className="cmp-btn" onClick={() => setDetail(null)}>Cancel</button>
              {canWrite && (
                <button type="button" className="cmp-btn cmp-btn--primary" disabled={busy === 'detail'} onClick={saveDetail}>
                  Save Control Assessment
                </button>
              )}
            </div>
          </div>
        </Modal>
      )}
    </div>
  );
}
