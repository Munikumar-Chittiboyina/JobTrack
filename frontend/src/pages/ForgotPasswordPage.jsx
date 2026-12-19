import { useState } from 'react';
import { requestStudentPasswordReset } from '../api/authApi.js';
import { requestRecruiterPasswordReset } from '../api/recruiterAuthApi.js';
import { ArrowLeftIcon, BriefcaseIcon } from '../components/Icons.jsx';

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export function ForgotPasswordPage({
  portal = 'STUDENT',
  initialEmail = '',
  onBackToLogin,
  onNotify,
}) {
  const isRecruiter = portal === 'RECRUITER';
  const [email, setEmail] = useState(initialEmail);
  const [fieldError, setFieldError] = useState('');
  const [apiError, setApiError] = useState('');
  const [successMessage, setSuccessMessage] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (event) => {
    event.preventDefault();
    const trimmed = email.trim();
    if (!trimmed) {
      setFieldError('Email address is required.');
      return;
    }
    if (!EMAIL_PATTERN.test(trimmed)) {
      setFieldError('Please enter a valid email address.');
      return;
    }

    setSubmitting(true);
    setFieldError('');
    setApiError('');
    try {
      const data = isRecruiter
        ? await requestRecruiterPasswordReset(trimmed)
        : await requestStudentPasswordReset(trimmed);
      const message =
        data?.message ||
        'If an account with that email exists, a password reset link has been sent.';
      setSuccessMessage(message);
      onNotify?.('Password reset request submitted', 'success');
    } catch (err) {
      if (err?.fieldErrors?.email) {
        setFieldError(err.fieldErrors.email);
      }
      const message =
        err?.message || 'Unable to process your request right now. Please try again.';
      setApiError(message);
      onNotify?.(message, 'error');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="auth-page">
      <aside
        className={`auth-brand-panel ${isRecruiter ? 'recruiter-theme' : ''}`}
        aria-hidden="true"
      >
        <div className="auth-brand-header">
          <div className="auth-brand-logo">
            <BriefcaseIcon size={20} />
          </div>
          <span className="auth-brand-name">
            {isRecruiter ? 'JobTrack Recruiter' : 'JobTrack'}
          </span>
        </div>

        <div className="auth-hero">
          <h1>Recover access to your account securely.</h1>
          <p>
            Enter your registered email address and we&apos;ll send a single-use, time-limited
            reset link to set a new password.
          </p>
          <ul className="auth-features">
            <li className="auth-feature-item">
              <span className="auth-feature-dot">✓</span>
              <span>Reset links expire automatically after 15 minutes</span>
            </li>
            <li className="auth-feature-item">
              <span className="auth-feature-dot">✓</span>
              <span>Single-use cryptographically secure tokens</span>
            </li>
            <li className="auth-feature-item">
              <span className="auth-feature-dot">✓</span>
              <span>Existing passwords are never emailed or revealed</span>
            </li>
          </ul>
        </div>

        <div className="auth-brand-footer">
          {isRecruiter
            ? 'JobTrack · Recruiter Hiring Portal'
            : 'JobTrack · Smart Job Application Tracker'}
        </div>
      </aside>

      <main className="auth-form-panel">
        <section className="auth-card" aria-labelledby="forgot-password-heading">
          <div className="auth-mobile-brand">
            <div className="brand-logo">
              <BriefcaseIcon size={18} />
            </div>
            <span className="brand-name">JobTrack</span>
          </div>

          <div className="auth-card-header">
            <span className="auth-portal-badge">
              {isRecruiter ? 'Recruiter Portal' : 'Student Portal'}
            </span>
            <h1 id="forgot-password-heading" className="auth-card-title">
              Forgot Password?
            </h1>
            <p className="auth-card-subtitle">
              Enter your registered {isRecruiter ? 'work ' : ''}email address to receive a password
              reset link.
            </p>
          </div>

          {successMessage && (
            <div className="auth-success-banner" role="status">
              {successMessage}
            </div>
          )}

          {apiError && (
            <div className="form-error-banner" role="alert">
              {apiError}
            </div>
          )}

          <form className="auth-form" onSubmit={handleSubmit} noValidate>
            <div className="form-field">
              <label className="form-label" htmlFor="forgot-email">
                {isRecruiter ? 'Work Email' : 'Email Address'} <span className="required">*</span>
              </label>
              <input
                id="forgot-email"
                type="email"
                autoComplete="email"
                className={`input ${fieldError ? 'input-error' : ''}`}
                placeholder={isRecruiter ? 'name@company.com' : 'you@example.com'}
                value={email}
                onChange={(event) => {
                  setEmail(event.target.value);
                  if (fieldError) setFieldError('');
                  if (apiError) setApiError('');
                }}
                disabled={submitting}
              />
              {fieldError && <span className="field-error">{fieldError}</span>}
            </div>

            <button
              type="submit"
              className="btn btn-primary auth-submit-btn"
              disabled={submitting}
            >
              {submitting && <span className="spinner spinner-sm" aria-hidden="true" />}
              {submitting ? 'Sending Reset Link...' : 'Send Reset Link'}
            </button>
          </form>

          <div className="auth-switch">
            <button
              type="button"
              className="auth-link-btn auth-back-link"
              onClick={onBackToLogin}
              disabled={submitting}
            >
              <ArrowLeftIcon size={15} />
              <span>Back to {isRecruiter ? 'Recruiter ' : 'Student '}Login</span>
            </button>
          </div>

          <p className="auth-note">
            For security, we display the same confirmation whether or not an email is registered.
          </p>
        </section>
      </main>
    </div>
  );
}
