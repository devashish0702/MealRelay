import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { AppRoutes } from '../App';
import { adminApi } from '../api/adminApi';
import { authApi } from '../api/authApi';
import { notificationsApi } from '../api/notificationsApi';
import { tokenStore } from '../api/tokenStore';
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

vi.mock('../api/adminApi', () => ({
  adminApi: {
    getPlatformStats: vi.fn(),
    getPendingVerifications: vi.fn(),
    approveVerification: vi.fn(),
    rejectVerification: vi.fn(),
    getUsers: vi.fn(),
    updateUserStatus: vi.fn(),
    getOrganizations: vi.fn(),
    getDonations: vi.fn(),
    getClaims: vi.fn(),
    getAuditLogs: vi.fn(),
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

const PLATFORM_STATS = {
  totalUsers: 42,
  activeUsers: 40,
  suspendedUsers: 2,
  providerUsers: 12,
  ngoUsers: 15,
  volunteerUsers: 14,
  totalOrganizations: 20,
  pendingOrganizations: 2,
  verifiedOrganizations: 17,
  rejectedOrganizations: 1,
  verifiedVolunteers: 11,
  availableVolunteers: 6,
  totalDonations: 80,
  activeDonations: 18,
  completedDonations: 55,
  expiredDonations: 5,
  cancelledDonations: 2,
  totalUnitsDonated: 1200,
  totalUnitsRescued: 960,
  completionRatePercent: 80,
  expiryRatePercent: 6.25,
  totalClaims: 74,
  verifiedClaims: 60,
  totalDeliveries: 68,
  verifiedDeliveries: 60,
  failedDeliveries: 1,
};

const PENDING_ORG = {
  id: 'org-pend-1',
  name: 'Harvest Bistro Kitchen',
  organizationType: 'PROVIDER',
  providerSubtype: 'RESTAURANT',
  registrationOrPermitNumber: 'FSSAI-9910',
  address: '12Park Street',
  city: 'Pune',
  pincode: '411001',
  operatingHours: '09:00 - 23:00',
  verificationStatus: 'PENDING',
  createdAt: '2026-12-08T08:00:00Z',
};

const PENDING_VOLUNTEER = {
  id: 'vol-pend-1',
  userId: 'user-vol-pend',
  fullName: 'Kabir Sharma',
  email: 'kabir@volunteer.org',
  phone: '+91-9988776655',
  city: 'Pune',
  pincode: '411005',
  vehicleType: 'CAR',
  maxCapacityKg: 60,
  verificationStatus: 'PENDING',
  availabilityStatus: 'OFFLINE',
  createdAt: '2026-12-08T09:00:00Z',
};

const SAMPLE_USERS = [
  {
    id: 'admin-self-1',
    email: 'admin@mealrelay.org',
    fullName: 'Priya Nair',
    phone: '+91-9000000001',
    role: 'ADMIN',
    accountStatus: 'ACTIVE',
    createdAt: '2026-12-01T10:00:00Z',
  },
  {
    id: 'user-prov-99',
    email: 'kitchen@harvest.org',
    fullName: 'Vikram Joshi',
    phone: '+91-9000000002',
    role: 'PROVIDER',
    accountStatus: 'ACTIVE',
    createdAt: '2026-12-02T10:00:00Z',
  },
];

async function loginAsAdmin() {
  tokenStore.clear();
  authApi.login.mockResolvedValue({
    accessToken: 'admin-access-token',
    refreshToken: 'admin-refresh-token',
    expiresIn: 900,
  });
  authApi.me.mockResolvedValue({
    userId: 'admin-self-1',
    email: 'admin@mealrelay.org',
    fullName: 'Priya Nair',
    role: 'ADMIN',
    accountStatus: 'ACTIVE',
    verificationStatus: 'VERIFIED',
  });

  const utils = render(
    <AuthProvider>
      <MemoryRouter initialEntries={['/login']}>
        <AppRoutes />
      </MemoryRouter>
    </AuthProvider>
  );

  const user = userEvent.setup();
  await user.type(screen.getByLabelText(/Email address/i), 'admin@mealrelay.org');
  await user.type(screen.getByLabelText(/^Password/i, { selector: 'input' }), 'AdminPass!123');
  await user.click(screen.getByRole('button', { name: /^Sign in$/i }));
  await screen.findByText(/Welcome, Priya Nair/i);

  return { user, ...utils };
}

describe('MealRelay Admin Dashboard', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    tokenStore.clear();
    notificationsApi.unreadCount.mockResolvedValue({ unreadCount: 1 });
    notificationsApi.list.mockResolvedValue({
      content: [
        {
          id: 'notif-adm-1',
          type: 'OTP_LOCKED',
          title: 'Pickup OTP Locked',
          message: 'Maximum OTP attempts exceeded.',
          isRead: false,
          createdAt: '2026-12-08T10:00:00Z',
        },
      ],
      page: 0,
      size: 6,
      totalElements: 1,
      totalPages: 1,
    });
    adminApi.getPlatformStats.mockResolvedValue(PLATFORM_STATS);
    adminApi.getPendingVerifications.mockImplementation(async ({ targetType }) => ({
      content: targetType === 'VOLUNTEER' ? [PENDING_VOLUNTEER] : [PENDING_ORG],
      page: 0,
      size: 12,
      totalElements: 1,
      totalPages: 1,
    }));
    adminApi.getUsers.mockResolvedValue({
      content: SAMPLE_USERS,
      page: 0,
      size: 12,
      totalElements: 2,
      totalPages: 1,
    });
    adminApi.getOrganizations.mockResolvedValue({
      content: [PENDING_ORG],
      page: 0,
      size: 12,
      totalElements: 1,
      totalPages: 1,
    });
    adminApi.getDonations.mockResolvedValue({
      content: [
        {
          id: 'don-adm-1',
          foodName: 'Surplus Rice Bowls',
          providerOrgName: 'Harvest Bistro Kitchen',
          foodCategory: 'COOKED_MEAL',
          availableQuantity: 20,
          totalQuantity: 50,
          quantityUnit: 'SERVINGS',
          city: 'Pune',
          state: 'Maharashtra',
          status: 'PARTIALLY_CLAIMED',
          expiryAt: '2099-12-08T22:00:00Z',
          createdAt: '2026-12-08T09:30:00Z',
        },
      ],
      page: 0,
      size: 12,
      totalElements: 1,
      totalPages: 1,
    });
    adminApi.getClaims.mockResolvedValue({
      content: [
        {
          id: 'claim-adm-1',
          foodName: 'Surplus Rice Bowls',
          providerOrgName: 'Harvest Bistro Kitchen',
          ngoOrgName: 'Hope Aid Foundation',
          claimedQuantity: 30,
          status: 'VOLUNTEER_ASSIGNED',
          deliveryStatus: 'ASSIGNED',
          claimedAt: '2026-12-08T10:15:00Z',
        },
      ],
      page: 0,
      size: 12,
      totalElements: 1,
      totalPages: 1,
    });
    adminApi.getAuditLogs.mockResolvedValue({
      content: [
        {
          id: 'log-1',
          entityType: 'ORGANIZATION',
          previousStatus: 'PENDING',
          newStatus: 'VERIFIED',
          actorName: 'Priya Nair',
          remarks: 'Permit verified',
          createdAt: '2026-12-08T10:30:00Z',
        },
      ],
      page: 0,
      size: 15,
      totalElements: 1,
      totalPages: 1,
    });
  });

  it('enforces ADMIN-only authorization on all admin governance routes', async () => {
    const protectedAdminPaths = [
      '/admin/verifications',
      '/admin/users',
      '/admin/organizations',
      '/admin/monitoring',
      '/admin/reports',
    ];
    for (const [idx, role] of ['PROVIDER', 'NGO', 'VOLUNTEER'].entries()) {
      tokenStore.clear();
      tokenStore.setTokens(`${role}-tok`, `${role}-rt`);
      authApi.me.mockResolvedValue({
        userId: `user-${role}`,
        email: `${role.toLowerCase()}@mealrelay.org`,
        fullName: `${role} User`,
        role,
        accountStatus: 'ACTIVE',
        verificationStatus: 'VERIFIED',
      });

      const targetPath = protectedAdminPaths[idx];
      const { unmount } = render(
        <AuthProvider>
          <MemoryRouter initialEntries={[targetPath]}>
            <AppRoutes />
          </MemoryRouter>
        </AuthProvider>
      );

      await waitFor(() => {
        expect(screen.queryByText(/Verification Queue/i)).not.toBeInTheDocument();
        expect(screen.queryByText(/User Management/i)).not.toBeInTheDocument();
        expect(screen.queryByText(/Organization Management/i)).not.toBeInTheDocument();
      });
      expect(adminApi.getPendingVerifications).not.toHaveBeenCalled();
      expect(adminApi.getUsers).not.toHaveBeenCalled();
      expect(adminApi.getOrganizations).not.toHaveBeenCalled();
      expect(adminApi.getPlatformStats).not.toHaveBeenCalled();
      unmount();
    }
  });

  it('displays live Admin overview KPIs and approves/rejects pending verifications with confirmation', async () => {
    adminApi.approveVerification.mockResolvedValue({
      targetType: 'ORGANIZATION',
      targetId: 'org-pend-1',
      verificationStatus: 'VERIFIED',
      reviewedAt: '2026-12-08T12:00:00Z',
    });
    adminApi.rejectVerification.mockResolvedValue({
      targetType: 'VOLUNTEER',
      targetId: 'vol-pend-1',
      verificationStatus: 'REJECTED',
      reviewedAt: '2026-12-08T12:05:00Z',
    });

    const { user } = await loginAsAdmin();

    expect(await screen.findByText(/Total Platform Users/i)).toBeInTheDocument();
    expect(screen.getByText('42')).toBeInTheDocument();
    expect(screen.getByText(/17 Verified Orgs/i)).toBeInTheDocument();

    // Navigate to Verification Queue
    await user.click(screen.getAllByRole('link', { name: /Review All/i })[0]);
    await screen.findByText(/Harvest Bistro Kitchen/i);

    // Approve requires confirmation modal before calling backend
    await user.click(screen.getByRole('button', { name: /^Approve$/i }));
    expect(adminApi.approveVerification).not.toHaveBeenCalled();
    expect(await screen.findByText(/Confirm Organization Verification/i)).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /Confirm Approval/i }));

    await waitFor(() => {
      expect(adminApi.approveVerification).toHaveBeenCalledWith('ORGANIZATION', 'org-pend-1');
    });
    expect(await screen.findByText(/Harvest Bistro Kitchen verification updated to VERIFIED/i)).toBeInTheDocument();

    // Switch to Volunteers queue & Reject with validation + confirmation
    await user.click(screen.getByRole('button', { name: /^Volunteers$/i }));
    await screen.findByText(/Kabir Sharma/i);

    await user.click(screen.getByRole('button', { name: /^Reject$/i }));
    await user.click(screen.getByRole('button', { name: /Confirm Rejection/i }));
    expect(await screen.findByText(/Rejection reason is required/i)).toBeInTheDocument();
    expect(adminApi.rejectVerification).not.toHaveBeenCalled();

    await user.type(screen.getByLabelText(/Rejection Reason/i), 'Missing ID document');
    await user.click(screen.getByRole('button', { name: /Confirm Rejection/i }));
    await waitFor(() => {
      expect(adminApi.rejectVerification).toHaveBeenCalledWith(
        'VOLUNTEER',
        'vol-pend-1',
        'Missing ID document'
      );
    });
  });

  it('governs users with suspend/reactivate confirmation, pagination, and filters/approves in organizations directory', async () => {
    adminApi.getUsers.mockResolvedValue({
      content: SAMPLE_USERS,
      page: 0,
      size: 12,
      totalElements: 24,
      totalPages: 2,
    });
    adminApi.updateUserStatus.mockResolvedValue({
      ...SAMPLE_USERS[1],
      accountStatus: 'SUSPENDED',
    });
    adminApi.approveVerification.mockResolvedValue({
      targetType: 'ORGANIZATION',
      targetId: 'org-pend-1',
      verificationStatus: 'VERIFIED',
      reviewedAt: '2026-12-08T12:15:00Z',
    });

    const { user } = await loginAsAdmin();

    // Navigate to User Management
    await user.click(screen.getByRole('link', { name: /^Users$/i }));
    await screen.findByText(/Vikram Joshi/i);
    expect(screen.getByText(/Current admin session/i)).toBeInTheDocument();

    // Verify bounded Pagination requests next page
    await user.click(screen.getByRole('button', { name: /^Next$/i }));
    await waitFor(() => {
      expect(adminApi.getUsers).toHaveBeenLastCalledWith(
        expect.objectContaining({ page: 1, size: 12 })
      );
    });

    // Filter users
    await user.selectOptions(screen.getByLabelText(/^Role$/i), 'PROVIDER');
    await user.type(screen.getByLabelText(/Search Name or Email/i), 'Vikram');
    await user.click(screen.getByRole('button', { name: /^Apply$/i }));
    await waitFor(() => {
      expect(adminApi.getUsers).toHaveBeenLastCalledWith(
        expect.objectContaining({ role: 'PROVIDER', search: 'Vikram', page: 0 })
      );
    });

    // Suspend user requires confirmation + audit reason
    await user.click(screen.getByRole('button', { name: /^Suspend$/i }));
    expect(adminApi.updateUserStatus).not.toHaveBeenCalled();
    await user.click(screen.getByRole('button', { name: /Confirm Suspend/i }));
    expect(await screen.findByText(/Audit reason is required/i)).toBeInTheDocument();

    await user.type(screen.getByLabelText(/Audit Reason/i), 'Repeated hygiene complaints');
    await user.click(screen.getByRole('button', { name: /Confirm Suspend/i }));
    await waitFor(() => {
      expect(adminApi.updateUserStatus).toHaveBeenCalledWith('user-prov-99', {
        accountStatus: 'SUSPENDED',
        reason: 'Repeated hygiene complaints',
      });
    });

    // Navigate to Organizations, filter & approve with confirmation
    await user.click(screen.getAllByRole('link', { name: /^Organizations$/i })[0]);
    await screen.findByText(/Organization Management/i);
    await user.selectOptions(screen.getByLabelText(/Verification Status/i), 'PENDING');
    await user.click(screen.getByRole('button', { name: /^Apply$/i }));
    await waitFor(() => {
      expect(adminApi.getOrganizations).toHaveBeenLastCalledWith(
        expect.objectContaining({ verificationStatus: 'PENDING', page: 0 })
      );
    });

    await user.click(screen.getByRole('button', { name: /^Approve$/i }));
    await user.click(screen.getByRole('button', { name: /Confirm Approval/i }));
    await waitFor(() => {
      expect(adminApi.approveVerification).toHaveBeenCalledWith('ORGANIZATION', 'org-pend-1');
    });
  });

  it('monitors donations, claims, immutable audit logs, and renders live platform reports', async () => {
    const { user } = await loginAsAdmin();

    // Navigate to Monitor
    await user.click(screen.getAllByRole('link', { name: /^Monitor$/i })[0]);
    await screen.findByText(/Surplus Rice Bowls/i);

    await user.selectOptions(screen.getByLabelText(/^Status$/i), 'PARTIALLY_CLAIMED');
    await user.click(screen.getByRole('button', { name: /^Apply$/i }));
    await waitFor(() => {
      expect(adminApi.getDonations).toHaveBeenLastCalledWith(
        expect.objectContaining({ status: 'PARTIALLY_CLAIMED', page: 0 })
      );
    });

    // Claims tab
    await user.click(screen.getByRole('button', { name: /^Claims$/i }));
    await screen.findByText(/Hope Aid Foundation/i);
    await user.selectOptions(screen.getByLabelText(/Claim Status/i), 'VOLUNTEER_ASSIGNED');
    await waitFor(() => {
      expect(adminApi.getClaims).toHaveBeenLastCalledWith(
        expect.objectContaining({ status: 'VOLUNTEER_ASSIGNED', page: 0 })
      );
    });

    // Audit Logs tab
    await user.click(screen.getByRole('button', { name: /Audit Logs/i }));
    await screen.findByText(/Permit verified/i);

    // Reports page
    await user.click(screen.getAllByRole('link', { name: /^Reports$/i })[0]);
    await screen.findByText(/Food Rescue Efficiency/i);
    expect(screen.getByText('80%')).toBeInTheDocument();
  });
});
