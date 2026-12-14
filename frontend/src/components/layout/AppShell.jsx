import { useCallback, useEffect, useMemo, useState } from 'react';
import { NavLink, useNavigate } from 'react-router-dom';
import {
  Activity,
  BarChart3,
  Bell,
  Building2,
  CheckCheck,
  ChevronsLeft,
  ChevronsRight,
  ClipboardCheck,
  Compass,
  LayoutDashboard,
  LogOut,
  Menu,
  PackagePlus,
  RefreshCw,
  ShieldCheck,
  Truck,
  UserCog,
  Users,
  X,
} from 'lucide-react';
import { notificationsApi } from '../../api/notificationsApi';
import { useAuth } from '../../context/AuthContext';
import { AlertBanner, Button, SearchInput, StatusBadge } from '../ui';
import { BrandMark } from './BrandMark';

const ROLE_NAV_CONFIG = {
  PROVIDER: [
    { to: '/dashboard', label: 'Overview', icon: LayoutDashboard },
    { to: '/donations', label: 'My Donations', icon: PackagePlus },
    { to: '/claims/incoming', label: 'Incoming Claims', icon: ClipboardCheck },
    { to: '/organizations', label: 'Organization', icon: Building2 },
    { to: '/notifications', label: 'Notifications', icon: Bell, showUnread: true },
  ],
  NGO: [
    { to: '/dashboard', label: 'Overview', icon: LayoutDashboard },
    { to: '/discover', label: 'Discover Food', icon: Compass },
    { to: '/claims', label: 'My Claims', icon: ClipboardCheck },
    { to: '/deliveries/active', label: 'Active Deliveries', icon: Truck },
    { to: '/organizations', label: 'Organization', icon: Building2 },
    { to: '/notifications', label: 'Notifications', icon: Bell, showUnread: true },
  ],
  VOLUNTEER: [
    { to: '/dashboard', label: 'Overview', icon: LayoutDashboard },
    { to: '/tasks', label: 'Open Tasks', icon: Compass },
    { to: '/deliveries', label: 'My Deliveries', icon: Truck },
    { to: '/volunteer/profile', label: 'Profile', icon: UserCog },
    { to: '/notifications', label: 'Notifications', icon: Bell, showUnread: true },
  ],
  ADMIN: [
    { to: '/dashboard', label: 'Overview', icon: LayoutDashboard },
    { to: '/admin/verifications', label: 'Verifications', icon: ShieldCheck },
    { to: '/admin/users', label: 'Users', icon: Users },
    { to: '/admin/organizations', label: 'Organizations', icon: Building2 },
    { to: '/admin/monitoring', label: 'Monitor', icon: Activity },
    { to: '/admin/reports', label: 'Reports', icon: BarChart3 },
    { to: '/notifications', label: 'Notifications', icon: Bell, showUnread: true },
  ],
};

export function AppShell({
  children,
  title,
  subtitle,
  primaryAction = null,
  actions = null,
  rightRail = null,
  searchQuery = '',
  onSearchChange = null,
}) {
  const { user, logout, refreshCurrentUser } = useAuth();
  const navigate = useNavigate();

  const [collapsed, setCollapsed] = useState(false);
  const [mobileSidebarOpen, setMobileSidebarOpen] = useState(false);
  const [notifOpen, setNotifOpen] = useState(false);
  const [unreadCount, setUnreadCount] = useState(0);
  const [recentNotifs, setRecentNotifs] = useState([]);
  const [notifLoading, setNotifLoading] = useState(false);
  const [notifError, setNotifError] = useState(null);
  const [localSearch, setLocalSearch] = useState(searchQuery);

  const navItems = useMemo(() => ROLE_NAV_CONFIG[user?.role] || ROLE_NAV_CONFIG.PROVIDER, [user?.role]);

  const loadNotificationsSummary = useCallback(async () => {
    try {
      const [countRes, listRes] = await Promise.all([
        notificationsApi.unreadCount(),
        notificationsApi.list({ unreadOnly: false, page: 0, size: 5 }),
      ]);
      setUnreadCount(countRes?.unreadCount || 0);
      setRecentNotifs(listRes?.content || []);
      setNotifError(null);
    } catch (err) {
      setNotifError(err.message || 'Unable to load notifications');
    }
  }, []);

  useEffect(() => {
    loadNotificationsSummary();
  }, [loadNotificationsSummary]);

  const handleToggleNotifPanel = async () => {
    const next = !notifOpen;
    setNotifOpen(next);
    if (next) {
      setNotifLoading(true);
      await loadNotificationsSummary();
      setNotifLoading(false);
    }
  };

  const handleMarkSingleRead = async (notifId) => {
    try {
      await notificationsApi.markAsRead(notifId);
      await loadNotificationsSummary();
    } catch (err) {
      setNotifError(err.message);
    }
  };

  const handleMarkAllRead = async () => {
    try {
      await notificationsApi.markAllAsRead();
      await loadNotificationsSummary();
    } catch (err) {
      setNotifError(err.message);
    }
  };

  const handleSearchInput = (e) => {
    const value = e.target.value;
    setLocalSearch(value);
    if (onSearchChange) {
      onSearchChange(value);
    }
  };

  const handleLogout = async () => {
    await logout();
    navigate('/login');
  };

  const verificationStatus =
    user?.organizations?.[0]?.verificationStatus ||
    user?.volunteerProfile?.verificationStatus ||
    (user?.role === 'ADMIN' ? 'VERIFIED' : 'PENDING');

  const initials = (user?.fullName || 'MR')
    .split(' ')
    .map((part) => part[0])
    .join('')
    .slice(0, 2)
    .toUpperCase();

  const renderSidebarBody = (isMobile = false) => (
    <div className="flex h-full flex-col justify-between p-4">
      <div className="space-y-5">
        <div className="flex items-center justify-between px-1.5">
          <BrandMark showText={!collapsed || isMobile} />
          {isMobile && (
            <button
              type="button"
              onClick={() => setMobileSidebarOpen(false)}
              aria-label="Close sidebar"
              className="rounded-lg p-1.5 text-ink-muted hover:bg-subtle hover:text-ink"
            >
              <X className="h-4 w-4" />
            </button>
          )}
        </div>

        <nav className="space-y-1" aria-label="Workspace navigation">
          {navItems.map((item) => {
            const Icon = item.icon;
            return (
              <NavLink
                key={item.to}
                to={item.to}
                onClick={() => setMobileSidebarOpen(false)}
                title={collapsed && !isMobile ? item.label : undefined}
                className={({ isActive }) =>
                  `group flex items-center justify-between rounded-xl px-3 py-2.5 text-sm font-medium transition ${
                    isActive
                      ? 'bg-subtle text-ink font-semibold'
                      : 'text-ink-secondary hover:bg-subtle/70 hover:text-ink'
                  }`
                }
              >
                <span className="flex items-center gap-3 min-w-0">
                  <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
                  {(!collapsed || isMobile) && <span className="truncate">{item.label}</span>}
                </span>
                {item.showUnread && unreadCount > 0 && (!collapsed || isMobile) && (
                  <span className="ml-2 inline-flex h-5 min-w-5 items-center justify-center rounded-full bg-ink px-1.5 text-[11px] font-semibold text-white tabular-nums">
                    {unreadCount}
                  </span>
                )}
              </NavLink>
            );
          })}
        </nav>
      </div>

      <div className="space-y-3">
        {(!collapsed || isMobile) && (
          <div className="rounded-2xl border border-line bg-subtle/60 p-3.5">
            <div className="flex items-center justify-between gap-2">
              <span className="text-xs font-semibold text-ink">Verification</span>
              <StatusBadge status={verificationStatus} />
            </div>
            <p className="mt-1.5 text-[11px] leading-relaxed text-ink-muted">
              {verificationStatus === 'VERIFIED'
                ? 'Your account is verified for live MealRelay rescue actions.'
                : 'Admin verification unlocks publishing, claiming, and deliveries.'}
            </p>
            <Button
              variant="obsidian"
              size="sm"
              className="mt-3 w-full rounded-xl"
              onClick={refreshCurrentUser}
            >
              Sync Account Status
            </Button>
          </div>
        )}

        {!isMobile && (
          <button
            type="button"
            onClick={() => setCollapsed((prev) => !prev)}
            className="flex w-full items-center justify-center gap-2 rounded-xl px-3 py-2 text-xs font-medium text-ink-secondary transition hover:bg-subtle hover:text-ink"
          >
            {collapsed ? (
              <ChevronsRight className="h-4 w-4" aria-hidden="true" />
            ) : (
              <>
                <ChevronsLeft className="h-4 w-4" aria-hidden="true" />
                <span>Collapse sidebar</span>
              </>
            )}
          </button>
        )}
      </div>
    </div>
  );

  return (
    <div className="min-h-screen bg-[#e5e7eb]/60 p-0 sm:p-3 lg:p-5">
      <div className="mx-auto flex min-h-[calc(100vh-2.5rem)] max-w-[1440px] overflow-hidden bg-canvas sm:rounded-3xl sm:border sm:border-line sm:shadow-card">
        {/* Desktop Sidebar */}
        <aside
          className={`hidden shrink-0 border-r border-line bg-surface transition-all duration-200 lg:block ${
            collapsed ? 'w-[76px]' : 'w-[244px]'
          }`}
        >
          {renderSidebarBody(false)}
        </aside>

        {/* Mobile Sidebar Drawer */}
        {mobileSidebarOpen && (
          <div className="fixed inset-0 z-50 flex lg:hidden">
            <div
              className="fixed inset-0 bg-ink/35 backdrop-blur-[1px]"
              onClick={() => setMobileSidebarOpen(false)}
            />
            <aside className="relative z-10 h-full w-64 bg-surface shadow-float">
              {renderSidebarBody(true)}
            </aside>
          </div>
        )}

        {/* Main Column */}
        <div className="flex min-w-0 flex-1 flex-col">
          {/* Reference 1 Top Utility Bar */}
          <header className="sticky top-0 z-30 flex flex-wrap items-center justify-between gap-3 border-b border-line bg-canvas/90 px-4 py-3.5 backdrop-blur-sm sm:px-6">
            <div className="flex items-center gap-3 flex-1 min-w-[200px] max-w-md">
              <button
                type="button"
                onClick={() => setMobileSidebarOpen(true)}
                aria-label="Open navigation"
                className="inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-line bg-surface text-ink lg:hidden"
              >
                <Menu className="h-4 w-4" />
              </button>
              <SearchInput
                value={onSearchChange ? searchQuery : localSearch}
                onChange={handleSearchInput}
                onClear={() => {
                  setLocalSearch('');
                  onSearchChange?.('');
                }}
                placeholder="Quick search workspace..."
                className="w-full"
              />
            </div>

            <div className="flex items-center gap-2 sm:gap-2.5">
              {/* Notifications Bell + Popover */}
              <div className="relative">
                <button
                  type="button"
                  onClick={handleToggleNotifPanel}
                  aria-label="Toggle notifications"
                  className="relative inline-flex h-10 w-10 items-center justify-center rounded-full border border-line bg-surface text-ink-secondary transition hover:text-ink"
                >
                  <Bell className="h-4 w-4" />
                  {unreadCount > 0 && (
                    <span className="absolute -right-0.5 -top-0.5 flex h-4 min-w-4 items-center justify-center rounded-full bg-ink px-1 text-[10px] font-bold text-white tabular-nums">
                      {unreadCount}
                    </span>
                  )}
                </button>

                {notifOpen && (
                  <div className="absolute right-0 mt-2 w-80 rounded-2xl border border-line bg-surface p-4 shadow-float z-50">
                    <div className="flex items-center justify-between border-b border-line pb-2.5">
                      <span className="text-sm font-semibold text-ink">Notifications</span>
                      <button
                        type="button"
                        onClick={handleMarkAllRead}
                        className="inline-flex items-center gap-1 text-xs font-medium text-ink-secondary hover:text-ink"
                      >
                        <CheckCheck className="h-3.5 w-3.5" />
                        <span>Mark all read</span>
                      </button>
                    </div>
                    <div className="mt-2.5 max-h-72 space-y-2 overflow-y-auto">
                      {notifError && <AlertBanner tone="warning" message={notifError} />}
                      {notifLoading ? (
                        <p className="py-4 text-center text-xs text-ink-muted">Refreshing...</p>
                      ) : recentNotifs.length === 0 ? (
                        <p className="py-4 text-center text-xs text-ink-muted">No notifications yet.</p>
                      ) : (
                        recentNotifs.map((item) => (
                          <div
                            key={item.id}
                            className={`rounded-xl border p-2.5 text-xs ${
                              item.isRead ? 'border-line bg-surface' : 'border-limebrand/35 bg-limebrand-soft/40'
                            }`}
                          >
                            <div className="flex items-start justify-between gap-2">
                              <p className="font-semibold text-ink">{item.title}</p>
                              {!item.isRead && (
                                <button
                                  type="button"
                                  onClick={() => handleMarkSingleRead(item.id)}
                                  className="shrink-0 text-[11px] font-semibold text-limebrand-deep hover:underline"
                                >
                                  Read
                                </button>
                              )}
                            </div>
                            <p className="mt-0.5 text-ink-secondary line-clamp-2">{item.message}</p>
                          </div>
                        ))
                      )}
                    </div>
                  </div>
                )}
              </div>

              <button
                type="button"
                onClick={refreshCurrentUser}
                aria-label="Sync session"
                title="Refresh account details"
                className="inline-flex h-10 w-10 items-center justify-center rounded-full border border-line bg-surface text-ink-secondary transition hover:text-ink"
              >
                <RefreshCw className="h-4 w-4" />
              </button>

              {/* Profile Pill */}
              <div className="hidden items-center gap-2.5 rounded-full border border-line bg-surface py-1 pl-1.5 pr-3 sm:flex">
                <div className="flex h-7 w-7 items-center justify-center rounded-full bg-ink text-xs font-bold text-white">
                  {initials}
                </div>
                <div className="leading-tight">
                  <p className="text-xs font-semibold text-ink">{user?.fullName || 'Account'}</p>
                  <p className="text-[11px] text-ink-muted">{user?.role}</p>
                </div>
              </div>

              {primaryAction}

              <Button
                variant="secondary"
                size="sm"
                onClick={handleLogout}
                iconLeft={<LogOut className="h-3.5 w-3.5" />}
                className="h-10 rounded-full px-3.5"
              >
                <span className="hidden sm:inline">Sign out</span>
              </Button>
            </div>
          </header>

          {/* Content + Optional Right Rail (Reference 3 pattern) */}
          <div className="flex flex-1 flex-col gap-5 p-4 sm:p-6 xl:flex-row">
            <div className="min-w-0 flex-1 space-y-5">
              {(title || subtitle || actions) && (
                <div className="flex flex-wrap items-end justify-between gap-3">
                  <div>
                    {title && <h1 className="text-2xl font-bold tracking-tight text-ink">{title}</h1>}
                    {subtitle && <p className="mt-1 text-sm text-ink-secondary">{subtitle}</p>}
                  </div>
                  {actions && <div className="flex flex-wrap items-center gap-2">{actions}</div>}
                </div>
              )}
              {children}
            </div>

            {rightRail && (
              <aside className="w-full shrink-0 xl:w-[300px]">{rightRail}</aside>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
