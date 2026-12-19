import { useCallback, useEffect, useRef, useState } from 'react';
import {
  closeRecruiterJob,
  createRecruiterJob,
  deleteRecruiterJob,
  fetchRecruiterJobById,
  fetchRecruiterJobs,
  publishRecruiterJob,
  updateRecruiterJob,
} from '../api/recruiterJobsApi.js';
import { formatDate, formatWorkMode } from '../constants/applicationOptions.js';
import {
  JOB_STATUS_OPTIONS,
  formatJobStatus,
  formatJobType,
  getJobStatusClass,
} from '../constants/jobOptions.js';
import {
  AwardIcon,
  BriefcaseIcon,
  CalendarIcon,
  EditIcon,
  EyeIcon,
  ListIcon,
  PlusIcon,
  RefreshIcon,
  SearchIcon,
  TrashIcon,
} from './Icons.jsx';
import { JobDetailModal } from './JobDetailModal.jsx';
import { JobPostingModal } from './JobPostingModal.jsx';
import { StatCard } from './StatCard.jsx';

export function RecruiterJobsSection({
  recruiter,
  allJobs,
  loadingAll,
  errorAll,
  onJobsChanged,
  onViewApplicants,
  onNotify,
}) {
  const [filteredJobs, setFilteredJobs] = useState(null);
  const [searchQuery, setSearchQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [filterLoading, setFilterLoading] = useState(false);
  const [filterError, setFilterError] = useState('');

  const [busyJobId, setBusyJobId] = useState(null);

  const [isModalOpen, setIsModalOpen] = useState(false);
  const [editingJob, setEditingJob] = useState(null);
  const [submittingModal, setSubmittingModal] = useState(false);

  const [detailJob, setDetailJob] = useState(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailError, setDetailError] = useState('');

  const hasFilters = searchQuery.trim() !== '' || statusFilter !== 'ALL';
  const latestFiltersRef = useRef({ searchQuery: '', statusFilter: 'ALL' });
  latestFiltersRef.current = { searchQuery, statusFilter };

  const refreshFilteredList = useCallback(async () => {
    const { searchQuery: q, statusFilter: s } = latestFiltersRef.current;
    if (q.trim() === '' && s === 'ALL') {
      setFilteredJobs(null);
      return;
    }
    setFilterLoading(true);
    setFilterError('');
    try {
      const data = await fetchRecruiterJobs({ search: q, status: s });
      setFilteredJobs(Array.isArray(data) ? data : []);
    } catch (err) {
      if (err?.status !== 401) {
        setFilterError(err?.message || 'Failed to filter job postings.');
      }
    } finally {
      setFilterLoading(false);
    }
  }, []);

  const refreshEverything = useCallback(
    async ({ silent = false } = {}) => {
      await onJobsChanged({ silent });
      await refreshFilteredList();
    },
    [onJobsChanged, refreshFilteredList]
  );

  useEffect(() => {
    if (!hasFilters) {
      setFilteredJobs(null);
      setFilterLoading(false);
      setFilterError('');
      return undefined;
    }

    const controller = new AbortController();
    const timer = setTimeout(async () => {
      setFilterLoading(true);
      setFilterError('');
      try {
        const data = await fetchRecruiterJobs({
          search: searchQuery,
          status: statusFilter,
          signal: controller.signal,
        });
        setFilteredJobs(Array.isArray(data) ? data : []);
      } catch (err) {
        if (err.name === 'AbortError' || err?.status === 401) return;
        setFilterError(err?.message || 'Failed to filter job postings.');
      } finally {
        if (!controller.signal.aborted) {
          setFilterLoading(false);
        }
      }
    }, 220);

    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [searchQuery, statusFilter, hasFilters]);

  const displayedJobs = hasFilters ? (filteredJobs ?? []) : allJobs;

  const totalCount = allJobs.length;
  const draftCount = allJobs.filter((j) => j.status === 'DRAFT').length;
  const publishedCount = allJobs.filter((j) => j.status === 'PUBLISHED').length;
  const closedCount = allJobs.filter((j) => j.status === 'CLOSED').length;

  const openCreateModal = () => {
    setEditingJob(null);
    setIsModalOpen(true);
  };

  const openEditModal = (job) => {
    setDetailJob(null);
    setDetailError('');
    setEditingJob(job);
    setIsModalOpen(true);
  };

  const handleSaveJob = async (formData, editingId) => {
    setSubmittingModal(true);
    try {
      if (editingId !== null) {
        const updated = await updateRecruiterJob(editingId, formData);
        await refreshEverything({ silent: true });
        setIsModalOpen(false);
        setEditingJob(null);
        onNotify?.(`Updated "${updated.jobTitle}"`, 'success');
      } else {
        const created = await createRecruiterJob(formData);
        await refreshEverything({ silent: true });
        setIsModalOpen(false);
        setEditingJob(null);
        onNotify?.(`Created "${created.jobTitle}" as Draft`, 'success');
      }
    } finally {
      setSubmittingModal(false);
    }
  };

  const handleViewJob = async (jobId) => {
    setDetailJob(null);
    setDetailError('');
    setDetailLoading(true);
    try {
      const data = await fetchRecruiterJobById(jobId);
      setDetailJob(data);
    } catch (err) {
      if (err?.status !== 401) {
        setDetailError(err?.message || 'Unable to load job posting details.');
      }
    } finally {
      setDetailLoading(false);
    }
  };

  const handlePublishJob = async (job) => {
    setBusyJobId(job.id);
    try {
      const updated = await publishRecruiterJob(job.id);
      await refreshEverything({ silent: true });
      if (detailJob?.id === job.id) {
        setDetailJob(updated);
      }
      onNotify?.(`Published "${updated.jobTitle}" — now visible to students`, 'success');
    } catch (err) {
      if (err?.status !== 401) {
        onNotify?.(err?.message || 'Failed to publish job posting.', 'error');
      }
    } finally {
      setBusyJobId(null);
    }
  };

  const handleCloseJob = async (job) => {
    setBusyJobId(job.id);
    try {
      const updated = await closeRecruiterJob(job.id);
      await refreshEverything({ silent: true });
      if (detailJob?.id === job.id) {
        setDetailJob(updated);
      }
      onNotify?.(`Closed "${updated.jobTitle}"`, 'success');
    } catch (err) {
      if (err?.status !== 401) {
        onNotify?.(err?.message || 'Failed to close job posting.', 'error');
      }
    } finally {
      setBusyJobId(null);
    }
  };

  const handleDeleteJob = async (job) => {
    const confirmed = window.confirm(
      `Permanently delete "${job.jobTitle}" at ${job.companyName}?`
    );
    if (!confirmed) return;

    setBusyJobId(job.id);
    try {
      await deleteRecruiterJob(job.id);
      if (detailJob?.id === job.id) {
        setDetailJob(null);
      }
      await refreshEverything({ silent: true });
      onNotify?.(`Deleted "${job.jobTitle}"`, 'success');
    } catch (err) {
      if (err?.status !== 401) {
        onNotify?.(err?.message || 'Failed to delete job posting.', 'error');
      }
    } finally {
      setBusyJobId(null);
    }
  };

  const combinedError = errorAll || filterError;
  const isTableLoading = loadingAll || filterLoading;

  return (
    <div className="dashboard-stack">
      <div className="page-header">
        <div>
          <h1 className="page-heading">Job Postings</h1>
          <p className="page-subheading">
            Create, edit, publish, close, and manage open roles for{' '}
            {recruiter?.companyName || 'your company'}.
          </p>
        </div>

        <div style={{ display: 'flex', gap: '0.6rem', flexWrap: 'wrap' }}>
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => refreshEverything()}
            disabled={isTableLoading}
          >
            <RefreshIcon size={15} />
            <span>{isTableLoading ? 'Refreshing...' : 'Refresh'}</span>
          </button>

          <button type="button" className="btn btn-primary" onClick={openCreateModal}>
            <PlusIcon size={16} />
            <span>Create Job Posting</span>
          </button>
        </div>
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

      <section className="stats-grid" aria-label="Job posting statistics">
        <StatCard
          label="Total Postings"
          value={loadingAll ? '—' : totalCount}
          hint="Your company roles"
          icon={BriefcaseIcon}
          tone="blue"
        />
        <StatCard
          label="Drafts"
          value={loadingAll ? '—' : draftCount}
          hint="Not yet visible"
          icon={ListIcon}
          tone="sky"
        />
        <StatCard
          label="Published"
          value={loadingAll ? '—' : publishedCount}
          hint="Visible to students"
          hintPositive={publishedCount > 0}
          icon={AwardIcon}
          tone="emerald"
        />
        <StatCard
          label="Closed"
          value={loadingAll ? '—' : closedCount}
          hint="No longer accepting"
          icon={CalendarIcon}
          tone="indigo"
        />
      </section>

      <section className="card">
        <div className="card-header">
          <div>
            <h2 className="card-title">Your Job Postings</h2>
            <p className="card-subtitle">
              Showing {displayedJobs.length} posting{displayedJobs.length === 1 ? '' : 's'}
            </p>
          </div>
        </div>

        <div className="filter-pills" role="group" aria-label="Filter jobs by status">
          {['ALL', ...JOB_STATUS_OPTIONS].map((status) => (
            <button
              key={status}
              type="button"
              className={`filter-pill ${statusFilter === status ? 'active' : ''}`}
              onClick={() => setStatusFilter(status)}
            >
              {status === 'ALL' ? 'All' : formatJobStatus(status)}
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
              placeholder="Search by job title, company, or skills..."
              value={searchQuery}
              onChange={(event) => setSearchQuery(event.target.value)}
              aria-label="Search job postings"
            />
          </div>

          {hasFilters && (
            <button
              type="button"
              className="btn btn-ghost btn-sm"
              onClick={() => {
                setSearchQuery('');
                setStatusFilter('ALL');
              }}
            >
              Reset
            </button>
          )}
        </div>

        {isTableLoading ? (
          <div className="loading-state" role="status" aria-live="polite">
            <div className="spinner" />
            <span>Loading job postings...</span>
          </div>
        ) : displayedJobs.length === 0 ? (
          <div className="empty-state">
            <h3>{hasFilters ? 'No matching job postings found' : 'No job postings yet'}</h3>
            <p>
              {hasFilters
                ? 'Try clearing your search or status filter.'
                : 'Create your first job posting to share opportunities with students.'}
            </p>
            <div style={{ display: 'flex', gap: '0.6rem', justifyContent: 'center', flexWrap: 'wrap' }}>
              {hasFilters && (
                <button
                  type="button"
                  className="btn btn-secondary"
                  onClick={() => {
                    setSearchQuery('');
                    setStatusFilter('ALL');
                  }}
                >
                  Clear Filters
                </button>
              )}
              <button type="button" className="btn btn-primary" onClick={openCreateModal}>
                Create Job Posting
              </button>
            </div>
          </div>
        ) : (
          <div className="table-wrapper">
            <table className="apps-table">
              <thead>
                <tr>
                  <th>Role &amp; Location</th>
                  <th>Type / Mode</th>
                  <th>Salary</th>
                  <th>Deadline</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {displayedJobs.map((job) => {
                  const isBusy = busyJobId === job.id;
                  return (
                    <tr key={job.id} className={isBusy ? 'row-busy' : ''}>
                      <td>
                        <div className="company-cell">
                          <div className="company-avatar">
                            {(job.companyName || 'JT').slice(0, 2).toUpperCase()}
                          </div>
                          <div>
                            <div className="company-name">{job.jobTitle}</div>
                            <div className="company-location">
                              {job.companyName}
                              {job.location ? ` · ${job.location}` : ''}
                            </div>
                          </div>
                        </div>
                      </td>

                      <td>
                        <div className="role-title">{formatJobType(job.jobType)}</div>
                        <div className="work-mode-text">{formatWorkMode(job.workMode)}</div>
                      </td>

                      <td>{job.salaryRange || '—'}</td>

                      <td>{formatDate(job.applicationDeadline)}</td>

                      <td>
                        <span className={`badge ${getJobStatusClass(job.status)}`}>
                          {formatJobStatus(job.status)}
                        </span>
                      </td>

                      <td>
                        <div className="row-actions" style={{ flexWrap: 'wrap', gap: '0.35rem' }}>
                          {onViewApplicants && (
                            <button
                              type="button"
                              className="btn btn-ghost btn-sm"
                              onClick={() => onViewApplicants(job)}
                              disabled={isBusy}
                            >
                              Applicants
                            </button>
                          )}

                          {job.status !== 'PUBLISHED' && (
                            <button
                              type="button"
                              className="btn btn-secondary btn-sm"
                              onClick={() => handlePublishJob(job)}
                              disabled={isBusy}
                            >
                              Publish
                            </button>
                          )}

                          {job.status === 'PUBLISHED' && (
                            <button
                              type="button"
                              className="btn btn-ghost btn-sm"
                              onClick={() => handleCloseJob(job)}
                              disabled={isBusy}
                            >
                              Close
                            </button>
                          )}

                          <button
                            type="button"
                            className="icon-btn"
                            onClick={() => handleViewJob(job.id)}
                            disabled={isBusy}
                            title="View job details"
                            aria-label={`View ${job.jobTitle}`}
                          >
                            <EyeIcon size={16} />
                          </button>

                          <button
                            type="button"
                            className="icon-btn"
                            onClick={() => openEditModal(job)}
                            disabled={isBusy}
                            title="Edit job posting"
                            aria-label={`Edit ${job.jobTitle}`}
                          >
                            <EditIcon size={16} />
                          </button>

                          <button
                            type="button"
                            className="icon-btn danger"
                            onClick={() => handleDeleteJob(job)}
                            disabled={isBusy}
                            title="Delete job posting"
                            aria-label={`Delete ${job.jobTitle}`}
                          >
                            <TrashIcon size={16} />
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
      </section>

      <JobPostingModal
        isOpen={isModalOpen}
        editingJob={editingJob}
        defaultCompanyName={recruiter?.companyName || ''}
        onClose={() => {
          if (!submittingModal) {
            setIsModalOpen(false);
            setEditingJob(null);
          }
        }}
        onSave={handleSaveJob}
        submitting={submittingModal}
      />

      <JobDetailModal
        job={detailJob}
        loading={detailLoading}
        error={detailError}
        busy={detailJob ? busyJobId === detailJob.id : false}
        onClose={() => {
          setDetailJob(null);
          setDetailError('');
        }}
        onEdit={openEditModal}
        onPublish={handlePublishJob}
        onCloseJob={handleCloseJob}
      />
    </div>
  );
}
