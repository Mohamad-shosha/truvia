import { useEffect, useState } from 'react';
import Logo from './Logo';
import { MoonIcon, SunIcon } from '../admin/icons';

const THEME_KEY = 'truvia-theme';

function GridIcon() {
  return (
    <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" aria-hidden="true">
      <rect x="3.5" y="3.5" width="7" height="7" rx="1" />
      <rect x="13.5" y="3.5" width="7" height="7" rx="1" />
      <rect x="3.5" y="13.5" width="7" height="7" rx="1" />
      <rect x="13.5" y="13.5" width="7" height="7" rx="1" />
    </svg>
  );
}

function TargetIcon() {
  return (
    <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" aria-hidden="true">
      <circle cx="12" cy="12" r="9" />
      <circle cx="12" cy="12" r="4.5" />
      <circle cx="12" cy="12" r="1.2" fill="currentColor" />
    </svg>
  );
}

const FEATURES = [
  { icon: <GridIcon />, title: 'See the bigger picture', sub: 'Bring your security priorities into one clear view.' },
  { icon: <TargetIcon />, title: 'Turn insight into focus', sub: 'Connect the context. Know what to work on next.' },
];

/** Shows the current colour mode; pressing it switches to the other one. */
function ModeButton() {
  const [theme, setTheme] = useState(() => document.documentElement.dataset.theme || 'light');
  useEffect(() => {
    document.documentElement.dataset.theme = theme;
    try {
      localStorage.setItem(THEME_KEY, theme);
    } catch {
      /* storage unavailable */
    }
  }, [theme]);
  const dark = theme === 'dark';
  return (
    <button
      type="button"
      className="login-mode"
      aria-label={dark ? 'Dark mode on. Switch to light mode' : 'Light mode on. Switch to dark mode'}
      onClick={() => setTheme(dark ? 'light' : 'dark')}
    >
      {dark ? <MoonIcon width={20} height={20} /> : <SunIcon width={20} height={20} />}
      <span>{dark ? 'Dark mode' : 'Light mode'}</span>
    </button>
  );
}

/** Sign-in page frame from the authentication design: top bar, value proposition and the card. */
export default function AuthLayout({ children }) {
  return (
    <div className="login-page">
      <header className="login-top">
        <div className="login-top__inner">
          <Logo size={26} />
          <div className="login-top__right">
            <span className="login-top__label">Employee workspace</span>
            <ModeButton />
          </div>
        </div>
      </header>

      <div className="login-main">
        <section className="login-hero" aria-label="About TRUVIA">
          <p className="login-hero__eyebrow">CYBER RISK. CONNECTED.</p>
          <h2 className="login-hero__title">
            Secure access.
            <br />
            <span>Clearer risk insight.</span>
          </h2>
          <p className="login-hero__sub">Access your TRUVIA workspace to connect assets, risk and compliance—and focus on what matters next.</p>
          <ul className="login-hero__features">
            {FEATURES.map((f) => (
              <li key={f.title}>
                <span className="login-hero__icon">{f.icon}</span>
                <span>
                  <strong>{f.title}</strong>
                  <span>{f.sub}</span>
                </span>
              </li>
            ))}
          </ul>
        </section>

        <main className="login-card">{children}</main>
      </div>
    </div>
  );
}
