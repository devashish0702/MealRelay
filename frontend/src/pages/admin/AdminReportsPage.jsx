import { useCallback, useEffect, useMemo, useState } from 'react';
import { BarChart3, Download, RefreshCw } from 'lucide-react';
import { adminApi } from '../../api/adminApi';
import { AppShell } from '../../components/layout';
import {
  AlertBanner,
  Button,
  Card,
  CardHeader,
  ProgressBar,
  SegmentedBar,
  Spinner,
} from '../../components/ui';

export function AdminReportsPage() {
  const [stats, setStats] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [feedback, setFeedback] = useState(null);

  const loadStats = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await adminApi.getPlatformStats();
      setStats(res);
    } catch (err) {
      setError(err.message || 'Unable to load platform report data');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadStats();
  }, [loadStats]);

  const userMixSegments = useMemo(() => {
    if (!stats || !stats.totalUsers) return [];
    const total = stats.totalUsers;
    return [
      { label: 'Providers', value: Math.round((stats.providerUsers / total) * 100), color: '#84cc16' },
      { label: 'NGOs', value: Math.round((stats.ngoUsers / total) * 100), color: '#2563eb' },
      { label: 'Volunteers', value: Math.round((stats.volunteerUsers / total) * 100), color: '#f59e0b' },
    ].filter((s) => s.value > 0);
  }, [stats]);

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

  const handleExportCsv = () => {
    if (!stats) return;
    const rows = [
      ['Metric', 'Value'],
      ...Object.entries(stats).map(([key, value]) => [key, String(value ?? 0)]),
    ];
    const csv = rows.map((r) => r.join(',')).join('\n');
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = 'mealrelay-platform-report.csv';
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    URL.revokeObjectURL(url);
    setFeedback('Downloaded MealRelay platform summary CSV report.');
  };

  return (
    <AppShell
      title="Platform Reports"
      subtitle="Live operational breakdown computed directly from PostgreSQL platform statistics"
      actions={
        <div className="flex flex-wrap items-center gap-2">
          <Button
            variant="secondary"
            size="sm"
            iconLeft={<RefreshCw className="h-4 w-4" />}
            onClick={loadStats}
            disabled={loading}
          >
            Refresh
          </Button>
          <Button
            variant="obsidian"
            size="sm"
            iconLeft={<Download className="h-4 w-4" />}
            onClick={handleExportCsv}
            disabled={!stats || loading}
          >
            Export CSV Report
          </Button>
        </div>
      }
    >
      {error && <AlertBanner tone="danger" title="Report unavailable" message={error} />}
      {feedback && <AlertBanner tone="success" message={feedback} />}

      {loading ? (
        <Spinner label="Compiling live platform metrics..." />
      ) : !stats ? (
        <AlertBanner tone="warning" message="No platform metrics returned." />
      ) : (
        <div className="space-y-6">
          <Card>
            <CardHeader
              title="Food Rescue Efficiency"
              subtitle="Units donated versus units verified delivered to beneficiaries"
              action={<BarChart3 className="h-4 w-4 text-ink-muted" />}
            />
            <div className="mt-4 space-y-4">
              <ProgressBar
                value={stats.totalUnitsRescued}
                max={stats.totalUnitsDonated || 1}
                leftLabel={`${stats.totalUnitsRescued} units verified rescued (${stats.completionRatePercent}%)`}
                rightLabel={`of ${stats.totalUnitsDonated} total donated units`}
              />
              <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4 text-xs">
                <div className="rounded-xl border border-line bg-subtle/40 p-3">
                  <span className="text-ink-muted">Completion Rate</span>
                  <p className="mt-1 text-xl font-bold text-ink">{stats.completionRatePercent}%</p>
                </div>
                <div className="rounded-xl border border-line bg-subtle/40 p-3">
                  <span className="text-ink-muted">Expiry Rate</span>
                  <p className="mt-1 text-xl font-bold text-ink">{stats.expiryRatePercent}%</p>
                </div>
                <div className="rounded-xl border border-line bg-subtle/40 p-3">
                  <span className="text-ink-muted">Verified Claims</span>
                  <p className="mt-1 text-xl font-bold text-ink">
                    {stats.verifiedClaims} / {stats.totalClaims}
                  </p>
                </div>
                <div className="rounded-xl border border-line bg-subtle/40 p-3">
                  <span className="text-ink-muted">Verified Deliveries</span>
                  <p className="mt-1 text-xl font-bold text-ink">
                    {stats.verifiedDeliveries} / {stats.totalDeliveries}
                  </p>
                </div>
              </div>
            </div>
          </Card>

          <div className="grid gap-6 lg:grid-cols-2">
            <Card className="space-y-4">
              <CardHeader
                title="Donation Status Distribution"
                subtitle={`${stats.totalDonations} cumulative surplus batches`}
              />
              <div className="grid grid-cols-2 gap-3 text-xs">
                <div className="rounded-xl border border-line p-3">
                  <span className="text-ink-muted">Active</span>
                  <p className="mt-0.5 text-lg font-bold text-ink">{stats.activeDonations}</p>
                </div>
                <div className="rounded-xl border border-line p-3">
                  <span className="text-ink-muted">Completed</span>
                  <p className="mt-0.5 text-lg font-bold text-ink">{stats.completedDonations}</p>
                </div>
                <div className="rounded-xl border border-line p-3">
                  <span className="text-ink-muted">Expired</span>
                  <p className="mt-0.5 text-lg font-bold text-ink">{stats.expiredDonations}</p>
                </div>
                <div className="rounded-xl border border-line p-3">
                  <span className="text-ink-muted">Cancelled</span>
                  <p className="mt-0.5 text-lg font-bold text-ink">{stats.cancelledDonations}</p>
                </div>
              </div>
              {donationSegments.length > 0 && <SegmentedBar segments={donationSegments} />}
            </Card>

            <Card className="space-y-4">
              <CardHeader
                title="Participant & Verification Composition"
                subtitle={`${stats.totalUsers} users • ${stats.totalOrganizations} organizations`}
              />
              <div className="grid grid-cols-2 gap-3 text-xs">
                <div className="rounded-xl border border-line p-3">
                  <span className="text-ink-muted">Active / Suspended Users</span>
                  <p className="mt-0.5 text-lg font-bold text-ink">
                    {stats.activeUsers} / {stats.suspendedUsers}
                  </p>
                </div>
                <div className="rounded-xl border border-line p-3">
                  <span className="text-ink-muted">Verified / Pending Orgs</span>
                  <p className="mt-0.5 text-lg font-bold text-ink">
                    {stats.verifiedOrganizations} / {stats.pendingOrganizations}
                  </p>
                </div>
                <div className="rounded-xl border border-line p-3">
                  <span className="text-ink-muted">Rejected Organizations</span>
                  <p className="mt-0.5 text-lg font-bold text-ink">{stats.rejectedOrganizations}</p>
                </div>
                <div className="rounded-xl border border-line p-3">
                  <span className="text-ink-muted">Verified / Available Volunteers</span>
                  <p className="mt-0.5 text-lg font-bold text-ink">
                    {stats.verifiedVolunteers} / {stats.availableVolunteers}
                  </p>
                </div>
              </div>
              {userMixSegments.length > 0 && <SegmentedBar segments={userMixSegments} />}
            </Card>
          </div>
        </div>
      )}
    </AppShell>
  );
}
