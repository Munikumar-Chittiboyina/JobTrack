import { useEffect, useState } from 'react';
import {
  WORK_MODE_OPTIONS,
  formatWorkMode,
  getTodayIsoDate,
} from '../constants/applicationOptions.js';
import {
  JOB_TYPE_OPTIONS,
  formatJobType,
} from '../constants/jobOptions.js';
import { CloseIcon } from './Icons.jsx';

const createEmptyForm = (defaultCompany = '') => ({
  jobTitle: '',
  companyName: defaultCompany,
  location: '',
  workMode: 'HYBRID',
  jobType: 'FULL_TIME',
  experienceRequired: '',
  salaryRange: '',
  jobDescription: '',
  requiredSkills: '',
  applicationDeadline: '',
});

const mapJobToForm = (job) => ({
  jobTitle: job.jobTitle || '',
  companyName: job.companyName || '',
  location: job.location || '',
  workMode: job.workMode || 'HYBRID',
  jobType: job.jobType || 'FULL_TIME',
  experienceRequired: job.experienceRequired || '',
  salaryRange: job.salaryRange || '',
  jobDescription: job.jobDescription || '',
  requiredSkills: job.requiredSkills || '',
  applicationDeadline: job.applicationDeadline || '',
  status: job.status || 'DRAFT',
});

export function JobPostingModal({
  isOpen,
  editingJob,
  defaultCompanyName = '',
  onClose,
  onSave,
  submitting = false,
}) {
  const [form, setForm] = useState(() => createEmptyForm(defaultCompanyName));
  const [errors, setErrors] = useState({});
  const [apiError, setApiError] = useState('');

  const isEditing = Boolean(editingJob);

  useEffect(() => {
    if (isOpen) {
      setForm(editingJob ? mapJobToForm(editingJob) : createEmptyForm(defaultCompanyName));
      setErrors({});
      setApiError('');
    }
  }, [isOpen, editingJob, defaultCompanyName]);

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
    if (!form.jobTitle.trim()) nextErrors.jobTitle = 'Job title is required.';
    if (!form.companyName.trim()) nextErrors.companyName = 'Company name is required.';
    if (!form.workMode) nextErrors.workMode = 'Work mode is required.';
    if (!form.jobType) nextErrors.jobType = 'Job type is required.';
    if (!form.jobDescription.trim()) nextErrors.jobDescription = 'Job description is required.';
    if (form.applicationDeadline && form.applicationDeadline < getTodayIsoDate()) {
      nextErrors.applicationDeadline = 'Application deadline cannot be in the past.';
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
      await onSave(form, editingJob?.id ?? null);
    } catch (err) {
      if (err?.fieldErrors && Object.keys(err.fieldErrors).length > 0) {
        setErrors(err.fieldErrors);
      }
      setApiError(err?.message || 'Failed to save job posting. Please try again.');
    }
  };

  return (
    <div
      className="modal-overlay"
      role="dialog"
      aria-modal="true"
      aria-labelledby="job-modal-title"
      onClick={(event) => {
        if (event.target === event.currentTarget && !submitting) onClose();
      }}
    >
      <div className="modal-panel" style={{ maxWidth: 680 }}>
        <div className="modal-header">
          <div>
            <h2 id="job-modal-title" className="modal-title">
              {isEditing ? 'Edit Job Posting' : 'Create Job Posting'}
            </h2>
            <p className="modal-subtitle">
              {isEditing
                ? 'Update your job details and save changes to MySQL.'
                : 'New job postings start as Draft so you can review before publishing.'}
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
                <label className="form-label" htmlFor="job-title">
                  Job Title <span className="required">*</span>
                </label>
                <input
                  id="job-title"
                  type="text"
                  maxLength={150}
                  className={`input ${errors.jobTitle ? 'input-error' : ''}`}
                  placeholder="e.g. Backend Software Engineer"
                  value={form.jobTitle}
                  onChange={(e) => handleChange('jobTitle', e.target.value)}
                  disabled={submitting}
                />
                {errors.jobTitle && <span className="field-error">{errors.jobTitle}</span>}
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="job-company">
                  Company Name <span className="required">*</span>
                </label>
                <input
                  id="job-company"
                  type="text"
                  maxLength={150}
                  className={`input ${errors.companyName ? 'input-error' : ''}`}
                  placeholder="e.g. Stripe"
                  value={form.companyName}
                  onChange={(e) => handleChange('companyName', e.target.value)}
                  disabled={submitting}
                />
                {errors.companyName && <span className="field-error">{errors.companyName}</span>}
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="job-location">
                  Location
                </label>
                <input
                  id="job-location"
                  type="text"
                  maxLength={150}
                  className={`input ${errors.location ? 'input-error' : ''}`}
                  placeholder="e.g. Bengaluru, India or Remote"
                  value={form.location}
                  onChange={(e) => handleChange('location', e.target.value)}
                  disabled={submitting}
                />
                {errors.location && <span className="field-error">{errors.location}</span>}
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="job-workMode">
                  Work Mode <span className="required">*</span>
                </label>
                <select
                  id="job-workMode"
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
                {errors.workMode && <span className="field-error">{errors.workMode}</span>}
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="job-type">
                  Job Type <span className="required">*</span>
                </label>
                <select
                  id="job-type"
                  className={`select ${errors.jobType ? 'input-error' : ''}`}
                  value={form.jobType}
                  onChange={(e) => handleChange('jobType', e.target.value)}
                  disabled={submitting}
                >
                  {JOB_TYPE_OPTIONS.map((type) => (
                    <option key={type} value={type}>
                      {formatJobType(type)}
                    </option>
                  ))}
                </select>
                {errors.jobType && <span className="field-error">{errors.jobType}</span>}
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="job-experience">
                  Experience Required
                </label>
                <input
                  id="job-experience"
                  type="text"
                  maxLength={100}
                  className={`input ${errors.experienceRequired ? 'input-error' : ''}`}
                  placeholder="e.g. 0–2 years or Fresher"
                  value={form.experienceRequired}
                  onChange={(e) => handleChange('experienceRequired', e.target.value)}
                  disabled={submitting}
                />
                {errors.experienceRequired && (
                  <span className="field-error">{errors.experienceRequired}</span>
                )}
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="job-salary">
                  Salary Range
                </label>
                <input
                  id="job-salary"
                  type="text"
                  maxLength={100}
                  className={`input ${errors.salaryRange ? 'input-error' : ''}`}
                  placeholder="e.g. ₹12L – ₹18L"
                  value={form.salaryRange}
                  onChange={(e) => handleChange('salaryRange', e.target.value)}
                  disabled={submitting}
                />
                {errors.salaryRange && <span className="field-error">{errors.salaryRange}</span>}
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="job-deadline">
                  Application Deadline
                </label>
                <input
                  id="job-deadline"
                  type="date"
                  min={getTodayIsoDate()}
                  className={`input ${errors.applicationDeadline ? 'input-error' : ''}`}
                  value={form.applicationDeadline}
                  onChange={(e) => handleChange('applicationDeadline', e.target.value)}
                  disabled={submitting}
                />
                {errors.applicationDeadline && (
                  <span className="field-error">{errors.applicationDeadline}</span>
                )}
              </div>

              <div className="form-field full">
                <label className="form-label" htmlFor="job-skills">
                  Required Skills
                </label>
                <input
                  id="job-skills"
                  type="text"
                  maxLength={1000}
                  className={`input ${errors.requiredSkills ? 'input-error' : ''}`}
                  placeholder="e.g. Java 21, Spring Boot, React.js, MySQL"
                  value={form.requiredSkills}
                  onChange={(e) => handleChange('requiredSkills', e.target.value)}
                  disabled={submitting}
                />
                {errors.requiredSkills && (
                  <span className="field-error">{errors.requiredSkills}</span>
                )}
              </div>

              <div className="form-field full">
                <label className="form-label" htmlFor="job-description">
                  Job Description <span className="required">*</span>
                </label>
                <textarea
                  id="job-description"
                  maxLength={10000}
                  rows={5}
                  className={`textarea ${errors.jobDescription ? 'input-error' : ''}`}
                  placeholder="Outline responsibilities, qualifications, and team details..."
                  value={form.jobDescription}
                  onChange={(e) => handleChange('jobDescription', e.target.value)}
                  disabled={submitting}
                />
                {errors.jobDescription && (
                  <span className="field-error">{errors.jobDescription}</span>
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
                  : 'Creating Job...'
                : isEditing
                  ? 'Save Changes'
                  : 'Create Job'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
