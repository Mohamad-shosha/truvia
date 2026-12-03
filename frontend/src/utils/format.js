export const ROLE_LABELS = {
  ROLE_ADMIN: 'Administrator',
  ROLE_CISO: 'CISO',
  ROLE_GRC_ANALYST: 'GRC Analyst',
  ROLE_SOC_ANALYST: 'SOC Analyst',
  ROLE_PENTESTER: 'Penetration Tester',
  ROLE_IT_MANAGER: 'IT Manager',
  ROLE_EXEC_MGMT: 'Executive Management',
};

export const roleLabel = (role) => ROLE_LABELS[role] || role;

const UNITS = [
  ['year', 365 * 24 * 3600],
  ['month', 30 * 24 * 3600],
  ['week', 7 * 24 * 3600],
  ['day', 24 * 3600],
  ['hour', 3600],
  ['minute', 60],
];

/** "5 minutes ago", "in 3 days", "just now". Returns `fallback` for empty input. */
export function formatRelative(iso, { now = Date.now(), fallback = '—' } = {}) {
  if (!iso) return fallback;
  const seconds = Math.round((new Date(iso).getTime() - now) / 1000);
  if (Math.abs(seconds) < 45) return 'just now';
  const rtf = new Intl.RelativeTimeFormat('en', { numeric: 'auto' });
  for (const [unit, size] of UNITS) {
    if (Math.abs(seconds) >= size) return rtf.format(Math.round(seconds / size), unit);
  }
  return rtf.format(Math.round(seconds / 60), 'minute');
}

/** Date format chosen in Settings → Preferences; null keeps the viewer's locale format. */
let dateFormat = null;
export const DATE_FORMATS = ['YYYY-MM-DD', 'DD/MM/YYYY', 'MM/DD/YYYY', 'MMM D, YYYY'];
export function setDateFormat(fmt) {
  dateFormat = DATE_FORMATS.includes(fmt) ? fmt : null;
}

const pad = (n) => String(n).padStart(2, '0');
const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

/** Formats a Date's local calendar day with one of DATE_FORMATS. */
export function formatDay(date, fmt) {
  const y = date.getFullYear();
  const m = date.getMonth() + 1;
  const d = date.getDate();
  switch (fmt) {
    case 'DD/MM/YYYY':
      return `${pad(d)}/${pad(m)}/${y}`;
    case 'MM/DD/YYYY':
      return `${pad(m)}/${pad(d)}/${y}`;
    case 'MMM D, YYYY':
      return `${MONTHS[m - 1]} ${d}, ${y}`;
    default:
      return `${y}-${pad(m)}-${pad(d)}`;
  }
}

/** "22 Nov 2026, 14:05" in the viewer's locale and time zone (or the chosen date format). */
export function formatDateTime(iso, fallback = '—') {
  if (!iso) return fallback;
  const date = new Date(iso);
  if (dateFormat) {
    return `${formatDay(date, dateFormat)}, ${new Intl.DateTimeFormat(undefined, { timeStyle: 'short' }).format(date)}`;
  }
  return new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' }).format(date);
}

/** "22 Nov 2026" (or the chosen date format). */
export function formatDate(iso, fallback = '—') {
  if (!iso) return fallback;
  const date = new Date(iso);
  if (dateFormat) return formatDay(date, dateFormat);
  return new Intl.DateTimeFormat(undefined, { dateStyle: 'medium' }).format(date);
}

/** "Nov 22" for a YYYY-MM-DD calendar date (UTC day from the API, shown as that same day). */
export function formatShortDay(isoDate) {
  const [y, m, d] = isoDate.split('-').map(Number);
  return new Intl.DateTimeFormat(undefined, { month: 'short', day: 'numeric', timeZone: 'UTC' }).format(
    new Date(Date.UTC(y, m - 1, d)),
  );
}

export const firstName = (fullName = '') => fullName.trim().split(/\s+/)[0] || fullName;
