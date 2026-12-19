import { useCallback, useEffect, useRef, useState } from 'react';
import {
  fetchRecruiterApplicantById,
  fetchRecruiterApplicants,
  updateApplicantStatus,
} from '../api/recruiterApplicantsApi.js';
import { scheduleInterview } from '../api/interviewsApi.js';
import {
  RECRUITER_APPLICANT_STATUS_OPTIONS,
  formatDate,
  formatStatus,
  getStatusClass,
} from '../constants/applicationOptions.js';
import { ApplicantDetailModal } from './ApplicantDetailModal.jsx';
import { InterviewModal } from './InterviewModal.jsx';
import {
  AwardIcon,
  CalendarIcon,
  EyeIcon,
  ListIcon,
  RefreshIcon,
  SearchIcon,
  UserIcon,
} from './Icons.jsx';
import { StatCard } from './StatCard.jsx';

export function RecruiterApplicantsSection({
  jobs = [],
  allApplicants = [],
  loadingAll = false,
  errorAll = '',
  initialJobId = 'ALL',
  initialStatus = 'ALL',
  onApplicantsChanged,
  onInterviewScheduled,
  onNotify,
}) {
  const [jobFilter, setJobFilter] = useState(initialJobId);
  const [searchQuery, setSearchQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState(initialStatus);
  const [resumeFilter, setResumeFilter] = useState('ALL');
  const [appliedFrom, setAppliedFrom] = useState('');
  const [appliedTo, setAppliedTo] = useState('');
  const [showAdvancedFilters, setShowAdvancedFilters] = useState(false);
  const [currentPage, setCurrentPage] = useState(1);

  const PAGE_SIZE = 10;

  const [filteredApplicants, setFilteredApplicants] = useState(null);
  const [filterLoading, setFilterLoading] = useState(false);
  const [filterError, setFilterError] = useState('');

  const [busyId, setBusyId] = useState(null);

  const [detailApplicant, setDetailApplicant] = useState(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailError, setDetailError] = useState('');

  const [schedulingApplicant, setSchedulingApplicant] = useState(null);
  const [schedulingSubmitting, setSchedulingSubmitting] = useState(false);

  useEffect(() => {
    setJobFilter(initialJobId || 'ALL');
  }, [initialJobId]);

  useEffect(() => {
    setStatusFilter(initialStatus || 'ALL');
  }, [initialStatus]);

  const dateRangeInvalid =
    Boolean(appliedFrom && appliedTo && appliedFrom > appliedTo);

  const advancedFilterCount =
    (resumeFilter !== 'ALL' ? 1 : 0) +
    (appliedFrom !== '' ? 1 : 0) +
    (appliedTo !== '' ? 1 : 0);

  const hasFilters =
    jobFilter !== 'ALL' ||
    searchQuery.trim() !== '' ||
    statusFilter !== 'ALL' ||
    advancedFilterCount > 0;

  const latestFiltersRef = useRef({
    jobFilter: 'ALL',
    searchQuery: '',
    statusFilter: 'ALL',
    resumeFilter: 'ALL',
    appliedFrom: '',
    appliedTo: '',
    dateRangeInvalid: false,
  });
  latestFiltersRef.current = {
    jobFilter,
    searchQuery,
    statusFilter,
    resumeFilter,
    appliedFrom,
    appliedTo,
    dateRangeInvalid,
  };

  const refreshFiltered = useCallback(async () => {
    const {
      jobFilter: j,
      searchQuery: q,
      statusFilter: s,
      resumeFilter: r,
      appliedFrom: from,
      appliedTo: to,
      dateRangeInvalid: invalidRange,
    } = latestFiltersRef.current;

    if (invalidRange) {
      setFilterError('Applied From date cannot be after Applied To date.');
      return;
    }

    if (
      j === 'ALL' &&
      q.trim() === '' &&
      s === 'ALL' &&
      r === 'ALL' &&
      from === '' &&
      to === ''
    ) {
      setFilteredApplicants(null);
      return;
    }
    setFilterLoading(true);
    setFilterError('');
    try {
      const data = await fetchRecruiterApplicants({
        jobId: j,
        search: q,
        status: s,
        hasResume: r,
        appliedFrom: from,
        appliedTo: to,
      });
      setFilteredApplicants(Array.isArray(data) ? data : []);
    } catch (err) {
      if (err?.status !== 401) {
        setFilterError(err?.message || 'Failed to filter applicants.');
      }
    } finally {
      setFilterLoading(false);
    }
  }, []);

  const refreshEverything = useCallback(
    async ({ silent = false } = {}) => {
      await onApplicantsChanged({ silent });
      await refreshFiltered();
    },
    [onApplicantsChanged, refreshFiltered]
  );

  useEffect(() => {
    setCurrentPage(1);
  }, [jobFilter, searchQuery, statusFilter, resumeFilter, appliedFrom, appliedTo]);

  useEffect(() => {
    if (!hasFilters) {
      setFilteredApplicants(null);
      setFilterLoading(false);
      setFilterError('');
      return undefined;
    }

    if (dateRangeInvalid) {
      setFilterLoading(false);
      setFilterError('Applied From date cannot be after Applied To date.');
      return undefined;
    }

    const controller = new AbortController();
    const delay = searchQuery.trim() !== '' ? 220 : 0;

    const timer = setTimeout(async () => {
      setFilterLoading(true);
      setFilterError('');
      try {
        const data = await fetchRecruiterApplicants({
          jobId: jobFilter,
          search: searchQuery,
          status: statusFilter,
          hasResume: resumeFilter,
          appliedFrom,
          appliedTo,
          signal: controller.signal,
        });
        setFilteredApplicants(Array.isArray(data) ? data : []);
      } catch (err) {
        if (err.name === 'AbortError' || err?.status === 401) return;
        setFilterError(err?.message || 'Failed to load applicants.');
      } finally {
        if (!controller.signal.aborted) {
          setFilterLoading(false);
        }
      }
    }, delay);

    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [
    jobFilter,
    searchQuery,
    statusFilter,
    resumeFilter,
    appliedFrom,
    appliedTo,
    hasFilters,
    dateRangeInvalid,
  ]);

  const displayedApplicants = hasFilters ? (filteredApplicants ?? []) : allApplicants;
  const totalPages = Math.max(1, Math.ceil(displayedApplicants.length / PAGE_SIZE));
  const safePage = Math.min(currentPage, totalPages);
  const pageStartIndex = (safePage - 1) * PAGE_SIZE;
  const paginatedApplicants = displayedApplicants.slice(
    pageStartIndex,
    pageStartIndex + PAGE_SIZE
  );

  const totalCount = allApplicants.length;
  const shortlistedCount = allApplicants.filter((a) => a.status === 'SHORTLISTED').length;
  const interviewCount = allApplicants.filter((a) => a.status === 'INTERVIEW').length;
  const selectedCount = allApplicants.filter((a) => a.status === 'SELECTED').length;

  const handleViewApplicant = async (applicationId) => {
    setDetailApplicant(null);
    setDetailError('');
    setDetailLoading(true);
    try {
      const data = await fetchRecruiterApplicantById(applicationId);
      setDetailApplicant(data);
    } catch (err) {
      if (err?.status !== 401) {
        setDetailError(err?.message || 'Unable to load applicant details.');
      }
    } finally {
      setDetailLoading(false);
    }
  };

  const handleStatusChange = async (applicant, nextStatus) => {
    if (!applicant || applicant.status === nextStatus) return;
    setBusyId(applicant.id);
    try {
      const updated = await updateApplicantStatus(applicant.id, nextStatus);
      await refreshEverything({ silent: true });
      if (detailApplicant?.id === applicant.id) {
        setDetailApplicant(updated);
      }
      onNotify?.(
        `${updated.studentName} marked as ${formatStatus(updated.status)}`,
        'success'
      );
    } catch (err) {
      if (err?.status !== 401) {
        onNotify?.(err?.message || 'Failed to update applicant status.', 'error');
      }
    } finally {
      setBusyId(null);
    }
  };

  const handleScheduleSave = async (formData) => {
    setSchedulingSubmitting(true);
    try {
      const created = await scheduleInterview(formData);
      setSchedulingApplicant(null);
      await refreshEverything({ silent: true });
      if (typeof onInterviewScheduled === 'function') {
        await onInterviewScheduled();
      }
      onNotify?.(`Interview scheduled with ${created.studentName}`, 'success');
    } finally {
      setSchedulingSubmitting(false);
    }
  };

  const clearFilters = () => {
    setJobFilter('ALL');
    setSearchQuery('');
    setStatusFilter('ALL');
    setResumeFilter('ALL');
    setAppliedFrom('');
    setAppliedTo('');
    setCurrentPage(1);
  };

  const combinedError = errorAll || filterError;
  const isTableLoading = loadingAll || filterLoading;

  return (
    <div className="dashboard-stack">
      <div className="page-header">
        <div>
          <h1 className="page-heading">Applicants</h1>
          <p className="page-subheading">
            Review candidates who applied to your job postings and update their hiring status.
          </p>
        </div>

        <button
          type="button"
          className="btn btn-secondary"
          onClick={() => refreshEverything()}
          disabled={isTableLoading}
        >
          <RefreshIcon size={15} />
          <span>{isTableLoading ? 'Refreshing...' : 'Refresh'}</span>
        </button>
      </div>

      {combinedError && (
        <div className="error-banner" role="alert">
          <span>{combinedError}</span>
          <button
            type="button"
            className="btn btn-secondary btn-sm"
            onClick={() => refreshEverything()}
          >
            Retry
          </button>
        </div>
      )}

      <section className="stats-grid" aria-label="Applicant statistics">
        <StatCard
          label="Total Applicants"
          value={loadingAll ? '—' : totalCount}
          hint="Across your jobs"
          icon={UserIcon}
          tone="blue"
        />
        <StatCard
          label="Shortlisted"
          value={loadingAll ? '—' : shortlistedCount}
          hint="Ready for next step"
          icon={ListIcon}
          tone="sky"
        />
        <StatCard
          label="Interviews"
          value={loadingAll ? '—' : interviewCount}
          hint="In interview stage"
          icon={CalendarIcon}
          tone="indigo"
        />
        <StatCard
          label="Selected"
          value={loadingAll ? '—' : selectedCount}
          hint={selectedCount > 0 ? 'Candidates selected' : 'Review applicants'}
          hintPositive={selectedCount > 0}
          icon={AwardIcon}
          tone="emerald"
        />
      </section>

      <section className="card">
        <div className="card-header">
          <div>
            <h2 className="card-title">Candidate Applications</h2>
            <p className="card-subtitle">
              Showing {displayedApplicants.length} applicant
              {displayedApplicants.length === 1 ? '' : 's'}
            </p>
          </div>
        </div>

        <div className="filter-pills" role="group" aria-label="Filter applicants by status">
          {['ALL', ...RECRUITER_APPLICANT_STATUS_OPTIONS].map((status) => (
            <button
              key={status}
              type="button"
              className={`filter-pill ${statusFilter === status ? 'active' : ''}`}
              onClick={() => setStatusFilter(status)}
            >
              {status === 'ALL' ? 'All' : formatStatus(status)}
            </button>
          ))}
        </div>

        <div className="toolbar">
          <div className="search-box">
            <span className="search-icon">
              <SearchIcon size={16} />
            </span>
            <input
              type="search"
              className="input with-icon"
              maxLength={150}
              placeholder="Search by candidate name, email, or applied job title..."
              value={searchQuery}
              onChange={(event) => setSearchQuery(event.target.value)}
              aria-label="Search candidates"
            />
          </div>

          <select
            className="select filter-select"
            value={jobFilter}
            onChange={(event) => setJobFilter(event.target.value)}
            aria-label="Filter by job posting"
          >
            <option value="ALL">All My Jobs</option>
            {jobs.map((job) => (
              <option key={job.id} value={String(job.id)}>
                {job.jobTitle} ({job.companyName})
              </option>
            ))}
          </select>

          <button
            type="button"
            className={`btn btn-secondary btn-sm ${showAdvancedFilters || advancedFilterCount > 0 ? 'filter-btn-active' : ''}`}
            onClick={() => setShowAdvancedFilters((prev) => !prev)}
            aria-expanded={showAdvancedFilters}
          >
            <span>Advanced Filters</span>
            {advancedFilterCount > 0 && (
              <span className="filter-count-badge">{advancedFilterCount}</span>
            )}
          </button>

          {hasFilters && (
            <button type="button" className="btn btn-ghost btn-sm" onClick={clearFilters}>
              Clear All
            </button>
          )}
        </div>

        {showAdvancedFilters && (
          <div className="advanced-filters-panel" role="region" aria-label="Advanced candidate filters">
            <div className="advanced-filters-grid">
              <label className="advanced-filter-field">
                <span className="advanced-filter-label">Resume Availability</span>
                <select
                  className="select"
                  value={resumeFilter}
                  onChange={(event) => setResumeFilter(event.target.value)}
                  aria-label="Filter by resume availability"
                >
                  <option value="ALL">All Resumes</option>
                  <option value="UPLOADED">Resume Uploaded</option>
                  <option value="MISSING">No Resume</option>
                </select>
              </label>

              <label className="advanced-filter-field">
                <span className="advanced-filter-label">Applied From</span>
                <input
                  type="date"
                  className="input"
                  value={appliedFrom}
                  max={appliedTo || undefined}
                  onChange={(event) => setAppliedFrom(event.target.value)}
                  aria-label="Applied from date"
                />
              </label>

              <label className="advanced-filter-field">
                <span className="advanced-filter-label">Applied To</span>
                <input
                  type="date"
                  className="input"
                  value={appliedTo}
                  min={appliedFrom || undefined}
                  onChange={(event) => setAppliedTo(event.target.value)}
                  aria-label="Applied to date"
                />
              </label>
            </div>
            <p className="advanced-filter-note">
              Skills and experience filters are not shown because existing candidate profiles do
              not store structured skills or experience fields.
            </p>
          </div>
        )}

        {isTableLoading ? (
          <div className="loading-state" role="status" aria-live="polite">
            <div className="spinner" />
            <span>Loading applicants...</span>
          </div>
        ) : displayedApplicants.length === 0 ? (
          <div className="empty-state">
            <h3>{hasFilters ? 'No matching applicants found' : 'No applicants yet'}</h3>
            <p>
              {hasFilters
                ? 'Try clearing your search, job, or status filter.'
                : 'Once students apply to your published jobs, they will appear here.'}
            </p>
            {hasFilters && (
              <button type="button" className="btn btn-secondary" onClick={clearFilters}>
                Clear Filters
              </button>
            )}
          </div>
        ) : (
          <div className="table-wrapper">
            <table className="apps-table">
              <thead>
                <tr>
                  <th>Student</th>
                  <th>Job Posting</th>
                  <th>Applied Date</th>
                  <th>Resume</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {paginatedApplicants.map((applicant) => {
                  const isBusy = busyId === applicant.id;
                  const initials = (applicant.studentName || 'ST')
                    .split(' ')
                    .filter(Boolean)
                    .slice(0, 2)
                    .map((p) => p[0].toUpperCase())
                    .join('');
                  return (
                    <tr key={applicant.id} className={isBusy ? 'row-busy' : ''}>
                      <td>
                        <div className="company-cell">
                          <div className="company-avatar">{initials}</div>
                          <div>
                            <div className="company-name">{applicant.studentName}</div>
                            <div className="company-location">{applicant.studentEmail}</div>
                          </div>
                        </div>
                      </td>

                      <td>
                        <div className="role-title">{applicant.jobTitle}</div>
                        <div className="work-mode-text">{applicant.companyName}</div>
                      </td>

                      <td>{formatDate(applicant.appliedDate)}</td>

                      <td>
                        {applicant.resumeUrl ? (
                          <button
                            type="button"
                            className="btn btn-ghost btn-sm"
                            onClick={() => handleViewApplicant(applicant.id)}
                          >
                            {applicant.resumeFileName ? 'Available' : 'View'}
                          </button>
                        ) : (
                          <span style={{ color: 'var(--text-muted)', fontSize: '0.82rem' }}>
                            Not uploaded
                          </span>
                        )}
                      </td>

                      <td>
                        <select
                          className={`status-select-inline ${getStatusClass(applicant.status)}`}
                          value={applicant.status}
                          disabled={isBusy}
                          onChange={(event) => handleStatusChange(applicant, event.target.value)}
                          aria-label={`Update status for ${applicant.studentName}`}
                        >
                          {RECRUITER_APPLICANT_STATUS_OPTIONS.map((status) => (
                            <option key={status} value={status}>
                              {formatStatus(status)}
                            </option>
                          ))}
                        </select>
                      </td>

                      <td>
                        <div className="row-actions" style={{ flexWrap: 'wrap', gap: '0.35rem' }}>
                          {applicant.status !== 'SHORTLISTED' && (
                            <button
                              type="button"
                              className="btn btn-secondary btn-sm"
                              disabled={isBusy}
                              onClick={() => handleStatusChange(applicant, 'SHORTLISTED')}
                            >
                              Shortlist
                            </button>
                          )}

                          {applicant.status !== 'REJECTED' && (
                            <button
                              type="button"
                              className="btn btn-danger-ghost btn-sm"
                              disabled={isBusy}
                              onClick={() => handleStatusChange(applicant, 'REJECTED')}
                            >
                              Reject
                            </button>
                          )}

                          <button
                            type="button"
                            className="icon-btn"
                            disabled={isBusy}
                            onClick={() => handleViewApplicant(applicant.id)}
                            title="View applicant details"
                            aria-label={`View ${applicant.studentName}`}
                          >
                            <EyeIcon size={16} />
                          </button>
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}

        {!isTableLoading && displayedApplicants.length > 0 && (
          <div className="pagination-bar" role="navigation" aria-label="Candidate pagination">
            <span className="pagination-summary">
              Showing <strong>{pageStartIndex + 1}</strong>–
              <strong>{Math.min(pageStartIndex + PAGE_SIZE, displayedApplicants.length)}</strong> of{' '}
              <strong>{displayedApplicants.length}</strong> candidate
              {displayedApplicants.length === 1 ? '' : 's'}
            </span>
            <div className="pagination-controls">
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                disabled={safePage <= 1}
                onClick={() => setCurrentPage((page) => Math.max(1, page - 1))}
              >
                Previous
              </button>
              <span className="pagination-page">
                Page {safePage} of {totalPages}
              </span>
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                disabled={safePage >= totalPages}
                onClick={() => setCurrentPage((page) => Math.min(totalPages, page + 1))}
              >
                Next
              </button>
            </div>
          </div>
        )}
      </section>

      <ApplicantDetailModal
        applicant={detailApplicant}
        loading={detailLoading}
        error={detailError}
        busy={detailApplicant ? busyId === detailApplicant.id : false}
        onClose={() => {
          setDetailApplicant(null);
          setDetailError('');
        }}
        onUpdateStatus={handleStatusChange}
        onScheduleInterview={(applicant) => {
          setDetailApplicant(null);
          setSchedulingApplicant(applicant);
        }}
      />

      <InterviewModal
        isOpen={Boolean(schedulingApplicant)}
        preselectedApplicant={schedulingApplicant}
        onClose={() => {
          if (!schedulingSubmitting) {
            setSchedulingApplicant(null);
          }
        }}
        onSave={handleScheduleSave}
        submitting={schedulingSubmitting}
      />
    </div>
  );
}
