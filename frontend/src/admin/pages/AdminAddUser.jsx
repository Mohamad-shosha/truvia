import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { OPERATIONAL_ROLES, createUser, generatePassword } from '../adminApi';
import { AddUserIcon, EyeIcon, EyeOffIcon } from '../icons';
import { Toggle, singular } from '../ui';
import { validateEmail, validateNewPassword } from '../../utils/validation';

export const COUNTRIES = [
  'Egypt', 'Saudi Arabia', 'United Arab Emirates', 'Qatar', 'Kuwait', 'Bahrain', 'Oman', 'Jordan', 'Morocco',
  'United States', 'United Kingdom', 'Canada', 'Germany', 'France', 'Netherlands', 'Spain', 'Italy', 'India',
  'Singapore', 'Australia',
];

const EMPTY = {
  firstName: '',
  lastName: '',
  email: '',
  phone: '',
  role: 'ROLE_SOC_ANALYST',
  country: 'United States',
  password: '',
  requireReset: true,
  hardware2fa: false,
  activate: true,
};

export default function AdminAddUser() {
  const navigate = useNavigate();
  const [v, setV] = useState(() => ({ ...EMPTY, password: generatePassword() }));
  const [show, setShow] = useState(true);
  const [touched, setTouched] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  const set = (k) => (e) => setV((s) => ({ ...s, [k]: e?.target ? (e.target.type === 'checkbox' ? e.target.checked : e.target.value) : e }));
  const errors = {
    firstName: v.firstName.trim() ? '' : 'First name is required',
    lastName: v.lastName.trim() ? '' : 'Last name is required',
    email: validateEmail(v.email),
    password: validateNewPassword(v.password),
  };
  const show_ = (k) => (touched ? errors[k] : '');

  async function submit(e) {
    e.preventDefault();
    setTouched(true);
    setError('');
    if (Object.values(errors).some(Boolean)) return;
    setBusy(true);
    try {
      const created = await createUser({
        fullName: `${v.firstName.trim()} ${v.lastName.trim()}`,
        email: v.email.trim(),
        password: v.password,
        role: v.role,
        phone: v.phone.trim() || null,
        country: v.country,
        requirePasswordReset: v.requireReset,
        enabled: v.activate,
      });
      navigate('/admin/users', { state: { notice: `Account created for ${created.fullName} (${created.email}).` } });
    } catch (err) {
      setError(err.status === 409 ? 'An account with this email address already exists.' : err.message || 'Failed to create the account.');
      setBusy(false);
    }
  }

  return (
    <form className="a-page" onSubmit={submit} noValidate aria-labelledby="add-title">
      <header className="a-head a-head--center">
        <div>
          <h1 id="add-title">Add New User</h1>
          <p>Create a new user account and assign platform access permissions.</p>
        </div>
      </header>

      {error && <div className="a-alert a-alert--bad">{error}</div>}

      <section className="a-card a-card--pad">
        <div className="a-card__head--rule">
          <h2 className="a-card__title">User Information &amp; Role</h2>
          <p className="a-card__sub">Enter personal details and select an operational access profile.</p>
        </div>
        <div className="a-form-grid">
          <div className="a-field">
            <label htmlFor="u-first">First Name</label>
            <input id="u-first" className="a-input" placeholder="e.g. Elena" value={v.firstName} onChange={set('firstName')} maxLength={60} aria-invalid={!!show_('firstName')} />
            {show_('firstName') && <span className="a-field__error">{show_('firstName')}</span>}
          </div>
          <div className="a-field">
            <label htmlFor="u-last">Last Name</label>
            <input id="u-last" className="a-input" placeholder="e.g. Rostova" value={v.lastName} onChange={set('lastName')} maxLength={60} aria-invalid={!!show_('lastName')} />
            {show_('lastName') && <span className="a-field__error">{show_('lastName')}</span>}
          </div>
          <div className="a-field">
            <label htmlFor="u-email">Email Address</label>
            <input id="u-email" type="email" className="a-input" placeholder="elena.rostova@truvia.sec" value={v.email} onChange={set('email')} aria-invalid={!!show_('email')} />
            {show_('email') && <span className="a-field__error">{show_('email')}</span>}
          </div>
          <div className="a-field">
            <label htmlFor="u-phone">Phone Number</label>
            <input id="u-phone" type="tel" className="a-input" placeholder="+1 (555) 019-2834" value={v.phone} onChange={set('phone')} maxLength={40} />
          </div>
          <div className="a-field">
            <label htmlFor="u-role">Platform Role</label>
            <select id="u-role" className="a-select a-select--block" value={v.role} onChange={set('role')}>
              {[...OPERATIONAL_ROLES, 'ROLE_ADMIN'].map((r) => (
                <option key={r} value={r}>
                  {singular(r)}
                </option>
              ))}
            </select>
          </div>
          <div className="a-field">
            <label htmlFor="u-country">Country</label>
            <select id="u-country" className="a-select a-select--block" value={v.country} onChange={set('country')}>
              {COUNTRIES.map((c) => (
                <option key={c}>{c}</option>
              ))}
            </select>
          </div>
        </div>
      </section>

      <section className="a-card a-card--pad">
        <div className="a-card__head--rule">
          <h2 className="a-card__title">Security &amp; Credentials</h2>
          <p className="a-card__sub">Configure authentication requirements and initial account status.</p>
        </div>
        <div className="a-field">
          <label htmlFor="u-password">Temporary Password</label>
          <div className="a-password">
            <div className="a-password__box">
              <input id="u-password" type={show ? 'text' : 'password'} className="a-input" value={v.password} onChange={set('password')} maxLength={64} autoComplete="new-password" aria-invalid={!!show_('password')} />
              <button type="button" className="a-password__eye" aria-label={show ? 'Hide password' : 'Show password'} onClick={() => setShow((s) => !s)}>
                {show ? <EyeOffIcon /> : <EyeIcon />}
              </button>
            </div>
            <button type="button" className="a-btn a-btn--lg" onClick={() => setV((s) => ({ ...s, password: generatePassword() }))}>
              Generate
            </button>
          </div>
          {show_('password') && <span className="a-field__error">{show_('password')}</span>}
        </div>
        <div style={{ display: 'grid', gap: 14, margin: '24px 0' }}>
          <label className="a-checkrow">
            <input type="checkbox" className="a-check a-check--box" checked={v.requireReset} onChange={set('requireReset')} />
            Require password reset on first login
          </label>
          <label className="a-checkrow" title="Hardware security keys can be enrolled once 2FA ships">
            <input type="checkbox" className="a-check a-check--box" checked={v.hardware2fa} onChange={set('hardware2fa')} disabled />
            Enable Hardware 2FA requirement (FIDO2 / YubiKey)
          </label>
        </div>
        <hr className="a-rule" />
        <div className="a-switch-row" style={{ marginTop: 22 }}>
          <div>
            <strong>Activate user account immediately</strong>
            <span>Allow instant sign-in via platform credentials</span>
          </div>
          <Toggle checked={v.activate} onChange={set('activate')} label="Activate user account immediately" />
        </div>
      </section>

      <div className="a-actions" style={{ justifyContent: 'flex-end' }}>
        <button type="button" className="a-btn a-btn--lg" onClick={() => navigate('/admin/users')} disabled={busy}>
          Cancel
        </button>
        <button type="submit" className="a-btn a-btn--primary a-btn--lg" disabled={busy}>
          <AddUserIcon /> {busy ? 'Creating…' : 'Create User'}
        </button>
      </div>
    </form>
  );
}
