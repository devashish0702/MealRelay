import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Bell, CheckCircle2, Compass, PackagePlus, ShieldCheck, Truck } from 'lucide-react';
import { notificationsApi } from '../api/notificationsApi';
import { AppShell } from '../components/layout';
import {
  AlertBanner,
  Button,
  Card,
  CardHeader,
  EmptyState,
  ProgressBar,
  SemiGauge,
  StatusBadge,
} from '../components/ui';
import { useAuth } from '../context/AuthContext';

export function DashboardShellPage() {
  const { user, refreshCurrentUser } = useAuth();
  const [unreadCount, setUnreadCount] = useState(0);
  const [recentNotifications, setRecentNotifications] = useState([]);
  const [syncing, setSyncing] = useState(false);

  const loadWorkspaceMeta = useCallback(async () => {
    setSyncing(true);
    try {
      const [countRes, listRes] = await Promise.all([
        notificationsApi.unreadCount(),
        notificationsApi.list({ unreadOnly: false, page: 0, size: 4 }),
      ]);
      setUnreadCount(countRes?.unreadCount || 0);
      setRecentNotifications(listRes?.content || []);
    } catch {
      // Errors handled silently on initial shell check
    } finally {
      setSyncing(false);
    }
  }, []);

  useEffect(() => {
    loadWorkspaceMeta();
  }, [loadWorkspaceMeta]);

  const primaryOrg = user?.organizations?.[0];
  const volunteerProfile = user?.volunteerProfile;
  const verificationStatus =
    primaryOrg?.verificationStatus ||
    volunteerProfile?.verificationStatus ||
    (user?.role === 'ADMIN' ? 'VERIFIED' : 'PENDING');

  const readinessPercent =
    verificationStatus === 'VERIFIED' ? 100 : verificationStatus === 'PENDING' ? 60 : 35;

  const roleNextStep = {
    PROVIDER: { label: 'My Donations', to: '/donations', icon: PackagePlus },
    NGO: { label: 'Discover Food', to: '/discover', icon: Compass },
    VOLUNTEER: { label: 'Open Tasks', to: '/tasks', icon: Truck },
    ADMIN: { label: 'Verifications', to: '/admin/verifications', icon: ShieldCheck },
  }[user?.role] || { label: 'Notifications', to: '/notifications', icon: Bell };

  const NextIcon = roleNextStep.icon;

  const rightRail = (
    <Card className="flex h-full flex-col justify-between gap-4">
      <div>
        <CardHeader
          title="Recent Activity"
          subtitle="Live in-app alerts from your account"
          action={<StatusBadge status={unreadCount > 0 ? 'PENDING' : 'ACTIVE'} />}
        />
        <div className="mt-4 space-y-2.5">
          {recentNotifications.length === 0 ? (
            <EmptyState
              icon={<Bell className="h-5 w-5" />}
              title="No activity yet"
              description="Workflow notifications from claims, volunteers, and deliveries will appear here."
              className="py-8"
            />
          ) : (
            recentNotifications.map((item) => (
              <div key={item.id} className="rounded-xl border border-line p-3 text-xs">
                <div className="flex items-center justify-between gap-2">
                  <span className="font-semibold text-ink">{item.title}</span>
                  {!item.isRead && <span className="h-2 w-2 rounded-full bg-limebrand" />}
                </div>
                <p className="mt-1 text-ink-secondary">{item.message}</p>
              </div>
            ))
          )}
        </div>
      </div>

      <Link to={roleNextStep.to}>
        <Button variant="obsidian" className="w-full rounded-full" iconLeft={<NextIcon className="h-4 w-4" />}>
          Open {roleNextStep.label}
        </Button>
      </Link>
    </Card>
  );

  return (
    <AppShell
      title={`Welcome, ${user?.fullName || 'Member'}`}
      subtitle="Shared MealRelay workspace shell, design tokens, and live account state."
      rightRail={rightRail}
      primaryAction={
        <Link to={roleNextStep.to}>
          <Button variant="obsidian" size="sm" className="h-10 rounded-full px-4" iconLeft={<NextIcon className="h-3.5 w-3.5" />}>
            {roleNextStep.label}
          </Button>
        </Link>
      }
    >
      {verificationStatus !== 'VERIFIED' && (
        <AlertBanner
          tone="warning"
          title={`Verification status: ${verificationStatus}`}
          message="An Admin must verify your organization or volunteer profile before live rescue actions are unlocked."
        />
      )}

      {/* Bento Grid matching Reference 1 & Reference 3 */}
      <div className="grid gap-4 lg:grid-cols-3">
        <Card variant="highlight" className="flex flex-col justify-between">
          <div>
            <p className="text-xs font-semibold uppercase tracking-wider text-white/80">Active Role</p>
            <h2 className="mt-1.5 text-2xl font-bold text-white">{user?.role}</h2>
            <p className="mt-1 text-xs text-white/85">
              {primaryOrg
                ? `${primaryOrg.name} (${primaryOrg.organizationType})`
                : volunteerProfile
                  ? `${volunteerProfile.city} • ${volunteerProfile.vehicleType}`
                  : user?.email}
            </p>
          </div>
          <div className="mt-5 flex items-center justify-between border-t border-white/20 pt-3 text-xs text-white/90">
            <span>Status: {verificationStatus}</span>
            <button
              type="button"
              onClick={async () => {
                await refreshCurrentUser();
                await loadWorkspaceMeta();
              }}
              className="font-semibold underline underline-offset-2 hover:text-white"
            >
              {syncing ? 'Refreshing...' : 'Refresh'}
            </button>
          </div>
        </Card>

        <Card className="flex flex-col justify-between">
          <CardHeader title="Account Readiness" subtitle="Onboarding & verification check" />
          <div className="mt-4">
            <ProgressBar
              value={readinessPercent}
              max={100}
              leftLabel={`${readinessPercent}% ready`}
              rightLabel={verificationStatus}
            />
          </div>
        </Card>

        <Card className="flex flex-col items-center justify-center">
          <SemiGauge
            percentage={readinessPercent}
            label="Profile Status"
            caption="Live check from GET /api/v1/auth/me"
          />
        </Card>
      </div>

      {/* Reference 3 Starter Action Cards */}
      <div className="grid gap-4 md:grid-cols-3">
        <Card className="flex flex-col justify-between gap-3">
          <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-limebrand-soft text-limebrand-deep">
            <CheckCircle2 className="h-5 w-5" />
          </div>
          <div>
            <h3 className="text-sm font-semibold text-ink">In-Memory JWT Session</h3>
            <p className="mt-1 text-xs text-ink-muted">
              Tokens stay strictly in React memory with silent `/auth/refresh` rotation.
            </p>
          </div>
        </Card>

        <Card className="flex flex-col justify-between gap-3">
          <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-amberbrand-soft text-amberbrand">
            <Bell className="h-5 w-5" />
          </div>
          <div>
            <h3 className="text-sm font-semibold text-ink">Unread Alerts: {unreadCount}</h3>
            <p className="mt-1 text-xs text-ink-muted">
              Real-time unread count synced with `/api/v1/notifications/unread-count`.
            </p>
          </div>
        </Card>

        <Card className="flex flex-col justify-between gap-3">
          <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-bluebrand-soft text-bluebrand">
            <NextIcon className="h-5 w-5" />
          </div>
          <div>
            <h3 className="text-sm font-semibold text-ink">Next Step Ready</h3>
            <p className="mt-1 text-xs text-ink-muted">
              Role-specific workflow modules connect cleanly into this shell layout.
            </p>
          </div>
        </Card>
      </div>
    </AppShell>
  );
}
