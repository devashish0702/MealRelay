import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  CheckCircle2,
  Clock,
  MapPin,
  PackageCheck,
  ShieldAlert,
  ThermometerSnowflake,
} from 'lucide-react';
import { claimsApi } from '../../api/claimsApi';
import { donationsApi } from '../../api/donationsApi';
import { organizationsApi } from '../../api/organizationsApi';
import { AppShell } from '../../components/layout';
import {
  AlertBanner,
  Badge,
  Button,
  Card,
  CardHeader,
  Input,
  ProgressBar,
  Select,
  Spinner,
  StatusBadge,
  Textarea,
} from '../../components/ui';
import { formatDateTime, formatEnumLabel } from '../../utils/formatters';

export function NgoDonationDetailsPage() {
  const { donationId } = useParams();

  const [donation, setDonation] = useState(null);
  const [verifiedNgoOrgs, setVerifiedNgoOrgs] = useState([]);
  const [selectedOrgId, setSelectedOrgId] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const [claimedQuantity, setClaimedQuantity] = useState('1');
  const [notes, setNotes] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});
  const [submitting, setSubmitting] = useState(false);
  const [claimConflict, setClaimConflict] = useState(null);
  const [submitError, setSubmitError] = useState(null);
  const [createdClaim, setCreatedClaim] = useState(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [don, orgMemberships] = await Promise.all([
        donationsApi.getById(donationId),
        organizationsApi.getMy(),
      ]);
      setDonation(don);

      const verified = (orgMemberships || []).filter(
        (m) => m.organization?.organizationType === 'NGO' && m.organization?.verificationStatus === 'VERIFIED'
      );
      setVerifiedNgoOrgs(verified);
      if (verified.length > 0) {
        setSelectedOrgId((prev) =>
          verified.some((m) => m.organization.id === prev) ? prev : verified[0].organization.id
        );
      }

      if (don?.availableQuantity > 0) {
        setClaimedQuantity((prev) => {
          const parsed = Number(prev);
          if (!Number.isInteger(parsed) || parsed < 1) return '1';
          if (parsed > don.availableQuantity) return String(don.availableQuantity);
          return prev;
        });
      }
    } catch (err) {
      setError(err.message || 'Unable to load donation details');
    } finally {
      setLoading(false);
    }
  }, [donationId]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const isExpired = useMemo(() => {
    if (!donation?.expiryAt) return false;
    return new Date(donation.expiryAt).getTime() <= Date.now();
  }, [donation]);

  const isOpenForClaim = useMemo(() => {
    if (!donation) return false;
    return (
      ['AVAILABLE', 'PARTIALLY_CLAIMED'].includes(donation.status) &&
      Number(donation.availableQuantity) > 0 &&
      !isExpired
    );
  }, [donation, isExpired]);

  const validateClaimForm = () => {
    const errs = {};
    if (verifiedNgoOrgs.length === 0 || !selectedOrgId) {
      errs.organizationId = 'A verified NGO organization is required to submit a claim.';
    }
    const rawQty = String(claimedQuantity).trim();
    const parsedQty = Number(rawQty);
    if (!rawQty || !Number.isInteger(parsedQty) || parsedQty < 1) {
      errs.claimedQuantity = 'Enter a whole number quantity of at least 1.';
    } else if (donation && parsedQty > Number(donation.availableQuantity)) {
      errs.claimedQuantity = `Cannot exceed the ${donation.availableQuantity} ${donation.quantityUnit} currently available.`;
    }
    if (notes.trim().length > 1000) {
      errs.notes = 'Notes must be 1000 characters or fewer.';
    }
    setFieldErrors(errs);
    return Object.keys(errs).length === 0;
  };

  const handleSubmitClaim = async (e) => {
    e.preventDefault();
    setClaimConflict(null);
    setSubmitError(null);
    if (!validateClaimForm() || !donation) return;

    setSubmitting(true);
    try {
      const claim = await claimsApi.create(donation.id, {
        organizationId: selectedOrgId,
        claimedQuantity: Number(claimedQuantity),
        notes: notes.trim() || undefined,
      });
      setCreatedClaim(claim);
      setNotes('');

      try {
        const refreshed = await donationsApi.getById(donation.id);
        setDonation(refreshed);
        if (refreshed?.availableQuantity > 0) {
          setClaimedQuantity(String(Math.min(1, refreshed.availableQuantity)));
        }
      } catch {
        setDonation((prev) =>
          prev
            ? {
                ...prev,
                availableQuantity: claim.remainingDonationQuantity ?? Math.max(0, prev.availableQuantity - claim.claimedQuantity),
              }
            : prev
        );
      }
    } catch (err) {
      if (err.status === 409 || err.errorCode === 'INSUFFICIENT_QUANTITY' || err.errorCode === 'INVALID_STATE_TRANSITION') {
        setClaimConflict(
          err.message ||
            'Another organization claimed part of this batch. Available quantity has been refreshed below.'
        );
        try {
          const refreshed = await donationsApi.getById(donation.id);
          setDonation(refreshed);
          if (refreshed?.availableQuantity > 0) {
            setClaimedQuantity((prev) => {
              const curr = Number(prev);
              if (!Number.isInteger(curr) || curr < 1) return '1';
              return String(Math.min(curr, refreshed.availableQuantity));
            });
          } else {
            setClaimedQuantity('0');
          }
        } catch {
          // Keep original conflict notice visible
        }
      } else {
        setSubmitError(err.message || 'Unable to submit claim');
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AppShell
      title={donation ? donation.foodName : 'Donation Details'}
      subtitle="Review safety windows, actual available units, and submit a full or partial claim"
      actions={
        <Link to="/discover">
          <Button variant="secondary" size="sm" iconLeft={<ArrowLeft className="h-4 w-4" />}>
            Back to Discover
          </Button>
        </Link>
      }
    >
      {error && <AlertBanner tone="danger" title="Could not load donation" message={error} />}

      {loading ? (
        <Spinner label="Loading surplus batch details..." />
      ) : !donation ? (
        <AlertBanner tone="warning" message="Donation record was not found." />
      ) : (
        <div className="grid gap-6 lg:grid-cols-3">
          <div className="space-y-6 lg:col-span-2">
            <Card>
              <div className="flex flex-wrap items-start justify-between gap-3">
                <div>
                  <div className="flex flex-wrap items-center gap-2">
                    <StatusBadge status={donation.status} />
                    <Badge tone="neutral">{formatEnumLabel(donation.foodCategory)}</Badge>
                    <Badge tone="info">{formatEnumLabel(donation.dietaryType)}</Badge>
                    <Badge tone={donation.approvalPolicy === 'AUTO_APPROVE' ? 'success' : 'warning'}>
                      {formatEnumLabel(donation.approvalPolicy)}
                    </Badge>
                  </div>
                  <h2 className="mt-3 text-xl font-bold text-ink">{donation.foodName}</h2>
                  <p className="mt-1 text-sm font-medium text-ink-muted">
                    Offered by {donation.providerOrgName}
                  </p>
                </div>
              </div>

              {donation.description && (
                <p className="mt-4 text-sm leading-relaxed text-ink-secondary">{donation.description}</p>
              )}

              <div className="mt-5">
                <ProgressBar
                  value={donation.availableQuantity}
                  max={donation.totalQuantity}
                  leftLabel={`${donation.availableQuantity} ${donation.quantityUnit} currently available`}
                  rightLabel={`Total batch: ${donation.totalQuantity} ${donation.quantityUnit}`}
                />
              </div>

              <div className="mt-6 grid gap-4 sm:grid-cols-2">
                <div className="rounded-xl border border-line bg-subtle/50 p-3.5">
                  <div className="flex items-center gap-2 text-xs font-semibold text-ink">
                    <MapPin className="h-4 w-4 text-ink-muted" />
                    Pickup Location
                  </div>
                  <p className="mt-1.5 text-sm text-ink">{donation.pickupAddress}</p>
                  <p className="text-xs text-ink-muted">
                    {donation.city}, {donation.state}
                  </p>
                </div>

                <div className="rounded-xl border border-line bg-subtle/50 p-3.5">
                  <div className="flex items-center gap-2 text-xs font-semibold text-ink">
                    <Clock className="h-4 w-4 text-ink-muted" />
                    Safety &amp; Pickup Window
                  </div>
                  <dl className="mt-1.5 space-y-1 text-xs text-ink-secondary">
                    <div className="flex justify-between gap-2">
                      <dt>Prepared:</dt>
                      <dd className="font-medium text-ink">{formatDateTime(donation.preparedAt)}</dd>
                    </div>
                    <div className="flex justify-between gap-2">
                      <dt>Pickup Deadline:</dt>
                      <dd className="font-medium text-ink">{formatDateTime(donation.pickupDeadline)}</dd>
                    </div>
                    <div className="flex justify-between gap-2">
                      <dt>Expires At:</dt>
                      <dd className="font-semibold text-ink">{formatDateTime(donation.expiryAt)}</dd>
                    </div>
                  </dl>
                </div>
              </div>

              {donation.storageInstructions && (
                <div className="mt-4 rounded-xl border border-line bg-subtle/40 p-3.5">
                  <div className="flex items-center gap-2 text-xs font-semibold text-ink">
                    <ThermometerSnowflake className="h-4 w-4 text-ink-muted" />
                    Storage &amp; Handling Instructions
                  </div>
                  <p className="mt-1 text-xs text-ink-secondary">{donation.storageInstructions}</p>
                </div>
              )}
            </Card>
          </div>

          <div className="space-y-4">
            <Card>
              <CardHeader
                title="Claim Quantity"
                subtitle="Reserve full or partial units from available stock"
              />

              {verifiedNgoOrgs.length === 0 && (
                <AlertBanner
                  tone="warning"
                  title="NGO Verification Required"
                  message="Your NGO organization must be VERIFIED by an administrator before you can submit claims."
                  className="mb-4"
                />
              )}

              {claimConflict && (
                <AlertBanner
                  tone="warning"
                  title="Quantity Conflict (HTTP 409)"
                  message={claimConflict}
                  className="mb-4"
                />
              )}

              {submitError && (
                <AlertBanner tone="danger" title="Claim failed" message={submitError} className="mb-4" />
              )}

              {createdClaim && (
                <div className="mb-4 space-y-3 rounded-xl border border-limebrand/30 bg-limebrand-soft p-3.5 text-xs text-ink">
                  <div className="flex items-center gap-2 font-semibold">
                    <CheckCircle2 className="h-4 w-4 text-limebrand-deep" />
                    Claim submitted successfully
                  </div>
                  <p>
                    Claimed <strong>{createdClaim.claimedQuantity}</strong> {donation.quantityUnit}. Status:{' '}
                    <strong>{formatEnumLabel(createdClaim.status)}</strong>. Remaining stock:{' '}
                    <strong>{createdClaim.remainingDonationQuantity}</strong> {donation.quantityUnit}.
                  </p>
                  <div className="flex flex-wrap gap-2">
                    <Link to="/claims">
                      <Button variant="obsidian" size="sm">
                        Go to My Claims
                      </Button>
                    </Link>
                    {createdClaim.deliveryId && (
                      <Link to="/deliveries/active">
                        <Button variant="secondary" size="sm">
                          Active Deliveries
                        </Button>
                      </Link>
                    )}
                  </div>
                </div>
              )}

              {!isOpenForClaim ? (
                <AlertBanner
                  tone="info"
                  title="Batch Not Open for Claims"
                  message={
                    isExpired
                      ? 'This donation has passed its food safety expiry timestamp.'
                      : `Current status (${formatEnumLabel(donation.status)}) has ${donation.availableQuantity} ${donation.quantityUnit} remaining.`
                  }
                />
              ) : (
                <form onSubmit={handleSubmitClaim} className="space-y-4" noValidate>
                  {verifiedNgoOrgs.length > 1 ? (
                    <Select
                      id="claim-ngo-org"
                      label="Claiming NGO Organization"
                      value={selectedOrgId}
                      onChange={(e) => setSelectedOrgId(e.target.value)}
                      error={fieldErrors.organizationId}
                    >
                      {verifiedNgoOrgs.map((m) => (
                        <option key={m.organization.id} value={m.organization.id}>
                          {m.organization.name}
                        </option>
                      ))}
                    </Select>
                  ) : verifiedNgoOrgs.length === 1 ? (
                    <div className="rounded-xl border border-line bg-subtle/50 px-3 py-2 text-xs">
                      <span className="text-ink-muted">Claiming as:</span>{' '}
                      <span className="font-semibold text-ink">{verifiedNgoOrgs[0].organization.name}</span>
                    </div>
                  ) : null}

                  <div>
                    <Input
                      id="claim-quantity"
                      label={`Quantity to claim (${donation.quantityUnit})`}
                      type="number"
                      min={1}
                      max={donation.availableQuantity}
                      step={1}
                      value={claimedQuantity}
                      onChange={(e) => {
                        setClaimedQuantity(e.target.value);
                        setFieldErrors((prev) => ({ ...prev, claimedQuantity: undefined }));
                      }}
                      error={fieldErrors.claimedQuantity}
                      hint={`Available right now: ${donation.availableQuantity} ${donation.quantityUnit}`}
                      disabled={verifiedNgoOrgs.length === 0 || submitting}
                    />

                    <div className="mt-2 flex flex-wrap gap-1.5">
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        disabled={verifiedNgoOrgs.length === 0 || submitting}
                        onClick={() => setClaimedQuantity('1')}
                      >
                        Min (1)
                      </Button>
                      {donation.availableQuantity >= 2 && (
                        <Button
                          type="button"
                          variant="ghost"
                          size="sm"
                          disabled={verifiedNgoOrgs.length === 0 || submitting}
                          onClick={() => setClaimedQuantity(String(Math.max(1, Math.floor(donation.availableQuantity / 2))))}
                        >
                          Half ({Math.max(1, Math.floor(donation.availableQuantity / 2))})
                        </Button>
                      )}
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        disabled={verifiedNgoOrgs.length === 0 || submitting}
                        onClick={() => setClaimedQuantity(String(donation.availableQuantity))}
                      >
                        Max ({donation.availableQuantity})
                      </Button>
                    </div>
                  </div>

                  <Textarea
                    id="claim-notes"
                    label="Pickup / Coordination Notes (optional)"
                    rows={3}
                    maxLength={1000}
                    value={notes}
                    onChange={(e) => setNotes(e.target.value)}
                    error={fieldErrors.notes}
                    placeholder="Share vehicle arrival window or container details..."
                    disabled={verifiedNgoOrgs.length === 0 || submitting}
                  />

                  <Button
                    type="submit"
                    variant="obsidian"
                    className="w-full"
                    loading={submitting}
                    disabled={verifiedNgoOrgs.length === 0}
                    iconLeft={<PackageCheck className="h-4 w-4" />}
                  >
                    Submit Claim Request
                  </Button>
                </form>
              )}

              {verifiedNgoOrgs.length === 0 && (
                <div className="mt-4 flex items-center gap-2 text-xs text-ink-muted">
                  <ShieldAlert className="h-4 w-4 shrink-0" />
                  <span>
                    Check status on{' '}
                    <Link to="/organizations" className="font-semibold text-ink underline">
                      Organization Profile
                    </Link>
                    .
                  </span>
                </div>
              )}
            </Card>
          </div>
        </div>
      )}
    </AppShell>
  );
}
