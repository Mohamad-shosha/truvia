import { NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { useEffect, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import Logo from './Logo';
import { http } from '../services/apiClient';
import { RISK_READ_ROLES } from '../services/riskService';
import {
  AddUserIcon,
  BellIcon,
  DashboardIcon,
  GlobeIcon,
  MoonIcon,
  PersonIcon,
  RoleIcon,
  SearchIcon,
  SettingsIcon,
  ShieldIcon,
  SignOutIcon,
  SparkIcon,
  SunIcon,
  SupportIcon,
  UsersIcon,
} from '../admin/icons';
import { ChecklistIcon, PulseIcon, WarningIcon } from './icons';
import { roleLabel } from '../utils/format';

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
  { to: '/risks', id: 'nav-risks', label: 'Risks', icon: WarningIcon, roles: RISK_READ_ROLES, modules: ['risk-register', 'executive-risk-overview'] },
  { id: 'nav-controls', label: 'Controls', icon: ShieldIcon, soon: 'Phase 5', roles: ['ROLE_CISO', 'ROLE_GRC_ANALYST'], modules: ['control-library-annex-a'] },
  { id: 'nav-compliance', label: 'Compliance', icon: ChecklistIcon, soon: 'Phase 5', roles: ['ROLE_CISO', 'ROLE_GRC_ANALYST', 'ROLE_EXEC_MGMT'], modules: ['compliance-iso-pci', 'compliance-overview', 'compliance-status'] },
  { id: 'nav-incidents', label: 'Incidents', icon: PulseIcon, soon: 'Phase 6', roles: ['ROLE_CISO', 'ROLE_SOC_ANALYST', 'ROLE_EXEC_MGMT'], modules: ['incident-triage', 'incident-overview', 'incident-trends'] },
];

const THEME_KEY = 'truvia-theme';

function useTheme() {
  const [theme, setTheme] = useState(() => document.documentElement.dataset.theme || 'light');
  useEffect(() => {
    document.documentElement.dataset.theme = theme;
    try {
      localStorage.setItem(THEME_KEY, theme);
    } catch {
      /* storage unavailable */
    }
  }, [theme]);
  return [theme, () => setTheme((t) => (t === 'dark' ? 'light' : 'dark'))];
}

/** The one application layout: design sidebar, AI card and top bar, with navigation chosen by role. */
export default function Layout() {
  const { user, logout, hasRole } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [theme, toggleTheme] = useTheme();
  const [signingOut, setSigningOut] = useState(false);
  const [open, setOpen] = useState(false);
  const [q, setQ] = useState('');
  const [hidden, setHidden] = useState([]);
  const isAdmin = hasRole('ROLE_ADMIN');

  useEffect(() => setOpen(false), [location.pathname]);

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
    <div className="admin-ui">
      <aside className={`a-side${open ? ' is-open' : ''}`} aria-label="Main navigation">
        <div className="a-logo">
          <Logo size={52} />
        </div>
        <nav className="a-nav" aria-label="Primary">
          {nav.map(({ to, id, label, icon: Icon, end, also, soon }) =>
            soon ? (
              <span key={id} id={id} className="a-nav__link is-disabled" aria-disabled="true" title={`${label} arrives with ${soon}`}>
                <Icon />
                {label}
                <span className="a-nav__soon">Soon</span>
              </span>
            ) : (
              <NavLink
                key={id}
                to={to}
                id={id}
                end={end}
                className={({ isActive }) => `a-nav__link${isActive || (also && also.test(location.pathname)) ? ' active' : ''}`}
              >
                <Icon />
                {label}
              </NavLink>
            ),
          )}
        </nav>
        <div className="a-ai" aria-label="AI TRUVIA assistant">
          <span className="a-ai__icon">
            <SparkIcon width={22} height={22} />
          </span>
          <div className="a-ai__head">
            <span>AI TRUVIA</span>
            <span className="a-ai__status" title="The AI assistant arrives with Phase 7">
              Phase 7
            </span>
          </div>
          <p>I'm Ai assistant for this project. I work to answer questions and help you to find what you need quickly and easily.</p>
        </div>
        <div className="a-side__bottom">
          <NavLink to="/profile" id="nav-profile" className="a-nav__link">
            <SettingsIcon />
            Settings
          </NavLink>
          <span className="a-nav__link is-disabled" aria-disabled="true" title="Support center is coming soon">
            <SupportIcon />
            Support Center
          </span>
          <button type="button" id="logout-button" className="a-nav__link a-signout" onClick={signOut} disabled={signingOut}>
            <SignOutIcon />
            {signingOut ? 'Signing out…' : 'Sign Out'}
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
              {theme === 'dark' ? <SunIcon /> : <MoonIcon />}
            </button>
            <span className="a-iconbtn a-iconbtn--opt" role="img" aria-disabled="true" aria-label="Language: English (more languages coming)" title="English (more languages coming)">
              <GlobeIcon />
            </span>
            <span className="a-iconbtn a-iconbtn--opt" role="img" aria-disabled="true" aria-label="Notifications arrive with Phase 6" title="Notifications arrive with Phase 6">
              <BellIcon />
            </span>
            <button type="button" className="a-iconbtn a-iconbtn--opt" aria-label="Settings" onClick={() => navigate('/profile')}>
              <SettingsIcon />
            </button>
            <span className="a-tools__sep" aria-hidden="true" />
            <NavLink to="/profile" className="a-avatar-btn" title={`${user.fullName} · ${user.roles.map(roleLabel).join(', ')}`}>
              <span className="a-avatar" style={{ width: 30, height: 30, boxShadow: 'none' }}>
                <PersonIcon />
              </span>
              <span className="sr-only">Your profile</span>
            </NavLink>
          </div>
        </header>
        <main className="a-main">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
