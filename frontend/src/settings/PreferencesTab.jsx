import { Toggle } from '../admin/ui';
import { formatDay } from '../utils/format';
import { CheckCircleIcon } from './icons';

const EXAMPLE = new Date(2026, 9, 24);
const DATE_FORMATS = ['YYYY-MM-DD', 'DD/MM/YYYY', 'MM/DD/YYYY', 'MMM D, YYYY'];
const THEMES = [
  { key: 'light', label: 'Light Mode', mini: '' },
  { key: 'dark', label: 'Dark Mode', mini: 'st-mini--dark' },
  { key: 'system', label: 'System Default', mini: 'st-mini--system' },
];

function Mini({ variant }) {
  return (
    <span className={`st-mini ${variant}`} aria-hidden="true">
      <span className="st-mini__bar" />
      <span className="st-mini__cards">
        <i />
        <i />
        <i />
      </span>
    </span>
  );
}

export default function PreferencesTab({ draft, setDraft }) {
  const set = (field) => (e) => setDraft((d) => ({ ...d, [field]: e.target.value }));
  const flip = (field) => (on) => setDraft((d) => ({ ...d, [field]: on }));

  return (
    <>
      <div className="st-card st-card--tight" style={{ padding: '32px 24px' }}>
        <div className="st-card__head">
          <div>
            <h2>Language, Date &amp; Font</h2>
            <p className="st-card__sub">Customize your numerical notations and typographic hierarchy.</p>
          </div>
        </div>
        <div className="st-grid-3">
          <div className="st-field">
            <label htmlFor="pref-language">Display Language</label>
            <select id="pref-language" className="a-select" value={draft.language} onChange={set('language')}>
              <option value="en">English (United States)</option>
              <option value="ar" disabled>
                العربية (coming soon)
              </option>
            </select>
          </div>
          <div className="st-field">
            <label htmlFor="pref-date">Date Format</label>
            <select id="pref-date" className="a-select" value={draft.dateFormat} onChange={set('dateFormat')}>
              {DATE_FORMATS.map((f) => (
                <option key={f} value={f}>
                  {f} (e.g. {formatDay(EXAMPLE, f)})
                </option>
              ))}
            </select>
          </div>
          <div className="st-field">
            <label htmlFor="pref-font">Font Size</label>
            <select id="pref-font" className="a-select" value={draft.fontSize} onChange={set('fontSize')}>
              <option value="small">Small</option>
              <option value="default">Default</option>
              <option value="large">Large</option>
            </select>
          </div>
        </div>
      </div>

      <div className="st-card" style={{ padding: '32px 24px' }}>
        <div className="st-card__head">
          <div>
            <h2>Theme</h2>
            <p className="st-card__sub">Select visual appearance mode for TRUVIA workspace.</p>
          </div>
        </div>
        <div className="st-themes" role="radiogroup" aria-label="Theme">
          {THEMES.map((t) => (
            <button
              key={t.key}
              type="button"
              role="radio"
              aria-checked={draft.theme === t.key}
              className="st-theme"
              onClick={() => setDraft((d) => ({ ...d, theme: t.key }))}
            >
              <Mini variant={t.mini} />
              <span className="st-theme__label">
                {t.label}
                {draft.theme === t.key && <CheckCircleIcon />}
              </span>
            </button>
          ))}
        </div>
      </div>

      <div className="st-card" style={{ padding: '32px 24px' }}>
        <div className="st-card__head">
          <div>
            <h2>Accessibility</h2>
            <p className="st-card__sub">Adjust animations and visual contrast for reduced eye strain.</p>
          </div>
        </div>
        <div className="st-rows">
          <div className="st-row">
            <div className="st-row__main">
              <strong>Reduce motion</strong>
              <span>Minimizes animations and screen transitions across threat maps and telemetry graphs.</span>
            </div>
            <Toggle checked={draft.reduceMotion} onChange={flip('reduceMotion')} label="Reduce motion" />
          </div>
          <div className="st-row">
            <div className="st-row__main">
              <strong>Increase text contrast</strong>
              <span>Boost font weight and perimeter boundaries for improved legibility in high-ambient light.</span>
            </div>
            <Toggle checked={draft.highContrast} onChange={flip('highContrast')} label="Increase text contrast" />
          </div>
        </div>
      </div>
    </>
  );
}
