import { useCallback, useEffect, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { levelOf } from '../utils/risk';
import {
  CLEVEL_WRITE_ROLES, approveDecision, authorizeMitigation, downloadBoardPack,
  downloadServiceBrief, generateAiBriefing, getCLevelOverview, getCLevelService,
  getQuadrant, listApprovals, listCLevelServices, listConvergence,
  listRegulatoryPosture, requestReview,
} from '../services/cLevelApi';

const TABS = [
  'Business Service Financial Exposure (FAIR / ALE)',
  'Framework & Regulatory Posture',
  'PenTest ↔ SOC ↔ GRC Convergence',
  'Board Decisions & Approvals',
];
const PERIODS = [['Q4_2026', 'Q4 2026'], ['6M', '6M Trend'], ['12M', '12M YoY']];
const dash = (v) => (v == null || v === '' ? '–' : v);
const money = (v) => {
  if (v == null) return '–';
  const n = Number(v);
  if (Math.abs(n) >= 1e6) return `$${(n / 1e6).toFixed(2)}M`;
  if (Math.abs(n) >= 1e3) return `$${Math.round(n / 1e3)}k`;
  return `$${n.toLocaleString('en-US')}`;
};
const appetiteClass = (s) => (s === 'EXCEEDS_APPETITE' ? 'red' : s === 'NEAR_LIMIT' ? 'amber' : 'green');
const severityClass = (s) => (s === 'CRITICAL' ? 'red' : s === 'HIGH' ? 'amber' : 'green');
const advisorClass = (p) => (p === 'CRITICAL' ? 'red' : p === 'HIGH' ? 'amber' : 'green');

function Trajectory({ points }) {
  const W = 520, H = 230, padL = 34, padR = 14, padT = 16, padB = 30;
  const iw = W - padL - padR, ih = H - padT - padB;
  const maxAle = Math.max(1, ...points.map((p) => Number(p.residualAleMillions) || 0));
  const x = (i) => padL + (points.length <= 1 ? iw / 2 : (i * iw) / (points.length - 1));
  const yPct = (v) => padT + ih - (Math.min(100, Math.max(0, v)) / 100) * ih;
  const yAle = (v) => padT + ih - ((Number(v) || 0) / maxAle) * ih;
  const line = (fn) => points.map((p, i) => `${i ? 'L' : 'M'}${x(i).toFixed(1)},${fn(p).toFixed(1)}`).join(' ');
  return (
    <svg className="cl-chart" viewBox={`0 0 ${W} ${H}`} role="img" aria-label="Cyber risk and exposure trajectory">
      {[0, 25, 50, 75, 100].map((g) => (
        <g key={g}>
          <line x1={padL} x2={W - padR} y1={yPct(g)} y2={yPct(g)} className="cl-chart__grid" />
          <text x={padL - 6} y={yPct(g) + 3} textAnchor="end" className="cl-chart__axis">{g}%</text>
        </g>
      ))}
      <path d={line((p) => yAle(p.residualAleMillions))} className="cl-chart__line cl-chart__line--pink" />
      <path d={line((p) => yPct(p.cyberPosturePct))} className="cl-chart__line cl-chart__line--green" />
      <path d={line((p) => yPct(p.compliancePct))} className="cl-chart__line cl-chart__line--blue" />
      {points.map((p, i) => (
        <g key={p.label}>
          <circle cx={x(i)} cy={yAle(p.residualAleMillions)} r="3" className="cl-chart__dot cl-chart__dot--pink" />
          <circle cx={x(i)} cy={yPct(p.cyberPosturePct)} r="3" className="cl-chart__dot cl-chart__dot--green" />
          <circle cx={x(i)} cy={yPct(p.compliancePct)} r="3" className="cl-chart__dot cl-chart__dot--blue" />
          <text x={x(i)} y={H - 8} textAnchor="middle" className="cl-chart__axis">{p.label}</text>
        </g>
      ))}
    </svg>
  );
}

export default function CLevelPage() {
  const { hasRole } = useAuth();
  const canEdit = hasRole(...CLEVEL_WRITE_ROLES);
  const [tab, setTab] = useState(0);
  const [period, setPeriod] = useState('Q4_2026');
  const [unit, setUnit] = useState('ALL');
  const [mode, setMode] = useState('RESIDUAL');
  const [overview, setOverview] = useState(null);
  const [services, setServices] = useState([]);
  const [posture, setPosture] = useState([]);
  const [convergence, setConvergence] = useState([]);
  const [approvals, setApprovals] = useState([]);
  const [briefing, setBriefing] = useState(null);
  const [detail, setDetail] = useState(null);
  const [quadrant, setQuadrant] = useState(null);
  const [notice, setNotice] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    try {
      const [o, s, r, c, a] = await Promise.all([
        getCLevelOverview({ period, businessUnit: unit }),
        listCLevelServices({ businessUnit: unit }),
        listRegulatoryPosture(), listConvergence(), listApprovals(),
      ]);
      setOverview(o); setServices(s); setPosture(r); setConvergence(c); setApprovals(a);
    } catch { setError('Could not load C-Level dashboard data.'); }
  }, [period, unit]);
  useEffect(() => { load(); }, [load]);

  const act = async (fn, msg) => {
    setBusy(true); setError('');
    try { const r = await fn(); if (msg) setNotice(msg); await load(); return r; }
    catch (e) { setError(e?.response?.data?.message || 'Action failed.'); return null; }
    finally { setBusy(false); }
  };

  const openBriefing = async () => {
    setBusy(true); setError('');
    try { setBriefing(await generateAiBriefing({ businessUnit: unit })); }
    catch { setError('Could not generate the AI Board Briefing.'); }
    finally { setBusy(false); }
  };
  const openDetail = async (id) => {
    try { setDetail(await getCLevelService(id)); }
    catch { setError('Could not load the service detail.'); }
  };
  const openQuadrant = async (likelihood, impact) => {
    try { setQuadrant(await getQuadrant({ mode, likelihood, impact, businessUnit: unit })); }
    catch { setError('Could not load the heatmap quadrant.'); }
  };

  const o = overview;
  const kpis = o ? [
    ['Enterprise Cyber Posture Score', `${o.enterpriseCyberPostureScore} / 100`, '+6.4% QoQ', 'green', 'Weighted GRC, PenTest & SOC Index'],
    ['Financial Exposure (Residual ALE)', money(o.totalResidualAleUsd), `-${o.aleReductionPct}% vs Inherent`, 'green', `vs ${money(o.totalInherentAleUsd)} Inherent Exposure`],
    ['Critical Services Above Appetite', `${o.servicesAboveAppetiteCount} / ${o.totalServicesCount}`, `${o.servicesAboveAppetiteCount} Above Limit`, 'red', `Exceeding ${money(o.appetiteThresholdUsd)} residual threshold`],
    ['Unified Compliance Readiness', `${o.unifiedComplianceReadinessPct}%`, '+5.2% QoQ', 'green', `ISO 27001: ${o.iso27001ReadinessPct}% • PCI DSS v4.0: ${o.pciDssReadinessPct}%`],
    ['Offensive-to-Defensive MTTR', `${o.mttrDays} Days`, '-38% QoQ', 'green', `${o.activeKevsCount} Active KEVs / ${o.criticalPentestCount} PenTest Crit`],
    ['Governance & Audit Readiness', `${o.governanceAuditReadinessPct}%`, 'Stage 2: 42d', 'amber', `${o.pendingSignOffCount} Pending Sign-Off • 1 Major NCR`],
  ] : [];
  const cells = mode === 'INHERENT' ? o?.inherentHeatmap : o?.residualHeatmap;
  const cellCount = (l, i) => cells?.find((c) => c.likelihood === l && c.impact === i)?.serviceCount ?? 0;

  return (
    <div className="cl-page">
      <div className="cl-head">
        <div>
          <h1>C-Level Cyber Risk &amp; Governance Dashboard</h1>
          <p>Unified board-level posture bridging GRC compliance, offensive PenTest findings, defensive SOC telemetry, and financial risk exposure.</p>
        </div>
        <div className="cl-head__side">
          <div className="cl-head__btns">
            <button className="cl-btn" onClick={() => downloadBoardPack({ businessUnit: unit }).catch(() => setError('Export failed.'))}>
              <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true"><path d="M12 4v11m0 0 4-4m-4 4-4-4" /><path d="M4 17v2a1 1 0 0 0 1 1h14a1 1 0 0 0 1-1v-2" /></svg>
              Export Board Pack (CSV)
            </button>
            <button className="cl-btn" disabled={busy} onClick={openBriefing}>
              <svg viewBox="0 0 24 24" width="14" height="14" fill="currentColor" className="cl-spark" aria-hidden="true"><path d="M12 2l1.8 6.2L20 10l-6.2 1.8L12 18l-1.8-6.2L4 10l6.2-1.8L12 2Z" /></svg>
              AI Board Briefing
            </button>
          </div>
          <div className="cl-filters">
            <div className="cl-segmented" role="group" aria-label="Period">
              {PERIODS.map(([v, l]) => (
                <button key={v} className={period === v ? 'active' : ''} onClick={() => setPeriod(v)}>{l}</button>
              ))}
            </div>
            <select aria-label="Business unit" value={unit} onChange={(e) => setUnit(e.target.value)}>
              <option value="ALL">All Enterprise Units (Consolidated)</option>
              {(o?.availableBusinessUnits || []).map((u) => <option key={u} value={u}>{u}</option>)}
            </select>
          </div>
        </div>
      </div>
      {notice && <p className="cl-notice" role="status">{notice}</p>}
      {error && <p className="cl-error" role="alert">{error}</p>}

      <section className="cl-kpis">
        {kpis.map(([label, value, pill, tone, caption]) => (
          <article key={label} className="cl-kpi">
            <div className="cl-kpi__top"><span>{label}</span><em className={`cl-trend cl-trend--${tone}`}>{pill}</em></div>
            <strong>{value}</strong>
            <small>{caption}</small>
          </article>
        ))}
      </section>

      <section className="cl-middle">
        <article className="cl-panel">
          <div className="cl-panel__head">
            <h2>5×5 Enterprise Risk Heatmap</h2>
            <div className="cl-toggle" role="group" aria-label="Heatmap mode">
              {['INHERENT', 'RESIDUAL'].map((m) => (
                <button key={m} className={mode === m ? 'active' : ''} onClick={() => setMode(m)}>
                  {m === 'INHERENT' ? 'Inherent' : 'Residual'}
                </button>
              ))}
            </div>
          </div>
          <div className="cl-heat">
            <span className="cl-heat__ylabel">LIKELIHOOD (1–5)</span>
            <div className="cl-heat__grid">
              {[5, 4, 3, 2, 1].map((l) => [1, 2, 3, 4, 5].map((i) => {
                const count = cellCount(l, i);
                return (
                  <button
                    key={`${l}-${i}`}
                    className={`cl-heat__cell lvl-bg--${levelOf(l * i).toLowerCase()}`}
                    title={`Likelihood ${l} × Impact ${i}: ${count} service${count === 1 ? '' : 's'}`}
                    onClick={() => openQuadrant(l, i)}
                  >
                    <small>L{l}×I{i}</small>
                    <b>{count || '–'}</b>
                  </button>
                );
              }))}
            </div>
            <span className="cl-heat__xlabel">BUSINESS &amp; FINANCIAL IMPACT (1–5)</span>
          </div>
        </article>

        <article className="cl-panel">
          <div className="cl-panel__head">
            <h2>Cyber Risk &amp; Exposure Trajectory</h2>
            <span className="cl-panel__tag">{PERIODS.find(([v]) => v === period)?.[1]}</span>
          </div>
          {o?.trajectory?.length ? <Trajectory points={o.trajectory} /> : <p className="cl-muted">No trajectory data.</p>}
          <ul className="cl-legend">
            <li><i className="cl-legend__dot cl-legend__dot--pink" />Residual ALE ($M)</li>
            <li><i className="cl-legend__dot cl-legend__dot--green" />Cyber Posture (%)</li>
            <li><i className="cl-legend__dot cl-legend__dot--blue" />Compliance (%)</li>
          </ul>
        </article>

        <article className="cl-panel">
          <div className="cl-panel__head"><h2>TRUVIA AI Board Advisor &amp; ROI</h2></div>
          <div className="cl-advisor">
            {(o?.aiBoardAdvisor || []).map((a) => (
              <div key={a.rank} className={`cl-advisor__card cl-advisor__card--${advisorClass(a.priority)}`}>
                <b>{a.title}</b>
                <p>{a.description}</p>
              </div>
            ))}
            {!o?.aiBoardAdvisor?.length && <p className="cl-muted">No advisor recommendations yet.</p>}
          </div>
        </article>
      </section>

      <nav className="cl-tabs" aria-label="C-Level sections">
        {TABS.map((t, i) => (
          <button key={t} className={tab === i ? 'active' : ''} onClick={() => setTab(i)}>
            {tab === i && <span className="cl-dot" />}{t}
          </button>
        ))}
      </nav>

      {tab === 0 && (
        <section className="cl-panel cl-table-panel">
          <div className="cl-table-head">
            <h2>Business Service Financial Exposure (FAIR / Annualized Loss Expectancy)</h2>
            <p>Click any business service row to inspect offensive PenTest findings, defensive SOC telemetry, and mapped controls</p>
          </div>
          <div className="cl-table-wrap"><table className="cl-table">
            <thead><tr>{['BUSINESS SERVICE', 'BUSINESS CRITICALITY', 'PENTEST & SOC SIGNALS', 'INHERENT ALE ($)', 'RESIDUAL ALE ($)', 'RISK APPETITE STATUS', 'ACTION'].map((h) => <th key={h}>{h}</th>)}</tr></thead>
            <tbody>
              {services.map((s) => (
                <tr key={s.id} className="cl-row" onClick={() => openDetail(s.id)}>
                  <td><span className="cl-code">{s.serviceCode}</span> <b className="cl-name">{s.serviceName}</b><br /><small>Owner: {dash(s.executiveOwner)}</small></td>
                  <td><span className="cl-pill cl-pill--blue">{s.criticalityTierLabel}</span></td>
                  <td>
                    {s.pentestSignal && <span className="cl-pill cl-pill--red cl-signal">{s.pentestSignal}</span>}
                    {s.socSignal && <span className="cl-pill cl-pill--amber cl-signal">{s.socSignal}</span>}
                  </td>
                  <td>{money(s.inherentAleUsd)}</td>
                  <td className={s.appetiteStatus === 'EXCEEDS_APPETITE' ? 'cl-red' : ''}><b>{money(s.residualAleUsd)}</b></td>
                  <td><span className={`cl-pill cl-pill--${appetiteClass(s.appetiteStatus)}`}>● {s.appetiteStatusLabel}</span></td>
                  <td><button className="cl-inspect" onClick={(e) => { e.stopPropagation(); openDetail(s.id); }}>Inspect</button></td>
                </tr>
              ))}
              {!services.length && <tr><td colSpan="7">No business service exposure data yet.</td></tr>}
            </tbody>
          </table></div>
        </section>
      )}

      {tab === 1 && (
        <section className="cl-panel cl-table-panel">
          <div className="cl-table-head">
            <h2>Board Regulatory &amp; Compliance Posture (Implement Once, Comply Many)</h2>
            <p>Consolidated readiness, statutory audit windows, regulatory exposure, and cross-framework deduplication efficiency</p>
          </div>
          <div className="cl-table-wrap"><table className="cl-table">
            <thead><tr>{['FRAMEWORK / REGULATION', 'CURRENT READINESS', 'BOARD TARGET', 'NEXT AUDIT WINDOW', 'REGULATORY EXPOSURE', '"IMPLEMENT ONCE" GAIN'].map((h) => <th key={h}>{h}</th>)}</tr></thead>
            <tbody>
              {posture.map((r) => (
                <tr key={r.id}>
                  <td><b className="cl-name">{r.frameworkName}</b></td>
                  <td><div className="cl-readiness"><span>{r.currentReadinessPct}%</span><div className="cl-bar"><i style={{ width: `${r.currentReadinessPct}%` }} /></div></div></td>
                  <td>{r.boardTargetPct}%</td>
                  <td>{r.nextAuditWindow}</td>
                  <td className="cl-pink">{r.regulatoryExposure}</td>
                  <td><span className="cl-pill cl-pill--green">⚡ {r.sharedControlsPct}% Shared Controls</span></td>
                </tr>
              ))}
              {!posture.length && <tr><td colSpan="6">No regulatory posture data yet.</td></tr>}
            </tbody>
          </table></div>
        </section>
      )}

      {tab === 2 && (
        <section className="cl-panel cl-table-panel">
          <div className="cl-table-head">
            <h2>TRUVIA Unified Intelligence: Offensive PenTest ↔ Defensive SOC ↔ GRC</h2>
            <p>Real-time correlation translating technical exploitability and live SOC detections into Business Risk scores and CAPs</p>
          </div>
          <div className="cl-table-wrap"><table className="cl-table">
            <thead><tr>{['OFFENSIVE PENTEST FINDING', 'DEFENSIVE SOC TELEMETRY', 'CVE / EXPLOIT INTEL', 'BUSINESS RISK SCORE', 'MAPPED ISO / PCI CONTROLS', 'REMEDIATION CAP'].map((h) => <th key={h}>{h}</th>)}</tr></thead>
            <tbody>
              {convergence.map((c) => (
                <tr key={c.id}>
                  <td><span className="cl-pill cl-pill--red">{c.pentestFinding}</span></td>
                  <td><span className="cl-pill cl-pill--amber">{c.socTelemetry}</span></td>
                  <td><span className="cl-pill cl-pill--blue">{c.cveExploitIntel}</span></td>
                  <td><b className="cl-name">{c.businessRiskScore}/100</b> <span className={`cl-pill cl-pill--${severityClass(c.riskSeverity)}`}>{c.riskSeverityLabel}</span></td>
                  <td>{(c.mappedControls || []).map((m) => <span key={m} className="cl-pill cl-pill--green cl-signal">{m}</span>)}</td>
                  <td>{c.remediationCap}</td>
                </tr>
              ))}
              {!convergence.length && <tr><td colSpan="6">No convergence intelligence yet.</td></tr>}
            </tbody>
          </table></div>
        </section>
      )}

      {tab === 3 && (
        <section className="cl-panel cl-table-panel">
          <div className="cl-table-head">
            <h2>Executive Approval Queue &amp; Risk Appetite Sign-Off</h2>
            <p>Board-level governance authorizations for SLA waivers, emergency CAP budgets, and enterprise security policies</p>
          </div>
          <div className="cl-table-wrap"><table className="cl-table">
            <thead><tr>{['DECISION ID & ITEM', 'GOVERNANCE TYPE', 'FINANCIAL / RISK IMPACT', 'SPONSOR', 'STATUS & AUDIT TIMESTAMP', 'EXECUTIVE ACTION'].map((h, i) => <th key={i}>{h}</th>)}</tr></thead>
            <tbody>
              {approvals.map((a) => (
                <tr key={a.id}>
                  <td><span className="cl-code">{a.decisionCode}</span> <b className="cl-name">{a.title}</b></td>
                  <td><span className="cl-pill cl-pill--blue">{a.governanceTypeLabel}</span></td>
                  <td className="cl-green">{a.financialImpact}</td>
                  <td>{a.sponsor}</td>
                  <td>
                    <span className={`cl-status cl-status--${a.status === 'APPROVED' ? 'green' : 'amber'}`}>● {a.statusLabel}</span>
                    <br /><small>{a.status === 'APPROVED' && a.signedAt
                      ? `Signed ${new Date(a.signedAt).toISOString().slice(0, 10)}${a.signedBy ? ` by ${a.signedBy}` : ''}`
                      : a.reviewNotes || 'Awaiting Q4 Sign-Off'}</small>
                  </td>
                  <td>
                    {a.status === 'APPROVED'
                      ? <span className="cl-approved">✓ Board Authorized</span>
                      : canEdit && (
                        <span className="cl-actions">
                          <button className="cl-link-btn" disabled={busy} onClick={() => act(() => requestReview(a.id), 'Review requested.')}>Request Review</button>
                          <button className="cl-btn cl-btn--primary" disabled={busy} onClick={() => act(() => approveDecision(a.id), 'Decision approved and signed off.')}>Approve &amp; Sign Off</button>
                        </span>
                      )}
                  </td>
                </tr>
              ))}
              {!approvals.length && <tr><td colSpan="6">No board decisions in the queue.</td></tr>}
            </tbody>
          </table></div>
        </section>
      )}

      {briefing && (
        <div className="cl-overlay" role="dialog" aria-modal="true" aria-label="TRUVIA Executive Briefing">
          <div className="cl-modal">
            <button className="cl-x" aria-label="Close" onClick={() => setBriefing(null)}>×</button>
            <div className="cl-modal__head">
              <h2>TRUVIA Executive Briefing</h2>
              <p className="cl-muted">AI Board Briefing{briefing.generatedAt ? ` • ${new Date(briefing.generatedAt).toLocaleString('en-GB')}` : ''}</p>
            </div>
            <div className="cl-brief">
              <section>
                <h3>1. Executive Posture &amp; Financial Trajectory</h3>
                <p>{briefing.executiveSummary}</p>
              </section>
              <section>
                <h3>2. Top Board Priorities</h3>
                {(briefing.priorityRecommendations || []).map((r) => (
                  <p key={r.rank}><b>{r.title}</b> — {r.description}</p>
                ))}
                {!briefing.priorityRecommendations?.length && <p>No priority recommendations.</p>}
              </section>
              <section>
                <h3>3. Board Decisions Awaiting Sign-Off</h3>
                <p>{briefing.pendingBoardDecisions} pending board decision{briefing.pendingBoardDecisions === 1 ? '' : 's'} and {briefing.servicesAboveAppetite} service{briefing.servicesAboveAppetite === 1 ? '' : 's'} above risk appetite, with residual exposure of {money(briefing.totalResidualAleUsd)} at a cyber posture score of {briefing.cyberPostureScore}/100.</p>
              </section>
            </div>
            <div className="cl-modal__foot">
              <button className="cl-btn" onClick={() => setBriefing(null)}>Cancel</button>
              <button className="cl-btn cl-btn--primary" onClick={() => downloadBoardPack({ businessUnit: unit }).catch(() => setError('Export failed.'))}>Export Board Pack (CSV)</button>
            </div>
          </div>
        </div>
      )}

      {detail && (
        <div className="cl-overlay" role="dialog" aria-modal="true" aria-label="Business service risk detail">
          <div className="cl-modal">
            <button className="cl-x" aria-label="Close" onClick={() => setDetail(null)}>×</button>
            <div className="cl-chips">
              <span className="cl-pill cl-pill--teal">{detail.serviceCode}</span>
              <span className="cl-pill cl-pill--blue">{detail.criticalityTierLabel}</span>
              <span className={`cl-pill cl-pill--${appetiteClass(detail.appetiteStatus)}`}>● {detail.appetiteStatusLabel}</span>
            </div>
            <div className="cl-modal__head">
              <h2>{detail.serviceName}</h2>
              <p className="cl-muted">Executive Owner: {dash(detail.executiveOwner)} • Appetite Limit: {money(detail.appetiteLimitUsd)}</p>
            </div>
            <h3 className="cl-section-label">FAIR FINANCIAL EXPOSURE BREAKDOWN</h3>
            <div className="cl-fair">
              <div><span>Inherent ALE</span><strong className="cl-pink">{money(detail.inherentAleUsd)}</strong></div>
              <div><span>Residual ALE</span><strong className="cl-blue">{money(detail.residualAleUsd)}</strong></div>
              <div><span>Control Risk Reduction</span><strong className="cl-green">-{detail.controlRiskReductionPct}%</strong></div>
            </div>
            <h3 className="cl-section-label">EXECUTIVE RISK ASSESSMENT</h3>
            <p className="cl-assessment">{dash(detail.executiveAssessment)}</p>
            <h3 className="cl-section-label">CONVERGED PENTEST, SOC &amp; GRC CONTROLS</h3>
            <div className="cl-pills-row">
              {detail.pentestSignal && <span className="cl-pill cl-pill--red">{detail.pentestSignal}</span>}
              {detail.socSignal && <span className="cl-pill cl-pill--amber">{detail.socSignal}</span>}
              {(detail.mappedControls || []).map((m) => <span key={m} className="cl-pill cl-pill--green">{m}</span>)}
              {detail.linkedCapCode && <span className="cl-pill cl-pill--blue">{detail.linkedCapCode}</span>}
            </div>
            {detail.mitigationAuthorized && (
              <p className="cl-notice">Mitigation authorized{detail.authorizedBy ? ` by ${detail.authorizedBy}` : ''}.</p>
            )}
            <div className="cl-modal__foot cl-modal__foot--split">
              {canEdit
                ? <button className="cl-btn cl-btn--primary" disabled={busy || detail.mitigationAuthorized} onClick={async () => { const r = await act(() => authorizeMitigation(detail.id), 'Risk mitigation authorized.'); if (r) setDetail(r); }}>Authorize Risk Mitigation</button>
                : <span />}
              <button className="cl-btn" onClick={() => downloadServiceBrief(detail.id).catch(() => setError('Download failed.'))}>Download Executive Brief (.md)</button>
            </div>
          </div>
        </div>
      )}

      {quadrant && (
        <div className="cl-overlay" role="dialog" aria-modal="true" aria-label="Business services in risk quadrant">
          <div className="cl-modal">
            <button className="cl-x" aria-label="Close" onClick={() => setQuadrant(null)}>×</button>
            <p className="cl-eyebrow">HEATMAP CELL L{quadrant.likelihood} × I{quadrant.impact} ({quadrant.mode})</p>
            <div className="cl-modal__head"><h2>Business Services in Risk Quadrant ({quadrant.count})</h2></div>
            <div className="cl-quadrant">
              {(quadrant.services || []).map((s) => (
                <article key={s.id} className="cl-quadrant__card">
                  <div className="cl-quadrant__top">
                    <b>{s.serviceCode} — {s.serviceName}</b>
                    <span className="cl-teal">{money(s.aleUsd)} {quadrant.mode === 'INHERENT' ? 'Inherent' : 'Residual'}</span>
                  </div>
                  <p>{dash(s.executiveAssessment)}</p>
                </article>
              ))}
              {!quadrant.services?.length && <p className="cl-muted">No business services in this quadrant.</p>}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
