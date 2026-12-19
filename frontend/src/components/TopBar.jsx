import { MenuIcon, PlusIcon } from './Icons.jsx';

const PAGE_META = {
  dashboard: { title: 'Dashboard', subtitle: 'Overview of your job search pipeline' },
  'browse-jobs': { title: 'Browse Jobs', subtitle: 'Explore published openings from recruiters' },
  applications: { title: 'My Applications', subtitle: 'Search, filter, and review every role' },
  interviews: { title: 'Interviews', subtitle: 'Upcoming rounds and preparation notes' },
  analytics: { title: 'Analytics', subtitle: 'Conversion rates and application trends' },
  profile: { title: 'Profile', subtitle: 'Your target role and candidate details' },
  settings: { title: 'Settings', subtitle: 'Preferences and backend API status' },
};

export function TopBar({ activePage, onOpenMenu, onOpenAddModal, apiHealth, onCheckHealth }) {
  const meta = PAGE_META[activePage] || PAGE_META.dashboard;

  const statusLabel =
    apiHealth.state === 'online'
      ? 'API Online'
      : apiHealth.state === 'offline'
        ? 'API Offline'
        : apiHealth.state === 'checking'
          ? 'Checking...'
          : 'Check API';

  return (
    <header className="topbar">
      <div className="topbar-left">
        <button
          type="button"
          className="menu-toggle-btn"
          onClick={onOpenMenu}
          aria-label="Open navigation menu"
        >
          <MenuIcon size={20} />
        </button>

        <div className="topbar-breadcrumb">
          <span className="topbar-title">{meta.title}</span>
          <span className="topbar-subtitle">{meta.subtitle}</span>
        </div>
      </div>

      <div className="topbar-right">
        <button
          type="button"
          className="api-pill"
          onClick={onCheckHealth}
          title={apiHealth.message || 'Verify Spring Boot /api/health endpoint'}
        >
          <span className={`api-dot ${apiHealth.state}`} />
          <span className="api-pill-text">{statusLabel}</span>
        </button>

        <button type="button" className="btn btn-primary" onClick={onOpenAddModal}>
          <PlusIcon size={16} />
          <span className="topbar-cta-text">Add Application</span>
        </button>
      </div>
    </header>
  );
}
