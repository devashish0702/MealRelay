import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, Compass, Filter, ShieldAlert } from 'lucide-react';
import { donationsApi } from '../../api/donationsApi';
import { organizationsApi } from '../../api/organizationsApi';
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
import { DIETARY_TYPES, FOOD_CATEGORIES } from '../../utils/donationValidation';
import { formatDateTime, formatEnumLabel } from '../../utils/formatters';

export function DiscoverDonationsPage() {
  const [checkingVerification, setCheckingVerification] = useState(true);
  const [isVerifiedNgo, setIsVerifiedNgo] = useState(false);

  const [filters, setFilters] = useState({
    q: '',
    city: '',
    state: '',
    foodCategory: '',
    dietaryType: '',
    minQuantity: '',
    sortBy: 'expiryAt',
    sortDir: 'asc',
  });
  const [appliedFilters, setAppliedFilters] = useState(filters);
  const [page, setPage] = useState(0);
  const [pageData, setPageData] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);

  useEffect(() => {
    let active = true;
    organizationsApi
      .getMy()
      .then((orgs) => {
        if (!active) return;
        const verified = (orgs || []).some(
          (m) => m.organization?.organizationType === 'NGO' && m.organization?.verificationStatus === 'VERIFIED'
        );
        setIsVerifiedNgo(verified);
      })
      .catch((err) => {
        if (active) setError(err.message || 'Unable to verify organization membership');
      })
      .finally(() => {
        if (active) setCheckingVerification(false);
      });
    return () => {
      active = false;
    };
  }, []);

  const loadDonations = useCallback(async () => {
    if (!isVerifiedNgo) return;
    setLoading(true);
    setError(null);
    try {
      const data = await donationsApi.discover({
        city: appliedFilters.city.trim() || undefined,
        state: appliedFilters.state.trim() || undefined,
        foodCategory: appliedFilters.foodCategory || undefined,
        dietaryType: appliedFilters.dietaryType || undefined,
        minQuantity: appliedFilters.minQuantity ? Number(appliedFilters.minQuantity) : undefined,
        q: appliedFilters.q.trim() || undefined,
        page,
        size: 12,
        sortBy: appliedFilters.sortBy,
        sortDir: appliedFilters.sortDir,
      });
      setPageData(data);
    } catch (err) {
      setError(err.message || 'Unable to load available surplus donations');
    } finally {
      setLoading(false);
    }
  }, [isVerifiedNgo, appliedFilters, page]);

  useEffect(() => {
    loadDonations();
  }, [loadDonations]);

  const handleApplyFilters = (e) => {
    e.preventDefault();
    setPage(0);
    setAppliedFilters(filters);
  };

  const handleResetFilters = () => {
    const clean = {
      q: '',
      city: '',
      state: '',
      foodCategory: '',
      dietaryType: '',
      minQuantity: '',
      sortBy: 'expiryAt',
      sortDir: 'asc',
    };
    setFilters(clean);
    setAppliedFilters(clean);
    setPage(0);
  };

  const items = pageData?.content || [];

  return (
    <AppShell
      title="Discover Available Food"
      subtitle="Search live unexpired surplus batches from verified MealRelay providers."
      searchQuery={filters.q}
      onSearchChange={(val) => {
        setFilters((p) => ({ ...p, q: val }));
        setAppliedFilters((p) => ({ ...p, q: val }));
        setPage(0);
      }}
    >
      {error && <AlertBanner tone="danger" message={error} />}

      {checkingVerification ? (
        <Spinner label="Checking NGO verification..." />
      ) : !isVerifiedNgo ? (
        <EmptyState
          icon={<ShieldAlert className="h-6 w-6 text-amberbrand" />}
          title="Verification required before discovering or claiming food"
          description="Only Admin-verified NGO organizations can browse and claim surplus food batches. Check your verification status on your Organization Profile."
          action={
            <Link to="/organizations">
              <Button variant="obsidian" size="md">
                View Organization Profile
              </Button>
            </Link>
          }
        />
      ) : (
        <>
          <Card>
            <form onSubmit={handleApplyFilters} className="space-y-4">
              <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
                <Input
                  id="disc-q"
                  label="Search Food"
                  placeholder="Biryani, bread, soup..."
                  value={filters.q}
                  onChange={(e) => setFilters((p) => ({ ...p, q: e.target.value }))}
                />
                <Input
                  id="disc-city"
                  label="City"
                  placeholder="Pune"
                  value={filters.city}
                  onChange={(e) => setFilters((p) => ({ ...p, city: e.target.value }))}
                />
                <Select
                  id="disc-category"
                  label="Food Category"
                  value={filters.foodCategory}
                  onChange={(e) => setFilters((p) => ({ ...p, foodCategory: e.target.value }))}
                >
                  <option value="">All categories</option>
                  {FOOD_CATEGORIES.map((cat) => (
                    <option key={cat} value={cat}>
                      {formatEnumLabel(cat)}
                    </option>
                  ))}
                </Select>
                <Select
                  id="disc-dietary"
                  label="Dietary Type"
                  value={filters.dietaryType}
                  onChange={(e) => setFilters((p) => ({ ...p, dietaryType: e.target.value }))}
                >
                  <option value="">All dietary types</option>
                  {DIETARY_TYPES.map((dt) => (
                    <option key={dt} value={dt}>
                      {formatEnumLabel(dt)}
                    </option>
                  ))}
                </Select>
              </div>

              <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
                <Input
                  id="disc-min-qty"
                  label="Min Available Quantity"
                  type="number"
                  min="1"
                  placeholder="e.g. 10"
                  value={filters.minQuantity}
                  onChange={(e) => setFilters((p) => ({ ...p, minQuantity: e.target.value }))}
                />
                <Select
                  id="disc-sort-by"
                  label="Sort By"
                  value={filters.sortBy}
                  onChange={(e) => setFilters((p) => ({ ...p, sortBy: e.target.value }))}
                >
                  <option value="expiryAt">Soonest Expiry</option>
                  <option value="pickupDeadline">Pickup Deadline</option>
                  <option value="availableQuantity">Available Quantity</option>
                  <option value="createdAt">Newest Listed</option>
                </Select>
                <Select
                  id="disc-sort-dir"
                  label="Order"
                  value={filters.sortDir}
                  onChange={(e) => setFilters((p) => ({ ...p, sortDir: e.target.value }))}
                >
                  <option value="asc">Ascending</option>
                  <option value="desc">Descending</option>
                </Select>
                <div className="flex items-end gap-2">
                  <Button type="submit" variant="obsidian" className="flex-1" iconLeft={<Filter className="h-3.5 w-3.5" />}>
                    Apply
                  </Button>
                  <Button type="button" variant="secondary" onClick={handleResetFilters}>
                    Reset
                  </Button>
                </div>
              </div>
            </form>
          </Card>

          {loading ? (
            <Spinner label="Searching active donations..." />
          ) : items.length === 0 ? (
            <EmptyState
              icon={<Compass className="h-6 w-6" />}
              title="No active surplus batches match"
              description="Try broadening your city, category, or minimum quantity filter."
            />
          ) : (
            <>
              <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
                {items.map((donation) => (
                  <Card key={donation.id} className="flex flex-col justify-between gap-4 transition hover:shadow-float">
                    <div>
                      <div className="flex items-start justify-between gap-2">
                        <StatusBadge status={donation.status} />
                        <Badge tone="neutral">{formatEnumLabel(donation.foodCategory)}</Badge>
                      </div>

                      <h2 className="mt-3 text-base font-bold text-ink">{donation.foodName}</h2>
                      <p className="mt-0.5 text-xs font-medium text-ink-muted">
                        {donation.providerOrgName} • {donation.city}, {donation.state}
                      </p>

                      {donation.description && (
                        <p className="mt-2 text-xs text-ink-secondary line-clamp-2">{donation.description}</p>
                      )}

                      <div className="mt-4">
                        <ProgressBar
                          value={donation.availableQuantity}
                          max={donation.totalQuantity}
                          leftLabel={`${donation.availableQuantity} ${donation.quantityUnit} available`}
                          rightLabel={`of ${donation.totalQuantity}`}
                        />
                      </div>

                      <div className="mt-3 space-y-1 text-xs text-ink-muted">
                        <p>Pickup by: {formatDateTime(donation.pickupDeadline)}</p>
                        <p>Expires at: {formatDateTime(donation.expiryAt)}</p>
                      </div>
                    </div>

                    <Link to={`/discover/${donation.id}`}>
                      <Button variant="obsidian" className="w-full" iconRight={<ArrowRight className="h-4 w-4" />}>
                        View Details &amp; Claim
                      </Button>
                    </Link>
                  </Card>
                ))}
              </div>

              <Card>
                <Pagination
                  page={pageData?.page ?? 0}
                  totalPages={pageData?.totalPages ?? 0}
                  totalElements={pageData?.totalElements ?? 0}
                  onPageChange={setPage}
                />
              </Card>
            </>
          )}
        </>
      )}
    </AppShell>
  );
}
