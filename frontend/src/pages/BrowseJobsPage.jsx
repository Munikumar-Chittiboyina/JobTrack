import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  applyToJob,
  fetchPublishedJobById,
  fetchPublishedJobs,
  fetchRecommendedJobs,
} from '../api/studentJobsApi.js';
import {
  ArrowLeftIcon,
  BriefcaseIcon,
  ClockIcon,
  MapPinIcon,
  RefreshIcon,
  SearchIcon,
} from '../components/Icons.jsx';
import {
  WORK_MODE_OPTIONS,
  formatDate,
  formatDateTime,
  formatWorkMode,
} from '../constants/applicationOptions.js';
import { JOB_TYPE_OPTIONS, formatJobType } from '../constants/jobOptions.js';

function parseSkills(skillsString) {
  if (!skillsString) return [];
  return skillsString
    .split(',')
    .map((skill) => skill.trim())
    .filter(Boolean);
}

export function BrowseJobsPage({
  profile,
  applications = [],
  onJobApplied,
  onNavigateToApplications,
  onNavigateToProfile,
  onNotify,
}) {
  const [jobs, setJobs] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [recommendations, setRecommendations] = useState([]);
  const [recLoading, setRecLoading] = useState(false);
  const [recError, setRecError] = useState('');

  const [searchQuery, setSearchQuery] = useState('');
  const [jobTypeFilter, setJobTypeFilter] = useState('ALL');
  const [workModeFilter, setWorkModeFilter] = useState('ALL');
  const [refreshTick, setRefreshTick] = useState(0);

  const [selectedJobId, setSelectedJobId] = useState(null);
  const [selectedJob, setSelectedJob] = useState(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailError, setDetailError] = useState('');

  const [applying, setApplying] = useState(false);
  const [applyFeedback, setApplyFeedback] = useState(null);
  const [localAppliedIds, setLocalAppliedIds] = useState(() => new Set());

  const appliedJobIds = useMemo(() => {
    const ids = new Set(localAppliedIds);
    applications.forEach((app) => {
      if (app.jobId !== null && app.jobId !== undefined) {
        ids.add(app.jobId);
      }
    });
    return ids;
  }, [applications, localAppliedIds]);

  const hasActiveFilters =
    searchQuery.trim() !== '' || jobTypeFilter !== 'ALL' || workModeFilter !== 'ALL';

  const hasPreferences = Boolean(
    (profile?.skills && profile.skills.length > 0) ||
      profile?.targetRole?.trim() ||
      profile?.preferredLocation?.trim()
  );

  const profilePrefsKey = [
    profile?.id ?? '',
    profile?.targetRole || '',
    profile?.preferredLocation || '',
    Array.isArray(profile?.skills) ? profile.skills.join(',') : '',
  ].join('|');

  useEffect(() => {
    const controller = new AbortController();
    setRecLoading(true);
    setRecError('');
    fetchRecommendedJobs({ signal: controller.signal })
      .then((data) => {
        if (controller.signal.aborted) return;
        setRecommendations(Array.isArray(data) ? data : []);
      })
      .catch((err) => {
        if (err.name === 'AbortError' || err?.status === 401) return;
        setRecError(err?.message || 'Unable to load job recommendations.');
      })
      .finally(() => {
        if (!controller.signal.aborted) {
          setRecLoading(false);
        }
      });

    return () => controller.abort();
  }, [profilePrefsKey, refreshTick]);

  useEffect(() => {
    const controller = new AbortController();
    const delay = searchQuery.trim() !== '' ? 220 : 0;

    const timer = setTimeout(async () => {
      setLoading(true);
      setError('');
      try {
        const data = await fetchPublishedJobs({
          search: searchQuery,
          jobType: jobTypeFilter,
          workMode: workModeFilter,
          signal: controller.signal,
        });
        const list = Array.isArray(data) ? data : [];
        // Defensive client check to ensure only PUBLISHED jobs are displayed
        setJobs(list.filter((job) => job.status === 'PUBLISHED'));
      } catch (err) {
        if (err.name === 'AbortError' || err?.status === 401) return;
        setError(err?.message || 'Unable to load published jobs. Please try again.');
      } finally {
        if (!controller.signal.aborted) {
          setLoading(false);
        }
      }
    }, delay);

    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [searchQuery, jobTypeFilter, workModeFilter, refreshTick]);

  const loadJobDetails = useCallback(async (jobId) => {
    setSelectedJobId(jobId);
    setSelectedJob(null);
    setDetailError('');
    setApplyFeedback(null);
    setDetailLoading(true);
    try {
      const data = await fetchPublishedJobById(jobId);
      setSelectedJob(data);
    } catch (err) {
      if (err?.status === 401) return;
      setDetailError(err?.message || 'Unable to load job details. This role may no longer be open.');
    } finally {
      setDetailLoading(false);
    }
  }, []);

  const handleApply = async (job) => {
    if (!job || applying || appliedJobIds.has(job.id)) return;
    setApplying(true);
    setApplyFeedback(null);
    try {
      await applyToJob(job.id);
      setLocalAppliedIds((prev) => {
        const next = new Set(prev);
        next.add(job.id);
        return next;
      });
      setApplyFeedback({
        ok: true,
        message: `Applied to "${job.jobTitle}" at ${job.companyName}! Status set to Applied.`,
      });
      onNotify?.(`Applied to ${job.companyName} – ${job.jobTitle}`, 'success');
      if (typeof onJobApplied === 'function') {
        await onJobApplied();
      }
    } catch (err) {
      if (err?.status === 401) return;
      if (err?.status === 409) {
        setLocalAppliedIds((prev) => {
          const next = new Set(prev);
          next.add(job.id);
          return next;
        });
      }
      const message = err?.message || 'Unable to submit application. Please try again.';
      setApplyFeedback({ ok: false, message });
      onNotify?.(message, 'error');
    } finally {
      setApplying(false);
    }
  };

  const handleBackToList = () => {
    setSelectedJobId(null);
    setSelectedJob(null);
    setDetailError('');
    setApplyFeedback(null);
  };

  const clearFilters = () => {
    setSearchQuery('');
    setJobTypeFilter('ALL');
    setWorkModeFilter('ALL');
  };

  const handleRefresh = () => {
    setRefreshTick((prev) => prev + 1);
  };

  // Job Details View
  if (selectedJobId !== null) {
    const skills = parseSkills(selectedJob?.requiredSkills);
    const hasApplied = selectedJob ? appliedJobIds.has(selectedJob.id) : false;

    return (
      <div className="dashboard-stack">
        <div className="page-header" style={{ alignItems: 'center' }}>
          <button type="button" className="btn btn-secondary" onClick={handleBackToList}>
            <ArrowLeftIcon size={16} />
            <span>Back to Browse Jobs</span>
          </button>

          <div style={{ display: 'flex', gap: '0.6rem', flexWrap: 'wrap', alignItems: 'center' }}>
            {selectedJob && !detailLoading && !detailError && (
              <>
                <button
                  type="button"
                  className="btn btn-ghost btn-sm"
                  onClick={() => loadJobDetails(selectedJobId)}
                  disabled={applying}
                >
                  <RefreshIcon size={15} />
                  <span>Refresh</span>
                </button>
                <button
                  type="button"
                  className={hasApplied ? 'btn btn-secondary' : 'btn btn-primary'}
                  onClick={() => handleApply(selectedJob)}
                  disabled={hasApplied || applying}
                >
                  {applying && <span className="spinner spinner-sm" aria-hidden="true" />}
                  <span>
                    {hasApplied
                      ? 'Already Applied'
                      : applying
                        ? 'Applying...'
                        : 'Apply Now'}
                  </span>
                </button>
              </>
            )}
          </div>
        </div>

        {applyFeedback && (
          <div
            className={applyFeedback.ok ? 'auth-success-banner' : 'form-error-banner'}
            role={applyFeedback.ok ? 'status' : 'alert'}
            style={{
              marginBottom: 0,
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
              flexWrap: 'wrap',
              gap: '0.75rem',
            }}
          >
            <span>{applyFeedback.message}</span>
            {applyFeedback.ok && onNavigateToApplications && (
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                onClick={onNavigateToApplications}
              >
                View in My Applications
              </button>
            )}
          </div>
        )}

        {detailLoading ? (
          <section className="card loading-state" role="status" aria-live="polite">
            <div className="spinner" />
            <span>Loading job details...</span>
          </section>
        ) : detailError ? (
          <section className="card card-body">
            <div className="error-banner" role="alert">
              <span>{detailError}</span>
              <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={() => loadJobDetails(selectedJobId)}
                >
                  Retry
                </button>
                <button
                  type="button"
                  className="btn btn-primary btn-sm"
                  onClick={handleBackToList}
                >
                  Back to Browse Jobs
                </button>
              </div>
            </div>
          </section>
        ) : selectedJob ? (
          <section className="card">
            <div className="card-header" style={{ flexWrap: 'wrap' }}>
              <div className="company-cell">
                <div className="company-avatar" style={{ width: 48, height: 48, fontSize: '1rem' }}>
                  {(selectedJob.companyName || 'JT').slice(0, 2).toUpperCase()}
                </div>
                <div>
                  <h1 className="page-heading" style={{ fontSize: '1.4rem' }}>
                    {selectedJob.jobTitle}
                  </h1>
                  <p className="card-subtitle" style={{ fontSize: '0.92rem' }}>
                    {selectedJob.companyName}
                    {selectedJob.location ? ` · ${selectedJob.location}` : ''}
                  </p>
                </div>
              </div>

              <div className="browse-job-badges">
                <span className="badge published">Published</span>
                <span className="badge applied">{formatJobType(selectedJob.jobType)}</span>
                <span className="badge interview">{formatWorkMode(selectedJob.workMode)}</span>
              </div>
            </div>

            <div className="card-body" style={{ display: 'flex', flexDirection: 'column', gap: '1.35rem' }}>
              <div className="job-detail-meta-grid">
                <div>
                  <div className="detail-item-label">Company</div>
                  <div className="detail-item-value">{selectedJob.companyName}</div>
                </div>
                <div>
                  <div className="detail-item-label">Location</div>
                  <div className="detail-item-value">
                    {selectedJob.location || 'Not specified'}
                  </div>
                </div>
                <div>
                  <div className="detail-item-label">Work Mode</div>
                  <div className="detail-item-value">{formatWorkMode(selectedJob.workMode)}</div>
                </div>
                <div>
                  <div className="detail-item-label">Job Type</div>
                  <div className="detail-item-value">{formatJobType(selectedJob.jobType)}</div>
                </div>
                <div>
                  <div className="detail-item-label">Experience Required</div>
                  <div className="detail-item-value">
                    {selectedJob.experienceRequired || 'Not specified'}
                  </div>
                </div>
                <div>
                  <div className="detail-item-label">Salary Range</div>
                  <div className="detail-item-value">
                    {selectedJob.salaryRange || 'Not disclosed'}
                  </div>
                </div>
                <div>
                  <div className="detail-item-label">Application Deadline</div>
                  <div className="detail-item-value">
                    {formatDate(selectedJob.applicationDeadline)}
                  </div>
                </div>
                <div>
                  <div className="detail-item-label">Posted By</div>
                  <div className="detail-item-value">
                    {selectedJob.recruiterName || 'Recruiting Team'}
                    {selectedJob.recruiterDesignation
                      ? ` · ${selectedJob.recruiterDesignation}`
                      : ''}
                  </div>
                </div>
                <div>
                  <div className="detail-item-label">Posted On</div>
                  <div className="detail-item-value">
                    {formatDateTime(selectedJob.createdAt)}
                  </div>
                </div>
              </div>

              {skills.length > 0 && (
                <div>
                  <div className="detail-item-label" style={{ marginBottom: '0.45rem' }}>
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
                <div className="detail-item-label" style={{ marginBottom: '0.45rem' }}>
                  Job Description
                </div>
                {selectedJob.jobDescription}
              </div>

              <div
                style={{
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  flexWrap: 'wrap',
                  gap: '0.75rem',
                }}
              >
                <button type="button" className="btn btn-secondary" onClick={handleBackToList}>
                  <ArrowLeftIcon size={16} />
                  <span>Back to Browse Jobs</span>
                </button>

                <button
                  type="button"
                  className={hasApplied ? 'btn btn-secondary' : 'btn btn-primary'}
                  onClick={() => handleApply(selectedJob)}
                  disabled={hasApplied || applying}
                >
                  {applying && <span className="spinner spinner-sm" aria-hidden="true" />}
                  <span>
                    {hasApplied
                      ? 'Already Applied'
                      : applying
                        ? 'Applying...'
                        : 'Apply Now'}
                  </span>
                </button>
              </div>
            </div>
          </section>
        ) : null}
      </div>
    );
  }

  // Browse Jobs List View
  return (
    <div className="dashboard-stack">
      <div className="page-header">
        <div>
          <h1 className="page-heading">Browse Jobs</h1>
          <p className="page-subheading">
            Explore published job openings posted by recruiters on JobTrack.
          </p>
        </div>

        <button
          type="button"
          className="btn btn-secondary"
          onClick={handleRefresh}
          disabled={loading}
        >
          <RefreshIcon size={15} />
          <span>{loading ? 'Refreshing...' : 'Refresh'}</span>
        </button>
      </div>

      {error && (
        <div className="error-banner" role="alert">
          <span>{error}</span>
          <button type="button" className="btn btn-secondary btn-sm" onClick={handleRefresh}>
            Retry
          </button>
        </div>
      )}

      {!hasActiveFilters && (
        <section className="card" aria-label="Recommended jobs for you">
          <div className="card-header" style={{ flexWrap: 'wrap', gap: '0.75rem' }}>
            <div>
              <h2 className="card-title">Recommended for You</h2>
              <p className="card-subtitle">
                {hasPreferences
                  ? 'Ranked from your saved skills, target role, and preferred location.'
                  : 'Add your skills, target role, or preferred location in your profile to get personalized matches.'}
              </p>
            </div>
            {onNavigateToProfile && (
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                onClick={onNavigateToProfile}
              >
                {hasPreferences ? 'Update Preferences' : 'Complete Profile'}
              </button>
            )}
          </div>

          <div className="card-body">
            {recLoading ? (
              <div className="loading-state" style={{ padding: '1rem 0' }}>
                <div className="spinner spinner-sm" />
                <span>Finding jobs matching your profile...</span>
              </div>
            ) : recError ? (
              <div className="error-banner" role="alert" style={{ marginBottom: 0 }}>
                <span>{recError}</span>
              </div>
            ) : !hasPreferences ? (
              <p style={{ color: 'var(--text-muted)', fontSize: '0.88rem', margin: 0 }}>
                No recommendations yet because your profile preferences are empty.
              </p>
            ) : recommendations.length === 0 ? (
              <p style={{ color: 'var(--text-muted)', fontSize: '0.88rem', margin: 0 }}>
                No published jobs match your saved skills, target role, or preferred location yet.
              </p>
            ) : (
              <div className="browse-jobs-grid">
                {recommendations.slice(0, 3).map((rec) => {
                  const job = rec.job;
                  const isApplied = appliedJobIds.has(job.id);
                  return (
                    <article key={`rec-${job.id}`} className="card browse-job-card">
                      <div className="browse-job-top">
                        <div className="company-cell">
                          <div className="company-avatar">
                            {(job.companyName || 'JT').slice(0, 2).toUpperCase()}
                          </div>
                          <div>
                            <div className="company-name">{job.jobTitle}</div>
                            <div className="company-location">{job.companyName}</div>
                          </div>
                        </div>
                        <span className="badge published">{rec.matchScore}% Match</span>
                      </div>

                      <div className="browse-job-meta">
                        <span className="interview-meta-item">
                          <MapPinIcon size={15} />
                          {job.location || 'Not specified'}
                        </span>
                        <span className="interview-meta-item">
                          <BriefcaseIcon size={15} />
                          {formatWorkMode(job.workMode)}
                        </span>
                      </div>

                      {Array.isArray(rec.matchedSkills) && rec.matchedSkills.length > 0 && (
                        <div
                          className="skill-tags"
                          style={{ justifyContent: 'flex-start', marginTop: 0 }}
                        >
                          {rec.matchedSkills.slice(0, 4).map((skill) => (
                            <span key={skill} className="skill-tag">
                              {skill}
                            </span>
                          ))}
                        </div>
                      )}

                      {Array.isArray(rec.matchReasons) && rec.matchReasons.length > 0 && (
                        <p className="job-desc-preview" style={{ margin: 0 }}>
                          {rec.matchReasons.join(' · ')}
                        </p>
                      )}

                      <div className="browse-job-footer">
                        <span className={`badge ${isApplied ? 'applied' : 'badge-neutral'}`}>
                          {isApplied ? 'Applied' : formatJobType(job.jobType)}
                        </span>
                        <button
                          type="button"
                          className="btn btn-primary btn-sm"
                          onClick={() => loadJobDetails(job.id)}
                        >
                          View Details
                        </button>
                      </div>
                    </article>
                  );
                })}
              </div>
            )}
          </div>
        </section>
      )}

      <section className="card">
        <div className="toolbar" style={{ borderBottom: 'none' }}>
          <div className="search-box">
            <span className="search-icon">
              <SearchIcon size={16} />
            </span>
            <input
              type="search"
              className="input with-icon"
              placeholder="Search by title, company, skills, or location..."
              value={searchQuery}
              onChange={(event) => setSearchQuery(event.target.value)}
              aria-label="Search published jobs"
            />
          </div>

          <select
            className="select filter-select"
            value={jobTypeFilter}
            onChange={(event) => setJobTypeFilter(event.target.value)}
            aria-label="Filter by job type"
          >
            <option value="ALL">All Job Types</option>
            {JOB_TYPE_OPTIONS.map((type) => (
              <option key={type} value={type}>
                {formatJobType(type)}
              </option>
            ))}
          </select>

          <select
            className="select filter-select"
            value={workModeFilter}
            onChange={(event) => setWorkModeFilter(event.target.value)}
            aria-label="Filter by work mode"
          >
            <option value="ALL">All Work Modes</option>
            {WORK_MODE_OPTIONS.map((mode) => (
              <option key={mode} value={mode}>
                {formatWorkMode(mode)}
              </option>
            ))}
          </select>

          {hasActiveFilters && (
            <button type="button" className="btn btn-ghost btn-sm" onClick={clearFilters}>
              Reset
            </button>
          )}
        </div>
      </section>

      {loading ? (
        <section className="card loading-state" role="status" aria-live="polite">
          <div className="spinner" />
          <span>Loading published jobs...</span>
        </section>
      ) : jobs.length === 0 ? (
        <section className="card empty-state">
          <h3>
            {hasActiveFilters ? 'No published jobs match your filters' : 'No published jobs yet'}
          </h3>
          <p>
            {hasActiveFilters
              ? 'Try clearing your search or selecting a different job type or work mode.'
              : 'Recruiters have not published any openings yet. Check back soon!'}
          </p>
          {hasActiveFilters && (
            <button type="button" className="btn btn-secondary" onClick={clearFilters}>
              Clear Filters
            </button>
          )}
        </section>
      ) : (
        <>
          <div style={{ fontSize: '0.84rem', color: 'var(--text-muted)', fontWeight: 500 }}>
            Showing {jobs.length} published job{jobs.length === 1 ? '' : 's'}
          </div>

          <div className="browse-jobs-grid">
            {jobs.map((job) => {
              const skills = parseSkills(job.requiredSkills);
              const isApplied = appliedJobIds.has(job.id);
              return (
                <article key={job.id} className="card browse-job-card">
                  <div className="browse-job-top">
                    <div className="company-cell">
                      <div className="company-avatar">
                        {(job.companyName || 'JT').slice(0, 2).toUpperCase()}
                      </div>
                      <div>
                        <div className="company-name">{job.jobTitle}</div>
                        <div className="company-location">{job.companyName}</div>
                      </div>
                    </div>
                    <span className={`badge ${isApplied ? 'applied' : 'published'}`}>
                      {isApplied ? 'Applied' : 'Published'}
                    </span>
                  </div>

                  <div className="browse-job-badges">
                    <span className="badge applied">{formatJobType(job.jobType)}</span>
                    <span className="badge interview">{formatWorkMode(job.workMode)}</span>
                    {job.salaryRange && (
                      <span className="badge badge-neutral">{job.salaryRange}</span>
                    )}
                  </div>

                  <div className="browse-job-meta">
                    <span className="interview-meta-item">
                      <MapPinIcon size={15} />
                      {job.location || 'Not specified'}
                    </span>
                    <span className="interview-meta-item">
                      <BriefcaseIcon size={15} />
                      {job.experienceRequired || 'Any experience'}
                    </span>
                  </div>

                  <p className="job-desc-preview">{job.jobDescription}</p>

                  {skills.length > 0 && (
                    <div className="skill-tags" style={{ justifyContent: 'flex-start', marginTop: 0 }}>
                      {skills.slice(0, 4).map((skill) => (
                        <span key={skill} className="skill-tag">
                          {skill}
                        </span>
                      ))}
                      {skills.length > 4 && (
                        <span className="skill-tag">+{skills.length - 4} more</span>
                      )}
                    </div>
                  )}

                  <div className="browse-job-footer">
                    <span className="job-deadline-text">
                      <ClockIcon size={14} />{' '}
                      Deadline: {formatDate(job.applicationDeadline)}
                    </span>

                    <button
                      type="button"
                      className="btn btn-primary btn-sm"
                      onClick={() => loadJobDetails(job.id)}
                    >
                      View Details
                    </button>
                  </div>
                </article>
              );
            })}
          </div>
        </>
      )}
    </div>
  );
}
