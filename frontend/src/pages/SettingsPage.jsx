import { useState } from 'react';

function ToggleSwitch({ checked, onToggle, label }) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      aria-label={label}
      className={`switch ${checked ? 'on' : ''}`}
      onClick={onToggle}
    >
      <span className="switch-knob" />
    </button>
  );
}

export function SettingsPage({ apiHealth, onCheckHealth, onRefreshData }) {
  const [preferences, setPreferences] = useState({
    followUpReminders: true,
    interviewAlerts: true,
    weeklySummary: false,
  });

  const togglePref = (key) => {
    setPreferences((prev) => ({ ...prev, [key]: !prev[key] }));
  };

  return (
    <div className="dashboard-stack">
      <div className="page-header">
        <div>
          <h1 className="page-heading">Settings</h1>
          <p className="page-subheading">
            Manage workspace preferences and verify the Spring Boot backend connection.
          </p>
        </div>
      </div>

      <div className="settings-stack">
        <section className="card">
          <div className="card-header">
            <div>
              <h2 className="card-title">Notifications &amp; Display</h2>
              <p className="card-subtitle">Local UI preferences for this browser session</p>
            </div>
          </div>

          <div className="card-body">
            <div className="toggle-row">
              <div>
                <div className="toggle-title">Follow-up Reminders</div>
                <div className="toggle-desc">
                  Highlight applications awaiting a reply after 10 days.
                </div>
              </div>
              <ToggleSwitch
                checked={preferences.followUpReminders}
                onToggle={() => togglePref('followUpReminders')}
                label="Toggle follow-up reminders"
              />
            </div>

            <div className="toggle-row">
              <div>
                <div className="toggle-title">Interview Alerts</div>
                <div className="toggle-desc">
                  Show upcoming interview rounds prominently on the dashboard.
                </div>
              </div>
              <ToggleSwitch
                checked={preferences.interviewAlerts}
                onToggle={() => togglePref('interviewAlerts')}
                label="Toggle interview alerts"
              />
            </div>

            <div className="toggle-row">
              <div>
                <div className="toggle-title">Weekly Digest Summary</div>
                <div className="toggle-desc">
                  Prepare a weekly overview of submitted roles and progress.
                </div>
              </div>
              <ToggleSwitch
                checked={preferences.weeklySummary}
                onToggle={() => togglePref('weeklySummary')}
                label="Toggle weekly digest summary"
              />
            </div>
          </div>
        </section>

        <section className="card">
          <div className="card-header">
            <div>
              <h2 className="card-title">Backend API Status</h2>
              <p className="card-subtitle">
                Tests the existing Spring Boot health endpoint at <code>GET /api/health</code>
              </p>
            </div>
          </div>

          <div className="card-body">
            <div className="health-panel">
              <div>
                <div
                  className="toggle-title"
                  style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}
                >
                  <span className={`api-dot ${apiHealth.state}`} />
                  {apiHealth.state === 'online'
                    ? 'Backend Connected'
                    : apiHealth.state === 'offline'
                      ? 'Backend Unreachable'
                      : apiHealth.state === 'checking'
                        ? 'Checking Connection...'
                        : 'Not Checked Yet'}
                </div>
                <div className={`health-status-msg ${apiHealth.state}`}>
                  {apiHealth.message ||
                    'Click "Test Health API" while Spring Boot is running on port 8080.'}
                </div>
              </div>

              <button
                type="button"
                className="btn btn-secondary"
                onClick={onCheckHealth}
                disabled={apiHealth.state === 'checking'}
              >
                {apiHealth.state === 'checking' ? 'Checking...' : 'Test Health API'}
              </button>
            </div>
          </div>
        </section>

        <section className="card">
          <div className="card-header">
            <div>
              <h2 className="card-title">Database Synchronization</h2>
              <p className="card-subtitle">Reload all records directly from MySQL</p>
            </div>
          </div>

          <div
            className="card-body"
            style={{
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
              flexWrap: 'wrap',
              gap: '1rem',
            }}
          >
            <span style={{ color: 'var(--text-secondary)', fontSize: '0.875rem' }}>
              JobTrack automatically persists every create, edit, status change, and delete in
              MySQL.
            </span>
            <button type="button" className="btn btn-secondary btn-sm" onClick={onRefreshData}>
              Reload from Database
            </button>
          </div>
        </section>
      </div>
    </div>
  );
}
