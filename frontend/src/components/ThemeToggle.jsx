import { useEffect, useState } from 'react';
import { MoonIcon, SunIcon } from './icons';

const KEY = 'truvia-theme';

export function initTheme() {
  let theme = 'light';
  try {
    theme = localStorage.getItem(KEY)
      || (window.location.pathname === '/login'
        ? 'dark'
        : window.matchMedia?.('(prefers-color-scheme: dark)').matches ? 'dark' : 'light');
  } catch {
    /* storage unavailable */
  }
  document.documentElement.dataset.theme = theme;
  return theme;
}

export default function ThemeToggle({ className = '', showModeLabel = false, modeIcons, modeLabel }) {
  const [theme, setTheme] = useState(() => document.documentElement.dataset.theme || 'light');

  useEffect(() => {
    document.documentElement.dataset.theme = theme;
    try {
      localStorage.setItem(KEY, theme);
    } catch {
      /* ignore */
    }
  }, [theme]);

  const next = theme === 'dark' ? 'light' : 'dark';
  return (
    <button
      type="button"
      id="theme-toggle"
      className={`icon-btn ${className}`.trim()}
      onClick={() => setTheme(next)}
      aria-label={modeLabel ? `Switch to ${next} mode` : showModeLabel ? `${next[0].toUpperCase()}${next.slice(1)} mode` : `Switch to ${next} mode`}
      title={`Switch to ${next} mode`}
    >
      {showModeLabel && modeIcons ? (
        <img src={theme === 'dark' ? modeIcons.light : modeIcons.dark} alt="" />
      ) : (
        theme === 'dark' ? <SunIcon /> : <MoonIcon />
      )}
      {showModeLabel && (
        <span className="theme-toggle__label">
          {modeLabel || `${next[0].toUpperCase()}${next.slice(1)} mode`}
        </span>
      )}
    </button>
  );
}
