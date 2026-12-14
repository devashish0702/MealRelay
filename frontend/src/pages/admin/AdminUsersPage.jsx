import { useCallback, useEffect, useState } from 'react';
import { Filter, ShieldAlert, UserCheck, UserX, Users } from 'lucide-react';
import { adminApi } from '../../api/adminApi';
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
import { useAuth } from '../../context/AuthContext';
import { formatDateTime, formatEnumLabel } from '../../utils/formatters';

const ROLE_OPTIONS = [
  { value: '', label: 'All roles' },
  { value: 'PROVIDER', label: 'Provider' },
  { value: 'NGO', label: 'NGO' },
  { value: 'VOLUNTEER', label: 'Volunteer' },
  { value: 'ADMIN', label: 'Admin' },
];

const ACCOUNT_STATUS_OPTIONS = [
  { value: '', label: 'All statuses' },
  { value: 'ACTIVE', label: 'Active' },
  { value: 'SUSPENDED', label: 'Suspended' },
];

export function AdminUsersPage() {
  const { user: currentUser } = useAuth();
  const [filters, setFilters] = useState({ role: '', accountStatus: '', search: '' });
  const [appliedFilters, setAppliedFilters] = useState(filters);
  const [page, setPage] = useState(0);
  const [pageData, setPageData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [feedback, setFeedback] = useState(null);

  const [statusTarget, setStatusTarget] = useState(null); // { user, nextStatus }
  const [reason, setReason] = useState('');
  const [modalError, setModalError] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  const loadUsers = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await adminApi.getUsers({
        role: appliedFilters.role || undefined,
        accountStatus: appliedFilters.accountStatus || undefined,
        search: appliedFilters.search || undefined,
        page,
        size: 12,
      });
      setPageData(data);
    } catch (err) {
      setError(err.message || 'Unable to load platform users');
    } finally {
      setLoading(false);
    }
  }, [appliedFilters, page]);

  useEffect(() => {
    loadUsers();
  }, [loadUsers]);

  const handleConfirmStatusUpdate = async (e) => {
    e.preventDefault();
    if (!statusTarget) return;
    const trimmed = reason.trim();
    if (!trimmed) {
      setModalError('Audit reason is required before changing account status.');
      return;
    }
    if (trimmed.length > 255) {
      setModalError('Reason must be 255 characters or fewer.');
      return;
    }

    setSubmitting(true);
    setModalError(null);
    try {
      const updated = await adminApi.updateUserStatus(statusTarget.user.id, {
        accountStatus: statusTarget.nextStatus,
        reason: trimmed,
      });
      setFeedback(
        `Account for "${updated.fullName}" updated to ${formatEnumLabel(updated.accountStatus)}.`
      );
      setStatusTarget(null);
      setReason('');
      await loadUsers();
    } catch (err) {
      setModalError(err.message || 'Unable to update account status');
    } finally {
      setSubmitting(false);
    }
  };

  const users = pageData?.content || [];

  return (
    <AppShell
      title="User Management"
      subtitle="Search registered users across roles and govern account access with audit trails"
    >
      {error && <AlertBanner tone="danger" title="Failed to load users" message={error} />}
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
          <Input
            id="admin-users-search"
            label="Search Name or Email"
            value={filters.search}
            onChange={(e) => setFilters((p) => ({ ...p, search: e.target.value }))}
            placeholder="Name, email, or phone..."
          />
          <Select
            id="admin-users-role"
            label="Role"
            value={filters.role}
            onChange={(e) => setFilters((p) => ({ ...p, role: e.target.value }))}
          >
            {ROLE_OPTIONS.map((opt) => (
              <option key={opt.value} value={opt.value}>
                {opt.label}
              </option>
            ))}
          </Select>
          <Select
            id="admin-users-status"
            label="Account Status"
            value={filters.accountStatus}
            onChange={(e) => setFilters((p) => ({ ...p, accountStatus: e.target.value }))}
          >
            {ACCOUNT_STATUS_OPTIONS.map((opt) => (
              <option key={opt.value} value={opt.value}>
                {opt.label}
              </option>
            ))}
          </Select>
          <div className="flex items-end gap-2">
            <Button type="submit" variant="obsidian" className="flex-1" iconLeft={<Filter className="h-3.5 w-3.5" />}>
              Apply
            </Button>
            <Button
              type="button"
              variant="secondary"
              onClick={() => {
                const empty = { role: '', accountStatus: '', search: '' };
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
        <Spinner label="Loading platform users..." />
      ) : users.length === 0 ? (
        <EmptyState
          icon={<Users className="h-6 w-6" />}
          title="No matching users found"
          description="Adjust your role, status, or keyword filters."
        />
      ) : (
        <div className="space-y-3">
          {users.map((item) => {
            const isSelf = item.id === currentUser?.userId;
            const isSuspended = item.accountStatus === 'SUSPENDED';

            return (
              <Card key={item.id} className="flex flex-wrap items-center justify-between gap-4">
                <div className="min-w-0">
                  <div className="flex flex-wrap items-center gap-2">
                    <h2 className="text-sm font-bold text-ink">{item.fullName}</h2>
                    <Badge tone="info">{formatEnumLabel(item.role)}</Badge>
                    <StatusBadge status={item.accountStatus} />
                    {isSelf && <Badge tone="neutral">You</Badge>}
                  </div>
                  <p className="mt-1 text-xs text-ink-muted">
                    {item.email} {item.phone ? `• ${item.phone}` : ''} • Joined {formatDateTime(item.createdAt)}
                  </p>
                </div>

                <div>
                  {isSelf ? (
                    <span className="inline-flex items-center gap-1.5 text-xs text-ink-muted">
                      <ShieldAlert className="h-3.5 w-3.5" />
                      Current admin session
                    </span>
                  ) : isSuspended ? (
                    <Button
                      variant="obsidian"
                      size="sm"
                      iconLeft={<UserCheck className="h-3.5 w-3.5" />}
                      onClick={() => {
                        setStatusTarget({ user: item, nextStatus: 'ACTIVE' });
                        setReason('');
                        setModalError(null);
                      }}
                    >
                      Reactivate
                    </Button>
                  ) : (
                    <Button
                      variant="danger"
                      size="sm"
                      iconLeft={<UserX className="h-3.5 w-3.5" />}
                      onClick={() => {
                        setStatusTarget({ user: item, nextStatus: 'SUSPENDED' });
                        setReason('');
                        setModalError(null);
                      }}
                    >
                      Suspend
                    </Button>
                  )}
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

      <Modal
        open={Boolean(statusTarget)}
        onClose={() => !submitting && setStatusTarget(null)}
        title={
          statusTarget?.nextStatus === 'SUSPENDED'
            ? 'Confirm Account Suspension'
            : 'Confirm Account Reactivation'
        }
        subtitle={statusTarget ? `${statusTarget.user.fullName} (${statusTarget.user.email})` : ''}
        footer={
          <>
            <Button variant="secondary" size="sm" onClick={() => setStatusTarget(null)} disabled={submitting}>
              Cancel
            </Button>
            <Button
              type="submit"
              form="user-status-form"
              variant={statusTarget?.nextStatus === 'SUSPENDED' ? 'danger' : 'obsidian'}
              size="sm"
              loading={submitting}
            >
              {statusTarget?.nextStatus === 'SUSPENDED' ? 'Confirm Suspend' : 'Confirm Reactivate'}
            </Button>
          </>
        }
      >
        <form id="user-status-form" onSubmit={handleConfirmStatusUpdate} className="space-y-4" noValidate>
          {modalError && <AlertBanner tone="danger" message={modalError} />}
          <AlertBanner
            tone={statusTarget?.nextStatus === 'SUSPENDED' ? 'warning' : 'info'}
            message={
              statusTarget?.nextStatus === 'SUSPENDED'
                ? 'Suspending an account immediately blocks sign-in and active API operations until reactivated.'
                : 'Reactivating restores API access for this user.'
            }
          />
          <Textarea
            id="user-status-reason"
            label="Audit Reason"
            rows={3}
            maxLength={255}
            value={reason}
            onChange={(e) => {
              setReason(e.target.value);
              setModalError(null);
            }}
            placeholder="Record the compliance or moderation reason..."
            required
          />
        </form>
      </Modal>
    </AppShell>
  );
}
