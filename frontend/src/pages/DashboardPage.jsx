import { ApplicationsTable } from '../components/ApplicationsTable.jsx';
import {
  AwardIcon,
  BriefcaseIcon,
  CalendarIcon,
  PlusIcon,
  RefreshIcon,
  SendIcon,
} from '../components/Icons.jsx';
import { StatCard } from '../components/StatCard.jsx';
import { StatusOverview } from '../components/StatusOverview.jsx';
import { formatDate } from '../constants/applicationOptions.js';

export function DashboardPage({
  applications,
  filteredApplications,
  loading,
  tableLoading,
  error,
  busyRowId,
  searchQuery,
  onSearchChange,
  statusFilter,
  onStatusFilterChange,
  onStatusUpdate,
  onViewDetails,
  onEdit,
  onDelete,
  onOpenAddModal,
  onRefresh,
  onNavigate,
}) {
  const totalCount = applications.length;
  const appliedCount = applications.filter((a) => a.status === 'APPLIED').length;
  const interviewCount = applications.filter((a) => a.status === 'INTERVIEW').length;
  const offerCount = applications.filter((a) => a.status === 'OFFER').length;

  const upcomingInterviews = applications.filter((app) => app.status === 'INTERVIEW');

  const responseRate =
    totalCount > 0 ? Math.round(((interviewCount + offerCount) / totalCount) * 100) : 0;

  return (
    <div className="dashboard-stack">
      <div className="page-header">
        <div>
          <h1 className="page-heading">Welcome back!</h1>
          <p className="page-subheading">
            Here is your live job search pipeline backed by Spring Boot &amp; MySQL.
          </p>
        </div>

        <div style={{ display: 'flex', gap: '0.6rem', flexWrap: 'wrap' }}>
          <button
            type="button"
            className="btn btn-secondary"
            onClick={onRefresh}
            disabled={loading}
          >
            <RefreshIcon size={15} />
            <span>{loading ? 'Refreshing...' : 'Refresh'}</span>
          </button>

          <button type="button" className="btn btn-primary" onClick={onOpenAddModal}>
            <PlusIcon size={16} />
            <span>Add New Application</span>
          </button>
        </div>
      </div>

      {error && (
        <div className="error-banner" role="alert">
          <span>{error}</span>
          <button type="button" className="btn btn-secondary btn-sm" onClick={onRefresh}>
            Retry
          </button>
        </div>
      )}

      <section className="stats-grid" aria-label="Application statistics">
        <StatCard
          label="Total Applications"
          value={loading ? '—' : totalCount}
          hint="Saved in MySQL"
          icon={BriefcaseIcon}
          tone="blue"
        />
        <StatCard
          label="Applied Jobs"
          value={loading ? '—' : appliedCount}
          hint="Awaiting response"
          icon={SendIcon}
          tone="sky"
        />
        <StatCard
          label="Interviews Scheduled"
          value={loading ? '—' : interviewCount}
          hint={`${responseRate}% active rate`}
          hintPositive={responseRate > 0}
          icon={CalendarIcon}
          tone="indigo"
        />
        <StatCard
          label="Offers Received"
          value={loading ? '—' : offerCount}
          hint={offerCount > 0 ? 'Great momentum' : 'Keep applying'}
          hintPositive={offerCount > 0}
          icon={AwardIcon}
          tone="emerald"
        />
      </section>

      <div className="dashboard-middle-grid">
        <StatusOverview
          applications={applications}
          selectedStatus={statusFilter}
          onSelectStatus={onStatusFilterChange}
        />

        <section className="card">
          <div className="card-header">
            <div>
              <h2 className="card-title">Interviews in Progress</h2>
              <p className="card-subtitle">
                {upcomingInterviews.length} application
                {upcomingInterviews.length === 1 ? '' : 's'} in Interview stage
              </p>
            </div>
            <button
              type="button"
              className="btn btn-ghost btn-sm"
              onClick={() => onNavigate('interviews')}
            >
              View all
            </button>
          </div>

          <div className="card-body">
            {loading ? (
              <div className="loading-state" style={{ padding: '1.5rem 0' }}>
                <div className="spinner" />
              </div>
            ) : upcomingInterviews.length === 0 ? (
              <p style={{ color: 'var(--text-muted)', fontSize: '0.88rem' }}>
                No interviews yet. Change an application&apos;s status to Interview to track it here.
              </p>
            ) : (
              <div className="upcoming-list">
                {upcomingInterviews.slice(0, 3).map((interview) => (
                  <div
                    key={interview.id}
                    className="upcoming-item"
                    style={{ cursor: 'pointer' }}
                    onClick={() => onViewDetails(interview)}
                  >
                    <div>
                      <div className="upcoming-title">
                        {interview.companyName} — {interview.jobTitle}
                      </div>
                      <div className="upcoming-meta">
                        {interview.location || 'Location not specified'}
                      </div>
                    </div>
                    <span className="upcoming-date">{formatDate(interview.appliedDate)}</span>
                  </div>
                ))}
              </div>
            )}
          </div>
        </section>
      </div>

      <ApplicationsTable
        applications={filteredApplications.slice(0, 8)}
        loading={loading || tableLoading}
        busyRowId={busyRowId}
        title="Recent Applications"
        subtitle={
          filteredApplications.length > 8
            ? `Showing latest 8 of ${filteredApplications.length} matching applications`
            : `Showing ${filteredApplications.length} matching application${filteredApplications.length === 1 ? '' : 's'}`
        }
        searchQuery={searchQuery}
        onSearchChange={onSearchChange}
        statusFilter={statusFilter}
        onStatusFilterChange={onStatusFilterChange}
        onStatusUpdate={onStatusUpdate}
        onViewDetails={onViewDetails}
        onEdit={onEdit}
        onDelete={onDelete}
        onOpenAddModal={onOpenAddModal}
        headerAction={
          <button
            type="button"
            className="btn btn-secondary btn-sm"
            onClick={() => onNavigate('applications')}
          >
            View All ({applications.length})
          </button>
        }
      />
    </div>
  );
}
