import { useCallback, useEffect, useState } from 'react';
import { ClipboardCheck, FileText, Filter, Package } from 'lucide-react';
import { adminApi } from '../../api/adminApi';
import { AppShell } from '../../components/layout';
import {
  AlertBanner,
  Badge,
  Button,
  Card,
  EmptyState,
  Input,
  Pagination,
  ProgressBar,
  Select,
  Spinner,
  StatusBadge,
} from '../../components/ui';
import { FOOD_CATEGORIES } from '../../utils/donationValidation';
import { formatDateTime, formatEnumLabel } from '../../utils/formatters';

const DONATION_STATUS_OPTIONS = [
  { value: '', label: 'All donation statuses' },
  { value: 'AVAILABLE', label: 'Available' },
  { value: 'PARTIALLY_CLAIMED', label: 'Partially Claimed' },
  { value: 'FULLY_CLAIMED', label: 'Fully Claimed' },
  { value: 'COMPLETED', label: 'Completed' },
  { value: 'EXPIRED', label: 'Expired' },
  { value: 'CANCELLED', label: 'Cancelled' },
];

const CLAIM_STATUS_OPTIONS = [
  { value: '', label: 'All claim statuses' },
  { value: 'PENDING_APPROVAL', label: 'Pending Approval' },
  { value: 'CLAIMED', label: 'Claimed' },
  { value: 'VOLUNTEER_ASSIGNED', label: 'Volunteer Assigned' },
  { value: 'PICKED_UP', label: 'Picked Up' },
  { value: 'DELIVERED', label: 'Delivered' },
  { value: 'VERIFIED', label: 'Verified' },
  { value: 'REJECTED', label: 'Rejected' },
  { value: 'CANCELLED', label: 'Cancelled' },
  { value: 'EXPIRED', label: 'Expired' },
];

const AUDIT_ENTITY_TYPES = [
  { value: '', label: 'All entity types' },
  { value: 'DONATION', label: 'Donation' },
  { value: 'CLAIM', label: 'Claim' },
  { value: 'DELIVERY', label: 'Delivery' },
  { value: 'VOLUNTEER_ASSIGNMENT', label: 'Volunteer Assignment' },
  { value: 'VOLUNTEER_PROFILE', label: 'Volunteer Profile' },
  { value: 'ORGANIZATION', label: 'Organization' },
  { value: 'USER', label: 'User' },
];

export function AdminMonitoringPage() {
  const [activeTab, setActiveTab] = useState('DONATIONS');

  // Donations filters
  const [donFilters, setDonFilters] = useState({
    status: '',
    foodCategory: '',
    city: '',
    search: '',
  });
  const [appliedDonFilters, setAppliedDonFilters] = useState(donFilters);
  const [donPage, setDonPage] = useState(0);
  const [donData, setDonData] = useState(null);

  // Claims filters
  const [claimStatus, setClaimStatus] = useState('');
  const [claimDonationId, setClaimDonationId] = useState('');
  const [appliedClaimDonationId, setAppliedClaimDonationId] = useState('');
  const [claimPage, setClaimPage] = useState(0);
  const [claimData, setClaimData] = useState(null);

  // Audit log filters
  const [auditEntityType, setAuditEntityType] = useState('');
  const [auditPage, setAuditPage] = useState(0);
  const [auditData, setAuditData] = useState(null);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const loadCurrentTab = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      if (activeTab === 'DONATIONS') {
        const res = await adminApi.getDonations({
          status: appliedDonFilters.status || undefined,
          foodCategory: appliedDonFilters.foodCategory || undefined,
          city: appliedDonFilters.city || undefined,
          search: appliedDonFilters.search || undefined,
          page: donPage,
          size: 12,
        });
        setDonData(res);
      } else if (activeTab === 'CLAIMS') {
        const res = await adminApi.getClaims({
          status: claimStatus || undefined,
          donationId: appliedClaimDonationId || undefined,
          page: claimPage,
          size: 12,
        });
        setClaimData(res);
      } else {
        const res = await adminApi.getAuditLogs({
          entityType: auditEntityType || undefined,
          page: auditPage,
          size: 15,
        });
        setAuditData(res);
      }
    } catch (err) {
      setError(err.message || 'Unable to load monitoring records');
    } finally {
      setLoading(false);
    }
  }, [
    activeTab,
    appliedDonFilters,
    donPage,
    claimStatus,
    appliedClaimDonationId,
    claimPage,
    auditEntityType,
    auditPage,
  ]);

  useEffect(() => {
    loadCurrentTab();
  }, [loadCurrentTab]);

  const donations = donData?.content || [];
  const claims = claimData?.content || [];
  const auditLogs = auditData?.content || [];

  return (
    <AppShell
      title="Donations, Claims & Audit Monitor"
      subtitle="Inspect surplus donation batches, claim statuses, and immutable state-transition audit trails"
      actions={
        <div className="flex flex-wrap items-center gap-2">
          <Button
            variant={activeTab === 'DONATIONS' ? 'obsidian' : 'secondary'}
            size="sm"
            iconLeft={<Package className="h-4 w-4" />}
            onClick={() => setActiveTab('DONATIONS')}
          >
            Donations
          </Button>
          <Button
            variant={activeTab === 'CLAIMS' ? 'obsidian' : 'secondary'}
            size="sm"
            iconLeft={<ClipboardCheck className="h-4 w-4" />}
            onClick={() => setActiveTab('CLAIMS')}
          >
            Claims
          </Button>
          <Button
            variant={activeTab === 'AUDIT' ? 'obsidian' : 'secondary'}
            size="sm"
            iconLeft={<FileText className="h-4 w-4" />}
            onClick={() => setActiveTab('AUDIT')}
          >
            Audit Logs
          </Button>
        </div>
      }
    >
      {error && <AlertBanner tone="danger" title="Monitoring fetch failed" message={error} />}

      {activeTab === 'DONATIONS' && (
        <>
          <Card>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                setDonPage(0);
                setAppliedDonFilters(donFilters);
              }}
              className="grid gap-3 md:grid-cols-5"
            >
              <Input
                id="admin-don-search"
                label="Search Food"
                value={donFilters.search}
                onChange={(e) => setDonFilters((p) => ({ ...p, search: e.target.value }))}
                placeholder="Food name or keyword..."
              />
              <Select
                id="admin-don-status"
                label="Status"
                value={donFilters.status}
                onChange={(e) => setDonFilters((p) => ({ ...p, status: e.target.value }))}
              >
                {DONATION_STATUS_OPTIONS.map((opt) => (
                  <option key={opt.value} value={opt.value}>
                    {opt.label}
                  </option>
                ))}
              </Select>
              <Select
                id="admin-don-category"
                label="Category"
                value={donFilters.foodCategory}
                onChange={(e) => setDonFilters((p) => ({ ...p, foodCategory: e.target.value }))}
              >
                <option value="">All categories</option>
                {FOOD_CATEGORIES.map((cat) => (
                  <option key={cat} value={cat}>
                    {formatEnumLabel(cat)}
                  </option>
                ))}
              </Select>
              <Input
                id="admin-don-city"
                label="City"
                value={donFilters.city}
                onChange={(e) => setDonFilters((p) => ({ ...p, city: e.target.value }))}
                placeholder="e.g. Pune"
              />
              <div className="flex items-end gap-2">
                <Button type="submit" variant="obsidian" className="flex-1" iconLeft={<Filter className="h-3.5 w-3.5" />}>
                  Apply
                </Button>
                <Button
                  type="button"
                  variant="secondary"
                  onClick={() => {
                    const empty = { status: '', foodCategory: '', city: '', search: '' };
                    setDonFilters(empty);
                    setAppliedDonFilters(empty);
                    setDonPage(0);
                  }}
                >
                  Reset
                </Button>
              </div>
            </form>
          </Card>

          {loading ? (
            <Spinner label="Loading platform donations..." />
          ) : donations.length === 0 ? (
            <EmptyState
              icon={<Package className="h-6 w-6" />}
              title="No donations match your filters"
              description="Try clearing or adjusting status, category, or city filters."
            />
          ) : (
            <div className="space-y-4">
              {donations.map((don) => (
                <Card key={don.id} className="space-y-3">
                  <div className="flex flex-wrap items-start justify-between gap-2">
                    <div>
                      <div className="flex flex-wrap items-center gap-2">
                        <h2 className="text-sm font-bold text-ink">{don.foodName}</h2>
                        <StatusBadge status={don.status} />
                        <Badge tone="neutral">{formatEnumLabel(don.foodCategory)}</Badge>
                      </div>
                      <p className="mt-1 text-xs text-ink-muted">
                        Provider: {don.providerOrgName} • {don.city}, {don.state}
                      </p>
                    </div>
                    <div className="text-right text-xs text-ink-muted">
                      <p>Expires: {formatDateTime(don.expiryAt)}</p>
                      <p>Created: {formatDateTime(don.createdAt)}</p>
                    </div>
                  </div>
                  <ProgressBar
                    value={don.availableQuantity}
                    max={don.totalQuantity || 1}
                    leftLabel={`${don.availableQuantity} ${don.quantityUnit} remaining`}
                    rightLabel={`Total ${don.totalQuantity}`}
                  />
                </Card>
              ))}

              <Card>
                <Pagination
                  page={donData?.page ?? 0}
                  totalPages={donData?.totalPages ?? 0}
                  totalElements={donData?.totalElements ?? 0}
                  onPageChange={setDonPage}
                />
              </Card>
            </div>
          )}
        </>
      )}

      {activeTab === 'CLAIMS' && (
        <>
          <Card>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                setClaimPage(0);
                setAppliedClaimDonationId(claimDonationId.trim());
              }}
              className="grid gap-3 md:grid-cols-3"
            >
              <Select
                id="admin-claim-status"
                label="Claim Status"
                value={claimStatus}
                onChange={(e) => {
                  setClaimPage(0);
                  setClaimStatus(e.target.value);
                }}
              >
                {CLAIM_STATUS_OPTIONS.map((opt) => (
                  <option key={opt.value} value={opt.value}>
                    {opt.label}
                  </option>
                ))}
              </Select>
              <Input
                id="admin-claim-donation-id"
                label="Filter by Donation UUID (optional)"
                value={claimDonationId}
                onChange={(e) => setClaimDonationId(e.target.value)}
                placeholder="UUID..."
              />
              <div className="flex items-end gap-2">
                <Button type="submit" variant="obsidian" className="flex-1" iconLeft={<Filter className="h-3.5 w-3.5" />}>
                  Filter
                </Button>
                <Button
                  type="button"
                  variant="secondary"
                  onClick={() => {
                    setClaimStatus('');
                    setClaimDonationId('');
                    setAppliedClaimDonationId('');
                    setClaimPage(0);
                  }}
                >
                  Reset
                </Button>
              </div>
            </form>
          </Card>

          {loading ? (
            <Spinner label="Loading platform claims..." />
          ) : claims.length === 0 ? (
            <EmptyState
              icon={<ClipboardCheck className="h-6 w-6" />}
              title="No claims match"
              description="Adjust claim status or donation UUID filter."
            />
          ) : (
            <div className="space-y-3">
              {claims.map((claim) => (
                <Card key={claim.id} className="space-y-2">
                  <div className="flex flex-wrap items-start justify-between gap-2">
                    <div>
                      <div className="flex flex-wrap items-center gap-2">
                        <h2 className="text-sm font-bold text-ink">{claim.foodName}</h2>
                        <StatusBadge status={claim.status} />
                        {claim.deliveryStatus && (
                          <Badge tone="info">Delivery: {formatEnumLabel(claim.deliveryStatus)}</Badge>
                        )}
                      </div>
                      <p className="mt-1 text-xs text-ink-muted">
                        {claim.providerOrgName} → {claim.ngoOrgName} • {claim.claimedQuantity} units
                      </p>
                    </div>
                    <span className="text-xs text-ink-muted">
                      Claimed {formatDateTime(claim.claimedAt)}
                    </span>
                  </div>
                  {claim.cancellationReason && (
                    <AlertBanner tone="warning" title="Cancellation / Rejection Reason" message={claim.cancellationReason} />
                  )}
                </Card>
              ))}

              <Card>
                <Pagination
                  page={claimData?.page ?? 0}
                  totalPages={claimData?.totalPages ?? 0}
                  totalElements={claimData?.totalElements ?? 0}
                  onPageChange={setClaimPage}
                />
              </Card>
            </div>
          )}
        </>
      )}

      {activeTab === 'AUDIT' && (
        <>
          <Card>
            <div className="grid gap-3 sm:grid-cols-2">
              <Select
                id="admin-audit-entity"
                label="Entity Type"
                value={auditEntityType}
                onChange={(e) => {
                  setAuditPage(0);
                  setAuditEntityType(e.target.value);
                }}
              >
                {AUDIT_ENTITY_TYPES.map((opt) => (
                  <option key={opt.value} value={opt.value}>
                    {opt.label}
                  </option>
                ))}
              </Select>
              <div className="flex items-end">
                <div className="w-full rounded-xl border border-line bg-subtle/40 px-3 py-2.5 text-xs text-ink-muted">
                  Immutable log entries: {auditData?.totalElements ?? 0}
                </div>
              </div>
            </div>
          </Card>

          {loading ? (
            <Spinner label="Loading immutable audit logs..." />
          ) : auditLogs.length === 0 ? (
            <EmptyState
              icon={<FileText className="h-6 w-6" />}
              title="No audit log entries found"
              description="Workflow state transitions appear here automatically."
            />
          ) : (
            <div className="space-y-3">
              {auditLogs.map((log) => (
                <Card key={log.id} className="flex flex-wrap items-center justify-between gap-3 text-xs">
                  <div className="space-y-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <Badge tone="neutral">{formatEnumLabel(log.entityType)}</Badge>
                      <span className="font-semibold text-ink">
                        {log.previousStatus || 'NONE'} → {log.newStatus}
                      </span>
                    </div>
                    <p className="text-ink-secondary">
                      {log.remarks || 'State transition recorded'} • Actor: {log.actorName || 'System'}
                    </p>
                  </div>
                  <span className="text-ink-muted">{formatDateTime(log.createdAt)}</span>
                </Card>
              ))}

              <Card>
                <Pagination
                  page={auditData?.page ?? 0}
                  totalPages={auditData?.totalPages ?? 0}
                  totalElements={auditData?.totalElements ?? 0}
                  onPageChange={setAuditPage}
                />
              </Card>
            </div>
          )}
        </>
      )}
    </AppShell>
  );
}
