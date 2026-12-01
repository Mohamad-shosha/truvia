import { useEffect, useState } from 'react';
import { getRoleDirectory } from '../adminApi';
import { BoltIcon, BuildingIcon, CheckCircleIcon, CodeIcon, ServerIcon, ShieldIcon, TrendBoxIcon } from '../icons';

const ICONS = { shield: ShieldIcon, trend: TrendBoxIcon, bolt: BoltIcon, server: ServerIcon, code: CodeIcon, building: BuildingIcon };
/** Display order of the Role Directory design. */
const ORDER = ['ROLE_GRC_ANALYST', 'ROLE_CISO', 'ROLE_SOC_ANALYST', 'ROLE_IT_MANAGER', 'ROLE_PENTESTER', 'ROLE_EXEC_MGMT'];

export default function AdminRoles() {
  const [roles, setRoles] = useState({ status: 'loading', list: [], error: '' });

  useEffect(() => {
    getRoleDirectory()
      .then((list) => setRoles({ status: 'ready', list: [...list].sort((a, b) => ORDER.indexOf(a.role) - ORDER.indexOf(b.role)), error: '' }))
      .catch((err) => setRoles({ status: 'error', list: [], error: err.message || 'Could not load roles.' }));
  }, []);

  return (
    <section className="a-page" aria-labelledby="roles-title">
      <header className="a-head">
        <div>
          <h1 id="roles-title">Role Directory &amp; Guidelines</h1>
          <p>
            Reference guide for certified platform roles, technical responsibilities, and default module authorization baselines across the enterprise
            tenant.
          </p>
        </div>
      </header>
      {roles.status === 'loading' && <div className="a-card a-empty">Loading roles…</div>}
      {roles.status === 'error' && <div className="a-alert a-alert--bad">{roles.error}</div>}
      {roles.list.map((r) => {
        const Icon = ICONS[r.icon] || ShieldIcon;
        return (
          <section key={r.role} className="a-card a-role" aria-labelledby={`role-${r.role}`}>
            <div className="a-role__head">
              <span className="a-role__icon">
                <Icon />
              </span>
              <div>
                <h2 id={`role-${r.role}`}>{r.title}</h2>
                <p>{r.description}</p>
              </div>
            </div>
            <h3 className="a-role__label">Standard Module Access</h3>
            <ul className="a-role__grid">
              {r.modules.map((m) => (
                <li key={m.key}>
                  <CheckCircleIcon />
                  {m.label}
                </li>
              ))}
            </ul>
          </section>
        );
      })}
    </section>
  );
}
