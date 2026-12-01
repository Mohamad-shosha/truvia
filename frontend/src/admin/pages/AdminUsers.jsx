import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useLocation, useSearchParams } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { OPERATIONAL_ROLES, getOverview, listConsoleUsers, setUserStatus } from '../adminApi';
import { CheckCircleIcon, EyeIcon, PlusIcon, ResetIcon, SearchIcon, ShieldBadgeIcon, TimerAlertIcon, TrendUpIcon, UsersIcon } from '../icons';
import { Avatar, DateRange, Pager, StatusBadge, Toggle, ago, growth, isJustNow, plural, shortDate, singular } from '../ui';

const PAGE_SIZE = 10;

export default function AdminUsers() {
  const { user: me } = useAuth();
  const location = useLocation();
  const [params, setParams] = useSearchParams();
  const [days, setDays] = useState(30);
  const [users, setUsers] = useState({ status: 'loading', list: [], error: '' });
  const [overview, setOverview] = useState(null);
  const [selected, setSelected] = useState(new Set());
  const [page, setPage] = useState(1);
  const [busy, setBusy] = useState(null);
  const [notice, setNotice] = useState(location.state?.notice || '');
  const [error, setError] = useState('');

  const q = params.get('q') || '';
  const role = params.get('role') || '';
  const status = params.get('status') || '';

  const setParam = (key, value) => {
    const next = new URLSearchParams(params);
    if (value) next.set(key, value);
    else next.delete(key);
    setParams(next, { replace: true });
    setPage(1);
  };

  const load = useCallback(async () => {
    try {
      setUsers({ status: 'ready', list: await listConsoleUsers(), error: '' });
    } catch (err) {
      setUsers({ status: 'error', list: [], error: err.message || 'Could not load users.' });
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  useEffect(() => {
    getOverview(days).then(setOverview).catch(() => setOverview(null));
  }, [days, users.list]);

  const filtered = useMemo(() => {
    const needle = q.trim().toLowerCase();
    return users.list
      .filter((u) => !role || u.role === role)
      .filter((u) => !status || (status === 'active' ? u.enabled : !u.enabled))
      .filter((u) => !needle || [u.fullName, u.email, singular(u.role), plural(u.role)].some((f) => (f || '').toLowerCase().includes(needle)));
  }, [users.list, q, role, status]);

  const pages = Math.max(1, Math.ceil(filtered.length / PAGE_SIZE));
  const current = Math.min(page, pages);
  const rows = filtered.slice((current - 1) * PAGE_SIZE, current * PAGE_SIZE);
  const allOnPage = rows.length > 0 && rows.every((u) => selected.has(u.id));

  function toggleRow(id) {
    setSelected((s) => {
      const n = new Set(s);
      if (n.has(id)) n.delete(id);
      else n.add(id);
      return n;
    });
  }

  function togglePage() {
    setSelected((s) => {
      const n = new Set(s);
      rows.forEach((u) => (allOnPage ? n.delete(u.id) : n.add(u.id)));
      return n;
    });
  }

  async function changeAccess(target, enabled) {
    setBusy(target.id);
    setError('');
    try {
      const updated = await setUserStatus(target.id, enabled);
      setUsers((s) => ({ ...s, list: s.list.map((u) => (u.id === updated.id ? { ...u, enabled: updated.enabled } : u)) }));
      setNotice(`${target.fullName} ${enabled ? 'can sign in again' : 'was disabled and signed out of every session'}.`);
    } catch (err) {
      setError(err.message || 'Could not change access.');
    } finally {
      setBusy(null);
    }
  }

  async function bulk(enabled) {
    const targets = users.list.filter((u) => selected.has(u.id) && u.id !== me.id && u.enabled !== enabled);
    setBusy('bulk');
    setError('');
    try {
      for (const t of targets) await setUserStatus(t.id, enabled);
      setNotice(`${targets.length} account${targets.length === 1 ? '' : 's'} ${enabled ? 'enabled' : 'disabled'}.`);
      setSelected(new Set());
      await load();
    } catch (err) {
      setError(err.message || 'Bulk update failed.');
    } finally {
      setBusy(null);
    }
  }

  function reset() {
    setParams(new URLSearchParams(), { replace: true });
    setDays(30);
    setPage(1);
    setSelected(new Set());
  }

  const total = overview?.totalUsers ?? users.list.length;
  const active = overview?.activeUsers ?? users.list.filter((u) => u.enabled).length;
  const inactive = total - active;
  const g = overview ? growth(overview.totalUsers, overview.totalUsersPrevious) : null;

  return (
    <section className="a-page" aria-labelledby="users-title">
      <header className="a-head">
        <div>
          <h1 id="users-title">User Management</h1>
          <p>Manage user access, roles, and platform permissions.</p>
        </div>
        <Link to="/admin/users/new" className="a-btn a-btn--primary a-btn--lg">
          <PlusIcon /> Add User
        </Link>
      </header>

      {notice && (
        <div className="a-alert" role="status">
          {notice}
        </div>
      )}
      {error && <div className="a-alert a-alert--bad">{error}</div>}

      <div className="a-kpis">
        <div className="a-card a-kpi">
          <div className="a-kpi__top">
            Total Users
            <span className="a-kpi__tile">
              <UsersIcon />
            </span>
          </div>
          <div className="a-kpi__mid">
            <span className="a-kpi__value">{total}</span>
            {g != null && (
              <span className={`a-pill${g < 0 ? ' a-pill--bad' : ''}`}>
                <TrendUpIcon /> {g >= 0 ? '+' : ''}
                {g}%
              </span>
            )}
          </div>
          <span className="a-kpi__foot">vs. {days} days ago</span>
        </div>
        <div className="a-card a-kpi">
          <div className="a-kpi__top">
            Active Users
            <span className="a-kpi__tile a-kpi__tile--ok">
              <CheckCircleIcon />
            </span>
          </div>
          <div className="a-kpi__mid">
            <span className="a-kpi__value">{active}</span>
            <span className="a-pill">{total ? ((active / total) * 100).toFixed(1) : '0.0'}% active</span>
          </div>
          <span className="a-kpi__foot">Accounts with access enabled</span>
        </div>
        <div className="a-card a-kpi">
          <div className="a-kpi__top">
            Inactive Users
            <span className="a-kpi__tile a-kpi__tile--bad">
              <TimerAlertIcon />
            </span>
          </div>
          <div className="a-kpi__mid">
            <span className="a-kpi__value">{inactive}</span>
            <span className="a-pill a-pill--bad">{total ? ((inactive / total) * 100).toFixed(1) : '0.0'}%</span>
          </div>
          <span className="a-kpi__foot">Access disabled by an administrator</span>
        </div>
        <div className="a-card a-kpi">
          <div className="a-kpi__top">
            Total Roles
            <span className="a-kpi__tile">
              <ShieldBadgeIcon />
            </span>
          </div>
          <div className="a-kpi__mid">
            <span className="a-kpi__value">{overview?.totalRoles ?? 6}</span>
            <span className="a-pill a-pill--neutral">RBAC Policies</span>
          </div>
          <span className="a-kpi__foot">
            {overview && overview.rbacDrift > 0 ? `${overview.rbacDrift} accounts with RBAC drift` : 'Zero RBAC drift detected'}
          </span>
        </div>
      </div>

      <div className="a-filters">
        <div className="a-search-field">
          <SearchIcon />
          <input type="search" className="a-input" placeholder="Search by name, email, or role..." aria-label="Filter users" value={q} onChange={(e) => setParam('q', e.target.value)} />
        </div>
        <select className="a-select" aria-label="Role" value={role} onChange={(e) => setParam('role', e.target.value)}>
          <option value="">All Roles</option>
          {[...OPERATIONAL_ROLES, 'ROLE_ADMIN'].map((r) => (
            <option key={r} value={r}>
              {singular(r)}
            </option>
          ))}
        </select>
        <select className="a-select" aria-label="Status" value={status} onChange={(e) => setParam('status', e.target.value)}>
          <option value="">All Statuses</option>
          <option value="active">Active</option>
          <option value="inactive">Inactive</option>
        </select>
        <span className="a-filters__spacer" />
        <DateRange value={days} onChange={setDays} id="users-range" />
        <button type="button" className="a-btn" onClick={reset}>
          <ResetIcon /> Reset
        </button>
      </div>

      <div className="a-card">
        {selected.size > 0 && (
          <div className="a-bulk">
            <strong>{selected.size} selected</strong>
            <button type="button" className="a-btn" onClick={() => bulk(true)} disabled={busy === 'bulk'}>
              Enable access
            </button>
            <button type="button" className="a-btn" onClick={() => bulk(false)} disabled={busy === 'bulk'}>
              Disable access
            </button>
            <button type="button" className="a-link" onClick={() => setSelected(new Set())}>
              Clear
            </button>
          </div>
        )}
        {users.status === 'loading' && <p className="a-empty">Loading users…</p>}
        {users.status === 'error' && <p className="a-empty">{users.error}</p>}
        {users.status === 'ready' && (
          <>
            <div className="a-table-wrap">
              <table className="a-table">
                <thead>
                  <tr>
                    <th style={{ width: 48 }}>
                      <input type="checkbox" className="a-check a-check--box" aria-label="Select all on this page" checked={allOnPage} onChange={togglePage} />
                    </th>
                    <th>User name</th>
                    <th>Email address</th>
                    <th>User role</th>
                    <th>Status</th>
                    <th>Add date</th>
                    <th>Last active</th>
                    <th>Access</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {rows.map((u) => (
                    <tr key={u.id}>
                      <td>
                        <input type="checkbox" className="a-check a-check--box" aria-label={`Select ${u.fullName}`} checked={selected.has(u.id)} onChange={() => toggleRow(u.id)} />
                      </td>
                      <td>
                        <span className="a-user">
                          <Avatar />
                          {u.fullName}
                        </span>
                      </td>
                      <td className="a-muted">{u.email}</td>
                      <td>{plural(u.role)}</td>
                      <td>
                        <StatusBadge enabled={u.enabled} />
                      </td>
                      <td>{shortDate(u.createdAt)}</td>
                      <td>{isJustNow(u.lastActiveAt) ? <span className="a-just-now">Just now</span> : ago(u.lastActiveAt)}</td>
                      <td>
                        <Toggle
                          checked={u.enabled}
                          label={`Access for ${u.fullName}`}
                          disabled={u.id === me.id || busy === u.id || busy === 'bulk'}
                          onChange={(v) => changeAccess(u, v)}
                        />
                      </td>
                      <td>
                        <Link to={`/admin/users/${u.id}`} className="a-link" aria-label={`View ${u.fullName}`}>
                          <EyeIcon />
                        </Link>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            {filtered.length === 0 && <p className="a-empty">No users match these filters.</p>}
            <div className="a-table__foot">
              <span>
                Showing <strong>{filtered.length ? (current - 1) * PAGE_SIZE + 1 : 0}</strong> to <strong>{Math.min(current * PAGE_SIZE, filtered.length)}</strong> of{' '}
                <strong>{filtered.length}</strong> users
              </span>
              <Pager page={current} pages={pages} onPage={setPage} />
            </div>
          </>
        )}
      </div>
    </section>
  );
}
