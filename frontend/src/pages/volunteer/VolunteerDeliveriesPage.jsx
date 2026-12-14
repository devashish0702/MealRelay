import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  AlertTriangle,
  CheckCircle2,
  Compass,
  Eye,
  History,
  KeyRound,
  MapPin,
  Navigation,
  PackageCheck,
  Truck,
  Undo2,
  XCircle,
} from 'lucide-react';
import { deliveriesApi } from '../../api/deliveriesApi';
import { volunteersApi } from '../../api/volunteersApi';
import { AppShell } from '../../components/layout';
import {
  AlertBanner,
  Badge,
  Button,
  Card,
  EmptyState,
  Input,
  Modal,
  Pagination,
  Select,
  Spinner,
  StatusBadge,
  Textarea,
} from '../../components/ui';
import { formatDateTime, formatEnumLabel } from '../../utils/formatters';

const DELIVERY_STATUS_FILTER_OPTIONS = [
  { value: '', label: 'All delivery statuses' },
  { value: 'ASSIGNED', label: 'Assigned' },
  { value: 'PICKED_UP', label: 'Picked Up' },
  { value: 'IN_TRANSIT', label: 'In Transit' },
  { value: 'DELIVERED', label: 'Delivered (Awaiting Verification)' },
  { value: 'VERIFIED', label: 'Verified' },
  { value: 'FAILED', label: 'Failed' },
  { value: 'CANCELLED', label: 'Cancelled' },
];

const ACTIVE_FAILABLE_STATUSES = ['ASSIGNED', 'PICKED_UP', 'IN_TRANSIT', 'DELIVERED'];

export function VolunteerDeliveriesPage() {
  const [activeTab, setActiveTab] = useState('ACTIVE');

  const [assignmentsPage, setAssignmentsPage] = useState(0);
  const [assignmentsData, setAssignmentsData] = useState(null);
  const [assignmentsLoading, setAssignmentsLoading] = useState(true);

  const [historyStatus, setHistoryStatus] = useState('');
  const [historyPage, setHistoryPage] = useState(0);
  const [historyData, setHistoryData] = useState(null);
  const [historyLoading, setHistoryLoading] = useState(false);

  const [error, setError] = useState(null);
  const [feedback, setFeedback] = useState(null);
  const [busyId, setBusyId] = useState(null);

  const [inspectedDelivery, setInspectedDelivery] = useState(null);
  const [inspectLoading, setInspectLoading] = useState(false);

  // Reject or Release modal state
  const [unassignModal, setUnassignModal] = useState(null); // { mode: 'REJECT' | 'RELEASE', item }
  const [unassignReason, setUnassignReason] = useState('');
  const [unassignError, setUnassignError] = useState(null);
  const [unassignSubmitting, setUnassignSubmitting] = useState(false);

  // Pickup OTP modal state
  const [pickupTarget, setPickupTarget] = useState(null);
  const [pickupOtp, setPickupOtp] = useState('');
  const [pickupNotes, setPickupNotes] = useState('');
  const [pickupError, setPickupError] = useState(null);
  const [pickupSubmitting, setPickupSubmitting] = useState(false);

  // Deliver arrival modal state
  const [deliverTarget, setDeliverTarget] = useState(null);
  const [deliveryNotes, setDeliveryNotes] = useState('');
  const [deliverSubmitting, setDeliverSubmitting] = useState(false);
  const [deliverError, setDeliverError] = useState(null);

  // Fail delivery modal state
  const [failTarget, setFailTarget] = useState(null);
  const [failReason, setFailReason] = useState('');
  const [failError, setFailError] = useState(null);
  const [failSubmitting, setFailSubmitting] = useState(false);

  const loadActiveAssignments = useCallback(async () => {
    setAssignmentsLoading(true);
    setError(null);
    try {
      const data = await volunteersApi.getActiveAssignments({ page: assignmentsPage, size: 12 });
      setAssignmentsData(data);
    } catch (err) {
      setError(err.message || 'Unable to load your active assignments');
    } finally {
      setAssignmentsLoading(false);
    }
  }, [assignmentsPage]);

  const loadHistoryDeliveries = useCallback(async () => {
    setHistoryLoading(true);
    setError(null);
    try {
      const data = await deliveriesApi.getMyDeliveries({
        status: historyStatus || undefined,
        page: historyPage,
        size: 12,
      });
      setHistoryData(data);
    } catch (err) {
      setError(err.message || 'Unable to load delivery history');
    } finally {
      setHistoryLoading(false);
    }
  }, [historyStatus, historyPage]);

  useEffect(() => {
    if (activeTab === 'ACTIVE') {
      loadActiveAssignments();
    } else {
      loadHistoryDeliveries();
    }
  }, [activeTab, loadActiveAssignments, loadHistoryDeliveries]);

  const handleInspectDelivery = async (deliveryId) => {
    if (!deliveryId) return;
    setInspectLoading(true);
    setError(null);
    try {
      const details = await deliveriesApi.getById(deliveryId);
      setInspectedDelivery(details);
    } catch (err) {
      setError(err.message || 'Unable to inspect delivery details');
    } finally {
      setInspectLoading(false);
    }
  };

  const handleAcceptAssignment = async (item) => {
    setBusyId(item.assignmentId);
    setError(null);
    setFeedback(null);
    try {
      await volunteersApi.acceptTask(item.assignmentId);
      setFeedback(`Accepted assignment for "${item.foodName}". Proceed to pickup with the Provider OTP.`);
      await loadActiveAssignments();
    } catch (err) {
      setError(err.message || 'Unable to accept assignment');
    } finally {
      setBusyId(null);
    }
  };

  const handleConfirmUnassign = async (e) => {
    e.preventDefault();
    if (!unassignModal) return;
    const reason = unassignReason.trim();
    if (!reason) {
      setUnassignError('Please enter a brief reason.');
      return;
    }
    if (reason.length > 255) {
      setUnassignError('Reason must be 255 characters or fewer.');
      return;
    }

    setUnassignSubmitting(true);
    setUnassignError(null);
    try {
      if (unassignModal.mode === 'REJECT') {
        await volunteersApi.rejectAssignment(unassignModal.item.assignmentId, reason);
        setFeedback(`Rejected assignment for "${unassignModal.item.foodName}". Task returned to open pool.`);
      } else {
        await volunteersApi.releaseAssignment(unassignModal.item.assignmentId, reason);
        setFeedback(`Released assignment for "${unassignModal.item.foodName}". Task returned to open pool.`);
      }
      setUnassignModal(null);
      setUnassignReason('');
      await loadActiveAssignments();
    } catch (err) {
      setUnassignError(err.message || 'Unable to update assignment');
    } finally {
      setUnassignSubmitting(false);
    }
  };

  const handleVerifyPickup = async (e) => {
    e.preventDefault();
    if (!pickupTarget?.deliveryId) return;
    const otpValue = pickupOtp.trim();
    if (!/^[0-9]{6}$/.test(otpValue)) {
      setPickupError('Pickup OTP must be a 6-digit numeric code.');
      return;
    }
    if (pickupNotes.trim().length > 500) {
      setPickupError('Pickup notes must be 500 characters or fewer.');
      return;
    }

    setPickupSubmitting(true);
    setPickupError(null);
    try {
      await deliveriesApi.verifyPickup(pickupTarget.deliveryId, {
        pickupOtp: otpValue,
        pickupNotes,
      });
      setFeedback(`Pickup OTP verified for "${pickupTarget.foodName}". Delivery is now PICKED UP.`);
      setPickupTarget(null);
      setPickupOtp('');
      setPickupNotes('');
      await loadActiveAssignments();
    } catch (err) {
      if (err.errorCode === 'OTP_EXPIRED') {
        setPickupError(err.message || 'Pickup OTP has expired. Ask the Provider to issue a new OTP.');
      } else if (err.errorCode === 'OTP_LOCKED') {
        setPickupError(err.message || 'Pickup OTP is locked after maximum failed attempts.');
      } else {
        setPickupError(err.message || 'Invalid or expired Pickup OTP');
      }
    } finally {
      setPickupSubmitting(false);
    }
  };

  const handleMarkInTransit = async (item) => {
    setBusyId(item.deliveryId);
    setError(null);
    setFeedback(null);
    try {
      await deliveriesApi.markInTransit(item.deliveryId);
      setFeedback(`Marked "${item.foodName}" as IN TRANSIT to ${item.ngoOrgName}.`);
      await loadActiveAssignments();
    } catch (err) {
      setError(err.message || 'Unable to mark delivery in transit');
    } finally {
      setBusyId(null);
    }
  };

  const handleConfirmDelivered = async (e) => {
    e.preventDefault();
    if (!deliverTarget?.deliveryId) return;
    if (deliveryNotes.trim().length > 500) {
      setDeliverError('Delivery notes must be 500 characters or fewer.');
      return;
    }
    setDeliverSubmitting(true);
    setDeliverError(null);
    try {
      await deliveriesApi.markDelivered(deliverTarget.deliveryId, { deliveryNotes });
      setFeedback(
        `Marked "${deliverTarget.foodName}" as DELIVERED. Present your arrival to ${deliverTarget.ngoOrgName} for Delivery OTP verification.`
      );
      setDeliverTarget(null);
      setDeliveryNotes('');
      await loadActiveAssignments();
    } catch (err) {
      setDeliverError(err.message || 'Unable to mark delivery as arrived');
    } finally {
      setDeliverSubmitting(false);
    }
  };

  const handleConfirmFail = async (e) => {
    e.preventDefault();
    if (!failTarget?.deliveryId) return;
    const reason = failReason.trim();
    if (!reason) {
      setFailError('Please describe why this delivery failed.');
      return;
    }
    if (reason.length > 255) {
      setFailError('Failure reason must be 255 characters or fewer.');
      return;
    }

    setFailSubmitting(true);
    setFailError(null);
    try {
      await deliveriesApi.failDelivery(failTarget.deliveryId, reason);
      setFeedback(`Reported delivery failure for "${failTarget.foodName}". Your availability is restored.`);
      setFailTarget(null);
      setFailReason('');
      await loadActiveAssignments();
    } catch (err) {
      setFailError(err.message || 'Unable to mark delivery failed');
    } finally {
      setFailSubmitting(false);
    }
  };

  const activeItems = assignmentsData?.content || [];
  const historyItems = historyData?.content || [];

  return (
    <AppShell
      title="My Assignments & Deliveries"
      subtitle="Accept dispatches, verify Pickup OTPs, update transit milestones, and review delivery history"
      actions={
        <div className="flex flex-wrap items-center gap-2">
          <Button
            variant={activeTab === 'ACTIVE' ? 'obsidian' : 'secondary'}
            size="sm"
            iconLeft={<Truck className="h-4 w-4" />}
            onClick={() => setActiveTab('ACTIVE')}
          >
            My Assignments
          </Button>
          <Button
            variant={activeTab === 'HISTORY' ? 'obsidian' : 'secondary'}
            size="sm"
            iconLeft={<History className="h-4 w-4" />}
            onClick={() => setActiveTab('HISTORY')}
          >
            Delivery History
          </Button>
          <Link to="/tasks">
            <Button variant="secondary" size="sm" iconLeft={<Compass className="h-4 w-4" />}>
              Open Tasks
            </Button>
          </Link>
        </div>
      }
    >
      {error && <AlertBanner tone="danger" title="Action failed" message={error} />}
      {feedback && <AlertBanner tone="success" message={feedback} />}

      {activeTab === 'ACTIVE' ? (
        assignmentsLoading ? (
          <Spinner label="Loading your active assignments..." />
        ) : activeItems.length === 0 ? (
          <EmptyState
            icon={<Truck className="h-6 w-6" />}
            title="No active assignments right now"
            description="Claim an unassigned delivery run from Open Tasks or check Delivery History for completed runs."
            action={
              <Link to="/tasks">
                <Button variant="obsidian" size="sm" iconLeft={<Compass className="h-4 w-4" />}>
                  Browse Open Tasks
                </Button>
              </Link>
            }
          />
        ) : (
          <div className="space-y-4">
            {activeItems.map((item) => {
              const needsAccept = item.status === 'ASSIGNED';
              const canReleasePriorToPickup =
                ['ASSIGNED', 'ACCEPTED'].includes(item.status) && item.deliveryStatus === 'ASSIGNED';
              const canVerifyPickupOtp =
                item.status === 'ACCEPTED' && item.deliveryStatus === 'ASSIGNED';
              const canMarkTransit = item.deliveryStatus === 'PICKED_UP';
              const canMarkDelivered = ['PICKED_UP', 'IN_TRANSIT'].includes(item.deliveryStatus);
              const awaitingNgoOtpVerify = item.deliveryStatus === 'DELIVERED';
              const canFail = ACTIVE_FAILABLE_STATUSES.includes(item.deliveryStatus);

              return (
                <Card key={item.assignmentId} className="space-y-4">
                  <div className="flex flex-wrap items-start justify-between gap-3">
                    <div>
                      <div className="flex flex-wrap items-center gap-2">
                        <h2 className="text-base font-bold text-ink">{item.foodName}</h2>
                        <StatusBadge status={item.status} />
                        {item.deliveryStatus && (
                          <Badge tone="info">Delivery: {formatEnumLabel(item.deliveryStatus)}</Badge>
                        )}
                        <Badge tone="neutral">
                          {item.claimedQuantity} {item.quantityUnit}
                        </Badge>
                      </div>
                      <p className="mt-1 text-xs text-ink-muted">
                        Assigned via {formatEnumLabel(item.assignmentMode)} on {formatDateTime(item.assignedAt)}
                      </p>
                    </div>

                    <div className="flex flex-wrap items-center gap-2">
                      {item.deliveryId && (
                        <Button
                          variant="secondary"
                          size="sm"
                          iconLeft={<Eye className="h-3.5 w-3.5" />}
                          loading={inspectLoading}
                          onClick={() => handleInspectDelivery(item.deliveryId)}
                        >
                          Pickup &amp; OTP Details
                        </Button>
                      )}

                      {needsAccept && (
                        <>
                          <Button
                            variant="obsidian"
                            size="sm"
                            iconLeft={<CheckCircle2 className="h-3.5 w-3.5" />}
                            loading={busyId === item.assignmentId}
                            onClick={() => handleAcceptAssignment(item)}
                          >
                            Accept Assignment
                          </Button>
                          <Button
                            variant="danger"
                            size="sm"
                            iconLeft={<XCircle className="h-3.5 w-3.5" />}
                            onClick={() => {
                              setUnassignModal({ mode: 'REJECT', item });
                              setUnassignReason('');
                              setUnassignError(null);
                            }}
                          >
                            Reject
                          </Button>
                        </>
                      )}

                      {canVerifyPickupOtp && (
                        <Button
                          variant="obsidian"
                          size="sm"
                          iconLeft={<KeyRound className="h-3.5 w-3.5" />}
                          onClick={() => {
                            setPickupTarget(item);
                            setPickupOtp('');
                            setPickupNotes('');
                            setPickupError(null);
                          }}
                        >
                          Verify Pickup OTP
                        </Button>
                      )}

                      {canMarkTransit && (
                        <Button
                          variant="blue"
                          size="sm"
                          iconLeft={<Navigation className="h-3.5 w-3.5" />}
                          loading={busyId === item.deliveryId}
                          onClick={() => handleMarkInTransit(item)}
                        >
                          Mark In Transit
                        </Button>
                      )}

                      {canMarkDelivered && (
                        <Button
                          variant="obsidian"
                          size="sm"
                          iconLeft={<PackageCheck className="h-3.5 w-3.5" />}
                          onClick={() => {
                            setDeliverTarget(item);
                            setDeliveryNotes('');
                            setDeliverError(null);
                          }}
                        >
                          Mark Delivered
                        </Button>
                      )}

                      {canReleasePriorToPickup && (
                        <Button
                          variant="secondary"
                          size="sm"
                          iconLeft={<Undo2 className="h-3.5 w-3.5" />}
                          onClick={() => {
                            setUnassignModal({ mode: 'RELEASE', item });
                            setUnassignReason('');
                            setUnassignError(null);
                          }}
                        >
                          Release Task
                        </Button>
                      )}

                      {canFail && (
                        <Button
                          variant="danger"
                          size="sm"
                          iconLeft={<AlertTriangle className="h-3.5 w-3.5" />}
                          onClick={() => {
                            setFailTarget(item);
                            setFailReason('');
                            setFailError(null);
                          }}
                        >
                          Report Failure
                        </Button>
                      )}
                    </div>
                  </div>

                  <div className="grid gap-3 rounded-xl border border-line bg-subtle/40 p-3.5 text-xs md:grid-cols-2">
                    <div className="space-y-1">
                      <p className="flex items-center gap-1.5 font-semibold text-ink">
                        <MapPin className="h-3.5 w-3.5 text-ink-muted" />
                        Pickup — {item.providerOrgName}
                      </p>
                      <p className="text-ink-secondary">{item.pickupAddress}</p>
                      <p className="text-ink-muted">Pickup Deadline: {formatDateTime(item.pickupDeadline)}</p>
                    </div>
                    <div className="space-y-1">
                      <p className="flex items-center gap-1.5 font-semibold text-ink">
                        <Truck className="h-3.5 w-3.5 text-ink-muted" />
                        Dropoff — {item.ngoOrgName}
                      </p>
                      <p className="text-ink-secondary">{item.dropoffAddress}</p>
                      <p className="text-ink-muted">Safety Expiry: {formatDateTime(item.expiryAt)}</p>
                    </div>
                  </div>

                  {awaitingNgoOtpVerify && (
                    <AlertBanner
                      tone="info"
                      title="Arrived at NGO — Delivery OTP Verification Step"
                      message={`Ask ${item.ngoOrgName} staff to issue and enter their 6-digit Delivery OTP in their Active Deliveries console to finalize verification.`}
                    />
                  )}
                </Card>
              );
            })}

            <Card>
              <Pagination
                page={assignmentsData?.page ?? 0}
                totalPages={assignmentsData?.totalPages ?? 0}
                totalElements={assignmentsData?.totalElements ?? 0}
                onPageChange={setAssignmentsPage}
              />
            </Card>
          </div>
        )
      ) : (
        <div className="space-y-4">
          <Card>
            <div className="grid gap-3 sm:grid-cols-2">
              <Select
                id="history-delivery-status"
                label="Filter Delivery Status"
                value={historyStatus}
                onChange={(e) => {
                  setHistoryPage(0);
                  setHistoryStatus(e.target.value);
                }}
              >
                {DELIVERY_STATUS_FILTER_OPTIONS.map((opt) => (
                  <option key={opt.value} value={opt.value}>
                    {opt.label}
                  </option>
                ))}
              </Select>
              <div className="flex items-end">
                <div className="w-full rounded-xl border border-line bg-subtle/40 px-3 py-2.5 text-xs text-ink-muted">
                  Total matching deliveries: {historyData?.totalElements ?? 0}
                </div>
              </div>
            </div>
          </Card>

          {historyLoading ? (
            <Spinner label="Loading your delivery history..." />
          ) : historyItems.length === 0 ? (
            <EmptyState
              icon={<History className="h-6 w-6" />}
              title="No deliveries in history"
              description={
                historyStatus
                  ? `No deliveries match status ${formatEnumLabel(historyStatus)}.`
                  : 'Your completed, failed, and active delivery runs appear here.'
              }
            />
          ) : (
            <div className="space-y-4">
              {historyItems.map((del) => (
                <Card key={del.id} className="space-y-3">
                  <div className="flex flex-wrap items-start justify-between gap-3">
                    <div>
                      <div className="flex flex-wrap items-center gap-2">
                        <h2 className="text-base font-bold text-ink">{del.foodName}</h2>
                        <StatusBadge status={del.status} />
                        <Badge tone="neutral">
                          {del.claimedQuantity} {del.quantityUnit}
                        </Badge>
                      </div>
                      <p className="mt-1 text-xs text-ink-muted">
                        {del.providerOrgName} → {del.ngoOrgName}
                      </p>
                    </div>
                    <Button
                      variant="secondary"
                      size="sm"
                      iconLeft={<Eye className="h-3.5 w-3.5" />}
                      loading={inspectLoading}
                      onClick={() => handleInspectDelivery(del.id)}
                    >
                      Inspect Details
                    </Button>
                  </div>

                  <div className="grid gap-2 rounded-xl border border-line bg-subtle/40 p-3 text-xs sm:grid-cols-3">
                    <div>
                      <span className="text-ink-muted">Picked Up</span>
                      <p className="mt-0.5 font-medium text-ink">{formatDateTime(del.pickedUpAt)}</p>
                    </div>
                    <div>
                      <span className="text-ink-muted">Delivered</span>
                      <p className="mt-0.5 font-medium text-ink">{formatDateTime(del.deliveredAt)}</p>
                    </div>
                    <div>
                      <span className="text-ink-muted">NGO Verified</span>
                      <p className="mt-0.5 font-medium text-ink">{formatDateTime(del.verifiedAt)}</p>
                    </div>
                  </div>

                  {del.failureReason && (
                    <AlertBanner tone="danger" title="Failure reason" message={del.failureReason} />
                  )}
                </Card>
              ))}

              <Card>
                <Pagination
                  page={historyData?.page ?? 0}
                  totalPages={historyData?.totalPages ?? 0}
                  totalElements={historyData?.totalElements ?? 0}
                  onPageChange={setHistoryPage}
                />
              </Card>
            </div>
          )}
        </div>
      )}

      {/* Inspect Pickup & OTP Status Modal */}
      <Modal
        open={Boolean(inspectedDelivery)}
        onClose={() => setInspectedDelivery(null)}
        title="Pickup & Delivery OTP Details"
        subtitle={
          inspectedDelivery
            ? `${inspectedDelivery.foodName} • ${inspectedDelivery.claimedQuantity} ${inspectedDelivery.quantityUnit}`
            : ''
        }
        footer={
          <Button variant="obsidian" size="sm" onClick={() => setInspectedDelivery(null)}>
            Close
          </Button>
        }
      >
        {inspectedDelivery && (
          <div className="space-y-3 text-xs">
            <div className="flex items-center justify-between">
              <span className="text-ink-muted">Current Delivery Status</span>
              <StatusBadge status={inspectedDelivery.status} />
            </div>

            <div className="space-y-1.5 rounded-xl border border-line bg-subtle/40 p-3">
              <p>
                <span className="font-semibold text-ink">Pickup:</span> {inspectedDelivery.providerOrgName} —{' '}
                {inspectedDelivery.pickupAddress}
              </p>
              <p>
                <span className="font-semibold text-ink">Dropoff:</span> {inspectedDelivery.ngoOrgName} —{' '}
                {inspectedDelivery.dropoffAddress}
              </p>
            </div>

            <div className="grid grid-cols-2 gap-2 rounded-xl border border-line p-3">
              <div>
                <p className="text-ink-muted">Pickup OTP</p>
                <p className="font-medium text-ink">
                  {inspectedDelivery.pickupOtpIssued ? 'Issued by Provider' : 'Pending Provider Issue'}
                </p>
                <p className="text-[11px] text-ink-muted">
                  Attempts: {inspectedDelivery.pickupOtpAttempts ?? 0} / 5
                  {inspectedDelivery.pickupOtpExpiresAt
                    ? ` • exp. ${formatDateTime(inspectedDelivery.pickupOtpExpiresAt)}`
                    : ''}
                </p>
              </div>
              <div>
                <p className="text-ink-muted">Delivery OTP (NGO Handoff)</p>
                <p className="font-medium text-ink">
                  {inspectedDelivery.deliveryOtpIssued ? 'Issued by NGO' : 'Pending NGO Issue'}
                </p>
                <p className="text-[11px] text-ink-muted">
                  Attempts: {inspectedDelivery.deliveryOtpAttempts ?? 0} / 5
                  {inspectedDelivery.deliveryOtpExpiresAt
                    ? ` • exp. ${formatDateTime(inspectedDelivery.deliveryOtpExpiresAt)}`
                    : ''}
                </p>
              </div>
            </div>

            <dl className="grid grid-cols-3 gap-2 rounded-xl border border-line p-3">
              <div>
                <dt className="text-ink-muted">Picked Up</dt>
                <dd className="font-medium text-ink">{formatDateTime(inspectedDelivery.pickedUpAt)}</dd>
              </div>
              <div>
                <dt className="text-ink-muted">Delivered</dt>
                <dd className="font-medium text-ink">{formatDateTime(inspectedDelivery.deliveredAt)}</dd>
              </div>
              <div>
                <dt className="text-ink-muted">Verified</dt>
                <dd className="font-medium text-ink">{formatDateTime(inspectedDelivery.verifiedAt)}</dd>
              </div>
            </dl>

            <AlertBanner
              tone="info"
              message="For security, plaintext OTPs are never displayed to volunteers automatically. Obtain the Pickup OTP directly from the Provider at pickup; the NGO verifies Delivery OTP at dropoff."
            />
          </div>
        )}
      </Modal>

      {/* Reject / Release Assignment Modal */}
      <Modal
        open={Boolean(unassignModal)}
        onClose={() => !unassignSubmitting && setUnassignModal(null)}
        title={unassignModal?.mode === 'REJECT' ? 'Reject Assigned Task' : 'Release Assignment'}
        subtitle={unassignModal?.item?.foodName || ''}
        footer={
          <>
            <Button
              variant="secondary"
              size="sm"
              onClick={() => setUnassignModal(null)}
              disabled={unassignSubmitting}
            >
              Cancel
            </Button>
            <Button
              type="submit"
              form="unassign-form"
              variant="danger"
              size="sm"
              loading={unassignSubmitting}
            >
              {unassignModal?.mode === 'REJECT' ? 'Confirm Reject' : 'Confirm Release'}
            </Button>
          </>
        }
      >
        <form id="unassign-form" onSubmit={handleConfirmUnassign} className="space-y-3" noValidate>
          {unassignError && <AlertBanner tone="danger" message={unassignError} />}
          <p className="text-xs text-ink-secondary">
            Returning this task before pickup makes it immediately available to other verified volunteers.
          </p>
          <Textarea
            id="unassign-reason"
            label="Reason"
            rows={3}
            maxLength={255}
            value={unassignReason}
            onChange={(e) => {
              setUnassignReason(e.target.value);
              setUnassignError(null);
            }}
            placeholder="e.g. Unable to reach pickup location before deadline..."
            required
          />
        </form>
      </Modal>

      {/* Pickup OTP Verification Modal */}
      <Modal
        open={Boolean(pickupTarget)}
        onClose={() => !pickupSubmitting && setPickupTarget(null)}
        title="Verify Pickup OTP"
        subtitle={
          pickupTarget ? `${pickupTarget.foodName} • ${pickupTarget.providerOrgName}` : ''
        }
        footer={
          <>
            <Button
              variant="secondary"
              size="sm"
              onClick={() => setPickupTarget(null)}
              disabled={pickupSubmitting}
            >
              Cancel
            </Button>
            <Button
              type="submit"
              form="pickup-otp-form"
              variant="obsidian"
              size="sm"
              loading={pickupSubmitting}
              iconLeft={<KeyRound className="h-4 w-4" />}
            >
              Verify Pickup
            </Button>
          </>
        }
      >
        <form id="pickup-otp-form" onSubmit={handleVerifyPickup} className="space-y-4" noValidate>
          {pickupError && <AlertBanner tone="danger" message={pickupError} />}
          <Input
            id="volunteer-pickup-otp"
            label="6-Digit Provider Pickup OTP"
            value={pickupOtp}
            onChange={(e) => {
              setPickupOtp(e.target.value);
              setPickupError(null);
            }}
            placeholder="e.g. 482910"
            maxLength={6}
            inputMode="numeric"
            autoComplete="one-time-code"
            required
          />
          <Textarea
            id="volunteer-pickup-notes"
            label="Pickup Condition Notes (optional)"
            rows={3}
            maxLength={500}
            value={pickupNotes}
            onChange={(e) => setPickupNotes(e.target.value)}
            placeholder="Record container count, seal check, or temperature notes..."
          />
        </form>
      </Modal>

      {/* Mark Delivered Modal */}
      <Modal
        open={Boolean(deliverTarget)}
        onClose={() => !deliverSubmitting && setDeliverTarget(null)}
        title="Mark Arrived at NGO"
        subtitle={deliverTarget ? `${deliverTarget.foodName} → ${deliverTarget.ngoOrgName}` : ''}
        footer={
          <>
            <Button
              variant="secondary"
              size="sm"
              onClick={() => setDeliverTarget(null)}
              disabled={deliverSubmitting}
            >
              Cancel
            </Button>
            <Button
              type="submit"
              form="mark-delivered-form"
              variant="obsidian"
              size="sm"
              loading={deliverSubmitting}
              iconLeft={<PackageCheck className="h-4 w-4" />}
            >
              Confirm Arrival
            </Button>
          </>
        }
      >
        <form id="mark-delivered-form" onSubmit={handleConfirmDelivered} className="space-y-3" noValidate>
          {deliverError && <AlertBanner tone="danger" message={deliverError} />}
          <p className="text-xs text-ink-secondary">
            Once marked arrived, the NGO verifies completion using their Delivery OTP so your run is finalized.
          </p>
          <Textarea
            id="volunteer-delivery-notes"
            label="Arrival / Handoff Notes (optional)"
            rows={3}
            maxLength={500}
            value={deliveryNotes}
            onChange={(e) => setDeliveryNotes(e.target.value)}
            placeholder="Delivered at main NGO gate..."
          />
        </form>
      </Modal>

      {/* Fail Delivery Modal */}
      <Modal
        open={Boolean(failTarget)}
        onClose={() => !failSubmitting && setFailTarget(null)}
        title="Report Delivery Failure"
        subtitle={failTarget?.foodName || ''}
        footer={
          <>
            <Button
              variant="secondary"
              size="sm"
              onClick={() => setFailTarget(null)}
              disabled={failSubmitting}
            >
              Keep Active
            </Button>
            <Button
              type="submit"
              form="fail-delivery-form"
              variant="danger"
              size="sm"
              loading={failSubmitting}
            >
              Confirm Failure
            </Button>
          </>
        }
      >
        <form id="fail-delivery-form" onSubmit={handleConfirmFail} className="space-y-3" noValidate>
          {failError && <AlertBanner tone="danger" message={failError} />}
          <Textarea
            id="fail-delivery-reason"
            label="Failure Reason"
            rows={3}
            maxLength={255}
            value={failReason}
            onChange={(e) => {
              setFailReason(e.target.value);
              setFailError(null);
            }}
            placeholder="Explain why the food could not be picked up or delivered..."
            required
          />
        </form>
      </Modal>
    </AppShell>
  );
}
