import { useCallback, useEffect, useState } from 'react';
import { Building2, Plus, Trash2, UserPlus, Users } from 'lucide-react';
import { organizationsApi } from '../api/organizationsApi';
import { AppShell } from '../components/layout';
import {
  AlertBanner,
  Badge,
  Button,
  Card,
  CardHeader,
  EmptyState,
  Input,
  Modal,
  Select,
  Spinner,
  StatusBadge,
} from '../components/ui';
import { useAuth } from '../context/AuthContext';
import { formatDateTime } from '../utils/formatters';

export function OrganizationProfilePage() {
  const { user, refreshCurrentUser } = useAuth();
  const [myOrgs, setMyOrgs] = useState([]);
  const [selectedOrgId, setSelectedOrgId] = useState('');
  const [members, setMembers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [feedback, setFeedback] = useState(null);

  const [form, setForm] = useState({
    name: '',
    providerSubtype: 'RESTAURANT',
    registrationOrPermitNumber: '',
    address: '',
    city: '',
    pincode: '',
    operatingHours: '',
    serviceRadiusKm: '15',
    beneficiaryCapacity: '100',
  });
  const [formErrors, setFormErrors] = useState({});
  const [saving, setSaving] = useState(false);

  const [memberOpen, setMemberOpen] = useState(false);
  const [memberEmail, setMemberEmail] = useState('');
  const [memberRole, setMemberRole] = useState('STAFF');
  const [memberError, setMemberError] = useState(null);
  const [addingMember, setAddingMember] = useState(false);

  const syncOrgForm = (org) => {
    if (!org) return;
    setForm({
      name: org.name || '',
      providerSubtype: org.providerSubtype || 'RESTAURANT',
      registrationOrPermitNumber: org.registrationOrPermitNumber || '',
      address: org.address || '',
      city: org.city || '',
      pincode: org.pincode || '',
      operatingHours: org.operatingHours || '',
      serviceRadiusKm: String(org.serviceRadiusKm ?? 15),
      beneficiaryCapacity: String(org.beneficiaryCapacity ?? 100),
    });
  };

  const loadOrganizations = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await organizationsApi.getMy();
      const list = data || [];
      setMyOrgs(list);
      if (list.length > 0) {
        const chosen = list.find((m) => m.organization.id === selectedOrgId) || list[0];
        setSelectedOrgId(chosen.organization.id);
        syncOrgForm(chosen.organization);
        const memList = await organizationsApi.getMembers(chosen.organization.id);
        setMembers(memList || []);
      }
    } catch (err) {
      setError(err.message || 'Unable to load organization profile');
    } finally {
      setLoading(false);
    }
  }, [selectedOrgId]);

  useEffect(() => {
    loadOrganizations();
  }, [loadOrganizations]);

  const activeEntry = myOrgs.find((m) => m.organization.id === selectedOrgId) || myOrgs[0];
  const org = activeEntry?.organization;
  const canManage = activeEntry?.memberRole === 'OWNER' || activeEntry?.memberRole === 'ADMIN';

  const handleSaveOrg = async (e) => {
    e.preventDefault();
    if (!org) return;
    const errs = {};
    if (!form.name.trim()) errs.name = 'Organization name is required';
    if (!form.address.trim()) errs.address = 'Address is required';
    if (!form.city.trim()) errs.city = 'City is required';
    if (!form.pincode.trim()) errs.pincode = 'Pincode is required';
    if (Object.keys(errs).length > 0) {
      setFormErrors(errs);
      return;
    }

    setFormErrors({});
    setSaving(true);
    setError(null);
    setFeedback(null);
    try {
      const updated = await organizationsApi.update(org.id, {
        name: form.name.trim(),
        providerSubtype: org.organizationType === 'PROVIDER' ? form.providerSubtype : null,
        registrationOrPermitNumber: form.registrationOrPermitNumber.trim() || null,
        address: form.address.trim(),
        city: form.city.trim(),
        pincode: form.pincode.trim(),
        latitude: org.latitude || null,
        longitude: org.longitude || null,
        serviceRadiusKm: org.organizationType === 'NGO' ? Number(form.serviceRadiusKm) : null,
        beneficiaryCapacity: org.organizationType === 'NGO' ? Number(form.beneficiaryCapacity) : null,
        operatingHours: org.organizationType === 'PROVIDER' ? form.operatingHours.trim() || null : null,
      });
      setFeedback(`Updated "${updated.name}" profile (${updated.verificationStatus}).`);
      await refreshCurrentUser();
      await loadOrganizations();
    } catch (err) {
      setError(err.message || 'Failed to update organization');
      if (err.validationErrors) setFormErrors(err.validationErrors);
    } finally {
      setSaving(false);
    }
  };

  const handleAddMember = async (e) => {
    e.preventDefault();
    if (!memberEmail.trim()) {
      setMemberError('User email is required');
      return;
    }
    setAddingMember(true);
    setMemberError(null);
    try {
      await organizationsApi.addMember(org.id, {
        email: memberEmail.trim(),
        memberRole,
      });
      setMemberOpen(false);
      setMemberEmail('');
      setFeedback('Staff member added to organization.');
      const memList = await organizationsApi.getMembers(org.id);
      setMembers(memList || []);
    } catch (err) {
      setMemberError(err.message || 'Unable to add member');
    } finally {
      setAddingMember(false);
    }
  };

  const handleRemoveMember = async (memberId, email) => {
    setError(null);
    setFeedback(null);
    try {
      await organizationsApi.removeMember(org.id, memberId);
      setFeedback(`Removed ${email} from organization.`);
      const memList = await organizationsApi.getMembers(org.id);
      setMembers(memList || []);
    } catch (err) {
      setError(err.message || 'Unable to remove member');
    }
  };

  return (
    <AppShell
      title="Organization Profile"
      subtitle="Manage your organization details, verification compliance, and staff members."
    >
      {feedback && <AlertBanner tone="success" message={feedback} />}
      {error && <AlertBanner tone="danger" message={error} />}

      {loading ? (
        <Spinner label="Loading organization profile..." />
      ) : !org ? (
        <EmptyState
          icon={<Building2 className="h-6 w-6" />}
          title="No organization membership found"
          description="Your account is not currently linked to an active organization."
        />
      ) : (
        <>
          {myOrgs.length > 1 && (
            <Card>
              <Select
                id="org-switcher"
                label="Select Organization"
                value={selectedOrgId}
                onChange={(e) => {
                  const id = e.target.value;
                  setSelectedOrgId(id);
                  const found = myOrgs.find((m) => m.organization.id === id);
                  if (found) syncOrgForm(found.organization);
                }}
              >
                {myOrgs.map((m) => (
                  <option key={m.organization.id} value={m.organization.id}>
                    {m.organization.name} ({m.memberRole})
                  </option>
                ))}
              </Select>
            </Card>
          )}

          {org.verificationStatus === 'REJECTED' && org.rejectionReason && (
            <AlertBanner tone="danger" title="Verification Rejected" message={org.rejectionReason} />
          )}

          <div className="grid gap-5 lg:grid-cols-3">
            <Card className="lg:col-span-2">
              <CardHeader
                title={org.name}
                subtitle={`${org.organizationType} • Member role: ${activeEntry.memberRole}`}
                action={<StatusBadge status={org.verificationStatus} />}
              />

              <form noValidate onSubmit={handleSaveOrg} className="mt-5 space-y-4">
                <div className="grid gap-4 sm:grid-cols-2">
                  <Input
                    id="org-edit-name"
                    label="Organization Name"
                    value={form.name}
                    onChange={(e) => setForm((p) => ({ ...p, name: e.target.value }))}
                    error={formErrors.name}
                    disabled={!canManage}
                    required
                  />
                  {org.organizationType === 'PROVIDER' ? (
                    <Select
                      id="org-edit-subtype"
                      label="Provider Subtype"
                      value={form.providerSubtype}
                      onChange={(e) => setForm((p) => ({ ...p, providerSubtype: e.target.value }))}
                      disabled={!canManage}
                    >
                      <option value="RESTAURANT">Restaurant</option>
                      <option value="HOTEL">Hotel</option>
                      <option value="HOSTEL">Hostel</option>
                      <option value="CANTEEN">Canteen</option>
                      <option value="OTHER">Other</option>
                    </Select>
                  ) : (
                    <Input
                      id="org-edit-capacity"
                      label="Beneficiary Capacity"
                      type="number"
                      min="1"
                      value={form.beneficiaryCapacity}
                      onChange={(e) => setForm((p) => ({ ...p, beneficiaryCapacity: e.target.value }))}
                      disabled={!canManage}
                    />
                  )}

                  <Input
                    id="org-edit-permit"
                    label="Permit / Registration Number"
                    hint="Changing permit number resets VERIFIED status to PENDING"
                    value={form.registrationOrPermitNumber}
                    onChange={(e) => setForm((p) => ({ ...p, registrationOrPermitNumber: e.target.value }))}
                    disabled={!canManage}
                  />

                  {org.organizationType === 'PROVIDER' ? (
                    <Input
                      id="org-edit-hours"
                      label="Operating Hours"
                      value={form.operatingHours}
                      onChange={(e) => setForm((p) => ({ ...p, operatingHours: e.target.value }))}
                      disabled={!canManage}
                    />
                  ) : (
                    <Input
                      id="org-edit-radius"
                      label="Service Radius (km)"
                      type="number"
                      min="1"
                      max="200"
                      value={form.serviceRadiusKm}
                      onChange={(e) => setForm((p) => ({ ...p, serviceRadiusKm: e.target.value }))}
                      disabled={!canManage}
                    />
                  )}
                </div>

                <Input
                  id="org-edit-address"
                  label="Street Address"
                  value={form.address}
                  onChange={(e) => setForm((p) => ({ ...p, address: e.target.value }))}
                  error={formErrors.address}
                  disabled={!canManage}
                  required
                />

                <div className="grid gap-4 sm:grid-cols-2">
                  <Input
                    id="org-edit-city"
                    label="City"
                    value={form.city}
                    onChange={(e) => setForm((p) => ({ ...p, city: e.target.value }))}
                    error={formErrors.city}
                    disabled={!canManage}
                    required
                  />
                  <Input
                    id="org-edit-pincode"
                    label="Pincode"
                    value={form.pincode}
                    onChange={(e) => setForm((p) => ({ ...p, pincode: e.target.value }))}
                    error={formErrors.pincode}
                    disabled={!canManage}
                    required
                  />
                </div>

                {canManage && (
                  <div className="flex justify-end pt-2">
                    <Button type="submit" variant="obsidian" loading={saving}>
                      {saving ? 'Saving profile...' : 'Save Organization Profile'}
                    </Button>
                  </div>
                )}
              </form>
            </Card>

            <Card>
              <CardHeader
                title="Staff Members"
                subtitle={`${members.length} active member(s)`}
                action={
                  canManage && (
                    <Button
                      variant="secondary"
                      size="sm"
                      iconLeft={<Plus className="h-3.5 w-3.5" />}
                      onClick={() => {
                        setMemberOpen(true);
                        setMemberError(null);
                      }}
                    >
                      Add
                    </Button>
                  )
                }
              />

              <div className="mt-4 space-y-2.5">
                {members.length === 0 ? (
                  <EmptyState icon={<Users className="h-5 w-5" />} title="No members" />
                ) : (
                  members.map((m) => (
                    <div key={m.memberId} className="flex items-center justify-between gap-2 rounded-xl border border-line p-3 text-xs">
                      <div className="min-w-0">
                        <p className="font-semibold text-ink truncate">{m.fullName}</p>
                        <p className="text-ink-muted truncate">{m.email}</p>
                        <div className="mt-1 flex items-center gap-2">
                          <Badge tone="neutral">{m.memberRole}</Badge>
                          <span className="text-[11px] text-ink-muted">Joined {formatDateTime(m.joinedAt)}</span>
                        </div>
                      </div>
                      {canManage && m.userId !== user?.userId && (
                        <button
                          type="button"
                          onClick={() => handleRemoveMember(m.memberId, m.email)}
                          aria-label={`Remove ${m.email}`}
                          className="rounded-lg p-1.5 text-ink-muted hover:bg-dangerbrand-soft hover:text-dangerbrand"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      )}
                    </div>
                  ))
                )}
              </div>
            </Card>
          </div>
        </>
      )}

      <Modal
        open={memberOpen}
        onClose={() => !addingMember && setMemberOpen(false)}
        title="Add Organization Staff"
        subtitle="User must already have a registered account matching this organization's role."
      >
        <form onSubmit={handleAddMember} className="space-y-4">
          {memberError && <AlertBanner tone="danger" message={memberError} />}
          <Input
            id="add-member-email"
            label="Staff User Email"
            type="email"
            placeholder="staff@kitchen.org"
            value={memberEmail}
            onChange={(e) => setMemberEmail(e.target.value)}
            required
          />
          <Select
            id="add-member-role"
            label="Member Role"
            value={memberRole}
            onChange={(e) => setMemberRole(e.target.value)}
          >
            <option value="STAFF">Staff</option>
            <option value="COORDINATOR">Coordinator</option>
            <option value="ADMIN">Admin</option>
          </Select>
          <div className="flex justify-end gap-2">
            <Button variant="secondary" onClick={() => setMemberOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" variant="obsidian" loading={addingMember} iconLeft={<UserPlus className="h-4 w-4" />}>
              Add Member
            </Button>
          </div>
        </form>
      </Modal>
    </AppShell>
  );
}
