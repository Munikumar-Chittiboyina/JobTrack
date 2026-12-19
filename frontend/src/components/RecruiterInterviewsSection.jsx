import { useState } from 'react';
import {
  cancelInterview,
  scheduleInterview,
  updateInterview,
  updateInterviewStatus,
} from '../api/interviewsApi.js';
import { formatDate } from '../constants/applicationOptions.js';
import {
  INTERVIEW_STATUS_OPTIONS,
  formatInterviewMode,
  formatInterviewRound,
  formatInterviewStatus,
  formatInterviewTime,
  getInterviewStatusClass,
} from '../constants/interviewOptions.js';
import {
  AwardIcon,
  CalendarIcon,
  ClockIcon,
  EditIcon,
  ListIcon,
  PlusIcon,
  RefreshIcon,
} from './Icons.jsx';
import { InterviewModal } from './InterviewModal.jsx';
import { StatCard } from './StatCard.jsx';

export function RecruiterInterviewsSection({
  interviews = [],
  applicants = [],
  loading = false,
  error = '',
  onRefresh,
  onNotify,
}) {
  const [busyId, setBusyId] = useState(null);
  const [isModalOpen, setIsModalOpen] = useState(false);
  const [editingInterview, setEditingInterview] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  const totalCount = interviews.length;
  const upcomingCount = interviews.filter(
    (i) => i.status === 'SCHEDULED' || i.status === 'RESCHEDULED'
  ).length;
  const completedCount = interviews.filter((i) => i.status === 'COMPLETED').length;
  const cancelledCount = interviews.filter((i) => i.status === 'CANCELLED').length;

  const openScheduleModal = () => {
    setEditingInterview(null);
    setIsModalOpen(true);
  };

  const openEditModal = (interview) => {
    setEditingInterview(interview);
    setIsModalOpen(true);
  };

  const handleSave = async (formData, editingId) => {
    setSubmitting(true);
    try {
      if (editingId !== null) {
        const updated = await updateInterview(editingId, formData);
        await onRefresh({ silent: true });
        setIsModalOpen(false);
        setEditingInterview(null);
        onNotify?.(
          `Interview updated (${formatInterviewStatus(updated.status)})`,
          'success'
        );
      } else {
        const created = await scheduleInterview(formData);
        await onRefresh({ silent: true });
        setIsModalOpen(false);
        setEditingInterview(null);
        onNotify?.(
          `Interview scheduled with ${created.studentName}`,
          'success'
        );
      }
    } finally {
      setSubmitting(false);
    }
  };

  const handleCancel = async (interview) => {
    const confirmed = window.confirm(
      `Cancel the ${formatInterviewRound(interview.interviewRound)} interview with ${interview.studentName}?`
    );
    if (!confirmed) return;

    setBusyId(interview.id);
    try {
      await cancelInterview(interview.id);
      await onRefresh({ silent: true });
      onNotify?.(`Cancelled interview with ${interview.studentName}`, 'success');
    } catch (err) {
      if (err?.status !== 401) {
        onNotify?.(err?.message || 'Failed to cancel interview.', 'error');
      }
    } finally {
      setBusyId(null);
    }
  };

  const handleStatusChange = async (interview, nextStatus) => {
    if (interview.status === nextStatus) return;
    setBusyId(interview.id);
    try {
      await updateInterviewStatus(interview.id, nextStatus);
      await onRefresh({ silent: true });
      onNotify?.(
        `Interview marked as ${formatInterviewStatus(nextStatus)}`,
        'success'
      );
    } catch (err) {
      if (err?.status !== 401) {
        onNotify?.(err?.message || 'Failed to update interview status.', 'error');
      }
    } finally {
      setBusyId(null);
    }
  };

  return (
    <div className="dashboard-stack">
      <div className="page-header">
        <div>
          <h1 className="page-heading">Interviews</h1>
          <p className="page-subheading">
            Schedule, reschedule, cancel, and track interviews for your applicants.
          </p>
        </div>

        <div style={{ display: 'flex', gap: '0.6rem', flexWrap: 'wrap' }}>
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => onRefresh()}
            disabled={loading}
          >
            <RefreshIcon size={15} />
            <span>{loading ? 'Refreshing...' : 'Refresh'}</span>
          </button>

          <button
            type="button"
            className="btn btn-primary"
            onClick={openScheduleModal}
            disabled={applicants.length === 0}
            title={
              applicants.length === 0
                ? 'Wait until a student applies to one of your jobs'
                : 'Schedule a new interview'
            }
          >
            <PlusIcon size={16} />
            <span>Schedule Interview</span>
          </button>
        </div>
      </div>

      {error && (
        <div className="error-banner" role="alert">
          <span>{error}</span>
          <button type="button" className="btn btn-secondary btn-sm" onClick={() => onRefresh()}>
            Retry
          </button>
        </div>
      )}

      <section className="stats-grid" aria-label="Interview statistics">
        <StatCard
          label="Total Interviews"
          value={loading ? '—' : totalCount}
          hint="All rounds"
          icon={CalendarIcon}
          tone="blue"
        />
        <StatCard
          label="Upcoming"
          value={loading ? '—' : upcomingCount}
          hint="Scheduled & rescheduled"
          icon={ClockIcon}
          tone="indigo"
        />
        <StatCard
          label="Completed"
          value={loading ? '—' : completedCount}
          hint="Finished rounds"
          hintPositive={completedCount > 0}
          icon={AwardIcon}
          tone="emerald"
        />
        <StatCard
          label="Cancelled"
          value={loading ? '—' : cancelledCount}
          hint="Cancelled rounds"
          icon={ListIcon}
          tone="sky"
        />
      </section>

      <section className="card">
        <div className="card-header">
          <div>
            <h2 className="card-title">Scheduled Interviews</h2>
            <p className="card-subtitle">
              Showing {interviews.length} interview{interviews.length === 1 ? '' : 's'}
            </p>
          </div>
        </div>

        {loading ? (
          <div className="loading-state" role="status" aria-live="polite">
            <div className="spinner" />
            <span>Loading interviews...</span>
          </div>
        ) : interviews.length === 0 ? (
          <div className="empty-state">
            <h3>No interviews scheduled yet</h3>
            <p>
              {applicants.length > 0
                ? 'Click "Schedule Interview" above or open any applicant to schedule a round.'
                : 'Once students apply to your published jobs, you can schedule interviews here.'}
            </p>
            {applicants.length > 0 && (
              <button type="button" className="btn btn-primary" onClick={openScheduleModal}>
                Schedule Interview
              </button>
            )}
          </div>
        ) : (
          <div className="table-wrapper">
            <table className="apps-table">
              <thead>
                <tr>
                  <th>Candidate</th>
                  <th>Role &amp; Round</th>
                  <th>Date &amp; Time</th>
                  <th>Mode / Details</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {interviews.map((interview) => {
                  const isBusy = busyId === interview.id;
                  const initials = (interview.studentName || 'ST')
                    .split(' ')
                    .filter(Boolean)
                    .slice(0, 2)
                    .map((p) => p[0].toUpperCase())
                    .join('');
                  return (
                    <tr key={interview.id} className={isBusy ? 'row-busy' : ''}>
                      <td>
                        <div className="company-cell">
                          <div className="company-avatar">{initials}</div>
                          <div>
                            <div className="company-name">{interview.studentName}</div>
                            <div className="company-location">{interview.studentEmail}</div>
                          </div>
                        </div>
                      </td>

                      <td>
                        <div className="role-title">{interview.jobTitle}</div>
                        <div className="work-mode-text">
                          {formatInterviewRound(interview.interviewRound)} Round
                        </div>
                      </td>

                      <td>
                        <div className="role-title">{formatDate(interview.interviewDate)}</div>
                        <div className="work-mode-text">
                          {formatInterviewTime(interview.interviewTime)}
                        </div>
                      </td>

                      <td>
                        <div className="role-title">
                          {formatInterviewMode(interview.interviewMode)}
                        </div>
                        <div className="work-mode-text">
                          {interview.interviewMode === 'ONLINE' && interview.meetingLink ? (
                            <a href={interview.meetingLink} target="_blank" rel="noreferrer">
                              Join Link
                            </a>
                          ) : (
                            interview.location || '—'
                          )}
                        </div>
                      </td>

                      <td>
                        <select
                          className={`status-select-inline ${getInterviewStatusClass(interview.status)}`}
                          value={interview.status}
                          disabled={isBusy}
                          onChange={(event) => handleStatusChange(interview, event.target.value)}
                          aria-label={`Update interview status for ${interview.studentName}`}
                        >
                          {INTERVIEW_STATUS_OPTIONS.map((status) => (
                            <option key={status} value={status}>
                              {formatInterviewStatus(status)}
                            </option>
                          ))}
                        </select>
                      </td>

                      <td>
                        <div className="row-actions" style={{ gap: '0.35rem', flexWrap: 'wrap' }}>
                          <button
                            type="button"
                            className="icon-btn"
                            disabled={isBusy}
                            onClick={() => openEditModal(interview)}
                            title="Edit / Reschedule interview"
                            aria-label={`Edit interview for ${interview.studentName}`}
                          >
                            <EditIcon size={16} />
                          </button>

                          {interview.status !== 'CANCELLED' &&
                            interview.status !== 'COMPLETED' && (
                              <button
                                type="button"
                                className="btn btn-danger-ghost btn-sm"
                                disabled={isBusy}
                                onClick={() => handleCancel(interview)}
                              >
                                Cancel
                              </button>
                            )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <InterviewModal
        isOpen={isModalOpen}
        applicants={applicants}
        editingInterview={editingInterview}
        onClose={() => {
          if (!submitting) {
            setIsModalOpen(false);
            setEditingInterview(null);
          }
        }}
        onSave={handleSave}
        submitting={submitting}
      />
    </div>
  );
}
