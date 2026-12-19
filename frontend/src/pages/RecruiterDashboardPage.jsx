import { useCallback, useEffect, useState } from 'react';
import { checkHealth } from '../api/applicationsApi.js';
import { fetchRecruiterInterviews } from '../api/interviewsApi.js';
import { fetchRecruiterAnalytics } from '../api/recruiterAnalyticsApi.js';
import { fetchRecruiterApplicants } from '../api/recruiterApplicantsApi.js';
import { fetchRecruiterJobs } from '../api/recruiterJobsApi.js';
import {
  BriefcaseIcon,
  CalendarIcon,
  ChartIcon,
  CloseIcon,
  DashboardIcon,
  ListIcon,
  MenuIcon,
  RefreshIcon,
  SettingsIcon,
  UserIcon,
} from '../components/Icons.jsx';
import { RecruiterAnalyticsSection } from '../components/RecruiterAnalyticsSection.jsx';
import { RecruiterApplicantsSection } from '../components/RecruiterApplicantsSection.jsx';
import { RecruiterInterviewsSection } from '../components/RecruiterInterviewsSection.jsx';
import { RecruiterJobsSection } from '../components/RecruiterJobsSection.jsx';
import { formatDateTime } from '../constants/applicationOptions.js';

export function RecruiterDashboardPage({
  recruiter,
  apiHealth,
  onCheckHealth,
  onVerifySession,
  onSignOut,
  onNotify,
}) {
  const [activeTab, setActiveTab] = useState('overview');
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [verifying, setVerifying] = useState(false);
  const [healthChecking, setHealthChecking] = useState(false);
  const [healthResult, setHealthResult] = useState(null);

  const [jobs, setJobs] = useState([]);
  const [jobsLoading, setJobsLoading] = useState(true);
  const [jobsError, setJobsError] = useState('');

  const [applicants, setApplicants] = useState([]);
  const [applicantsLoading, setApplicantsLoading] = useState(true);
  const [applicantsError, setApplicantsError] = useState('');
  const [selectedApplicantJobId, setSelectedApplicantJobId] = useState('ALL');
  const [selectedApplicantStatus, setSelectedApplicantStatus] = useState('ALL');

  const [interviews, setInterviews] = useState([]);
  const [interviewsLoading, setInterviewsLoading] = useState(true);
  const [interviewsError, setInterviewsError] = useState('');

  const [analytics, setAnalytics] = useState(null);
  const [analyticsMonths, setAnalyticsMonths] = useState(6);
  const [analyticsLoading, setAnalyticsLoading] = useState(true);
  const [analyticsError, setAnalyticsError] = useState('');

  const loadJobs = useCallback(async ({ silent = false } = {}) => {
    if (!silent) {
      setJobsLoading(true);
    }
    setJobsError('');
    try {
      const data = await fetchRecruiterJobs();
      setJobs(Array.isArray(data) ? data : []);
    } catch (err) {
      if (err?.status !== 401) {
        setJobsError(err?.message || 'Unable to load job postings.');
      }
    } finally {
      if (!silent) {
        setJobsLoading(false);
      }
    }
  }, []);

  const loadApplicants = useCallback(async ({ silent = false } = {}) => {
    if (!silent) {
      setApplicantsLoading(true);
    }
    setApplicantsError('');
    try {
      const data = await fetchRecruiterApplicants();
      setApplicants(Array.isArray(data) ? data : []);
    } catch (err) {
      if (err?.status !== 401) {
        setApplicantsError(err?.message || 'Unable to load applicants.');
      }
    } finally {
      if (!silent) {
        setApplicantsLoading(false);
      }
    }
  }, []);

  const loadInterviews = useCallback(async ({ silent = false } = {}) => {
    if (!silent) {
      setInterviewsLoading(true);
    }
    setInterviewsError('');
    try {
      const data = await fetchRecruiterInterviews();
      setInterviews(Array.isArray(data) ? data : []);
    } catch (err) {
      if (err?.status !== 401) {
        setInterviewsError(err?.message || 'Unable to load interviews.');
      }
    } finally {
      if (!silent) {
        setInterviewsLoading(false);
      }
    }
  }, []);

  const loadAnalytics = useCallback(
    async ({ silent = false, months = analyticsMonths } = {}) => {
      if (!silent) {
        setAnalyticsLoading(true);
      }
      setAnalyticsError('');
      try {
        const data = await fetchRecruiterAnalytics({ months });
        setAnalytics(data || null);
      } catch (err) {
        if (err?.status !== 401) {
          setAnalyticsError(err?.message || 'Unable to load hiring analytics.');
        }
      } finally {
        if (!silent) {
          setAnalyticsLoading(false);
        }
      }
    },
    [analyticsMonths]
  );

  useEffect(() => {
    loadJobs();
    loadApplicants();
    loadInterviews();
  }, [loadJobs, loadApplicants, loadInterviews]);

  useEffect(() => {
    loadAnalytics({ months: analyticsMonths });
  }, [analyticsMonths, loadAnalytics]);

  const navigateToApplicants = useCallback((jobId = 'ALL', status = 'ALL') => {
    setSelectedApplicantJobId(jobId || 'ALL');
    setSelectedApplicantStatus(status || 'ALL');
    setActiveTab('applicants');
  }, []);

  const initials = (recruiter?.fullName || 'RC')
    .split(' ')
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0].toUpperCase())
    .join('');

  const handleVerifyClick = async () => {
    setVerifying(true);
    try {
      await onVerifySession();
    } finally {
      setVerifying(false);
    }
  };

  const handleHealthCheckClick = async () => {
    setHealthChecking(true);
    setHealthResult(null);
    try {
      const data = await checkHealth();
      setHealthResult({
        ok: true,
        service: data?.service || 'JobTrack API',
        status: data?.status || 'UP',
        message: 'API health check succeeded.',
      });
    } catch (err) {
      setHealthResult({
        ok: false,
        message: err?.message || 'Unable to reach GET /api/health. Ensure Spring Boot is running.',
      });
    } finally {
      setHealthChecking(false);
    }
  };

  const navItems = [
    { id: 'overview', label: 'Overview', icon: DashboardIcon },
    { id: 'analytics', label: 'Analytics & Reports', icon: ChartIcon },
    { id: 'jobs', label: 'Job Postings', icon: BriefcaseIcon, badge: jobs.length },
    { id: 'applicants', label: 'Applicants', icon: ListIcon, badge: applicants.length },
    { id: 'interviews', label: 'Interviews', icon: CalendarIcon, badge: interviews.length },
    { id: 'company', label: 'Company Profile', icon: UserIcon },
    { id: 'settings', label: 'Session & API', icon: SettingsIcon },
  ];

  const tabTitles = {
    overview: {
      title: 'Recruiter Dashboard',
      subtitle: `${recruiter?.companyName || 'Company'} hiring workspace`,
    },
    analytics: {
      title: 'Analytics & Reports',
      subtitle: `Live hiring funnel insights for ${recruiter?.companyName || 'your company'}`,
    },
    jobs: {
      title: 'Job Postings',
      subtitle: `Manage open roles for ${recruiter?.companyName || 'your company'}`,
    },
    applicants: {
      title: 'Applicants',
      subtitle: 'Review candidates and update application statuses',
    },
    interviews: {
      title: 'Interviews',
      subtitle: 'Schedule, reschedule, and track applicant interviews',
    },
    company: {
      title: 'Company Profile',
      subtitle: 'Your registered recruiter identity and organization details',
    },
    settings: {
      title: 'Session & API',
      subtitle: 'Verify your role-scoped JWT session and backend health',
    },
  };

  const activeMeta = tabTitles[activeTab] || tabTitles.overview;

  return (
    <div className="app-layout">
      <div
        className={`sidebar-backdrop ${mobileMenuOpen ? 'open' : ''}`}
        onClick={() => setMobileMenuOpen(false)}
        aria-hidden={!mobileMenuOpen}
      />

      <aside
        className={`sidebar ${mobileMenuOpen ? 'open' : ''}`}
        aria-label="Recruiter navigation"
      >
        <div className="sidebar-brand">
          <div className="brand-mark-group">
            <div
              className="brand-logo"
              style={{
                background: 'linear-gradient(135deg, #0f172a 0%, #3730a3 100%)',
              }}
            >
              <BriefcaseIcon size={18} />
            </div>
            <div className="brand-text">
              <span className="brand-name">JobTrack</span>
              <span className="brand-tagline">Recruiter Portal</span>
            </div>
          </div>

          <button
            type="button"
            className="sidebar-close-btn"
            onClick={() => setMobileMenuOpen(false)}
            aria-label="Close navigation menu"
          >
            <CloseIcon size={18} />
          </button>
        </div>

        <nav className="sidebar-nav">
          <div className="sidebar-section-label">Hiring Workspace</div>
          {navItems.map((item) => {
            const Icon = item.icon;
            return (
              <button
                key={item.id}
                type="button"
                className={`nav-item ${activeTab === item.id ? 'active' : ''}`}
                onClick={() => {
                  setActiveTab(item.id);
                  setMobileMenuOpen(false);
                }}
              >
                <span className="nav-icon">
                  <Icon size={18} />
                </span>
                <span>{item.label}</span>
                {typeof item.badge === 'number' && (
                  <span className="nav-badge">{item.badge}</span>
                )}
              </button>
            );
          })}
        </nav>

        <div className="sidebar-footer">
          <div className="sidebar-profile-card" style={{ cursor: 'default' }}>
            <div className="sidebar-avatar">{initials}</div>
            <div className="sidebar-profile-info">
              <div className="sidebar-profile-name">{recruiter?.fullName || 'Recruiter'}</div>
              <div className="sidebar-profile-role">
                {recruiter?.designation || 'Hiring Team'}
              </div>
            </div>
          </div>

          <button
            type="button"
            className="sidebar-signout-btn"
            onClick={() => {
              setMobileMenuOpen(false);
              onSignOut();
            }}
          >
            Sign Out
          </button>
        </div>
      </aside>

      <div className="main-area">
        <header className="topbar">
          <div className="topbar-left">
            <button
              type="button"
              className="menu-toggle-btn"
              onClick={() => setMobileMenuOpen(true)}
              aria-label="Open navigation menu"
            >
              <MenuIcon size={20} />
            </button>

            <div className="topbar-breadcrumb">
              <span className="topbar-title">{activeMeta.title}</span>
              <span className="topbar-subtitle">{activeMeta.subtitle}</span>
            </div>
          </div>

          <div className="topbar-right">
            <span className="badge interview">ROLE: RECRUITER</span>
            <button
              type="button"
              className="api-pill"
              onClick={onCheckHealth}
              title={apiHealth.message || 'Check Spring Boot /api/health'}
            >
              <span className={`api-dot ${apiHealth.state}`} />
              <span className="api-pill-text">
                {apiHealth.state === 'online'
                  ? 'API Online'
                  : apiHealth.state === 'offline'
                    ? 'API Offline'
                    : apiHealth.state === 'checking'
                      ? 'Checking...'
                      : 'Check API'}
              </span>
            </button>
          </div>
        </header>

        <main className="page-content">
          {activeTab === 'overview' && (
            <div className="dashboard-stack">
              <div className="page-header">
                <div>
                  <h1 className="page-heading">
                    Welcome back, {recruiter?.fullName?.split(' ')[0] || 'Recruiter'}!
                  </h1>
                  <p className="page-subheading">
                    {recruiter?.designation} at {recruiter?.companyName} · Authenticated with a
                    role-scoped JWT session.
                  </p>
                </div>

                <div style={{ display: 'flex', gap: '0.6rem', flexWrap: 'wrap' }}>
                  <button
                    type="button"
                    className="btn btn-primary"
                    onClick={handleHealthCheckClick}
                    disabled={healthChecking}
                  >
                    {healthChecking && <span className="spinner spinner-sm" aria-hidden="true" />}
                    <span>{healthChecking ? 'Checking API...' : 'API Health Check'}</span>
                  </button>

                  <button
                    type="button"
                    className="btn btn-secondary"
                    onClick={handleVerifyClick}
                    disabled={verifying}
                  >
                    <RefreshIcon size={15} />
                    <span>{verifying ? 'Verifying...' : 'Verify Session'}</span>
                  </button>
                </div>
              </div>

              {healthResult && (
                <div
                  className={healthResult.ok ? 'auth-success-banner' : 'form-error-banner'}
                  role={healthResult.ok ? 'status' : 'alert'}
                  style={{
                    marginBottom: 0,
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'space-between',
                    flexWrap: 'wrap',
                    gap: '0.5rem',
                  }}
                >
                  {healthResult.ok ? (
                    <span>
                      <strong>{healthResult.message}</strong> Service:{' '}
                      <strong>{healthResult.service}</strong> · Status:{' '}
                      <strong>{healthResult.status}</strong> (<code>GET /api/health</code>)
                    </span>
                  ) : (
                    <span>
                      <strong>API health check failed:</strong> {healthResult.message}
                    </span>
                  )}
                  <button
                    type="button"
                    className="icon-btn"
                    onClick={() => setHealthResult(null)}
                    aria-label="Dismiss health check result"
                  >
                    <CloseIcon size={15} />
                  </button>
                </div>
              )}

              <RecruiterAnalyticsSection
                analytics={analytics}
                loading={analyticsLoading}
                error={analyticsError}
                months={analyticsMonths}
                onChangeMonths={setAnalyticsMonths}
                onRefresh={() => loadAnalytics({ months: analyticsMonths })}
                onNavigateToJobs={() => setActiveTab('jobs')}
                onNavigateToApplicants={navigateToApplicants}
                compact
              />

              <section className="card">
                <div className="card-header">
                  <div>
                    <h2 className="card-title">Recruiter Account Summary</h2>
                    <p className="card-subtitle">
                      Loaded directly from <code>GET /api/recruiter/auth/me</code>
                    </p>
                  </div>
                  <span className="badge offer">Authenticated</span>
                </div>
                <div className="card-body">
                  <div className="recruiter-info-grid">
                    <div>
                      <div className="detail-item-label">Full Name</div>
                      <div className="detail-item-value">{recruiter?.fullName || '—'}</div>
                    </div>
                    <div>
                      <div className="detail-item-label">Work Email</div>
                      <div className="detail-item-value">{recruiter?.email || '—'}</div>
                    </div>
                    <div>
                      <div className="detail-item-label">Company Name</div>
                      <div className="detail-item-value">{recruiter?.companyName || '—'}</div>
                    </div>
                    <div>
                      <div className="detail-item-label">Designation</div>
                      <div className="detail-item-value">{recruiter?.designation || '—'}</div>
                    </div>
                  </div>
                </div>
              </section>

              <section className="recruiter-placeholder-grid" aria-label="Recruiter modules">
                <article
                  className="card recruiter-feature-card"
                  style={{ cursor: 'pointer' }}
                  onClick={() => setActiveTab('jobs')}
                >
                  <div className="stat-icon blue">
                    <BriefcaseIcon size={20} />
                  </div>
                  <h3>Job Postings</h3>
                  <p>
                    {jobsLoading
                      ? 'Loading your job postings...'
                      : `${jobs.length} posting${jobs.length === 1 ? '' : 's'} tracked · ${jobs.filter((j) => j.status === 'PUBLISHED').length} published.`}
                  </p>
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    style={{ alignSelf: 'flex-start' }}
                    onClick={(event) => {
                      event.stopPropagation();
                      setActiveTab('jobs');
                    }}
                  >
                    Manage Job Postings
                  </button>
                </article>

                <article
                  className="card recruiter-feature-card"
                  style={{ cursor: 'pointer' }}
                  onClick={() => navigateToApplicants('ALL', 'ALL')}
                >
                  <div className="stat-icon indigo">
                    <ListIcon size={20} />
                  </div>
                  <h3>Applicants</h3>
                  <p>
                    {applicantsLoading
                      ? 'Loading candidate applications...'
                      : `${applicants.length} applicant${applicants.length === 1 ? '' : 's'} across your jobs · ${applicants.filter((a) => a.status === 'SHORTLISTED').length} shortlisted.`}
                  </p>
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    style={{ alignSelf: 'flex-start' }}
                    onClick={(event) => {
                      event.stopPropagation();
                      navigateToApplicants('ALL', 'ALL');
                    }}
                  >
                    Review Applicants
                  </button>
                </article>

                <article
                  className="card recruiter-feature-card"
                  style={{ cursor: 'pointer' }}
                  onClick={() => setActiveTab('interviews')}
                >
                  <div className="stat-icon emerald">
                    <CalendarIcon size={20} />
                  </div>
                  <h3>Interview Scheduling</h3>
                  <p>
                    {interviewsLoading
                      ? 'Loading interviews...'
                      : `${interviews.filter((i) => i.status === 'SCHEDULED' || i.status === 'RESCHEDULED').length} upcoming · ${interviews.filter((i) => i.status === 'COMPLETED').length} completed.`}
                  </p>
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    style={{ alignSelf: 'flex-start' }}
                    onClick={(event) => {
                      event.stopPropagation();
                      setActiveTab('interviews');
                    }}
                  >
                    Manage Interviews
                  </button>
                </article>
              </section>
            </div>
          )}

          {activeTab === 'analytics' && (
            <RecruiterAnalyticsSection
              analytics={analytics}
              loading={analyticsLoading}
              error={analyticsError}
              months={analyticsMonths}
              onChangeMonths={setAnalyticsMonths}
              onRefresh={() => loadAnalytics({ months: analyticsMonths })}
              onNavigateToJobs={() => setActiveTab('jobs')}
              onNavigateToApplicants={navigateToApplicants}
            />
          )}

          {activeTab === 'jobs' && (
            <RecruiterJobsSection
              recruiter={recruiter}
              allJobs={jobs}
              loadingAll={jobsLoading}
              errorAll={jobsError}
              onJobsChanged={async (opts) => {
                await loadJobs(opts);
                await loadAnalytics({ silent: true, months: analyticsMonths });
              }}
              onViewApplicants={(job) => navigateToApplicants(String(job.id), 'ALL')}
              onNotify={onNotify}
            />
          )}

          {activeTab === 'applicants' && (
            <RecruiterApplicantsSection
              jobs={jobs}
              allApplicants={applicants}
              loadingAll={applicantsLoading}
              errorAll={applicantsError}
              initialJobId={selectedApplicantJobId}
              initialStatus={selectedApplicantStatus}
              onApplicantsChanged={async (opts) => {
                await loadApplicants(opts);
                await loadAnalytics({ silent: true, months: analyticsMonths });
              }}
              onInterviewScheduled={async () => {
                await loadInterviews({ silent: true });
                await loadAnalytics({ silent: true, months: analyticsMonths });
              }}
              onNotify={onNotify}
            />
          )}

          {activeTab === 'interviews' && (
            <RecruiterInterviewsSection
              interviews={interviews}
              applicants={applicants}
              loading={interviewsLoading}
              error={interviewsError}
              onRefresh={async (opts) => {
                await loadInterviews(opts);
                await loadApplicants({ silent: true });
                await loadAnalytics({ silent: true, months: analyticsMonths });
              }}
              onNotify={onNotify}
            />
          )}

          {activeTab === 'company' && (
            <div className="dashboard-stack">
              <div className="page-header">
                <div>
                  <h1 className="page-heading">Company Profile</h1>
                  <p className="page-subheading">
                    Registered recruiter details stored securely in MySQL.
                  </p>
                </div>
              </div>

              <section className="card">
                <div className="card-body">
                  <div className="recruiter-info-grid">
                    <div>
                      <div className="detail-item-label">Recruiter ID</div>
                      <div className="detail-item-value">#{recruiter?.id ?? '—'}</div>
                    </div>
                    <div>
                      <div className="detail-item-label">Account Role</div>
                      <div className="detail-item-value">
                        <span className="badge interview">RECRUITER</span>
                      </div>
                    </div>
                    <div>
                      <div className="detail-item-label">Full Name</div>
                      <div className="detail-item-value">{recruiter?.fullName || '—'}</div>
                    </div>
                    <div>
                      <div className="detail-item-label">Work Email</div>
                      <div className="detail-item-value">{recruiter?.email || '—'}</div>
                    </div>
                    <div>
                      <div className="detail-item-label">Company Name</div>
                      <div className="detail-item-value">{recruiter?.companyName || '—'}</div>
                    </div>
                    <div>
                      <div className="detail-item-label">Designation</div>
                      <div className="detail-item-value">{recruiter?.designation || '—'}</div>
                    </div>
                    <div>
                      <div className="detail-item-label">Registered On</div>
                      <div className="detail-item-value">
                        {formatDateTime(recruiter?.createdAt)}
                      </div>
                    </div>
                  </div>
                </div>
              </section>
            </div>
          )}

          {activeTab === 'settings' && (
            <div className="dashboard-stack">
              <div className="page-header">
                <div>
                  <h1 className="page-heading">Session &amp; API</h1>
                  <p className="page-subheading">
                    Check your active JWT session and Spring Boot API availability.
                  </p>
                </div>
              </div>

              <div className="settings-stack">
                <section className="card">
                  <div className="card-header">
                    <div>
                      <h2 className="card-title">JWT Session Verification</h2>
                      <p className="card-subtitle">
                        Calls protected <code>GET /api/recruiter/auth/me</code>
                      </p>
                    </div>
                  </div>
                  <div className="card-body">
                    <div className="health-panel">
                      <span className="health-status-msg online">
                        Active role-scoped RECRUITER session in tab storage.
                      </span>
                      <button
                        type="button"
                        className="btn btn-secondary"
                        onClick={handleVerifyClick}
                        disabled={verifying}
                      >
                        {verifying ? 'Verifying...' : 'Verify Session'}
                      </button>
                    </div>
                  </div>
                </section>

                <section className="card">
                  <div className="card-header">
                    <div>
                      <h2 className="card-title">Backend Health API</h2>
                      <p className="card-subtitle">
                        Calls public <code>GET /api/health</code>
                      </p>
                    </div>
                  </div>
                  <div className="card-body">
                    <div className="health-panel">
                      <span className={`health-status-msg ${apiHealth.state}`}>
                        {apiHealth.message || 'Click "Test Health API" to check Spring Boot.'}
                      </span>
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
              </div>
            </div>
          )}
        </main>
      </div>
    </div>
  );
}
