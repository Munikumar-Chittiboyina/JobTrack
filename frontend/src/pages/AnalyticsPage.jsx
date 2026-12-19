import { useMemo } from 'react';
import { StatusOverview } from '../components/StatusOverview.jsx';

function buildMonthlyActivity(applications) {
  const now = new Date();
  const buckets = [];

  for (let offset = 5; offset >= 0; offset -= 1) {
    const date = new Date(now.getFullYear(), now.getMonth() - offset, 1);
    const key = `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}`;
    const label = date.toLocaleDateString('en-US', { month: 'short' });
    buckets.push({ key, month: label, applications: 0, interviews: 0 });
  }

  const bucketMap = new Map(buckets.map((bucket) => [bucket.key, bucket]));

  applications.forEach((app) => {
    if (!app.appliedDate || app.appliedDate.length < 7) return;
    const key = app.appliedDate.slice(0, 7);
    const bucket = bucketMap.get(key);
    if (!bucket) return;
    bucket.applications += 1;
    if (app.status === 'INTERVIEW' || app.status === 'OFFER') {
      bucket.interviews += 1;
    }
  });

  return buckets;
}

export function AnalyticsPage({ applications, loading, error, onSelectStatusFilter, onRefresh }) {
  const total = applications.length;
  const interviews = applications.filter((a) => a.status === 'INTERVIEW').length;
  const offers = applications.filter((a) => a.status === 'OFFER').length;
  const rejected = applications.filter((a) => a.status === 'REJECTED').length;

  const interviewRate = total > 0 ? Math.round(((interviews + offers) / total) * 100) : 0;
  const offerRate = total > 0 ? Math.round((offers / total) * 100) : 0;
  const responseRate =
    total > 0 ? Math.round(((interviews + offers + rejected) / total) * 100) : 0;

  const monthlyActivity = useMemo(() => buildMonthlyActivity(applications), [applications]);

  const maxBarValue = Math.max(
    ...monthlyActivity.flatMap((m) => [m.applications, m.interviews]),
    1
  );

  const hasChartData = monthlyActivity.some((m) => m.applications > 0 || m.interviews > 0);

  return (
    <div className="dashboard-stack">
      <div className="page-header">
        <div>
          <h1 className="page-heading">Analytics</h1>
          <p className="page-subheading">
            Live conversion metrics and monthly momentum computed from your MySQL database.
          </p>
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

      <section className="metrics-grid">
        <div className="card metric-box">
          <div className="metric-box-label">Response Rate</div>
          <div className="metric-box-value">{loading ? '—' : `${responseRate}%`}</div>
          <div className="metric-box-note">Applications with a decision or interview stage</div>
        </div>

        <div className="card metric-box">
          <div className="metric-box-label">Interview Conversion</div>
          <div className="metric-box-value">{loading ? '—' : `${interviewRate}%`}</div>
          <div className="metric-box-note">Applications reaching interview or offer</div>
        </div>

        <div className="card metric-box">
          <div className="metric-box-label">Offer Rate</div>
          <div className="metric-box-value">{loading ? '—' : `${offerRate}%`}</div>
          <div className="metric-box-note">Offers out of total tracked applications</div>
        </div>
      </section>

      <div className="analytics-grid">
        <section className="card">
          <div className="card-header">
            <div>
              <h2 className="card-title">Monthly Application Activity</h2>
              <p className="card-subtitle">
                Last 6 months of submitted applications and interview/offer conversions
              </p>
            </div>
          </div>

          <div className="card-body">
            {loading ? (
              <div className="loading-state">
                <div className="spinner" />
                <span>Calculating trends...</span>
              </div>
            ) : !hasChartData ? (
              <div className="empty-state" style={{ padding: '2.5rem 1rem' }}>
                <h3>No activity in the last 6 months</h3>
                <p>Add job applications to see your monthly submission trend here.</p>
              </div>
            ) : (
              <>
                <div
                  className="bar-chart"
                  role="img"
                  aria-label="Monthly application activity bar chart"
                >
                  {monthlyActivity.map((entry) => {
                    const appHeight = Math.round((entry.applications / maxBarValue) * 100);
                    const intHeight = Math.round((entry.interviews / maxBarValue) * 100);
                    return (
                      <div key={entry.key} className="bar-group">
                        <div className="bar-pair">
                          <div
                            className="bar applications"
                            style={{
                              height: entry.applications > 0 ? `${Math.max(appHeight, 8)}%` : '3%',
                              opacity: entry.applications > 0 ? 1 : 0.25,
                            }}
                            title={`${entry.month}: ${entry.applications} applications`}
                          />
                          <div
                            className="bar interviews"
                            style={{
                              height: entry.interviews > 0 ? `${Math.max(intHeight, 8)}%` : '3%',
                              opacity: entry.interviews > 0 ? 1 : 0.25,
                            }}
                            title={`${entry.month}: ${entry.interviews} interviews/offers`}
                          />
                        </div>
                        <span className="bar-label">{entry.month}</span>
                      </div>
                    );
                  })}
                </div>

                <div className="chart-legend">
                  <span className="legend-item">
                    <span className="legend-swatch blue" />
                    Applications
                  </span>
                  <span className="legend-item">
                    <span className="legend-swatch indigo" />
                    Interviews &amp; Offers
                  </span>
                </div>
              </>
            )}
          </div>
        </section>

        <StatusOverview
          applications={applications}
          selectedStatus="ALL"
          onSelectStatus={onSelectStatusFilter}
        />
      </div>
    </div>
  );
}
