import { useEffect } from 'react';
import {
  formatDate,
  formatDateTime,
  formatStatus,
  formatWorkMode,
  getStatusClass,
} from '../constants/applicationOptions.js';
import { CloseIcon, EditIcon } from './Icons.jsx';

export function ApplicationDetailModal({ application, onClose, onEdit }) {
  useEffect(() => {
    if (!application) return;
    const handleKeyDown = (event) => {
      if (event.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [application, onClose]);

  if (!application) return null;

  const statusKey = getStatusClass(application.status);

  return (
    <div
      className="modal-overlay"
      role="dialog"
      aria-modal="true"
      aria-labelledby="detail-modal-title"
      onClick={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      <div className="modal-panel">
        <div className="modal-header">
          <div className="company-cell">
            <div className="company-avatar" style={{ width: 44, height: 44 }}>
              {(application.companyName || '?').slice(0, 2).toUpperCase()}
            </div>
            <div>
              <h2 id="detail-modal-title" className="modal-title">
                {application.jobTitle}
              </h2>
              <p className="modal-subtitle">{application.companyName}</p>
            </div>
          </div>
          <button
            type="button"
            className="icon-btn"
            onClick={onClose}
            aria-label="Close details"
          >
            <CloseIcon size={18} />
          </button>
        </div>

        <div className="modal-body">
          <div className="detail-list">
            <div>
              <div className="detail-item-label">Status</div>
              <div className="detail-item-value">
                <span className={`badge ${statusKey}`}>{formatStatus(application.status)}</span>
              </div>
            </div>

            <div>
              <div className="detail-item-label">Applied Date</div>
              <div className="detail-item-value">
                {formatDate(application.appliedDate)}
                {application.jobId !== null && application.jobId !== undefined && (
                  <span
                    className="badge published"
                    style={{ marginLeft: '0.5rem', fontSize: '0.7rem' }}
                  >
                    Job Board
                  </span>
                )}
              </div>
            </div>

            <div>
              <div className="detail-item-label">Location</div>
              <div className="detail-item-value">{application.location || 'Not specified'}</div>
            </div>

            <div>
              <div className="detail-item-label">Work Mode</div>
              <div className="detail-item-value">{formatWorkMode(application.workMode)}</div>
            </div>

            <div>
              <div className="detail-item-label">Compensation</div>
              <div className="detail-item-value">
                {application.compensation || 'Not disclosed'}
              </div>
            </div>

            <div>
              <div className="detail-item-label">Job Posting</div>
              <div className="detail-item-value">
                {application.jobUrl ? (
                  <a href={application.jobUrl} target="_blank" rel="noreferrer">
                    Open posting
                  </a>
                ) : (
                  '—'
                )}
              </div>
            </div>

            <div>
              <div className="detail-item-label">Created</div>
              <div className="detail-item-value">{formatDateTime(application.createdAt)}</div>
            </div>

            <div>
              <div className="detail-item-label">Last Updated</div>
              <div className="detail-item-value">{formatDateTime(application.updatedAt)}</div>
            </div>

            <div className="detail-notes">
              <div className="detail-item-label" style={{ marginBottom: '0.35rem' }}>
                Notes
              </div>
              {application.notes || 'No notes recorded for this application yet.'}
            </div>
          </div>
        </div>

        <div className="modal-footer">
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => onEdit(application)}
          >
            <EditIcon size={15} />
            <span>Edit Application</span>
          </button>
          <button type="button" className="btn btn-primary" onClick={onClose}>
            Done
          </button>
        </div>
      </div>
    </div>
  );
}
