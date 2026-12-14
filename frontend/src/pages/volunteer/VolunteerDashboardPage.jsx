import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  ArrowRight,
  Bell,
  Compass,
  Power,
  ShieldCheck,
  Truck,
  UserCog,
} from 'lucide-react';
import { notificationsApi } from '../../api/notificationsApi';
import { volunteersApi } from '../../api/volunteersApi';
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

export function VolunteerDashboardPage() {
  const { user } = useAuth();
  const [profile, setProfile] = useState(null);
  const [activePage, setActivePage] = useState(null);
  const [completedPage, setCompletedPage] = useState(null);
  const [openTasksPage, setOpenTasksPage] = useState(null);
  const [notifications, setNotifications] = useState([]);
  const [searchTerm, setSearchTerm] = useState('');
  const [loading, setLoading] = useState(true);
  const [togglingAvailability, setTogglingAvailability] = useState(false);
  const [error, setError] = useState(null);
  const [feedback, setFeedback] = useState(null);

  const loadDashboard = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [prof, activeRes, completedRes, notifRes] = await Promise.all([
        volunteersApi.getMyProfile(),
        volunteersApi.getActiveAssignments({ page: 0, size: 10 }),
        volunteersApi.getCompletedAssignments({ page: 0, size: 10 }),
        notificationsApi.list({ unreadOnly: false, page: 0, size: 6 }),
      ]);
      setProfile(prof);
      setActivePage(activeRes);
      setCompletedPage(completedRes);
      setNotifications(notifRes?.content || []);

      if (prof?.verificationStatus === 'VERIFIED') {
        try {
          const openRes = await volunteersApi.getOpenTasks({ page: 0, size: 4 });
          setOpenTasksPage(openRes);
        } catch {
          setOpenTasksPage(null);
        }
      } else {
        setOpenTasksPage(null);
      }
    } catch (err) {
      setError(err.message || 'Unable to load volunteer overview');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadDashboard();
  }, [loadDashboard]);

  const handleToggleAvailability = async () => {
    if (!profile) return;
    const nextStatus = profile.availabilityStatus === 'AVAILABLE' ? 'OFFLINE' : 'AVAILABLE';
    setTogglingAvailability(true);
    setError(null);
    setFeedback(null);
    try {
      const updated = await volunteersApi.updateAvailability(nextStatus);
      setProfile(updated);
      setFeedback(`Availability updated to ${formatEnumLabel(updated.availabilityStatus)}.`);
    } catch (err) {
      setError(err.message || 'Unable to update availability status');
    } finally {
      setTogglingAvailability(false);
    }
  };

  const handleMarkNotificationRead = async (id) => {
    try {
      await notificationsApi.markAsRead(id);
      const notifRes = await notificationsApi.list({ unreadOnly: false, page: 0, size: 6 });
      setNotifications(notifRes?.content || []);
    } catch {
      // Non-blocking notification action
    }
  };

  const activeAssignments = useMemo(() => activePage?.content || [], [activePage]);
  const completedCount = profile?.completedDeliveriesCount ?? completedPage?.totalElements ?? 0;
  const activeCount = activePage?.totalElements ?? activeAssignments.length;
  const totalHandled = activeCount + completedCount;
  const completionPct = totalHandled > 0 ? Math.round((completedCount / totalHandled) * 100) : 0;

  const segments = useMemo(() => {
    if (totalHandled === 0) return [];
    const assignedCount = activeAssignments.filter((a) => a.status === 'ASSIGNED').length;
    const inProgressCount = activeAssignments.filter((a) =>
      ['ACCEPTED', 'IN_PROGRESS'].includes(a.status)
    ).length;
    return [
      { label: 'Completed', value: Math.round((completedCount / totalHandled) * 100), color: '#84cc16' },
      { label: 'In Progress', value: Math.round((inProgressCount / totalHandled) * 100), color: '#2563eb' },
      { label: 'Pending Accept', value: Math.round((assignedCount / totalHandled) * 100), color: '#f59e0b' },
    ].filter((s) => s.value > 0);
  }, [activeAssignments, completedCount, totalHandled]);

  const filteredActive = useMemo(() => {
    const q = searchTerm.trim().toLowerCase();
    const list = q
      ? activeAssignments.filter(
          (a) =>
            a.foodName?.toLowerCase().includes(q) ||
            a.providerOrgName?.toLowerCase().includes(q) ||
            a.ngoOrgName?.toLowerCase().includes(q) ||
            a.status?.toLowerCase().includes(q)
        )
      : activeAssignments;
    return list.slice(0, 5);
  }, [activeAssignments, searchTerm]);

  const isVerified = profile?.verificationStatus === 'VERIFIED';
  const isBusy = profile?.availabilityStatus === 'BUSY';

  const rightRail = (
    <Card className="flex h-full flex-col justify-between gap-4">
      <div>
        <CardHeader
          title="Dispatch Alerts"
          subtitle="Task assignments & OTP updates"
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
              description="New NGO task assignments and delivery verification updates appear here."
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

      <Link
        to="/volunteer/profile"
        className="flex items-center justify-between rounded-xl border border-line bg-subtle/60 px-3.5 py-2.5 text-xs font-semibold text-ink hover:bg-subtle"
      >
        <span>Update Vehicle &amp; Location</span>
        <ArrowRight className="h-3.5 w-3.5" />
      </Link>
    </Card>
  );

  return (
    <AppShell
      title={`Welcome, ${profile?.fullName || user?.fullName || 'Volunteer'}`}
      subtitle="Coordinate surplus pickups, chain-of-custody OTPs, and verified NGO dropoffs."
      searchQuery={searchTerm}
      onSearchChange={setSearchTerm}
      rightRail={rightRail}
      primaryAction={
        isVerified ? (
          <Link to="/tasks">
            <Button variant="obsidian" size="sm" className="h-10 rounded-full px-4" iconLeft={<Compass className="h-4 w-4" />}>
              Open Tasks
            </Button>
          </Link>
        ) : null
      }
    >
      {error && <AlertBanner tone="danger" message={error} />}
      {feedback && <AlertBanner tone="success" message={feedback} />}

      {profile && !isVerified && (
        <AlertBanner
          tone="warning"
          title={`Volunteer verification status: ${profile.verificationStatus}`}
          message={
            profile.rejectionReason ||
            'Only Admin-verified volunteers can go AVAILABLE or accept delivery tasks.'
          }
        />
      )}

      {loading ? (
        <Spinner label="Loading volunteer workspace..." />
      ) : (
        <>
          <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
            <StatCard
              label="Completed Deliveries"
              value={completedCount}
              subtitle={`${activeCount} active assignment${activeCount === 1 ? '' : 's'} right now`}
              deltaText={profile?.city ? `Serving ${profile.city}` : 'Update city on Profile'}
              deltaTone={completedCount > 0 ? 'positive' : 'neutral'}
              icon={<Truck className="h-5 w-5" />}
              footer={
                <ProgressBar
                  value={completedCount}
                  max={totalHandled || 1}
                  leftLabel={`${completionPct}% completed`}
                  rightLabel={`${activeCount} active`}
                />
              }
            />

            <Card variant="highlight" className="flex flex-col justify-between gap-4">
              <div>
                <div className="flex items-center justify-between gap-2">
                  <span className="text-xs font-semibold uppercase tracking-wider text-white/80">
                    Dispatch Readiness
                  </span>
                  {profile && <StatusBadge status={profile.availabilityStatus} />}
                </div>
                <h2 className="mt-2 text-xl font-bold text-white truncate">
                  {profile?.vehicleType ? formatEnumLabel(profile.vehicleType) : 'Volunteer Profile'}
                </h2>
                <p className="mt-0.5 text-xs text-white/85">
                  {profile?.city
                    ? `${profile.city} (${profile.pincode || '—'}) • Max ${profile.maxCapacityKg ?? '—'} kg`
                    : 'Complete vehicle & location settings'}
                </p>
              </div>

              <div className="grid grid-cols-2 gap-2 pt-1">
                <Button
                  variant="obsidian"
                  size="sm"
                  loading={togglingAvailability}
                  disabled={!isVerified || isBusy}
                  onClick={handleToggleAvailability}
                  iconLeft={<Power className="h-3.5 w-3.5" />}
                >
                  {isBusy
                    ? 'On Delivery'
                    : profile?.availabilityStatus === 'AVAILABLE'
                      ? 'Go Offline'
                      : 'Go Available'}
                </Button>
                <Link to="/volunteer/profile">
                  <Button variant="secondary" size="sm" className="w-full" iconLeft={<UserCog className="h-3.5 w-3.5" />}>
                    Edit Profile
                  </Button>
                </Link>
              </div>
            </Card>

            <Card className="flex flex-col justify-between gap-4 md:col-span-2 xl:col-span-1">
              <CardHeader title="Task Completion Rate" subtitle="Share of assigned runs completed" />
              <SemiGauge
                percentage={completionPct}
                label="Verified Runs"
                caption={
                  segments.length > 0
                    ? 'Breakdown across completed, active, and pending-accept runs'
                    : 'Accept an open task or NGO assignment to track run completion'
                }
              />
              {segments.length > 0 && <SegmentedBar segments={segments} />}
            </Card>
          </div>

          {isVerified && openTasksPage?.content?.length > 0 && (
            <Card>
              <CardHeader
                title="Open Delivery Tasks"
                subtitle="Unassigned claims ready for immediate volunteer self-acceptance"
                action={
                  <Link to="/tasks">
                    <Button variant="secondary" size="sm" iconRight={<ArrowRight className="h-3.5 w-3.5" />}>
                      Browse All ({openTasksPage.totalElements})
                    </Button>
                  </Link>
                }
              />
              <div className="mt-4 grid gap-3 sm:grid-cols-2">
                {openTasksPage.content.map((task) => (
                  <div key={task.claimId} className="rounded-xl border border-line p-3.5">
                    <div className="flex items-start justify-between gap-2">
                      <p className="text-sm font-semibold text-ink">{task.foodName}</p>
                      <Badge tone="amber">{task.claimedQuantity} {task.quantityUnit}</Badge>
                    </div>
                    <p className="mt-1 text-xs text-ink-muted">
                      {task.providerOrgName} → {task.ngoOrgName}
                    </p>
                    <div className="mt-2 flex items-center justify-between text-xs text-ink-muted">
                      <span>{task.city || '—'}</span>
                      <span>Pickup by {formatDateTime(task.pickupDeadline)}</span>
                    </div>
                  </div>
                ))}
              </div>
            </Card>
          )}

          <Card>
            <CardHeader
              title="Active Assignments"
              subtitle="Accept NGO dispatches, verify Pickup OTPs, and update dropoff status"
              action={
                <Link to="/deliveries">
                  <Button variant="secondary" size="sm" iconRight={<ArrowRight className="h-3.5 w-3.5" />}>
                    My Deliveries
                  </Button>
                </Link>
              }
            />

            <div className="mt-4">
              {filteredActive.length === 0 ? (
                <EmptyState
                  icon={<ShieldCheck className="h-6 w-6" />}
                  title={searchTerm ? 'No active assignments match your search' : 'No active assignments'}
                  description={
                    isVerified
                      ? 'Explore open unassigned tasks or set your availability to AVAILABLE to receive NGO assignments.'
                      : 'Once verified by an Admin, you can accept open tasks and manage live deliveries.'
                  }
                  action={
                    isVerified && (
                      <Link to="/tasks">
                        <Button variant="obsidian" size="sm" iconLeft={<Compass className="h-4 w-4" />}>
                          Find Open Tasks
                        </Button>
                      </Link>
                    )
                  }
                />
              ) : (
                <div className="space-y-3">
                  {filteredActive.map((item) => (
                    <div
                      key={item.assignmentId}
                      className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-line p-3.5"
                    >
                      <div className="min-w-0">
                        <div className="flex flex-wrap items-center gap-2">
                          <p className="text-sm font-semibold text-ink">{item.foodName}</p>
                          <StatusBadge status={item.status} />
                          {item.deliveryStatus && <StatusBadge status={item.deliveryStatus} />}
                        </div>
                        <p className="mt-1 text-xs text-ink-muted">
                          {item.providerOrgName} → {item.ngoOrgName} • {item.claimedQuantity} {item.quantityUnit}
                        </p>
                      </div>
                      <Link to="/deliveries">
                        <Button variant="obsidian" size="sm">
                          Open Run
                        </Button>
                      </Link>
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
