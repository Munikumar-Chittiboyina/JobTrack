import { useEffect, useState } from 'react';
import {
  downloadPdfBlob,
  fetchApplicantResumeBlob,
} from '../api/resumeApi.js';
import {
  RECRUITER_APPLICANT_STATUS_OPTIONS,
  formatDate,
  formatDateTime,
  formatStatus,
  formatWorkMode,
  getStatusClass,
} from '../constants/applicationOptions.js';
import { CloseIcon } from './Icons.jsx';
import { ResumePreviewModal } from './ResumePreviewModal.jsx';

export function ApplicantDetailModal({
  applicant,
  loading = false,
  error = '',
  busy = false,
  onClose,
  onUpdateStatus,
  onScheduleInterview,
}) {
  const [resumeBusy, setResumeBusy] = useState(false);
  const [resumeError, setResumeError] = useState('');
  const [previewBlob, setPreviewBlob] = useState(null);

  useEffect(() => {
    setResumeError('');
    setPreviewBlob(null);
  }, [applicant?.id]);

  useEffect(() => {
    if (!applicant && !loading && !error) return;
    const handleKeyDown = (event) => {
      if (event.key === 'Escape' && !busy && !resumeBusy && !previewBlob) onClose();
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [applicant, loading, error, busy, resumeBusy, previewBlob, onClose]);

  const handleViewResume = async () => {
    if (!applicant) return;
    setResumeBusy(true);
    setResumeError('');
    try {
      const blob = await fetchApplicantResumeBlob(applicant.id, { download: false });
      setPreviewBlob(blob);
    } catch (err) {
      if (err?.status !== 401) {
        setResumeError(err?.message || 'Unable to view applicant resume.');
      }
    } finally {
      setResumeBusy(false);
    }
  };

  const handleDownloadResume = async () => {
    if (!applicant) return;
    setResumeBusy(true);
    setResumeError('');
    try {
      const blob = await fetchApplicantResumeBlob(applicant.id, { download: true });
      downloadPdfBlob(blob, applicant.resumeFileName || 'resume.pdf');
    } catch (err) {
      if (err?.status !== 401) {
        setResumeError(err?.message || 'Unable to download applicant resume.');
      }
    } finally {
      setResumeBusy(false);
    }
  };

  if (!applicant && !loading && !error) return null;

  const initials = (applicant?.studentName || 'ST')
    .split(' ')
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0].toUpperCase())
    .join('');

  return (
    <div
      className="modal-overlay"
      role="dialog"
      aria-modal="true"
      aria-labelledby="applicant-detail-title"
      onClick={(event) => {
        if (event.target === event.currentTarget && !busy) onClose();
      }}
    >
      <div className="modal-panel" style={{ maxWidth: 620 }}>
        <div className="modal-header">
          <div className="company-cell">
            <div className="company-avatar" style={{ width: 44, height: 44 }}>
              {initials}
            </div>
            <div>
              <h2 id="applicant-detail-title" className="modal-title">
                {loading ? 'Loading Applicant...' : applicant?.studentName || 'Applicant'}
              </h2>
              <p className="modal-subtitle">{applicant?.studentEmail || ''}</p>
            </div>
          </div>
          <button
            type="button"
            className="icon-btn"
            onClick={onClose}
            disabled={busy}
            aria-label="Close applicant details"
          >
            <CloseIcon size={18} />
          </button>
        </div>

        <div className="modal-body">
          {loading ? (
            <div className="loading-state">
              <div className="spinner" />
              <span>Fetching applicant details...</span>
            </div>
          ) : error ? (
            <div className="form-error-banner" role="alert">
              {error}
            </div>
          ) : (
            <div className="detail-list">
              <div>
                <div className="detail-item-label">Current Status</div>
                <div className="detail-item-value">
                  <span className={`badge ${getStatusClass(applicant.status)}`}>
                    {formatStatus(applicant.status)}
                  </span>
                </div>
              </div>

              <div>
                <div className="detail-item-label">Applied Date</div>
                <div className="detail-item-value">{formatDate(applicant.appliedDate)}</div>
              </div>

              <div>
                <div className="detail-item-label">Job Title</div>
                <div className="detail-item-value">{applicant.jobTitle}</div>
              </div>

              <div>
                <div className="detail-item-label">Company</div>
                <div className="detail-item-value">{applicant.companyName}</div>
              </div>

              <div>
                <div className="detail-item-label">Location &amp; Mode</div>
                <div className="detail-item-value">
                  {applicant.location || 'Not specified'} · {formatWorkMode(applicant.workMode)}
                </div>
              </div>

              <div style={{ gridColumn: '1 / -1' }}>
                <div className="detail-item-label" style={{ marginBottom: '0.35rem' }}>
                  Resume
                </div>
                {resumeError && (
                  <div className="form-error-banner" role="alert" style={{ marginBottom: '0.5rem' }}>
                    {resumeError}
                  </div>
                )}
                {applicant.resumeUrl ? (
                  <div style={{ display: 'flex', alignItems: 'center', gap: '0.6rem', flexWrap: 'wrap' }}>
                    <span className="detail-item-value">
                      {applicant.resumeFileName || 'resume.pdf'}
                    </span>
                    <button
                      type="button"
                      className="btn btn-secondary btn-sm"
                      disabled={resumeBusy}
                      onClick={handleViewResume}
                    >
                      {resumeBusy ? 'Loading...' : 'View Resume'}
                    </button>
                    <button
                      type="button"
                      className="btn btn-primary btn-sm"
                      disabled={resumeBusy}
                      onClick={handleDownloadResume}
                    >
                      Download Resume
                    </button>
                  </div>
                ) : (
                  <div className="detail-item-value">
                    <span style={{ color: 'var(--text-muted)', fontWeight: 400 }}>
                      Not uploaded yet
                    </span>
                  </div>
                )}
              </div>

              <div>
                <div className="detail-item-label">Submitted</div>
                <div className="detail-item-value">{formatDateTime(applicant.createdAt)}</div>
              </div>

              <div>
                <div className="detail-item-label">Last Updated</div>
                <div className="detail-item-value">{formatDateTime(applicant.updatedAt)}</div>
              </div>

              <div className="detail-notes">
                <div className="detail-item-label" style={{ marginBottom: '0.35rem' }}>
                  Application Notes
                </div>
                {applicant.notes || 'No notes provided.'}
              </div>

              <div style={{ gridColumn: '1 / -1' }}>
                <div className="detail-item-label" style={{ marginBottom: '0.45rem' }}>
                  Update Application Status
                </div>
                <div style={{ display: 'flex', flexWrap: 'wrap', gap: '0.5rem', alignItems: 'center' }}>
                  <select
                    className="select"
                    style={{ width: 'auto', minWidth: 160 }}
                    value={applicant.status}
                    disabled={busy}
                    onChange={(event) => onUpdateStatus(applicant, event.target.value)}
                    aria-label="Update applicant status"
                  >
                    {RECRUITER_APPLICANT_STATUS_OPTIONS.map((status) => (
                      <option key={status} value={status}>
                        {formatStatus(status)}
                      </option>
                    ))}
                  </select>

                  {applicant.status !== 'SHORTLISTED' && (
                    <button
                      type="button"
                      className="btn btn-secondary btn-sm"
                      disabled={busy}
                      onClick={() => onUpdateStatus(applicant, 'SHORTLISTED')}
                    >
                      Shortlist
                    </button>
                  )}

                  {applicant.status !== 'INTERVIEW' && (
                    <button
                      type="button"
                      className="btn btn-secondary btn-sm"
                      disabled={busy}
                      onClick={() => onUpdateStatus(applicant, 'INTERVIEW')}
                    >
                      Move to Interview
                    </button>
                  )}

                  {applicant.status !== 'SELECTED' && (
                    <button
                      type="button"
                      className="btn btn-primary btn-sm"
                      disabled={busy}
                      onClick={() => onUpdateStatus(applicant, 'SELECTED')}
                    >
                      Select Candidate
                    </button>
                  )}

                  {applicant.status !== 'REJECTED' && (
                    <button
                      type="button"
                      className="btn btn-danger-ghost btn-sm"
                      disabled={busy}
                      onClick={() => onUpdateStatus(applicant, 'REJECTED')}
                    >
                      Reject
                    </button>
                  )}
                </div>
              </div>
            </div>
          )}
        </div>

        <div className="modal-footer" style={{ flexWrap: 'wrap' }}>
          {applicant && !loading && !error && onScheduleInterview && (
            <button
              type="button"
              className="btn btn-primary"
              onClick={() => onScheduleInterview(applicant)}
              disabled={busy}
            >
              Schedule Interview
            </button>
          )}
          <button type="button" className="btn btn-ghost" onClick={onClose} disabled={busy}>
            Close
          </button>
        </div>
      </div>

      <ResumePreviewModal
        blob={previewBlob}
        fileName={applicant?.resumeFileName || 'resume.pdf'}
        onClose={() => setPreviewBlob(null)}
      />
    </div>
  );
}
