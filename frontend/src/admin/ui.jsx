import { useEffect, useRef, useState } from 'react';
import { CalendarIcon, ChevronDownIcon, NextIcon, PersonIcon, PrevIcon } from './icons';

export const ROLE_SINGULAR = {
  ROLE_ADMIN: 'Administrator',
  ROLE_CISO: 'CISO',
  ROLE_GRC_ANALYST: 'GRC Analyst',
  ROLE_SOC_ANALYST: 'SOC Analyst',
  ROLE_PENTESTER: 'Penetration Tester',
  ROLE_IT_MANAGER: 'IT Manager',
  ROLE_EXEC_MGMT: 'Executive Management',
};
export const ROLE_PLURAL = {
  ROLE_ADMIN: 'Administrators',
  ROLE_CISO: 'CISOs',
  ROLE_GRC_ANALYST: 'GRC Analysts',
  ROLE_SOC_ANALYST: 'SOC Analysts',
  ROLE_PENTESTER: 'Penetration Testers',
  ROLE_IT_MANAGER: 'IT Managers',
  ROLE_EXEC_MGMT: 'Executive Management',
};
export const ROLE_SHORT = {
  ROLE_CISO: 'CISO',
  ROLE_GRC_ANALYST: 'GRC Analyst',
  ROLE_SOC_ANALYST: 'SOC Analyst',
  ROLE_PENTESTER: 'Pen Tester',
  ROLE_IT_MANAGER: 'IT Manager',
  ROLE_EXEC_MGMT: 'Exec Mgmt',
};

export const singular = (r) => ROLE_SINGULAR[r] || r || '—';
export const plural = (r) => ROLE_PLURAL[r] || r || '—';

/** "Jan 12, 2025" */
export function shortDate(iso) {
  if (!iso) return '—';
  return new Intl.DateTimeFormat('en-US', { month: 'short', day: '2-digit', year: 'numeric' }).format(new Date(iso));
}

/** "12 mins ago", "3 hours ago", "14 days ago", "Just now". */
export function ago(iso, now = Date.now()) {
  if (!iso) return 'Never';
  const s = Math.max(0, Math.round((now - new Date(iso).getTime()) / 1000));
  if (s < 120) return 'Just now';
  const m = Math.round(s / 60);
  if (m < 60) return `${m} mins ago`;
  const h = Math.round(m / 60);
  if (h < 24) return `${h} hour${h === 1 ? '' : 's'} ago`;
  const d = Math.round(h / 24);
  return `${d} day${d === 1 ? '' : 's'} ago`;
}

export const isJustNow = (iso) => !!iso && Date.now() - new Date(iso).getTime() < 120000;

export function Avatar({ size }) {
  return (
    <span className={`a-avatar${size === 'xl' ? ' a-avatar--xl' : ''}`} aria-hidden="true">
      <PersonIcon />
    </span>
  );
}

export function StatusBadge({ enabled, dot = false, label }) {
  return (
    <span className={`a-status${enabled ? '' : ' a-status--bad'}${dot ? ' a-status--dot' : ''}`}>
      {label || (enabled ? 'Active' : 'Inactive')}
    </span>
  );
}

export function Toggle({ checked, onChange, label, disabled }) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      aria-label={label}
      className="a-toggle"
      disabled={disabled}
      onClick={() => onChange(!checked)}
    />
  );
}

const RANGES = [7, 30, 90];

/** "Last 30 Days" dropdown from the design. */
export function DateRange({ value, onChange, id = 'range' }) {
  const [open, setOpen] = useState(false);
  const ref = useRef(null);
  useEffect(() => {
    if (!open) return undefined;
    const close = (e) => !ref.current?.contains(e.target) && setOpen(false);
    const esc = (e) => e.key === 'Escape' && setOpen(false);
    document.addEventListener('mousedown', close);
    document.addEventListener('keydown', esc);
    return () => {
      document.removeEventListener('mousedown', close);
      document.removeEventListener('keydown', esc);
    };
  }, [open]);
  return (
    <div className="a-range" ref={ref}>
      <button
        type="button"
        id={id}
        className="a-range__btn"
        aria-haspopup="menu"
        aria-expanded={open}
        aria-label={`Period: last ${value} days`}
        onClick={() => setOpen((o) => !o)}
      >
        <CalendarIcon />
        Last {value} Days
        <ChevronDownIcon />
      </button>
      {open && (
        <ul className="a-range__menu" role="menu">
          {RANGES.map((r) => (
            <li key={r}>
              <button
                type="button"
                role="menuitemradio"
                aria-checked={r === value}
                onClick={() => {
                  onChange(r);
                  setOpen(false);
                }}
              >
                Last {r} Days {r === value && <span aria-hidden="true">✓</span>}
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

/** Previous · 1 2 3 … · Next */
export function Pager({ page, pages, onPage }) {
  const nums = [];
  for (let p = 1; p <= pages; p++) {
    if (p <= 3 || p === pages || Math.abs(p - page) <= 1) nums.push(p);
    else if (nums[nums.length - 1] !== '…') nums.push('…');
  }
  return (
    <nav className="a-pager" aria-label="Pagination">
      <button type="button" className="a-btn" onClick={() => onPage(page - 1)} disabled={page <= 1}>
        <PrevIcon width={16} height={16} /> Previous
      </button>
      {nums.map((n, i) =>
        n === '…' ? (
          <span key={`e${i}`} aria-hidden="true">
            …
          </span>
        ) : (
          <button key={n} type="button" className="a-pager__num" aria-current={n === page ? 'page' : undefined} onClick={() => onPage(n)}>
            {n}
          </button>
        ),
      )}
      <button type="button" className="a-btn" onClick={() => onPage(page + 1)} disabled={page >= pages}>
        Next <NextIcon width={16} height={16} />
      </button>
    </nav>
  );
}

/** Percentage change, rounded; null without a baseline. */
export function growth(now, before) {
  if (!before) return null;
  return Math.round(((now - before) / before) * 100);
}

export function formatMinutes(min) {
  const h = Math.floor(min / 60);
  const m = Math.round(min % 60);
  return `${h}h ${m}m`;
}

/** Compact signed duration for deltas: "+2h", "+45m", "−1h 30m". */
export function formatDelta(min) {
  const sign = min >= 0 ? '+' : '−';
  const a = Math.abs(min);
  const h = Math.floor(a / 60);
  const m = Math.round(a % 60);
  return `${sign}${h ? `${h}h` : ''}${h && m ? ' ' : ''}${m || !h ? `${m}m` : ''}`;
}
