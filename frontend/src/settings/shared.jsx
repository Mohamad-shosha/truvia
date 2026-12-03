import { PersonIcon } from './icons';

/** Short role names for chips ("GRC" in the design). */
const ROLE_CHIP = {
  ROLE_ADMIN: 'Admin',
  ROLE_CISO: 'CISO',
  ROLE_GRC_ANALYST: 'GRC',
  ROLE_SOC_ANALYST: 'SOC',
  ROLE_PENTESTER: 'Pentest',
  ROLE_IT_MANAGER: 'IT',
  ROLE_EXEC_MGMT: 'Exec',
};
export const roleChip = (roles = []) => ROLE_CHIP[roles[0]] || (roles[0] || '').replace(/^ROLE_/, '');

/** "4h 12m" since `iso` (minutes only under an hour, days over a day). */
export function sessionLength(iso, now = Date.now()) {
  if (!iso) return '';
  const min = Math.max(0, Math.floor((now - new Date(iso).getTime()) / 60000));
  if (min < 60) return `${min}m`;
  const h = Math.floor(min / 60);
  if (h < 24) return `${h}h ${min % 60}m`;
  return `${Math.floor(h / 24)}d ${h % 24}h`;
}

/** "just now", "2m ago", "1h ago", "3d ago" (notification panel). */
export function shortAgo(iso, now = Date.now()) {
  if (!iso) return '';
  const min = Math.floor((now - new Date(iso).getTime()) / 60000);
  if (min < 1) return 'just now';
  if (min < 60) return `${min}m ago`;
  const h = Math.floor(min / 60);
  if (h < 24) return `${h}h ago`;
  const d = Math.floor(h / 24);
  return d < 30 ? `${d}d ago` : new Date(iso).toLocaleDateString();
}

/** Round profile photo, or the placeholder figure. */
export function UserPhoto({ url, className = 'mx-who__avatar', alt = '' }) {
  return (
    <span className={className}>
      {url ? <img src={url} alt={alt} /> : <PersonIcon />}
    </span>
  );
}

/**
 * Estimated entropy of a password: length × log2(size of the character pool it uses). A rough guide shown
 * under the field; the server's rules still decide what is accepted.
 */
export function passwordStrength(pw = '') {
  if (!pw) return { bits: 0, level: 'none', label: '' };
  let pool = 0;
  if (/[a-z]/.test(pw)) pool += 26;
  if (/[A-Z]/.test(pw)) pool += 26;
  if (/\d/.test(pw)) pool += 10;
  if (/[^A-Za-z0-9]/.test(pw)) pool += 33;
  const bits = Math.round(pw.length * Math.log2(Math.max(pool, 2)));
  if (bits >= 70) return { bits, level: 'strong', label: `Strong (${bits} bits entropy)` };
  if (bits >= 45) return { bits, level: 'fair', label: `Fair (${bits} bits entropy)` };
  return { bits, level: 'weak', label: `Weak (${bits} bits entropy)` };
}
