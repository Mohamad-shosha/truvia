import { useCallback, useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import {
  applyDashboardRecommendation,
  dismissDashboardRecommendation,
  downloadExecutiveDashboardCsv,
  generateDashboardRecommendations,
  getDashboardRecommendations,
  getExecutiveDashboard,
} from '../../services/dashboardService';
import Alert from '../Alert';
import Button from '../Button';
import HeatMap from '../charts/HeatMap';
import LineChart from '../charts/LineChart';
import RingChart from '../charts/RingChart';
import { LevelBadge, SampleTag, TreatmentTag } from '../risk/RiskBits';
import { DateRange } from '../../admin/ui';
import { ExportIcon, RefreshIcon, SparkIcon } from '../../admin/icons';
import { Panel } from './Widgets';
import { formatRelative } from '../../utils/format';
import { LEVEL_LABELS, STATUS_LABELS } from '../../utils/risk';

const WRITE_ROLES = ['ROLE_ADMIN', 'ROLE_CISO', 'ROLE_GRC_ANALYST'];

function Kpi({ id, label, value, delta, hint }) {
  const deltaText =
    delta == null
      ? ''
      : `${delta > 0 ? 'Up' : delta < 0 ? 'Down' : 'No change'}${delta ? ` ${Math.abs(delta)}%` : ''} vs previous period`;
  const deltaTone = delta == null || delta === 0 ? '' : delta > 0 ? ' is-bad' : ' is-good';

  return (
    <div className="exec-kpi-wrap" id={id}>
      <div className="kpi exec-kpi">
        <span className="kpi__label">{label}</span>
        <span className="kpi__value">{value}</span>
        {delta != null && (
          <span className={`kpi__delta${deltaTone}`}>
            <span aria-hidden="true">{delta > 0 ? '▲' : delta < 0 ? '▼' : '■'}</span>
            {deltaText}
          </span>
        )}
        {hint && <span className="exec-kpi__hint">{hint}</span>}
      </div>
    </div>
  );
}

function RiskStatus({ risk }) {
  return (
    <span className={`risk-status risk-status--${risk.status.toLowerCase()}`}>
      {STATUS_LABELS[risk.status] || risk.status}
    </span>
  );
}

function RiskTable({ risks, governance = false }) {
  if (!risks.length) return <p className="muted empty-note">No risks are available for this period.</p>;

  if (!governance) {
    return (
      <div className="table-responsive exec-table-wrap">
        <table className="data-table risk-table exec-table exec-table--compact">
          <thead>
            <tr>
              <th>Risk</th>
              <th>Asset</th>
              <th>Residual score</th>
              <th>Severity</th>
              <th>Owner</th>
              <th>Status</th>
            </tr>
          </thead>
          <tbody>
            {risks.map((risk) => (
              <tr key={risk.id}>
                <td className="exec-table__risk-title">
                  <Link to={`/risks?q=${encodeURIComponent(risk.code)}&status=ALL`} className="risk-code">
                    {risk.title}
                  </Link>
                  {risk.sample && <SampleTag />}
                </td>
                <td className="muted">{risk.affectedAsset || '—'}</td>
                <td className="exec-table__score">{risk.residualScore}</td>
                <td>
                  <LevelBadge level={risk.residualLevel} />
                </td>
                <td className="muted">{risk.owner || '—'}</td>
                <td>
                  <RiskStatus risk={risk} />
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    );
  }

  return (
    <div className="table-responsive exec-table-wrap">
      <table className="data-table risk-table exec-table exec-table--register">
        <thead>
          <tr>
            <th>Risk ID</th>
            <th>Risk title</th>
            <th>Category</th>
            <th>Asset / Scope</th>
            <th>Inherent risk</th>
            <th>Residual risk</th>
            <th>Treatment</th>
            <th>Risk owner</th>
          </tr>
        </thead>
        <tbody>
          {risks.map((risk) => (
            <tr key={risk.id}>
              <td>
                <Link to={`/risks?q=${encodeURIComponent(risk.code)}&status=ALL`} className="risk-code">
                  {risk.code}
                </Link>
              </td>
              <td className="exec-table__risk-title">
                <strong>{risk.title}</strong>
                {risk.sample && <SampleTag />}
              </td>
              <td>
                <span className="tag">{risk.category}</span>
              </td>
              <td className="muted">{risk.affectedAsset || risk.businessService || '—'}</td>
              <td>
                <LevelBadge level={risk.inherentLevel} />
              </td>
              <td>
                <LevelBadge level={risk.residualLevel} />
              </td>
              <td>
                <TreatmentTag treatment={risk.treatment} />
              </td>
              <td className="muted">{risk.owner || '—'}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function RecentAlerts({ risks, activity }) {
  const riskAlerts = risks
    .filter((risk) => risk.residualLevel === 'CRITICAL' || risk.residualLevel === 'HIGH')
    .map((risk) => ({
      id: `risk-${risk.id}`,
      severity: risk.residualLevel,
      title: risk.title,
      detail: risk.code,
      createdAt: risk.updatedAt,
    }));
  const activityAlerts = activity.map((item) => ({
    id: `activity-${item.id}`,
    severity: 'Activity',
    title: item.title,
    detail: item.detail,
    createdAt: item.createdAt,
  }));
  const alerts = [...riskAlerts, ...activityAlerts].slice(0, 5);

  return (
    <Panel
      id="recent-alerts"
      title="Recent alerts"
      subtitle="Derived from critical/high top risks and recorded activity; no separate alert feed is available."
      className="exec-alerts-panel"
    >
      {alerts.length === 0 ? (
        <p className="muted empty-note">No critical/high top risks or recent activity.</p>
      ) : (
        <ol className="exec-alert-list">
          {alerts.map((alert) => (
            <li key={alert.id} className="exec-alert">
              <div className="exec-alert__meta">
                <span className={`exec-severity exec-severity--${alert.severity.toLowerCase()}`}>{alert.severity}</span>
                {alert.createdAt && <span className="muted">{formatRelative(alert.createdAt)}</span>}
              </div>
              <strong>{alert.title}</strong>
              {alert.detail && <span className="muted">{alert.detail}</span>}
            </li>
          ))}
        </ol>
      )}
    </Panel>
  );
}

function RecommendationPanel({ items, canWrite, onGenerate, onAction, busyId, generating }) {
  return (
    <Panel
      id="ai-recommendations"
      title={
        <span className="exec-panel-title">
          <SparkIcon width={18} height={18} />
          AI Recommendations
        </span>
      }
      className="exec-ai-panel"
      subtitle="Algorithmic risk mitigation recommendations returned by the dashboard service." 
      action={
        <div className="exec-recommendation-header">
          <span className="exec-engine-pill">AUTONOMOUS ENGINE</span>
          {canWrite && (
            <Button variant="secondary" className="btn btn--secondary btn--sm" onClick={onGenerate} disabled={generating}>
              {generating ? 'Generating…' : 'Generate'}
            </Button>
          )}
        </div>
      }
    >
      {items.length === 0 ? (
        <div className="exec-recommendations-empty">
          <span className="exec-recommendations-empty__icon">
            <SparkIcon width={22} height={22} />
          </span>
          <strong>No pending recommendations</strong>
          <span className="muted">Press Generate to create recommendations from the current risks, assets and compliance gaps.</span>
        </div>
      ) : (
        <ul className="exec-recommendations">
          {items.map((item) => (
            <li key={item.id} className={`exec-recommendation exec-recommendation--${item.priority.toLowerCase()}`}>
              <span className={`exec-severity exec-severity--${item.priority.toLowerCase()}`}>{item.priority}</span>
              <div className="exec-recommendation__body">
                <strong>{item.title}</strong>
                <span className="muted">{item.description}</span>
                {(item.targetType || item.targetCode) && (
                  <span className="exec-recommendation__target">
                    {[item.targetType, item.targetCode].filter(Boolean).join(' · ')}
                  </span>
                )}
              </div>
              {canWrite && (
                <div className="exec-recommendation__actions">
                  <Button
                    variant="primary"
                    className="btn btn--primary btn--sm"
                    onClick={() => onAction('apply', item.id)}
                    disabled={generating || busyId === item.id}
                    aria-label={`Apply ${item.title}`}
                  >
                    {busyId === item.id ? 'Saving…' : 'Apply'}
                  </Button>
                  <Button
                    variant="ghost"
                    className="btn btn--ghost btn--sm"
                    onClick={() => onAction('dismiss', item.id)}
                    disabled={generating || busyId === item.id}
                    aria-label={`Dismiss ${item.title}`}
                  >
                    Dismiss
                  </Button>
                </div>
              )}
            </li>
          ))}
        </ul>
      )}
    </Panel>
  );
}

function RecentActivity({ items }) {
  return (
    <Panel
      id="recent-activity"
      title="Recent Activity"
      subtitle="Audit log records and posture state transitions"
      action={<span className="exec-live">Live telemetry</span>}
    >
      {items.length === 0 ? (
        <p className="muted empty-note">No recent activity.</p>
      ) : (
        <ol className="activity exec-activity">
          {items.map((item) => (
            <li key={item.id} className={`activity__item activity__item--${item.type.split('_')[0].toLowerCase()}`}>
              <div className="activity__top">
                <strong>{item.title}</strong>
                <span className="muted activity__time">{formatRelative(item.createdAt)}</span>
              </div>
              <span className="muted">
                {item.detail}
                {item.actorName ? ` · by ${item.actorName}` : ''}
                {item.sample ? ' · sample' : ''}
              </span>
            </li>
          ))}
        </ol>
      )}
    </Panel>
  );
}

function TrendTable({ trend }) {
  return (
    <div className="table-responsive exec-table-wrap">
      <table className="data-table exec-table exec-trend-table">
        <thead>
          <tr>
            <th>Date</th>
            <th>Risk score</th>
            <th>Active risks</th>
          </tr>
        </thead>
        <tbody>
          {trend.map((point) => (
            <tr key={point.date}>
              <td>{point.date}</td>
              <td>{Number(point.riskScore).toFixed(1)}</td>
              <td>{point.activeRisks}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

export default function ExecutiveDashboard({ user, refreshKey, onRefresh }) {
  const { hasRole } = useAuth();
  const canWrite = hasRole(...WRITE_ROLES);
  const [days, setDays] = useState(30);
  const [state, setState] = useState({ status: 'loading', data: null, error: '' });
  const [recommendations, setRecommendations] = useState([]);
  const [trendAsTable, setTrendAsTable] = useState(false);
  const requestId = useRef(0);
  const [exporting, setExporting] = useState(false);
  const [exportError, setExportError] = useState('');
  const [actionError, setActionError] = useState('');
  const [actionSuccess, setActionSuccess] = useState('');
  const [busyId, setBusyId] = useState(null);
  const [generating, setGenerating] = useState(false);

  const load = useCallback(async () => {
    const request = ++requestId.current;
    setState((current) => ({ status: 'loading', data: current.data, error: '' }));
    try {
      const data = await getExecutiveDashboard(days);
      if (request !== requestId.current) return null;
      setState({ status: 'ready', data, error: '' });
      setRecommendations(data.aiRecommendations || []);
      return data;
    } catch (error) {
      if (request !== requestId.current) return null;
      setState({ status: 'error', data: null, error: error.message || 'Could not load the executive dashboard.' });
      return null;
    }
  }, [days]);

  useEffect(() => {
    load();
    return () => {
      requestId.current += 1;
    };
  }, [load, refreshKey]);

  async function exportCsv() {
    setExporting(true);
    setExportError('');
    try {
      await downloadExecutiveDashboardCsv(days);
    } catch (error) {
      setExportError(error.message || 'Executive dashboard export failed.');
    } finally {
      setExporting(false);
    }
  }

  async function generate() {
    setGenerating(true);
    setActionError('');
    setActionSuccess('');
    let completed = false;
    try {
      const items = await generateDashboardRecommendations();
      completed = true;
      setRecommendations(items);
      setActionSuccess(`${items.length} recommendation${items.length === 1 ? '' : 's'} generated.`);
      const [data, pending] = await Promise.all([getExecutiveDashboard(days), getDashboardRecommendations('PENDING')]);
      setState({ status: 'ready', data, error: '' });
      setRecommendations(pending);
    } catch (error) {
      setActionError(
        completed
          ? `Recommendations were generated, but refreshing the dashboard failed: ${error.message || 'Please try again.'}`
          : error.message || 'Could not generate recommendations.',
      );
    } finally {
      setGenerating(false);
    }
  }

  async function takeRecommendationAction(action, id) {
    setBusyId(id);
    setActionError('');
    setActionSuccess('');
    let completed = false;
    try {
      if (action === 'apply') await applyDashboardRecommendation(id);
      else await dismissDashboardRecommendation(id);
      completed = true;
      setRecommendations((current) => current.filter((item) => item.id !== id));
      setActionSuccess(action === 'apply' ? 'Recommendation applied.' : 'Recommendation dismissed.');
      const [data, pending] = await Promise.all([
        getExecutiveDashboard(days),
        getDashboardRecommendations('PENDING'),
      ]);
      setState({ status: 'ready', data, error: '' });
      setRecommendations(pending);
    } catch (error) {
      setActionError(
        completed
          ? `Recommendation ${action === 'apply' ? 'was applied' : 'was dismissed'}, but refreshing the dashboard failed: ${error.message || 'Please try again.'}`
          : error.message || `Could not ${action} this recommendation.`,
      );
    } finally {
      setBusyId(null);
    }
  }

  const data = state.data;
  const trend = data?.trend?.filter((point) => point.riskScore != null).map((point) => ({
    date: point.date,
    value: point.riskScore,
  })) || [];

  return (
    <section className="exec-dashboard" aria-labelledby="dashboard-title">
      <header className="dash-head exec-dashboard__head">
        <div>
          <h1 id="dashboard-title" className="page__title">
            Security Dashboard
          </h1>
          <p className="muted dash-head__sub">
            Real-time overview of your organization’s risk posture, controls, and compliance.
          </p>
        </div>
        <div className="dash-actions">
          <DateRange value={days} onChange={setDays} id="executive-period" />
          <button type="button" className="a-btn" onClick={exportCsv} disabled={exporting}>
            <ExportIcon /> {exporting ? 'Exporting…' : 'Export Report'}
          </button>
          <button type="button" className="a-btn a-btn--primary" onClick={onRefresh}>
            <RefreshIcon /> Refresh
          </button>
        </div>
      </header>

      {exportError && <Alert variant="error">{exportError}</Alert>}
      {actionError && <Alert variant="error">{actionError}</Alert>}
      {actionSuccess && <Alert variant="success">{actionSuccess}</Alert>}

      {state.status === 'loading' && (
        <div className="card card--center" role="status">
          Loading executive dashboard…
        </div>
      )}
      {state.status === 'error' && (
        <div className="card stack">
          <Alert variant="error">{state.error}</Alert>
          <Button variant="secondary" onClick={load}>
            Try again
          </Button>
        </div>
      )}
      {state.status === 'ready' && data && (
        <>
          <div className="kpis exec-kpis">
            <Kpi
              id="kpi-total"
              label="Total risks"
              value={data.totalRisks}
              delta={data.totalRisksDeltaPercent}
              hint={`${data.businessServicesCount} business services`}
            />
            <Kpi
              id="kpi-high"
              label="High risks"
              value={data.highRisks}
              delta={data.highRisksDeltaPercent}
              hint={`${data.criticalRisks} critical risks`}
            />
            <Kpi
              id="kpi-compliance"
              label="Compliance score"
              value={`${data.complianceScore}%`}
              hint={`ISO 27001 ${data.iso27001Score}% · PCI DSS ${data.pciDssScore}%`}
            />
            <Kpi
              id="kpi-incidents"
              label="Open incidents"
              value={data.openIncidents}
              hint={`${data.activeTriageCount} active triage`}
            />
          </div>

          <div className="exec-main-row">
            <Panel
              id="risk-trend"
              title={`Risk score trend, last ${data.days} days`}
              action={
                trend.length > 0 && (
                  <button
                    type="button"
                    className="inline-link exec-trend-toggle"
                    aria-pressed={trendAsTable}
                    onClick={() => setTrendAsTable((value) => !value)}
                  >
                    {trendAsTable ? 'View chart' : 'View as table'}
                  </button>
                )
              }
              className="exec-trend-panel"
            >
              {trend.length > 0 ? (
                trendAsTable ? (
                  <TrendTable trend={data.trend.filter((point) => point.riskScore != null)} />
                ) : (
                  <LineChart
                    data={trend}
                    label={`Organisational risk score per day, last ${data.days} days`}
                    unit="score"
                    format={(value) => Number(value).toFixed(1)}
                  />
                )
              ) : (
                <p className="muted empty-note">No risk score history is available for this period.</p>
              )}
              {data.trendSummary && <p className="exec-trend-summary">{data.trendSummary}</p>}
            </Panel>
            <Panel
              id="heat-map"
              title="Risk heat map"
              subtitle="Number of risks per likelihood and impact."
              className="exec-heatmap-panel"
            >
              <HeatMap cells={data.heatmap} bands={data.riskMatrix.bands} />
            </Panel>
          </div>

          <div className="exec-distributions">
            <Panel id="risk-status" title="Risk Status" className="exec-distribution-panel">
              <RingChart
                label="Risks by status"
                items={[
                  { key: 'IN_PROGRESS', label: STATUS_LABELS.IN_PROGRESS, count: data.byStatus?.IN_PROGRESS || 0, tone: 'cat-2' },
                  { key: 'OPEN', label: STATUS_LABELS.OPEN, count: data.byStatus?.OPEN || 0, tone: 'lvl-low' },
                  { key: 'CLOSED', label: STATUS_LABELS.CLOSED, count: data.byStatus?.CLOSED || 0, tone: 'lvl-medium' },
                ]}
              />
            </Panel>
            <Panel id="inherent-level" title="Inherent Level" className="exec-distribution-panel">
              <RingChart
                label="Risks by inherent level"
                items={[
                  { key: 'critical', label: LEVEL_LABELS.CRITICAL, count: data.byInherentLevel?.CRITICAL || 0, tone: 'lvl-critical' },
                  { key: 'high', label: LEVEL_LABELS.HIGH, count: data.byInherentLevel?.HIGH || 0, tone: 'lvl-high' },
                  { key: 'medium', label: LEVEL_LABELS.MEDIUM, count: data.byInherentLevel?.MEDIUM || 0, tone: 'lvl-medium' },
                  { key: 'low', label: LEVEL_LABELS.LOW, count: data.byInherentLevel?.LOW || 0, tone: 'lvl-low' },
                ]}
              />
            </Panel>
            <Panel id="control-effectiveness" title="Control Effectiveness" className="exec-distribution-panel">
              <RingChart
                label="Control effectiveness"
                items={[
                  {
                    key: 'partially-effective',
                    label: 'Partially effective',
                    count: data.controlEffectiveness?.partiallyEffective || 0,
                    tone: 'lvl-medium',
                  },
                  { key: 'effective', label: 'Effective', count: data.controlEffectiveness?.effective || 0, tone: 'lvl-low' },
                  { key: 'ineffective', label: 'Ineffective', count: data.controlEffectiveness?.ineffective || 0, tone: 'lvl-critical' },
                ]}
              />
            </Panel>
          </div>

          <div className="exec-risks-row">
            <Panel
              id="top-risks"
              title="Top risks"
              action={
                <Link to="/risks" className="inline-link">
                  View all risks
                </Link>
              }
            >
              <RiskTable risks={data.topRisks} />
            </Panel>
            <RecentAlerts risks={data.topRisks} activity={data.recentActivity} />
          </div>

          <Panel
            id="governance-risk-register"
            title="Governance risk register"
            subtitle="Highest residual exposure from the returned top risks"
            action={<Link to="/risks" className="inline-link">View all risks</Link>}
          >
            <RiskTable risks={data.topRisks} governance />
          </Panel>

          <div className="exec-bottom-row">
            <RecommendationPanel
              items={recommendations}
              canWrite={canWrite}
              onGenerate={generate}
              onAction={takeRecommendationAction}
              busyId={busyId}
              generating={generating}
            />
            <RecentActivity items={data.recentActivity} />
          </div>
        </>
      )}
    </section>
  );
}
