import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ArrowLeft, ArrowRight, Building2, CheckCircle2, Eye, EyeOff, Truck } from 'lucide-react';
import { PublicLayout } from '../components/layout';
import { AlertBanner, Badge, Button, Card, Input, Select, StatusBadge } from '../components/ui';
import { useAuth } from '../context/AuthContext';
import { buildRegisterPayload, validateRegistration } from '../utils/authValidation';

const ROLE_META = {
  PROVIDER: {
    title: 'Provider Registration',
    subtitle: 'Register a restaurant, hotel, hostel, or canteen to donate fresh surplus.',
    icon: Building2,
    sectionTitle: 'Provider Organization Details',
  },
  NGO: {
    title: 'NGO Registration',
    subtitle: 'Register a verified NGO or shelter to discover and claim surplus food.',
    icon: CheckCircle2,
    sectionTitle: 'NGO Organization Details',
  },
  VOLUNTEER: {
    title: 'Volunteer Registration',
    subtitle: 'Register as a courier to pick up and deliver rescued food batches.',
    icon: Truck,
    sectionTitle: 'Courier Vehicle & Capacity',
  },
};

const ROLE_SWITCH_LINKS = [
  { role: 'PROVIDER', label: 'Provider', to: '/register/provider' },
  { role: 'NGO', label: 'NGO', to: '/register/ngo' },
  { role: 'VOLUNTEER', label: 'Volunteer', to: '/register/volunteer' },
];

const INITIAL_FORM = {
  fullName: '',
  email: '',
  phone: '',
  password: '',
  confirmPassword: '',
  orgName: '',
  providerSubtype: 'RESTAURANT',
  registrationOrPermitNumber: '',
  address: '',
  city: '',
  pincode: '',
  operatingHours: '',
  serviceRadiusKm: '15',
  beneficiaryCapacity: '100',
  vehicleType: 'TWO_WHEELER',
  maxCapacityKg: '20',
};

export function RoleRegistrationPage({ role }) {
  const { register, loading } = useAuth();
  const navigate = useNavigate();
  const meta = ROLE_META[role] || ROLE_META.PROVIDER;
  const RoleIcon = meta.icon;

  const [form, setForm] = useState(INITIAL_FORM);
  const [showPassword, setShowPassword] = useState(false);
  const [fieldErrors, setFieldErrors] = useState({});
  const [error, setError] = useState(null);
  const [registeredProfile, setRegisteredProfile] = useState(null);

  const updateField = (key) => (e) => {
    setForm((prev) => ({ ...prev, [key]: e.target.value }));
  };

  const mapServerValidationErrors = (serverErrors) => {
    if (!serverErrors) return {};
    const mapped = { ...serverErrors };
    if (serverErrors['organization.name']) mapped.orgName = serverErrors['organization.name'];
    if (serverErrors['organization.address']) mapped.address = serverErrors['organization.address'];
    if (serverErrors['organization.city']) mapped.city = serverErrors['organization.city'];
    if (serverErrors['organization.pincode']) mapped.pincode = serverErrors['organization.pincode'];
    if (serverErrors['organization.providerSubtype']) mapped.providerSubtype = serverErrors['organization.providerSubtype'];
    if (serverErrors['organization.serviceRadiusKm']) mapped.serviceRadiusKm = serverErrors['organization.serviceRadiusKm'];
    if (serverErrors['organization.beneficiaryCapacity']) {
      mapped.beneficiaryCapacity = serverErrors['organization.beneficiaryCapacity'];
    }
    if (serverErrors['volunteerProfile.city']) mapped.city = serverErrors['volunteerProfile.city'];
    if (serverErrors['volunteerProfile.pincode']) mapped.pincode = serverErrors['volunteerProfile.pincode'];
    if (serverErrors['volunteerProfile.vehicleType']) mapped.vehicleType = serverErrors['volunteerProfile.vehicleType'];
    if (serverErrors['volunteerProfile.maxCapacityKg']) mapped.maxCapacityKg = serverErrors['volunteerProfile.maxCapacityKg'];
    return mapped;
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError(null);

    const validation = validateRegistration(role, form);
    if (Object.keys(validation).length > 0) {
      setFieldErrors(validation);
      return;
    }
    setFieldErrors({});

    try {
      const payload = buildRegisterPayload(role, form);
      const profile = await register(payload);
      setRegisteredProfile(profile);
    } catch (err) {
      setError(err.message || 'Registration failed');
      if (err.validationErrors) {
        setFieldErrors(mapServerValidationErrors(err.validationErrors));
      }
    }
  };

  if (registeredProfile) {
    return (
      <PublicLayout>
        <div className="mx-auto max-w-lg px-5 py-12 sm:py-16">
          <Card className="p-6 sm:p-8 text-center shadow-float">
            <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-2xl bg-limebrand-soft text-limebrand-deep">
              <CheckCircle2 className="h-6 w-6" />
            </div>
            <h1 className="mt-4 text-2xl font-bold text-ink">Registration successful</h1>
            <p className="mt-1.5 text-sm text-ink-secondary">
              Welcome, <span className="font-semibold text-ink">{registeredProfile.fullName}</span>. Your{' '}
              <span className="font-semibold text-ink">{registeredProfile.role}</span> account is created and awaiting
              admin verification.
            </p>
            <div className="mt-4 flex items-center justify-center gap-2">
              <StatusBadge status={registeredProfile.verificationStatus || 'PENDING'} />
              <Badge tone="neutral">{registeredProfile.email}</Badge>
            </div>
            <Button
              variant="obsidian"
              size="lg"
              className="mt-6 w-full"
              iconRight={<ArrowRight className="h-4 w-4" />}
              onClick={() => navigate('/dashboard', { replace: true })}
            >
              Continue to Workspace
            </Button>
          </Card>
        </div>
      </PublicLayout>
    );
  }

  return (
    <PublicLayout>
      <div className="mx-auto max-w-2xl px-5 py-10 sm:py-14">
        <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
          <Link to="/register" className="inline-flex items-center gap-1.5 text-xs font-semibold text-ink-secondary hover:text-ink">
            <ArrowLeft className="h-3.5 w-3.5" />
            <span>All registration options</span>
          </Link>

          <div className="flex items-center gap-1.5 rounded-full border border-line bg-surface p-1">
            {ROLE_SWITCH_LINKS.map((item) => (
              <Link
                key={item.role}
                to={item.to}
                className={`rounded-full px-3 py-1 text-xs font-semibold transition ${
                  item.role === role ? 'bg-ink text-white' : 'text-ink-secondary hover:text-ink'
                }`}
              >
                {item.label}
              </Link>
            ))}
          </div>
        </div>

        <Card className="p-6 sm:p-8 shadow-float">
          <div className="mb-6 flex items-start gap-3">
            <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-subtle text-ink">
              <RoleIcon className="h-5 w-5" />
            </div>
            <div>
              <h1 className="text-2xl font-bold tracking-tight text-ink">{meta.title}</h1>
              <p className="mt-1 text-sm text-ink-muted">{meta.subtitle}</p>
            </div>
          </div>

          {error && <AlertBanner tone="danger" message={error} className="mb-5" />}

          <form noValidate onSubmit={handleSubmit} className="space-y-6">
            <div className="space-y-4">
              <h2 className="text-xs font-semibold uppercase tracking-wider text-ink-muted">
                1. Account Credentials
              </h2>
              <div className="grid gap-4 sm:grid-cols-2">
                <Input
                  id="reg-fullname"
                  label="Full Name"
                  placeholder="Aarav Mehta"
                  value={form.fullName}
                  onChange={updateField('fullName')}
                  error={fieldErrors.fullName}
                  required
                />
                <Input
                  id="reg-phone"
                  label="Phone Number"
                  placeholder="+91-9876543210"
                  value={form.phone}
                  onChange={updateField('phone')}
                  error={fieldErrors.phone}
                  required
                />
                <Input
                  id="reg-email"
                  label="Email Address"
                  type="email"
                  placeholder="you@organization.org"
                  value={form.email}
                  onChange={updateField('email')}
                  error={fieldErrors.email}
                  required
                />
                <div className="relative">
                  <Input
                    id="reg-password"
                    label="Password"
                    type={showPassword ? 'text' : 'password'}
                    hint="8+ chars, upper, lower, digit, symbol"
                    value={form.password}
                    onChange={updateField('password')}
                    error={fieldErrors.password}
                    className="pr-10"
                    required
                  />
                  <button
                    type="button"
                    onClick={() => setShowPassword((prev) => !prev)}
                    aria-label={showPassword ? 'Hide password' : 'Show password'}
                    className="absolute right-2.5 top-[31px] rounded-lg p-1.5 text-ink-muted hover:bg-subtle hover:text-ink"
                  >
                    {showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                  </button>
                </div>
              </div>
              <Input
                id="reg-confirm-password"
                label="Confirm Password"
                type={showPassword ? 'text' : 'password'}
                value={form.confirmPassword}
                onChange={updateField('confirmPassword')}
                error={fieldErrors.confirmPassword}
                required
              />
            </div>

            <div className="space-y-4 rounded-2xl border border-line bg-subtle/40 p-4 sm:p-5">
              <h2 className="text-xs font-semibold uppercase tracking-wider text-ink-muted">
                2. {meta.sectionTitle}
              </h2>

              {(role === 'PROVIDER' || role === 'NGO') && (
                <>
                  <div className="grid gap-4 sm:grid-cols-2">
                    <Input
                      id="org-name"
                      label="Organization Name"
                      placeholder={role === 'PROVIDER' ? 'Grand Meridian Hotel' : 'Hope Shelter Foundation'}
                      value={form.orgName}
                      onChange={updateField('orgName')}
                      error={fieldErrors.orgName}
                      required
                    />

                    {role === 'PROVIDER' ? (
                      <Select
                        id="org-subtype"
                        label="Provider Subtype"
                        value={form.providerSubtype}
                        onChange={updateField('providerSubtype')}
                        error={fieldErrors.providerSubtype}
                        required
                      >
                        <option value="RESTAURANT">Restaurant</option>
                        <option value="HOTEL">Hotel</option>
                        <option value="HOSTEL">Hostel</option>
                        <option value="CANTEEN">Canteen</option>
                        <option value="OTHER">Other</option>
                      </Select>
                    ) : (
                      <Input
                        id="org-capacity"
                        label="Beneficiary Capacity"
                        type="number"
                        min="1"
                        value={form.beneficiaryCapacity}
                        onChange={updateField('beneficiaryCapacity')}
                        error={fieldErrors.beneficiaryCapacity}
                        required
                      />
                    )}

                    <Input
                      id="org-permit"
                      label={role === 'PROVIDER' ? 'FSSAI / Food Permit Number' : 'NGO Registration Number'}
                      placeholder={role === 'PROVIDER' ? 'FSSAI-MH-2026-8812' : 'NGO-MH-90421'}
                      value={form.registrationOrPermitNumber}
                      onChange={updateField('registrationOrPermitNumber')}
                      error={fieldErrors.registrationOrPermitNumber}
                    />

                    {role === 'PROVIDER' ? (
                      <Input
                        id="org-hours"
                        label="Operating Hours"
                        placeholder="08:00 - 23:00"
                        value={form.operatingHours}
                        onChange={updateField('operatingHours')}
                        error={fieldErrors.operatingHours}
                      />
                    ) : (
                      <Input
                        id="org-radius"
                        label="Service Radius (km)"
                        type="number"
                        min="1"
                        max="200"
                        value={form.serviceRadiusKm}
                        onChange={updateField('serviceRadiusKm')}
                        error={fieldErrors.serviceRadiusKm}
                        required
                      />
                    )}
                  </div>

                  <Input
                    id="org-address"
                    label="Street Address"
                    placeholder="14 MG Road, Camp"
                    value={form.address}
                    onChange={updateField('address')}
                    error={fieldErrors.address}
                    required
                  />
                </>
              )}

              {role === 'VOLUNTEER' && (
                <div className="grid gap-4 sm:grid-cols-2">
                  <Select
                    id="vol-vehicle"
                    label="Vehicle Type"
                    value={form.vehicleType}
                    onChange={updateField('vehicleType')}
                    error={fieldErrors.vehicleType}
                    required
                  >
                    <option value="ON_FOOT">On Foot</option>
                    <option value="BICYCLE">Bicycle</option>
                    <option value="TWO_WHEELER">Two Wheeler</option>
                    <option value="CAR">Car</option>
                    <option value="VAN">Van</option>
                  </Select>
                  <Input
                    id="vol-capacity"
                    label="Max Carrying Capacity (kg)"
                    type="number"
                    step="0.5"
                    min="0.5"
                    max="1000"
                    value={form.maxCapacityKg}
                    onChange={updateField('maxCapacityKg')}
                    error={fieldErrors.maxCapacityKg}
                    required
                  />
                </div>
              )}

              <div className="grid gap-4 sm:grid-cols-2">
                <Input
                  id="shared-city"
                  label="City"
                  placeholder="Pune"
                  value={form.city}
                  onChange={updateField('city')}
                  error={fieldErrors.city}
                  required
                />
                <Input
                  id="shared-pincode"
                  label="Pincode"
                  placeholder="411001"
                  value={form.pincode}
                  onChange={updateField('pincode')}
                  error={fieldErrors.pincode}
                  required
                />
              </div>
            </div>

            <Button
              type="submit"
              variant="obsidian"
              size="lg"
              loading={loading}
              iconRight={<ArrowRight className="h-4 w-4" />}
              className="w-full"
            >
              {loading ? 'Creating account...' : `Register as ${role.charAt(0) + role.slice(1).toLowerCase()}`}
            </Button>
          </form>

          <p className="mt-6 text-center text-xs text-ink-muted">
            Already registered?{' '}
            <Link to="/login" className="font-semibold text-ink hover:underline">
              Sign in
            </Link>
          </p>
        </Card>
      </div>
    </PublicLayout>
  );
}
