import Logo from './Logo';
import ThemeToggle from './ThemeToggle';
import { BrainIcon, ChartIcon, ChecklistIcon, ShieldIcon } from './icons';

const FEATURES = [
  { icon: <ShieldIcon />, title: 'Risk', sub: 'Management' },
  { icon: <ChecklistIcon />, title: 'Compliance', sub: 'Automation' },
  { icon: <ChartIcon />, title: 'Real-time', sub: 'Insights' },
  { icon: <BrainIcon />, title: 'AI-Powered', sub: 'Decisions' },
];

function HeroArt() {
  return (
    <svg className="hero__art" viewBox="0 0 420 300" aria-hidden="true" focusable="false">
      <g className="hero__orbits art-accent-stroke" fill="none" strokeOpacity=".35">
        <ellipse cx="210" cy="160" rx="190" ry="70" />
        <ellipse cx="210" cy="160" rx="150" ry="52" strokeOpacity=".25" />
        <path d="M10 210C90 150 150 230 230 180s130-40 180-90" strokeOpacity=".5" />
      </g>
      <g className="art-accent">
        <circle cx="52" cy="196" r="4" />
        <circle cx="352" cy="102" r="4" />
        <circle cx="318" cy="228" r="3.5" />
        <circle cx="96" cy="120" r="3" />
      </g>
      <rect className="art-surface-2 art-line" x="246" y="46" width="96" height="130" rx="10" strokeWidth="1.5" transform="rotate(8 294 111)" />
      <path className="art-surface art-line" d="M210 30l86 32v70c0 56-36 98-86 120-50-22-86-64-86-120V62z" strokeWidth="3" />
      <path className="art-surface-2 art-line" d="M210 52l66 24v56c0 44-28 78-66 96-38-18-66-52-66-96V76z" strokeWidth="2" />
      <g className="art-accent-stroke" fill="none" strokeWidth="9" strokeLinecap="round" strokeLinejoin="round">
        <path d="M178 96h46" />
        <path d="M178 96l32 60 33-60" />
        <path d="M210 96v26" />
      </g>
      <circle className="art-accent" cx="210" cy="135" r="5.5" />
    </svg>
  );
}

/** Two-column marketing + form layout shared by Login and Register. */
export default function AuthLayout({ children }) {
  return (
    <div className="auth-page">
      <div className="auth-page__tools">
        <ThemeToggle />
      </div>

      <section className="hero" aria-label="About TRUVIA">
        <Logo size={44} />
        <h2 className="hero__title">
          Intelligence
          <br />
          for a <span className="accent">Safer Tomorrow.</span>
        </h2>
        <p className="hero__sub">AI-powered cybersecurity risk management &amp; compliance platform.</p>

        <ul className="hero__features">
          {FEATURES.map((f) => (
            <li key={f.title}>
              <span className="hero__feature-icon">{f.icon}</span>
              <span>
                {f.title}
                <br />
                {f.sub}
              </span>
            </li>
          ))}
        </ul>
        <HeroArt />
      </section>

      <main className="auth-panel">
        <div className="auth-card">{children}</div>
      </main>
    </div>
  );
}
