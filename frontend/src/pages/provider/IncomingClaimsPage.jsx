import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Check, ClipboardList, Eye, KeyRound, XCircle } from 'lucide-react';
import { claimsApi } from '../../api/claimsApi';
import { deliveriesApi } from '../../api/deliveriesApi';
import { donationsApi } from '../../api/donationsApi';
import { AppShell } from '../../components/layout';
import {
  AlertBanner,
  Button,
  Card,
  EmptyState,
  Modal,
  Pagination,
  Select,
  Spinner,
  StatusBadge,
  Textarea,
} from '../../components/ui';
import { formatDateTime } from '../../utils/formatters';

export function IncomingClaimsPage() {
  const [donations, setDonations] = useState([]);
  const [selectedDonationId, setSelectedDonationId] = useState('');
  const [claimsPageData, setClaimsPageData] = useState(null);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [feedback, setFeedback] = useState(null);
  const [busyId, setBusyId] = useState(null);

  const [rejectTarget, setRejectTarget] = useState(null);
  const [rejectReason, setRejectReason] = useState('');
  const [rejectError, setRejectError] = useState(null);
  const [issuedOtp, setIssuedOtp] = useState(null);

  useEffect(() => {
    let active = true;
    donationsApi
      .getMyDonations({ page: 0, size: 50, sortBy: 'createdAt', sortDir: 'desc' })
      .then((res) => {
        if (!active) return;
        const list = res?.content || [];
        setDonations(list);
        if (list.length > 0) {
          setSelectedDonationId(list[0].id);
        } else {
          setLoading(false);
        }
      })
      .catch((err) => {
        if (active) {
          setError(err.message || 'Unable to load donations');
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, []);

  const loadClaims = useCallback(async () => {
    if (!selectedDonationId) return;
    setLoading(true);
    setError(null);
    try {
      const data = await claimsApi.getForDonation(selectedDonationId, { page, size: 10 });
      setClaimsPageData(data);
    } catch (err) {
      setError(err.message || 'Unable to load claims');
    } finally {
      setLoading(false);
    }
  }, [selectedDonationId, page]);

  useEffect(() => {
    loadClaims();
  }, [loadClaims]);

  const handleApprove = async (claimId) => {
    setBusyId(claimId);
    setFeedback(null);
    setError(null);
    try {
      await claimsApi.approve(claimId);
      setFeedback('Claim approved successfully.');
      await loadClaims();
    } catch (err) {
      setError(err.message || 'Unable to approve claim');
    } finally {
      setBusyId(null);
    }
  };

  const handleRejectSubmit = async (e) => {
    e.preventDefault();
    if (!rejectReason.trim()) {
      setRejectError('Rejection reason is required');
      return;
    }
    setBusyId(rejectTarget.id);
    setRejectError(null);
    try {
      await claimsApi.reject(rejectTarget.id, rejectReason.trim());
      setFeedback('Claim rejected and quantity restored.');
      setRejectTarget(null);
      setRejectReason('');
      await loadClaims();
    } catch (err) {
      setRejectError(err.message || 'Unable to reject claim');
    } finally {
      setBusyId(null);
    }
  };

  const handleIssueOtp = async (deliveryId, claimId) => {
    setBusyId(claimId);
    setError(null);
    try {
      const otp = await deliveriesApi.issuePickupOtp(deliveryId);
      setIssuedOtp(otp);
    } catch (err) {
      setError(err.message || 'Unable to issue pickup OTP');
    } finally {
      setBusyId(null);
    }
  };

  const claims = claimsPageData?.content || [];

  return (
    <AppShell
      title="Incoming Claims"
      subtitle="Inspect NGO claims per donation, approve or reject requests, and issue Pickup OTPs."
    >
      {feedback && <AlertBanner tone="success" message={feedback} />}
      {error && <AlertBanner tone="danger" message={error} />}

      {donations.length > 0 && (
        <Card>
          <div className="flex flex-wrap items-end justify-between gap-3">
            <div className="min-w-[260px] flex-1 max-w-md">
              <Select
                id="claims-donation-select"
                label="Select Donation Batch"
                value={selectedDonationId}
                onChange={(e) => {
                  setSelectedDonationId(e.target.value);
                  setPage(0);
                }}
              >
                {donations.map((d) => (
                  <option key={d.id} value={d.id}>
                    {d.foodName} ({d.status} • {d.availableQuantity}/{d.totalQuantity} {d.quantityUnit})
                  </option>
                ))}
              </Select>
            </div>
            {selectedDonationId && (
              <Link to={`/donations/${selectedDonationId}`}>
                <Button variant="secondary" size="md" iconLeft={<Eye className="h-4 w-4" />}>
                  Open Donation Details
                </Button>
              </Link>
            )}
          </div>
        </Card>
      )}

      <Card>
        {loading ? (
          <Spinner label="Loading incoming claims..." />
        ) : donations.length === 0 ? (
          <EmptyState
            icon={<ClipboardList className="h-6 w-6" />}
            title="No donations published yet"
            description="Publish a surplus donation first to receive NGO claims."
            action={
              <Link to="/donations/new">
                <Button variant="obsidian" size="sm">
                  Publish Donation
                </Button>
              </Link>
            }
          />
        ) : claims.length === 0 ? (
          <EmptyState
            icon={<ClipboardList className="h-6 w-6" />}
            title="No claims submitted on this donation"
            description="Select another donation or wait for verified NGOs to claim this batch."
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
                      Quantity: <span className="font-semibold text-ink">{claim.claimedQuantity}</span> • Claimed{' '}
                      {formatDateTime(claim.claimedAt)}
                    </p>
                    {claim.notes && <p className="text-xs text-ink-muted">Note: {claim.notes}</p>}
                  </div>

                  <div className="flex flex-wrap items-center gap-2">
                    {claim.status === 'PENDING_APPROVAL' && (
                      <>
                        <Button
                          variant="lime"
                          size="sm"
                          loading={busyId === claim.id}
                          iconLeft={<Check className="h-3.5 w-3.5" />}
                          onClick={() => handleApprove(claim.id)}
                        >
                          Approve
                        </Button>
                        <Button
                          variant="secondary"
                          size="sm"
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
                        loading={busyId === claim.id}
                        iconLeft={<KeyRound className="h-3.5 w-3.5" />}
                        onClick={() => handleIssueOtp(claim.deliveryId, claim.id)}
                      >
                        Issue Pickup OTP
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
              onPageChange={setPage}
            />
          </>
        )}
      </Card>

      <Modal
        open={Boolean(rejectTarget)}
        onClose={() => !busyId && setRejectTarget(null)}
        title="Reject Claim"
        subtitle="Provide a clear reason for the claiming NGO."
      >
        <form onSubmit={handleRejectSubmit} className="space-y-4">
          {rejectError && <AlertBanner tone="danger" message={rejectError} />}
          <Textarea
            id="incoming-reject-reason"
            label="Rejection Reason"
            value={rejectReason}
            onChange={(e) => setRejectReason(e.target.value)}
            required
          />
          <div className="flex justify-end gap-2">
            <Button variant="secondary" onClick={() => setRejectTarget(null)}>
              Cancel
            </Button>
            <Button type="submit" variant="danger" loading={Boolean(busyId)}>
              Confirm Rejection
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={Boolean(issuedOtp)}
        onClose={() => setIssuedOtp(null)}
        title="One-Time Pickup OTP"
        subtitle="Provide this 6-digit OTP to the assigned courier upon food handoff."
      >
        {issuedOtp && (
          <div className="space-y-4 text-center">
            <div className="rounded-2xl border border-limebrand/30 bg-limebrand-soft/60 py-5">
              <p className="text-4xl font-bold tracking-[0.28em] text-ink tabular-nums">{issuedOtp.otp}</p>
            </div>
            <p className="text-xs text-ink-muted">Expires {formatDateTime(issuedOtp.expiresAt)}</p>
            <Button variant="obsidian" className="w-full" onClick={() => setIssuedOtp(null)}>
              Done
            </Button>
          </div>
        )}
      </Modal>
    </AppShell>
  );
}
