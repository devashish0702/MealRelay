import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { AppRoutes } from '../App';
import { authApi } from '../api/authApi';
import { deliveriesApi } from '../api/deliveriesApi';
import { notificationsApi } from '../api/notificationsApi';
import { tokenStore } from '../api/tokenStore';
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

vi.mock('../api/volunteersApi', () => ({
  volunteersApi: {
    getMyProfile: vi.fn(),
    updateMyProfile: vi.fn(),
    updateAvailability: vi.fn(),
    getOpenTasks: vi.fn(),
    acceptTask: vi.fn(),
    rejectAssignment: vi.fn(),
    releaseAssignment: vi.fn(),
    getActiveAssignments: vi.fn(),
    getCompletedAssignments: vi.fn(),
    getAllAssignments: vi.fn(),
  },
}));

vi.mock('../api/deliveriesApi', () => ({
  deliveriesApi: {
    getMyDeliveries: vi.fn(),
    getById: vi.fn(),
    verifyPickup: vi.fn(),
    markInTransit: vi.fn(),
    markDelivered: vi.fn(),
    failDelivery: vi.fn(),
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

const VERIFIED_PROFILE = {
  id: 'vp-1',
  userId: 'user-vol-1',
  fullName: 'Rohan Kulkarni',
  email: 'rohan@mealrelay.org',
  phone: '+91-9876543210',
  city: 'Pune',
  pincode: '411001',
  latitude: 18.5204,
  longitude: 73.8567,
  vehicleType: 'TWO_WHEELER',
  maxCapacityKg: 25,
  availabilityStatus: 'AVAILABLE',
  verificationStatus: 'VERIFIED',
  completedDeliveriesCount: 7,
  verifiedAt: '2026-12-01T10:00:00Z',
};

const PENDING_PROFILE = {
  ...VERIFIED_PROFILE,
  availabilityStatus: 'OFFLINE',
  verificationStatus: 'PENDING',
  verifiedAt: null,
};

const OPEN_TASK = {
  claimId: 'claim-open-1',
  deliveryId: 'del-open-1',
  deliveryStatus: 'PENDING_ASSIGNMENT',
  foodName: 'Vegetable Biryani Packs',
  claimedQuantity: 12,
  quantityUnit: 'BOXES',
  providerOrgName: 'Grand Spice Kitchen',
  pickupAddress: '14 MG Road',
  city: 'Pune',
  state: 'Maharashtra',
  ngoOrgName: 'Hope Aid Foundation',
  dropoffAddress: '42 Station Road',
  pickupDeadline: '2099-12-08T19:00:00Z',
  expiryAt: '2099-12-08T22:00:00Z',
};

const ASSIGNED_TASK = {
  assignmentId: 'assign-1',
  claimId: 'claim-assigned-1',
  deliveryId: 'del-assigned-1',
  volunteerUserId: 'user-vol-1',
  assignmentMode: 'NGO_ASSIGNED',
  status: 'ASSIGNED',
  deliveryStatus: 'ASSIGNED',
  foodName: 'Millet Khichdi Trays',
  claimedQuantity: 8,
  quantityUnit: 'TRAYS',
  providerOrgName: 'Sunrise Canteen',
  pickupAddress: '90 FC Road',
  ngoOrgName: 'Hope Aid Foundation',
  dropoffAddress: '42 Station Road',
  pickupDeadline: '2099-12-08T18:30:00Z',
  expiryAt: '2099-12-08T21:30:00Z',
  assignedAt: '2026-12-08T11:00:00Z',
};

const ACCEPTED_PICKUP_TASK = {
  ...ASSIGNED_TASK,
  assignmentId: 'assign-2',
  claimId: 'claim-accepted-1',
  deliveryId: 'del-accepted-1',
  assignmentMode: 'SELF_ACCEPTED',
  status: 'ACCEPTED',
  deliveryStatus: 'ASSIGNED',
  foodName: 'Fresh Roti Bundles',
};

async function loginAsVolunteer({ verified = true } = {}) {
  tokenStore.clear();
  authApi.login.mockResolvedValue({
    accessToken: 'vol-access-token',
    refreshToken: 'vol-refresh-token',
    expiresIn: 900,
  });
  authApi.me.mockResolvedValue({
    userId: 'user-vol-1',
    email: 'rohan@mealrelay.org',
    fullName: 'Rohan Kulkarni',
    role: 'VOLUNTEER',
    accountStatus: 'ACTIVE',
    verificationStatus: verified ? 'VERIFIED' : 'PENDING',
  });
  volunteersApi.getMyProfile.mockResolvedValue(verified ? VERIFIED_PROFILE : PENDING_PROFILE);

  const utils = render(
    <AuthProvider>
      <MemoryRouter initialEntries={['/login']}>
        <AppRoutes />
      </MemoryRouter>
    </AuthProvider>
  );

  const user = userEvent.setup();
  await user.type(screen.getByLabelText(/Email address/i), 'rohan@mealrelay.org');
  await user.type(screen.getByLabelText(/^Password/i, { selector: 'input' }), 'StrongPass!123');
  await user.click(screen.getByRole('button', { name: /^Sign in$/i }));
  await screen.findByText(/Welcome, Rohan Kulkarni/i);

  return { user, ...utils };
}

describe('MealRelay Volunteer Dashboard', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    tokenStore.clear();
    notificationsApi.unreadCount.mockResolvedValue({ unreadCount: 1 });
    notificationsApi.list.mockResolvedValue({
      content: [
        {
          id: 'notif-vol-1',
          type: 'VOLUNTEER_ASSIGNED',
          title: 'New Delivery Assigned',
          message: 'Please accept or reject Millet Khichdi Trays.',
          isRead: false,
          createdAt: '2026-12-08T11:05:00Z',
        },
      ],
      page: 0,
      size: 6,
      totalElements: 1,
      totalPages: 1,
    });
    volunteersApi.getActiveAssignments.mockResolvedValue({
      content: [ASSIGNED_TASK],
      page: 0,
      size: 12,
      totalElements: 1,
      totalPages: 1,
    });
    volunteersApi.getCompletedAssignments.mockResolvedValue({
      content: [],
      page: 0,
      size: 10,
      totalElements: 7,
      totalPages: 1,
    });
    volunteersApi.getOpenTasks.mockResolvedValue({
      content: [OPEN_TASK],
      page: 0,
      size: 12,
      totalElements: 1,
      totalPages: 1,
    });
    deliveriesApi.getMyDeliveries.mockResolvedValue({
      content: [
        {
          id: 'del-hist-1',
          claimId: 'claim-hist-1',
          status: 'VERIFIED',
          foodName: 'Paneer Sabzi Packs',
          claimedQuantity: 10,
          quantityUnit: 'BOXES',
          providerOrgName: 'Grand Spice Kitchen',
          pickupAddress: '14 MG Road',
          ngoOrgName: 'Hope Aid Foundation',
          dropoffAddress: '42 Station Road',
          pickedUpAt: '2026-12-07T12:00:00Z',
          deliveredAt: '2026-12-07T12:30:00Z',
          verifiedAt: '2026-12-07T12:35:00Z',
        },
      ],
      page: 0,
      size: 12,
      totalElements: 1,
      totalPages: 1,
    });
  });

  it('blocks unverified volunteer from open tasks and blocks non-volunteer access to volunteer routes', async () => {
    const { user, unmount } = await loginAsVolunteer({ verified: false });

    expect(await screen.findByText(/Volunteer verification status: PENDING/i)).toBeInTheDocument();
    expect(volunteersApi.getOpenTasks).not.toHaveBeenCalled();

    await user.click(screen.getByRole('link', { name: /Open Tasks/i }));
    expect(
      await screen.findByText(/Verification required before viewing open tasks/i)
    ).toBeInTheDocument();
    expect(volunteersApi.getOpenTasks).not.toHaveBeenCalled();

    // Clean unmount of volunteer render before verifying non-volunteer route protection
    unmount();
    tokenStore.clear();
    authApi.me.mockResolvedValue({
      userId: 'user-ngo-2',
      email: 'ngo@test.org',
      fullName: 'NGO User',
      role: 'NGO',
      accountStatus: 'ACTIVE',
      verificationStatus: 'VERIFIED',
    });
    tokenStore.setTokens('ngo-tok', 'ngo-rt');
    render(
      <AuthProvider>
        <MemoryRouter initialEntries={['/tasks']}>
          <AppRoutes />
        </MemoryRouter>
      </AuthProvider>
    );
    await waitFor(() => {
      expect(screen.queryByText(/Available Assignments/i)).not.toBeInTheDocument();
    });
  });

  it('supports verified overview, city-filtered open tasks, self-accepting a task, and updating profile/availability', async () => {
    volunteersApi.acceptTask.mockResolvedValue(ACCEPTED_PICKUP_TASK);
    volunteersApi.updateAvailability.mockResolvedValue({
      ...VERIFIED_PROFILE,
      availabilityStatus: 'OFFLINE',
    });
    volunteersApi.updateMyProfile.mockResolvedValue({
      ...VERIFIED_PROFILE,
      city: 'Mumbai',
      pincode: '400001',
      vehicleType: 'VAN',
      maxCapacityKg: 80,
    });

    const { user } = await loginAsVolunteer({ verified: true });

    expect(await screen.findByText(/Completed Deliveries/i)).toBeInTheDocument();
    expect(screen.getAllByText(/Millet Khichdi Trays/i).length).toBeGreaterThan(0);

    // Go to Open Tasks, filter by city, and self-accept
    await user.click(screen.getAllByRole('link', { name: /Open Tasks/i })[0]);
    await screen.findByText(/Vegetable Biryani Packs/i);

    await user.type(screen.getByLabelText(/Filter by Pickup City/i), 'Pune');
    await user.click(screen.getByRole('button', { name: /^Filter$/i }));

    await waitFor(() => {
      expect(volunteersApi.getOpenTasks).toHaveBeenLastCalledWith({
        city: 'Pune',
        page: 0,
        size: 12,
      });
    });

    volunteersApi.getActiveAssignments.mockResolvedValueOnce({
      content: [ACCEPTED_PICKUP_TASK],
      page: 0,
      size: 12,
      totalElements: 1,
      totalPages: 1,
    });
    await user.click(screen.getByRole('button', { name: /Accept Task/i }));
    await waitFor(() => {
      expect(volunteersApi.acceptTask).toHaveBeenCalledWith('claim-open-1');
    });
    await screen.findByText(/Fresh Roti Bundles/i);

    // Navigate to Profile & update vehicle/city + toggle availability
    await user.click(screen.getByRole('link', { name: /^Profile$/i }));
    await screen.findByText(/Service Area & Vehicle Details/i);

    const cityField = screen.getByLabelText(/Service City/i);
    await user.clear(cityField);
    await user.type(cityField, 'Mumbai');
    const pinField = screen.getByLabelText(/Postal \/ Pincode/i);
    await user.clear(pinField);
    await user.type(pinField, '400001');
    await user.selectOptions(screen.getByLabelText(/Vehicle Type/i), 'VAN');
    const capField = screen.getByLabelText(/Max Carry Capacity/i);
    await user.clear(capField);
    await user.type(capField, '80');

    await user.click(screen.getByRole('button', { name: /Save Profile/i }));
    await waitFor(() => {
      expect(volunteersApi.updateMyProfile).toHaveBeenCalledWith(
        expect.objectContaining({
          city: 'Mumbai',
          pincode: '400001',
          vehicleType: 'VAN',
          maxCapacityKg: '80',
        })
      );
    });
    expect(await screen.findByText(/Volunteer location and vehicle profile saved/i)).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Switch to OFFLINE/i }));
    await waitFor(() => {
      expect(volunteersApi.updateAvailability).toHaveBeenCalledWith('OFFLINE');
    });
  });

  it('inspects pickup/OTP details, accepts/rejects assignments, and handles expired/invalid/valid Pickup OTP without logging secrets', async () => {
    const consoleLogSpy = vi.spyOn(console, 'log').mockImplementation(() => {});
    const consoleErrorSpy = vi.spyOn(console, 'error').mockImplementation(() => {});

    volunteersApi.getActiveAssignments
      .mockResolvedValueOnce({
        content: [ASSIGNED_TASK],
        page: 0,
        size: 12,
        totalElements: 1,
        totalPages: 1,
      })
      .mockResolvedValueOnce({
        content: [ASSIGNED_TASK, ACCEPTED_PICKUP_TASK],
        page: 0,
        size: 12,
        totalElements: 2,
        totalPages: 1,
      })
      .mockResolvedValueOnce({
        content: [ACCEPTED_PICKUP_TASK],
        page: 0,
        size: 12,
        totalElements: 1,
        totalPages: 1,
      })
      .mockResolvedValue({
        content: [{ ...ACCEPTED_PICKUP_TASK, status: 'IN_PROGRESS', deliveryStatus: 'PICKED_UP' }],
        page: 0,
        size: 12,
        totalElements: 1,
        totalPages: 1,
      });

    deliveriesApi.getById.mockResolvedValue({
      id: 'del-assigned-1',
      claimId: 'claim-assigned-1',
      status: 'ASSIGNED',
      foodName: 'Millet Khichdi Trays',
      claimedQuantity: 8,
      quantityUnit: 'TRAYS',
      providerOrgName: 'Sunrise Canteen',
      pickupAddress: '90 FC Road',
      ngoOrgName: 'Hope Aid Foundation',
      dropoffAddress: '42 Station Road',
      pickupOtpIssued: true,
      pickupOtpAttempts: 1,
      deliveryOtpIssued: false,
      deliveryOtpAttempts: 0,
    });
    volunteersApi.rejectAssignment.mockResolvedValue({
      ...ASSIGNED_TASK,
      status: 'RELEASED',
    });

    const { user } = await loginAsVolunteer({ verified: true });

    await user.click(screen.getAllByRole('link', { name: /My Deliveries/i })[0]);
    await screen.findByText(/Millet Khichdi Trays/i);

    // Inspect pickup & OTP status modal
    await user.click(screen.getAllByRole('button', { name: /Pickup & OTP Details/i })[0]);
    await screen.findByText(/Issued by Provider/i);
    expect(screen.getByText(/Attempts: 1 \/ 5/i)).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /^Close$/i }));

    // Reject assigned task with reason
    await user.click(screen.getAllByRole('button', { name: /^Reject$/i })[0]);
    await user.type(screen.getByLabelText(/^Reason/i), 'Vehicle flat tire');
    await user.click(screen.getByRole('button', { name: /Confirm Reject/i }));
    await waitFor(() => {
      expect(volunteersApi.rejectAssignment).toHaveBeenCalledWith('assign-1', 'Vehicle flat tire');
    });

    await screen.findByText(/Fresh Roti Bundles/i);

    // Pickup OTP validation + expired + invalid + valid verification
    await user.click(screen.getByRole('button', { name: /Verify Pickup OTP/i }));

    await user.type(screen.getByLabelText(/6-Digit Provider Pickup OTP/i), '123');
    await user.click(screen.getByRole('button', { name: /Verify Pickup$/i }));
    expect(await screen.findByText(/Pickup OTP must be a 6-digit numeric code/i)).toBeInTheDocument();
    expect(deliveriesApi.verifyPickup).not.toHaveBeenCalled();

    deliveriesApi.verifyPickup.mockRejectedValueOnce({
      status: 409,
      errorCode: 'OTP_EXPIRED',
      message: 'Pickup OTP has expired; ask the Provider to generate a new OTP',
    });
    const otpInput = screen.getByLabelText(/6-Digit Provider Pickup OTP/i);
    await user.clear(otpInput);
    await user.type(otpInput, '111222');
    await user.click(screen.getByRole('button', { name: /Verify Pickup$/i }));
    expect(await screen.findByText(/Pickup OTP has expired/i)).toBeInTheDocument();

    deliveriesApi.verifyPickup.mockRejectedValueOnce({
      status: 400,
      errorCode: 'INVALID_OTP',
      message: 'Invalid pickup OTP (4 attempts remaining)',
    });
    await user.clear(otpInput);
    await user.type(otpInput, '999888');
    await user.click(screen.getByRole('button', { name: /Verify Pickup$/i }));
    expect(await screen.findByText(/Invalid pickup OTP \(4 attempts remaining\)/i)).toBeInTheDocument();

    deliveriesApi.verifyPickup.mockResolvedValueOnce({
      id: 'del-accepted-1',
      status: 'PICKED_UP',
    });
    await user.clear(otpInput);
    await user.type(otpInput, '482910');
    await user.type(screen.getByLabelText(/Pickup Condition Notes/i), 'Hot sealed boxes');
    await user.click(screen.getByRole('button', { name: /Verify Pickup$/i }));

    await waitFor(() => {
      expect(deliveriesApi.verifyPickup).toHaveBeenLastCalledWith('del-accepted-1', {
        pickupOtp: '482910',
        pickupNotes: 'Hot sealed boxes',
      });
    });

    expect(
      consoleLogSpy.mock.calls.flat().join(' ') + consoleErrorSpy.mock.calls.flat().join(' ')
    ).not.toContain('482910');

    consoleLogSpy.mockRestore();
    consoleErrorSpy.mockRestore();
  });

  it('transitions PICKED_UP to IN_TRANSIT and DELIVERED, displays NGO Delivery OTP status, and filters Delivery History', async () => {
    volunteersApi.getActiveAssignments
      .mockResolvedValueOnce({
        content: [{ ...ACCEPTED_PICKUP_TASK, status: 'IN_PROGRESS', deliveryStatus: 'PICKED_UP' }],
        page: 0,
        size: 12,
        totalElements: 1,
        totalPages: 1,
      })
      .mockResolvedValueOnce({
        content: [{ ...ACCEPTED_PICKUP_TASK, status: 'IN_PROGRESS', deliveryStatus: 'PICKED_UP' }],
        page: 0,
        size: 12,
        totalElements: 1,
        totalPages: 1,
      })
      .mockResolvedValueOnce({
        content: [{ ...ACCEPTED_PICKUP_TASK, status: 'IN_PROGRESS', deliveryStatus: 'IN_TRANSIT' }],
        page: 0,
        size: 12,
        totalElements: 1,
        totalPages: 1,
      })
      .mockResolvedValue({
        content: [{ ...ACCEPTED_PICKUP_TASK, status: 'IN_PROGRESS', deliveryStatus: 'DELIVERED' }],
        page: 0,
        size: 12,
        totalElements: 1,
        totalPages: 1,
      });

    const { user } = await loginAsVolunteer({ verified: true });

    await user.click(screen.getAllByRole('link', { name: /My Deliveries/i })[0]);

    deliveriesApi.markInTransit.mockResolvedValueOnce({ id: 'del-accepted-1', status: 'IN_TRANSIT' });
    await user.click(await screen.findByRole('button', { name: /Mark In Transit/i }));
    await waitFor(() => {
      expect(deliveriesApi.markInTransit).toHaveBeenCalledWith('del-accepted-1');
    });

    deliveriesApi.markDelivered.mockResolvedValueOnce({ id: 'del-accepted-1', status: 'DELIVERED' });
    await user.click(await screen.findByRole('button', { name: /Mark Delivered/i }));
    await user.type(screen.getByLabelText(/Arrival \/ Handoff Notes/i), 'Reached NGO main gate');
    await user.click(screen.getByRole('button', { name: /Confirm Arrival/i }));
    await waitFor(() => {
      expect(deliveriesApi.markDelivered).toHaveBeenCalledWith('del-accepted-1', {
        deliveryNotes: 'Reached NGO main gate',
      });
    });

    expect(
      await screen.findByText(/Arrived at NGO — Delivery OTP Verification Step/i)
    ).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Delivery History/i }));
    await screen.findByText(/Paneer Sabzi Packs/i);
    await user.selectOptions(screen.getByLabelText(/Filter Delivery Status/i), 'VERIFIED');
    await waitFor(() => {
      expect(deliveriesApi.getMyDeliveries).toHaveBeenLastCalledWith({
        status: 'VERIFIED',
        page: 0,
        size: 12,
      });
    });
  });
});
