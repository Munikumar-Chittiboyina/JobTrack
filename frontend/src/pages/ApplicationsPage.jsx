import { ApplicationsTable } from '../components/ApplicationsTable.jsx';
import { PlusIcon, RefreshIcon } from '../components/Icons.jsx';

export function ApplicationsPage({
  applications,
  loading,
  error,
  busyRowId,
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
  onRefresh,
}) {
  return (
    <div className="dashboard-stack">
      <div className="page-header">
        <div>
          <h1 className="page-heading">My Applications</h1>
          <p className="page-subheading">
            Search, filter, edit, and manage every job application stored in MySQL.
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

      <ApplicationsTable
        applications={applications}
        loading={loading}
        busyRowId={busyRowId}
        title="All Applications"
        searchQuery={searchQuery}
        onSearchChange={onSearchChange}
        statusFilter={statusFilter}
        onStatusFilterChange={onStatusFilterChange}
        workModeFilter={workModeFilter}
        onWorkModeFilterChange={onWorkModeFilterChange}
        onStatusUpdate={onStatusUpdate}
        onViewDetails={onViewDetails}
        onEdit={onEdit}
        onDelete={onDelete}
        onOpenAddModal={onOpenAddModal}
        showPills
        showWorkModeFilter
      />
    </div>
  );
}
