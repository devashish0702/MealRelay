import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { ArrowLeft, CheckCircle2 } from 'lucide-react';
import { donationsApi } from '../../api/donationsApi';
import { organizationsApi } from '../../api/organizationsApi';
import { AppShell } from '../../components/layout';
import {
  AlertBanner,
  Button,
  Card,
  Input,
  Select,
  Spinner,
  Textarea,
} from '../../components/ui';
import {
  APPROVAL_POLICIES,
  buildDonationPayload,
  DIETARY_TYPES,
  FOOD_CATEGORIES,
  QUANTITY_UNITS,
  validateDonationForm,
} from '../../utils/donationValidation';
import { formatEnumLabel, toDatetimeLocalValue } from '../../utils/formatters';

function buildDefaultDates() {
  const now = new Date();
  const oneHourAgo = new Date(now.getTime() - 60 * 60 * 1000);
  const plusThreeHours = new Date(now.getTime() + 3 * 60 * 60 * 1000);
  const plusFiveHours = new Date(now.getTime() + 5 * 60 * 60 * 1000);
  return {
    preparedAt: toDatetimeLocalValue(oneHourAgo.toISOString()),
    pickupDeadline: toDatetimeLocalValue(plusThreeHours.toISOString()),
    expiryAt: toDatetimeLocalValue(plusFiveHours.toISOString()),
  };
}

export function DonationFormPage() {
  const { donationId } = useParams();
  const isEditMode = Boolean(donationId);
  const navigate = useNavigate();

  const [orgs, setOrgs] = useState([]);
  const [loadingInit, setLoadingInit] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState(null);
  const [fieldErrors, setFieldErrors] = useState({});
  const [savedDonation, setSavedDonation] = useState(null);

  const defaults = buildDefaultDates();
  const [form, setForm] = useState({
    organizationId: '',
    foodName: '',
    description: '',
    foodCategory: 'COOKED_MEAL',
    dietaryType: 'VEG',
    totalQuantity: '25',
    quantityUnit: 'SERVINGS',
    preparedAt: defaults.preparedAt,
    pickupDeadline: defaults.pickupDeadline,
    expiryAt: defaults.expiryAt,
    pickupAddress: '',
    city: '',
    state: '',
    imageUrl: '',
    storageInstructions: '',
    approvalPolicy: 'AUTO_APPROVE',
    foodSafetyAccepted: false,
  });

  useEffect(() => {
    let active = true;
    async function init() {
      setLoadingInit(true);
      setError(null);
      try {
        const myOrgs = await organizationsApi.getMy();
        if (!active) return;
        const orgList = myOrgs || [];
        setOrgs(orgList);

        if (isEditMode) {
          const existing = await donationsApi.getById(donationId);
          if (!active) return;
          setForm({
            organizationId: existing.providerOrgId || '',
            foodName: existing.foodName || '',
            description: existing.description || '',
            foodCategory: existing.foodCategory || 'COOKED_MEAL',
            dietaryType: existing.dietaryType || 'MIXED',
            totalQuantity: String(existing.totalQuantity ?? ''),
            quantityUnit: existing.quantityUnit || 'SERVINGS',
            preparedAt: toDatetimeLocalValue(existing.preparedAt),
            pickupDeadline: toDatetimeLocalValue(existing.pickupDeadline),
            expiryAt: toDatetimeLocalValue(existing.expiryAt),
            pickupAddress: existing.pickupAddress || '',
            city: existing.city || '',
            state: existing.state || '',
            imageUrl: existing.imageUrl || '',
            storageInstructions: existing.storageInstructions || '',
            approvalPolicy: existing.approvalPolicy || 'AUTO_APPROVE',
            foodSafetyAccepted: Boolean(existing.foodSafetyAccepted),
          });
        } else {
          const verifiedOrg =
            orgList.find((m) => m.organization?.verificationStatus === 'VERIFIED')?.organization ||
            orgList[0]?.organization;
          if (verifiedOrg) {
            setForm((prev) => ({
              ...prev,
              organizationId: verifiedOrg.id,
              pickupAddress: prev.pickupAddress || verifiedOrg.address || '',
              city: prev.city || verifiedOrg.city || '',
            }));
          }
        }
      } catch (err) {
        if (active) setError(err.message || 'Failed to load form data');
      } finally {
        if (active) setLoadingInit(false);
      }
    }
    init();
    return () => {
      active = false;
    };
  }, [donationId, isEditMode]);

  const updateField = (key) => (e) => {
    const val = e.target.type === 'checkbox' ? e.target.checked : e.target.value;
    setForm((prev) => ({ ...prev, [key]: val }));
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError(null);

    const validation = validateDonationForm(form);
    if (Object.keys(validation).length > 0) {
      setFieldErrors(validation);
      return;
    }
    setFieldErrors({});
    setSubmitting(true);

    try {
      const payload = buildDonationPayload(form, { includeOrgId: !isEditMode });
      const result = isEditMode
        ? await donationsApi.update(donationId, payload)
        : await donationsApi.create(payload);
      setSavedDonation(result);
    } catch (err) {
      setError(err.message || 'Unable to save donation');
      if (err.validationErrors) {
        setFieldErrors(err.validationErrors);
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AppShell
      title={isEditMode ? 'Edit Donation' : 'Publish Surplus Donation'}
      subtitle={
        isEditMode
          ? 'Update quantities, deadlines, or instructions before any claim is picked up.'
          : 'List fresh surplus food with safety timestamps for verified NGOs.'
      }
      primaryAction={
        <Link to="/donations">
          <Button variant="secondary" size="sm" className="h-10 rounded-full px-4" iconLeft={<ArrowLeft className="h-4 w-4" />}>
            Back to Donations
          </Button>
        </Link>
      }
    >
      {loadingInit ? (
        <Spinner label="Preparing donation form..." />
      ) : savedDonation ? (
        <Card className="mx-auto max-w-xl p-6 sm:p-8 text-center">
          <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-2xl bg-limebrand-soft text-limebrand-deep">
            <CheckCircle2 className="h-6 w-6" />
          </div>
          <h2 className="mt-4 text-xl font-bold text-ink">
            {isEditMode ? 'Donation updated successfully' : 'Donation published successfully'}
          </h2>
          <p className="mt-1.5 text-sm text-ink-secondary">
            <span className="font-semibold text-ink">{savedDonation.foodName}</span> ({savedDonation.availableQuantity}/
            {savedDonation.totalQuantity} {savedDonation.quantityUnit}) is now {savedDonation.status}.
          </p>
          <div className="mt-6 flex flex-wrap justify-center gap-3">
            <Button variant="obsidian" onClick={() => navigate(`/donations/${savedDonation.id}`)}>
              View Donation &amp; Claims
            </Button>
            <Button variant="secondary" onClick={() => navigate('/donations')}>
              Go to My Donations
            </Button>
          </div>
        </Card>
      ) : (
        <Card className="max-w-3xl">
          {error && <AlertBanner tone="danger" message={error} className="mb-5" />}

          <form noValidate onSubmit={handleSubmit} className="space-y-5">
            {!isEditMode && orgs.length > 1 && (
              <Select
                id="don-org"
                label="Provider Organization"
                value={form.organizationId}
                onChange={updateField('organizationId')}
                required
              >
                {orgs.map((m) => (
                  <option key={m.organization.id} value={m.organization.id}>
                    {m.organization.name} ({m.organization.verificationStatus})
                  </option>
                ))}
              </Select>
            )}

            <div className="grid gap-4 sm:grid-cols-2">
              <Input
                id="don-food-name"
                label="Food Name"
                placeholder="Evening Buffet Veg Biryani"
                value={form.foodName}
                onChange={updateField('foodName')}
                error={fieldErrors.foodName}
                required
              />

              <Select
                id="don-category"
                label="Food Category"
                value={form.foodCategory}
                onChange={updateField('foodCategory')}
                error={fieldErrors.foodCategory}
                required
              >
                {FOOD_CATEGORIES.map((cat) => (
                  <option key={cat} value={cat}>
                    {formatEnumLabel(cat)}
                  </option>
                ))}
              </Select>

              <Select
                id="don-dietary"
                label="Dietary Type"
                value={form.dietaryType}
                onChange={updateField('dietaryType')}
              >
                {DIETARY_TYPES.map((dt) => (
                  <option key={dt} value={dt}>
                    {formatEnumLabel(dt)}
                  </option>
                ))}
              </Select>

              <Select
                id="don-policy"
                label="Claim Approval Policy"
                value={form.approvalPolicy}
                onChange={updateField('approvalPolicy')}
              >
                {APPROVAL_POLICIES.map((pol) => (
                  <option key={pol} value={pol}>
                    {pol === 'AUTO_APPROVE' ? 'Auto Approve Claims' : 'Require Provider Approval'}
                  </option>
                ))}
              </Select>

              <Input
                id="don-qty"
                label="Total Quantity"
                type="number"
                min="1"
                max="100000"
                value={form.totalQuantity}
                onChange={updateField('totalQuantity')}
                error={fieldErrors.totalQuantity}
                required
              />

              <Select
                id="don-unit"
                label="Quantity Unit"
                value={form.quantityUnit}
                onChange={updateField('quantityUnit')}
                error={fieldErrors.quantityUnit}
                required
              >
                {QUANTITY_UNITS.map((unit) => (
                  <option key={unit} value={unit}>
                    {formatEnumLabel(unit)}
                  </option>
                ))}
              </Select>
            </div>

            <Textarea
              id="don-desc"
              label="Description & Allergen Notes"
              placeholder="Packaging format, allergens (nuts, dairy), serving notes..."
              value={form.description}
              onChange={updateField('description')}
              error={fieldErrors.description}
            />

            <div className="grid gap-4 sm:grid-cols-3">
              <Input
                id="don-prepared-at"
                label="Prepared At"
                type="datetime-local"
                value={form.preparedAt}
                onChange={updateField('preparedAt')}
                error={fieldErrors.preparedAt}
                required={form.foodCategory === 'COOKED_MEAL'}
              />
              <Input
                id="don-pickup-deadline"
                label="Pickup Deadline"
                type="datetime-local"
                value={form.pickupDeadline}
                onChange={updateField('pickupDeadline')}
                error={fieldErrors.pickupDeadline}
                required
              />
              <Input
                id="don-expiry-at"
                label="Expiry Timestamp"
                type="datetime-local"
                value={form.expiryAt}
                onChange={updateField('expiryAt')}
                error={fieldErrors.expiryAt}
                required
              />
            </div>

            <Input
              id="don-address"
              label="Pickup Address"
              placeholder="14 MG Road, Service Gate 2"
              value={form.pickupAddress}
              onChange={updateField('pickupAddress')}
              error={fieldErrors.pickupAddress}
              required
            />

            <div className="grid gap-4 sm:grid-cols-2">
              <Input
                id="don-city"
                label="City"
                placeholder="Pune"
                value={form.city}
                onChange={updateField('city')}
                error={fieldErrors.city}
                required
              />
              <Input
                id="don-state"
                label="State"
                placeholder="Maharashtra"
                value={form.state}
                onChange={updateField('state')}
                error={fieldErrors.state}
                required
              />
            </div>

            <div className="grid gap-4 sm:grid-cols-2">
              <Input
                id="don-storage"
                label="Storage Instructions"
                placeholder="Keep warm above 60C or refrigerate"
                value={form.storageInstructions}
                onChange={updateField('storageInstructions')}
                error={fieldErrors.storageInstructions}
              />
              <Input
                id="don-image"
                label="Optional Image URL"
                placeholder="https://example.org/batch.jpg"
                value={form.imageUrl}
                onChange={updateField('imageUrl')}
                error={fieldErrors.imageUrl}
              />
            </div>

            <div className="rounded-xl border border-line bg-subtle/50 p-4">
              <label className="flex items-start gap-2.5 text-xs text-ink cursor-pointer">
                <input
                  id="don-safety"
                  type="checkbox"
                  checked={form.foodSafetyAccepted}
                  onChange={updateField('foodSafetyAccepted')}
                  className="mt-0.5 h-4 w-4 rounded border-line-strong text-ink focus:ring-ink"
                />
                <span>
                  I confirm this surplus food is hygienically stored, accurately labeled, and safe for consumption within
                  the listed expiry deadline.
                </span>
              </label>
              {fieldErrors.foodSafetyAccepted && (
                <p className="mt-1.5 text-xs font-medium text-dangerbrand">{fieldErrors.foodSafetyAccepted}</p>
              )}
            </div>

            <div className="flex flex-wrap justify-end gap-3 pt-2">
              <Button type="button" variant="secondary" onClick={() => navigate('/donations')}>
                Cancel
              </Button>
              <Button type="submit" variant="obsidian" loading={submitting}>
                {submitting
                  ? isEditMode
                    ? 'Saving changes...'
                    : 'Publishing...'
                  : isEditMode
                    ? 'Save Changes'
                    : 'Publish Donation'}
              </Button>
            </div>
          </form>
        </Card>
      )}
    </AppShell>
  );
}
