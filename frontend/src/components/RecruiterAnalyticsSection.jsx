import {
  AwardIcon,
  BriefcaseIcon,
  CalendarIcon,
  CloseIcon,
  ListIcon,
  RefreshIcon,
  SendIcon,
  UserIcon,
} from './Icons.jsx';
import { StatCard } from './StatCard.jsx';
import { formatStatus, getStatusClass } from '../constants/applicationOptions.js';
import { formatJobStatus, getJobStatusClass } from '../constants/jobOptions.js';

const STATUS_COLORS = {
  APPLIED: '#3b82f6',
  SHORTLISTED: '#0284c7',
  INTERVIEW: '#6366f1',
  SELECTED: '#059669',
  OFFER: '#10b981',
  REJECTED: '#ef4444',
  SAVED: '#94a3b8',
};

const JOB_STATUS_COLORS = {
  PUBLISHED: '#059669',
  DRAFT: '#f59e0b',
  CLOSED: '#64748b',
};

function buildDonutSegments(items, total, radius = 64) {
  const circumference = 2 * Math.PI * radius;
  if (!total || total <= 0) {
    return [];
  }

  let cumulativeOffset = 0;
  return items
    .filter((item) => item.count > 0)
    .map((item) => {
      const length = (item.count / total) * circumference;
      const segment = {
        status: item.status,
        count: item.count,
        color: STATUS_COLORS[item.status] || '#64748b',
        strokeDasharray: `${length} ${Math.max(circumference - length, 0)}`,
        strokeDashoffset: -cumulativeOffset,
      };
      cumulativeOffset += length;
      return segment;
    });
}

export function RecruiterAnalyticsSection({
  analytics,
  loading,
  error,
  months = 6,
  onChangeMonths,
  onRefresh,
  onNavigateToJobs,
  onNavigateToApplicants,
  compact = false,
}) {
  const statusBreakdown = analytics?.applicationStatusBreakdown || [];
  const monthlyTrends = analytics?.monthlyApplicationTrends || [];
  const jobStatusBreakdown = analytics?.jobStatusBreakdown || [];
  const jobPostingStats = analytics?.jobPostingStats || [];

  const totalApplications = analytics?.totalApplications ?? 0;
  const totalJobsPosted = analytics?.totalJobsPosted ?? 0;

  const donutRadius = 64;
  const donutCircumference = 2 * Math.PI * donutRadius;
  const donutSegments = buildDonutSegments(statusBreakdown, totalApplications, donutRadius);

  const maxTrendValue = Math.max(
    ...monthlyTrends.flatMap((entry) => [
      entry.totalApplications || 0,
      entry.shortlistedOrFurther || 0,
      entry.selected || 0,
    ]),
    1
  );
  const hasTrendData = monthlyTrends.some(
    (entry) =>
      (entry.totalApplications || 0) > 0 ||
      (entry.shortlistedOrFurther || 0) > 0 ||
      (entry.selected || 0) > 0
  );

  const maxJobApplicants = Math.max(
    ...jobPostingStats.map((item) => item.applicantCount || 0),
    1
  );

  const visibleJobStats = compact ? jobPostingStats.slice(0, 5) : jobPostingStats;

  return (
    <div className="dashboard-stack">
      {!compact && (
        <div className="page-header">
          <div>
            <h1 className="page-heading">Analytics &amp; Reports</h1>
            <p className="page-subheading">
              Real-time hiring funnel performance, application trends, and job posting metrics
              calculated from your database records.
            </p>
          </div>

          <div className="analytics-header-actions">
            {onChangeMonths && (
              <div className="period-toggle" role="group" aria-label="Trend time window">
                {[6, 12].map((option) => (
                  <button
                    key={option}
                    type="button"
                    className={`period-toggle-btn ${months === option ? 'active' : ''}`}
                    onClick={() => onChangeMonths(option)}
                    disabled={loading}
                  >
                    Last {option} months
                  </button>
                ))}
              </div>
            )}

            <button
              type="button"
              className="btn btn-secondary"
              onClick={onRefresh}
              disabled={loading}
            >
              <RefreshIcon size={15} />
              <span>{loading ? 'Refreshing...' : 'Refresh'}</span>
            </button>
          </div>
        </div>
      )}

      {error && (
        <div className="error-banner" role="alert">
          <span>{error}</span>
          <button type="button" className="btn btn-secondary btn-sm" onClick={onRefresh}>
            Retry
          </button>
        </div>
      )}

      <section className="recruiter-kpi-grid" aria-label="Hiring KPI summary">
        <StatCard
          label="Total Jobs Posted"
          value={loading && !analytics ? '—' : totalJobsPosted}
          hint={
            analytics
              ? `${analytics.draftJobs} draft · ${analytics.closedJobs} closed`
              : undefined
          }
          icon={BriefcaseIcon}
          tone="blue"
        />
        <StatCard
          label="Published Jobs"
          value={loading && !analytics ? '—' : analytics?.publishedJobs ?? 0}
          hint={
            analytics && totalJobsPosted > 0
              ? `${Math.round((analytics.publishedJobs / totalJobsPosted) * 100)}% live`
              : 'Live roles'
          }
          hintPositive={(analytics?.publishedJobs ?? 0) > 0}
          icon={SendIcon}
          tone="emerald"
        />
        <StatCard
          label="Total Applications"
          value={loading && !analytics ? '—' : totalApplications}
          hint="Across your jobs"
          icon={ListIcon}
          tone="indigo"
        />
        <StatCard
          label="Shortlisted Candidates"
          value={loading && !analytics ? '—' : analytics?.shortlistedCandidates ?? 0}
          hint={analytics ? `${analytics.shortlistRate}% funnel rate` : undefined}
          icon={UserIcon}
          tone="sky"
        />
        <StatCard
          label="Selected Candidates"
          value={loading && !analytics ? '—' : analytics?.selectedCandidates ?? 0}
          hint={analytics ? `${analytics.selectionRate}% selection rate` : undefined}
          hintPositive={(analytics?.selectedCandidates ?? 0) > 0}
          icon={AwardIcon}
          tone="emerald"
        />
        <StatCard
          label="Rejected Candidates"
          value={loading && !analytics ? '—' : analytics?.rejectedCandidates ?? 0}
          hint={
            analytics && totalApplications > 0
              ? `${Math.round((analytics.rejectedCandidates / totalApplications) * 100)}% of total`
              : undefined
          }
          icon={CloseIcon}
          tone="rose"
        />
        <StatCard
          label="Interviews Scheduled"
          value={loading && !analytics ? '—' : analytics?.interviewsScheduled ?? 0}
          hint={
            analytics
              ? `${analytics.completedInterviews} done · ${analytics.cancelledInterviews} cancelled`
              : undefined
          }
          icon={CalendarIcon}
          tone="amber"
        />
      </section>

      {!compact && (
        <section className="metrics-grid" aria-label="Pipeline conversion rates">
          <div className="card metric-box">
            <div className="metric-box-label">Shortlist Conversion Rate</div>
            <div className="metric-box-value">
              {loading && !analytics ? '—' : `${analytics?.shortlistRate ?? 0}%`}
            </div>
            <div className="metric-box-note">
              Candidates reaching shortlisted, interview, or selected stage
            </div>
          </div>
          <div className="card metric-box">
            <div className="metric-box-label">Interview Rate</div>
            <div className="metric-box-value">
              {loading && !analytics ? '—' : `${analytics?.interviewRate ?? 0}%`}
            </div>
            <div className="metric-box-note">
              Candidates progressing to interview or final selection
            </div>
          </div>
          <div className="card metric-box">
            <div className="metric-box-label">Selection Rate</div>
            <div className="metric-box-value">
              {loading && !analytics ? '—' : `${analytics?.selectionRate ?? 0}%`}
            </div>
            <div className="metric-box-note">
              Candidates selected out of total received applications
            </div>
          </div>
        </section>
      )}

      <div className="analytics-grid">
        <section className="card">
          <div className="card-header">
            <div>
              <h2 className="card-title">Monthly Application Trends</h2>
              <p className="card-subtitle">
                Last {months} months of received applications and candidate progression
              </p>
            </div>
            {compact && onChangeMonths && (
              <div className="period-toggle" role="group" aria-label="Trend time window">
                {[6, 12].map((option) => (
                  <button
                    key={option}
                    type="button"
                    className={`period-toggle-btn ${months === option ? 'active' : ''}`}
                    onClick={() => onChangeMonths(option)}
                    disabled={loading}
                  >
                    {option}M
                  </button>
                ))}
              </div>
            )}
          </div>

          <div className="card-body">
            {loading && !analytics ? (
              <div className="loading-state">
                <div className="spinner" />
                <span>Loading application trends...</span>
              </div>
            ) : !hasTrendData ? (
              <div className="empty-state analytics-empty-state">
                <h3>No applications in the last {months} months</h3>
                <p>
                  Publish a job posting to start receiving candidate applications and tracking
                  monthly hiring momentum.
                </p>
                {onNavigateToJobs && (
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    onClick={onNavigateToJobs}
                  >
                    Go to Job Postings
                  </button>
                )}
              </div>
            ) : (
              <>
                <div className="bar-chart-scroll">
                  <div
                    className={`bar-chart ${months > 6 ? 'wide' : ''}`}
                    role="img"
                    aria-label={`Monthly application trends for the last ${months} months`}
                  >
                    {monthlyTrends.map((entry) => {
                      const totalHeight = Math.round(
                        ((entry.totalApplications || 0) / maxTrendValue) * 100
                      );
                      const progressedHeight = Math.round(
                        ((entry.shortlistedOrFurther || 0) / maxTrendValue) * 100
                      );
                      const selectedHeight = Math.round(
                        ((entry.selected || 0) / maxTrendValue) * 100
                      );

                      return (
                        <div key={entry.monthKey} className="bar-group">
                          <div className="bar-value-top">
                            {entry.totalApplications > 0 ? entry.totalApplications : ''}
                          </div>
                          <div className="bar-pair">
                            <div
                              className="bar applications"
                              style={{
                                height:
                                  entry.totalApplications > 0
                                    ? `${Math.max(totalHeight, 8)}%`
                                    : '3%',
                                opacity: entry.totalApplications > 0 ? 1 : 0.25,
                              }}
                              title={`${entry.label}: ${entry.totalApplications} applications`}
                            />
                            <div
                              className="bar interviews"
                              style={{
                                height:
                                  entry.shortlistedOrFurther > 0
                                    ? `${Math.max(progressedHeight, 8)}%`
                                    : '3%',
                                opacity: entry.shortlistedOrFurther > 0 ? 1 : 0.25,
                              }}
                              title={`${entry.label}: ${entry.shortlistedOrFurther} shortlisted or further`}
                            />
                            <div
                              className="bar selected"
                              style={{
                                height:
                                  entry.selected > 0 ? `${Math.max(selectedHeight, 8)}%` : '3%',
                                opacity: entry.selected > 0 ? 1 : 0.25,
                              }}
                              title={`${entry.label}: ${entry.selected} selected`}
                            />
                          </div>
                          <span className="bar-label">{entry.label}</span>
                        </div>
                      );
                    })}
                  </div>
                </div>

                <div className="chart-legend">
                  <span className="legend-item">
                    <span className="legend-swatch blue" />
                    Applications
                  </span>
                  <span className="legend-item">
                    <span className="legend-swatch indigo" />
                    Shortlisted &amp; Beyond
                  </span>
                  <span className="legend-item">
                    <span className="legend-swatch emerald" />
                    Selected
                  </span>
                </div>
              </>
            )}
          </div>
        </section>

        <section className="card">
          <div className="card-header">
            <div>
              <h2 className="card-title">Application Status Distribution</h2>
              <p className="card-subtitle">
                Breakdown of candidates across hiring stages
              </p>
            </div>
          </div>

          <div className="card-body">
            {loading && !analytics ? (
              <div className="loading-state">
                <div className="spinner" />
                <span>Calculating distribution...</span>
              </div>
            ) : totalApplications === 0 ? (
              <div className="empty-state analytics-empty-state">
                <h3>No applications yet</h3>
                <p>Status distribution will appear once candidates apply to your jobs.</p>
              </div>
            ) : (
              <div className="donut-layout">
                <div className="donut-chart-wrap">
                  <svg
                    viewBox="0 0 160 160"
                    className="donut-svg"
                    role="img"
                    aria-label="Application status distribution donut chart"
                  >
                    <circle
                      cx="80"
                      cy="80"
                      r={donutRadius}
                      fill="none"
                      stroke="#e2e8f0"
                      strokeWidth="18"
                    />
                    {donutSegments.map((segment) => (
                      <circle
                        key={segment.status}
                        cx="80"
                        cy="80"
                        r={donutRadius}
                        fill="none"
                        stroke={segment.color}
                        strokeWidth="18"
                        strokeDasharray={segment.strokeDasharray}
                        strokeDashoffset={segment.strokeDashoffset}
                        transform="rotate(-90 80 80)"
                      >
                        <title>
                          {formatStatus(segment.status)}: {segment.count}
                        </title>
                      </circle>
                    ))}
                    <circle
                      cx="80"
                      cy="80"
                      r={donutRadius - 12}
                      fill="none"
                      stroke="transparent"
                      strokeDasharray={donutCircumference}
                    />
                  </svg>
                  <div className="donut-center">
                    <span className="donut-center-value">{totalApplications}</span>
                    <span className="donut-center-label">Total</span>
                  </div>
                </div>

                <div className="status-list donut-legend-list">
                  {statusBreakdown.map((item) => {
                    const key = getStatusClass(item.status);
                    return (
                      <button
                        key={item.status}
                        type="button"
                        className="status-row"
                        onClick={() => onNavigateToApplicants?.('ALL', item.status)}
                        title={`View ${formatStatus(item.status)} applicants`}
                      >
                        <div className="status-row-header">
                          <span className="status-row-label">
                            <span className={`status-dot ${key}`} />
                            {formatStatus(item.status)}
                          </span>
                          <span className="status-row-meta">
                            <strong>{item.count}</strong> ({item.percentage}%)
                          </span>
                        </div>
                        <div className="progress-track">
                          <div
                            className={`progress-fill ${key}`}
                            style={{ width: `${item.percentage}%` }}
                          />
                        </div>
                      </button>
                    );
                  })}
                </div>
              </div>
            )}
          </div>
        </section>
      </div>

      <section className="card">
        <div className="card-header">
          <div>
            <h2 className="card-title">Job Posting Statistics</h2>
            <p className="card-subtitle">
              Status mix and applicant volume across your posted roles
            </p>
          </div>
          {onNavigateToJobs && (
            <button type="button" className="btn btn-secondary btn-sm" onClick={onNavigateToJobs}>
              Manage Jobs
            </button>
          )}
        </div>

        <div className="card-body">
          {loading && !analytics ? (
            <div className="loading-state">
              <div className="spinner" />
              <span>Loading job posting statistics...</span>
            </div>
          ) : totalJobsPosted === 0 ? (
            <div className="empty-state analytics-empty-state">
              <h3>No job postings yet</h3>
              <p>Create your first job posting to unlock posting performance reports.</p>
              {onNavigateToJobs && (
                <button type="button" className="btn btn-primary btn-sm" onClick={onNavigateToJobs}>
                  Create Job Posting
                </button>
              )}
            </div>
          ) : (
            <div className="job-stats-layout">
              <div className="job-status-summary">
                <div className="stacked-bar" role="img" aria-label="Job posting status breakdown">
                  {jobStatusBreakdown
                    .filter((item) => item.count > 0)
                    .map((item) => (
                      <div
                        key={item.status}
                        className="stacked-bar-segment"
                        style={{
                          width: `${item.percentage}%`,
                          backgroundColor: JOB_STATUS_COLORS[item.status] || '#64748b',
                        }}
                        title={`${formatJobStatus(item.status)}: ${item.count} (${item.percentage}%)`}
                      />
                    ))}
                </div>

                <div className="job-status-pills">
                  {jobStatusBreakdown.map((item) => (
                    <div key={item.status} className="job-status-pill">
                      <span
                        className="legend-swatch"
                        style={{
                          backgroundColor: JOB_STATUS_COLORS[item.status] || '#64748b',
                        }}
                      />
                      <span className="job-status-pill-label">
                        {formatJobStatus(item.status)}
                      </span>
                      <strong>{item.count}</strong>
                      <span className="job-status-pill-pct">({item.percentage}%)</span>
                    </div>
                  ))}
                </div>
              </div>

              <div className="job-bars-list">
                {visibleJobStats.map((job) => {
                  const widthPct =
                    job.applicantCount > 0
                      ? Math.max(Math.round((job.applicantCount / maxJobApplicants) * 100), 6)
                      : 0;
                  return (
                    <button
                      key={job.jobId}
                      type="button"
                      className="job-stat-row"
                      onClick={() => onNavigateToApplicants?.(String(job.jobId), 'ALL')}
                      title={`View applicants for ${job.jobTitle}`}
                    >
                      <div className="job-stat-row-top">
                        <span className="job-stat-title">{job.jobTitle}</span>
                        <span className="job-stat-meta">
                          <span className={`badge ${getJobStatusClass(job.status)}`}>
                            {formatJobStatus(job.status)}
                          </span>
                          <strong>{job.applicantCount}</strong>{' '}
                          {job.applicantCount === 1 ? 'applicant' : 'applicants'}
                        </span>
                      </div>
                      <div className="progress-track">
                        <div
                          className="progress-fill applied"
                          style={{ width: `${widthPct}%` }}
                        />
                      </div>
                    </button>
                  );
                })}
              </div>
            </div>
          )}
        </div>
      </section>

      {!compact && jobPostingStats.length > 0 && (
        <section className="card">
          <div className="card-header">
            <div>
              <h2 className="card-title">Job Posting Report</h2>
              <p className="card-subtitle">
                Complete breakdown of applicant volume per role owned by your account
              </p>
            </div>
          </div>

          <div className="table-wrapper">
            <table className="apps-table">
              <thead>
                <tr>
                  <th>Job Title</th>
                  <th>Status</th>
                  <th>Applicants</th>
                  <th>Share of Total</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                {jobPostingStats.map((job) => {
                  const share =
                    totalApplications > 0
                      ? Math.round((job.applicantCount / totalApplications) * 100)
                      : 0;
                  return (
                    <tr key={job.jobId}>
                      <td style={{ fontWeight: 600, color: 'var(--text-primary)' }}>
                        {job.jobTitle}
                      </td>
                      <td>
                        <span className={`badge ${getJobStatusClass(job.status)}`}>
                          {formatJobStatus(job.status)}
                        </span>
                      </td>
                      <td>{job.applicantCount}</td>
                      <td>{share}%</td>
                      <td>
                        <button
                          type="button"
                          className="btn btn-secondary btn-sm"
                          onClick={() => onNavigateToApplicants?.(String(job.jobId), 'ALL')}
                        >
                          View Applicants
                        </button>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </section>
      )}
    </div>
  );
}
