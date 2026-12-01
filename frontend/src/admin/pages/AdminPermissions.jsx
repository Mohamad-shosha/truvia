import { useEffect, useMemo, useState } from 'react';
import { OPERATIONAL_ROLES, getModuleAccess, listConsoleUsers, saveModuleAccess } from '../adminApi';
import { ResetIcon, SearchIcon } from '../icons';
import { Avatar, Toggle, singular } from '../ui';

function timeOf(iso) {
  return new Intl.DateTimeFormat('en-GB', { hour: '2-digit', minute: '2-digit' }).format(new Date(iso));
}

export default function AdminPermissions() {
  const [users, setUsers] = useState([]);
  const [q, setQ] = useState('');
  const [status, setStatus] = useState('');
  const [role, setRole] = useState('');
  const [selectedId, setSelectedId] = useState(null);
  const [access, setAccess] = useState(null);
  const [draft, setDraft] = useState({});
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState('');
  const [error, setError] = useState('');

  useEffect(() => {
    listConsoleUsers()
      .then((list) => {
        const operational = list.filter((u) => OPERATIONAL_ROLES.includes(u.role));
        setUsers(operational);
        setSelectedId((id) => id ?? operational[0]?.id ?? null);
      })
      .catch((err) => setError(err.message || 'Could not load users.'));
  }, []);

  useEffect(() => {
    if (selectedId == null) return;
    setNotice('');
    getModuleAccess(selectedId)
      .then((a) => {
        setAccess(a);
        setDraft(Object.fromEntries(a.modules.map((m) => [m.key, m.enabled])));
      })
      .catch((err) => setError(err.message || 'Could not load module access.'));
  }, [selectedId]);

  const visible = useMemo(() => {
    const needle = q.trim().toLowerCase();
    return users
      .filter((u) => !role || u.role === role)
      .filter((u) => !status || (status === 'active' ? u.enabled : !u.enabled))
      .filter((u) => !needle || [u.fullName, u.email, singular(u.role)].some((f) => f.toLowerCase().includes(needle)));
  }, [users, q, role, status]);

  const selectedUser = users.find((u) => u.id === selectedId);
  const enabledCount = access ? access.modules.filter((m) => draft[m.key]).length : 0;
  const total = access?.total ?? 0;
  const dirty = access ? access.modules.some((m) => draft[m.key] !== m.enabled) : false;
  const coverage = total ? Math.round((enabledCount / total) * 100) : 0;

  function setAll(value) {
    setDraft(Object.fromEntries(access.modules.map((m) => [m.key, value])));
  }

  async function save() {
    setBusy(true);
    setError('');
    try {
      const a = await saveModuleAccess(selectedId, draft);
      setAccess(a);
      setDraft(Object.fromEntries(a.modules.map((m) => [m.key, m.enabled])));
      setNotice(`Sidebar access saved for ${selectedUser?.fullName}.`);
    } catch (err) {
      setError(err.message || 'Could not save changes.');
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="a-page" aria-labelledby="perm-title">
      <header className="a-head">
        <div>
          <h1 id="perm-title">User Access &amp; Permissions</h1>
          <p style={{ maxWidth: 'none' }}>Override or customize sidebar visibility for specific users across live operational instances.</p>
        </div>
      </header>

      {notice && (
        <div className="a-alert" role="status">
          {notice}
        </div>
      )}
      {error && <div className="a-alert a-alert--bad">{error}</div>}

      <section className="a-card a-card--pad" aria-labelledby="select-user-title">
        <h2 id="select-user-title" className="a-card__title" style={{ marginBottom: 24 }}>
          Select User
        </h2>
        <div style={{ display: 'flex', gap: 8, alignItems: 'center', flexWrap: 'wrap' }}>
          <div className="a-search-field">
            <SearchIcon />
            <input type="search" className="a-input" placeholder="Search by name, email, or role..." aria-label="Search users" value={q} onChange={(e) => setQ(e.target.value)} />
          </div>
          <select className="a-select" aria-label="Status" value={status} onChange={(e) => setStatus(e.target.value)}>
            <option value="">All Statuses</option>
            <option value="active">Active</option>
            <option value="inactive">Inactive</option>
          </select>
          <span className="a-filters__spacer" />
          <button
            type="button"
            className="a-btn"
            onClick={() => {
              setQ('');
              setStatus('');
              setRole('');
            }}
          >
            <ResetIcon /> Reset
          </button>
        </div>
        <div className="a-role-chips" role="group" aria-label="Filter by role">
          <button type="button" className="a-role-chip" aria-pressed={!role} onClick={() => setRole('')}>
            All
          </button>
          {OPERATIONAL_ROLES.map((r) => (
            <button key={r} type="button" className="a-role-chip" aria-pressed={role === r} onClick={() => setRole(r)}>
              {singular(r)}
            </button>
          ))}
        </div>
        <ul className="a-userlist">
          {visible.map((u) => (
            <li key={u.id}>
              <button type="button" aria-current={u.id === selectedId} onClick={() => setSelectedId(u.id)}>
                <Avatar />
                <span>
                  <strong>{u.fullName}</strong>
                  <small>{u.email}</small>
                </span>
                <span className="a-userlist__role">{singular(u.role)}</span>
              </button>
            </li>
          ))}
          {visible.length === 0 && <li className="a-empty">No users match these filters.</li>}
        </ul>
      </section>

      {access && selectedUser && (
        <section className="a-card a-card--pad" aria-labelledby="modules-title">
          <div className="a-card__head">
            <div>
              <h2 id="modules-title" className="a-card__title">
                Sidebar Navigation Visibility for: {selectedUser.fullName} ({singular(selectedUser.role)})
              </h2>
              <p className="a-card__sub">Toggle which modules appear in the navigation bar when this user logs into TRUVIA.</p>
            </div>
            <div className="a-actions" style={{ gap: 8 }}>
              <button type="button" className="a-btn" style={{ height: 26, fontWeight: 600 }} onClick={() => setAll(false)}>
                Disable All
              </button>
              <button type="button" className="a-btn" style={{ height: 26, fontWeight: 600 }} onClick={() => setAll(true)}>
                Enable All
              </button>
            </div>
          </div>
          <div className="a-modules">
            {access.modules.map((m) => (
              <div key={m.key} className="a-module">
                <span>{m.label}</span>
                <Toggle checked={!!draft[m.key]} label={m.label} onChange={(val) => setDraft((d) => ({ ...d, [m.key]: val }))} />
              </div>
            ))}
          </div>
          <p className="a-card__sub" style={{ marginTop: 36 }}>
            {access.updatedAt
              ? `Last updated at ${timeOf(access.updatedAt)} by ${access.updatedBy || 'an administrator'} (Admin). `
              : "Using the role's standard module access. "}
            {enabledCount} of {total} modules enabled for this user.
          </p>
        </section>
      )}

      {access && (
        <section className="a-card a-card--pad" aria-label="Access coverage">
          <div className="a-card__head">
            <strong style={{ fontSize: 13 }}>Access Coverage</strong>
            <strong style={{ fontSize: 13, color: 'var(--a-accent)' }}>{coverage}%</strong>
          </div>
          <div className="a-coverage__bar" role="meter" aria-valuemin={0} aria-valuemax={100} aria-valuenow={coverage} aria-label="Access coverage">
            <span style={{ width: `${coverage}%` }} />
          </div>
          <p className="a-card__sub" style={{ margin: 0 }}>
            Custom override profiles take precedence over standard RBAC mappings defined at the organizational tier.
          </p>
        </section>
      )}

      {access && (
        <div className="a-actions" style={{ justifyContent: 'flex-end' }}>
          <button
            type="button"
            className="a-btn a-btn--lg"
            style={{ minWidth: 170 }}
            disabled={!dirty || busy}
            onClick={() => setDraft(Object.fromEntries(access.modules.map((m) => [m.key, m.enabled])))}
          >
            Discard Changes
          </button>
          <button type="button" className="a-btn a-btn--primary a-btn--lg" style={{ minWidth: 170 }} disabled={!dirty || busy} onClick={save}>
            {busy ? 'Saving…' : 'Save Changes'}
          </button>
        </div>
      )}
    </section>
  );
}
