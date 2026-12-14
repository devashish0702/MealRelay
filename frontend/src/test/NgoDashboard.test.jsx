import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { AppRoutes } from '../App';
import { authApi } from '../api/authApi';
import { tokenStore } from '../api/tokenStore';
import { claimsApi } from '../api/claimsApi';
import { deliveriesApi } from '../api/deliveriesApi';
import { donationsApi } from '../api/donationsApi';
import { notificationsApi } from '../api/notificationsApi';
import { organizationsApi } from '../api/organizationsApi';
import { volunteersApi } from '../api/volunteersApi';
import { AuthProvider } from '../context/AuthContext';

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
    discover: vi.fn(),
    getById: vi.fn(),
  },
}));

vi.mock('../api/claimsApi', () => ({
  claimsApi: {
    create: vi.fn(),
    getMyClaims: vi.fn(),
    cancel: vi.fn(),
  },
}));

vi.mock('../api/deliveriesApi', () => ({
  deliveriesApi: {
    getById: vi.fn(),
    issueDeliveryOtp: vi.fn(),
    verifyDelivery: vi.fn(),
  },
}));

vi.mock('../api/volunteersApi', () => ({
  volunteersApi: {
    getAvailable: vi.fn(),
    assignToClaim: vi.fn(),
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

const VERIFIED_NGO_ORG = {
  id: 'ngo-org-1',
  name: 'Hope Aid Foundation',
  organizationType: 'NGO',
  registrationOrPermitNumber: 'NGO-2026-441',
  address: '42 Station Road',
  city: 'Pune',
  pincode: '411004',
  operatingHours: '09:00 - 21:00',
  verificationStatus: 'VERIFIED',
};

const PENDING_NGO_ORG = {
  ...VERIFIED_NGO_ORG,
  verificationStatus: 'PENDING',
};

const DISCOVERABLE_DONATION = {
  id: 'don-ngo-1',
  providerOrgId: 'prov-org-1',
  providerOrgName: 'Grand Spice Kitchen',
  foodName: 'Vegetable Pulao Trays',
  description: 'Sealed thermal trays ready for pickup',
  foodCategory: 'COOKED_MEALS',
  dietaryType: 'VEG',
  totalQuantity: 40,
  availableQuantity: 15,
  quantityUnit: 'TRAYS',
  preparedAt: '2026-12-08T10:00:00Z',
  expiryAt: '2099-12-08T22:00:00Z',
  pickupDeadline: '2099-12-08T20:00:00Z',
  pickupAddress: '14 MG Road',
  city: 'Pune',
  state: 'Maharashtra',
  storageInstructions: 'Keep warm above 60C',
  foodSafetyAccepted: true,
  approvalPolicy: 'AUTO_APPROVE',
  status: 'PARTIALLY_CLAIMED',
};

const SAMPLE_CLAIM = {
  id: 'claim-ngo-1',
  donationId: 'don-ngo-1',
  foodName: 'Vegetable Pulao Trays',
  providerOrgId: 'prov-org-1',
  providerOrgName: 'Grand Spice Kitchen',
  ngoOrgId: 'ngo-org-1',
  ngoOrgName: 'Hope Aid Foundation',
  claimedQuantity: 5,
  remainingDonationQuantity: 10,
  status: 'CLAIMED',
  notes: 'Insulated van arriving before 6 PM',
  deliveryId: 'del-ngo-1',
  deliveryStatus: 'PENDING_ASSIGNMENT',
  pickupOtpIssued: true,
  deliveryOtpIssued: false,
  claimedAt: '2026-12-08T11:30:00Z',
};

const DELIVERED_CLAIM = {
  ...SAMPLE_CLAIM,
  id: 'claim-ngo-2',
  foodName: 'Fresh Bread Loaves',
  status: 'DELIVERED',
  deliveryId: 'del-ngo-2',
  deliveryStatus: 'DELIVERED',
  deliveryOtpIssued: true,
};

async function loginAsNgo({ verified = true } = {}) {
  tokenStore.clear();
  authApi.login.mockResolvedValue({
    accessToken: 'ngo-access-token',
    refreshToken: 'ngo-refresh-token',
    expiresIn: 900,
  });
  authApi.me.mockResolvedValue({
    userId: 'user-ngo-1',
    email: 'mira@hopeaid.org',
    fullName: 'Mira Patel',
    role: 'NGO',
    accountStatus: 'ACTIVE',
    verificationStatus: verified ? 'VERIFIED' : 'PENDING',
    organizations: [
      {
        organizationId: 'ngo-org-1',
        name: 'Hope Aid Foundation',
        organizationType: 'NGO',
        verificationStatus: verified ? 'VERIFIED' : 'PENDING',
        memberRole: 'OWNER',
      },
    ],
  });

  const org = verified ? VERIFIED_NGO_ORG : PENDING_NGO_ORG;
  organizationsApi.getMy.mockResolvedValue([
    { organization: org, memberRole: 'OWNER', joinedAt: '2026-12-08T10:00:00Z' },
  ]);

  const utils = render(
    <AuthProvider>
      <MemoryRouter initialEntries={['/login']}>
        <AppRoutes />
      </MemoryRouter>
    </AuthProvider>
  );

  const user = userEvent.setup();
  await user.type(screen.getByLabelText(/Email address/i), 'mira@hopeaid.org');
  await user.type(screen.getByLabelText(/^Password/i, { selector: 'input' }), 'StrongPass!123');
  await user.click(screen.getByRole('button', { name: /^Sign in$/i }));
  await screen.findByText(/Welcome, Mira Patel/i);

  return { user, ...utils };
}

describe('MealRelay NGO Dashboard', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    tokenStore.clear();
    notificationsApi.unreadCount.mockResolvedValue({ unreadCount: 1 });
    notificationsApi.list.mockResolvedValue({
      content: [
        {
          id: 'notif-ngo-1',
          type: 'CLAIM_AUTO_APPROVED',
          title: 'Claim approved automatically',
          message: 'Ready for volunteer assignment.',
          isRead: false,
          createdAt: '2026-12-08T11:35:00Z',
        },
      ],
      page: 0,
      size: 6,
      totalElements: 1,
      totalPages: 1,
    });
    donationsApi.discover.mockResolvedValue({
      content: [DISCOVERABLE_DONATION],
      page: 0,
      size: 12,
      totalElements: 1,
      totalPages: 1,
    });
    donationsApi.getById.mockResolvedValue(DISCOVERABLE_DONATION);
    claimsApi.getMyClaims.mockResolvedValue({
      content: [SAMPLE_CLAIM, DELIVERED_CLAIM],
      page: 0,
      size: 10,
      totalElements: 2,
      totalPages: 1,
    });
  });

  it('blocks unverified NGO accounts from discovering or claiming surplus food', async () => {
    const { user } = await loginAsNgo({ verified: false });

    expect(await screen.findByText(/NGO verification status: PENDING/i)).toBeInTheDocument();
    expect(donationsApi.discover).not.toHaveBeenCalled();

    await user.click(screen.getAllByRole('link', { name: /Discover Food/i })[0]);
    expect(
      await screen.findByText(/Verification required before discovering or claiming food/i)
    ).toBeInTheDocument();
    expect(donationsApi.discover).not.toHaveBeenCalled();
  });

  it('supports verified NGO overview, discovery search/filtering, invalid quantity guard, HTTP 409 conflict refresh, and valid partial claim', async () => {
    const { user } = await loginAsNgo({ verified: true });

    expect(await screen.findByText(/Total Claims Placed/i)).toBeInTheDocument();
    expect(screen.getAllByText(/Vegetable Pulao Trays/i).length).toBeGreaterThan(0);

    await user.click(screen.getAllByRole('link', { name: /Discover Food/i })[0]);
    await screen.findByText(/15 TRAYS available/i);

    await user.type(screen.getByLabelText(/Search Food/i), 'Pulao');
    await user.type(screen.getByLabelText(/^City$/i), 'Pune');
    await user.click(screen.getByRole('button', { name: /^Apply$/i }));

    await waitFor(() => {
      expect(donationsApi.discover).toHaveBeenLastCalledWith(
        expect.objectContaining({ q: 'Pulao', city: 'Pune', page: 0 })
      );
    });

    await user.click(screen.getByRole('button', { name: /View Details & Claim/i }));
    await screen.findByText(/15 TRAYS currently available/i);

    // Prevent invalid client-side quantity (> availableQuantity)
    const qtyInput = screen.getByLabelText(/Quantity to claim/i);
    await user.clear(qtyInput);
    await user.type(qtyInput, '20');
    await user.click(screen.getByRole('button', { name: /Submit Claim Request/i }));
    expect(await screen.findByText(/Cannot exceed the 15 TRAYS currently available/i)).toBeInTheDocument();
    expect(claimsApi.create).not.toHaveBeenCalled();

    // Simulate HTTP 409 concurrent claim conflict and verify fresh availableQuantity reload
    claimsApi.create.mockRejectedValueOnce({
      status: 409,
      errorCode: 'INSUFFICIENT_QUANTITY',
      message: 'Only 8 units remain on this donation.',
    });
    donationsApi.getById.mockResolvedValueOnce({
      ...DISCOVERABLE_DONATION,
      availableQuantity: 8,
    });

    await user.clear(qtyInput);
    await user.type(qtyInput, '10');
    await user.click(screen.getByRole('button', { name: /Submit Claim Request/i }));

    expect(await screen.findByText(/Quantity Conflict \(HTTP 409\)/i)).toBeInTheDocument();
    expect(await screen.findByText(/8 TRAYS currently available/i)).toBeInTheDocument();

    // Submit valid partial claim with updated available stock
    claimsApi.create.mockResolvedValueOnce({
      ...SAMPLE_CLAIM,
      claimedQuantity: 5,
      remainingDonationQuantity: 3,
      status: 'CLAIMED',
    });
    donationsApi.getById.mockResolvedValueOnce({
      ...DISCOVERABLE_DONATION,
      availableQuantity: 3,
    });

    await user.clear(qtyInput);
    await user.type(qtyInput, '5');
    await user.type(screen.getByLabelText(/Pickup \/ Coordination Notes/i), 'Sending cold box');
    await user.click(screen.getByRole('button', { name: /Submit Claim Request/i }));

    await waitFor(() => {
      expect(claimsApi.create).toHaveBeenLastCalledWith('don-ngo-1', {
        organizationId: 'ngo-org-1',
        claimedQuantity: 5,
        notes: 'Sending cold box',
      });
    });
    expect(await screen.findByText(/Claim submitted successfully/i)).toBeInTheDocument();
  });

  it('tracks My Claims, cancels claims, inspects active deliveries, issues Delivery OTP, and verifies delivery', async () => {
    volunteersApi.getAvailable.mockResolvedValue([
      {
        volunteerUserId: 'vol-1',
        fullName: 'Rohan Kulkarni',
        phone: '+91-9876543210',
        city: 'Pune',
        pincode: '411001',
        vehicleType: 'VAN',
        maxCapacityKg: 50,
        availabilityStatus: 'AVAILABLE',
        completedDeliveriesCount: 12,
      },
    ]);
    volunteersApi.assignToClaim.mockResolvedValue({
      id: 'assign-1',
      claimId: 'claim-ngo-1',
      volunteerUserId: 'vol-1',
      status: 'PENDING_ACCEPTANCE',
    });
    claimsApi.cancel.mockResolvedValue({
      ...SAMPLE_CLAIM,
      status: 'CANCELLED',
      cancellationReason: 'Vehicle unavailable',
    });

    deliveriesApi.getById.mockResolvedValue({
      id: 'del-ngo-2',
      claimId: 'claim-ngo-2',
      status: 'DELIVERED',
      foodName: 'Fresh Bread Loaves',
      claimedQuantity: 5,
      quantityUnit: 'LOAVES',
      providerOrgName: 'Grand Spice Kitchen',
      pickupAddress: '14 MG Road',
      ngoOrgName: 'Hope Aid Foundation',
      dropoffAddress: '42 Station Road',
      pickedUpAt: '2026-12-08T12:00:00Z',
      deliveredAt: '2026-12-08T12:40:00Z',
      deliveryOtpAttempts: 0,
    });
    deliveriesApi.issueDeliveryOtp.mockResolvedValue({
      deliveryId: 'del-ngo-2',
      otpType: 'DELIVERY',
      otp: '654321',
      expiresAt: '2026-12-08T13:15:00Z',
      maxAttempts: 5,
    });
    deliveriesApi.verifyDelivery.mockResolvedValue({
      id: 'del-ngo-2',
      status: 'VERIFIED',
    });

    const { user } = await loginAsNgo({ verified: true });

    // Navigate to My Claims
    await user.click(screen.getByRole('link', { name: /My Claims/i }));
    await screen.findByText(/Vegetable Pulao Trays/i);

    // Filter by status
    await user.selectOptions(screen.getByLabelText(/Claim Status/i), 'CLAIMED');
    await waitFor(() => {
      expect(claimsApi.getMyClaims).toHaveBeenLastCalledWith(
        expect.objectContaining({ status: 'CLAIMED', page: 0 })
      );
    });

    // Assign Volunteer flow
    await user.click(screen.getAllByRole('button', { name: /Assign Volunteer/i })[0]);
    await screen.findByText(/Rohan Kulkarni/i);
    await user.click(screen.getAllByRole('button', { name: /Assign Volunteer/i }).at(-1));
    await waitFor(() => {
      expect(volunteersApi.assignToClaim).toHaveBeenCalledWith('claim-ngo-1', 'vol-1');
    });

    // Cancel Claim flow
    await user.click(screen.getAllByRole('button', { name: /Cancel Claim/i })[0]);
    await user.type(screen.getByLabelText(/Cancellation Reason/i), 'Vehicle unavailable');
    await user.click(screen.getByRole('button', { name: /Confirm Cancellation/i }));
    await waitFor(() => {
      expect(claimsApi.cancel).toHaveBeenCalledWith('claim-ngo-1', 'Vehicle unavailable');
    });

    // Navigate to Active Deliveries
    await user.click(screen.getAllByRole('link', { name: /Active Deliveries/i })[0]);
    await screen.findByText(/Fresh Bread Loaves/i);

    // Inspect delivery
    const inspectBtns = screen.getAllByRole('button', { name: /^Inspect$/i });
    await user.click(inspectBtns[1]);
    await screen.findByText(/Delivery Timeline & Details/i);
    expect(screen.getByText(/42 Station Road/i)).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /^Done$|^Close$/i }));

    // Issue Delivery OTP
    await user.click(screen.getByRole('button', { name: /Issue Delivery OTP/i }));
    expect(await screen.findByText('654321')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /^Done$/i }));

    // Verify Delivery completion with 6-digit OTP
    await user.click(screen.getByRole('button', { name: /Verify Delivery/i }));
    await user.type(screen.getByLabelText(/6-Digit Delivery OTP/i), '654321');
    await user.type(screen.getByLabelText(/Receiving Notes/i), 'Received in good condition');
    await user.click(screen.getByRole('button', { name: /Complete Verification/i }));

    await waitFor(() => {
      expect(deliveriesApi.verifyDelivery).toHaveBeenCalledWith('del-ngo-2', {
        deliveryOtp: '654321',
        notes: 'Received in good condition',
      });
    });
    expect(await screen.findByText(/Verified delivery completion for "Fresh Bread Loaves"/i)).toBeInTheDocument();
  });
});
