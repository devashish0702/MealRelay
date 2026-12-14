import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  ArrowRight,
  Bell,
  Building2,
  ClipboardCheck,
  PackagePlus,
  Plus,
  Utensils,
} from 'lucide-react';
import { donationsApi } from '../../api/donationsApi';
import { notificationsApi } from '../../api/notificationsApi';
import { organizationsApi } from '../../api/organizationsApi';
import { AppShell } from '../../components/layout';
import {
  AlertBanner,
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
import { formatDateTime } from '../../utils/formatters';

export function ProviderDashboardPage() {
  const { user } = useAuth();
  const [donationsPage, setDonationsPage] = useState(null);
  const [orgs, setOrgs] = useState([]);
  const [notifications, setNotifications] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [searchTerm, setSearchTerm] = useState('');

  const loadDashboard = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [donData, orgData, notifData] = await Promise.all([
        donationsApi.getMyDonations({ page: 0, size: 50, sortBy: 'createdAt', sortDir: 'desc' }),
        organizationsApi.getMy(),
        notificationsApi.list({ unreadOnly: false, page: 0, size: 5 }),
      ]);
      setDonationsPage(donData);
      setOrgs(orgData || []);
      setNotifications(notifData?.content || []);
    } catch (err) {
      setError(err.message || 'Failed to load provider dashboard');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadDashboard();
  }, [loadDashboard]);

  const handleMarkNotificationRead = async (id) => {
    try {
      await notificationsApi.markAsRead(id);
      setNotifications((prev) => prev.map((n) => (n.id === id ? { ...n, isRead: true } : n)));
    } catch {
      // Keep UI responsive
    }
  };

  const donations = useMemo(() => donationsPage?.content || [], [donationsPage]);
  const filteredDonations = useMemo(() => {
    const q = searchTerm.trim().toLowerCase();
    if (!q) return donations.slice(0, 6);
    return donations
      .filter(
        (d) =>
          d.foodName?.toLowerCase().includes(q) ||
          d.city?.toLowerCase().includes(q) ||
          d.status?.toLowerCase().includes(q)
      )
      .slice(0, 6);
  }, [donations, searchTerm]);

  const metrics = useMemo(() => {
    const totalDonations = donationsPage?.totalElements ?? donations.length;
    const activeCount = donations.filter((d) =>
      ['AVAILABLE', 'PARTIALLY_CLAIMED', 'FULLY_CLAIMED'].includes(d.status)
    ).length;
    const completedCount = donations.filter((d) => d.status === 'COMPLETED').length;
    const totalUnits = donations.reduce((acc, d) => acc + (d.totalQuantity || 0), 0);
    const availableUnits = donations.reduce((acc, d) => acc + (d.availableQuantity || 0), 0);
    const claimedUnits = Math.max(0, totalUnits - availableUnits);
    const claimRatePct = totalUnits > 0 ? Math.round((claimedUnits / totalUnits) * 100) : 0;

    const statusCount = (s) => donations.filter((d) => d.status === s).length;
    const segDenom = donations.length || 1;
    const segments = [
      { label: 'Available', value: Math.round((statusCount('AVAILABLE') / segDenom) * 100), color: '#84cc16' },
      {
        label: 'Partial',
        value: Math.round((statusCount('PARTIALLY_CLAIMED') / segDenom) * 100),
        color: '#f59e0b',
      },
      {
        label: 'Claimed/Done',
        value: Math.round(((statusCount('FULLY_CLAIMED') + statusCount('COMPLETED')) / segDenom) * 100),
        color: '#2563eb',
      },
    ].filter((s) => s.value > 0);

    return {
      totalDonations,
      activeCount,
      completedCount,
      totalUnits,
      availableUnits,
      claimedUnits,
      claimRatePct,
      segments,
    };
  }, [donations, donationsPage]);

  const primaryOrg = orgs[0]?.organization;
  const isVerified = primaryOrg?.verificationStatus === 'VERIFIED';

  const rightRail = (
    <Card className="flex h-full flex-col justify-between gap-4">
      <div>
        <CardHeader
          title="Recent Activity"
          subtitle="Claims & delivery updates"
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
              title="No recent notifications"
              description="Alerts arrive here when NGOs claim batches or volunteers pick up food."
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
                      onClick={() => handleMarkNotificationRead(item.id)}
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

      <Link to="/claims/incoming">
        <Button variant="obsidian" className="w-full rounded-full" iconLeft={<ClipboardCheck className="h-4 w-4" />}>
          Review Incoming Claims
        </Button>
      </Link>
    </Card>
  );

  return (
    <AppShell
      title={`Welcome, ${user?.fullName || 'Provider'}`}
      subtitle="Monitor surplus listings, incoming NGO claims, and pickup readiness."
      searchQuery={searchTerm}
      onSearchChange={setSearchTerm}
      rightRail={rightRail}
      primaryAction={
        <Link to="/donations/new">
          <Button variant="obsidian" size="sm" className="h-10 rounded-full px-4" iconLeft={<Plus className="h-4 w-4" />}>
            Publish Donation
          </Button>
        </Link>
      }
    >
      {error && <AlertBanner tone="danger" message={error} />}

      {primaryOrg && primaryOrg.verificationStatus !== 'VERIFIED' && (
        <AlertBanner
          tone="warning"
          title={`Organization verification: ${primaryOrg.verificationStatus}`}
          message={
            primaryOrg.rejectionReason ||
            'Admin approval is required before publishing new donations. You can review or update your organization profile.'
          }
        />
      )}

      {loading ? (
        <Spinner label="Loading provider overview..." />
      ) : (
        <>
          {/* Reference 1 Bento KPI Row */}
          <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
            <StatCard
              label="Total Donations Listed"
              value={metrics.totalDonations}
              subtitle={`${metrics.activeCount} active • ${metrics.completedCount} completed`}
              deltaText={`${metrics.claimedUnits} of ${metrics.totalUnits} units claimed`}
              deltaTone={metrics.claimedUnits > 0 ? 'positive' : 'warning'}
              icon={<Utensils className="h-5 w-5" />}
              footer={
                <ProgressBar
                  value={metrics.claimedUnits}
                  max={metrics.totalUnits || 1}
                  leftLabel={`${metrics.claimRatePct}% claimed`}
                  rightLabel={`${metrics.availableUnits} remaining`}
                />
              }
            />

            <Card variant="highlight" className="flex flex-col justify-between gap-4">
              <div>
                <div className="flex items-center justify-between gap-2">
                  <span className="text-xs font-semibold uppercase tracking-wider text-white/80">
                    Provider Organization
                  </span>
                  {primaryOrg && <StatusBadge status={primaryOrg.verificationStatus} />}
                </div>
                <h2 className="mt-2 text-xl font-bold text-white truncate">
                  {primaryOrg?.name || 'No Organization'}
                </h2>
                <p className="mt-0.5 text-xs text-white/85">
                  {primaryOrg ? `${primaryOrg.city} • ${primaryOrg.providerSubtype}` : 'Set up your kitchen profile'}
                </p>
              </div>

              <div className="grid grid-cols-2 gap-2 pt-1">
                <Link to="/donations/new">
                  <Button
                    variant="obsidian"
                    size="sm"
                    disabled={!isVerified}
                    className="w-full"
                    iconLeft={<PackagePlus className="h-3.5 w-3.5" />}
                  >
                    New Batch
                  </Button>
                </Link>
                <Link to="/organizations">
                  <Button variant="secondary" size="sm" className="w-full" iconLeft={<Building2 className="h-3.5 w-3.5" />}>
                    Org Profile
                  </Button>
                </Link>
              </div>
            </Card>

            <Card className="flex flex-col justify-between gap-4 md:col-span-2 xl:col-span-1">
              <CardHeader title="Claim Utilization" subtitle="Ratio of claimed vs total units" />
              <SemiGauge
                percentage={metrics.claimRatePct}
                label="Units Claimed"
                caption={
                  metrics.segments.length > 0
                    ? 'Distribution across active and completed batches'
                    : 'Publish donations to see status distribution'
                }
              />
              {metrics.segments.length > 0 && <SegmentedBar segments={metrics.segments} />}
            </Card>
          </div>

          {/* Reference 1 Bottom List Card */}
          <Card>
            <CardHeader
              title="Recent Donations"
              subtitle="Click any batch to view claims, approve requests, or issue Pickup OTPs"
              action={
                <Link to="/donations">
                  <Button variant="secondary" size="sm" iconRight={<ArrowRight className="h-3.5 w-3.5" />}>
                    Manage All
                  </Button>
                </Link>
              }
            />

            <div className="mt-4">
              {filteredDonations.length === 0 ? (
                <EmptyState
                  icon={<PackagePlus className="h-6 w-6" />}
                  title={searchTerm ? 'No donations match your search' : 'No donations published yet'}
                  description={
                    searchTerm
                      ? 'Try clearing your search filter.'
                      : 'Publish your first surplus food batch so verified NGOs nearby can claim it.'
                  }
                  action={
                    !searchTerm && (
                      <Link to="/donations/new">
                        <Button variant="obsidian" size="sm" iconLeft={<Plus className="h-4 w-4" />}>
                          Publish Donation
                        </Button>
                      </Link>
                    )
                  }
                />
              ) : (
                <div className="divide-y divide-line">
                  {filteredDonations.map((donation) => (
                    <Link
                      key={donation.id}
                      to={`/donations/${donation.id}`}
                      className="flex flex-wrap items-center justify-between gap-3 py-3.5 transition hover:bg-subtle/50 rounded-xl px-2 -mx-2"
                    >
                      <div className="min-w-0">
                        <p className="text-sm font-semibold text-ink truncate">{donation.foodName}</p>
                        <p className="mt-0.5 text-xs text-ink-muted">
                          {donation.city} • Expires {formatDateTime(donation.expiryAt)}
                        </p>
                      </div>
                      <div className="flex items-center gap-3">
                        <div className="text-right text-xs tabular-nums">
                          <p className="font-semibold text-ink">
                            {donation.availableQuantity}/{donation.totalQuantity} {donation.quantityUnit}
                          </p>
                          <p className="text-ink-muted">available</p>
                        </div>
                        <StatusBadge status={donation.status} />
                      </div>
                    </Link>
                  ))}
                </div>
              )}
            </div>
          </Card>
        </>
      )}
    </AppShell>
  );
}
