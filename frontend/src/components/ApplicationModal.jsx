import { useEffect, useState } from 'react';
import {
  STATUS_OPTIONS,
  WORK_MODE_OPTIONS,
  formatStatus,
  formatWorkMode,
  getTodayIsoDate,
} from '../constants/applicationOptions.js';
import { CloseIcon } from './Icons.jsx';

const createEmptyForm = () => ({
  companyName: '',
  jobTitle: '',
  location: '',
  workMode: 'REMOTE',
  status: 'APPLIED',
  appliedDate: getTodayIsoDate(),
  compensation: '',
  jobUrl: '',
  notes: '',
});

const mapApplicationToForm = (app) => ({
  companyName: app.companyName || '',
  jobTitle: app.jobTitle || '',
  location: app.location || '',
  workMode: app.workMode || 'REMOTE',
  status: app.status || 'APPLIED',
  appliedDate: app.appliedDate || getTodayIsoDate(),
  compensation: app.compensation || '',
  jobUrl: app.jobUrl || '',
  notes: app.notes || '',
});

export function ApplicationModal({
  isOpen,
  editingApplication,
  onClose,
  onSave,
  submitting = false,
}) {
  const [form, setForm] = useState(createEmptyForm);
  const [errors, setErrors] = useState({});
  const [apiError, setApiError] = useState('');

  const isEditing = Boolean(editingApplication);

  useEffect(() => {
    if (isOpen) {
      setForm(editingApplication ? mapApplicationToForm(editingApplication) : createEmptyForm());
      setErrors({});
      setApiError('');
    }
  }, [isOpen, editingApplication]);

  useEffect(() => {
    if (!isOpen) return;
    const handleKeyDown = (event) => {
      if (event.key === 'Escape' && !submitting) onClose();
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, submitting, onClose]);

  if (!isOpen) return null;

  const handleChange = (field, value) => {
    setForm((prev) => ({ ...prev, [field]: value }));
    if (errors[field]) {
      setErrors((prev) => ({ ...prev, [field]: '' }));
    }
    if (apiError) {
      setApiError('');
    }
  };

  const validateClient = () => {
    const nextErrors = {};
    if (!form.companyName.trim()) nextErrors.companyName = 'Company name is required.';
    if (!form.jobTitle.trim()) nextErrors.jobTitle = 'Job title is required.';
    if (!form.appliedDate) nextErrors.appliedDate = 'Applied date is required.';
    if (form.jobUrl.trim() && !/^https?:\/\/.+/i.test(form.jobUrl.trim())) {
      nextErrors.jobUrl = 'Job URL must start with http:// or https://';
    }
    return nextErrors;
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    const clientErrors = validateClient();
    if (Object.keys(clientErrors).length > 0) {
      setErrors(clientErrors);
      return;
    }

    setApiError('');
    try {
      await onSave(form, editingApplication?.id ?? null);
    } catch (err) {
      if (err?.fieldErrors && Object.keys(err.fieldErrors).length > 0) {
        setErrors(err.fieldErrors);
      }
      setApiError(err?.message || 'Failed to save application. Please try again.');
    }
  };

  return (
    <div
      className="modal-overlay"
      role="dialog"
      aria-modal="true"
      aria-labelledby="app-modal-title"
      onClick={(event) => {
        if (event.target === event.currentTarget && !submitting) onClose();
      }}
    >
      <div className="modal-panel">
        <div className="modal-header">
          <div>
            <h2 id="app-modal-title" className="modal-title">
              {isEditing ? 'Edit Application' : 'Add New Application'}
            </h2>
            <p className="modal-subtitle">
              {isEditing
                ? 'Update details and save changes to MySQL.'
                : 'Add a job application permanently to your MySQL database.'}
            </p>
          </div>
          <button
            type="button"
            className="icon-btn"
            onClick={onClose}
            disabled={submitting}
            aria-label="Close modal"
          >
            <CloseIcon size={18} />
          </button>
        </div>

        <form onSubmit={handleSubmit} noValidate>
          <div className="modal-body">
            {apiError && (
              <div className="form-error-banner" role="alert">
                {apiError}
              </div>
            )}

            <div className="form-grid">
              <div className="form-field">
                <label className="form-label" htmlFor="companyName">
                  Company Name <span className="required">*</span>
                </label>
                <input
                  id="companyName"
                  type="text"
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
                <label className="form-label" htmlFor="jobTitle">
                  Job Title <span className="required">*</span>
                </label>
                <input
                  id="jobTitle"
                  type="text"
                  maxLength={150}
                  className={`input ${errors.jobTitle ? 'input-error' : ''}`}
                  placeholder="e.g. Full Stack Engineer"
                  value={form.jobTitle}
                  onChange={(e) => handleChange('jobTitle', e.target.value)}
                  disabled={submitting}
                />
                {errors.jobTitle && (
                  <span className="field-error">{errors.jobTitle}</span>
                )}
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="location">
                  Location
                </label>
                <input
                  id="location"
                  type="text"
                  maxLength={150}
                  className={`input ${errors.location ? 'input-error' : ''}`}
                  placeholder="e.g. Bengaluru, India or Remote"
                  value={form.location}
                  onChange={(e) => handleChange('location', e.target.value)}
                  disabled={submitting}
                />
                {errors.location && (
                  <span className="field-error">{errors.location}</span>
                )}
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="workMode">
                  Work Mode <span className="required">*</span>
                </label>
                <select
                  id="workMode"
                  className={`select ${errors.workMode ? 'input-error' : ''}`}
                  value={form.workMode}
                  onChange={(e) => handleChange('workMode', e.target.value)}
                  disabled={submitting}
                >
                  {WORK_MODE_OPTIONS.map((mode) => (
                    <option key={mode} value={mode}>
                      {formatWorkMode(mode)}
                    </option>
                  ))}
                </select>
                {errors.workMode && (
                  <span className="field-error">{errors.workMode}</span>
                )}
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="status">
                  Application Status <span className="required">*</span>
                </label>
                <select
                  id="status"
                  className={`select ${errors.status ? 'input-error' : ''}`}
                  value={form.status}
                  onChange={(e) => handleChange('status', e.target.value)}
                  disabled={submitting}
                >
                  {STATUS_OPTIONS.map((status) => (
                    <option key={status} value={status}>
                      {formatStatus(status)}
                    </option>
                  ))}
                </select>
                {errors.status && (
                  <span className="field-error">{errors.status}</span>
                )}
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="appliedDate">
                  Applied Date <span className="required">*</span>
                </label>
                <input
                  id="appliedDate"
                  type="date"
                  className={`input ${errors.appliedDate ? 'input-error' : ''}`}
                  value={form.appliedDate}
                  onChange={(e) => handleChange('appliedDate', e.target.value)}
                  disabled={submitting}
                />
                {errors.appliedDate && (
                  <span className="field-error">{errors.appliedDate}</span>
                )}
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="compensation">
                  Compensation
                </label>
                <input
                  id="compensation"
                  type="text"
                  maxLength={100}
                  className={`input ${errors.compensation ? 'input-error' : ''}`}
                  placeholder="e.g. ₹18L – ₹24L or $110k"
                  value={form.compensation}
                  onChange={(e) => handleChange('compensation', e.target.value)}
                  disabled={submitting}
                />
                {errors.compensation && (
                  <span className="field-error">{errors.compensation}</span>
                )}
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="jobUrl">
                  Job Posting URL
                </label>
                <input
                  id="jobUrl"
                  type="url"
                  maxLength={500}
                  className={`input ${errors.jobUrl ? 'input-error' : ''}`}
                  placeholder="https://company.com/careers"
                  value={form.jobUrl}
                  onChange={(e) => handleChange('jobUrl', e.target.value)}
                  disabled={submitting}
                />
                {errors.jobUrl && (
                  <span className="field-error">{errors.jobUrl}</span>
                )}
              </div>

              <div className="form-field full">
                <label className="form-label" htmlFor="notes">
                  Notes
                </label>
                <textarea
                  id="notes"
                  maxLength={5000}
                  className={`textarea ${errors.notes ? 'input-error' : ''}`}
                  placeholder="Referral contact, interview details, or follow-up reminder..."
                  value={form.notes}
                  onChange={(e) => handleChange('notes', e.target.value)}
                  disabled={submitting}
                />
                {errors.notes && (
                  <span className="field-error">{errors.notes}</span>
                )}
              </div>
            </div>
          </div>

          <div className="modal-footer">
            <button
              type="button"
              className="btn btn-secondary"
              onClick={onClose}
              disabled={submitting}
            >
              Cancel
            </button>
            <button type="submit" className="btn btn-primary" disabled={submitting}>
              {submitting && <span className="spinner spinner-sm" aria-hidden="true" />}
              {submitting
                ? isEditing
                  ? 'Saving Changes...'
                  : 'Creating...'
                : isEditing
                  ? 'Save Changes'
                  : 'Save Application'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
