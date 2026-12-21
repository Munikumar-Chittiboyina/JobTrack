import { useEffect, useRef, useState } from 'react';
import { registerStudent } from '../api/authApi.js';
import { BriefcaseIcon } from '../components/Icons.jsx';

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const COLD_START_NOTICE_MS = 4000;

export function RegisterPage({ onRegisterSuccess, onSwitchToLogin, onNotify }) {
  const [form, setForm] = useState({
    fullName: '',
    email: '',
    password: '',
    confirmPassword: '',
  });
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

  const handleChange = (field, value) => {
    setForm((prev) => ({ ...prev, [field]: value }));
    if (errors[field]) {
      setErrors((prev) => ({ ...prev, [field]: '' }));
    }
    if (apiError) {
      setApiError('');
    }
  };

  const validate = () => {
    const nextErrors = {};
    const trimmedName = form.fullName.trim();
    const trimmedEmail = form.email.trim();

    if (!trimmedName) {
      nextErrors.fullName = 'Full name is required.';
    } else if (trimmedName.length > 150) {
      nextErrors.fullName = 'Full name must be at most 150 characters.';
    }

    if (!trimmedEmail) {
      nextErrors.email = 'Email is required.';
    } else if (!EMAIL_PATTERN.test(trimmedEmail)) {
      nextErrors.email = 'Please enter a valid email address.';
    }

    if (!form.password) {
      nextErrors.password = 'Password is required.';
    } else if (form.password.length < 8) {
      nextErrors.password = 'Password must be at least 8 characters.';
    } else if (form.password.length > 72) {
      nextErrors.password = 'Password must be at most 72 characters.';
    }

    if (!form.confirmPassword) {
      nextErrors.confirmPassword = 'Please confirm your password.';
    } else if (form.password !== form.confirmPassword) {
      nextErrors.confirmPassword = 'Passwords do not match.';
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
      const student = await registerStudent({
        fullName: form.fullName,
        email: form.email,
        password: form.password,
      });
      onNotify?.('Account created! Please sign in to continue.', 'success');
      onRegisterSuccess(student);
    } catch (err) {
      if (err?.fieldErrors) {
        setErrors(err.fieldErrors);
      }
      const message =
        err?.status === 409
          ? err.message || 'An account with this email already exists.'
          : err?.message || 'Registration failed. Please check your details and try again.';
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
          <h1>Start managing your job search smarter.</h1>
          <p>
            Create your student account to access the JobTrack dashboard and keep every application
            structured in one clean workspace.
          </p>
          <ul className="auth-features">
            <li className="auth-feature-item">
              <span className="auth-feature-dot">✓</span>
              <span>Passwords stored securely as BCrypt hashes</span>
            </li>
            <li className="auth-feature-item">
              <span className="auth-feature-dot">✓</span>
              <span>Duplicate email protection &amp; instant validation</span>
            </li>
            <li className="auth-feature-item">
              <span className="auth-feature-dot">✓</span>
              <span>Clean SaaS dashboard built for desktop and mobile</span>
            </li>
          </ul>
        </div>

        <div className="auth-brand-footer">JobTrack · Smart Job Application Tracker</div>
      </aside>

      <main className="auth-form-panel">
        <section className="auth-card" aria-labelledby="register-heading">
          <div className="auth-mobile-brand">
            <div className="brand-logo">
              <BriefcaseIcon size={18} />
            </div>
            <span className="brand-name">JobTrack</span>
          </div>

          <div className="auth-card-header">
            <h1 id="register-heading" className="auth-card-title">
              Student Registration
            </h1>
            <p className="auth-card-subtitle">
              Create your JobTrack student account to get started.
            </p>
          </div>

          {apiError && (
            <div className="form-error-banner" role="alert">
              {apiError}
            </div>
          )}

          <form className="auth-form" onSubmit={handleSubmit} noValidate>
            <div className="form-field">
              <label className="form-label" htmlFor="reg-fullName">
                Full Name <span className="required">*</span>
              </label>
              <input
                id="reg-fullName"
                type="text"
                autoComplete="name"
                maxLength={150}
                className={`input ${errors.fullName ? 'input-error' : ''}`}
                placeholder="e.g. Aarav Sharma"
                value={form.fullName}
                onChange={(e) => handleChange('fullName', e.target.value)}
                disabled={submitting}
              />
              {errors.fullName && <span className="field-error">{errors.fullName}</span>}
            </div>

            <div className="form-field">
              <label className="form-label" htmlFor="reg-email">
                Email Address <span className="required">*</span>
              </label>
              <input
                id="reg-email"
                type="email"
                inputMode="email"
                autoComplete="email"
                autoCapitalize="none"
                autoCorrect="off"
                spellCheck={false}
                maxLength={180}
                className={`input ${errors.email ? 'input-error' : ''}`}
                placeholder="you@example.com"
                value={form.email}
                onChange={(e) => handleChange('email', e.target.value)}
                disabled={submitting}
              />
              {errors.email && <span className="field-error">{errors.email}</span>}
            </div>

            <div className="form-field">
              <label className="form-label" htmlFor="reg-password">
                Password <span className="required">*</span>
              </label>
              <input
                id="reg-password"
                type="password"
                autoComplete="new-password"
                maxLength={72}
                className={`input ${errors.password ? 'input-error' : ''}`}
                placeholder="Minimum 8 characters"
                value={form.password}
                onChange={(e) => handleChange('password', e.target.value)}
                disabled={submitting}
              />
              {errors.password && <span className="field-error">{errors.password}</span>}
            </div>

            <div className="form-field">
              <label className="form-label" htmlFor="reg-confirmPassword">
                Confirm Password <span className="required">*</span>
              </label>
              <input
                id="reg-confirmPassword"
                type="password"
                autoComplete="new-password"
                maxLength={72}
                className={`input ${errors.confirmPassword ? 'input-error' : ''}`}
                placeholder="Re-enter your password"
                value={form.confirmPassword}
                onChange={(e) => handleChange('confirmPassword', e.target.value)}
                disabled={submitting}
              />
              {errors.confirmPassword && (
                <span className="field-error">{errors.confirmPassword}</span>
              )}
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
                  : 'Creating account...'
                : 'Create Account'}
            </button>

            {slowRequest && (
              <p className="auth-note" role="status" aria-live="polite" style={{ marginTop: '0.25rem' }}>
                The server is waking up from idle (free-tier cold start can take 30–60 seconds).
                Please keep waiting.
              </p>
            )}
          </form>

          <div className="auth-switch">
            Already have an account?
            <button
              type="button"
              className="auth-link-btn"
              onClick={onSwitchToLogin}
              disabled={submitting}
            >
              Sign in
            </button>
          </div>

          <p className="auth-note">
            Your password is stored as a BCrypt hash in MySQL. Sign in afterward to receive a
            signed JWT for private access to your applications.
          </p>
        </section>
      </main>
    </div>
  );
}
