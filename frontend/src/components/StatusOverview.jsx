import {
  STATUS_OPTIONS,
  formatStatus,
  getStatusClass,
} from '../constants/applicationOptions.js';

export function StatusOverview({ applications, selectedStatus, onSelectStatus }) {
  const total = applications.length;

  const counts = STATUS_OPTIONS.map((status) => {
    const count = applications.filter((app) => app.status === status).length;
    const percentage = total > 0 ? Math.round((count / total) * 100) : 0;
    return { status, count, percentage };
  });

  return (
    <section className="card">
      <div className="card-header">
        <div>
          <h2 className="card-title">Application Status Overview</h2>
          <p className="card-subtitle">Click a stage to filter via the backend API</p>
        </div>

        {selectedStatus !== 'ALL' && (
          <button
            type="button"
            className="btn btn-ghost btn-sm"
            onClick={() => onSelectStatus('ALL')}
          >
            Clear filter
          </button>
        )}
      </div>

      <div className="card-body">
        <div className="status-list">
          {counts.map(({ status, count, percentage }) => {
            const key = getStatusClass(status);
            const isSelected = selectedStatus === status;
            return (
              <button
                key={status}
                type="button"
                className={`status-row ${isSelected ? 'selected' : ''}`}
                onClick={() => onSelectStatus(isSelected ? 'ALL' : status)}
              >
                <div className="status-row-header">
                  <span className="status-row-label">
                    <span className={`status-dot ${key}`} />
                    {formatStatus(status)}
                  </span>
                  <span className="status-row-meta">
                    <strong>{count}</strong> ({percentage}%)
                  </span>
                </div>

                <div className="progress-track">
                  <div
                    className={`progress-fill ${key}`}
                    style={{ width: `${percentage}%` }}
                  />
                </div>
              </button>
            );
          })}
        </div>
      </div>
    </section>
  );
}
