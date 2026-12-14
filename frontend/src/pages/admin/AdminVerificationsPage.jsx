import { useCallback, useEffect, useState } from 'react';
import { Building2, CheckCircle2, ShieldCheck, Users, XCircle } from 'lucide-react';
import { adminApi } from '../../api/adminApi';
import { AppShell } from '../../components/layout';
import {
  AlertBanner,
  Badge,
  Button,
  Card,
  EmptyState,
  Pagination,
  Spinner,
  StatusBadge,
} from '../../components/ui';
import { formatDateTime, formatEnumLabel } from '../../utils/formatters';
import { VerificationDecisionModal } from './VerificationDecisionModal';

export function AdminVerificationsPage() {
  const [targetType, setTargetType] = useState('ORGANIZATION');
  const [page, setPage] = useState(0);
  const [pageData, setPageData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [feedback, setFeedback] = useState(null);
  const [decisionTarget, setDecisionTarget] = useState(null);

  const loadPending = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await adminApi.getPendingVerifications({ targetType, page, size: 12 });
      setPageData(data);
    } catch (err) {
      setError(err.message || 'Unable to load pending verification requests');
    } finally {
      setLoading(false);
    }
  }, [targetType, page]);

  useEffect(() => {
    loadPending();
  }, [loadPending]);

  const items = pageData?.content || [];

  return (
    <AppShell
      title="Verification Queue"
      subtitle="Approve or reject pending organization and volunteer onboarding requests"
      actions={
        <div className="flex flex-wrap items-center gap-2">
          <Button
            variant={targetType === 'ORGANIZATION' ? 'obsidian' : 'secondary'}
            size="sm"
            iconLeft={<Building2 className="h-4 w-4" />}
            onClick={() => {
              setPage(0);
              setTargetType('ORGANIZATION');
            }}
          >
            Organizations
          </Button>
          <Button
            variant={targetType === 'VOLUNTEER' ? 'obsidian' : 'secondary'}
            size="sm"
            iconLeft={<Users className="h-4 w-4" />}
            onClick={() => {
              setPage(0);
              setTargetType('VOLUNTEER');
            }}
          >
            Volunteers
          </Button>
        </div>
      }
    >
      {error && <AlertBanner tone="danger" title="Queue error" message={error} />}
      {feedback && <AlertBanner tone="success" message={feedback} />}

      {loading ? (
        <Spinner label={`Loading pending ${targetType.toLowerCase()}s...`} />
      ) : items.length === 0 ? (
        <EmptyState
          icon={<ShieldCheck className="h-6 w-6" />}
          title={`No pending ${targetType.toLowerCase()} verifications`}
          description="All queued submissions in this category have been reviewed."
        />
      ) : (
        <div className="space-y-4">
          {items.map((item) => {
            const isOrg = targetType === 'ORGANIZATION';
            const displayLabel = isOrg ? item.name : item.fullName;

            return (
              <Card key={item.id} className="space-y-4">
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <h2 className="text-base font-bold text-ink">{displayLabel}</h2>
                      <StatusBadge status={item.verificationStatus} />
                      {isOrg ? (
                        <Badge tone="info">{formatEnumLabel(item.organizationType)}</Badge>
                      ) : (
                        item.vehicleType && (
                          <Badge tone="info">{formatEnumLabel(item.vehicleType)}</Badge>
                        )
                      )}
                    </div>
                    <p className="mt-1 text-xs text-ink-muted">
                      Submitted on {formatDateTime(item.createdAt)}
                    </p>
                  </div>

                  <div className="flex flex-wrap items-center gap-2">
                    <Button
                      variant="obsidian"
                      size="sm"
                      iconLeft={<CheckCircle2 className="h-3.5 w-3.5" />}
                      onClick={() =>
                        setDecisionTarget({
                          targetType,
                          targetId: item.id,
                          action: 'APPROVE',
                          label: displayLabel,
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
                          targetType,
                          targetId: item.id,
                          action: 'REJECT',
                          label: displayLabel,
                        })
                      }
                    >
                      Reject
                    </Button>
                  </div>
                </div>

                {isOrg ? (
                  <div className="grid gap-3 rounded-xl border border-line bg-subtle/40 p-3 text-xs sm:grid-cols-2 lg:grid-cols-4">
                    <div>
                      <span className="text-ink-muted">Permit / Registration #</span>
                      <p className="mt-0.5 font-semibold text-ink">{item.registrationOrPermitNumber}</p>
                    </div>
                    <div>
                      <span className="text-ink-muted">Location</span>
                      <p className="mt-0.5 font-medium text-ink">
                        {item.city} ({item.pincode})
                      </p>
                    </div>
                    <div>
                      <span className="text-ink-muted">Address</span>
                      <p className="mt-0.5 font-medium text-ink">{item.address}</p>
                    </div>
                    <div>
                      <span className="text-ink-muted">Operating Hours</span>
                      <p className="mt-0.5 font-medium text-ink">{item.operatingHours || '—'}</p>
                    </div>
                  </div>
                ) : (
                  <div className="grid gap-3 rounded-xl border border-line bg-subtle/40 p-3 text-xs sm:grid-cols-2 lg:grid-cols-4">
                    <div>
                      <span className="text-ink-muted">Email</span>
                      <p className="mt-0.5 font-semibold text-ink">{item.email}</p>
                    </div>
                    <div>
                      <span className="text-ink-muted">Phone</span>
                      <p className="mt-0.5 font-medium text-ink">{item.phone || '—'}</p>
                    </div>
                    <div>
                      <span className="text-ink-muted">City / Pincode</span>
                      <p className="mt-0.5 font-medium text-ink">
                        {item.city || '—'} {item.pincode ? `(${item.pincode})` : ''}
                      </p>
                    </div>
                    <div>
                      <span className="text-ink-muted">Max Carry Capacity</span>
                      <p className="mt-0.5 font-medium text-ink">
                        {item.maxCapacityKg != null ? `${item.maxCapacityKg} kg` : '—'}
                      </p>
                    </div>
                  </div>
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

      <VerificationDecisionModal
        target={decisionTarget}
        onClose={() => setDecisionTarget(null)}
        onCompleted={async (res, meta) => {
          setFeedback(
            `${meta.label} verification updated to ${formatEnumLabel(res.verificationStatus)}.`
          );
          await loadPending();
        }}
      />
    </AppShell>
  );
}
