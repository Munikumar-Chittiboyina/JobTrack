import {
  BriefcaseIcon,
  CalendarIcon,
  ChartIcon,
  CloseIcon,
  DashboardIcon,
  ListIcon,
  PlusCircleIcon,
  SettingsIcon,
  UserIcon,
} from './Icons.jsx';

export function Sidebar({
  activePage,
  onNavigate,
  onOpenAddModal,
  isOpen,
  onClose,
  totalCount,
  interviewCount,
  profile,
  onSignOut,
}) {
  const mainNav = [
    { id: 'dashboard', label: 'Dashboard', icon: DashboardIcon },
    { id: 'browse-jobs', label: 'Browse Jobs', icon: BriefcaseIcon },
    { id: 'applications', label: 'My Applications', icon: ListIcon, badge: totalCount },
    { id: 'add-application', label: 'Add Application', icon: PlusCircleIcon, action: 'add' },
    { id: 'interviews', label: 'Interviews', icon: CalendarIcon, badge: interviewCount },
    { id: 'analytics', label: 'Analytics', icon: ChartIcon },
  ];

  const accountNav = [
    { id: 'profile', label: 'Profile', icon: UserIcon },
    { id: 'settings', label: 'Settings', icon: SettingsIcon },
  ];

  const displayName = profile.fullName || 'Student';
  const displayRole = profile.title || profile.targetRole || 'Student Account';

  const initials = displayName
    .split(' ')
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0].toUpperCase())
    .join('');

  const handleItemClick = (item) => {
    if (item.action === 'add') {
      onOpenAddModal();
      onClose();
      return;
    }
    onNavigate(item.id);
    onClose();
  };

  return (
    <>
      <div
        className={`sidebar-backdrop ${isOpen ? 'open' : ''}`}
        onClick={onClose}
        aria-hidden={!isOpen}
      />

      <aside className={`sidebar ${isOpen ? 'open' : ''}`} aria-label="Primary navigation">
        <div className="sidebar-brand">
          <div className="brand-mark-group">
            <div className="brand-logo">
              <BriefcaseIcon size={18} />
            </div>
            <div className="brand-text">
              <span className="brand-name">JobTrack</span>
              <span className="brand-tagline">Application Tracker</span>
            </div>
          </div>

          <button
            type="button"
            className="sidebar-close-btn"
            onClick={onClose}
            aria-label="Close navigation menu"
          >
            <CloseIcon size={18} />
          </button>
        </div>

        <nav className="sidebar-nav">
          <div className="sidebar-section-label">Workspace</div>
          {mainNav.map((item) => {
            const Icon = item.icon;
            const isActive = activePage === item.id;
            return (
              <button
                key={item.id}
                type="button"
                className={`nav-item ${isActive ? 'active' : ''} ${item.action === 'add' ? 'nav-item-add' : ''}`}
                onClick={() => handleItemClick(item)}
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

          <div className="sidebar-section-label" style={{ marginTop: '1rem' }}>
            Account
          </div>
          {accountNav.map((item) => {
            const Icon = item.icon;
            const isActive = activePage === item.id;
            return (
              <button
                key={item.id}
                type="button"
                className={`nav-item ${isActive ? 'active' : ''}`}
                onClick={() => handleItemClick(item)}
              >
                <span className="nav-icon">
                  <Icon size={18} />
                </span>
                <span>{item.label}</span>
              </button>
            );
          })}
        </nav>

        <div className="sidebar-footer">
          <button
            type="button"
            className="sidebar-profile-card"
            onClick={() => {
              onNavigate('profile');
              onClose();
            }}
          >
            <div className="sidebar-avatar">{initials || 'JT'}</div>
            <div className="sidebar-profile-info">
              <div className="sidebar-profile-name">{displayName}</div>
              <div className="sidebar-profile-role">{displayRole}</div>
            </div>
          </button>

          {onSignOut && (
            <button
              type="button"
              className="sidebar-signout-btn"
              onClick={() => {
                onClose();
                onSignOut();
              }}
            >
              Sign Out
            </button>
          )}
        </div>
      </aside>
    </>
  );
}
