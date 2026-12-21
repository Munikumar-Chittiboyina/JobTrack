import { useEffect, useRef, useState } from 'react';
import { loginStudent } from '../api/authApi.js';
import { BriefcaseIcon } from '../components/Icons.jsx';

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const COLD_START_NOTICE_MS = 4000;

export function LoginPage({
  initialEmail = '',
  successNotice = '',
  externalError = '',
  onLoginSuccess,
  onSwitchToRegister,
  onForgotPassword,
  onSwitchToRecruiterPortal,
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
      nextErrors.email = 'Email is required.';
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
    // Synchronous guard prevents rapid mobile double-taps before React disables the button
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
      const authData = await loginStudent({ email, password });
      const studentName = authData?.student?.fullName || 'Student';
      onNotify?.(`Welcome back, ${studentName}!`, 'success');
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
      <aside className="auth-brand-panel" aria-hidden="true">
        <div className="auth-brand-header">
          <div className="auth-brand-logo">
            <BriefcaseIcon size={20} />
          </div>
          <span className="auth-brand-name">JobTrack</span>
        </div>

        <div className="auth-hero">
          <h1>Track every opportunity from application to offer.</h1>
          <p>
            Stay organized throughout your job search with live status tracking, interview
            reminders, and clear progress analytics.
          </p>
          <ul className="auth-features">
            <li className="auth-feature-item">
              <span className="auth-feature-dot">✓</span>
              <span>Full CRUD job tracking persisted in MySQL</span>
            </li>
            <li className="auth-feature-item">
              <span className="auth-feature-dot">✓</span>
              <span>Instant search and status filtering via REST API</span>
            </li>
            <li className="auth-feature-item">
              <span className="auth-feature-dot">✓</span>
              <span>Real-time statistics, interviews, and analytics</span>
            </li>
          </ul>
        </div>

        <div className="auth-brand-footer">JobTrack · Smart Job Application Tracker</div>
      </aside>

      <main className="auth-form-panel">
        <section className="auth-card" aria-labelledby="login-heading">
          <div className="auth-mobile-brand">
            <div className="brand-logo">
              <BriefcaseIcon size={18} />
            </div>
            <span className="brand-name">JobTrack</span>
          </div>

          <div className="auth-card-header">
            <h1 id="login-heading" className="auth-card-title">
              Student Login
            </h1>
            <p className="auth-card-subtitle">
              Sign in with your registered email and password to open your dashboard.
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
              <label className="form-label" htmlFor="login-email">
                Email Address <span className="required">*</span>
              </label>
              <input
                id="login-email"
                type="email"
                inputMode="email"
                autoComplete="email"
                autoCapitalize="none"
                autoCorrect="off"
                spellCheck={false}
                className={`input ${errors.email ? 'input-error' : ''}`}
                placeholder="you@example.com"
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
                <label className="form-label" htmlFor="login-password">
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
                id="login-password"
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
              {submitting ? (slowRequest ? 'Waking up server...' : 'Signing in...') : 'Sign In'}
            </button>

            {slowRequest && (
              <p className="auth-note" role="status" aria-live="polite" style={{ marginTop: '0.25rem' }}>
                The server is waking up from idle (free-tier cold start can take 30–60 seconds).
                Please keep waiting — your sign-in request is still running.
              </p>
            )}
          </form>

          <div className="auth-switch">
            Don&apos;t have a student account?
            <button
              type="button"
              className="auth-link-btn"
              onClick={onSwitchToRegister}
              disabled={submitting}
            >
              Create one
            </button>
          </div>

          {onSwitchToRecruiterPortal && (
            <div className="auth-portal-switch">
              Are you hiring?
              <button
                type="button"
                className="auth-link-btn"
                onClick={onSwitchToRecruiterPortal}
                disabled={submitting}
              >
                Go to Recruiter Portal
              </button>
            </div>
          )}

          <p className="auth-note">
            Secured with BCrypt password verification and signed HS256 JWT tokens. Your session
            token is stored in tab-scoped session storage and cleared on sign out.
          </p>
        </section>
      </main>
    </div>
  );
}
