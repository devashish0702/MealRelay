import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { AppRoutes } from '../App';
import { tokenStore } from '../api/tokenStore';
import { AuthProvider } from '../context/AuthContext';
import { authApi } from '../api/authApi';
import { donationsApi } from '../api/donationsApi';
import { claimsApi } from '../api/claimsApi';
import { deliveriesApi } from '../api/deliveriesApi';
import { organizationsApi } from '../api/organizationsApi';
import { notificationsApi } from '../api/notificationsApi';

vi.mock('../api/authApi', () => ({
  authApi: {
    health: vi.fn(),
    login: vi.fn(),
    register: vi.fn(),
    logout: vi.fn(),
    me: vi.fn(),
  },
}));

vi.mock('../api/donationsApi', () => ({
  donationsApi: {
    create: vi.fn(),
    update: vi.fn(),
    cancel: vi.fn(),
    getMyDonations: vi.fn(),
    getById: vi.fn(),
  },
}));

vi.mock('../api/claimsApi', () => ({
  claimsApi: {
    getForDonation: vi.fn(),
    getById: vi.fn(),
    approve: vi.fn(),
    reject: vi.fn(),
  },
}));

vi.mock('../api/deliveriesApi', () => ({
  deliveriesApi: {
    getById: vi.fn(),
    issuePickupOtp: vi.fn(),
  },
}));

vi.mock('../api/organizationsApi', () => ({
  organizationsApi: {
    getMy: vi.fn(),
    getById: vi.fn(),
    create: vi.fn(),
    update: vi.fn(),
    getMembers: vi.fn(),
    addMember: vi.fn(),
    removeMember: vi.fn(),
  },
}));

vi.mock('../api/notificationsApi', () => ({
  notificationsApi: {
    unreadCount: vi.fn(),
    list: vi.fn(),
    markAsRead: vi.fn(),
    markAllAsRead: vi.fn(),
  },
}));

const SAMPLE_ORG = {
  id: 'org-1',
  name: 'Grand Spice Kitchen',
  organizationType: 'PROVIDER',
  providerSubtype: 'HOTEL',
  registrationOrPermitNumber: 'FSSAI-2026-101',
  address: '14 MG Road',
  city: 'Pune',
  pincode: '411001',
  operatingHours: '08:00 - 22:00',
  verificationStatus: 'VERIFIED',
};

const SAMPLE_DONATION = {
  id: 'don-1',
  providerOrgId: 'org-1',
  providerOrgName: 'Grand Spice Kitchen',
  foodName: 'Veg Biryani Trays',
  description: 'Foil packed',
  foodCategory: 'COOKED_MEAL',
  dietaryType: 'VEG',
  totalQuantity: 100,
  availableQuantity: 40,
  quantityUnit: 'SERVINGS',
  preparedAt: new Date(Date.now() - 60 * 60 * 1000).toISOString(),
  pickupDeadline: new Date(Date.now() + 2 * 60 * 60 * 1000).toISOString(),
  expiryAt: new Date(Date.now() + 4 * 60 * 60 * 1000).toISOString(),
  pickupAddress: '14 MG Road',
  city: 'Pune',
  state: 'Maharashtra',
  foodSafetyAccepted: true,
  approvalPolicy: 'PROVIDER_APPROVAL_REQUIRED',
  status: 'PARTIALLY_CLAIMED',
};

async function renderLoggedInProvider(initialPath) {
  tokenStore.setTokens('jwt-prov', 'rt-prov');
  authApi.login.mockResolvedValue({ accessToken: 'jwt-prov', refreshToken: 'rt-prov' });
  authApi.me.mockResolvedValue({
    userId: 'user-prov-1',
    email: 'owner@spice.org',
    fullName: 'Aarav Mehta',
    role: 'PROVIDER',
    accountStatus: 'ACTIVE',
    verificationStatus: 'VERIFIED',
    organizations: [
      {
        organizationId: 'org-1',
        name: 'Grand Spice Kitchen',
        organizationType: 'PROVIDER',
        verificationStatus: 'VERIFIED',
        memberRole: 'OWNER',
      },
    ],
  });

  // Trigger auth hydration cleanly via /login submission in memory OR pre-seed AuthProvider?
  // Login cleanly via UI once in helper so AuthContext holds user state identically to production.
  const utils = render(
    <AuthProvider>
      <MemoryRouter initialEntries={['/login']}>
        <AppRoutes />
      </MemoryRouter>
    </AuthProvider>
  );

  const user = userEvent.setup();
  await user.type(screen.getByLabelText(/Email address/i), 'owner@spice.org');
  await user.type(screen.getByLabelText(/^Password/i, { selector: 'input' }), 'StrongPass!123');
  await user.click(screen.getByRole('button', { name: /^Sign in$/i }));
  await screen.findByText(/Welcome, Aarav Mehta/i);

  return { user, ...utils, initialPath };
}

describe('MealRelay Provider Dashboard', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    organizationsApi.getMy.mockResolvedValue([
      { organization: SAMPLE_ORG, memberRole: 'OWNER', joinedAt: '2026-12-08T10:00:00Z' },
    ]);
    organizationsApi.getMembers.mockResolvedValue([
      {
        memberId: 'mem-1',
        userId: 'user-prov-1',
        fullName: 'Aarav Mehta',
        email: 'owner@spice.org',
        memberRole: 'OWNER',
        active: true,
        joinedAt: '2026-12-08T10:00:00Z',
      },
    ]);
    donationsApi.getMyDonations.mockResolvedValue({
      content: [SAMPLE_DONATION],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      last: true,
    });
    donationsApi.getById.mockResolvedValue(SAMPLE_DONATION);
    claimsApi.getForDonation.mockResolvedValue({
      content: [
        {
          id: 'claim-1',
          ngoOrgName: 'Hope Shelter',
          claimedQuantity: 30,
          status: 'PENDING_APPROVAL',
          deliveryStatus: null,
          claimedAt: '2026-12-08T12:00:00Z',
          notes: 'Arriving with van',
        },
        {
          id: 'claim-2',
          ngoOrgName: 'Care Foundation',
          claimedQuantity: 30,
          status: 'VOLUNTEER_ASSIGNED',
          deliveryId: 'del-2',
          deliveryStatus: 'ASSIGNED',
          pickupOtpIssued: false,
          claimedAt: '2026-12-08T11:30:00Z',
        },
      ],
      page: 0,
      size: 10,
      totalElements: 2,
      totalPages: 1,
      last: true,
    });
    notificationsApi.unreadCount.mockResolvedValue({ unreadCount: 1 });
    notificationsApi.list.mockResolvedValue({
      content: [
        {
          id: 'notif-1',
          title: 'New Claim Received',
          message: 'Hope Shelter requested approval for 30 servings.',
          isRead: false,
          createdAt: '2026-12-08T12:00:00Z',
        },
      ],
      page: 0,
      size: 15,
      totalElements: 1,
      totalPages: 1,
      last: true,
    });
  });

  it('renders Overview KPIs from real API records, supports Create Donation validation & submission', async () => {
    const { user } = await renderLoggedInProvider('/dashboard');

    expect(await screen.findByText('Veg Biryani Trays')).toBeInTheDocument();
    expect(screen.getByText(/60 of 100 units claimed/i)).toBeInTheDocument();

    // Navigate to Publish Donation (/donations/new)
    await user.click(screen.getByRole('button', { name: /Publish Donation/i }));
    expect(await screen.findByRole('heading', { name: /Publish Surplus Donation/i })).toBeInTheDocument();

    // Submit empty -> inline validation prevents API call
    await user.click(screen.getByRole('button', { name: /^Publish Donation$/i }));
    expect(await screen.findByText(/Food name is required/i)).toBeInTheDocument();
    expect(screen.getByText(/You must confirm food safety compliance/i)).toBeInTheDocument();
    expect(donationsApi.create).not.toHaveBeenCalled();

    donationsApi.create.mockResolvedValueOnce({
      ...SAMPLE_DONATION,
      id: 'don-new',
      foodName: 'Fresh Paneer Curry',
      totalQuantity: 50,
      availableQuantity: 50,
      status: 'AVAILABLE',
    });

    await user.type(screen.getByLabelText(/Food Name/i), 'Fresh Paneer Curry');
    await user.clear(screen.getByLabelText(/Total Quantity/i));
    await user.type(screen.getByLabelText(/Total Quantity/i), '50');
    await user.type(screen.getByLabelText(/State/i), 'Maharashtra');
    await user.click(screen.getByRole('checkbox'));
    await user.click(screen.getByRole('button', { name: /^Publish Donation$/i }));

    await waitFor(() => expect(donationsApi.create).toHaveBeenCalledTimes(1));
    expect(donationsApi.create).toHaveBeenCalledWith(
      expect.objectContaining({
        organizationId: 'org-1',
        foodName: 'Fresh Paneer Curry',
        totalQuantity: 50,
        foodSafetyAccepted: true,
      })
    );
    expect(await screen.findByText(/Donation published successfully/i)).toBeInTheDocument();
  });

  it('supports My Donations filtering, pagination, Edit, Cancel, Claims Approval/Rejection & Pickup OTP', async () => {
    const { user } = await renderLoggedInProvider('/dashboard');

    await user.click(screen.getByRole('link', { name: /My Donations/i }));
    expect(await screen.findByRole('heading', { name: /My Donations/i })).toBeInTheDocument();

    // Filter by status calls backend with status param
    await user.selectOptions(screen.getByLabelText(/Status/i), 'AVAILABLE');
    await waitFor(() =>
      expect(donationsApi.getMyDonations).toHaveBeenCalledWith(
        expect.objectContaining({ status: 'AVAILABLE', page: 0 })
      )
    );
    await user.selectOptions(screen.getByLabelText(/Status/i), '');

    // Open Donation Details -> verify claims, approve, reject & issue pickup OTP
    await user.click(screen.getByRole('button', { name: /Details/i }));
    expect(await screen.findByText('Hope Shelter')).toBeInTheDocument();
    expect(screen.getByText('Care Foundation')).toBeInTheDocument();

    // Approve pending claim
    claimsApi.approve.mockResolvedValueOnce({ id: 'claim-1', status: 'CLAIMED' });
    await user.click(screen.getByRole('button', { name: /Approve Claim/i }));
    await waitFor(() => expect(claimsApi.approve).toHaveBeenCalledWith('claim-1'));

    // Reject pending claim with reason
    claimsApi.reject.mockResolvedValueOnce({ id: 'claim-1', status: 'REJECTED' });
    await user.click(screen.getByRole('button', { name: /^Reject$/i }));
    await user.type(screen.getByLabelText(/Rejection Reason/i), 'Batch reduced');
    await user.click(screen.getByRole('button', { name: /Confirm Rejection/i }));
    await waitFor(() => expect(claimsApi.reject).toHaveBeenCalledWith('claim-1', 'Batch reduced'));

    // Issue one-time Pickup OTP
    deliveriesApi.issuePickupOtp.mockResolvedValueOnce({
      deliveryId: 'del-2',
      otpType: 'PICKUP',
      otp: '482910',
      expiresAt: '2026-12-08T15:30:00Z',
      maxAttempts: 5,
    });
    await user.click(screen.getByRole('button', { name: /Issue Pickup OTP/i }));
    expect(await screen.findByText('482910')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /Done/i }));

    // Edit Donation
    donationsApi.update.mockResolvedValueOnce({ ...SAMPLE_DONATION, foodName: 'Veg Biryani Trays v2' });
    await user.click(screen.getByRole('button', { name: /^Edit$/i }));
    expect(await screen.findByRole('heading', { name: /Edit Donation/i })).toBeInTheDocument();
    await user.clear(screen.getByLabelText(/Food Name/i));
    await user.type(screen.getByLabelText(/Food Name/i), 'Veg Biryani Trays v2');
    await user.click(screen.getByRole('button', { name: /Save Changes/i }));
    await waitFor(() => expect(donationsApi.update).toHaveBeenCalledTimes(1));
    expect(await screen.findByText(/Donation updated successfully/i)).toBeInTheDocument();

    // Cancel Donation from My Donations
    await user.click(screen.getByRole('button', { name: /Go to My Donations/i }));
    donationsApi.cancel.mockResolvedValueOnce({ ...SAMPLE_DONATION, status: 'CANCELLED' });
    await user.click(screen.getByRole('button', { name: /^Cancel$/i }));
    await user.type(screen.getByLabelText(/Cancellation Reason/i), 'Kitchen maintenance');
    await user.click(screen.getByRole('button', { name: /Confirm Cancellation/i }));
    await waitFor(() => expect(donationsApi.cancel).toHaveBeenCalledWith('don-1', 'Kitchen maintenance'));
  });

  it('supports Organization Profile updates, adding staff members, and Notifications management', async () => {
    const { user } = await renderLoggedInProvider('/dashboard');

    await user.click(screen.getByRole('link', { name: /^Organization$/i }));
    expect(await screen.findByRole('heading', { name: /Organization Profile/i })).toBeInTheDocument();

    organizationsApi.update.mockResolvedValueOnce({
      ...SAMPLE_ORG,
      operatingHours: '09:00 - 23:00',
    });
    await user.clear(screen.getByLabelText(/Operating Hours/i));
    await user.type(screen.getByLabelText(/Operating Hours/i), '09:00 - 23:00');
    await user.click(screen.getByRole('button', { name: /Save Organization Profile/i }));
    await waitFor(() => expect(organizationsApi.update).toHaveBeenCalledTimes(1));
    expect(await screen.findByText(/Updated "Grand Spice Kitchen" profile/i)).toBeInTheDocument();

    // Add staff member
    organizationsApi.addMember.mockResolvedValueOnce({
      memberId: 'mem-2',
      email: 'staff@spice.org',
      memberRole: 'STAFF',
    });
    await user.click(screen.getByRole('button', { name: /^Add$/i }));
    await user.type(screen.getByLabelText(/Staff User Email/i), 'staff@spice.org');
    await user.click(screen.getByRole('button', { name: /Add Member/i }));
    await waitFor(() =>
      expect(organizationsApi.addMember).toHaveBeenCalledWith('org-1', {
        email: 'staff@spice.org',
        memberRole: 'STAFF',
      })
    );

    // Notifications page: mark single read & filter unread only
    await user.click(screen.getByRole('link', { name: /Notifications/i }));
    expect(await screen.findByText('New Claim Received')).toBeInTheDocument();

    notificationsApi.markAsRead.mockResolvedValueOnce({ id: 'notif-1', isRead: true });
    await user.click(screen.getByRole('button', { name: /Mark as Read/i }));
    await waitFor(() => expect(notificationsApi.markAsRead).toHaveBeenCalledWith('notif-1'));

    await user.click(screen.getByRole('button', { name: /Unread Only/i }));
    await waitFor(() =>
      expect(notificationsApi.list).toHaveBeenCalledWith(expect.objectContaining({ unreadOnly: true }))
    );
  });
});
