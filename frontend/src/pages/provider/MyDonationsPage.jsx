import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { Ban, Edit3, Eye, PackagePlus, Plus } from 'lucide-react';
import { donationsApi } from '../../api/donationsApi';
import { organizationsApi } from '../../api/organizationsApi';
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
import { formatDateTime, formatEnumLabel } from '../../utils/formatters';

const DONATION_STATUSES = [
  'AVAILABLE',
  'PARTIALLY_CLAIMED',
  'FULLY_CLAIMED',
  'COMPLETED',
  'EXPIRED',
  'CANCELLED',
];

export function MyDonationsPage() {
  const [orgs, setOrgs] = useState([]);
  const [organizationId, setOrganizationId] = useState('');
  const [status, setStatus] = useState('');
  const [sortBy, setSortBy] = useState('createdAt');
  const [sortDir, setSortDir] = useState('desc');
  const [page, setPage] = useState(0);
  const [size] = useState(10);
  const [searchTerm, setSearchTerm] = useState('');

  const [pageData, setPageData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [feedback, setFeedback] = useState(null);

  const [cancelTarget, setCancelTarget] = useState(null);
  const [cancelReason, setCancelReason] = useState('');
  const [cancelError, setCancelError] = useState(null);
  const [cancelling, setCancelling] = useState(false);

  useEffect(() => {
    organizationsApi
      .getMy()
      .then((data) => setOrgs(data || []))
      .catch(() => {});
  }, []);

  const loadDonations = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await donationsApi.getMyDonations({
        organizationId: organizationId || undefined,
        status: status || undefined,
        page,
        size,
        sortBy,
        sortDir,
      });
      setPageData(data);
    } catch (err) {
      setError(err.message || 'Unable to load donations');
    } finally {
      setLoading(false);
    }
  }, [organizationId, status, page, size, sortBy, sortDir]);

  useEffect(() => {
    loadDonations();
  }, [loadDonations]);

  const rows = useMemo(() => {
    const list = pageData?.content || [];
    const q = searchTerm.trim().toLowerCase();
    if (!q) return list;
    return list.filter(
      (d) => d.foodName?.toLowerCase().includes(q) || d.city?.toLowerCase().includes(q)
    );
  }, [pageData, searchTerm]);

  const handleConfirmCancel = async (e) => {
    e.preventDefault();
    if (!cancelReason.trim()) {
      setCancelError('Cancellation reason is required');
      return;
    }
    setCancelling(true);
    setCancelError(null);
    try {
      await donationsApi.cancel(cancelTarget.id, cancelReason.trim());
      setFeedback(`Cancelled "${cancelTarget.foodName}" successfully.`);
      setCancelTarget(null);
      setCancelReason('');
      await loadDonations();
    } catch (err) {
      setCancelError(err.message || 'Failed to cancel donation');
    } finally {
      setCancelling(false);
    }
  };

  return (
    <AppShell
      title="My Donations"
      subtitle="Filter, inspect, edit, or cancel surplus batches published by your organization."
      searchQuery={searchTerm}
      onSearchChange={setSearchTerm}
      primaryAction={
        <Link to="/donations/new">
          <Button variant="obsidian" size="sm" className="h-10 rounded-full px-4" iconLeft={<Plus className="h-4 w-4" />}>
            Publish Donation
          </Button>
        </Link>
      }
    >
      {feedback && <AlertBanner tone="success" message={feedback} />}
      {error && <AlertBanner tone="danger" message={error} />}

      {/* Filter & Sort Controls */}
      <Card>
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          {orgs.length > 1 && (
            <Select
              id="filter-org"
              label="Organization"
              value={organizationId}
              onChange={(e) => {
                setOrganizationId(e.target.value);
                setPage(0);
              }}
            >
              <option value="">All organizations</option>
              {orgs.map((m) => (
                <option key={m.organization.id} value={m.organization.id}>
                  {m.organization.name}
                </option>
              ))}
            </Select>
          )}

          <Select
            id="filter-status"
            label="Status"
            value={status}
            onChange={(e) => {
              setStatus(e.target.value);
              setPage(0);
            }}
          >
            <option value="">All statuses</option>
            {DONATION_STATUSES.map((s) => (
              <option key={s} value={s}>
                {formatEnumLabel(s)}
              </option>
            ))}
          </Select>

          <Select
            id="sort-by"
            label="Sort by"
            value={sortBy}
            onChange={(e) => {
              setSortBy(e.target.value);
              setPage(0);
            }}
          >
            <option value="createdAt">Created Date</option>
            <option value="expiryAt">Expiry Time</option>
            <option value="pickupDeadline">Pickup Deadline</option>
            <option value="availableQuantity">Available Quantity</option>
          </Select>

          <Select
            id="sort-dir"
            label="Order"
            value={sortDir}
            onChange={(e) => {
              setSortDir(e.target.value);
              setPage(0);
            }}
          >
            <option value="desc">Descending</option>
            <option value="asc">Ascending</option>
          </Select>
        </div>
      </Card>

      <Card>
        {loading ? (
          <Spinner label="Fetching your donations..." />
        ) : rows.length === 0 ? (
          <EmptyState
            icon={<PackagePlus className="h-6 w-6" />}
            title="No donations found"
            description="No surplus batches match the selected filters."
            action={
              <Link to="/donations/new">
                <Button variant="obsidian" size="sm" iconLeft={<Plus className="h-4 w-4" />}>
                  Publish Donation
                </Button>
              </Link>
            }
          />
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead>
                  <tr className="border-b border-line text-xs font-semibold text-ink-muted">
                    <th className="pb-3 pr-4">Food Item</th>
                    <th className="pb-3 pr-4">Quantity</th>
                    <th className="pb-3 pr-4">Pickup Deadline</th>
                    <th className="pb-3 pr-4">Expiry</th>
                    <th className="pb-3 pr-4">Status</th>
                    <th className="pb-3 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {rows.map((item) => {
                    const isMutable = ['AVAILABLE', 'PARTIALLY_CLAIMED', 'FULLY_CLAIMED'].includes(item.status);
                    return (
                      <tr key={item.id} className="hover:bg-subtle/40">
                        <td className="py-3.5 pr-4">
                          <p className="font-semibold text-ink">{item.foodName}</p>
                          <p className="text-xs text-ink-muted">
                            {formatEnumLabel(item.foodCategory)} • {item.city}
                          </p>
                        </td>
                        <td className="py-3.5 pr-4 tabular-nums">
                          <span className="font-semibold text-ink">{item.availableQuantity}</span>
                          <span className="text-ink-muted"> / {item.totalQuantity} {item.quantityUnit}</span>
                        </td>
                        <td className="py-3.5 pr-4 text-xs text-ink-secondary">
                          {formatDateTime(item.pickupDeadline)}
                        </td>
                        <td className="py-3.5 pr-4 text-xs text-ink-secondary">
                          {formatDateTime(item.expiryAt)}
                        </td>
                        <td className="py-3.5 pr-4">
                          <StatusBadge status={item.status} />
                        </td>
                        <td className="py-3.5 text-right">
                          <div className="inline-flex items-center gap-1.5">
                            <Link to={`/donations/${item.id}`}>
                              <Button variant="secondary" size="sm" iconLeft={<Eye className="h-3.5 w-3.5" />}>
                                Details
                              </Button>
                            </Link>
                            {isMutable && (
                              <>
                                <Link to={`/donations/${item.id}/edit`}>
                                  <Button variant="ghost" size="sm" iconLeft={<Edit3 className="h-3.5 w-3.5" />}>
                                    Edit
                                  </Button>
                                </Link>
                                <Button
                                  variant="ghost"
                                  size="sm"
                                  className="text-dangerbrand hover:bg-dangerbrand-soft hover:text-dangerbrand"
                                  iconLeft={<Ban className="h-3.5 w-3.5" />}
                                  onClick={() => {
                                    setCancelTarget(item);
                                    setCancelReason('');
                                    setCancelError(null);
                                  }}
                                >
                                  Cancel
                                </Button>
                              </>
                            )}
                          </div>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>

            <Pagination
              page={pageData?.page ?? 0}
              totalPages={pageData?.totalPages ?? 0}
              totalElements={pageData?.totalElements ?? 0}
              onPageChange={setPage}
            />
          </>
        )}
      </Card>

      <Modal
        open={Boolean(cancelTarget)}
        onClose={() => !cancelling && setCancelTarget(null)}
        title="Cancel Donation"
        subtitle={cancelTarget ? `Cancelling "${cancelTarget.foodName}" notifies claiming NGOs and releases unpicked volunteers.` : ''}
      >
        <form onSubmit={handleConfirmCancel} className="space-y-4">
          {cancelError && <AlertBanner tone="danger" message={cancelError} />}
          <Textarea
            id="cancel-reason"
            label="Cancellation Reason"
            placeholder="e.g., Kitchen closed early or batch no longer available"
            value={cancelReason}
            onChange={(e) => setCancelReason(e.target.value)}
            required
          />
          <div className="flex justify-end gap-2">
            <Button variant="secondary" onClick={() => setCancelTarget(null)} disabled={cancelling}>
              Keep Donation
            </Button>
            <Button type="submit" variant="danger" loading={cancelling}>
              Confirm Cancellation
            </Button>
          </div>
        </form>
      </Modal>
    </AppShell>
  );
}
