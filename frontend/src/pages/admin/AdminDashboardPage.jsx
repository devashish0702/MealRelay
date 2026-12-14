import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Activity,
  ArrowRight,
  BarChart3,
  Bell,
  Building2,
  ClipboardCheck,
  ShieldCheck,
  Users,
} from 'lucide-react';
import { adminApi } from '../../api/adminApi';
import { notificationsApi } from '../../api/notificationsApi';
import { AppShell } from '../../components/layout';
import {
  AlertBanner,
  Badge,
  Button,
  Card,
  CardHeader,
  EmptyState,
  ProgressBar,
  SegmentedBar,
  SemiGauge,
  Spinner,
  StatCard,
  StatusBadge,
} from '../../components/ui';
import { useAuth } from '../../context/AuthContext';
import { formatDateTime, formatEnumLabel } from '../../utils/formatters';

export function AdminDashboardPage() {
  const { user } = useAuth();
  const [stats, setStats] = useState(null);
  const [pendingOrgs, setPendingOrgs] = useState([]);
  const [pendingVols, setPendingVols] = useState([]);
  const [notifications, setNotifications] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const loadOverview = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [statsRes, orgsRes, volsRes, notifRes] = await Promise.all([
        adminApi.getPlatformStats(),
        adminApi.getPendingVerifications({ targetType: 'ORGANIZATION', page: 0, size: 4 }),
        adminApi.getPendingVerifications({ targetType: 'VOLUNTEER', page: 0, size: 4 }),
        notificationsApi.list({ unreadOnly: false, page: 0, size: 6 }),
      ]);
      setStats(statsRes);
      setPendingOrgs(orgsRes?.content || []);
      setPendingVols(volsRes?.content || []);
      setNotifications(notifRes?.content || []);
    } catch (err) {
      setError(err.message || 'Unable to load platform overview');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadOverview();
  }, [loadOverview]);

  const handleMarkRead = async (id) => {
    try {
      await notificationsApi.markAsRead(id);
      const notifRes = await notificationsApi.list({ unreadOnly: false, page: 0, size: 6 });
      setNotifications(notifRes?.content || []);
    } catch {
      // Non-blocking notification action
    }
  };

  const donationSegments = useMemo(() => {
    if (!stats || !stats.totalDonations) return [];
    const total = stats.totalDonations;
    return [
      { label: 'Completed', value: Math.round((stats.completedDonations / total) * 100), color: '#84cc16' },
      { label: 'Active', value: Math.round((stats.activeDonations / total) * 100), color: '#2563eb' },
      { label: 'Expired', value: Math.round((stats.expiredDonations / total) * 100), color: '#f59e0b' },
      { label: 'Cancelled', value: Math.round((stats.cancelledDonations / total) * 100), color: '#ef4444' },
    ].filter((s) => s.value > 0);
  }, [stats]);

  const rightRail = (
    <Card className="flex h-full flex-col justify-between gap-4">
      <div>
        <CardHeader
          title="Governance Alerts"
          subtitle="Security & verification events"
          action={
            <Link to="/notifications" className="text-xs font-semibold text-ink hover:underline">
              View all
            </Link>
          }
        />
        <div className="mt-4 space-y-2.5">
          {notifications.length === 0 ? (
            <EmptyState
              icon={<Bell className="h-5 w-5" />}
              title="No governance notifications"
              description="OTP lockouts and verification requests appear here."
              className="py-8"
            />
          ) : (
            notifications.map((item) => (
              <div key={item.id} className="rounded-xl border border-line p-3 text-xs">
                <div className="flex items-start justify-between gap-2">
                  <p className="font-semibold text-ink">{item.title}</p>
                  {!item.isRead && (
                    <button
                      type="button"
                      onClick={() => handleMarkRead(item.id)}
                      className="shrink-0 text-[11px] font-semibold text-limebrand-deep hover:underline"
                    >
                      Mark read
                    </button>
                  )}
                </div>
                <p className="mt-1 text-ink-secondary">{item.message}</p>
                <p className="mt-1.5 text-[11px] text-ink-muted">{formatDateTime(item.createdAt)}</p>
              </div>
            ))
          )}
        </div>
      </div>

      <Link
        to="/admin/reports"
        className="flex items-center justify-between rounded-xl border border-line bg-subtle/60 px-3.5 py-2.5 text-xs font-semibold text-ink hover:bg-subtle"
      >
        <span>Open Platform Reports</span>
        <ArrowRight className="h-3.5 w-3.5" />
      </Link>
    </Card>
  );

  return (
    <AppShell
      title={`Welcome, ${user?.fullName || 'Administrator'}`}
      subtitle="Platform governance, verification approvals, and real-time rescue analytics."
      rightRail={rightRail}
      primaryAction={
        <Link to="/admin/verifications">
          <Button variant="obsidian" size="sm" className="h-10 rounded-full px-4" iconLeft={<ShieldCheck className="h-4 w-4" />}>
            Verification Queue
          </Button>
        </Link>
      }
    >
      {error && <AlertBanner tone="danger" title="Failed to load admin statistics" message={error} />}

      {loading ? (
        <Spinner label="Loading platform governance overview..." />
      ) : (
        <>
          <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
            <StatCard
              label="Total Platform Users"
              value={stats?.totalUsers ?? 0}
              subtitle={`${stats?.activeUsers ?? 0} active • ${stats?.suspendedUsers ?? 0} suspended`}
              deltaText={`${stats?.providerUsers ?? 0} Providers • ${stats?.ngoUsers ?? 0} NGOs • ${stats?.volunteerUsers ?? 0} Volunteers`}
              deltaTone="positive"
              icon={<Users className="h-5 w-5" />}
              footer={
                <ProgressBar
                  value={stats?.totalUnitsRescued ?? 0}
                  max={stats?.totalUnitsDonated || 1}
                  leftLabel={`${stats?.totalUnitsRescued ?? 0} units rescued`}
                  rightLabel={`of ${stats?.totalUnitsDonated ?? 0} donated`}
                />
              }
            />

            <Card variant="highlight" className="flex flex-col justify-between gap-4">
              <div>
                <div className="flex items-center justify-between gap-2">
                  <span className="text-xs font-semibold uppercase tracking-wider text-white/80">
                    Trust &amp; Verification
                  </span>
                  <Badge tone="obsidian">{stats?.pendingOrganizations ?? 0} Pending Orgs</Badge>
                </div>
                <h2 className="mt-2 text-xl font-bold text-white">
                  {stats?.verifiedOrganizations ?? 0} Verified Orgs
                </h2>
                <p className="mt-0.5 text-xs text-white/85">
                  {stats?.verifiedVolunteers ?? 0} verified volunteers ({stats?.availableVolunteers ?? 0} available now)
                </p>
              </div>

              <div className="grid grid-cols-2 gap-2 pt-1">
                <Link to="/admin/verifications">
                  <Button variant="obsidian" size="sm" className="w-full" iconLeft={<ShieldCheck className="h-3.5 w-3.5" />}>
                    Review Queue
                  </Button>
                </Link>
                <Link to="/admin/organizations">
                  <Button variant="secondary" size="sm" className="w-full" iconLeft={<Building2 className="h-3.5 w-3.5" />}>
                    Organizations
                  </Button>
                </Link>
              </div>
            </Card>

            <Card className="flex flex-col justify-between gap-4 md:col-span-2 xl:col-span-1">
              <CardHeader
                title="Donation Completion Rate"
                subtitle={`${stats?.totalDonations ?? 0} batches across platform`}
              />
              <SemiGauge
                percentage={Math.round(stats?.completionRatePercent ?? 0)}
                label="Units Rescued"
                caption={`Expiry rate: ${stats?.expiryRatePercent ?? 0}% • ${stats?.verifiedDeliveries ?? 0} verified deliveries`}
              />
              {donationSegments.length > 0 && <SegmentedBar segments={donationSegments} />}
            </Card>
          </div>

          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <Card>
              <p className="text-xs font-medium text-ink-muted">Total Claims</p>
              <p className="mt-1 text-2xl font-bold text-ink tabular-nums">{stats?.totalClaims ?? 0}</p>
              <p className="mt-1 text-xs text-limebrand-deep">{stats?.verifiedClaims ?? 0} verified</p>
            </Card>
            <Card>
              <p className="text-xs font-medium text-ink-muted">Total Deliveries</p>
              <p className="mt-1 text-2xl font-bold text-ink tabular-nums">{stats?.totalDeliveries ?? 0}</p>
              <p className="mt-1 text-xs text-ink-secondary">{stats?.failedDeliveries ?? 0} failed</p>
            </Card>
            <Card>
              <p className="text-xs font-medium text-ink-muted">Organizations</p>
              <p className="mt-1 text-2xl font-bold text-ink tabular-nums">{stats?.totalOrganizations ?? 0}</p>
              <p className="mt-1 text-xs text-dangerbrand">{stats?.rejectedOrganizations ?? 0} rejected</p>
            </Card>
            <Card className="flex flex-col justify-between">
              <div>
                <p className="text-xs font-medium text-ink-muted">Oversight &amp; Reports</p>
                <p className="mt-1 text-sm font-semibold text-ink">Monitoring &amp; Audit</p>
              </div>
              <div className="mt-3 flex gap-2">
                <Link to="/admin/monitoring" className="flex-1">
                  <Button variant="secondary" size="sm" className="w-full" iconLeft={<Activity className="h-3.5 w-3.5" />}>
                    Monitor
                  </Button>
                </Link>
                <Link to="/admin/reports" className="flex-1">
                  <Button variant="obsidian" size="sm" className="w-full" iconLeft={<BarChart3 className="h-3.5 w-3.5" />}>
                    Reports
                  </Button>
                </Link>
              </div>
            </Card>
          </div>

          <div className="grid gap-4 lg:grid-cols-2">
            <Card>
              <CardHeader
                title="Pending Organizations"
                subtitle="Awaiting compliance verification"
                action={
                  <Link to="/admin/verifications">
                    <Button variant="secondary" size="sm" iconRight={<ArrowRight className="h-3.5 w-3.5" />}>
                      Review All
                    </Button>
                  </Link>
                }
              />
              <div className="mt-4 space-y-2.5">
                {pendingOrgs.length === 0 ? (
                  <EmptyState
                    icon={<Building2 className="h-5 w-5" />}
                    title="No pending organizations"
                    description="All organization applications have been reviewed."
                    className="py-8"
                  />
                ) : (
                  pendingOrgs.map((org) => (
                    <div key={org.id} className="flex items-center justify-between gap-2 rounded-xl border border-line p-3 text-xs">
                      <div className="min-w-0">
                        <p className="font-semibold text-ink truncate">{org.name}</p>
                        <p className="text-ink-muted">
                          {formatEnumLabel(org.organizationType)} • {org.city} • {org.registrationOrPermitNumber}
                        </p>
                      </div>
                      <StatusBadge status={org.verificationStatus} />
                    </div>
                  ))
                )}
              </div>
            </Card>

            <Card>
              <CardHeader
                title="Pending Volunteers"
                subtitle="Awaiting background verification"
                action={
                  <Link to="/admin/verifications">
                    <Button variant="secondary" size="sm" iconRight={<ArrowRight className="h-3.5 w-3.5" />}>
                      Review All
                    </Button>
                  </Link>
                }
              />
              <div className="mt-4 space-y-2.5">
                {pendingVols.length === 0 ? (
                  <EmptyState
                    icon={<ClipboardCheck className="h-5 w-5" />}
                    title="No pending volunteers"
                    description="All volunteer profiles have been reviewed."
                    className="py-8"
                  />
                ) : (
                  pendingVols.map((vol) => (
                    <div key={vol.id} className="flex items-center justify-between gap-2 rounded-xl border border-line p-3 text-xs">
                      <div className="min-w-0">
                        <p className="font-semibold text-ink truncate">{vol.fullName}</p>
                        <p className="text-ink-muted">
                          {vol.city || '—'} • {vol.vehicleType ? formatEnumLabel(vol.vehicleType) : 'No vehicle'}
                        </p>
                      </div>
                      <StatusBadge status={vol.verificationStatus} />
                    </div>
                  ))
                )}
              </div>
            </Card>
          </div>
        </>
      )}
    </AppShell>
  );
}
