import { useEffect, useRef, useState } from 'react';
import { loginRecruiter } from '../api/recruiterAuthApi.js';
import { BriefcaseIcon } from '../components/Icons.jsx';

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const COLD_START_NOTICE_MS = 4000;

export function RecruiterLoginPage({
  initialEmail = '',
  successNotice = '',
  externalError = '',
  onLoginSuccess,
  onSwitchToRegister,
  onForgotPassword,
  onSwitchToStudentPortal,
  onNotify,
}) {
  const [email, setEmail] = useState(initialEmail);
  const [password, setPassword] = useState('');
  const [errors, setErrors] = useState({});
  const [apiError, setApiError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [slowRequest, setSlowRequest] = useState(false);
  const inFlightRef = useRef(false);
  const slowTimerRef = useRef(null);

  useEffect(() => {
    return () => {
      if (slowTimerRef.current) {
        clearTimeout(slowTimerRef.current);
      }
    };
  }, []);

  useEffect(() => {
    if (initialEmail) {
      setEmail(initialEmail);
    }
  }, [initialEmail]);

  useEffect(() => {
    if (externalError) {
      setApiError(externalError);
    }
  }, [externalError]);

  const clearFieldError = (field) => {
    if (errors[field]) {
      setErrors((prev) => ({ ...prev, [field]: '' }));
    }
    if (apiError) {
      setApiError('');
    }
  };

  const validate = () => {
    const nextErrors = {};
    const trimmedEmail = email.trim();

    if (!trimmedEmail) {
      nextErrors.email = 'Work email is required.';
    } else if (!EMAIL_PATTERN.test(trimmedEmail)) {
      nextErrors.email = 'Please enter a valid email address.';
    }

    if (!password) {
      nextErrors.password = 'Password is required.';
    }

    return nextErrors;
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    if (inFlightRef.current) {
      return;
    }
    const validationErrors = validate();
    if (Object.keys(validationErrors).length > 0) {
      setErrors(validationErrors);
      return;
    }

    inFlightRef.current = true;
    setSubmitting(true);
    setSlowRequest(false);
    setApiError('');
    slowTimerRef.current = setTimeout(() => {
      setSlowRequest(true);
    }, COLD_START_NOTICE_MS);

    try {
      const authData = await loginRecruiter({ email, password });
      const recruiterName = authData?.recruiter?.fullName || 'Recruiter';
      onNotify?.(`Welcome back, ${recruiterName}!`, 'success');
      onLoginSuccess(authData);
    } catch (err) {
      if (err?.fieldErrors) {
        setErrors(err.fieldErrors);
      }
      const message =
        err?.status === 401
          ? err.message || 'Invalid email or password.'
          : err?.message || 'Unable to sign in right now. Please try again.';
      setApiError(message);
      onNotify?.(message, 'error');
    } finally {
      if (slowTimerRef.current) {
        clearTimeout(slowTimerRef.current);
        slowTimerRef.current = null;
      }
      inFlightRef.current = false;
      setSlowRequest(false);
      setSubmitting(false);
    }
  };

  return (
    <div className="auth-page">
      <aside className="auth-brand-panel recruiter-theme" aria-hidden="true">
        <div className="auth-brand-header">
          <div className="auth-brand-logo">
            <BriefcaseIcon size={20} />
          </div>
          <span className="auth-brand-name">JobTrack Recruiter</span>
        </div>

        <div className="auth-hero">
          <h1>Hire top talent faster with a structured workspace.</h1>
          <p>
            Manage your company hiring identity securely with role-separated JWT authentication
            built on Spring Boot and MySQL.
          </p>
          <ul className="auth-features">
            <li className="auth-feature-item">
              <span className="auth-feature-dot">✓</span>
              <span>Separate Recruiter role &amp; JWT access isolation</span>
            </li>
            <li className="auth-feature-item">
              <span className="auth-feature-dot">✓</span>
              <span>Verified company profile &amp; designation details</span>
            </li>
            <li className="auth-feature-item">
              <span className="auth-feature-dot">✓</span>
              <span>Ready for job postings and candidate pipeline modules</span>
            </li>
          </ul>
        </div>

        <div className="auth-brand-footer">JobTrack · Recruiter Hiring Portal</div>
      </aside>

      <main className="auth-form-panel">
        <section className="auth-card" aria-labelledby="recruiter-login-heading">
          <div className="auth-mobile-brand">
            <div className="brand-logo">
              <BriefcaseIcon size={18} />
            </div>
            <span className="brand-name">JobTrack</span>
          </div>

          <div className="auth-card-header">
            <span className="auth-portal-badge">Recruiter Portal</span>
            <h1 id="recruiter-login-heading" className="auth-card-title">
              Recruiter Login
            </h1>
            <p className="auth-card-subtitle">
              Sign in with your recruiter account to open the Recruiter Dashboard.
            </p>
          </div>

          {successNotice && (
            <div className="auth-success-banner" role="status">
              {successNotice}
            </div>
          )}

          {apiError && (
            <div className="form-error-banner" role="alert">
              {apiError}
            </div>
          )}

          <form className="auth-form" onSubmit={handleSubmit} noValidate>
            <div className="form-field">
              <label className="form-label" htmlFor="recruiter-login-email">
                Work Email <span className="required">*</span>
              </label>
              <input
                id="recruiter-login-email"
                type="email"
                inputMode="email"
                autoComplete="email"
                autoCapitalize="none"
                autoCorrect="off"
                spellCheck={false}
                className={`input ${errors.email ? 'input-error' : ''}`}
                placeholder="name@company.com"
                value={email}
                onChange={(e) => {
                  setEmail(e.target.value);
                  clearFieldError('email');
                }}
                disabled={submitting}
              />
              {errors.email && <span className="field-error">{errors.email}</span>}
            </div>

            <div className="form-field">
              <div className="form-label-row">
                <label className="form-label" htmlFor="recruiter-login-password">
                  Password <span className="required">*</span>
                </label>
                {onForgotPassword && (
                  <button
                    type="button"
                    className="auth-link-btn auth-forgot-link"
                    onClick={() => onForgotPassword(email.trim())}
                    disabled={submitting}
                  >
                    Forgot Password?
                  </button>
                )}
              </div>
              <input
                id="recruiter-login-password"
                type="password"
                autoComplete="current-password"
                className={`input ${errors.password ? 'input-error' : ''}`}
                placeholder="Enter your password"
                value={password}
                onChange={(e) => {
                  setPassword(e.target.value);
                  clearFieldError('password');
                }}
                disabled={submitting}
              />
              {errors.password && <span className="field-error">{errors.password}</span>}
            </div>

            <button
              type="submit"
              className="btn btn-primary auth-submit-btn"
              disabled={submitting}
              aria-busy={submitting}
            >
              {submitting && <span className="spinner spinner-sm" aria-hidden="true" />}
              {submitting
                ? slowRequest
                  ? 'Waking up server...'
                  : 'Signing in...'
                : 'Sign In as Recruiter'}
            </button>

            {slowRequest && (
              <p className="auth-note" role="status" aria-live="polite" style={{ marginTop: '0.25rem' }}>
                The server is waking up from idle (free-tier cold start can take 30–60 seconds).
                Please keep waiting — your sign-in request is still running.
              </p>
            )}
          </form>

          <div className="auth-switch">
            New recruiter on JobTrack?
            <button
              type="button"
              className="auth-link-btn"
              onClick={onSwitchToRegister}
              disabled={submitting}
            >
              Create recruiter account
            </button>
          </div>

          <div className="auth-portal-switch">
            Looking for your job applications?
            <button
              type="button"
              className="auth-link-btn"
              onClick={onSwitchToStudentPortal}
              disabled={submitting}
            >
              Student Portal
            </button>
          </div>

          <p className="auth-note">
            Secured with BCrypt password verification and role-scoped HS256 JWT tokens stored in
            tab-scoped session storage.
          </p>
        </section>
      </main>
    </div>
  );
}
