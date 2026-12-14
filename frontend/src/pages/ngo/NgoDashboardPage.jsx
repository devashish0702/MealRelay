import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  ArrowRight,
  Bell,
  Building2,
  ClipboardCheck,
  Compass,
  PackageCheck,
  Truck,
} from 'lucide-react';
import { claimsApi } from '../../api/claimsApi';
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

export function NgoDashboardPage() {
  const { user } = useAuth();
  const [orgs, setOrgs] = useState([]);
  const [claimsPage, setClaimsPage] = useState(null);
  const [discoverPage, setDiscoverPage] = useState(null);
  const [notifications, setNotifications] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [searchTerm, setSearchTerm] = useState('');

  const loadDashboard = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [orgData, claimData, notifData] = await Promise.all([
        organizationsApi.getMy(),
        claimsApi.getMyClaims({ page: 0, size: 50 }),
        notificationsApi.list({ unreadOnly: false, page: 0, size: 5 }),
      ]);
      const orgList = orgData || [];
      setOrgs(orgList);
      setClaimsPage(claimData);
      setNotifications(notifData?.content || []);

      const hasVerifiedNgo = orgList.some((m) => m.organization?.verificationStatus === 'VERIFIED');
      if (hasVerifiedNgo) {
        const available = await donationsApi.discover({
          page: 0,
          size: 4,
          sortBy: 'expiryAt',
          sortDir: 'asc',
        });
        setDiscoverPage(available);
      } else {
        setDiscoverPage(null);
      }
    } catch (err) {
      setError(err.message || 'Unable to load NGO dashboard');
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

  const claims = useMemo(() => claimsPage?.content || [], [claimsPage]);
  const primaryOrg = orgs[0]?.organization;
  const isVerified = orgs.some((m) => m.organization?.verificationStatus === 'VERIFIED');

  const metrics = useMemo(() => {
    const totalClaims = claimsPage?.totalElements ?? claims.length;
    const activeClaims = claims.filter((c) =>
      ['PENDING_APPROVAL', 'CLAIMED', 'VOLUNTEER_ASSIGNED', 'PICKED_UP', 'DELIVERED'].includes(c.status)
    ).length;
    const verifiedClaims = claims.filter((c) => c.status === 'VERIFIED').length;
    const nonCancelledClaims = claims.filter((c) => !['CANCELLED', 'REJECTED', 'EXPIRED'].includes(c.status)).length;
    const rescuedUnits = claims
      .filter((c) => c.status === 'VERIFIED')
      .reduce((acc, c) => acc + (c.claimedQuantity || 0), 0);
    const completionPct =
      nonCancelledClaims > 0 ? Math.round((verifiedClaims / nonCancelledClaims) * 100) : 0;

    const segDenom = claims.length || 1;
    const inTransit = claims.filter((c) => ['VOLUNTEER_ASSIGNED', 'PICKED_UP', 'DELIVERED'].includes(c.status)).length;
    const pending = claims.filter((c) => ['PENDING_APPROVAL', 'CLAIMED'].includes(c.status)).length;
    const segments = [
      { label: 'Verified', value: Math.round((verifiedClaims / segDenom) * 100), color: '#84cc16' },
      { label: 'In Transit', value: Math.round((inTransit / segDenom) * 100), color: '#2563eb' },
      { label: 'Pending', value: Math.round((pending / segDenom) * 100), color: '#f59e0b' },
    ].filter((s) => s.value > 0);

    return {
      totalClaims,
      activeClaims,
      verifiedClaims,
      nonCancelledClaims,
      rescuedUnits,
      completionPct,
      segments,
    };
  }, [claims, claimsPage]);

  const filteredClaims = useMemo(() => {
    const q = searchTerm.trim().toLowerCase();
    const list = q
      ? claims.filter(
          (c) =>
            c.foodName?.toLowerCase().includes(q) ||
            c.providerOrgName?.toLowerCase().includes(q) ||
            c.status?.toLowerCase().includes(q)
        )
      : claims;
    return list.slice(0, 5);
  }, [claims, searchTerm]);

  const rightRail = (
    <Card className="flex h-full flex-col justify-between gap-4">
      <div>
        <CardHeader
          title="Recent Activity"
          subtitle="Claim approvals & transit updates"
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
              title="No recent alerts"
              description="Approval decisions, volunteer assignments, and delivery arrivals appear here."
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

      <Link to="/deliveries/active">
        <Button variant="obsidian" className="w-full rounded-full" iconLeft={<Truck className="h-4 w-4" />}>
          Track Active Deliveries
        </Button>
      </Link>
    </Card>
  );

  return (
    <AppShell
      title={`Welcome, ${user?.fullName || 'NGO Coordinator'}`}
      subtitle="Discover nearby surplus food, claim portions safely, and verify incoming deliveries."
      searchQuery={searchTerm}
      onSearchChange={setSearchTerm}
      rightRail={rightRail}
      primaryAction={
        isVerified ? (
          <Link to="/discover">
            <Button variant="obsidian" size="sm" className="h-10 rounded-full px-4" iconLeft={<Compass className="h-4 w-4" />}>
              Discover Food
            </Button>
          </Link>
        ) : null
      }
    >
      {error && <AlertBanner tone="danger" message={error} />}

      {primaryOrg && primaryOrg.verificationStatus !== 'VERIFIED' && (
        <AlertBanner
          tone="warning"
          title={`NGO verification status: ${primaryOrg.verificationStatus}`}
          message={
            primaryOrg.rejectionReason ||
            'Only verified NGOs can discover and claim donations. An Admin must verify your organization first.'
          }
        />
      )}

      {loading ? (
        <Spinner label="Loading NGO workspace..." />
      ) : (
        <>
          <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
            <StatCard
              label="Total Claims Placed"
              value={metrics.totalClaims}
              subtitle={`${metrics.activeClaims} active • ${metrics.verifiedClaims} verified`}
              deltaText={`${metrics.rescuedUnits} units verified received`}
              deltaTone={metrics.rescuedUnits > 0 ? 'positive' : 'warning'}
              icon={<PackageCheck className="h-5 w-5" />}
              footer={
                <ProgressBar
                  value={metrics.verifiedClaims}
                  max={metrics.nonCancelledClaims || 1}
                  leftLabel={`${metrics.completionPct}% verified`}
                  rightLabel={`${metrics.activeClaims} active`}
                />
              }
            />

            <Card variant="highlight" className="flex flex-col justify-between gap-4">
              <div>
                <div className="flex items-center justify-between gap-2">
                  <span className="text-xs font-semibold uppercase tracking-wider text-white/80">
                    NGO Organization
                  </span>
                  {primaryOrg && <StatusBadge status={primaryOrg.verificationStatus} />}
                </div>
                <h2 className="mt-2 text-xl font-bold text-white truncate">
                  {primaryOrg?.name || 'No Organization'}
                </h2>
                <p className="mt-0.5 text-xs text-white/85">
                  {primaryOrg
                    ? `${primaryOrg.city} • Capacity ${primaryOrg.beneficiaryCapacity ?? '—'}`
                    : 'Manage organization profile'}
                </p>
              </div>

              <div className="grid grid-cols-2 gap-2 pt-1">
                <Link to={isVerified ? '/discover' : '/organizations'}>
                  <Button
                    variant="obsidian"
                    size="sm"
                    disabled={!isVerified}
                    className="w-full"
                    iconLeft={<Compass className="h-3.5 w-3.5" />}
                  >
                    Discover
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
              <CardHeader title="Delivery Verification Rate" subtitle="Share of active/past claims verified" />
              <SemiGauge
                percentage={metrics.completionPct}
                label="Verified Claims"
                caption={
                  metrics.segments.length > 0
                    ? 'Breakdown across verified, in-transit, and pending claims'
                    : 'Claim surplus batches to see tracking breakdown'
                }
              />
              {metrics.segments.length > 0 && <SegmentedBar segments={metrics.segments} />}
            </Card>
          </div>

          {isVerified && discoverPage?.content?.length > 0 && (
            <Card>
              <CardHeader
                title="Expiring Soonest Nearby"
                subtitle="Active surplus donations sorted by upcoming expiry"
                action={
                  <Link to="/discover">
                    <Button variant="secondary" size="sm" iconRight={<ArrowRight className="h-3.5 w-3.5" />}>
                      Browse All ({discoverPage.totalElements})
                    </Button>
                  </Link>
                }
              />
              <div className="mt-4 grid gap-3 sm:grid-cols-2">
                {discoverPage.content.map((don) => (
                  <Link
                    key={don.id}
                    to={`/discover/${don.id}`}
                    className="rounded-xl border border-line p-3.5 transition hover:border-line-strong hover:bg-subtle/40"
                  >
                    <div className="flex items-start justify-between gap-2">
                      <p className="text-sm font-semibold text-ink">{don.foodName}</p>
                      <StatusBadge status={don.status} />
                    </div>
                    <p className="mt-1 text-xs text-ink-muted">
                      {don.providerOrgName} • {don.city}
                    </p>
                    <div className="mt-2.5 flex items-center justify-between text-xs tabular-nums">
                      <span className="font-semibold text-limebrand-deep">
                        {don.availableQuantity} {don.quantityUnit} available
                      </span>
                      <span className="text-ink-muted">Expires {formatDateTime(don.expiryAt)}</span>
                    </div>
                  </Link>
                ))}
              </div>
            </Card>
          )}

          <Card>
            <CardHeader
              title="Recent Claims"
              subtitle="Track claim approvals, volunteer status, and delivery handoffs"
              action={
                <Link to="/claims">
                  <Button variant="secondary" size="sm" iconRight={<ArrowRight className="h-3.5 w-3.5" />}>
                    All Claims
                  </Button>
                </Link>
              }
            />

            <div className="mt-4">
              {filteredClaims.length === 0 ? (
                <EmptyState
                  icon={<ClipboardCheck className="h-6 w-6" />}
                  title={searchTerm ? 'No claims match your search' : 'No claims placed yet'}
                  description={
                    isVerified
                      ? 'Discover active food batches and claim full or partial quantities.'
                      : 'Once your NGO organization is verified by Admin, you can claim food batches.'
                  }
                  action={
                    isVerified && (
                      <Link to="/discover">
                        <Button variant="obsidian" size="sm" iconLeft={<Compass className="h-4 w-4" />}>
                          Discover Surplus Food
                        </Button>
                      </Link>
                    )
                  }
                />
              ) : (
                <div className="divide-y divide-line">
                  {filteredClaims.map((claim) => (
                    <div key={claim.id} className="flex flex-wrap items-center justify-between gap-3 py-3.5">
                      <div>
                        <p className="text-sm font-semibold text-ink">{claim.foodName}</p>
                        <p className="mt-0.5 text-xs text-ink-muted">
                          {claim.providerOrgName} • Claimed {claim.claimedQuantity} units •{' '}
                          {formatDateTime(claim.claimedAt)}
                        </p>
                      </div>
                      <div className="flex items-center gap-2">
                        <StatusBadge status={claim.status} />
                        {claim.deliveryStatus && <StatusBadge status={claim.deliveryStatus} />}
                      </div>
                    </div>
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
