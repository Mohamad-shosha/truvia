import { useCallback, useEffect, useState } from 'react';
import { authService } from '../services/authService';
import { accountService } from '../services/accountService';
import { Toggle } from '../admin/ui';
import { formatRelative } from '../utils/format';
import { validateConfirm, validateNewPassword, validateRequired } from '../utils/validation';
import { CheckCircleIcon, EyeIcon, EyeOffIcon, LaptopIcon, ShieldIcon } from './icons';
import { passwordStrength } from './shared';

function Secret({ id, label, value, onChange, onBlur, error, autoComplete }) {
  const [show, setShow] = useState(false);
  return (
    <div className="st-field">
      <label htmlFor={id}>{label}</label>
      <div className="st-secret">
        <input
          id={id}
          className="a-input"
          type={show ? 'text' : 'password'}
          value={value}
          onChange={onChange}
          onBlur={onBlur}
          autoComplete={autoComplete}
          aria-invalid={!!error}
          aria-describedby={error ? `${id}-error` : undefined}
        />
        <button type="button" onClick={() => setShow((v) => !v)} aria-label={show ? `Hide ${label.toLowerCase()}` : `Show ${label.toLowerCase()}`}>
          {show ? <EyeOffIcon /> : <EyeIcon />}
        </button>
      </div>
      {error && (
        <span className="st-field__err" id={`${id}-error`}>
          {error}
        </span>
      )}
    </div>
  );
}

function ChangePassword({ onChanged }) {
  const [v, setV] = useState({ currentPassword: '', newPassword: '', confirmPassword: '' });
  const [touched, setTouched] = useState({});
  const [busy, setBusy] = useState(false);
  const [msg, setMsg] = useState(null);

  const errors = {
    currentPassword: validateRequired(v.currentPassword, 'Current password'),
    newPassword: validateNewPassword(v.newPassword) || (v.newPassword && v.newPassword === v.currentPassword ? 'Choose a password different from the current one' : ''),
    confirmPassword: validateConfirm(v.newPassword, v.confirmPassword),
  };
  const shown = (f) => (touched[f] ? errors[f] : '');
  const set = (f) => (e) => {
    setV((s) => ({ ...s, [f]: e.target.value }));
    setMsg(null);
  };
  const blur = (f) => () => setTouched((t) => ({ ...t, [f]: true }));
  const strength = passwordStrength(v.newPassword);
  const bars = strength.level === 'strong' ? 3 : strength.level === 'fair' ? 2 : strength.level === 'weak' ? 1 : 0;

  async function submit(e) {
    e.preventDefault();
    setTouched({ currentPassword: true, newPassword: true, confirmPassword: true });
    if (Object.values(errors).some(Boolean)) return;
    setBusy(true);
    setMsg(null);
    try {
      await authService.changePassword({ currentPassword: v.currentPassword, newPassword: v.newPassword });
      setV({ currentPassword: '', newPassword: '', confirmPassword: '' });
      setTouched({});
      setMsg({ ok: true, text: 'Password updated. Your other sessions were signed out.' });
      onChanged?.();
    } catch (err) {
      setMsg({ ok: false, text: err.message || 'The password could not be changed.' });
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="st-card">
      <div className="st-card__head">
        <div>
          <h2>Change Password</h2>
          <p className="st-card__sub">Ensure your account uses a robust, high-entropy password to protect infrastructure credentials.</p>
        </div>
      </div>
      <form className="st-form" onSubmit={submit} noValidate>
        <Secret id="currentPassword" label="Current Password" value={v.currentPassword} onChange={set('currentPassword')} onBlur={blur('currentPassword')} error={shown('currentPassword')} autoComplete="current-password" />
        <div className="st-field">
          <Secret id="newPassword" label="New Password" value={v.newPassword} onChange={set('newPassword')} onBlur={blur('newPassword')} error={shown('newPassword')} autoComplete="new-password" />
          {v.newPassword && (
            <div className="st-strength" aria-live="polite">
              {[1, 2, 3].map((i) => (
                <i key={i} className={i <= bars ? `on ${strength.level}` : ''} />
              ))}
              <span className={strength.level}>{strength.label}</span>
            </div>
          )}
        </div>
        <Secret id="confirmPassword" label="Confirm New Password" value={v.confirmPassword} onChange={set('confirmPassword')} onBlur={blur('confirmPassword')} error={shown('confirmPassword')} autoComplete="new-password" />
        {msg && (
          <p className={`st-inline-msg ${msg.ok ? 'st-inline-msg--ok' : 'st-inline-msg--bad'}`} role={msg.ok ? 'status' : 'alert'} id={msg.ok ? 'change-pass-success' : 'change-pass-error'}>
            {msg.text}
          </p>
        )}
        <button type="submit" className="a-btn" disabled={busy}>
          {busy ? 'Updating…' : 'Update Password'}
        </button>
      </form>
    </div>
  );
}

function Sessions() {
  const [state, setState] = useState({ status: 'loading', list: [], error: '' });
  const [busy, setBusy] = useState(null);

  const load = useCallback(() => {
    accountService
      .getSessions()
      .then((list) => setState({ status: 'ready', list, error: '' }))
      .catch((err) => setState({ status: 'error', list: [], error: err.message || 'Could not load your sessions.' }));
  }, []);
  useEffect(() => load(), [load]);

  async function revoke(id) {
    setBusy(id);
    try {
      await accountService.revokeSession(id);
      load();
    } catch (err) {
      setState((s) => ({ ...s, error: err.message }));
    } finally {
      setBusy(null);
    }
  }

  async function revokeOthers() {
    setBusy('others');
    try {
      await accountService.revokeOtherSessions();
      load();
    } catch (err) {
      setState((s) => ({ ...s, error: err.message }));
    } finally {
      setBusy(null);
    }
  }

  const others = state.list.filter((s) => !s.current).length;
  return (
    <div className="st-card">
      <div className="st-card__head">
        <div>
          <h2>Active Sessions</h2>
          <p className="st-card__sub">Signed-in devices that can refresh their access to TRUVIA.</p>
        </div>
        <button type="button" className="st-linkbtn st-linkbtn--danger" onClick={revokeOthers} disabled={!others || busy === 'others'}>
          Log out other sessions
        </button>
      </div>
      {state.error && (
        <div className="a-alert a-alert--bad" role="alert" style={{ marginBottom: 12 }}>
          {state.error}
        </div>
      )}
      {state.status === 'loading' && <p className="st-help">Loading sessions…</p>}
      <div className="st-rows" aria-label="Active sessions">
        {state.list.map((s) => (
          <div key={s.id} className="st-session">
            <span className="st-session__icon">
              <LaptopIcon />
            </span>
            <div className="st-session__main">
              <strong>
                {s.device || 'Unknown device'}
                {s.current && <span className="st-current">Current Active</span>}
              </strong>
              <span>
                {[s.browser, s.ipAddress && `IP ${s.ipAddress}`, s.current ? `Signed in ${formatRelative(s.startedAt)}` : `Active ${formatRelative(s.lastActiveAt)}`]
                  .filter(Boolean)
                  .join(' • ')}
              </span>
            </div>
            {s.current ? (
              <CheckCircleIcon aria-label="This device" />
            ) : (
              <button type="button" className="st-linkbtn st-linkbtn--danger" onClick={() => revoke(s.id)} disabled={busy === s.id}>
                Log out
              </button>
            )}
          </div>
        ))}
      </div>
    </div>
  );
}

export default function SecurityTab({ onPasswordChanged }) {
  return (
    <>
      <ChangePassword onChanged={onPasswordChanged} />

      <div className="st-card">
        <div className="st-card__head">
          <div>
            <h2>
              Two-Factor Authentication (2FA) <span className="st-recommended">Recommended</span>
            </h2>
            <p className="st-card__sub">Enforce an additional cryptographic verification step when authenticating from new clients.</p>
          </div>
          <Toggle checked={false} onChange={() => {}} label="Two-factor authentication" disabled />
        </div>
        <div className="st-row">
          <span className="st-row__icon st-row__icon--ok">
            <ShieldIcon />
          </span>
          <div className="st-row__main">
            <strong>Authenticator App (FIDO2 / TOTP)</strong>
            <span>Authenticator-app and security-key sign-in are being built and will be switchable here.</span>
          </div>
          <div className="st-row__aside">
            <span className="st-recommended st-soon">Coming soon</span>
          </div>
        </div>
      </div>

      <Sessions />
    </>
  );
}
