import { useEffect, useRef, useState } from 'react';
import { registerRecruiter } from '../api/recruiterAuthApi.js';
import { BriefcaseIcon } from '../components/Icons.jsx';

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const COLD_START_NOTICE_MS = 4000;

export function RecruiterRegisterPage({
  onRegisterSuccess,
  onSwitchToLogin,
  onSwitchToStudentPortal,
  onNotify,
}) {
  const [form, setForm] = useState({
    fullName: '',
    email: '',
    password: '',
    confirmPassword: '',
    companyName: '',
    designation: '',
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

    if (!form.fullName.trim()) {
      nextErrors.fullName = 'Full name is required.';
    } else if (form.fullName.trim().length > 150) {
      nextErrors.fullName = 'Full name must be at most 150 characters.';
    }

    if (!form.email.trim()) {
      nextErrors.email = 'Work email is required.';
    } else if (!EMAIL_PATTERN.test(form.email.trim())) {
      nextErrors.email = 'Please enter a valid email address.';
    }

    if (!form.companyName.trim()) {
      nextErrors.companyName = 'Company name is required.';
    } else if (form.companyName.trim().length > 150) {
      nextErrors.companyName = 'Company name must be at most 150 characters.';
    }

    if (!form.designation.trim()) {
      nextErrors.designation = 'Designation is required.';
    } else if (form.designation.trim().length > 150) {
      nextErrors.designation = 'Designation must be at most 150 characters.';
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
      const recruiter = await registerRecruiter({
        fullName: form.fullName,
        email: form.email,
        password: form.password,
        companyName: form.companyName,
        designation: form.designation,
      });
      onNotify?.('Recruiter account created! Please sign in to continue.', 'success');
      onRegisterSuccess(recruiter);
    } catch (err) {
      if (err?.fieldErrors) {
        setErrors(err.fieldErrors);
      }
      const message =
        err?.status === 409
          ? err.message || 'A recruiter account with this email already exists.'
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
      <aside className="auth-brand-panel recruiter-theme" aria-hidden="true">
        <div className="auth-brand-header">
          <div className="auth-brand-logo">
            <BriefcaseIcon size={20} />
          </div>
          <span className="auth-brand-name">JobTrack Recruiter</span>
        </div>

        <div className="auth-hero">
          <h1>Create your company hiring account.</h1>
          <p>
            Set up your recruiter profile to get started with JobTrack&apos;s dedicated,
            role-separated Recruiter Portal.
          </p>
          <ul className="auth-features">
            <li className="auth-feature-item">
              <span className="auth-feature-dot">✓</span>
              <span>Separate recruiter table with unique work email enforcement</span>
            </li>
            <li className="auth-feature-item">
              <span className="auth-feature-dot">✓</span>
              <span>Passwords hashed with BCrypt before storage</span>
            </li>
            <li className="auth-feature-item">
              <span className="auth-feature-dot">✓</span>
              <span>Role-isolated JWT sessions separate from Student data</span>
            </li>
          </ul>
        </div>

        <div className="auth-brand-footer">JobTrack · Recruiter Hiring Portal</div>
      </aside>

      <main className="auth-form-panel">
        <section className="auth-card wide" aria-labelledby="recruiter-register-heading">
          <div className="auth-mobile-brand">
            <div className="brand-logo">
              <BriefcaseIcon size={18} />
            </div>
            <span className="brand-name">JobTrack</span>
          </div>

          <div className="auth-card-header">
            <span className="auth-portal-badge">Recruiter Portal</span>
            <h1 id="recruiter-register-heading" className="auth-card-title">
              Recruiter Registration
            </h1>
            <p className="auth-card-subtitle">
              Enter your details and company information to register.
            </p>
          </div>

          {apiError && (
            <div className="form-error-banner" role="alert">
              {apiError}
            </div>
          )}

          <form className="auth-form" onSubmit={handleSubmit} noValidate>
            <div className="auth-form-grid">
              <div className="form-field">
                <label className="form-label" htmlFor="rec-fullName">
                  Full Name <span className="required">*</span>
                </label>
                <input
                  id="rec-fullName"
                  type="text"
                  autoComplete="name"
                  maxLength={150}
                  className={`input ${errors.fullName ? 'input-error' : ''}`}
                  placeholder="e.g. Priya Nair"
                  value={form.fullName}
                  onChange={(e) => handleChange('fullName', e.target.value)}
                  disabled={submitting}
                />
                {errors.fullName && <span className="field-error">{errors.fullName}</span>}
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="rec-email">
                  Work Email <span className="required">*</span>
                </label>
                <input
                  id="rec-email"
                  type="email"
                  inputMode="email"
                  autoComplete="email"
                  autoCapitalize="none"
                  autoCorrect="off"
                  spellCheck={false}
                  maxLength={180}
                  className={`input ${errors.email ? 'input-error' : ''}`}
                  placeholder="name@company.com"
                  value={form.email}
                  onChange={(e) => handleChange('email', e.target.value)}
                  disabled={submitting}
                />
                {errors.email && <span className="field-error">{errors.email}</span>}
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="rec-companyName">
                  Company Name <span className="required">*</span>
                </label>
                <input
                  id="rec-companyName"
                  type="text"
                  autoComplete="organization"
                  maxLength={150}
                  className={`input ${errors.companyName ? 'input-error' : ''}`}
                  placeholder="e.g. Stripe"
                  value={form.companyName}
                  onChange={(e) => handleChange('companyName', e.target.value)}
                  disabled={submitting}
                />
                {errors.companyName && (
                  <span className="field-error">{errors.companyName}</span>
                )}
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="rec-designation">
                  Designation <span className="required">*</span>
                </label>
                <input
                  id="rec-designation"
                  type="text"
                  autoComplete="organization-title"
                  maxLength={150}
                  className={`input ${errors.designation ? 'input-error' : ''}`}
                  placeholder="e.g. Technical Recruiter"
                  value={form.designation}
                  onChange={(e) => handleChange('designation', e.target.value)}
                  disabled={submitting}
                />
                {errors.designation && (
                  <span className="field-error">{errors.designation}</span>
                )}
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="rec-password">
                  Password <span className="required">*</span>
                </label>
                <input
                  id="rec-password"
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
                <label className="form-label" htmlFor="rec-confirmPassword">
                  Confirm Password <span className="required">*</span>
                </label>
                <input
                  id="rec-confirmPassword"
                  type="password"
                  autoComplete="new-password"
                  maxLength={72}
                  className={`input ${errors.confirmPassword ? 'input-error' : ''}`}
                  placeholder="Re-enter password"
                  value={form.confirmPassword}
                  onChange={(e) => handleChange('confirmPassword', e.target.value)}
                  disabled={submitting}
                />
                {errors.confirmPassword && (
                  <span className="field-error">{errors.confirmPassword}</span>
                )}
              </div>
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
                : 'Create Recruiter Account'}
            </button>

            {slowRequest && (
              <p className="auth-note" role="status" aria-live="polite" style={{ marginTop: '0.25rem' }}>
                The server is waking up from idle (free-tier cold start can take 30–60 seconds).
                Please keep waiting.
              </p>
            )}
          </form>

          <div className="auth-switch">
            Already have a recruiter account?
            <button
              type="button"
              className="auth-link-btn"
              onClick={onSwitchToLogin}
              disabled={submitting}
            >
              Sign in
            </button>
          </div>

          <div className="auth-portal-switch">
            Are you a student tracking applications?
            <button
              type="button"
              className="auth-link-btn"
              onClick={onSwitchToStudentPortal}
              disabled={submitting}
            >
              Student Portal
            </button>
          </div>
        </section>
      </main>
    </div>
  );
}
