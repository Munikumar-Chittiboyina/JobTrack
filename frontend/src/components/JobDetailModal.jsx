import { useEffect } from 'react';
import {
  formatDate,
  formatDateTime,
  formatWorkMode,
} from '../constants/applicationOptions.js';
import {
  formatJobStatus,
  formatJobType,
  getJobStatusClass,
} from '../constants/jobOptions.js';
import { CloseIcon, EditIcon } from './Icons.jsx';

export function JobDetailModal({
  job,
  loading = false,
  error = '',
  busy = false,
  onClose,
  onEdit,
  onPublish,
  onCloseJob,
}) {
  useEffect(() => {
    if (!job && !loading && !error) return;
    const handleKeyDown = (event) => {
      if (event.key === 'Escape' && !busy) onClose();
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [job, loading, error, busy, onClose]);

  if (!job && !loading && !error) return null;

  const skills = job?.requiredSkills
    ? job.requiredSkills
        .split(',')
        .map((skill) => skill.trim())
        .filter(Boolean)
    : [];

  return (
    <div
      className="modal-overlay"
      role="dialog"
      aria-modal="true"
      aria-labelledby="job-detail-title"
      onClick={(event) => {
        if (event.target === event.currentTarget && !busy) onClose();
      }}
    >
      <div className="modal-panel" style={{ maxWidth: 640 }}>
        <div className="modal-header">
          <div className="company-cell">
            <div className="company-avatar" style={{ width: 44, height: 44 }}>
              {(job?.companyName || 'JT').slice(0, 2).toUpperCase()}
            </div>
            <div>
              <h2 id="job-detail-title" className="modal-title">
                {loading ? 'Loading Job Posting...' : job?.jobTitle || 'Job Posting'}
              </h2>
              <p className="modal-subtitle">{job?.companyName || ''}</p>
            </div>
          </div>
          <button
            type="button"
            className="icon-btn"
            onClick={onClose}
            disabled={busy}
            aria-label="Close details"
          >
            <CloseIcon size={18} />
          </button>
        </div>

        <div className="modal-body">
          {loading ? (
            <div className="loading-state">
              <div className="spinner" />
              <span>Fetching job details...</span>
            </div>
          ) : error ? (
            <div className="form-error-banner" role="alert">
              {error}
            </div>
          ) : (
            <div className="detail-list">
              <div>
                <div className="detail-item-label">Status</div>
                <div className="detail-item-value">
                  <span className={`badge ${getJobStatusClass(job.status)}`}>
                    {formatJobStatus(job.status)}
                  </span>
                </div>
              </div>

              <div>
                <div className="detail-item-label">Job Type</div>
                <div className="detail-item-value">{formatJobType(job.jobType)}</div>
              </div>

              <div>
                <div className="detail-item-label">Work Mode</div>
                <div className="detail-item-value">{formatWorkMode(job.workMode)}</div>
              </div>

              <div>
                <div className="detail-item-label">Location</div>
                <div className="detail-item-value">{job.location || 'Not specified'}</div>
              </div>

              <div>
                <div className="detail-item-label">Experience Required</div>
                <div className="detail-item-value">{job.experienceRequired || 'Not specified'}</div>
              </div>

              <div>
                <div className="detail-item-label">Salary Range</div>
                <div className="detail-item-value">{job.salaryRange || 'Not disclosed'}</div>
              </div>

              <div>
                <div className="detail-item-label">Application Deadline</div>
                <div className="detail-item-value">{formatDate(job.applicationDeadline)}</div>
              </div>

              <div>
                <div className="detail-item-label">Posted By</div>
                <div className="detail-item-value">
                  {job.recruiterName || '—'}
                  {job.recruiterDesignation ? ` · ${job.recruiterDesignation}` : ''}
                </div>
              </div>

              <div>
                <div className="detail-item-label">Created</div>
                <div className="detail-item-value">{formatDateTime(job.createdAt)}</div>
              </div>

              <div>
                <div className="detail-item-label">Last Updated</div>
                <div className="detail-item-value">{formatDateTime(job.updatedAt)}</div>
              </div>

              {skills.length > 0 && (
                <div style={{ gridColumn: '1 / -1' }}>
                  <div className="detail-item-label" style={{ marginBottom: '0.4rem' }}>
                    Required Skills
                  </div>
                  <div className="skill-tags" style={{ justifyContent: 'flex-start', marginTop: 0 }}>
                    {skills.map((skill) => (
                      <span key={skill} className="skill-tag">
                        {skill}
                      </span>
                    ))}
                  </div>
                </div>
              )}

              <div className="detail-notes" style={{ whiteSpace: 'pre-wrap' }}>
                <div className="detail-item-label" style={{ marginBottom: '0.35rem' }}>
                  Job Description
                </div>
                {job.jobDescription}
              </div>
            </div>
          )}
        </div>

        <div className="modal-footer" style={{ flexWrap: 'wrap' }}>
          {job && !loading && !error && (
            <>
              <button
                type="button"
                className="btn btn-secondary"
                onClick={() => onEdit(job)}
                disabled={busy}
              >
                <EditIcon size={15} />
                <span>Edit</span>
              </button>

              {job.status !== 'PUBLISHED' && (
                <button
                  type="button"
                  className="btn btn-primary"
                  onClick={() => onPublish(job)}
                  disabled={busy}
                >
                  {busy ? 'Updating...' : 'Publish Job'}
                </button>
              )}

              {job.status === 'PUBLISHED' && (
                <button
                  type="button"
                  className="btn btn-secondary"
                  onClick={() => onCloseJob(job)}
                  disabled={busy}
                >
                  {busy ? 'Closing...' : 'Close Job'}
                </button>
              )}
            </>
          )}

          <button type="button" className="btn btn-ghost" onClick={onClose} disabled={busy}>
            Done
          </button>
        </div>
      </div>
    </div>
  );
}
