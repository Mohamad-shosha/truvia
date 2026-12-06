import { Link } from 'react-router-dom';
import Logo from './Logo';
import ThemeToggle from './ThemeToggle';
import ThemeAsset from './ThemeAsset';

const FEATURES = [
  { icon: 'overview', title: 'See the bigger picture', sub: 'Bring your security priorities into one clear view.' },
  { icon: 'focus', title: 'Turn insight into focus', sub: 'Connect the context. Know what to work on next.' },
];

/** Sign-in page frame from the authentication design: top bar, value proposition and the card. */
export default function AuthLayout({ children }) {
  return (
    <div className="login-page">
      <header className="login-top">
        <div className="login-top__inner">
          <Logo
            size={24}
            markWidth={26}
            markSrc={{ dark: '/login-assets/brand-header.svg', light: '/login-assets/light/brand.svg' }}
            gap={8}
          />
          <div className="login-top__right">
            <span className="login-top__label">Employee workspace</span>
            <div className="login-top__actions">
              <ThemeToggle
                className="login-mode"
                showModeLabel
                modeLabel="Light mode"
                modeIcons={{
                  light: '/login-assets/sun-light.svg',
                  dark: '/login-assets/light/sun.svg',
                }}
              />
              <Link className="login-home" to="/">
                Back to home
              </Link>
            </div>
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
                <span className="login-hero__icon">
                  <ThemeAsset
                    darkSrc={`/login-assets/${f.icon}.svg`}
                    lightSrc={`/login-assets/light/${f.icon}.svg`}
                    alt=""
                  />
                </span>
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
