import { useEffect, useState } from 'react';
import { Truck, UserCheck } from 'lucide-react';
import { volunteersApi } from '../../api/volunteersApi';
import { AlertBanner, Badge, Button, EmptyState, Input, Modal, Spinner } from '../../components/ui';
import { formatEnumLabel } from '../../utils/formatters';

export function AssignVolunteerModal({ claim, open, onClose, onAssigned }) {
  const [cityFilter, setCityFilter] = useState('');
  const [volunteers, setVolunteers] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);
  const [selectedVolunteerId, setSelectedVolunteerId] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const loadVolunteers = async (city) => {
    setLoading(true);
    setError(null);
    try {
      const list = await volunteersApi.getAvailable(city?.trim() || undefined);
      setVolunteers(list || []);
      if (list?.length > 0 && !list.some((v) => v.volunteerUserId === selectedVolunteerId)) {
        setSelectedVolunteerId(list[0].volunteerUserId);
      } else if (!list?.length) {
        setSelectedVolunteerId('');
      }
    } catch (err) {
      setError(err.message || 'Unable to load available volunteers');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (!open || !claim) return;
    setSelectedVolunteerId('');
    setCityFilter('');
    loadVolunteers('');
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open, claim?.id]);

  const handleAssign = async () => {
    if (!claim || !selectedVolunteerId) return;
    setSubmitting(true);
    setError(null);
    try {
      const assignment = await volunteersApi.assignToClaim(claim.id, selectedVolunteerId);
      onAssigned?.(assignment);
      onClose?.();
    } catch (err) {
      setError(err.message || 'Unable to assign volunteer to this claim');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      open={open}
      onClose={onClose}
      title="Assign Available Volunteer"
      subtitle={claim ? `${claim.foodName} • ${claim.claimedQuantity} units` : ''}
      footer={
        <>
          <Button variant="secondary" size="sm" onClick={onClose} disabled={submitting}>
            Cancel
          </Button>
          <Button
            variant="obsidian"
            size="sm"
            loading={submitting}
            disabled={!selectedVolunteerId || loading}
            onClick={handleAssign}
            iconLeft={<UserCheck className="h-4 w-4" />}
          >
            Assign Volunteer
          </Button>
        </>
      }
    >
      <div className="space-y-4">
        <form
          onSubmit={(e) => {
            e.preventDefault();
            loadVolunteers(cityFilter);
          }}
          className="flex items-end gap-2"
        >
          <div className="flex-1">
            <Input
              id="assign-vol-city"
              label="Filter by city"
              value={cityFilter}
              onChange={(e) => setCityFilter(e.target.value)}
              placeholder="e.g. Pune"
            />
          </div>
          <Button type="submit" variant="secondary" size="sm" disabled={loading}>
            Filter
          </Button>
        </form>

        {error && <AlertBanner tone="danger" message={error} />}

        {loading ? (
          <Spinner label="Loading available volunteers..." />
        ) : volunteers.length === 0 ? (
          <EmptyState
            icon={<Truck className="h-5 w-5" />}
            title="No available volunteers found"
            description="Volunteers appear here when they are verified and marked AVAILABLE."
          />
        ) : (
          <div className="max-h-72 space-y-2 overflow-y-auto pr-1">
            {volunteers.map((vol) => {
              const selected = selectedVolunteerId === vol.volunteerUserId;
              return (
                <button
                  key={vol.volunteerUserId}
                  type="button"
                  onClick={() => setSelectedVolunteerId(vol.volunteerUserId)}
                  className={`w-full rounded-xl border p-3 text-left transition ${
                    selected
                      ? 'border-obsidian bg-subtle shadow-sm'
                      : 'border-line bg-surface hover:bg-subtle/60'
                  }`}
                >
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <p className="text-sm font-semibold text-ink">{vol.fullName}</p>
                      <p className="text-xs text-ink-muted">
                        {vol.city || 'Any city'}
                        {vol.pincode ? ` (${vol.pincode})` : ''}
                        {vol.phone ? ` • ${vol.phone}` : ''}
                      </p>
                    </div>
                    <Badge tone="success">{formatEnumLabel(vol.availabilityStatus)}</Badge>
                  </div>
                  <div className="mt-2 flex flex-wrap gap-3 text-[11px] text-ink-secondary">
                    {vol.vehicleType && <span>Vehicle: {formatEnumLabel(vol.vehicleType)}</span>}
                    {vol.maxCapacityKg != null && <span>Max capacity: {vol.maxCapacityKg} kg</span>}
                    <span>Completed: {vol.completedDeliveriesCount ?? 0}</span>
                  </div>
                </button>
              );
            })}
          </div>
        )}
      </div>
    </Modal>
  );
}
