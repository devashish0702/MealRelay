import { useCallback, useEffect, useState } from 'react';
import { Power, Save, ShieldCheck, UserCog } from 'lucide-react';
import { volunteersApi } from '../../api/volunteersApi';
import { AppShell } from '../../components/layout';
import {
  AlertBanner,
  Button,
  Card,
  CardHeader,
  Input,
  Select,
  Spinner,
  StatusBadge,
} from '../../components/ui';
import { formatDateTime, formatEnumLabel } from '../../utils/formatters';

const VEHICLE_TYPES = ['ON_FOOT', 'BICYCLE', 'TWO_WHEELER', 'CAR', 'VAN'];

export function VolunteerProfilePage() {
  const [profile, setProfile] = useState(null);
  const [form, setForm] = useState({
    city: '',
    pincode: '',
    latitude: '',
    longitude: '',
    vehicleType: 'TWO_WHEELER',
    maxCapacityKg: '15',
  });
  const [fieldErrors, setFieldErrors] = useState({});
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [toggling, setToggling] = useState(false);
  const [error, setError] = useState(null);
  const [feedback, setFeedback] = useState(null);

  const loadProfile = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await volunteersApi.getMyProfile();
      setProfile(data);
      setForm({
        city: data.city || '',
        pincode: data.pincode || '',
        latitude: data.latitude != null ? String(data.latitude) : '',
        longitude: data.longitude != null ? String(data.longitude) : '',
        vehicleType: data.vehicleType || 'TWO_WHEELER',
        maxCapacityKg: data.maxCapacityKg != null ? String(data.maxCapacityKg) : '15',
      });
    } catch (err) {
      setError(err.message || 'Unable to load volunteer profile');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadProfile();
  }, [loadProfile]);

  const validateProfile = () => {
    const errs = {};
    if (!form.city.trim()) errs.city = 'City is required.';
    else if (form.city.trim().length > 100) errs.city = 'City must be 100 characters or fewer.';

    if (!form.pincode.trim()) errs.pincode = 'Pincode is required.';
    else if (form.pincode.trim().length > 20) errs.pincode = 'Pincode must be 20 characters or fewer.';

    if (form.latitude !== '') {
      const lat = Number(form.latitude);
      if (Number.isNaN(lat) || lat < -90 || lat > 90) {
        errs.latitude = 'Latitude must be between -90 and 90.';
      }
    }
    if (form.longitude !== '') {
      const lng = Number(form.longitude);
      if (Number.isNaN(lng) || lng < -180 || lng > 180) {
        errs.longitude = 'Longitude must be between -180 and 180.';
      }
    }

    if (!VEHICLE_TYPES.includes(form.vehicleType)) {
      errs.vehicleType = 'Select a valid vehicle type.';
    }

    const cap = Number(form.maxCapacityKg);
    if (form.maxCapacityKg === '' || Number.isNaN(cap) || cap < 0.5 || cap > 1000) {
      errs.maxCapacityKg = 'Max capacity must be between 0.5 and 1000 kg.';
    }

    setFieldErrors(errs);
    return Object.keys(errs).length === 0;
  };

  const handleSaveProfile = async (e) => {
    e.preventDefault();
    setFeedback(null);
    setError(null);
    if (!validateProfile()) return;

    setSaving(true);
    try {
      const updated = await volunteersApi.updateMyProfile(form);
      setProfile(updated);
      setFeedback('Volunteer location and vehicle profile saved.');
    } catch (err) {
      setError(err.message || 'Unable to update volunteer profile');
    } finally {
      setSaving(false);
    }
  };

  const handleToggleAvailability = async () => {
    if (!profile) return;
    const nextStatus = profile.availabilityStatus === 'AVAILABLE' ? 'OFFLINE' : 'AVAILABLE';
    setToggling(true);
    setError(null);
    setFeedback(null);
    try {
      const updated = await volunteersApi.updateAvailability(nextStatus);
      setProfile(updated);
      setFeedback(`Availability status switched to ${formatEnumLabel(updated.availabilityStatus)}.`);
    } catch (err) {
      setError(err.message || 'Unable to change availability status');
    } finally {
      setToggling(false);
    }
  };

  const isVerified = profile?.verificationStatus === 'VERIFIED';
  const isBusy = profile?.availabilityStatus === 'BUSY';

  return (
    <AppShell
      title="Volunteer Profile & Availability"
      subtitle="Manage your service area, vehicle capacity, and dispatch readiness"
    >
      {error && <AlertBanner tone="danger" title="Profile update failed" message={error} />}
      {feedback && <AlertBanner tone="success" message={feedback} />}

      {loading ? (
        <Spinner label="Loading volunteer profile..." />
      ) : !profile ? (
        <AlertBanner tone="warning" message="Volunteer profile record could not be loaded." />
      ) : (
        <div className="grid gap-6 lg:grid-cols-3">
          <div className="space-y-4">
            <Card>
              <CardHeader
                title={profile.fullName}
                subtitle={profile.email}
                action={<StatusBadge status={profile.verificationStatus} />}
              />

              <dl className="mt-4 space-y-2.5 text-xs">
                <div className="flex justify-between gap-2">
                  <dt className="text-ink-muted">Phone</dt>
                  <dd className="font-medium text-ink">{profile.phone || '—'}</dd>
                </div>
                <div className="flex justify-between gap-2">
                  <dt className="text-ink-muted">Availability</dt>
                  <dd>
                    <StatusBadge status={profile.availabilityStatus} />
                  </dd>
                </div>
                <div className="flex justify-between gap-2">
                  <dt className="text-ink-muted">Completed Deliveries</dt>
                  <dd className="font-semibold text-ink">{profile.completedDeliveriesCount ?? 0}</dd>
                </div>
                <div className="flex justify-between gap-2">
                  <dt className="text-ink-muted">Verified At</dt>
                  <dd className="font-medium text-ink">{formatDateTime(profile.verifiedAt)}</dd>
                </div>
              </dl>

              {profile.rejectionReason && (
                <AlertBanner
                  tone="danger"
                  title="Verification Rejection Reason"
                  message={profile.rejectionReason}
                  className="mt-4"
                />
              )}
            </Card>

            <Card>
              <CardHeader
                title="Dispatch Availability"
                subtitle="Toggle AVAILABLE when ready for NGO assignment"
                action={<ShieldCheck className="h-4 w-4 text-ink-muted" />}
              />

              <div className="mt-4 space-y-3">
                {!isVerified && (
                  <AlertBanner
                    tone="warning"
                    message="Availability changes are enabled after an Administrator verifies your volunteer account."
                  />
                )}
                {isBusy && (
                  <AlertBanner
                    tone="info"
                    message="Your availability is automatically set to BUSY while an active delivery is in progress."
                  />
                )}
                <Button
                  variant={profile.availabilityStatus === 'AVAILABLE' ? 'secondary' : 'obsidian'}
                  className="w-full"
                  loading={toggling}
                  disabled={!isVerified || isBusy}
                  onClick={handleToggleAvailability}
                  iconLeft={<Power className="h-4 w-4" />}
                >
                  {isBusy
                    ? 'Busy on Active Delivery'
                    : profile.availabilityStatus === 'AVAILABLE'
                      ? 'Switch to OFFLINE'
                      : 'Switch to AVAILABLE'}
                </Button>
              </div>
            </Card>
          </div>

          <Card className="lg:col-span-2">
            <CardHeader
              title="Service Area & Vehicle Details"
              subtitle="Keep your city and carry capacity accurate for dispatch matching"
              action={<UserCog className="h-4 w-4 text-ink-muted" />}
            />

            <form onSubmit={handleSaveProfile} className="mt-4 space-y-4" noValidate>
              <div className="grid gap-4 sm:grid-cols-2">
                <Input
                  id="vol-city"
                  label="Service City"
                  value={form.city}
                  onChange={(e) => setForm((p) => ({ ...p, city: e.target.value }))}
                  error={fieldErrors.city}
                  maxLength={100}
                  required
                />
                <Input
                  id="vol-pincode"
                  label="Postal / Pincode"
                  value={form.pincode}
                  onChange={(e) => setForm((p) => ({ ...p, pincode: e.target.value }))}
                  error={fieldErrors.pincode}
                  maxLength={20}
                  required
                />
              </div>

              <div className="grid gap-4 sm:grid-cols-2">
                <Select
                  id="vol-vehicle-type"
                  label="Vehicle Type"
                  value={form.vehicleType}
                  onChange={(e) => setForm((p) => ({ ...p, vehicleType: e.target.value }))}
                  error={fieldErrors.vehicleType}
                  required
                >
                  {VEHICLE_TYPES.map((vt) => (
                    <option key={vt} value={vt}>
                      {formatEnumLabel(vt)}
                    </option>
                  ))}
                </Select>

                <Input
                  id="vol-max-capacity"
                  label="Max Carry Capacity (kg)"
                  type="number"
                  step="0.5"
                  min="0.5"
                  max="1000"
                  value={form.maxCapacityKg}
                  onChange={(e) => setForm((p) => ({ ...p, maxCapacityKg: e.target.value }))}
                  error={fieldErrors.maxCapacityKg}
                  required
                />
              </div>

              <div className="grid gap-4 sm:grid-cols-2">
                <Input
                  id="vol-latitude"
                  label="Latitude (optional)"
                  type="number"
                  step="any"
                  value={form.latitude}
                  onChange={(e) => setForm((p) => ({ ...p, latitude: e.target.value }))}
                  error={fieldErrors.latitude}
                  placeholder="e.g. 18.5204"
                />
                <Input
                  id="vol-longitude"
                  label="Longitude (optional)"
                  type="number"
                  step="any"
                  value={form.longitude}
                  onChange={(e) => setForm((p) => ({ ...p, longitude: e.target.value }))}
                  error={fieldErrors.longitude}
                  placeholder="e.g. 73.8567"
                />
              </div>

              <div className="flex justify-end pt-2">
                <Button type="submit" variant="obsidian" loading={saving} iconLeft={<Save className="h-4 w-4" />}>
                  Save Profile
                </Button>
              </div>
            </form>
          </Card>
        </div>
      )}
    </AppShell>
  );
}
