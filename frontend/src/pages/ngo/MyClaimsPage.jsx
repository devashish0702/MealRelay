import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ClipboardList, Compass, Eye, Truck, UserPlus, XCircle } from 'lucide-react';
import { claimsApi } from '../../api/claimsApi';
import { organizationsApi } from '../../api/organizationsApi';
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
import { AssignVolunteerModal } from './AssignVolunteerModal';

const CLAIM_STATUS_OPTIONS = [
  { value: '', label: 'All claim statuses' },
  { value: 'PENDING_APPROVAL', label: 'Pending Approval' },
  { value: 'CLAIMED', label: 'Claimed' },
  { value: 'VOLUNTEER_ASSIGNED', label: 'Volunteer Assigned' },
  { value: 'PICKED_UP', label: 'Picked Up' },
  { value: 'DELIVERED', label: 'Delivered' },
  { value: 'VERIFIED', label: 'Verified' },
  { value: 'CANCELLED', label: 'Cancelled' },
  { value: 'REJECTED', label: 'Rejected' },
  { value: 'EXPIRED', label: 'Expired' },
];

const CANCELLABLE_STATUSES = ['PENDING_APPROVAL', 'CLAIMED', 'VOLUNTEER_ASSIGNED'];

export function MyClaimsPage() {
  const [ngoOrgs, setNgoOrgs] = useState([]);
  const [selectedOrgId, setSelectedOrgId] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [searchTerm, setSearchTerm] = useState('');
  const [page, setPage] = useState(0);
  const [pageData, setPageData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [feedback, setFeedback] = useState(null);

  const [cancelTarget, setCancelTarget] = useState(null);
  const [cancelReason, setCancelReason] = useState('');
  const [cancelError, setCancelError] = useState(null);
  const [cancelling, setCancelling] = useState(false);

  const [assignTarget, setAssignTarget] = useState(null);

  useEffect(() => {
    let active = true;
    organizationsApi
      .getMy()
      .then((list) => {
        if (!active) return;
        const ngos = (list || []).filter((m) => m.organization?.organizationType === 'NGO');
        setNgoOrgs(ngos);
      })
      .catch(() => {
        // Non-blocking; claims endpoint handles default memberships cleanly
      });
    return () => {
      active = false;
    };
  }, []);

  const loadClaims = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await claimsApi.getMyClaims({
        organizationId: selectedOrgId || undefined,
        status: statusFilter || undefined,
        page,
        size: 10,
      });
      setPageData(data);
    } catch (err) {
      setError(err.message || 'Unable to load your NGO claims');
    } finally {
      setLoading(false);
    }
  }, [selectedOrgId, statusFilter, page]);

  useEffect(() => {
    loadClaims();
  }, [loadClaims]);

  const handleConfirmCancel = async () => {
    if (!cancelTarget) return;
    const trimmed = cancelReason.trim();
    if (!trimmed) {
      setCancelError('Please provide a reason for cancelling this claim.');
      return;
    }
    if (trimmed.length > 255) {
      setCancelError('Reason must be 255 characters or fewer.');
      return;
    }

    setCancelling(true);
    setCancelError(null);
    try {
      await claimsApi.cancel(cancelTarget.id, trimmed);
      setFeedback(`Cancelled claim for "${cancelTarget.foodName}" and restored remaining quantity.`);
      setCancelTarget(null);
      setCancelReason('');
      await loadClaims();
    } catch (err) {
      setCancelError(err.message || 'Unable to cancel claim');
    } finally {
      setCancelling(false);
    }
  };

  const rawClaims = pageData?.content || [];
  const query = searchTerm.trim().toLowerCase();
  const visibleClaims = query
    ? rawClaims.filter(
        (c) =>
          c.foodName?.toLowerCase().includes(query) ||
          c.providerOrgName?.toLowerCase().includes(query) ||
          c.ngoOrgName?.toLowerCase().includes(query)
      )
    : rawClaims;

  return (
    <AppShell
      title="My Claims"
      subtitle="Track approval progress, volunteer assignments, and cancellations across your NGO claims"
      actions={
        <div className="flex flex-wrap items-center gap-2">
          <Link to="/deliveries/active">
            <Button variant="secondary" size="sm" iconLeft={<Truck className="h-4 w-4" />}>
              Active Deliveries
            </Button>
          </Link>
          <Link to="/discover">
            <Button variant="obsidian" size="sm" iconLeft={<Compass className="h-4 w-4" />}>
              Discover Food
            </Button>
          </Link>
        </div>
      }
    >
      {error && <AlertBanner tone="danger" title="Could not load claims" message={error} />}
      {feedback && <AlertBanner tone="success" message={feedback} />}

      <Card>
        <div className="grid gap-3 md:grid-cols-3">
          <Input
            id="claims-search"
            label="Filter visible results"
            value={searchTerm}
            onChange={(e) => setSearchTerm(e.target.value)}
            placeholder="Food name or provider..."
          />
          <Select
            id="claims-status-filter"
            label="Claim Status"
            value={statusFilter}
            onChange={(e) => {
              setPage(0);
              setStatusFilter(e.target.value);
            }}
          >
            {CLAIM_STATUS_OPTIONS.map((opt) => (
              <option key={opt.value} value={opt.value}>
                {opt.label}
              </option>
            ))}
          </Select>
          {ngoOrgs.length > 1 ? (
            <Select
              id="claims-org-filter"
              label="NGO Organization"
              value={selectedOrgId}
              onChange={(e) => {
                setPage(0);
                setSelectedOrgId(e.target.value);
              }}
            >
              <option value="">All my NGO organizations</option>
              {ngoOrgs.map((m) => (
                <option key={m.organization.id} value={m.organization.id}>
                  {m.organization.name}
                </option>
              ))}
            </Select>
          ) : (
            <div className="flex items-end">
              <div className="w-full rounded-xl border border-line bg-subtle/40 px-3 py-2.5 text-xs text-ink-muted">
                Showing real-time claim records ({pageData?.totalElements ?? 0} total)
              </div>
            </div>
          )}
        </div>
      </Card>

      {loading ? (
        <Spinner label="Loading your claims..." />
      ) : visibleClaims.length === 0 ? (
        <EmptyState
          icon={<ClipboardList className="h-6 w-6" />}
          title="No matching claims found"
          description={
            statusFilter || searchTerm
              ? 'Try clearing your status or keyword filter.'
              : 'Browse verified surplus batches to submit your first claim.'
          }
          action={
            <Link to="/discover">
              <Button variant="obsidian" size="sm">
                Discover Surplus Food
              </Button>
            </Link>
          }
        />
      ) : (
        <div className="space-y-4">
          {visibleClaims.map((claim) => {
            const canCancel = CANCELLABLE_STATUSES.includes(claim.status);
            const canAssignVolunteer = claim.status === 'CLAIMED' && Boolean(claim.deliveryId);

            return (
              <Card key={claim.id} className="space-y-4">
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <h2 className="text-base font-bold text-ink">{claim.foodName}</h2>
                      <StatusBadge status={claim.status} />
                      {claim.deliveryStatus && (
                        <Badge tone="info">Delivery: {formatEnumLabel(claim.deliveryStatus)}</Badge>
                      )}
                    </div>
                    <p className="mt-1 text-xs text-ink-muted">
                      Provider: <span className="font-medium text-ink">{claim.providerOrgName}</span> • Claimed by:{' '}
                      <span className="font-medium text-ink">{claim.ngoOrgName}</span>
                    </p>
                  </div>

                  <div className="flex flex-wrap items-center gap-2">
                    <Link to={`/discover/${claim.donationId}`}>
                      <Button variant="secondary" size="sm" iconLeft={<Eye className="h-3.5 w-3.5" />}>
                        View Donation
                      </Button>
                    </Link>
                    {canAssignVolunteer && (
                      <Button
                        variant="obsidian"
                        size="sm"
                        iconLeft={<UserPlus className="h-3.5 w-3.5" />}
                        onClick={() => setAssignTarget(claim)}
                      >
                        Assign Volunteer
                      </Button>
                    )}
                    {claim.deliveryId && (
                      <Link to="/deliveries/active">
                        <Button variant="secondary" size="sm" iconLeft={<Truck className="h-3.5 w-3.5" />}>
                          Manage Delivery
                        </Button>
                      </Link>
                    )}
                    {canCancel && (
                      <Button
                        variant="danger"
                        size="sm"
                        iconLeft={<XCircle className="h-3.5 w-3.5" />}
                        onClick={() => {
                          setCancelTarget(claim);
                          setCancelReason('');
                          setCancelError(null);
                        }}
                      >
                        Cancel Claim
                      </Button>
                    )}
                  </div>
                </div>

                <div className="grid gap-3 rounded-xl border border-line bg-subtle/40 p-3 text-xs sm:grid-cols-2 lg:grid-cols-4">
                  <div>
                    <span className="text-ink-muted">Claimed Quantity</span>
                    <p className="mt-0.5 font-semibold text-ink">{claim.claimedQuantity} units</p>
                  </div>
                  <div>
                    <span className="text-ink-muted">Claimed At</span>
                    <p className="mt-0.5 font-medium text-ink">{formatDateTime(claim.claimedAt)}</p>
                  </div>
                  <div>
                    <span className="text-ink-muted">Pickup OTP</span>
                    <p className="mt-0.5 font-medium text-ink">
                      {claim.pickupOtpIssued ? 'Issued by provider' : 'Not yet issued'}
                    </p>
                  </div>
                  <div>
                    <span className="text-ink-muted">Delivery OTP</span>
                    <p className="mt-0.5 font-medium text-ink">
                      {claim.deliveryOtpIssued ? 'Issued by NGO' : 'Not yet issued'}
                    </p>
                  </div>
                </div>

                {claim.notes && (
                  <p className="text-xs text-ink-secondary">
                    <span className="font-semibold text-ink">Claim notes:</span> {claim.notes}
                  </p>
                )}

                {claim.cancellationReason && (
                  <AlertBanner
                    tone="warning"
                    title={`Cancelled ${claim.cancelledAt ? `on ${formatDateTime(claim.cancelledAt)}` : ''}`}
                    message={claim.cancellationReason}
                  />
                )}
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

      <Modal
        open={Boolean(cancelTarget)}
        onClose={() => !cancelling && setCancelTarget(null)}
        title="Cancel Claim"
        subtitle={cancelTarget ? `${cancelTarget.foodName} • ${cancelTarget.claimedQuantity} units` : ''}
        footer={
          <>
            <Button variant="secondary" size="sm" onClick={() => setCancelTarget(null)} disabled={cancelling}>
              Keep Claim
            </Button>
            <Button variant="danger" size="sm" loading={cancelling} onClick={handleConfirmCancel}>
              Confirm Cancellation
            </Button>
          </>
        }
      >
        <div className="space-y-3">
          {cancelError && <AlertBanner tone="danger" message={cancelError} />}
          <p className="text-xs text-ink-secondary">
            Cancelling before pickup releases your reserved quantity back to the provider&apos;s batch.
          </p>
          <Textarea
            id="cancel-claim-reason"
            label="Cancellation Reason"
            rows={3}
            maxLength={255}
            value={cancelReason}
            onChange={(e) => {
              setCancelReason(e.target.value);
              setCancelError(null);
            }}
            placeholder="Explain why your NGO cannot complete this pickup..."
            required
          />
        </div>
      </Modal>

      <AssignVolunteerModal
        claim={assignTarget}
        open={Boolean(assignTarget)}
        onClose={() => setAssignTarget(null)}
        onAssigned={async () => {
          setFeedback(`Assigned volunteer to "${assignTarget?.foodName}".`);
          await loadClaims();
        }}
      />
    </AppShell>
  );
}
