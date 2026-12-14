import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { CheckCircle2, Compass, Filter, MapPin, ShieldAlert } from 'lucide-react';
import { volunteersApi } from '../../api/volunteersApi';
import { AppShell } from '../../components/layout';
import {
  AlertBanner,
  Badge,
  Button,
  Card,
  EmptyState,
  Input,
  Pagination,
  Spinner,
  StatusBadge,
} from '../../components/ui';
import { formatDateTime, formatEnumLabel } from '../../utils/formatters';

export function OpenTasksPage() {
  const navigate = useNavigate();

  const [profile, setProfile] = useState(null);
  const [checkingProfile, setCheckingProfile] = useState(true);
  const [cityInput, setCityInput] = useState('');
  const [appliedCity, setAppliedCity] = useState('');
  const [page, setPage] = useState(0);
  const [pageData, setPageData] = useState(null);
  const [loading, setLoading] = useState(false);
  const [acceptingClaimId, setAcceptingClaimId] = useState(null);
  const [togglingAvail, setTogglingAvail] = useState(false);
  const [error, setError] = useState(null);
  const [feedback, setFeedback] = useState(null);

  useEffect(() => {
    let active = true;
    volunteersApi
      .getMyProfile()
      .then((prof) => {
        if (!active) return;
        setProfile(prof);
      })
      .catch((err) => {
        if (active) setError(err.message || 'Unable to load volunteer profile');
      })
      .finally(() => {
        if (active) setCheckingProfile(false);
      });
    return () => {
      active = false;
    };
  }, []);

  const isVerified = profile?.verificationStatus === 'VERIFIED';

  const loadTasks = useCallback(async () => {
    if (!isVerified) return;
    setLoading(true);
    setError(null);
    try {
      const data = await volunteersApi.getOpenTasks({
        city: appliedCity || undefined,
        page,
        size: 12,
      });
      setPageData(data);
    } catch (err) {
      setError(err.message || 'Unable to load open delivery tasks');
    } finally {
      setLoading(false);
    }
  }, [isVerified, appliedCity, page]);

  useEffect(() => {
    loadTasks();
  }, [loadTasks]);

  const handleAcceptTask = async (task) => {
    setAcceptingClaimId(task.claimId);
    setError(null);
    setFeedback(null);
    try {
      await volunteersApi.acceptTask(task.claimId);
      setFeedback(`Accepted delivery task for "${task.foodName}". Redirecting to My Deliveries...`);
      navigate('/deliveries');
    } catch (err) {
      setError(err.message || 'Unable to accept this task');
      await loadTasks();
    } finally {
      setAcceptingClaimId(null);
    }
  };

  const handleGoAvailable = async () => {
    setTogglingAvail(true);
    setError(null);
    try {
      const updated = await volunteersApi.updateAvailability('AVAILABLE');
      setProfile(updated);
      setFeedback('Your status is now AVAILABLE. You can accept an open task below.');
    } catch (err) {
      setError(err.message || 'Unable to switch availability to AVAILABLE');
    } finally {
      setTogglingAvail(false);
    }
  };

  const tasks = pageData?.content || [];

  return (
    <AppShell
      title="Available Assignments"
      subtitle="Open unassigned deliveries waiting for verified MealRelay volunteers"
      actions={
        <Link to="/deliveries">
          <Button variant="secondary" size="sm">
            My Deliveries
          </Button>
        </Link>
      }
    >
      {error && <AlertBanner tone="danger" title="Task action notice" message={error} />}
      {feedback && <AlertBanner tone="success" message={feedback} />}

      {checkingProfile ? (
        <Spinner label="Checking volunteer verification..." />
      ) : !isVerified ? (
        <EmptyState
          icon={<ShieldAlert className="h-6 w-6 text-amberbrand" />}
          title="Verification required before viewing open tasks"
          description="Only Admin-verified volunteers can view and accept surplus rescue runs."
          action={
            <Link to="/volunteer/profile">
              <Button variant="obsidian" size="sm">
                View Volunteer Profile
              </Button>
            </Link>
          }
        />
      ) : (
        <>
          {profile?.availabilityStatus !== 'AVAILABLE' && (
            <AlertBanner
              tone="warning"
              title={`Availability is ${formatEnumLabel(profile?.availabilityStatus)}`}
              message={
                profile?.availabilityStatus === 'BUSY'
                  ? 'You are currently on an active delivery. Complete or release your current assignment before accepting a new one.'
                  : 'Switch your availability to AVAILABLE before self-accepting a delivery task.'
              }
            />
          )}

          <Card>
            <div className="flex flex-wrap items-end justify-between gap-3">
              <form
                onSubmit={(e) => {
                  e.preventDefault();
                  setPage(0);
                  setAppliedCity(cityInput.trim());
                }}
                className="flex flex-1 flex-wrap items-end gap-2"
              >
                <div className="min-w-[220px] flex-1">
                  <Input
                    id="open-tasks-city"
                    label="Filter by Pickup City"
                    value={cityInput}
                    onChange={(e) => setCityInput(e.target.value)}
                    placeholder="e.g. Pune"
                  />
                </div>
                <Button type="submit" variant="obsidian" size="md" iconLeft={<Filter className="h-4 w-4" />}>
                  Filter
                </Button>
                {appliedCity && (
                  <Button
                    type="button"
                    variant="secondary"
                    size="md"
                    onClick={() => {
                      setCityInput('');
                      setAppliedCity('');
                      setPage(0);
                    }}
                  >
                    Clear
                  </Button>
                )}
              </form>

              {profile?.availabilityStatus === 'OFFLINE' && (
                <Button
                  variant="lime"
                  size="md"
                  loading={togglingAvail}
                  onClick={handleGoAvailable}
                >
                  Go Available Now
                </Button>
              )}
            </div>
          </Card>

          {loading ? (
            <Spinner label="Loading open delivery tasks..." />
          ) : tasks.length === 0 ? (
            <EmptyState
              icon={<Compass className="h-6 w-6" />}
              title="No open delivery tasks available"
              description={
                appliedCity
                  ? `No unassigned tasks match city "${appliedCity}". Try clearing the filter.`
                  : 'All accepted claims currently have an assigned volunteer.'
              }
            />
          ) : (
            <>
              <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
                {tasks.map((task) => (
                  <Card key={task.claimId} className="flex flex-col justify-between gap-4">
                    <div className="space-y-3">
                      <div className="flex items-start justify-between gap-2">
                        <StatusBadge status={task.deliveryStatus} />
                        <Badge tone="info">
                          {task.claimedQuantity} {task.quantityUnit}
                        </Badge>
                      </div>

                      <div>
                        <h2 className="text-base font-bold text-ink">{task.foodName}</h2>
                        <p className="mt-0.5 text-xs text-ink-muted">
                          {task.providerOrgName} → {task.ngoOrgName}
                        </p>
                      </div>

                      <div className="space-y-1.5 rounded-xl border border-line bg-subtle/40 p-3 text-xs">
                        <p className="flex items-start gap-1.5 text-ink">
                          <MapPin className="mt-0.5 h-3.5 w-3.5 shrink-0 text-ink-muted" />
                          <span>
                            <strong>Pickup:</strong> {task.pickupAddress}
                            {task.city ? `, ${task.city}` : ''}
                            {task.state ? `, ${task.state}` : ''}
                          </span>
                        </p>
                        <p className="text-ink-secondary">
                          <strong>Dropoff:</strong> {task.dropoffAddress}
                        </p>
                      </div>

                      <div className="space-y-1 text-xs text-ink-muted">
                        <p>Pickup Deadline: {formatDateTime(task.pickupDeadline)}</p>
                        <p>Safety Expiry: {formatDateTime(task.expiryAt)}</p>
                      </div>
                    </div>

                    <Button
                      variant="obsidian"
                      className="w-full"
                      loading={acceptingClaimId === task.claimId}
                      disabled={profile?.availabilityStatus !== 'AVAILABLE'}
                      onClick={() => handleAcceptTask(task)}
                      iconLeft={<CheckCircle2 className="h-4 w-4" />}
                    >
                      Accept Task
                    </Button>
                  </Card>
                ))}
              </div>

              <Card>
                <Pagination
                  page={pageData?.page ?? 0}
                  totalPages={pageData?.totalPages ?? 0}
                  totalElements={pageData?.totalElements ?? 0}
                  onPageChange={setPage}
                />
              </Card>
            </>
          )}
        </>
      )}
    </AppShell>
  );
}
