import { useEffect, useState } from 'react';
import {
  resetStudentPassword,
  validateStudentResetToken,
} from '../api/authApi.js';
import {
  resetRecruiterPassword,
  validateRecruiterResetToken,
} from '../api/recruiterAuthApi.js';
import { ArrowLeftIcon, BriefcaseIcon } from '../components/Icons.jsx';

export function ResetPasswordPage({
  portal = 'STUDENT',
  token = '',
  onResetSuccess,
  onRequestNewLink,
  onBackToLogin,
  onNotify,
}) {
  const isRecruiter = portal === 'RECRUITER';

  const [validating, setValidating] = useState(true);
  const [tokenValid, setTokenValid] = useState(false);
  const [validationError, setValidationError] = useState('');

  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [errors, setErrors] = useState({});
  const [apiError, setApiError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (!token || !token.trim()) {
      setValidating(false);
      setTokenValid(false);
      setValidationError('This password reset link is missing a valid token.');
      return undefined;
    }

    const controller = new AbortController();
    setValidating(true);
    setValidationError('');

    const validator = isRecruiter ? validateRecruiterResetToken : validateStudentResetToken;
    validator(token, { signal: controller.signal })
      .then((data) => {
        if (controller.signal.aborted) return;
        if (data?.valid) {
          setTokenValid(true);
        } else {
          setTokenValid(false);
          setValidationError(data?.message || 'This password reset link is invalid or has expired.');
        }
      })
      .catch((err) => {
        if (err.name === 'AbortError') return;
        setTokenValid(false);
        setValidationError(
          err?.message || 'This password reset link is invalid or has expired.'
        );
      })
      .finally(() => {
        if (!controller.signal.aborted) {
          setValidating(false);
        }
      });

    return () => controller.abort();
  }, [token, isRecruiter]);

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
    if (!newPassword) {
      nextErrors.newPassword = 'New password is required.';
    } else if (newPassword.length < 8 || newPassword.length > 72) {
      nextErrors.newPassword = 'Password must be between 8 and 72 characters.';
    }

    if (!confirmPassword) {
      nextErrors.confirmPassword = 'Please confirm your new password.';
    } else if (newPassword !== confirmPassword) {
      nextErrors.confirmPassword = 'Passwords do not match.';
    }
    return nextErrors;
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    const validationErrors = validate();
    if (Object.keys(validationErrors).length > 0) {
      setErrors(validationErrors);
      return;
    }

    setSubmitting(true);
    setApiError('');
    try {
      const resetFn = isRecruiter ? resetRecruiterPassword : resetStudentPassword;
      const result = await resetFn({
        token,
        newPassword,
        confirmPassword,
      });
      const message =
        result?.message ||
        'Your password has been reset successfully. Please sign in with your new password.';
      onNotify?.('Password reset successfully', 'success');
      onResetSuccess(message);
    } catch (err) {
      if (err?.fieldErrors) {
        setErrors(err.fieldErrors);
      }
      const message =
        err?.message || 'Unable to reset your password right now. Please try again.';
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
          <h1>Choose a strong new password.</h1>
          <p>
            Once updated, your previous password and reset link are immediately invalidated. Sign
            in with your new password to continue.
          </p>
          <ul className="auth-features">
            <li className="auth-feature-item">
              <span className="auth-feature-dot">✓</span>
              <span>Passwords must be 8–72 characters long</span>
            </li>
            <li className="auth-feature-item">
              <span className="auth-feature-dot">✓</span>
              <span>Hashed securely with BCrypt before storage</span>
            </li>
            <li className="auth-feature-item">
              <span className="auth-feature-dot">✓</span>
              <span>Token is permanently invalidated after one use</span>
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
        <section className="auth-card" aria-labelledby="reset-password-heading">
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
            <h1 id="reset-password-heading" className="auth-card-title">
              Reset Password
            </h1>
            <p className="auth-card-subtitle">
              Create a new password for your {isRecruiter ? 'recruiter' : 'student'} account.
            </p>
          </div>

          {validating ? (
            <div className="loading-state" role="status" aria-live="polite">
              <div className="spinner" />
              <span>Validating your reset link...</span>
            </div>
          ) : !tokenValid ? (
            <div className="auth-status-stack">
              <div className="form-error-banner" role="alert">
                {validationError || 'This password reset link is invalid or has expired.'}
              </div>
              <button
                type="button"
                className="btn btn-primary auth-submit-btn"
                onClick={onRequestNewLink}
              >
                Request a New Reset Link
              </button>
            </div>
          ) : (
            <>
              {apiError && (
                <div className="form-error-banner" role="alert">
                  {apiError}
                </div>
              )}

              <form className="auth-form" onSubmit={handleSubmit} noValidate>
                <div className="form-field">
                  <label className="form-label" htmlFor="reset-new-password">
                    New Password <span className="required">*</span>
                  </label>
                  <input
                    id="reset-new-password"
                    type="password"
                    autoComplete="new-password"
                    className={`input ${errors.newPassword ? 'input-error' : ''}`}
                    placeholder="At least 8 characters"
                    value={newPassword}
                    onChange={(event) => {
                      setNewPassword(event.target.value);
                      clearFieldError('newPassword');
                    }}
                    disabled={submitting}
                  />
                  {errors.newPassword && (
                    <span className="field-error">{errors.newPassword}</span>
                  )}
                </div>

                <div className="form-field">
                  <label className="form-label" htmlFor="reset-confirm-password">
                    Confirm New Password <span className="required">*</span>
                  </label>
                  <input
                    id="reset-confirm-password"
                    type="password"
                    autoComplete="new-password"
                    className={`input ${errors.confirmPassword ? 'input-error' : ''}`}
                    placeholder="Re-enter your new password"
                    value={confirmPassword}
                    onChange={(event) => {
                      setConfirmPassword(event.target.value);
                      clearFieldError('confirmPassword');
                    }}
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
                >
                  {submitting && <span className="spinner spinner-sm" aria-hidden="true" />}
                  {submitting ? 'Updating Password...' : 'Reset Password'}
                </button>
              </form>
            </>
          )}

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
        </section>
      </main>
    </div>
  );
}
