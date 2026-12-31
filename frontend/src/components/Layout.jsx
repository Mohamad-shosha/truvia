import { NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { useEffect, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import Logo from './Logo';
import { http } from '../services/apiClient';
import { RISK_READ_ROLES } from '../services/riskService';
import { CLEVEL_READ_ROLES } from '../services/cLevelApi';
import { COMPLIANCE_READ_ROLES } from '../services/complianceApi';
import { CROSS_READ_ROLES } from '../services/crossFrameworkApi';
import { CONTROL_READ_ROLES } from '../services/controlLibraryApi';
import { EVIDENCE_READ_ROLES } from '../services/evidenceApi';
import { AUDIT_READ_ROLES } from '../services/internalAuditApi';
import {
  AddUserIcon,
  BarsIcon,
  BuildingIcon,
  CheckCircleIcon,
  ClockIcon,
  CodeIcon,
  DashboardIcon,
  GlobeIcon,
  LaptopIcon,
  MoonIcon,
  RoleIcon,
  SearchIcon,
  ServerIcon,
  SettingsIcon,
  ShieldIcon,
  SignOutIcon,
  SparkIcon,
  SunIcon,
  SupportIcon,
  TrendBoxIcon,
  UsersIcon,
} from '../admin/icons';
import { ChecklistIcon, PulseIcon, WarningIcon } from './icons';
import { PreferencesProvider, usePreferences } from '../context/PreferencesContext';
import { AccountMenu, NotificationsMenu, SignOutDialog } from './TopbarMenus';

/** Administrator navigation (Admin Dashboard design). */
const ADMIN_NAV = [
  { to: '/dashboard', id: 'nav-dashboard', label: 'Dashboard', icon: DashboardIcon, end: true },
  { to: '/admin/users', id: 'nav-admin', label: 'Users', icon: UsersIcon, end: true, also: /^\/admin\/users\/\d+/ },
  { to: '/admin/users/new', id: 'nav-add-user', label: 'Add User', icon: AddUserIcon, end: true },
  { to: '/admin/permissions', id: 'nav-permissions', label: 'Permissions', icon: ShieldIcon },
  { to: '/admin/roles', id: 'nav-roles', label: 'Role Directory', icon: RoleIcon },
];

/**
 * Workspace navigation for every other role. `roles` limits visibility, `modules` lets an administrator hide the
 * entry for a user (Permissions page), `soon` renders an upcoming module as a disabled entry.
 */
const WORKSPACE_NAV = [
  { to: '/dashboard', id: 'nav-dashboard', label: 'Dashboard', icon: DashboardIcon, end: true },
  { to: '/c-level', id: 'nav-c-level', label: 'C-Level Dashboard', icon: BarsIcon, roles: CLEVEL_READ_ROLES },
  { to: '/risks', id: 'nav-risks', label: 'Risk Register', icon: WarningIcon, roles: RISK_READ_ROLES, modules: ['risk-register', 'executive-risk-overview'] },
  { to: '/assets', id: 'nav-assets', label: 'Assets & Business Services', icon: ServerIcon, modules: ['assets-business-services'] },
  { id: 'nav-vulnerabilities', label: 'Vulnerability & CVE Intel', icon: PulseIcon, soon: '', modules: ['vulnerability-cve-intel'] },
  { to: '/compliance', id: 'nav-compliance', label: 'Compliance (ISO/PCI)', icon: ChecklistIcon, roles: COMPLIANCE_READ_ROLES, modules: ['compliance-iso-pci', 'compliance-overview', 'compliance-status'] },
  { to: '/cross-framework', id: 'nav-cross-framework', label: 'Cross Framework Mapping', icon: CodeIcon, roles: CROSS_READ_ROLES },
  { to: '/control-library', id: 'nav-controls', label: 'Control Library (Annex A)', icon: ShieldIcon, roles: CONTROL_READ_ROLES, modules: ['control-library-annex-a'] },
  { to: '/evidence-repository', id: 'nav-evidence', label: 'Evidence Repository', icon: LaptopIcon, roles: EVIDENCE_READ_ROLES },
  { id: 'nav-policy', label: 'Policy Lifecycle', icon: ClockIcon, soon: '' },
  { id: 'nav-exceptions', label: 'Risk Exceptions', icon: WarningIcon, soon: '' },
  { id: 'nav-remediation', label: 'Remediation & CAP', icon: TrendBoxIcon, soon: '' },
  { id: 'nav-vendors', label: 'Third-Party Vendors', icon: BuildingIcon, soon: '' },
  { to: '/internal-audits', id: 'nav-audits', label: 'Internal Audits', icon: CheckCircleIcon, roles: AUDIT_READ_ROLES },
];

/** The one application layout: design sidebar, AI card and top bar, with navigation chosen by role. */
export default function Layout() {
  return (
    <PreferencesProvider>
      <Shell />
    </PreferencesProvider>
  );
}

function Shell() {
  const { logout, hasRole } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const { theme, toggleTheme } = usePreferences();
  const [signingOut, setSigningOut] = useState(false);
  const [confirmOut, setConfirmOut] = useState(false);
  const [menu, setMenu] = useState(null);
  const [open, setOpen] = useState(false);
  const [collapsed, setCollapsed] = useState(() => localStorage.getItem('truvia-sidebar-collapsed') === 'true');

  useEffect(() => {
    localStorage.setItem('truvia-sidebar-collapsed', String(collapsed));
  }, [collapsed]);
  const [q, setQ] = useState('');
  const [hidden, setHidden] = useState([]);
  const isAdmin = hasRole('ROLE_ADMIN');

  useEffect(() => {
    setOpen(false);
    setMenu(null);
  }, [location.pathname]);

  // Modules an administrator switched off for this user are hidden from the sidebar.
  useEffect(() => {
    if (isAdmin) return undefined;
    let alive = true;
    http
      .get('/api/me/modules')
      .then((res) => alive && setHidden(res.data?.disabled || []))
      .catch(() => {});
    return () => {
      alive = false;
    };
  }, [isAdmin]);

  const visible = (item) => (!item.roles || hasRole(...item.roles)) && !(item.modules || []).some((k) => hidden.includes(k));
  const nav = isAdmin ? ADMIN_NAV : WORKSPACE_NAV.filter(visible);
  const searchTarget = isAdmin ? '/admin/users' : nav.some((i) => i.id === 'nav-risks') ? '/risks' : null;

  async function signOut() {
    setSigningOut(true);
    const { serverRevoked } = await logout();
    navigate('/login', { replace: true, state: { loggedOut: true, serverRevoked } });
  }

  function search(e) {
    e.preventDefault();
    const term = q.trim();
    if (!searchTarget) return;
    navigate(term ? `${searchTarget}?q=${encodeURIComponent(term)}${isAdmin ? '' : '&status=ALL'}` : searchTarget);
  }

  return (
    <div className={`admin-ui${collapsed ? ' is-collapsed' : ''}`}>
      <aside className={`a-side${open ? ' is-open' : ''}`} aria-label="Main navigation">
        <div className="a-logo">
          {collapsed ? (
            <button
              type="button"
              className="a-logo-expand"
              aria-label="Expand sidebar"
              aria-expanded="false"
              title="Expand sidebar"
              onClick={() => setCollapsed(false)}
            >
              <Logo size={32} withWordmark={false} />
            </button>
          ) : (
            <Logo size={36} withWordmark />
          )}
          {!collapsed && (
          <button
            type="button"
            className="a-side-toggle"
            aria-label="Collapse sidebar"
            aria-expanded="true"
            title="Collapse sidebar"
            onClick={() => setCollapsed(true)}
          >
            ‹
          </button>
          )}
        </div>
        <nav className="a-nav" aria-label="Primary">
          {nav.map(({ to, id, label, icon: Icon, end, also, soon }) =>
            soon !== undefined ? (
              <span key={id} id={id} className="a-nav__link is-disabled" aria-disabled="true" title={soon ? `${label} arrives with ${soon}` : `${label} is not available yet`}>
                <Icon />
                <span className="a-nav__label">{label}</span>
                {soon && <span className="a-nav__soon">Soon</span>}
              </span>
            ) : (
              <NavLink
                key={id}
                to={to}
                id={id}
                end={end}
                title={label}
                className={({ isActive }) => `a-nav__link${isActive || (also && also.test(location.pathname)) ? ' active' : ''}`}
              >
                <Icon />
                <span className="a-nav__label">{label}</span>
              </NavLink>
            ),
          )}
        </nav>
        <div className="a-ai" aria-label="AI TRUVIA assistant" title="AI TRUVIA">
          <span className="a-ai__icon">
            <SparkIcon width={22} height={22} />
          </span>
          <div className="a-ai__head">
            <span>AI TRUVIA</span>
          </div>
          <p>Ask about risks, controls and compliance.</p>
        </div>
        <div className="a-side__bottom">
          <NavLink to="/settings" id="nav-profile" className="a-nav__link" title="Settings">
            <SettingsIcon />
            <span className="a-nav__label">Settings</span>
          </NavLink>
          <NavLink to="/support" id="nav-support" className="a-nav__link" title="Support Center">
            <SupportIcon />
            <span className="a-nav__label">Support Center</span>
          </NavLink>
          <button type="button" id="logout-button" className="a-nav__link a-signout" title="Sign Out" onClick={() => setConfirmOut(true)} disabled={signingOut}>
            <SignOutIcon />
            <span className="a-nav__label">{signingOut ? 'Signing out…' : 'Sign Out'}</span>
          </button>
        </div>
      </aside>

      <div className="a-body">
        <header className="a-top">
          <button type="button" className="a-iconbtn a-menu-btn" aria-label={open ? 'Close menu' : 'Open menu'} aria-expanded={open} onClick={() => setOpen((o) => !o)}>
            ☰
          </button>
          {searchTarget ? (
            <form className="a-search" role="search" onSubmit={search}>
              <SearchIcon width={18} height={18} />
              <input
                type="search"
                placeholder="Global search..."
                aria-label={isAdmin ? 'Search users' : 'Search risks'}
                value={q}
                onChange={(e) => setQ(e.target.value)}
              />
            </form>
          ) : (
            <span />
          )}
          <div className="a-tools">
            <button type="button" className="a-iconbtn" aria-label={theme === 'dark' ? 'Switch to light mode' : 'Switch to dark mode'} onClick={toggleTheme}>
              {theme === 'dark' ? <MoonIcon /> : <SunIcon />}
            </button>
            <span className="a-iconbtn a-iconbtn--opt" role="img" aria-disabled="true" aria-label="Language: English (more languages coming)" title="English (more languages coming)">
              <GlobeIcon />
            </span>
            <NotificationsMenu open={menu === 'notifications'} setOpen={(v) => setMenu(v ? 'notifications' : null)} />
            <button type="button" className="a-iconbtn a-iconbtn--opt" aria-label="Settings" onClick={() => navigate('/settings')}>
              <SettingsIcon />
            </button>
            <span className="a-tools__sep" aria-hidden="true" />
            <AccountMenu open={menu === 'account'} setOpen={(v) => setMenu(v ? 'account' : null)} />
          </div>
        </header>
        <main className="a-main">
          <Outlet />
        </main>
      </div>
      <SignOutDialog open={confirmOut} busy={signingOut} onCancel={() => setConfirmOut(false)} onConfirm={signOut} />
    </div>
  );
}
