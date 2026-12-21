import { Suspense, lazy, useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  checkHealth,
  createApplication,
  deleteApplication,
  fetchApplications,
  setUnauthorizedHandler,
  updateApplication,
} from './api/applicationsApi.js';
import { fetchCurrentStudent, updateStudentProfile } from './api/authApi.js';
import { fetchCurrentRecruiter } from './api/recruiterAuthApi.js';
import { setResumeUnauthorizedHandler } from './api/resumeApi.js';
import {
  clearAuthSession,
  getAuthRole,
  getAuthToken,
  setAuthSession,
} from './api/tokenStorage.js';
import { Sidebar } from './components/Sidebar.jsx';
import { TopBar } from './components/TopBar.jsx';
import { EMPTY_PROFILE, formatStatus } from './constants/applicationOptions.js';
import { LoginPage } from './pages/LoginPage.jsx';

// Lazy-load secondary views and portals to keep initial mobile login bundle small
const ApplicationDetailModal = lazy(() =>
  import('./components/ApplicationDetailModal.jsx').then((m) => ({
    default: m.ApplicationDetailModal,
  }))
);
const ApplicationModal = lazy(() =>
  import('./components/ApplicationModal.jsx').then((m) => ({ default: m.ApplicationModal }))
);
const AnalyticsPage = lazy(() =>
  import('./pages/AnalyticsPage.jsx').then((m) => ({ default: m.AnalyticsPage }))
);
const ApplicationsPage = lazy(() =>
  import('./pages/ApplicationsPage.jsx').then((m) => ({ default: m.ApplicationsPage }))
);
const BrowseJobsPage = lazy(() =>
  import('./pages/BrowseJobsPage.jsx').then((m) => ({ default: m.BrowseJobsPage }))
);
const DashboardPage = lazy(() =>
  import('./pages/DashboardPage.jsx').then((m) => ({ default: m.DashboardPage }))
);
const ForgotPasswordPage = lazy(() =>
  import('./pages/ForgotPasswordPage.jsx').then((m) => ({ default: m.ForgotPasswordPage }))
);
const InterviewsPage = lazy(() =>
  import('./pages/InterviewsPage.jsx').then((m) => ({ default: m.InterviewsPage }))
);
const ProfilePage = lazy(() =>
  import('./pages/ProfilePage.jsx').then((m) => ({ default: m.ProfilePage }))
);
const RecruiterDashboardPage = lazy(() =>
  import('./pages/RecruiterDashboardPage.jsx').then((m) => ({
    default: m.RecruiterDashboardPage,
  }))
);
const RecruiterLoginPage = lazy(() =>
  import('./pages/RecruiterLoginPage.jsx').then((m) => ({ default: m.RecruiterLoginPage }))
);
const RecruiterRegisterPage = lazy(() =>
  import('./pages/RecruiterRegisterPage.jsx').then((m) => ({ default: m.RecruiterRegisterPage }))
);
const RegisterPage = lazy(() =>
  import('./pages/RegisterPage.jsx').then((m) => ({ default: m.RegisterPage }))
);
const ResetPasswordPage = lazy(() =>
  import('./pages/ResetPasswordPage.jsx').then((m) => ({ default: m.ResetPasswordPage }))
);
const SettingsPage = lazy(() =>
  import('./pages/SettingsPage.jsx').then((m) => ({ default: m.SettingsPage }))
);

function ViewFallback({ message = 'Loading...' }) {
  return (
    <div className="loading-state" role="status" aria-live="polite" style={{ minHeight: '40vh' }}>
      <div className="spinner" />
      <span>{message}</span>
    </div>
  );
}

function mapStudentToProfile(student) {
  if (!student) {
    return EMPTY_PROFILE;
  }
  return {
    id: student.id ?? null,
    fullName: student.fullName || '',
    email: student.email || '',
    title: student.title || '',
    targetRole: student.targetRole || '',
    preferredLocation: student.preferredLocation || '',
    availability: student.availability || '',
    bio: student.bio || '',
    skills: Array.isArray(student.skills) ? student.skills : [],
    hasResume: Boolean(student.hasResume),
    resumeFileName: student.resumeFileName || null,
    resumeUploadedAt: student.resumeUploadedAt || null,
  };
}

function readInitialResetParams() {
  if (typeof window === 'undefined') {
    return null;
  }
  const params = new URLSearchParams(window.location.search);
  const resetToken = params.get('resetToken');
  if (!resetToken) {
    return null;
  }
  const portalParam = (params.get('portal') || '').trim().toLowerCase();
  const portal = portalParam === 'recruiter' ? 'RECRUITER' : 'STUDENT';
  return { token: resetToken, portal };
}

function App() {
  const initialResetRef = useRef(readInitialResetParams());
  const [resetContext, setResetContext] = useState(() => initialResetRef.current);
  const [forgotPortal, setForgotPortal] = useState('STUDENT');
  const [forgotPrefillEmail, setForgotPrefillEmail] = useState('');

  const [authView, setAuthView] = useState(() => {
    if (initialResetRef.current) {
      return 'reset-password';
    }
    return getAuthToken() ? 'restoring' : 'login';
  });
  const [loginPrefillEmail, setLoginPrefillEmail] = useState('');
  const [loginNotice, setLoginNotice] = useState('');
  const [loginErrorNotice, setLoginErrorNotice] = useState('');

  const [recruiter, setRecruiter] = useState(null);
  const [recruiterPrefillEmail, setRecruiterPrefillEmail] = useState('');
  const [recruiterNotice, setRecruiterNotice] = useState('');
  const [recruiterErrorNotice, setRecruiterErrorNotice] = useState('');

  const authRoleRef = useRef(getAuthRole());

  const [activePage, setActivePage] = useState('dashboard');
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  const [allApplications, setAllApplications] = useState([]);
  const [apiFilteredApplications, setApiFilteredApplications] = useState(null);
  const [profile, setProfile] = useState(EMPTY_PROFILE);

  const [loading, setLoading] = useState(true);
  const [tableLoading, setTableLoading] = useState(false);
  const [error, setError] = useState('');
  const [busyRowId, setBusyRowId] = useState(null);
  const [submittingModal, setSubmittingModal] = useState(false);

  const [searchQuery, setSearchQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [workModeFilter, setWorkModeFilter] = useState('ALL');

  const [isModalOpen, setIsModalOpen] = useState(false);
  const [editingApp, setEditingApp] = useState(null);
  const [selectedApp, setSelectedApp] = useState(null);

  const [toast, setToast] = useState(null);
  const [apiHealth, setApiHealth] = useState({ state: 'idle', message: '' });

  const hasFilterQuery = searchQuery.trim() !== '' || statusFilter !== 'ALL';
  const latestFilterRef = useRef({ searchQuery: '', statusFilter: 'ALL' });
  latestFilterRef.current = { searchQuery, statusFilter };

  const showToast = useCallback((message, type = 'success') => {
    setToast({ message, type });
  }, []);

  useEffect(() => {
    if (!toast) return;
    const timer = setTimeout(() => setToast(null), 3200);
    return () => clearTimeout(timer);
  }, [toast]);

  const checkBackendHealth = useCallback(async () => {
    setApiHealth({ state: 'checking', message: 'Contacting Spring Boot backend...' });
    try {
      const data = await checkHealth();
      setApiHealth({
        state: 'online',
        message: `${data?.service || 'JobTrack API'} is ${data?.status || 'UP'}.`,
      });
    } catch (err) {
      setApiHealth({
        state: 'offline',
        message: err.message || 'Backend unreachable on port 8080.',
      });
    }
  }, []);

  const loadAllApplications = useCallback(async ({ silent = false } = {}) => {
    if (!silent) {
      setLoading(true);
    }
    setError('');
    try {
      const data = await fetchApplications();
      setAllApplications(Array.isArray(data) ? data : []);
      return data;
    } catch (err) {
      setError(
        err.message ||
          'Failed to load job applications. Verify Spring Boot and MySQL are running.'
      );
      return null;
    } finally {
      if (!silent) {
        setLoading(false);
      }
    }
  }, []);

  const refreshActiveFilters = useCallback(async () => {
    const { searchQuery: q, statusFilter: s } = latestFilterRef.current;
    if (q.trim() === '' && s === 'ALL') {
      setApiFilteredApplications(null);
      return;
    }
    setTableLoading(true);
    try {
      const data = await fetchApplications({ search: q, status: s });
      setApiFilteredApplications(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(err.message || 'Failed to refresh filtered applications.');
    } finally {
      setTableLoading(false);
    }
  }, []);

  const refreshAll = useCallback(
    async ({ silent = false } = {}) => {
      await loadAllApplications({ silent });
      await refreshActiveFilters();
    },
    [loadAllApplications, refreshActiveFilters]
  );

  // Register global 401 handler so expired/invalid tokens redirect to matching Login screen
  const handleUnauthorized = useCallback(
    (message) => {
      const lastRole = authRoleRef.current || getAuthRole();
      clearAuthSession();
      authRoleRef.current = null;
      setRecruiter(null);
      setProfile(EMPTY_PROFILE);
      setAllApplications([]);
      setApiFilteredApplications(null);
      setSelectedApp(null);
      setEditingApp(null);
      setIsModalOpen(false);
      setSearchQuery('');
      setStatusFilter('ALL');
      setWorkModeFilter('ALL');

      const errorText = message || 'Your session has expired. Please sign in again.';
      if (lastRole === 'RECRUITER') {
        setRecruiterNotice('');
        setRecruiterErrorNotice(errorText);
        setAuthView('recruiter-login');
      } else {
        setLoginNotice('');
        setLoginErrorNotice(errorText);
        setAuthView('login');
      }
      showToast('Session expired. Please sign in again.', 'error');
    },
    [showToast]
  );

  useEffect(() => {
    setUnauthorizedHandler(handleUnauthorized);
    setResumeUnauthorizedHandler(handleUnauthorized);
    return () => {
      setUnauthorizedHandler(null);
      setResumeUnauthorizedHandler(null);
    };
  }, [handleUnauthorized]);

  // Scrub resetToken from the URL bar once loaded into React state
  useEffect(() => {
    if (initialResetRef.current && typeof window !== 'undefined') {
      const cleanUrl = `${window.location.pathname}${window.location.hash || ''}`;
      window.history.replaceState({}, document.title, cleanUrl);
    }
  }, []);

  // Initial health check and role-based session restoration from stored JWT
  useEffect(() => {
    checkBackendHealth();

    if (initialResetRef.current) {
      return;
    }

    const existingToken = getAuthToken();
    if (!existingToken) {
      return;
    }

    const storedRole = getAuthRole() || 'STUDENT';
    authRoleRef.current = storedRole;
    let cancelled = false;

    if (storedRole === 'RECRUITER') {
      fetchCurrentRecruiter()
        .then((recruiterData) => {
          if (cancelled) return;
          setRecruiter(recruiterData);
          setAuthView('recruiter-app');
        })
        .catch((err) => {
          if (cancelled) return;
          clearAuthSession();
          authRoleRef.current = null;
          if (err?.status !== 401) {
            setRecruiterErrorNotice(err?.message || 'Unable to verify session. Please sign in.');
          }
          setAuthView('recruiter-login');
        });
    } else {
      fetchCurrentStudent()
        .then((student) => {
          if (cancelled) return;
          setProfile(mapStudentToProfile(student));
          setAuthView('app');
        })
        .catch((err) => {
          if (cancelled) return;
          clearAuthSession();
          authRoleRef.current = null;
          if (err?.status !== 401) {
            setLoginErrorNotice(err?.message || 'Unable to verify session. Please sign in.');
          }
          setAuthView('login');
        });
    }

    return () => {
      cancelled = true;
    };
  }, [checkBackendHealth]);

  useEffect(() => {
    if (authView === 'app') {
      loadAllApplications();
    }
  }, [authView, loadAllApplications]);

  // Query backend API whenever search or status filter changes
  useEffect(() => {
    if (authView !== 'app') {
      return undefined;
    }
    if (!hasFilterQuery) {
      setApiFilteredApplications(null);
      setTableLoading(false);
      return undefined;
    }

    const controller = new AbortController();
    const timer = setTimeout(async () => {
      setTableLoading(true);
      setError('');
      try {
        const data = await fetchApplications({
          search: searchQuery,
          status: statusFilter,
          signal: controller.signal,
        });
        setApiFilteredApplications(Array.isArray(data) ? data : []);
      } catch (err) {
        if (err.name === 'AbortError') return;
        setError(err.message || 'Failed to filter applications from backend.');
      } finally {
        if (!controller.signal.aborted) {
          setTableLoading(false);
        }
      }
    }, 220);

    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [authView, searchQuery, statusFilter, hasFilterQuery]);

  const displayedApplications = useMemo(() => {
    const base = hasFilterQuery ? (apiFilteredApplications ?? []) : allApplications;
    if (workModeFilter === 'ALL') {
      return base;
    }
    return base.filter((app) => app.workMode === workModeFilter);
  }, [hasFilterQuery, apiFilteredApplications, allApplications, workModeFilter]);

  const interviewCount = useMemo(
    () => allApplications.filter((app) => app.status === 'INTERVIEW').length,
    [allApplications]
  );

  const openAddModal = () => {
    setEditingApp(null);
    setIsModalOpen(true);
  };

  const openEditModal = (app) => {
    setSelectedApp(null);
    setEditingApp(app);
    setIsModalOpen(true);
  };

  const closeModal = () => {
    if (submittingModal) return;
    setIsModalOpen(false);
    setEditingApp(null);
  };

  const handleSaveApplication = async (formData, editingId) => {
    setSubmittingModal(true);
    try {
      if (editingId !== null) {
        const updated = await updateApplication(editingId, formData);
        await refreshAll({ silent: true });
        setIsModalOpen(false);
        setEditingApp(null);
        showToast(`Updated ${updated.companyName} – ${updated.jobTitle}`, 'success');
      } else {
        const created = await createApplication(formData);
        await refreshAll({ silent: true });
        setIsModalOpen(false);
        setEditingApp(null);
        showToast(`Added ${created.companyName} – ${created.jobTitle}`, 'success');
      }
    } finally {
      setSubmittingModal(false);
    }
  };

  const handleStatusUpdate = async (app, nextStatus) => {
    if (app.status === nextStatus) return;
    setBusyRowId(app.id);
    try {
      const updated = await updateApplication(app.id, {
        ...app,
        status: nextStatus,
      });
      await refreshAll({ silent: true });
      if (selectedApp?.id === app.id) {
        setSelectedApp(updated);
      }
      showToast(
        `${updated.companyName} status updated to ${formatStatus(updated.status)}`,
        'success'
      );
    } catch (err) {
      showToast(err.message || 'Failed to update application status.', 'error');
    } finally {
      setBusyRowId(null);
    }
  };

  const handleDeleteApplication = async (app) => {
    const confirmed = window.confirm(
      `Delete your application to ${app.companyName} (${app.jobTitle}) from the database?`
    );
    if (!confirmed) return;

    setBusyRowId(app.id);
    try {
      await deleteApplication(app.id);
      if (selectedApp?.id === app.id) {
        setSelectedApp(null);
      }
      await refreshAll({ silent: true });
      showToast(`Deleted ${app.companyName} application`, 'success');
    } catch (err) {
      showToast(err.message || 'Failed to delete application.', 'error');
    } finally {
      setBusyRowId(null);
    }
  };

  const handleUpdateProfile = async (nextProfile) => {
    const updatedStudent = await updateStudentProfile(nextProfile);
    const mapped = mapStudentToProfile(updatedStudent);
    setProfile(mapped);
    showToast('Profile saved to your account', 'success');
    return mapped;
  };

  const handleNavigateFromAnalytics = (status) => {
    setStatusFilter(status);
    setActivePage('applications');
  };

  const handleRegisterSuccess = (student) => {
    setLoginPrefillEmail(student?.email || '');
    setLoginErrorNotice('');
    setLoginNotice('Account created successfully. Please sign in to continue.');
    setAuthView('login');
  };

  const handleLoginSuccess = (authData) => {
    if (authData?.token) {
      setAuthSession(authData.token, 'STUDENT');
      authRoleRef.current = 'STUDENT';
    }
    setProfile(mapStudentToProfile(authData?.student));
    setRecruiter(null);
    setLoginNotice('');
    setLoginErrorNotice('');
    setAllApplications([]);
    setApiFilteredApplications(null);
    setActivePage('dashboard');
    setAuthView('app');
  };

  const handleSignOut = () => {
    clearAuthSession();
    authRoleRef.current = null;
    setProfile(EMPTY_PROFILE);
    setAllApplications([]);
    setApiFilteredApplications(null);
    setAuthView('login');
    setLoginNotice('You have signed out.');
    setLoginErrorNotice('');
    setSearchQuery('');
    setStatusFilter('ALL');
    setWorkModeFilter('ALL');
    setSelectedApp(null);
    setEditingApp(null);
    setIsModalOpen(false);
    showToast('Signed out successfully', 'success');
  };

  const handleRecruiterRegisterSuccess = (registeredRecruiter) => {
    setRecruiterPrefillEmail(registeredRecruiter?.email || '');
    setRecruiterErrorNotice('');
    setRecruiterNotice('Recruiter account created successfully. Please sign in.');
    setAuthView('recruiter-login');
  };

  const handleRecruiterLoginSuccess = (authData) => {
    if (authData?.token) {
      setAuthSession(authData.token, authData.role || 'RECRUITER');
      authRoleRef.current = authData.role || 'RECRUITER';
    }
    setAllApplications([]);
    setApiFilteredApplications(null);
    setProfile(EMPTY_PROFILE);
    setRecruiter(authData?.recruiter || null);
    setRecruiterNotice('');
    setRecruiterErrorNotice('');
    setAuthView('recruiter-app');
  };

  const handleVerifyRecruiterSession = async () => {
    try {
      const current = await fetchCurrentRecruiter();
      setRecruiter(current);
      showToast('Recruiter session verified', 'success');
    } catch (err) {
      if (err?.status !== 401) {
        showToast(err?.message || 'Unable to verify recruiter session.', 'error');
      }
    }
  };

  const handleRecruiterSignOut = () => {
    clearAuthSession();
    authRoleRef.current = null;
    setProfile(EMPTY_PROFILE);
    setRecruiter(null);
    setRecruiterNotice('You have signed out.');
    setRecruiterErrorNotice('');
    setAuthView('recruiter-login');
    showToast('Signed out from Recruiter Portal', 'success');
  };

  if (authView === 'restoring') {
    return (
      <div className="auth-form-panel" style={{ minHeight: '100vh' }}>
        <div className="loading-state" role="status" aria-live="polite">
          <div className="spinner" />
          <span>Verifying your session...</span>
        </div>
      </div>
    );
  }

  if (authView === 'login') {
    return (
      <>
        <LoginPage
          initialEmail={loginPrefillEmail}
          successNotice={loginNotice}
          externalError={loginErrorNotice}
          onLoginSuccess={handleLoginSuccess}
          onSwitchToRegister={() => {
            setLoginNotice('');
            setLoginErrorNotice('');
            setAuthView('register');
          }}
          onForgotPassword={(emailValue) => {
            setLoginNotice('');
            setLoginErrorNotice('');
            setForgotPortal('STUDENT');
            setForgotPrefillEmail(emailValue || '');
            setAuthView('forgot-password');
          }}
          onSwitchToRecruiterPortal={() => {
            setRecruiterNotice('');
            setRecruiterErrorNotice('');
            setAuthView('recruiter-login');
          }}
          onNotify={showToast}
        />
        {toast && (
          <div className={`toast ${toast.type}`} role="status" aria-live="polite">
            {toast.message}
          </div>
        )}
      </>
    );
  }

  if (authView === 'register') {
    return (
      <>
        <Suspense fallback={<ViewFallback message="Loading registration..." />}>
          <RegisterPage
            onRegisterSuccess={handleRegisterSuccess}
            onSwitchToLogin={() => setAuthView('login')}
            onNotify={showToast}
          />
        </Suspense>
        {toast && (
          <div className={`toast ${toast.type}`} role="status" aria-live="polite">
            {toast.message}
          </div>
        )}
      </>
    );
  }

  if (authView === 'recruiter-login') {
    return (
      <>
        <Suspense fallback={<ViewFallback message="Loading recruiter portal..." />}>
          <RecruiterLoginPage
            initialEmail={recruiterPrefillEmail}
            successNotice={recruiterNotice}
            externalError={recruiterErrorNotice}
            onLoginSuccess={handleRecruiterLoginSuccess}
            onSwitchToRegister={() => {
              setRecruiterNotice('');
              setRecruiterErrorNotice('');
              setAuthView('recruiter-register');
            }}
            onForgotPassword={(emailValue) => {
              setRecruiterNotice('');
              setRecruiterErrorNotice('');
              setForgotPortal('RECRUITER');
              setForgotPrefillEmail(emailValue || '');
              setAuthView('forgot-password');
            }}
            onSwitchToStudentPortal={() => {
              setLoginNotice('');
              setLoginErrorNotice('');
              setAuthView('login');
            }}
            onNotify={showToast}
          />
        </Suspense>
        {toast && (
          <div className={`toast ${toast.type}`} role="status" aria-live="polite">
            {toast.message}
          </div>
        )}
      </>
    );
  }

  if (authView === 'recruiter-register') {
    return (
      <>
        <Suspense fallback={<ViewFallback message="Loading recruiter registration..." />}>
          <RecruiterRegisterPage
            onRegisterSuccess={handleRecruiterRegisterSuccess}
            onSwitchToLogin={() => setAuthView('recruiter-login')}
            onSwitchToStudentPortal={() => {
              setLoginNotice('');
              setLoginErrorNotice('');
              setAuthView('login');
            }}
            onNotify={showToast}
          />
        </Suspense>
        {toast && (
          <div className={`toast ${toast.type}`} role="status" aria-live="polite">
            {toast.message}
          </div>
        )}
      </>
    );
  }

  if (authView === 'forgot-password') {
    return (
      <>
        <Suspense fallback={<ViewFallback message="Loading password recovery..." />}>
          <ForgotPasswordPage
            portal={forgotPortal}
            initialEmail={forgotPrefillEmail}
            onBackToLogin={() => {
              setAuthView(forgotPortal === 'RECRUITER' ? 'recruiter-login' : 'login');
            }}
            onNotify={showToast}
          />
        </Suspense>
        {toast && (
          <div className={`toast ${toast.type}`} role="status" aria-live="polite">
            {toast.message}
          </div>
        )}
      </>
    );
  }

  if (authView === 'reset-password') {
    const portal = resetContext?.portal || 'STUDENT';
    return (
      <>
        <Suspense fallback={<ViewFallback message="Loading password reset..." />}>
          <ResetPasswordPage
            portal={portal}
            token={resetContext?.token || ''}
            onResetSuccess={(message) => {
              setResetContext(null);
              if (portal === 'RECRUITER') {
                setRecruiterErrorNotice('');
                setRecruiterNotice(message);
                setAuthView('recruiter-login');
              } else {
                setLoginErrorNotice('');
                setLoginNotice(message);
                setAuthView('login');
              }
            }}
            onRequestNewLink={() => {
              setResetContext(null);
              setForgotPortal(portal);
              setForgotPrefillEmail('');
              setAuthView('forgot-password');
            }}
            onBackToLogin={() => {
              setResetContext(null);
              setAuthView(portal === 'RECRUITER' ? 'recruiter-login' : 'login');
            }}
            onNotify={showToast}
          />
        </Suspense>
        {toast && (
          <div className={`toast ${toast.type}`} role="status" aria-live="polite">
            {toast.message}
          </div>
        )}
      </>
    );
  }

  if (authView === 'recruiter-app') {
    return (
      <>
        <Suspense fallback={<ViewFallback message="Loading recruiter dashboard..." />}>
          <RecruiterDashboardPage
            recruiter={recruiter}
            apiHealth={apiHealth}
            onCheckHealth={checkBackendHealth}
            onVerifySession={handleVerifyRecruiterSession}
            onSignOut={handleRecruiterSignOut}
            onNotify={showToast}
          />
        </Suspense>
        {toast && (
          <div className={`toast ${toast.type}`} role="status" aria-live="polite">
            {toast.message}
          </div>
        )}
      </>
    );
  }

  return (
    <div className="app-layout">
      <Sidebar
        activePage={activePage}
        onNavigate={setActivePage}
        onOpenAddModal={openAddModal}
        isOpen={mobileMenuOpen}
        onClose={() => setMobileMenuOpen(false)}
        totalCount={allApplications.length}
        interviewCount={interviewCount}
        profile={profile}
        onSignOut={handleSignOut}
      />

      <div className="main-area">
        <TopBar
          activePage={activePage}
          onOpenMenu={() => setMobileMenuOpen(true)}
          onOpenAddModal={openAddModal}
          apiHealth={apiHealth}
          onCheckHealth={checkBackendHealth}
        />

        <main className="page-content">
          <Suspense fallback={<ViewFallback message="Loading view..." />}>
          {activePage === 'dashboard' && (
            <DashboardPage
              studentName={profile?.fullName}
              applications={allApplications}
              filteredApplications={displayedApplications}
              loading={loading}
              tableLoading={tableLoading}
              error={error}
              busyRowId={busyRowId}
              searchQuery={searchQuery}
              onSearchChange={setSearchQuery}
              statusFilter={statusFilter}
              onStatusFilterChange={setStatusFilter}
              onStatusUpdate={handleStatusUpdate}
              onViewDetails={setSelectedApp}
              onEdit={openEditModal}
              onDelete={handleDeleteApplication}
              onOpenAddModal={openAddModal}
              onRefresh={() => refreshAll()}
              onNavigate={setActivePage}
            />
          )}

          {activePage === 'browse-jobs' && (
            <BrowseJobsPage
              key={profile.id ?? 'guest'}
              profile={profile}
              applications={allApplications}
              onJobApplied={() => refreshAll({ silent: true })}
              onNavigateToApplications={() => setActivePage('applications')}
              onNavigateToProfile={() => setActivePage('profile')}
              onNotify={showToast}
            />
          )}

          {activePage === 'applications' && (
            <ApplicationsPage
              applications={displayedApplications}
              loading={loading || tableLoading}
              error={error}
              busyRowId={busyRowId}
              searchQuery={searchQuery}
              onSearchChange={setSearchQuery}
              statusFilter={statusFilter}
              onStatusFilterChange={setStatusFilter}
              workModeFilter={workModeFilter}
              onWorkModeFilterChange={setWorkModeFilter}
              onStatusUpdate={handleStatusUpdate}
              onViewDetails={setSelectedApp}
              onEdit={openEditModal}
              onDelete={handleDeleteApplication}
              onOpenAddModal={openAddModal}
              onRefresh={() => refreshAll()}
            />
          )}

          {activePage === 'interviews' && (
            <InterviewsPage
              applications={allApplications}
              loading={loading}
              error={error}
              onViewDetails={setSelectedApp}
              onEdit={openEditModal}
              onOpenAddModal={openAddModal}
              onRefresh={() => refreshAll()}
            />
          )}

          {activePage === 'analytics' && (
            <AnalyticsPage
              applications={allApplications}
              loading={loading}
              error={error}
              onSelectStatusFilter={handleNavigateFromAnalytics}
              onRefresh={() => refreshAll()}
            />
          )}

          {activePage === 'profile' && (
            <ProfilePage
              key={profile.id ?? 'guest'}
              profile={profile}
              onUpdateProfile={handleUpdateProfile}
              onProfileLoaded={(loadedStudent) => setProfile(mapStudentToProfile(loadedStudent))}
              onResumeUpdated={(updatedStudent) => setProfile(mapStudentToProfile(updatedStudent))}
              onNotify={showToast}
            />
          )}

          {activePage === 'settings' && (
            <SettingsPage
              apiHealth={apiHealth}
              onCheckHealth={checkBackendHealth}
              onRefreshData={() => {
                refreshAll();
                showToast('Reloaded applications from database', 'success');
              }}
            />
          )}
          </Suspense>
        </main>
      </div>

      {isModalOpen && (
        <Suspense fallback={null}>
          <ApplicationModal
            isOpen={isModalOpen}
            editingApplication={editingApp}
            onClose={closeModal}
            onSave={handleSaveApplication}
            submitting={submittingModal}
          />
        </Suspense>
      )}

      {selectedApp && (
        <Suspense fallback={null}>
          <ApplicationDetailModal
            application={selectedApp}
            onClose={() => setSelectedApp(null)}
            onEdit={openEditModal}
          />
        </Suspense>
      )}

      {toast && (
        <div className={`toast ${toast.type}`} role="status" aria-live="polite">
          {toast.message}
        </div>
      )}
    </div>
  );
}

export default App;
