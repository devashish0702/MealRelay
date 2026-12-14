import { useCallback, useEffect, useState } from 'react';
import { Building2, CheckCircle2, Filter, XCircle } from 'lucide-react';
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
  Select,
  Spinner,
  StatusBadge,
} from '../../components/ui';
import { formatDateTime, formatEnumLabel } from '../../utils/formatters';
import { VerificationDecisionModal } from './VerificationDecisionModal';

const ORG_TYPES = [
  { value: '', label: 'All organization types' },
  { value: 'PROVIDER', label: 'Provider' },
  { value: 'NGO', label: 'NGO' },
];

const VERIFICATION_STATUSES = [
  { value: '', label: 'All verification statuses' },
  { value: 'PENDING', label: 'Pending' },
  { value: 'VERIFIED', label: 'Verified' },
  { value: 'REJECTED', label: 'Rejected' },
];

export function AdminOrganizationsPage() {
  const [filters, setFilters] = useState({
    organizationType: '',
    verificationStatus: '',
    city: '',
  });
  const [appliedFilters, setAppliedFilters] = useState(filters);
  const [page, setPage] = useState(0);
  const [pageData, setPageData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [feedback, setFeedback] = useState(null);
  const [decisionTarget, setDecisionTarget] = useState(null);

  const loadOrganizations = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await adminApi.getOrganizations({
        organizationType: appliedFilters.organizationType || undefined,
        verificationStatus: appliedFilters.verificationStatus || undefined,
        city: appliedFilters.city || undefined,
        page,
        size: 12,
      });
      setPageData(data);
    } catch (err) {
      setError(err.message || 'Unable to load registered organizations');
    } finally {
      setLoading(false);
    }
  }, [appliedFilters, page]);

  useEffect(() => {
    loadOrganizations();
  }, [loadOrganizations]);

  const orgs = pageData?.content || [];

  return (
    <AppShell
      title="Organization Management"
      subtitle="Inspect all registered food providers and NGOs and manage verification status"
    >
      {error && <AlertBanner tone="danger" title="Failed to load organizations" message={error} />}
      {feedback && <AlertBanner tone="success" message={feedback} />}

      <Card>
        <form
          onSubmit={(e) => {
            e.preventDefault();
            setPage(0);
            setAppliedFilters(filters);
          }}
          className="grid gap-3 md:grid-cols-4"
        >
          <Select
            id="admin-org-type"
            label="Organization Type"
            value={filters.organizationType}
            onChange={(e) => setFilters((p) => ({ ...p, organizationType: e.target.value }))}
          >
            {ORG_TYPES.map((opt) => (
              <option key={opt.value} value={opt.value}>
                {opt.label}
              </option>
            ))}
          </Select>

          <Select
            id="admin-org-verification"
            label="Verification Status"
            value={filters.verificationStatus}
            onChange={(e) => setFilters((p) => ({ ...p, verificationStatus: e.target.value }))}
          >
            {VERIFICATION_STATUSES.map((opt) => (
              <option key={opt.value} value={opt.value}>
                {opt.label}
              </option>
            ))}
          </Select>

          <Input
            id="admin-org-city"
            label="City"
            value={filters.city}
            onChange={(e) => setFilters((p) => ({ ...p, city: e.target.value }))}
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
                const empty = { organizationType: '', verificationStatus: '', city: '' };
                setFilters(empty);
                setAppliedFilters(empty);
                setPage(0);
              }}
            >
              Reset
            </Button>
          </div>
        </form>
      </Card>

      {loading ? (
        <Spinner label="Loading organizations..." />
      ) : orgs.length === 0 ? (
        <EmptyState
          icon={<Building2 className="h-6 w-6" />}
          title="No organizations match"
          description="Try clearing or broadening your type, verification, or city filters."
        />
      ) : (
        <div className="space-y-4">
          {orgs.map((org) => (
            <Card key={org.id} className="space-y-3">
              <div className="flex flex-wrap items-start justify-between gap-3">
                <div>
                  <div className="flex flex-wrap items-center gap-2">
                    <h2 className="text-base font-bold text-ink">{org.name}</h2>
                    <StatusBadge status={org.verificationStatus} />
                    <Badge tone="info">{formatEnumLabel(org.organizationType)}</Badge>
                    {org.providerSubtype && (
                      <Badge tone="neutral">{formatEnumLabel(org.providerSubtype)}</Badge>
                    )}
                  </div>
                  <p className="mt-1 text-xs text-ink-muted">
                    Permit: <span className="font-medium text-ink">{org.registrationOrPermitNumber}</span> •{' '}
                    {org.address}, {org.city} ({org.pincode})
                  </p>
                </div>

                {org.verificationStatus === 'PENDING' && (
                  <div className="flex flex-wrap items-center gap-2">
                    <Button
                      variant="obsidian"
                      size="sm"
                      iconLeft={<CheckCircle2 className="h-3.5 w-3.5" />}
                      onClick={() =>
                        setDecisionTarget({
                          targetType: 'ORGANIZATION',
                          targetId: org.id,
                          action: 'APPROVE',
                          label: org.name,
                        })
                      }
                    >
                      Approve
                    </Button>
                    <Button
                      variant="danger"
                      size="sm"
                      iconLeft={<XCircle className="h-3.5 w-3.5" />}
                      onClick={() =>
                        setDecisionTarget({
                          targetType: 'ORGANIZATION',
                          targetId: org.id,
                          action: 'REJECT',
                          label: org.name,
                        })
                      }
                    >
                      Reject
                    </Button>
                  </div>
                )}
              </div>

              <div className="flex flex-wrap gap-4 text-xs text-ink-secondary">
                <span>Created: {formatDateTime(org.createdAt)}</span>
                {org.verifiedAt && <span>Verified: {formatDateTime(org.verifiedAt)}</span>}
                {org.operatingHours && <span>Hours: {org.operatingHours}</span>}
              </div>

              {org.rejectionReason && (
                <AlertBanner tone="warning" title="Rejection reason" message={org.rejectionReason} />
              )}
            </Card>
          ))}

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

      <VerificationDecisionModal
        target={decisionTarget}
        onClose={() => setDecisionTarget(null)}
        onCompleted={async (res, meta) => {
          setFeedback(
            `${meta.label} updated to ${formatEnumLabel(res.verificationStatus)}.`
          );
          await loadOrganizations();
        }}
      />
    </AppShell>
  );
}
