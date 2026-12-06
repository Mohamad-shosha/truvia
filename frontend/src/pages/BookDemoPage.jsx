import { useState } from 'react';
import { Link } from 'react-router-dom';
import ThemeToggle from '../components/ThemeToggle';
import { validateEmail } from '../utils/validation';

const WORK_EMAIL_ERROR = 'Enter a valid work email address.';

const modeIcons = {
  light: '/demo-assets/theme-sun.svg',
  dark: '/demo-assets/theme-moon.svg',
};

const benefits = [
  {
    title: 'One connected view',
    text: 'Bring assets, vulnerabilities and risk into focus.',
  },
  {
    title: 'Clearer priorities',
    text: 'See how your team can turn findings into action.',
  },
  {
    title: 'Compliance with context',
    text: 'Explore evidence and reporting that support your goals.',
  },
];

function CheckIcon() {
  return (
    <span className="demo-benefit__check" aria-hidden="true" />
  );
}

export default function BookDemoPage() {
  const [submissionError, setSubmissionError] = useState('');
  const [emailError, setEmailError] = useState('');
  const [emailTouched, setEmailTouched] = useState(false);

  function getWorkEmailError(value) {
    return value && validateEmail(value) ? WORK_EMAIL_ERROR : '';
  }

  function handleEmailBlur(event) {
    setEmailTouched(true);
    setEmailError(getWorkEmailError(event.currentTarget.value));
  }

  function handleEmailChange(event) {
    if (emailTouched) {
      setEmailError(getWorkEmailError(event.currentTarget.value));
    }
  }

  function handleEmailInvalid(event) {
    if (event.currentTarget.validity.typeMismatch) {
      event.preventDefault();
      setEmailTouched(true);
      setEmailError(WORK_EMAIL_ERROR);
    }
  }

  function handleSubmit(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const workEmail = form.elements.email.value;
    const invalidEmail = getWorkEmailError(workEmail);

    if (invalidEmail) {
      setEmailTouched(true);
      setEmailError(invalidEmail);
      form.elements.email.focus();
      return;
    }

    setSubmissionError('This frontend-only preview cannot send demo requests.');
  }

  return (
    <div className="demo-page">
      <header className="demo-header">
        <Link to="/" aria-label="TRUVIA home">
          <span className="logo demo-logo" aria-hidden="true">
            <span className="demo-logo__mark" />
            <span className="logo__word">TRUVIA</span>
          </span>
        </Link>
        <div className="demo-header__tools">
          <ThemeToggle className="demo-theme-toggle" showModeLabel modeIcons={modeIcons} />
          <Link className="demo-header__back" to="/">
            Back to home
          </Link>
        </div>
      </header>

      <main className="demo-main">
        <section className="demo-introduction" aria-labelledby="demo-title">
          <p className="demo-kicker">PERSONALIZED PRODUCT DEMO</p>
          <h1 id="demo-title" className="demo-title">
            See your risk.
            <span>Plan your next move.</span>
          </h1>
          <p className="demo-lead">
            Discover how TRUVIA connects your security and compliance workflows
            in a demo tailored to your team.
          </p>

          <div className="demo-benefits">
            {benefits.map((benefit) => (
              <article className="demo-benefit" key={benefit.title}>
                <CheckIcon />
                <div>
                  <h2>{benefit.title}</h2>
                  <p>{benefit.text}</p>
                </div>
              </article>
            ))}
          </div>
        </section>

        <form className="demo-form" onSubmit={handleSubmit}>
            <div className="demo-form__heading">
              <h2>Request a Demo</h2>
              <p>Tell us a little about your team.</p>
              <small>* Required fields</small>
            </div>

            <div className="demo-form__fields">
              <label className="demo-field">
                <span>Full Name *</span>
                <input name="fullName" placeholder="e.g. Alex Morgan" required />
              </label>

              <label className="demo-field">
                <span>Work Email *</span>
                <input
                  name="email"
                  type="email"
                  placeholder="alex@company.com"
                  required
                  aria-invalid={emailError ? 'true' : undefined}
                  aria-describedby={emailError ? 'demo-email-error' : 'demo-email-hint'}
                  onBlur={handleEmailBlur}
                  onChange={handleEmailChange}
                  onInvalid={handleEmailInvalid}
                />
                {emailError ? (
                  <small id="demo-email-error" className="demo-field__error" role="alert">
                    <span className="demo-field__error-icon" aria-hidden="true" />
                    {emailError}
                  </small>
                ) : (
                  <small id="demo-email-hint">Use your company email address.</small>
                )}
              </label>

              <div className="demo-field-row">
                <label className="demo-field">
                  <span>Company Name *</span>
                  <input
                    name="company"
                    placeholder="e.g. Acme Inc."
                    required
                  />
                </label>
                <label className="demo-field">
                  <span>Job Title *</span>
                  <input
                    name="jobTitle"
                    placeholder="e.g. Head of Security"
                    required
                  />
                </label>
              </div>

              <label className="demo-field">
                <span>Company Size *</span>
                <select name="companySize" defaultValue="" required>
                  <option value="" disabled>
                    Select number of employees
                  </option>
                  <option>1–50 employees</option>
                  <option>51–200 employees</option>
                  <option>201–500 employees</option>
                  <option>501–1,000 employees</option>
                  <option>1,001–5,000 employees</option>
                  <option>5,001+ employees</option>
                </select>
              </label>

              <label className="demo-field">
                <span>Message (optional)</span>
                <textarea
                  name="message"
                  placeholder="What would you like to explore with TRUVIA?"
                />
              </label>
            </div>

            <div className="demo-form__submit">
              {submissionError && (
                <p className="demo-error" role="alert">
                  {submissionError}
                </p>
              )}
              <button type="submit">
                Request a Demo
              </button>
              <p>
                By submitting, you agree to be contacted by the TRUVIA team
                about your demo.
              </p>
            </div>
        </form>
      </main>

      <footer className="demo-footer">
        <p>© TRUVIA. All rights reserved.</p>
        <p>Cyber risk. Connected.</p>
      </footer>
    </div>
  );
}
