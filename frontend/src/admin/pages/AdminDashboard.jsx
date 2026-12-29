import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { downloadUsersCsv, getActivity, getOverview } from '../adminApi';
import { ArrowRightIcon, CheckCircleIcon, ExportIcon, RefreshIcon, TrendUpIcon, UsersIcon } from '../icons';
import { Avatar, DateRange, ROLE_SHORT, StatusBadge, ago, growth, plural, shortDate, singular } from '../ui';
import { useAuth } from '../../context/AuthContext';
import ExecutiveDashboard from '../../components/dashboard/ExecutiveDashboard';

function activityLine(a) {
  const action = `Action: ${a.type}`;
  return a.actorName ? `${action} · By: ${a.actorName}` : action;
}

export default function AdminDashboard() {
  const { user } = useAuth();
  const [days, setDays] = useState(30);
  const [executiveRefreshKey, setExecutiveRefreshKey] = useState(0);
  const [state, setState] = useState({ status: 'loading', data: null, error: '' });
  const [activity, setActivity] = useState([]);
  const [busy, setBusy] = useState('');
  const [error, setError] = useState('');

  const load = useCallback(async () => {
    setBusy('refresh');
    try {
      const [data, events] = await Promise.all([getOverview(days), getActivity(3)]);
      setState({ status: 'ready', data, error: '' });
      setActivity(events);
    } catch (err) {
      setState((s) => ({ status: s.data ? 'ready' : 'error', data: s.data, error: err.message || 'Could not load the dashboard.' }));
    } finally {
      setBusy('');
    }
  }, [days]);

  useEffect(() => {
    load();
  }, [load]);

  async function exportCsv() {
    setBusy('export');
    setError('');
    try {
      await downloadUsersCsv();
    } catch (err) {
      setError(err.message || 'Export failed.');
    } finally {
      setBusy('');
    }
  }

  const d = state.data;
  const totalGrowth = d ? growth(d.totalUsers, d.totalUsersPrevious) : null;
  const activePct = d && d.totalUsers ? ((d.activeUsers / d.totalUsers) * 100).toFixed(1) : '0.0';
  const opTotal = d ? d.usersByRole.reduce((a, r) => a + r.count, 0) : 0;
  const refreshDashboards = () => {
    setExecutiveRefreshKey((key) => key + 1);
    load();
  };

  return (
    <section className="a-page" aria-labelledby="dash-title">
      <ExecutiveDashboard user={user} refreshKey={executiveRefreshKey} onRefresh={refreshDashboards} />
      <header className="a-head">
        <div>
          <h1 id="dash-title">Platform overview</h1>
          <p>Accounts, role distribution, and recent administrative activity.</p>
        </div>
        <div className="a-actions">
          <DateRange value={days} onChange={setDays} />
          <button type="button" className="a-btn" onClick={exportCsv} disabled={busy === 'export'}>
            <ExportIcon /> Export
          </button>
          <button type="button" className="a-btn a-btn--primary" onClick={load} disabled={busy === 'refresh'}>
            <RefreshIcon /> Refresh
          </button>
        </div>
      </header>

      {(error || state.error) && <div className="a-alert a-alert--bad">{error || state.error}</div>}
      {state.status === 'loading' && <div className="a-card a-empty">Loading dashboard…</div>}

      {d && (
        <>
          <div className="a-kpis a-kpis--3">
            <div className="a-card a-kpi" id="kpi-total-users">
              <div className="a-kpi__top">
                Total Users
                <span className="a-kpi__tile">
                  <UsersIcon />
                </span>
              </div>
              <div className="a-kpi__mid">
                <span className="a-kpi__value">{d.totalUsers}</span>
                {totalGrowth != null && (
                  <span className={`a-pill${totalGrowth < 0 ? ' a-pill--bad' : ''}`} title={`vs. ${d.days} days ago`}>
                    <TrendUpIcon /> {totalGrowth >= 0 ? '+' : ''}
                    {totalGrowth}%
                  </span>
                )}
              </div>
              <span className="a-kpi__foot">All registered accounts across enterprise tenants</span>
            </div>
            <div className="a-card a-kpi" id="kpi-active-users">
              <div className="a-kpi__top">
                Active Users
                <span className="a-kpi__tile a-kpi__tile--ok">
                  <CheckCircleIcon />
                </span>
              </div>
              <div className="a-kpi__mid">
                <span className="a-kpi__value">{d.activeUsers}</span>
                <span className="a-pill">{activePct}% active</span>
              </div>
              <span className="a-kpi__foot">Accounts with access enabled</span>
            </div>
            <div className="a-card a-roles-card" id="kpi-users-by-role">
              <div className="a-kpi__top">
                Users by Role <span>{d.totalRoles} Roles</span>
              </div>
              <div className="a-roles-card__grid">
                {d.usersByRole.map((r) => (
                  <span key={r.role} className="a-chip">
                    {ROLE_SHORT[r.role]} <span>{r.count}</span>
                  </span>
                ))}
              </div>
            </div>
          </div>

          <section className="a-card a-card--pad" aria-labelledby="growth-title">
            <h2 id="growth-title" className="a-card__title">
              User Growth &amp; Distribution
            </h2>
            <p className="a-card__sub">Velocity of user provisioning and distribution across enterprise cybersecurity tiers.</p>
            <div className="a-dist__tiles">
              <div className="a-tile-card">
                <span className="a-tile-card__label">Added Today</span>
                <span className="a-tile-card__value">{d.addedToday}</span>
                <span className="a-tile-card__sub">
                  {d.addedTodayPending ? `${d.addedTodayPending} pending initial enrollment in platform` : 'All enrolled in platform'}
                </span>
              </div>
              <div className="a-tile-card">
                <span className="a-tile-card__label">This Week</span>
                <span className="a-tile-card__value">{d.addedThisWeek}</span>
                <span className="a-tile-card__sub">
                  {d.rolesAddedThisWeek.length ? `Across ${d.rolesAddedThisWeek.map((r) => ROLE_SHORT[r]).join(', ')}` : 'No new accounts this week'}
                </span>
              </div>
              <div className="a-tile-card">
                <span className="a-tile-card__label">This Month</span>
                <span className="a-tile-card__value">{d.addedThisMonth}</span>
                <span className="a-tile-card__sub">
                  {d.addedThisMonth >= d.addedLastMonth ? 'Surpassing' : 'Below'} last month ({d.addedLastMonth} added)
                </span>
              </div>
            </div>
            <ul className="a-bars" aria-label="Users per role">
              {d.usersByRole.map((r) => (
                <li key={r.role}>
                  <span>{singular(r.role)}</span>
                  <span className="a-bars__track" aria-hidden="true">
                    {r.count > 0 && <span className="a-bars__fill" style={{ width: `${(r.count / opTotal) * 100}%` }} />}
                  </span>
                  <span className="a-bars__val">
                    <strong>{r.count} users</strong>
                    <span>{opTotal ? ((r.count / opTotal) * 100).toFixed(1) : '0.0'}%</span>
                  </span>
                </li>
              ))}
            </ul>
          </section>

          <section className="a-card" aria-labelledby="recent-title">
            <div className="a-card__head" style={{ padding: '24px 22px 22px' }}>
              <h2 id="recent-title" className="a-card__title">
                Recently Added Users
              </h2>
              <Link to="/admin/users" className="a-link">
                View All Users <ArrowRightIcon />
              </Link>
            </div>
            <div className="a-table-wrap">
              <table className="a-table">
                <thead>
                  <tr>
                    <th>User name</th>
                    <th>Email address</th>
                    <th>User role</th>
                    <th>Status</th>
                    <th>Add date</th>
                  </tr>
                </thead>
                <tbody>
                  {d.recentUsers.map((u) => (
                    <tr key={u.id}>
                      <td>
                        <Link to={`/admin/users/${u.id}`} className="a-user" style={{ color: 'inherit' }}>
                          <Avatar />
                          {u.fullName}
                        </Link>
                      </td>
                      <td className="a-muted">{u.email}</td>
                      <td>{plural(u.role)}</td>
                      <td>
                        <StatusBadge enabled={u.enabled} />
                      </td>
                      <td>{shortDate(u.createdAt)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </section>

          <section className="a-card a-card--pad" aria-labelledby="activity-title">
            <div className="a-card__head">
              <div>
                <h2 id="activity-title" className="a-card__title">
                  Recent Activity
                </h2>
                <p className="a-card__sub">Audit trail of user lifecycle operations and policy changes.</p>
              </div>
              <span className="a-live">Live Telemetry</span>
            </div>
            {activity.length === 0 ? (
              <p className="a-empty">No activity recorded yet.</p>
            ) : (
              <ol className="a-activity">
                {activity.map((a) => (
                  <li key={a.id}>
                    <div>
                      <strong>{a.title}</strong>
                      <span>{activityLine(a)}</span>
                    </div>
                    <time dateTime={a.createdAt}>{ago(a.createdAt)}</time>
                  </li>
                ))}
              </ol>
            )}
          </section>
        </>
      )}
    </section>
  );
}
