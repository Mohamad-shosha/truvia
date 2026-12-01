import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { OPERATIONAL_ROLES, deleteUser, getUserDetail, resetUserPassword, revokeUserSession, updateUser } from '../adminApi';
import { COUNTRIES } from './AdminAddUser';
import {
  ArrowLeftIcon,
  BarsIcon,
  CalendarIcon,
  ChevronDownIcon,
  ClockIcon,
  DeleteUserIcon,
  EyeIcon,
  LaptopIcon,
  PencilIcon,
  StopwatchIcon,
  TrashIcon,
  TrendUpIcon,
  VerifiedIcon,
} from '../icons';
import { Avatar, StatusBadge, ago, formatDelta, formatMinutes, singular } from '../ui';
import { validateEmail, validateNewPassword } from '../../utils/validation';

const GENDERS = ['Male', 'Female', 'Prefer not to say'];

function splitName(full = '') {
  const parts = full.trim().split(/\s+/);
  return { first: parts[0] || '', last: parts.slice(1).join(' ') };
}

function toForm(u) {
  const { first, last } = splitName(u.fullName);
  return {
    firstName: first,
    lastName: last,
    birthday: u.birthday || '',
    email: u.email,
    phone: u.phone || '',
    gender: u.gender || '',
    country: u.country || '',
    role: u.role,
  };
}

function formatBirthday(iso) {
  if (!iso) return '';
  const [y, m, d] = iso.split('-').map(Number);
  return new Intl.DateTimeFormat('en-US', { month: 'long', day: 'numeric', year: 'numeric', timeZone: 'UTC' }).format(new Date(Date.UTC(y, m - 1, d)));
}

/** Text field with the design's pencil: read-only until the pencil is pressed. */
function EditableInfo({ id, label, value, onChange, type = 'text', display }) {
  const [editing, setEditing] = useState(false);
  const ref = useRef(null);
  useEffect(() => {
    if (editing) ref.current?.focus();
  }, [editing]);
  return (
    <div className="a-info">
      <label htmlFor={id}>{label}</label>
      {editing ? (
        <input id={id} ref={ref} type={type} value={value} onChange={(e) => onChange(e.target.value)} onBlur={() => setEditing(false)} />
      ) : (
        <input id={id} value={display ?? value} readOnly placeholder="—" />
      )}
      <button type="button" className="a-info__btn" aria-label={`Edit ${label}`} onClick={() => setEditing(true)}>
        <PencilIcon />
      </button>
    </div>
  );
}

function SelectInfo({ id, label, value, onChange, options }) {
  return (
    <div className="a-info">
      <label htmlFor={id}>{label}</label>
      <select id={id} value={value} onChange={(e) => onChange(e.target.value)}>
        {!value && <option value="">—</option>}
        {options.map(([v, text]) => (
          <option key={v} value={v}>
            {text}
          </option>
        ))}
      </select>
      <span className="a-info__btn" aria-hidden="true" style={{ pointerEvents: 'none' }}>
        <ChevronDownIcon />
      </span>
    </div>
  );
}

function HoursCard({ title, icon, tone, minutes, target, meta, metaStrong, blue }) {
  const pct = target ? Math.min(100, Math.round((minutes / target) * 100)) : 0;
  return (
    <div className="a-hours__card">
      <div className="a-hours__top">
        {title}
        <span className={`a-hours__icon a-hours__icon--${tone}`}>{icon}</span>
      </div>
      <span className="a-hours__value">{formatMinutes(minutes)}</span>
      <span className="a-hours__meta">
        <b className={blue ? 'is-blue' : ''}>{metaStrong}</b> {meta}
      </span>
      <div className="a-hours__bar" role="meter" aria-label={`${title} vs target`} aria-valuemin={0} aria-valuemax={100} aria-valuenow={pct}>
        <span className={blue ? 'is-blue' : ''} style={{ width: `${pct}%` }} />
      </div>
    </div>
  );
}

export function DeleteUserDialog({ user, onCancel, onConfirm, busy }) {
  useEffect(() => {
    const esc = (e) => e.key === 'Escape' && !busy && onCancel();
    window.addEventListener('keydown', esc);
    return () => window.removeEventListener('keydown', esc);
  }, [busy, onCancel]);
  return (
    <div className="a-overlay" role="dialog" aria-modal="true" aria-labelledby="delete-title">
      <div className="a-dialog">
        <h2 id="delete-title">Are you sure you want to delete this user ?</h2>
        <div className="a-dialog__body">
          <div className="a-dialog__meta">
            <strong>User: {user.fullName}</strong>
            <div className="a-dialog__line">
              <span>
                <b>Platform Role:</b> {singular(user.role)}
              </span>
              <StatusBadge enabled={user.enabled} dot label={`Status: ${user.enabled ? 'Active' : 'Inactive'}`} />
            </div>
          </div>
          <div className="a-actions">
            <button type="button" className="a-btn a-btn--lg" onClick={onCancel} disabled={busy}>
              Cancel
            </button>
            <button type="button" className="a-btn a-btn--danger a-btn--lg" style={{ minWidth: 96 }} onClick={onConfirm} disabled={busy}>
              {busy ? 'Deleting…' : 'Delete'}
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}

function ResetPasswordDialog({ user, onClose, onDone }) {
  const [pw, setPw] = useState('');
  const [touched, setTouched] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const err = touched ? validateNewPassword(pw) : '';
  async function submit(e) {
    e.preventDefault();
    setTouched(true);
    if (validateNewPassword(pw)) return;
    setBusy(true);
    try {
      await resetUserPassword(user.id, pw);
      onDone();
    } catch (ex) {
      setError(ex.message || 'Reset failed.');
      setBusy(false);
    }
  }
  return (
    <div className="a-overlay" role="dialog" aria-modal="true" aria-labelledby="reset-title">
      <form className="a-dialog" style={{ width: 'min(520px, 100%)' }} onSubmit={submit} noValidate>
        <h2 id="reset-title">Reset password</h2>
        <p className="a-card__sub">
          Set a new temporary password for {user.fullName}. All of their sessions are signed out and they will be asked to choose their own password.
        </p>
        {error && <div className="a-alert a-alert--bad" style={{ marginTop: 12 }}>{error}</div>}
        <div className="a-field" style={{ marginTop: 16 }}>
          <label htmlFor="reset-pw">New Password</label>
          <input id="reset-pw" type="password" className="a-input" value={pw} onChange={(e) => setPw(e.target.value)} autoComplete="new-password" />
          {err && <span className="a-field__error">{err}</span>}
        </div>
        <div className="a-actions" style={{ justifyContent: 'flex-end', marginTop: 20 }}>
          <button type="button" className="a-btn a-btn--lg" onClick={onClose} disabled={busy}>
            Cancel
          </button>
          <button type="submit" className="a-btn a-btn--primary a-btn--lg" disabled={busy}>
            {busy ? 'Resetting…' : 'Set New Password'}
          </button>
        </div>
      </form>
    </div>
  );
}

export default function AdminUserDetails() {
  const { id } = useParams();
  const navigate = useNavigate();
  const { user: me } = useAuth();
  const [state, setState] = useState({ status: 'loading', data: null, error: '' });
  const [form, setForm] = useState(null);
  const [dialog, setDialog] = useState(null);
  const [busy, setBusy] = useState('');
  const [notice, setNotice] = useState('');
  const [error, setError] = useState('');

  const load = useCallback(async () => {
    try {
      const data = await getUserDetail(id);
      setState({ status: 'ready', data, error: '' });
      setForm(toForm(data.user));
    } catch (err) {
      setState({ status: 'error', data: null, error: err.status === 404 ? 'This user no longer exists.' : err.message || 'Could not load the user.' });
    }
  }, [id]);

  useEffect(() => {
    load();
  }, [load]);

  if (state.status === 'loading') return <div className="a-card a-empty">Loading user…</div>;
  if (state.status === 'error')
    return (
      <section className="a-page">
        <Link to="/admin/users" className="a-back">
          <ArrowLeftIcon /> Back to Users
        </Link>
        <div className="a-alert a-alert--bad">{state.error}</div>
      </section>
    );

  const { user: u, sessions, workHours: wh } = state.data;
  const set = (k) => (val) => setForm((f) => ({ ...f, [k]: val }));
  const isSelf = u.id === me.id;
  const dailyPct = Math.round((wh.dailyMinutes / wh.dailyTargetMinutes) * 100);
  const weekDiff = wh.weeklyMinutes - wh.weeklyAverageMinutes;
  const monthPct = wh.monthlyTargetMinutes ? Math.round((wh.monthlyMinutes / wh.monthlyTargetMinutes) * 100) : 0;
  const newestActive = sessions.reduce((a, s) => (!a || s.lastActiveAt > a.lastActiveAt ? s : a), null);

  async function save() {
    setError('');
    setNotice('');
    const fullName = `${form.firstName.trim()} ${form.lastName.trim()}`.trim();
    if (fullName.length < 2) return setError('First and last name are required.');
    const emailErr = validateEmail(form.email);
    if (emailErr) return setError(emailErr);
    setBusy('save');
    try {
      await updateUser(u.id, {
        fullName,
        email: form.email.trim(),
        phone: form.phone.trim() || null,
        country: form.country || null,
        birthday: form.birthday || null,
        gender: form.gender || null,
        role: form.role,
      });
      setNotice(form.role !== u.role ? 'Changes saved. The new role applies at their next sign-in (they were signed out).' : 'Changes saved.');
      await load();
    } catch (err) {
      setError(err.status === 409 ? 'An account with this email address already exists.' : err.message || 'Could not save changes.');
    } finally {
      setBusy('');
    }
  }

  async function confirmDelete() {
    setBusy('delete');
    try {
      await deleteUser(u.id);
      navigate('/admin/users', { state: { notice: `${u.fullName} was deleted.` } });
    } catch (err) {
      setError(err.message || 'Could not delete the user.');
      setDialog(null);
      setBusy('');
    }
  }

  async function signOutSession(sessionId) {
    setBusy(sessionId);
    try {
      await revokeUserSession(u.id, sessionId);
      setNotice('Session signed out.');
      await load();
    } catch (err) {
      setError(err.message || 'Could not sign out the session.');
    } finally {
      setBusy('');
    }
  }

  return (
    <section className="a-page" aria-labelledby="details-title">
      <div>
        <Link to="/admin/users" className="a-back">
          <ArrowLeftIcon /> Back to Users
        </Link>
        <header className="a-head" style={{ marginTop: 14 }}>
          <div>
            <h1 id="details-title">User Details</h1>
            <p style={{ maxWidth: 'none' }}>Manage enterprise profile verification, cryptographic permissions, and SOC telemetry.</p>
          </div>
        </header>
      </div>

      {notice && (
        <div className="a-alert" role="status">
          {notice}
        </div>
      )}
      {error && <div className="a-alert a-alert--bad">{error}</div>}

      <section className="a-card a-card--pad" aria-labelledby="hours-title">
        <div className="a-card__head--rule">
          <h2 id="hours-title" className="a-card__title">
            Working Hours &amp; Activity
          </h2>
          <p className="a-card__sub">Logged operational telemetry and SOC platform engagement.</p>
        </div>
        <div className="a-hours">
          <HoursCard
            title="Daily Work Hours"
            tone="ok"
            icon={<StopwatchIcon />}
            minutes={wh.dailyMinutes}
            target={wh.dailyTargetMinutes}
            metaStrong={
              <>
                <TrendUpIcon width={12} height={12} />
                {dailyPct}%
              </>
            }
            meta={`Logged today • ${dailyPct >= 100 ? 'target met' : dailyPct >= 75 ? 'on-target' : 'below target'}`}
          />
          <HoursCard
            title="Weekly Work Hours"
            tone="blue"
            blue
            icon={<CalendarIcon />}
            minutes={wh.weeklyMinutes}
            target={wh.weeklyTargetMinutes}
            metaStrong={formatDelta(weekDiff)}
            meta="Mon - Fri pace • vs avg"
          />
          <HoursCard
            title="Monthly Work Hours"
            tone="orange"
            icon={<BarsIcon />}
            minutes={wh.monthlyMinutes}
            target={wh.monthlyTargetMinutes}
            metaStrong={`${monthPct}%`}
            meta={`Current cycle • ${wh.daysLoggedThisMonth} days logged`}
          />
        </div>
      </section>

      <section className="a-card a-profile" aria-label="Profile">
        <Avatar size="xl" />
        <div className="a-profile__main">
          <span className="a-profile__name">
            {u.fullName}
            {!u.usingInitialPassword && u.lastLoginAt && (
              <span className="a-status" title="Has signed in and chosen their own password">
                <VerifiedIcon width={13} height={13} /> Verified Enterprise User
              </span>
            )}
          </span>
          <span className="a-profile__role">{singular(u.role)}</span>
          <div className="a-profile__chips">
            <StatusBadge enabled={u.enabled} dot label={`Status: ${u.enabled ? 'Active' : 'Inactive'}`} />
            <span className="a-status a-status--plain">
              <ClockIcon width={13} height={13} /> Last Login: {ago(u.lastLoginAt)}
            </span>
          </div>
        </div>
        <button type="button" className="a-btn a-btn--danger a-btn--lg" disabled title="No profile photo uploaded">
          <TrashIcon /> Remove Photo
        </button>
      </section>

      <section className="a-card a-card--pad" aria-labelledby="personal-title" style={{ padding: '30px 28px' }}>
        <h2 id="personal-title" className="a-card__title">
          Personal Information
        </h2>
        <p className="a-card__sub">Manage legal identity, contact credentials, and TRUVIA role assignment.</p>
        <div className="a-info-grid">
          <EditableInfo id="d-first" label="First Name" value={form.firstName} onChange={set('firstName')} />
          <EditableInfo id="d-last" label="Last Name" value={form.lastName} onChange={set('lastName')} />
          <EditableInfo id="d-birthday" label="Birthday" type="date" value={form.birthday} display={formatBirthday(form.birthday)} onChange={set('birthday')} />
          <EditableInfo id="d-email" label="Email Address" type="email" value={form.email} onChange={set('email')} />
          <EditableInfo id="d-phone" label="Phone Number" type="tel" value={form.phone} onChange={set('phone')} />
          <SelectInfo id="d-gender" label="Gender" value={form.gender} onChange={set('gender')} options={GENDERS.map((g) => [g, g])} />
          <SelectInfo id="d-country" label="Country" value={form.country} onChange={set('country')} options={[...new Set([...COUNTRIES, form.country].filter(Boolean))].map((c) => [c, c])} />
          <SelectInfo
            id="d-role"
            label="Platform Role"
            value={form.role}
            onChange={set('role')}
            options={[...OPERATIONAL_ROLES, 'ROLE_ADMIN'].map((r) => [r, singular(r)])}
          />
        </div>
      </section>

      <section className="a-card a-card--pad" aria-labelledby="sec-title">
        <h2 id="sec-title" className="a-card__title">
          Security &amp; Auth
        </h2>
        <p className="a-card__sub">Cryptographic keys and access state.</p>
        <div className="a-sec-box">
          <div className="a-field">
            <label htmlFor="d-password">Current Password</label>
            <div className="a-password">
              <div className="a-password__box">
                <input id="d-password" className="a-input" value="••••••••••••" readOnly aria-describedby="pw-note" />
                <span className="a-password__eye" title="Passwords are stored hashed and can never be revealed" aria-hidden="true">
                  <EyeIcon />
                </span>
              </div>
              <button type="button" className="a-btn" onClick={() => setDialog('reset')}>
                Reset
              </button>
            </div>
            <span id="pw-note" className="sr-only">
              Passwords are stored hashed and cannot be revealed. Use Reset to set a new temporary password.
            </span>
          </div>
        </div>
        <div className="a-sec-box">
          <div className="a-card__head">
            <strong style={{ fontSize: 13 }}>Hardware 2FA / Passkey</strong>
            <span className="a-status a-status--plain a-status--dot">Not set up</span>
          </div>
          <p style={{ margin: '12px 0 0', fontSize: 13 }}>No hardware key registered</p>
          <span className="a-card__sub" style={{ display: 'block' }}>
            {u.usingInitialPassword ? 'Still using the administrator-set password' : 'Password chosen by the user'} • FIDO2 enrollment arrives in a later phase
          </span>
        </div>
      </section>

      <section className="a-card a-card--pad" aria-labelledby="sessions-title">
        <h2 id="sessions-title" className="a-card__title">
          Active Sessions
        </h2>
        <p className="a-card__sub">Signed-in hardware environments with token delegations.</p>
        {sessions.length === 0 && <p className="a-card__sub" style={{ marginTop: 16 }}>No active sessions.</p>}
        {sessions.map((s) => (
          <div key={s.id} className="a-session">
            <span className="a-session__icon">
              <LaptopIcon />
            </span>
            <div>
              <strong>
                {s.device}
                {newestActive?.id === s.id && Date.now() - new Date(s.lastActiveAt).getTime() < 15 * 60000 && <span className="a-mini-pill">Current Active</span>}
              </strong>
              <span>
                {s.ipAddress ? `IP ${s.ipAddress} • ` : ''}
                {s.browser} • Active {ago(s.lastActiveAt).toLowerCase()}
              </span>
            </div>
            <button type="button" className="a-link a-link--danger" onClick={() => signOutSession(s.id)} disabled={busy === s.id}>
              Log out
            </button>
          </div>
        ))}
      </section>

      <div className="a-card a-footer-bar">
        <button type="button" className="a-btn a-btn--danger a-btn--lg" style={{ minWidth: 150 }} onClick={() => setDialog('delete')} disabled={isSelf} title={isSelf ? 'You cannot delete your own account' : undefined}>
          <DeleteUserIcon /> Delete User
        </button>
        <span className="a-spacer" />
        <button type="button" className="a-btn a-btn--lg" onClick={() => setForm(toForm(u))} disabled={busy === 'save'}>
          Cancel
        </button>
        <button type="button" className="a-btn a-btn--primary a-btn--lg" style={{ minWidth: 150 }} onClick={save} disabled={busy === 'save'}>
          {busy === 'save' ? 'Saving…' : 'Save Changes'}
        </button>
      </div>

      {dialog === 'delete' && <DeleteUserDialog user={u} busy={busy === 'delete'} onCancel={() => setDialog(null)} onConfirm={confirmDelete} />}
      {dialog === 'reset' && (
        <ResetPasswordDialog
          user={u}
          onClose={() => setDialog(null)}
          onDone={() => {
            setDialog(null);
            setNotice(`Password reset for ${u.fullName}. Their sessions were signed out.`);
            load();
          }}
        />
      )}
    </section>
  );
}
