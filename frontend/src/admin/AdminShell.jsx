import { NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { useEffect, useState } from 'react';
import { useAuth } from '../context/AuthContext';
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
} from './icons';

const NAV = [
  { to: '/dashboard', id: 'nav-dashboard', label: 'Dashboard', icon: DashboardIcon, end: true },
  { to: '/admin/users', id: 'nav-admin', label: 'Users', icon: UsersIcon, end: true, also: /^\/admin\/users\/\d+/ },
  { to: '/admin/users/new', id: 'nav-add-user', label: 'Add User', icon: AddUserIcon, end: true },
  { to: '/admin/permissions', id: 'nav-permissions', label: 'Permissions', icon: ShieldIcon },
  { to: '/admin/roles', id: 'nav-roles', label: 'Role Directory', icon: RoleIcon },
];

const THEME_KEY = 'truvia-theme';

/** TRUVIA mark from the admin design: open inverted triangle with a T stem and dot. */
function AdminLogo() {
  return (
    <span className="a-logo__mark" aria-label="TRUVIA">
      <svg width="58" height="52" viewBox="0 0 64 56" fill="none" aria-hidden="true">
        <g stroke="currentColor" strokeWidth="5.5" strokeLinecap="round" strokeLinejoin="round">
          <path d="M6 4h40" />
          <path d="M6 4l26 48 27-48" />
          <path d="M32 4v22" />
        </g>
        <circle cx="32" cy="34.5" r="4.2" fill="currentColor" />
      </svg>
      <span className="a-logo__word" aria-hidden="true">
        TRUVIA
      </span>
    </span>
  );
}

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

/** Layout of the admin console: the design's sidebar, AI card and top bar. */
export default function AdminShell() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [theme, toggleTheme] = useTheme();
  const [signingOut, setSigningOut] = useState(false);
  const [open, setOpen] = useState(false);
  const [q, setQ] = useState('');

  useEffect(() => setOpen(false), [location.pathname]);

  async function signOut() {
    setSigningOut(true);
    const { serverRevoked } = await logout();
    navigate('/login', { replace: true, state: { loggedOut: true, serverRevoked } });
  }

  function search(e) {
    e.preventDefault();
    navigate(q.trim() ? `/admin/users?q=${encodeURIComponent(q.trim())}` : '/admin/users');
  }

  return (
    <div className="admin-ui">
      <aside className={`a-side${open ? ' is-open' : ''}`} aria-label="Admin navigation">
        <div className="a-logo">
          <AdminLogo />
        </div>
        <nav className="a-nav" aria-label="Primary">
          {NAV.map(({ to, id, label, icon: Icon, end, also }) => (
            <NavLink
              key={to}
              to={to}
              id={id}
              end={end}
              className={({ isActive }) => `a-nav__link${isActive || (also && also.test(location.pathname)) ? ' active' : ''}`}
            >
              <Icon />
              {label}
            </NavLink>
          ))}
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
          <form className="a-search" role="search" onSubmit={search}>
            <SearchIcon width={18} height={18} />
            <input type="search" placeholder="Global search..." aria-label="Search users" value={q} onChange={(e) => setQ(e.target.value)} />
          </form>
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
            <NavLink to="/profile" className="a-avatar-btn" title={`${user.fullName} · Administrator`}>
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
