import {
  STATUS_OPTIONS,
  WORK_MODE_OPTIONS,
  formatDate,
  formatStatus,
  formatWorkMode,
  getStatusClass,
} from '../constants/applicationOptions.js';
import { EditIcon, EyeIcon, SearchIcon, TrashIcon } from './Icons.jsx';

export function ApplicationsTable({
  applications,
  loading = false,
  busyRowId = null,
  title = 'Recent Applications',
  subtitle,
  searchQuery,
  onSearchChange,
  statusFilter,
  onStatusFilterChange,
  workModeFilter,
  onWorkModeFilterChange,
  onStatusUpdate,
  onViewDetails,
  onEdit,
  onDelete,
  onOpenAddModal,
  showPills = false,
  showWorkModeFilter = false,
  headerAction,
}) {
  const hasActiveFilters =
    searchQuery.trim() !== '' ||
    statusFilter !== 'ALL' ||
    (workModeFilter && workModeFilter !== 'ALL');

  const clearFilters = () => {
    onSearchChange('');
    onStatusFilterChange('ALL');
    if (onWorkModeFilterChange) {
      onWorkModeFilterChange('ALL');
    }
  };

  return (
    <section className="card">
      <div className="card-header">
        <div>
          <h2 className="card-title">{title}</h2>
          <p className="card-subtitle">
            {subtitle ||
              `Showing ${applications.length} application${applications.length === 1 ? '' : 's'}`}
          </p>
        </div>
        {headerAction}
      </div>

      {showPills && (
        <div className="filter-pills" role="group" aria-label="Filter by status">
          {['ALL', ...STATUS_OPTIONS].map((status) => (
            <button
              key={status}
              type="button"
              className={`filter-pill ${statusFilter === status ? 'active' : ''}`}
              onClick={() => onStatusFilterChange(status)}
            >
              {status === 'ALL' ? 'All' : formatStatus(status)}
            </button>
          ))}
        </div>
      )}

      <div className="toolbar">
        <div className="search-box">
          <span className="search-icon">
            <SearchIcon size={16} />
          </span>
          <input
            type="search"
            className="input with-icon"
            placeholder="Search by company or job title..."
            value={searchQuery}
            onChange={(event) => onSearchChange(event.target.value)}
            aria-label="Search applications"
          />
        </div>

        <select
          className="select filter-select"
          value={statusFilter}
          onChange={(event) => onStatusFilterChange(event.target.value)}
          aria-label="Filter by status"
        >
          <option value="ALL">All Statuses</option>
          {STATUS_OPTIONS.map((status) => (
            <option key={status} value={status}>
              {formatStatus(status)}
            </option>
          ))}
        </select>

        {showWorkModeFilter && onWorkModeFilterChange && (
          <select
            className="select filter-select"
            value={workModeFilter}
            onChange={(event) => onWorkModeFilterChange(event.target.value)}
            aria-label="Filter by work mode"
          >
            <option value="ALL">All Modes</option>
            {WORK_MODE_OPTIONS.map((mode) => (
              <option key={mode} value={mode}>
                {formatWorkMode(mode)}
              </option>
            ))}
          </select>
        )}

        {hasActiveFilters && (
          <button type="button" className="btn btn-ghost btn-sm" onClick={clearFilters}>
            Reset
          </button>
        )}
      </div>

      {loading ? (
        <div className="loading-state" role="status" aria-live="polite">
          <div className="spinner" />
          <span>Loading applications from database...</span>
        </div>
      ) : applications.length === 0 ? (
        <div className="empty-state">
          <h3>{hasActiveFilters ? 'No matching applications found' : 'No applications yet'}</h3>
          <p>
            {hasActiveFilters
              ? 'Try adjusting your search or status filter, or add a new application.'
              : 'Start tracking your job search by adding your first application.'}
          </p>
          <div
            style={{ display: 'flex', gap: '0.6rem', justifyContent: 'center', flexWrap: 'wrap' }}
          >
            {hasActiveFilters && (
              <button type="button" className="btn btn-secondary" onClick={clearFilters}>
                Clear Filters
              </button>
            )}
            <button type="button" className="btn btn-primary" onClick={onOpenAddModal}>
              Add New Application
            </button>
          </div>
        </div>
      ) : (
        <div className="table-wrapper">
          <table className="apps-table">
            <thead>
              <tr>
                <th>Company</th>
                <th>Job Title</th>
                <th>Compensation</th>
                <th>Applied Date</th>
                <th>Status</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {applications.map((app) => {
                const statusKey = getStatusClass(app.status);
                const isBusy = busyRowId === app.id;
                return (
                  <tr key={app.id} className={isBusy ? 'row-busy' : ''}>
                    <td>
                      <div className="company-cell">
                        <div className="company-avatar">
                          {(app.companyName || '?').slice(0, 2).toUpperCase()}
                        </div>
                        <div>
                          <div className="company-name">{app.companyName}</div>
                          <div className="company-location">{app.location || 'Not specified'}</div>
                        </div>
                      </div>
                    </td>

                    <td>
                      <div className="role-title">{app.jobTitle}</div>
                      <div className="work-mode-text">{formatWorkMode(app.workMode)}</div>
                    </td>

                    <td>{app.compensation || '—'}</td>

                    <td>{formatDate(app.appliedDate)}</td>

                    <td>
                      <select
                        className={`status-select-inline ${statusKey}`}
                        value={app.status}
                        disabled={isBusy}
                        onChange={(event) => onStatusUpdate(app, event.target.value)}
                        aria-label={`Update status for ${app.companyName}`}
                      >
                        {STATUS_OPTIONS.map((status) => (
                          <option key={status} value={status}>
                            {formatStatus(status)}
                          </option>
                        ))}
                      </select>
                    </td>

                    <td>
                      <div className="row-actions">
                        <button
                          type="button"
                          className="icon-btn"
                          onClick={() => onViewDetails(app)}
                          disabled={isBusy}
                          title="View application details"
                          aria-label={`View ${app.companyName} details`}
                        >
                          <EyeIcon size={16} />
                        </button>
                        <button
                          type="button"
                          className="icon-btn"
                          onClick={() => onEdit(app)}
                          disabled={isBusy}
                          title="Edit application"
                          aria-label={`Edit ${app.companyName}`}
                        >
                          <EditIcon size={16} />
                        </button>
                        <button
                          type="button"
                          className="icon-btn danger"
                          onClick={() => onDelete(app)}
                          disabled={isBusy}
                          title="Delete application"
                          aria-label={`Delete ${app.companyName}`}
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
  );
}
