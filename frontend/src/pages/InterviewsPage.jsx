import { useCallback, useEffect, useState } from 'react';
import { fetchStudentInterviews } from '../api/interviewsApi.js';
import { formatDate } from '../constants/applicationOptions.js';
import {
  formatInterviewMode,
  formatInterviewRound,
  formatInterviewStatus,
  formatInterviewTime,
  getInterviewStatusClass,
} from '../constants/interviewOptions.js';
import { ClockIcon, MapPinIcon, RefreshIcon } from '../components/Icons.jsx';

function getSafeHttpUrl(value) {
  if (!value || typeof value !== 'string') return null;
  try {
    const parsed = new URL(value.trim());
    if (parsed.protocol === 'http:' || parsed.protocol === 'https:') {
      return parsed.href;
    }
    return null;
  } catch {
    return null;
  }
}

function InterviewCard({ interview }) {
  const safeMeetingLink =
    interview.interviewMode === 'ONLINE' ? getSafeHttpUrl(interview.meetingLink) : null;

  return (
    <article className="card interview-card">
      <div className="interview-card-top">
        <div className="company-cell">
          <div className="company-avatar">
            {(interview.companyName || 'JT').slice(0, 2).toUpperCase()}
          </div>
          <div>
            <div className="company-name">{interview.jobTitle}</div>
            <div className="company-location">{interview.companyName}</div>
          </div>
        </div>
        <span className={`badge ${getInterviewStatusClass(interview.status)}`}>
          {formatInterviewStatus(interview.status)}
        </span>
      </div>

      <div className="interview-round">
        {formatInterviewRound(interview.interviewRound)} Round
      </div>

      <div className="interview-meta-row">
        <span className="interview-meta-item">
          <ClockIcon size={15} />
          {formatDate(interview.interviewDate)} · {formatInterviewTime(interview.interviewTime)}
        </span>
        <span className="interview-meta-item">
          <MapPinIcon size={15} />
          {formatInterviewMode(interview.interviewMode)}
          {interview.interviewMode === 'OFFLINE' && interview.location
            ? ` · ${interview.location}`
            : ''}
        </span>
      </div>

      {safeMeetingLink && (
        <div>
          <a
            href={safeMeetingLink}
            target="_blank"
            rel="noopener noreferrer"
            className={
              interview.status === 'CANCELLED' ? 'btn btn-secondary btn-sm' : 'btn btn-primary btn-sm'
            }
          >
            Join Online Meeting
          </a>
        </div>
      )}

      {interview.instructions && (
        <div
          className="detail-notes"
          style={{ whiteSpace: 'pre-wrap', padding: '0.7rem 0.85rem' }}
        >
          <div className="detail-item-label" style={{ marginBottom: '0.25rem' }}>
            Additional Instructions
          </div>
          {interview.instructions}
        </div>
      )}
    </article>
  );
}

export function InterviewsPage() {
  const [interviews, setInterviews] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadInterviews = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await fetchStudentInterviews();
      setInterviews(Array.isArray(data) ? data : []);
    } catch (err) {
      if (err?.status !== 401) {
        setError(err?.message || 'Unable to load your scheduled interviews.');
      }
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadInterviews();
  }, [loadInterviews]);

  const upcoming = interviews.filter(
    (item) => item.status === 'SCHEDULED' || item.status === 'RESCHEDULED'
  );
  const completedOrCancelled = interviews.filter(
    (item) => item.status === 'COMPLETED' || item.status === 'CANCELLED'
  );

  return (
    <div className="dashboard-stack">
      <div className="page-header">
        <div>
          <h1 className="page-heading">Interviews</h1>
          <p className="page-subheading">
            Track your upcoming, rescheduled, completed, and cancelled interviews.
          </p>
        </div>

        <button
          type="button"
          className="btn btn-secondary"
          onClick={loadInterviews}
          disabled={loading}
        >
          <RefreshIcon size={15} />
          <span>{loading ? 'Refreshing...' : 'Refresh'}</span>
        </button>
      </div>

      {error && (
        <div className="error-banner" role="alert">
          <span>{error}</span>
          <button type="button" className="btn btn-secondary btn-sm" onClick={loadInterviews}>
            Retry
          </button>
        </div>
      )}

      {loading ? (
        <section className="card loading-state" role="status" aria-live="polite">
          <div className="spinner" />
          <span>Loading your interviews...</span>
        </section>
      ) : interviews.length === 0 ? (
        <section className="card empty-state">
          <h3>No interviews scheduled yet</h3>
          <p>
            When a recruiter schedules an interview for one of your applications, the full details
            will appear here.
          </p>
        </section>
      ) : (
        <>
          <section className="dashboard-stack" aria-label="Upcoming interviews">
            <h2 className="card-title">Upcoming Interviews ({upcoming.length})</h2>
            {upcoming.length === 0 ? (
              <div className="card card-body" style={{ color: 'var(--text-muted)' }}>
                No upcoming interviews at the moment.
              </div>
            ) : (
              <div className="interviews-grid">
                {upcoming.map((interview) => (
                  <InterviewCard key={interview.id} interview={interview} />
                ))}
              </div>
            )}
          </section>

          <section className="dashboard-stack" aria-label="Completed and cancelled interviews">
            <h2 className="card-title">
              Completed &amp; Cancelled ({completedOrCancelled.length})
            </h2>
            {completedOrCancelled.length === 0 ? (
              <div className="card card-body" style={{ color: 'var(--text-muted)' }}>
                No completed or cancelled interviews yet.
              </div>
            ) : (
              <div className="interviews-grid">
                {completedOrCancelled.map((interview) => (
                  <InterviewCard key={interview.id} interview={interview} />
                ))}
              </div>
            )}
          </section>
        </>
      )}
    </div>
  );
}
