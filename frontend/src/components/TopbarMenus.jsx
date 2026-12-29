import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { usePreferences } from '../context/PreferencesContext';
import { accountService } from '../services/accountService';
import { BellIcon } from '../admin/icons';
import { CloseIcon, GearIcon, InfoIcon, SignOutIcon } from '../settings/icons';
import { UserPhoto, sessionLength, shortAgo } from '../settings/shared';
import { roleLabel } from '../utils/format';

const POLL_MS = 60000;

/** Closes a popover on outside click or Escape. */
function useDismiss(open, onClose, ref) {
  useEffect(() => {
    if (!open) return undefined;
    const onDown = (e) => ref.current && !ref.current.contains(e.target) && onClose();
    const onKey = (e) => e.key === 'Escape' && onClose();
    document.addEventListener('mousedown', onDown);
    document.addEventListener('keydown', onKey);
    return () => {
      document.removeEventListener('mousedown', onDown);
      document.removeEventListener('keydown', onKey);
    };
  }, [open, onClose, ref]);
}

/** True when `now` falls inside a HH:mm–HH:mm window (the window may cross midnight). */
export function inQuietHours({ enabled, from, to }, now = new Date()) {
  if (!enabled || !from || !to || from === to) return false;
  const m = now.getHours() * 60 + now.getMinutes();
  const [fh, fm] = from.split(':').map(Number);
  const [th, tm] = to.split(':').map(Number);
  const a = fh * 60 + fm;
  const b = th * 60 + tm;
  return a < b ? m >= a && m < b : m >= a || m < b;
}

function beep() {
  try {
    const Ctx = window.AudioContext || window.webkitAudioContext;
    if (!Ctx) return;
    const ctx = new Ctx();
    const osc = ctx.createOscillator();
    const gain = ctx.createGain();
    osc.frequency.value = 880;
    gain.gain.setValueAtTime(0.08, ctx.currentTime);
    gain.gain.exponentialRampToValueAtTime(0.0001, ctx.currentTime + 0.4);
    osc.connect(gain).connect(ctx.destination);
    osc.start();
    osc.stop(ctx.currentTime + 0.4);
    osc.onended = () => ctx.close();
  } catch {
    /* audio unavailable */
  }
}

/** Bell button with the notification inbox (design: Notifications / Notifications Dark). */
export function NotificationsMenu({ open, setOpen }) {
  const navigate = useNavigate();
  const { prefs } = usePreferences();
  const [feed, setFeed] = useState({ unread: 0, items: [] });
  const [error, setError] = useState('');
  const ref = useRef(null);
  const seen = useRef(null);
  const prefsRef = useRef(prefs);
  prefsRef.current = prefs;

  const announce = useCallback((items) => {
    const p = prefsRef.current;
    const fresh = seen.current === null ? [] : items.filter((n) => !n.read && n.id > seen.current);
    seen.current = Math.max(seen.current ?? 0, ...items.map((n) => n.id), 0);
    if (!fresh.length) return;
    const quiet = inQuietHours(p.quietHours);
    const loud = fresh.filter((n) => n.category === 'CRITICAL_RISK' || !quiet);
    if (p.alerts.audioCues && loud.some((n) => n.category === 'CRITICAL_RISK')) beep();
    if (p.alerts.desktopPush && 'Notification' in window && Notification.permission === 'granted') {
      loud.slice(0, 3).forEach((n) => {
        try {
          const note = new Notification(n.title, { body: n.body || '', tag: `truvia-${n.id}` });
          note.onclick = () => {
            window.focus();
            if (n.link) navigate(n.link);
          };
        } catch {
          /* notifications unavailable */
        }
      });
    }
  }, [navigate]);

  const load = useCallback(() => {
    accountService
      .getNotifications(20)
      .then((data) => {
        setFeed(data);
        setError('');
        announce(data.items || []);
      })
      .catch((err) => setError(err.message || 'Notifications are unavailable right now.'));
  }, [announce]);

  useEffect(() => {
    load();
    const id = setInterval(() => document.visibilityState === 'visible' && load(), POLL_MS);
    return () => clearInterval(id);
  }, [load]);

  useEffect(() => {
    if (open) load();
  }, [open, load]);

  // Unread count on the browser tab (Settings → Notifications → badge counts).
  useEffect(() => {
    const base = document.title.replace(/^\(\d+\)\s*/, '');
    document.title = prefs.alerts.badgeCounts && feed.unread > 0 ? `(${feed.unread}) ${base}` : base;
  }, [feed.unread, prefs.alerts.badgeCounts]);
  useEffect(() => () => {
    document.title = document.title.replace(/^\(\d+\)\s*/, '');
  }, []);

  const close = useCallback(() => setOpen(false), [setOpen]);
  useDismiss(open, close, ref);

  async function markAll() {
    try {
      setFeed(await accountService.markAllRead());
    } catch (err) {
      setError(err.message);
    }
  }

  async function openItem(n) {
    if (!n.read) {
      accountService.markRead(n.id).then(setFeed).catch(() => {});
    }
    setOpen(false);
    if (n.link) navigate(n.link);
  }

  return (
    <div className="mx-anchor" ref={ref}>
      <button
        type="button"
        className="a-iconbtn a-iconbtn--opt"
        id="notifications-button"
        aria-label={feed.unread ? `Notifications, ${feed.unread} unread` : 'Notifications'}
        aria-haspopup="dialog"
        aria-expanded={open}
        onClick={() => setOpen(!open)}
      >
        <BellIcon />
        {feed.unread > 0 && <span className="mx-badge" aria-hidden="true" />}
      </button>
      {open && (
        <div className="mx-pop" role="dialog" aria-label="Notifications">
          <div className="mx-pop__head">
            <h2>Notifications</h2>
            {feed.unread > 0 && <span className="mx-new">{feed.unread} New</span>}
            <div className="mx-pop__tools">
              <button type="button" className="st-linkbtn" onClick={markAll} disabled={!feed.unread}>
                Mark all as read
              </button>
              <button
                type="button"
                className="mx-gear"
                aria-label="Notification settings"
                onClick={() => {
                  setOpen(false);
                  navigate('/settings?tab=notifications');
                }}
              >
                <GearIcon />
              </button>
            </div>
          </div>
          {error && !feed.items.length ? (
            <p className="mx-empty" role="alert">
              {error}
            </p>
          ) : feed.items.length === 0 ? (
            <p className="mx-empty">You're all caught up. Alerts about critical risks, support replies and your account appear here.</p>
          ) : (
            <ul className="mx-list">
              {feed.items.map((n) => (
                <li key={n.id}>
                  <button type="button" className={`mx-item${n.read ? '' : ' is-unread'}`} onClick={() => openItem(n)}>
                    <span className="mx-item__top">
                      <strong>{n.title}</strong>
                      <span className="mx-item__time">{shortAgo(n.createdAt)}</span>
                    </span>
                    {n.body && <p>{n.body}</p>}
                    {n.tag && <span className={`mx-tag${n.category === 'CRITICAL_RISK' ? ' mx-tag--bad' : ''}`}>{n.tag}</span>}
                  </button>
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
    </div>
  );
}

/** Started-at of this browser's session, for "Session: 4h 12m". */
function useSessionStart(active) {
  const [startedAt, setStartedAt] = useState(null);
  useEffect(() => {
    if (!active) return;
    accountService
      .getSessions()
      .then((list) => setStartedAt(list.find((s) => s.current)?.startedAt || null))
      .catch(() => {});
  }, [active]);
  return startedAt;
}

function Who({ user, avatarUrl, startedAt }) {
  const initials = user.fullName
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0])
    .join('')
    .toUpperCase();
  return (
    <div className="mx-who">
      {avatarUrl ? <UserPhoto url={avatarUrl} /> : <span className="a-avatar-initials mx-who__initials">{initials}</span>}
      <div className="mx-who__main">
        <div className="mx-who__name">
          {user.fullName}
          <span className="mx-role">{user.roles.map(roleLabel).join(', ')}</span>
        </div>
        <div className="mx-who__email">{user.email}</div>
      </div>
      {startedAt && <span className="mx-session">Session: {sessionLength(startedAt)}</span>}
    </div>
  );
}

/** Avatar button with the "Your account" card (design: Show Account / Show Account Dark). */
export function AccountMenu({ open, setOpen }) {
  const { user } = useAuth();
  const { avatarUrl } = usePreferences();
  const ref = useRef(null);
  const startedAt = useSessionStart(open);
  const close = useCallback(() => setOpen(false), [setOpen]);
  useDismiss(open, close, ref);

  return (
    <div className="mx-anchor" ref={ref}>
      <button type="button" className="a-avatar-btn" id="account-button" aria-label="Your account" aria-haspopup="dialog" aria-expanded={open} onClick={() => setOpen(!open)}>
        <span className="a-avatar-initials">
          {avatarUrl ? (
            <img src={avatarUrl} alt="" style={{ width: '100%', height: '100%', objectFit: 'cover' }} />
          ) : (
            user.fullName
              .split(/\s+/)
              .filter(Boolean)
              .slice(0, 2)
              .map((part) => part[0])
              .join('')
              .toUpperCase()
          )}
        </span>
        <span className="a-account-meta">
          <strong>{user.fullName}</strong>
          <small>{user.roles.map(roleLabel).join(', ')}</small>
        </span>
        <svg className="a-account-chevron" width="20" height="20" viewBox="0 0 24 24" fill="none" aria-hidden="true">
          <path d="m6 9 6 6 6-6" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" />
        </svg>
        <span className="sr-only">Your account</span>
      </button>
      {open && (
        <div className="mx-pop mx-account" role="dialog" aria-label="Your account" style={{ width: 'min(446px, calc(100vw - 32px))' }}>
          <div className="mx-account__head">
            <h2>Your account</h2>
            <button type="button" className="mx-x" aria-label="Close" onClick={close}>
              <CloseIcon />
            </button>
          </div>
          <Who user={user} avatarUrl={avatarUrl} startedAt={startedAt} />
          <div className="mx-account__foot">
            <Link to="/settings" onClick={close}>
              View my profile
            </Link>
          </div>
        </div>
      )}
    </div>
  );
}

/** "Confirm Sign Out" dialog (design: Sign Out Confirmation / Dark). */
export function SignOutDialog({ open, onCancel, onConfirm, busy }) {
  const { user } = useAuth();
  const { avatarUrl } = usePreferences();
  const startedAt = useSessionStart(open);
  const cancelRef = useRef(null);

  useEffect(() => {
    if (!open) return undefined;
    cancelRef.current?.focus();
    const onKey = (e) => e.key === 'Escape' && !busy && onCancel();
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [open, busy, onCancel]);

  if (!open) return null;
  return (
    <div className="a-overlay" onMouseDown={(e) => e.target === e.currentTarget && !busy && onCancel()}>
      <div className="mx-dialog" role="alertdialog" aria-modal="true" aria-labelledby="signout-title" aria-describedby="signout-text">
        <div className="mx-dialog__body">
          <div className="mx-dialog__top">
            <span className="mx-dialog__icon">
              <SignOutIcon />
            </span>
            <button type="button" className="mx-x" aria-label="Close" onClick={onCancel} disabled={busy}>
              <CloseIcon />
            </button>
          </div>
          <h2 id="signout-title">Confirm Sign Out</h2>
          <p className="mx-dialog__text" id="signout-text">
            Are you sure you want to sign out of <b>TRUVIA</b>? Anything you have not saved on this page will be lost.
          </p>
          <Who user={user} avatarUrl={avatarUrl} startedAt={startedAt} />
          <p className="mx-dialog__note">
            <InfoIcon />
            This device's session is revoked on the server; you will need your password to sign in again.
          </p>
        </div>
        <div className="mx-dialog__foot">
          <button type="button" className="a-btn" ref={cancelRef} onClick={onCancel} disabled={busy}>
            Cancel
          </button>
          <button type="button" className="a-btn a-btn--danger" id="confirm-signout" onClick={onConfirm} disabled={busy}>
            {busy ? 'Signing out…' : 'Sign Out'}
          </button>
        </div>
      </div>
    </div>
  );
}
