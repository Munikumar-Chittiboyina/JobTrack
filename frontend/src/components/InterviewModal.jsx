import { useEffect, useState } from 'react';
import { getTodayIsoDate } from '../constants/applicationOptions.js';
import {
  INTERVIEW_MODE_OPTIONS,
  INTERVIEW_ROUND_OPTIONS,
  formatInterviewMode,
  formatInterviewRound,
  toTimeInputValue,
} from '../constants/interviewOptions.js';
import { CloseIcon } from './Icons.jsx';

const createInitialForm = (applicant, editingInterview) => {
  if (editingInterview) {
    return {
      applicationId: String(editingInterview.applicationId || ''),
      jobTitle: editingInterview.jobTitle || '',
      interviewRound: editingInterview.interviewRound || 'TECHNICAL',
      interviewDate: editingInterview.interviewDate || getTodayIsoDate(),
      interviewTime: toTimeInputValue(editingInterview.interviewTime),
      interviewMode: editingInterview.interviewMode || 'ONLINE',
      meetingLink: editingInterview.meetingLink || '',
      location: editingInterview.location || '',
      instructions: editingInterview.instructions || '',
    };
  }
  return {
    applicationId: applicant ? String(applicant.id) : '',
    jobTitle: applicant?.jobTitle || '',
    interviewRound: 'TECHNICAL',
    interviewDate: getTodayIsoDate(),
    interviewTime: '10:00',
    interviewMode: 'ONLINE',
    meetingLink: '',
    location: '',
    instructions: '',
  };
};

export function InterviewModal({
  isOpen,
  applicants = [],
  preselectedApplicant = null,
  editingInterview = null,
  onClose,
  onSave,
  submitting = false,
}) {
  const [form, setForm] = useState(() => createInitialForm(preselectedApplicant, editingInterview));
  const [errors, setErrors] = useState({});
  const [apiError, setApiError] = useState('');

  const isEditing = Boolean(editingInterview);

  useEffect(() => {
    if (isOpen) {
      setForm(createInitialForm(preselectedApplicant, editingInterview));
      setErrors({});
      setApiError('');
    }
  }, [isOpen, preselectedApplicant, editingInterview]);

  useEffect(() => {
    if (!isOpen) return;
    const handleKeyDown = (event) => {
      if (event.key === 'Escape' && !submitting) onClose();
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, submitting, onClose]);

  if (!isOpen) return null;

  const selectedApplicant = editingInterview
    ? {
        studentName: editingInterview.studentName,
        studentEmail: editingInterview.studentEmail,
        jobTitle: editingInterview.jobTitle,
        companyName: editingInterview.companyName,
      }
    : preselectedApplicant ||
      applicants.find((a) => String(a.id) === String(form.applicationId)) ||
      null;

  const handleChange = (field, value) => {
    setForm((prev) => {
      const next = { ...prev, [field]: value };
      if (field === 'applicationId') {
        const match = applicants.find((a) => String(a.id) === String(value));
        next.jobTitle = match?.jobTitle || '';
      }
      return next;
    });
    if (errors[field]) {
      setErrors((prev) => ({ ...prev, [field]: '' }));
    }
    if (apiError) {
      setApiError('');
    }
  };

  const validate = () => {
    const nextErrors = {};
    if (!isEditing && !form.applicationId) {
      nextErrors.applicationId = 'Please select an applicant.';
    }
    if (!form.interviewDate) {
      nextErrors.interviewDate = 'Interview date is required.';
    }
    if (!form.interviewTime) {
      nextErrors.interviewTime = 'Interview time is required.';
    }
    if (form.interviewMode === 'ONLINE') {
      const link = form.meetingLink.trim();
      if (!link) {
        nextErrors.meetingLink = 'Meeting link is required for online interviews.';
      } else if (!/^https?:\/\/.+/i.test(link)) {
        nextErrors.meetingLink = 'Meeting link must start with http:// or https://';
      }
    }
    if (form.interviewMode === 'OFFLINE' && !form.location.trim()) {
      nextErrors.location = 'Interview location is required for offline interviews.';
    }
    return nextErrors;
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    const clientErrors = validate();
    if (Object.keys(clientErrors).length > 0) {
      setErrors(clientErrors);
      return;
    }

    setApiError('');
    try {
      await onSave(form, editingInterview?.id ?? null);
    } catch (err) {
      if (err?.fieldErrors) {
        setErrors(err.fieldErrors);
      }
      setApiError(err?.message || 'Unable to save interview. Please try again.');
    }
  };

  return (
    <div
      className="modal-overlay"
      role="dialog"
      aria-modal="true"
      aria-labelledby="interview-modal-title"
      style={{ zIndex: 75 }}
      onClick={(event) => {
        if (event.target === event.currentTarget && !submitting) onClose();
      }}
    >
      <div className="modal-panel" style={{ maxWidth: 620 }}>
        <div className="modal-header">
          <div>
            <h2 id="interview-modal-title" className="modal-title">
              {isEditing ? 'Edit / Reschedule Interview' : 'Schedule Interview'}
            </h2>
            <p className="modal-subtitle">
              {isEditing
                ? 'Changing date or time automatically marks the interview as Rescheduled.'
                : 'Schedule a round for an applicant who applied to one of your jobs.'}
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
              <div className="form-field full">
                <label className="form-label" htmlFor="int-applicant">
                  Applicant <span className="required">*</span>
                </label>
                {isEditing || preselectedApplicant ? (
                  <input
                    id="int-applicant"
                    className="input"
                    readOnly
                    value={
                      selectedApplicant
                        ? `${selectedApplicant.studentName} (${selectedApplicant.studentEmail})`
                        : ''
                    }
                    style={{ backgroundColor: 'var(--bg-subtle)' }}
                  />
                ) : (
                  <select
                    id="int-applicant"
                    className={`select ${errors.applicationId ? 'input-error' : ''}`}
                    value={form.applicationId}
                    onChange={(e) => handleChange('applicationId', e.target.value)}
                    disabled={submitting}
                  >
                    <option value="">Select an applicant...</option>
                    {applicants.map((applicant) => (
                      <option key={applicant.id} value={String(applicant.id)}>
                        {applicant.studentName} — {applicant.jobTitle} ({applicant.companyName})
                      </option>
                    ))}
                  </select>
                )}
                {errors.applicationId && (
                  <span className="field-error">{errors.applicationId}</span>
                )}
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="int-job-title">
                  Job Title
                </label>
                <input
                  id="int-job-title"
                  className="input"
                  readOnly
                  value={selectedApplicant?.jobTitle || form.jobTitle || ''}
                  placeholder="Auto-filled from applicant"
                  style={{ backgroundColor: 'var(--bg-subtle)' }}
                />
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="int-round">
                  Interview Round <span className="required">*</span>
                </label>
                <select
                  id="int-round"
                  className="select"
                  value={form.interviewRound}
                  onChange={(e) => handleChange('interviewRound', e.target.value)}
                  disabled={submitting}
                >
                  {INTERVIEW_ROUND_OPTIONS.map((round) => (
                    <option key={round} value={round}>
                      {formatInterviewRound(round)}
                    </option>
                  ))}
                </select>
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="int-date">
                  Interview Date <span className="required">*</span>
                </label>
                <input
                  id="int-date"
                  type="date"
                  min={getTodayIsoDate()}
                  className={`input ${errors.interviewDate ? 'input-error' : ''}`}
                  value={form.interviewDate}
                  onChange={(e) => handleChange('interviewDate', e.target.value)}
                  disabled={submitting}
                />
                {errors.interviewDate && (
                  <span className="field-error">{errors.interviewDate}</span>
                )}
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="int-time">
                  Interview Time <span className="required">*</span>
                </label>
                <input
                  id="int-time"
                  type="time"
                  className={`input ${errors.interviewTime ? 'input-error' : ''}`}
                  value={form.interviewTime}
                  onChange={(e) => handleChange('interviewTime', e.target.value)}
                  disabled={submitting}
                />
                {errors.interviewTime && (
                  <span className="field-error">{errors.interviewTime}</span>
                )}
              </div>

              <div className="form-field full">
                <label className="form-label" htmlFor="int-mode">
                  Interview Mode <span className="required">*</span>
                </label>
                <select
                  id="int-mode"
                  className="select"
                  value={form.interviewMode}
                  onChange={(e) => handleChange('interviewMode', e.target.value)}
                  disabled={submitting}
                >
                  {INTERVIEW_MODE_OPTIONS.map((mode) => (
                    <option key={mode} value={mode}>
                      {formatInterviewMode(mode)}
                    </option>
                  ))}
                </select>
              </div>

              {form.interviewMode === 'ONLINE' ? (
                <div className="form-field full">
                  <label className="form-label" htmlFor="int-link">
                    Meeting Link <span className="required">*</span>
                  </label>
                  <input
                    id="int-link"
                    type="url"
                    maxLength={500}
                    className={`input ${errors.meetingLink ? 'input-error' : ''}`}
                    placeholder="https://meet.google.com/..."
                    value={form.meetingLink}
                    onChange={(e) => handleChange('meetingLink', e.target.value)}
                    disabled={submitting}
                  />
                  {errors.meetingLink && (
                    <span className="field-error">{errors.meetingLink}</span>
                  )}
                </div>
              ) : (
                <div className="form-field full">
                  <label className="form-label" htmlFor="int-location">
                    Interview Location <span className="required">*</span>
                  </label>
                  <input
                    id="int-location"
                    type="text"
                    maxLength={255}
                    className={`input ${errors.location ? 'input-error' : ''}`}
                    placeholder="e.g. Stripe Office, 4th Floor, Bengaluru"
                    value={form.location}
                    onChange={(e) => handleChange('location', e.target.value)}
                    disabled={submitting}
                  />
                  {errors.location && <span className="field-error">{errors.location}</span>}
                </div>
              )}

              <div className="form-field full">
                <label className="form-label" htmlFor="int-instructions">
                  Additional Instructions
                </label>
                <textarea
                  id="int-instructions"
                  maxLength={5000}
                  className="textarea"
                  placeholder="Topics to prepare, documents to carry, or interviewer contact..."
                  value={form.instructions}
                  onChange={(e) => handleChange('instructions', e.target.value)}
                  disabled={submitting}
                />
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
                  ? 'Saving...'
                  : 'Scheduling...'
                : isEditing
                  ? 'Save Changes'
                  : 'Schedule Interview'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
