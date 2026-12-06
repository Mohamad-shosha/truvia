import { useState } from 'react';
import { useLocation } from 'react-router-dom';
import AuthLayout from '../../components/AuthLayout';
import TextField from '../../components/TextField';
import Button from '../../components/Button';
import Alert from '../../components/Alert';
import Logo from '../../components/Logo';
import ThemeAsset from '../../components/ThemeAsset';
import { useAuth } from '../../context/AuthContext';
import { hasErrors, validateEmail, validateRequired } from '../../utils/validation';

export default function LoginPage() {
  const { login, sessionExpired } = useAuth();
  const location = useLocation();
  const state = location.state || {};

  const [values, setValues] = useState({ email: '', password: '', rememberMe: false });
  const [touched, setTouched] = useState({});
  const [serverError, setServerError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [showRecovery, setShowRecovery] = useState(false);

  const errors = {
    email: validateEmail(values.email),
    password: validateRequired(values.password, 'Password'),
  };
  const visible = (f) => (touched[f] ? errors[f] : '');

  const set = (field) => (e) => {
    const value = e.target.type === 'checkbox' ? e.target.checked : e.target.value;
    setValues((v) => ({ ...v, [field]: value }));
  };
  const blur = (field) => () => setTouched((t) => ({ ...t, [field]: true }));

  async function onSubmit(e) {
    e.preventDefault();
    if (submitting) return;
    setTouched({ email: true, password: true });
    setServerError('');
    if (hasErrors(errors)) return;

    setSubmitting(true);
    try {
      await login({ email: values.email.trim(), password: values.password, rememberMe: values.rememberMe });
      // PublicOnlyRoute redirects once the session is established.
    } catch (err) {
      setServerError(
        err.status === 401
          ? 'Invalid email or password.'
          : err.status === 400
            ? 'Please check your details and try again.'
            : err.message,
      );
      setSubmitting(false);
    }
  }

  return (
    <AuthLayout>
      <header className="login-card__head">
        <Logo
          size={26}
          markWidth={30}
          markSrc={{ dark: '/login-assets/brand-card.svg', light: '/login-assets/light/brand.svg' }}
          gap={9}
        />
        <h1 className="login-card__title">Welcome back</h1>
        <p className="login-card__sub">Sign in to your TRUVIA employee workspace.</p>
      </header>

      <div className="stack">
        {(state.expired || sessionExpired) && <Alert variant="warning">Your session has expired. Please sign in again.</Alert>}
        {state.loggedOut && !state.serverRevoked && (
          <Alert variant="warning">
            You were signed out on this device, but we could not confirm the server session was revoked.
          </Alert>
        )}
        {state.loggedOut && state.serverRevoked && (
          <Alert variant="success" className="alert--signed-out">
            You have been signed out.
          </Alert>
        )}
        {serverError && <Alert id="login-error">{serverError}</Alert>}
        {showRecovery && (
          <Alert variant="info" id="recovery-info">
            Password recovery is handled by your company administrator. Ask them to reset your password, then sign in and choose a new one.
          </Alert>
        )}
      </div>

      <form onSubmit={onSubmit} noValidate className="login-form" aria-label="Sign in">
        <TextField
          label="Work Email"
          name="email"
          type="email"
          autoComplete="email"
          placeholder="you@truvia.com"
          value={values.email}
          onChange={set('email')}
          onBlur={blur('email')}
          error={visible('email')}
          icon={
            <ThemeAsset
              darkSrc="/login-assets/mail.svg"
              lightSrc="/login-assets/light/mail.svg"
              alt=""
            />
          }
          disabled={submitting}
        />
        <TextField
          label="Password"
          name="password"
          type="password"
          autoComplete="current-password"
          placeholder="Enter your password"
          value={values.password}
          onChange={set('password')}
          onBlur={blur('password')}
          error={visible('password')}
          icon={
            <ThemeAsset
              darkSrc="/login-assets/lock.svg"
              lightSrc="/login-assets/light/lock.svg"
              alt=""
            />
          }
          disabled={submitting}
          revealAsText
        />

        <div className="login-form__row">
          <label className="login-check">
            <input type="checkbox" name="rememberMe" checked={values.rememberMe} onChange={set('rememberMe')} disabled={submitting} />
            <span>Remember Me</span>
          </label>
          <button type="button" className="login-forgot" aria-expanded={showRecovery} aria-controls="recovery-info" onClick={() => setShowRecovery((s) => !s)}>
            Forgot Password?
          </button>
        </div>

        <Button id="login-submit" type="submit" loading={submitting} className="btn btn--primary login-submit">
          {submitting ? 'Signing in…' : 'Sign In'}
        </Button>
      </form>

      <footer className="login-card__foot">For authorized employees only. Never share your password.</footer>
    </AuthLayout>
  );
}
