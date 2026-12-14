import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  Ban,
  Check,
  ClipboardList,
  Edit3,
  KeyRound,
  XCircle,
} from 'lucide-react';
import { claimsApi } from '../../api/claimsApi';
import { deliveriesApi } from '../../api/deliveriesApi';
import { donationsApi } from '../../api/donationsApi';
import { AppShell } from '../../components/layout';
import {
  AlertBanner,
  Badge,
  Button,
  Card,
  CardHeader,
  EmptyState,
  Modal,
  Pagination,
  ProgressBar,
  Spinner,
  StatusBadge,
  Textarea,
} from '../../components/ui';
import { formatDateTime, formatEnumLabel } from '../../utils/formatters';

export function DonationDetailsPage() {
  const { donationId } = useParams();

  const [donation, setDonation] = useState(null);
  const [claimsPageData, setClaimsPageData] = useState(null);
  const [claimsPage, setClaimsPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [feedback, setFeedback] = useState(null);

  const [busyClaimId, setBusyClaimId] = useState(null);
  const [rejectTarget, setRejectTarget] = useState(null);
  const [rejectReason, setRejectReason] = useState('');
  const [rejectError, setRejectError] = useState(null);

  const [cancelOpen, setCancelOpen] = useState(false);
  const [cancelReason, setCancelReason] = useState('');
  const [cancelError, setCancelError] = useState(null);
  const [cancelling, setCancelling] = useState(false);

  const [issuedOtp, setIssuedOtp] = useState(null);

  const loadAll = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [don, claims] = await Promise.all([
        donationsApi.getById(donationId),
        claimsApi.getForDonation(donationId, { page: claimsPage, size: 10 }),
      ]);
      setDonation(don);
      setClaimsPageData(claims);
    } catch (err) {
      setError(err.message || 'Unable to load donation details');
    } finally {
      setLoading(false);
    }
  }, [donationId, claimsPage]);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const handleApproveClaim = async (claimId) => {
    setBusyClaimId(claimId);
    setFeedback(null);
    setError(null);
    try {
      await claimsApi.approve(claimId);
      setFeedback('Claim approved and delivery queued for volunteer assignment.');
      await loadAll();
    } catch (err) {
      setError(err.message || 'Failed to approve claim');
    } finally {
      setBusyClaimId(null);
    }
  };

  const handleRejectClaimSubmit = async (e) => {
    e.preventDefault();
    if (!rejectReason.trim()) {
      setRejectError('Rejection reason is required');
      return;
    }
    setBusyClaimId(rejectTarget.id);
    setRejectError(null);
    try {
      await claimsApi.reject(rejectTarget.id, rejectReason.trim());
      setFeedback('Claim rejected and quantity restored to your donation.');
      setRejectTarget(null);
      setRejectReason('');
      await loadAll();
    } catch (err) {
      setRejectError(err.message || 'Failed to reject claim');
    } finally {
      setBusyClaimId(null);
    }
  };

  const handleIssuePickupOtp = async (deliveryId, claimId) => {
    setBusyClaimId(claimId);
    setError(null);
    try {
      const otpRes = await deliveriesApi.issuePickupOtp(deliveryId);
      setIssuedOtp(otpRes);
      await loadAll();
    } catch (err) {
      setError(err.message || 'Unable to generate pickup OTP');
    } finally {
      setBusyClaimId(null);
    }
  };

  const handleCancelDonation = async (e) => {
    e.preventDefault();
    if (!cancelReason.trim()) {
      setCancelError('Cancellation reason is required');
      return;
    }
    setCancelling(true);
    setCancelError(null);
    try {
      await donationsApi.cancel(donationId, cancelReason.trim());
      setCancelOpen(false);
      setCancelReason('');
      setFeedback('Donation cancelled successfully.');
      await loadAll();
    } catch (err) {
      setCancelError(err.message || 'Unable to cancel donation');
    } finally {
      setCancelling(false);
    }
  };

  const claims = claimsPageData?.content || [];
  const isMutable = donation && ['AVAILABLE', 'PARTIALLY_CLAIMED', 'FULLY_CLAIMED'].includes(donation.status);

  return (
    <AppShell
      title={donation?.foodName || 'Donation Details'}
      subtitle={donation ? `${donation.providerOrgName} • ${donation.city}, ${donation.state}` : 'Inspect batch and claims'}
      primaryAction={
        <Link to="/donations">
          <Button variant="secondary" size="sm" className="h-10 rounded-full px-4" iconLeft={<ArrowLeft className="h-4 w-4" />}>
            My Donations
          </Button>
        </Link>
      }
    >
      {feedback && <AlertBanner tone="success" message={feedback} />}
      {error && <AlertBanner tone="danger" message={error} />}

      {loading ? (
        <Spinner label="Loading donation & claims..." />
      ) : donation ? (
        <>
          <Card>
            <div className="flex flex-wrap items-start justify-between gap-4">
              <div className="space-y-2">
                <div className="flex flex-wrap items-center gap-2">
                  <StatusBadge status={donation.status} />
                  <Badge tone="neutral">{formatEnumLabel(donation.foodCategory)}</Badge>
                  <Badge tone="neutral">{formatEnumLabel(donation.dietaryType)}</Badge>
                  <Badge tone="blue">
                    {donation.approvalPolicy === 'PROVIDER_APPROVAL_REQUIRED'
                      ? 'Manual Claim Approval'
                      : 'Auto Approve Claims'}
                  </Badge>
                </div>
                {donation.description && <p className="max-w-2xl text-sm text-ink-secondary">{donation.description}</p>}
              </div>

              {isMutable && (
                <div className="flex items-center gap-2">
                  <Link to={`/donations/${donation.id}/edit`}>
                    <Button variant="secondary" size="sm" iconLeft={<Edit3 className="h-3.5 w-3.5" />}>
                      Edit
                    </Button>
                  </Link>
                  <Button
                    variant="danger"
                    size="sm"
                    iconLeft={<Ban className="h-3.5 w-3.5" />}
                    onClick={() => {
                      setCancelOpen(true);
                      setCancelError(null);
                    }}
                  >
                    Cancel Batch
                  </Button>
                </div>
              )}
            </div>

            <div className="mt-5 grid gap-4 border-t border-line pt-5 sm:grid-cols-2 lg:grid-cols-4">
              <div>
                <p className="text-xs font-medium text-ink-muted">Stock Remaining</p>
                <p className="mt-1 text-lg font-bold text-ink tabular-nums">
                  {donation.availableQuantity} / {donation.totalQuantity} {donation.quantityUnit}
                </p>
                <ProgressBar
                  value={donation.totalQuantity - donation.availableQuantity}
                  max={donation.totalQuantity}
                  className="mt-2"
                />
              </div>
              <div>
                <p className="text-xs font-medium text-ink-muted">Pickup Deadline</p>
                <p className="mt-1 text-sm font-semibold text-ink">{formatDateTime(donation.pickupDeadline)}</p>
                <p className="mt-0.5 text-xs text-ink-muted">Expires: {formatDateTime(donation.expiryAt)}</p>
              </div>
              <div>
                <p className="text-xs font-medium text-ink-muted">Pickup Address</p>
                <p className="mt-1 text-sm font-medium text-ink">{donation.pickupAddress}</p>
                <p className="mt-0.5 text-xs text-ink-muted">
                  {donation.city}, {donation.state}
                </p>
              </div>
              <div>
                <p className="text-xs font-medium text-ink-muted">Storage Instructions</p>
                <p className="mt-1 text-sm text-ink-secondary">{donation.storageInstructions || 'Standard handling'}</p>
              </div>
            </div>
          </Card>

          <Card>
            <CardHeader
              title="Incoming Claims"
              subtitle="Review NGO requests, approve or reject pending claims, and issue one-time Pickup OTPs"
            />

            <div className="mt-4">
              {claims.length === 0 ? (
                <EmptyState
                  icon={<ClipboardList className="h-6 w-6" />}
                  title="No claims on this donation yet"
                  description="When verified NGOs claim portions of this batch, they will appear here."
                />
              ) : (
                <>
                  <div className="space-y-3">
                    {claims.map((claim) => (
                      <div
                        key={claim.id}
                        className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-line p-4"
                      >
                        <div className="space-y-1">
                          <div className="flex flex-wrap items-center gap-2">
                            <p className="text-sm font-semibold text-ink">{claim.ngoOrgName}</p>
                            <StatusBadge status={claim.status} />
                            {claim.deliveryStatus && <StatusBadge status={claim.deliveryStatus} />}
                          </div>
                          <p className="text-xs text-ink-secondary tabular-nums">
                            Claimed <span className="font-semibold text-ink">{claim.claimedQuantity}</span>{' '}
                            {donation.quantityUnit} • Requested {formatDateTime(claim.claimedAt)}
                          </p>
                          {claim.notes && <p className="text-xs text-ink-muted">Note: {claim.notes}</p>}
                          {claim.cancellationReason && (
                            <p className="text-xs text-dangerbrand">Reason: {claim.cancellationReason}</p>
                          )}
                        </div>

                        <div className="flex flex-wrap items-center gap-2">
                          {claim.status === 'PENDING_APPROVAL' && (
                            <>
                              <Button
                                variant="lime"
                                size="sm"
                                loading={busyClaimId === claim.id}
                                iconLeft={<Check className="h-3.5 w-3.5" />}
                                onClick={() => handleApproveClaim(claim.id)}
                              >
                                Approve Claim
                              </Button>
                              <Button
                                variant="secondary"
                                size="sm"
                                disabled={busyClaimId === claim.id}
                                iconLeft={<XCircle className="h-3.5 w-3.5 text-dangerbrand" />}
                                onClick={() => {
                                  setRejectTarget(claim);
                                  setRejectReason('');
                                  setRejectError(null);
                                }}
                              >
                                Reject
                              </Button>
                            </>
                          )}

                          {claim.deliveryId && claim.deliveryStatus === 'ASSIGNED' && (
                            <Button
                              variant="obsidian"
                              size="sm"
                              loading={busyClaimId === claim.id}
                              iconLeft={<KeyRound className="h-3.5 w-3.5" />}
                              onClick={() => handleIssuePickupOtp(claim.deliveryId, claim.id)}
                            >
                              {claim.pickupOtpIssued ? 'Regenerate Pickup OTP' : 'Issue Pickup OTP'}
                            </Button>
                          )}
                        </div>
                      </div>
                    ))}
                  </div>

                  <Pagination
                    page={claimsPageData?.page ?? 0}
                    totalPages={claimsPageData?.totalPages ?? 0}
                    totalElements={claimsPageData?.totalElements ?? 0}
                    onPageChange={setClaimsPage}
                  />
                </>
              )}
            </div>
          </Card>
        </>
      ) : null}

      {/* Reject Claim Modal */}
      <Modal
        open={Boolean(rejectTarget)}
        onClose={() => !busyClaimId && setRejectTarget(null)}
        title="Reject Pending Claim"
        subtitle={rejectTarget ? `Rejecting ${rejectTarget.ngoOrgName}'s claim restores ${rejectTarget.claimedQuantity} units.` : ''}
      >
        <form onSubmit={handleRejectClaimSubmit} className="space-y-4">
          {rejectError && <AlertBanner tone="danger" message={rejectError} />}
          <Textarea
            id="reject-claim-reason"
            label="Rejection Reason"
            placeholder="Explain why this claim cannot be fulfilled..."
            value={rejectReason}
            onChange={(e) => setRejectReason(e.target.value)}
            required
          />
          <div className="flex justify-end gap-2">
            <Button variant="secondary" onClick={() => setRejectTarget(null)}>
              Back
            </Button>
            <Button type="submit" variant="danger" loading={Boolean(busyClaimId)}>
              Confirm Rejection
            </Button>
          </div>
        </form>
      </Modal>

      {/* Cancel Donation Modal */}
      <Modal
        open={cancelOpen}
        onClose={() => !cancelling && setCancelOpen(false)}
        title="Cancel Donation"
        subtitle="Only allowed before any claim has been picked up."
      >
        <form onSubmit={handleCancelDonation} className="space-y-4">
          {cancelError && <AlertBanner tone="danger" message={cancelError} />}
          <Textarea
            id="detail-cancel-reason"
            label="Cancellation Reason"
            value={cancelReason}
            onChange={(e) => setCancelReason(e.target.value)}
            required
          />
          <div className="flex justify-end gap-2">
            <Button variant="secondary" onClick={() => setCancelOpen(false)} disabled={cancelling}>
              Keep Batch
            </Button>
            <Button type="submit" variant="danger" loading={cancelling}>
              Confirm Cancellation
            </Button>
          </div>
        </form>
      </Modal>

      {/* One-time Pickup OTP Modal */}
      <Modal
        open={Boolean(issuedOtp)}
        onClose={() => setIssuedOtp(null)}
        title="One-Time Pickup OTP"
        subtitle="Share this code verbally with the assigned volunteer at food handoff. Stored only as a BCrypt hash."
      >
        {issuedOtp && (
          <div className="space-y-4 text-center">
            <div className="rounded-2xl border border-limebrand/30 bg-limebrand-soft/60 py-5">
              <p className="text-xs font-semibold uppercase tracking-wider text-limebrand-deep">Pickup OTP</p>
              <p className="mt-2 text-4xl font-bold tracking-[0.28em] text-ink tabular-nums">{issuedOtp.otp}</p>
            </div>
            <p className="text-xs text-ink-muted">
              Expires {formatDateTime(issuedOtp.expiresAt)} • Max {issuedOtp.maxAttempts} failed attempts allowed
            </p>
            <Button variant="obsidian" className="w-full" onClick={() => setIssuedOtp(null)}>
              Done
            </Button>
          </div>
        )}
      </Modal>
    </AppShell>
  );
}
