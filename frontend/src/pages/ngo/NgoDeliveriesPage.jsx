import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { CheckCircle2, Eye, KeyRound, ShieldCheck, Truck, UserPlus } from 'lucide-react';
import { claimsApi } from '../../api/claimsApi';
import { deliveriesApi } from '../../api/deliveriesApi';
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
  Spinner,
  StatusBadge,
  Textarea,
} from '../../components/ui';
import { formatDateTime, formatEnumLabel } from '../../utils/formatters';
import { AssignVolunteerModal } from './AssignVolunteerModal';

const ACTIVE_DELIVERY_STATUSES = ['PENDING_ASSIGNMENT', 'ASSIGNED', 'PICKED_UP', 'IN_TRANSIT', 'DELIVERED'];
const OTP_ISSUE_STATUSES = ['ASSIGNED', 'PICKED_UP', 'IN_TRANSIT', 'DELIVERED'];

export function NgoDeliveriesPage() {
  const [viewMode, setViewMode] = useState('ACTIVE');
  const [page, setPage] = useState(0);
  const [pageData, setPageData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [feedback, setFeedback] = useState(null);
  const [busyId, setBusyId] = useState(null);

  const [assignTarget, setAssignTarget] = useState(null);
  const [inspectedDelivery, setInspectedDelivery] = useState(null);
  const [inspectLoading, setInspectLoading] = useState(false);

  const [issuedOtp, setIssuedOtp] = useState(null);

  const [verifyTarget, setVerifyTarget] = useState(null);
  const [deliveryOtp, setDeliveryOtp] = useState('');
  const [verifyNotes, setVerifyNotes] = useState('');
  const [verifyError, setVerifyError] = useState(null);
  const [verifying, setVerifying] = useState(false);

  const loadDeliveries = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await claimsApi.getMyClaims({ page, size: 20 });
      setPageData(data);
    } catch (err) {
      setError(err.message || 'Unable to load NGO deliveries');
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    loadDeliveries();
  }, [loadDeliveries]);

  const handleInspect = async (deliveryId) => {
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

  const handleIssueDeliveryOtp = async (claim) => {
    setBusyId(claim.deliveryId);
    setError(null);
    try {
      const otpPayload = await deliveriesApi.issueDeliveryOtp(claim.deliveryId);
      setIssuedOtp({ ...otpPayload, foodName: claim.foodName });
      setFeedback(`Issued a fresh 6-digit delivery OTP for "${claim.foodName}".`);
      await loadDeliveries();
    } catch (err) {
      setError(err.message || 'Unable to issue delivery OTP');
    } finally {
      setBusyId(null);
    }
  };

  const handleVerifyDelivery = async (e) => {
    e.preventDefault();
    if (!verifyTarget) return;
    const trimmedOtp = deliveryOtp.trim();
    if (!/^[0-9]{6}$/.test(trimmedOtp)) {
      setVerifyError('Enter the 6-digit numeric delivery OTP.');
      return;
    }

    setVerifying(true);
    setVerifyError(null);
    try {
      await deliveriesApi.verifyDelivery(verifyTarget.deliveryId, {
        deliveryOtp: trimmedOtp,
        notes: verifyNotes.trim() || undefined,
      });
      setFeedback(`Verified delivery completion for "${verifyTarget.foodName}".`);
      setVerifyTarget(null);
      setDeliveryOtp('');
      setVerifyNotes('');
      await loadDeliveries();
    } catch (err) {
      setVerifyError(err.message || 'Delivery OTP verification failed');
    } finally {
      setVerifying(false);
    }
  };

  const claimsWithDelivery = (pageData?.content || []).filter((c) => Boolean(c.deliveryId));
  const displayedClaims =
    viewMode === 'ACTIVE'
      ? claimsWithDelivery.filter((c) => ACTIVE_DELIVERY_STATUSES.includes(c.deliveryStatus))
      : claimsWithDelivery;

  return (
    <AppShell
      title="Active Deliveries"
      subtitle="Assign volunteers, inspect handoffs, issue one-time delivery OTPs, and verify final dropoffs"
      actions={
        <div className="flex flex-wrap items-center gap-2">
          <Button
            variant={viewMode === 'ACTIVE' ? 'obsidian' : 'secondary'}
            size="sm"
            onClick={() => setViewMode('ACTIVE')}
          >
            Active Only
          </Button>
          <Button
            variant={viewMode === 'ALL' ? 'obsidian' : 'secondary'}
            size="sm"
            onClick={() => setViewMode('ALL')}
          >
            All Deliveries
          </Button>
        </div>
      }
    >
      {error && <AlertBanner tone="danger" title="Delivery action failed" message={error} />}
      {feedback && <AlertBanner tone="success" message={feedback} />}

      {loading ? (
        <Spinner label="Loading deliveries..." />
      ) : displayedClaims.length === 0 ? (
        <EmptyState
          icon={<Truck className="h-6 w-6" />}
          title={viewMode === 'ACTIVE' ? 'No active deliveries right now' : 'No deliveries found'}
          description="Deliveries are created once a claim is approved or auto-approved."
          action={
            <Link to="/claims">
              <Button variant="obsidian" size="sm">
                View My Claims
              </Button>
            </Link>
          }
        />
      ) : (
        <div className="space-y-4">
          {displayedClaims.map((claim) => {
            const canAssign = claim.deliveryStatus === 'PENDING_ASSIGNMENT';
            const canIssueOtp = OTP_ISSUE_STATUSES.includes(claim.deliveryStatus);
            const canVerify = claim.deliveryStatus === 'DELIVERED';

            return (
              <Card key={claim.id} className="space-y-4">
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <h2 className="text-base font-bold text-ink">{claim.foodName}</h2>
                      <StatusBadge status={claim.deliveryStatus || claim.status} />
                      <Badge tone="neutral">{claim.claimedQuantity} units</Badge>
                    </div>
                    <p className="mt-1 text-xs text-ink-muted">
                      From <span className="font-medium text-ink">{claim.providerOrgName}</span> to{' '}
                      <span className="font-medium text-ink">{claim.ngoOrgName}</span>
                    </p>
                  </div>

                  <div className="flex flex-wrap items-center gap-2">
                    <Button
                      variant="secondary"
                      size="sm"
                      iconLeft={<Eye className="h-3.5 w-3.5" />}
                      loading={inspectLoading}
                      onClick={() => handleInspect(claim.deliveryId)}
                    >
                      Inspect
                    </Button>
                    {canAssign && (
                      <Button
                        variant="obsidian"
                        size="sm"
                        iconLeft={<UserPlus className="h-3.5 w-3.5" />}
                        onClick={() => setAssignTarget(claim)}
                      >
                        Assign Volunteer
                      </Button>
                    )}
                    {canIssueOtp && (
                      <Button
                        variant="secondary"
                        size="sm"
                        iconLeft={<KeyRound className="h-3.5 w-3.5" />}
                        loading={busyId === claim.deliveryId}
                        onClick={() => handleIssueDeliveryOtp(claim)}
                      >
                        Issue Delivery OTP
                      </Button>
                    )}
                    {canVerify && (
                      <Button
                        variant="obsidian"
                        size="sm"
                        iconLeft={<ShieldCheck className="h-3.5 w-3.5" />}
                        onClick={() => {
                          setVerifyTarget(claim);
                          setDeliveryOtp('');
                          setVerifyNotes('');
                          setVerifyError(null);
                        }}
                      >
                        Verify Delivery
                      </Button>
                    )}
                  </div>
                </div>

                <div className="grid gap-3 rounded-xl border border-line bg-subtle/40 p-3 text-xs sm:grid-cols-3">
                  <div>
                    <span className="text-ink-muted">Claim Status</span>
                    <p className="mt-0.5 font-semibold text-ink">{formatEnumLabel(claim.status)}</p>
                  </div>
                  <div>
                    <span className="text-ink-muted">Pickup OTP Issued</span>
                    <p className="mt-0.5 font-medium text-ink">{claim.pickupOtpIssued ? 'Yes' : 'No'}</p>
                  </div>
                  <div>
                    <span className="text-ink-muted">Delivery OTP Issued</span>
                    <p className="mt-0.5 font-medium text-ink">{claim.deliveryOtpIssued ? 'Yes' : 'No'}</p>
                  </div>
                </div>
              </Card>
            );
          })}

          <Card>
            <Pagination
              page={pageData?.page ?? 0}
              totalPages={pageData?.totalPages ?? 0}
              totalElements={pageData?.totalElements ?? 0}
              onPageChange={setPage}
            />
          </Card>
        </div>
      )}

      <AssignVolunteerModal
        claim={assignTarget}
        open={Boolean(assignTarget)}
        onClose={() => setAssignTarget(null)}
        onAssigned={async () => {
          setFeedback(`Assigned volunteer for "${assignTarget?.foodName}".`);
          await loadDeliveries();
        }}
      />

      <Modal
        open={Boolean(inspectedDelivery)}
        onClose={() => setInspectedDelivery(null)}
        title="Delivery Timeline & Details"
        subtitle={inspectedDelivery ? `${inspectedDelivery.foodName} • ${inspectedDelivery.claimedQuantity} ${inspectedDelivery.quantityUnit}` : ''}
        footer={
          <Button variant="obsidian" size="sm" onClick={() => setInspectedDelivery(null)}>
            Close
          </Button>
        }
      >
        {inspectedDelivery && (
          <div className="space-y-3 text-xs">
            <div className="flex items-center justify-between">
              <span className="text-ink-muted">Current Status</span>
              <StatusBadge status={inspectedDelivery.status} />
            </div>
            <div className="rounded-xl border border-line bg-subtle/40 p-3 space-y-1.5">
              <p>
                <span className="font-semibold text-ink">Pickup:</span> {inspectedDelivery.providerOrgName} —{' '}
                {inspectedDelivery.pickupAddress}
              </p>
              <p>
                <span className="font-semibold text-ink">Dropoff:</span> {inspectedDelivery.ngoOrgName} —{' '}
                {inspectedDelivery.dropoffAddress}
              </p>
            </div>
            <dl className="grid grid-cols-2 gap-2 rounded-xl border border-line p-3">
              <div>
                <dt className="text-ink-muted">Picked Up At</dt>
                <dd className="font-medium text-ink">{formatDateTime(inspectedDelivery.pickedUpAt)}</dd>
              </div>
              <div>
                <dt className="text-ink-muted">Delivered At</dt>
                <dd className="font-medium text-ink">{formatDateTime(inspectedDelivery.deliveredAt)}</dd>
              </div>
              <div>
                <dt className="text-ink-muted">Verified At</dt>
                <dd className="font-medium text-ink">{formatDateTime(inspectedDelivery.verifiedAt)}</dd>
              </div>
              <div>
                <dt className="text-ink-muted">Delivery OTP Attempts</dt>
                <dd className="font-medium text-ink">
                  {inspectedDelivery.deliveryOtpAttempts ?? 0} / 5
                  {inspectedDelivery.deliveryOtpExpiresAt
                    ? ` (exp. ${formatDateTime(inspectedDelivery.deliveryOtpExpiresAt)})`
                    : ''}
                </dd>
              </div>
            </dl>
            {inspectedDelivery.pickupNotes && (
              <p className="text-ink-secondary">
                <span className="font-semibold text-ink">Pickup notes:</span> {inspectedDelivery.pickupNotes}
              </p>
            )}
            {inspectedDelivery.deliveryNotes && (
              <p className="text-ink-secondary">
                <span className="font-semibold text-ink">Delivery notes:</span> {inspectedDelivery.deliveryNotes}
              </p>
            )}
            {inspectedDelivery.failureReason && (
              <AlertBanner tone="danger" title="Failure reason" message={inspectedDelivery.failureReason} />
            )}
          </div>
        )}
      </Modal>

      <Modal
        open={Boolean(issuedOtp)}
        onClose={() => setIssuedOtp(null)}
        title="One-Time Delivery OTP"
        subtitle={issuedOtp ? issuedOtp.foodName : ''}
        footer={
          <Button variant="obsidian" size="sm" onClick={() => setIssuedOtp(null)}>
            Done
          </Button>
        }
      >
        {issuedOtp && (
          <div className="space-y-3 text-center">
            <AlertBanner
              tone="info"
              message="Only the receiving NGO and admins can generate and view this code. Share it strictly at handoff verification."
            />
            <div className="rounded-2xl border border-line bg-subtle py-5">
              <p className="text-[11px] font-semibold uppercase tracking-wider text-ink-muted">6-Digit Delivery OTP</p>
              <p className="mt-2 font-mono text-3xl font-bold tracking-[0.35em] text-ink">{issuedOtp.otp}</p>
            </div>
            <p className="text-xs text-ink-muted">
              Expires at {formatDateTime(issuedOtp.expiresAt)} • Max {issuedOtp.maxAttempts} attempts
            </p>
          </div>
        )}
      </Modal>

      <Modal
        open={Boolean(verifyTarget)}
        onClose={() => !verifying && setVerifyTarget(null)}
        title="Verify Delivery Completion"
        subtitle={verifyTarget ? `${verifyTarget.foodName} • ${verifyTarget.claimedQuantity} units` : ''}
        footer={
          <>
            <Button variant="secondary" size="sm" onClick={() => setVerifyTarget(null)} disabled={verifying}>
              Cancel
            </Button>
            <Button
              type="submit"
              form="verify-delivery-form"
              variant="obsidian"
              size="sm"
              loading={verifying}
              iconLeft={<CheckCircle2 className="h-4 w-4" />}
            >
              Complete Verification
            </Button>
          </>
        }
      >
        <form id="verify-delivery-form" onSubmit={handleVerifyDelivery} className="space-y-4" noValidate>
          {verifyError && <AlertBanner tone="danger" message={verifyError} />}
          <Input
            id="verify-delivery-otp"
            label="6-Digit Delivery OTP"
            value={deliveryOtp}
            onChange={(e) => {
              setDeliveryOtp(e.target.value);
              setVerifyError(null);
            }}
            placeholder="e.g. 482910"
            maxLength={6}
            inputMode="numeric"
            required
          />
          <Textarea
            id="verify-delivery-notes"
            label="Receiving Notes (optional)"
            rows={3}
            maxLength={1000}
            value={verifyNotes}
            onChange={(e) => setVerifyNotes(e.target.value)}
            placeholder="Record condition on arrival or recipient check-in notes..."
          />
        </form>
      </Modal>
    </AppShell>
  );
}
