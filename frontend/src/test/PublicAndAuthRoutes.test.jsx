import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { AppRoutes } from '../App';
import { authApi } from '../api/authApi';
import { notificationsApi } from '../api/notificationsApi';
import { tokenStore } from '../api/tokenStore';
import { AuthProvider } from '../context/AuthContext';
import { ApiClientError } from '../api/client';

vi.mock('../api/authApi', () => ({
  authApi: {
    health: vi.fn(),
    login: vi.fn(),
    register: vi.fn(),
    refresh: vi.fn(),
    logout: vi.fn(),
    me: vi.fn(),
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

function renderAt(initialPath) {
  return render(
    <AuthProvider>
      <MemoryRouter initialEntries={[initialPath]}>
        <AppRoutes />
      </MemoryRouter>
    </AuthProvider>
  );
}

describe('MealRelay Public & Authentication Routes', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    authApi.health.mockResolvedValue({ status: 'UP' });
    notificationsApi.unreadCount.mockResolvedValue({ unreadCount: 0 });
    notificationsApi.list.mockResolvedValue({ content: [] });
  });

  it('renders Landing, How It Works, and About routes with live health state', async () => {
    renderAt('/');
    expect(await screen.findByText(/Live API Connected/i)).toBeInTheDocument();
    expect(screen.getByText(/Coordinate food rescue/i)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Register as Provider/i })).toHaveAttribute('href', '/register/provider');
    expect(screen.getByRole('link', { name: /Register as NGO/i })).toHaveAttribute('href', '/register/ngo');
    expect(screen.getByRole('link', { name: /Register as Volunteer/i })).toHaveAttribute('href', '/register/volunteer');

    const user = userEvent.setup();
    await user.click(screen.getAllByRole('link', { name: /How it works/i })[0]);
    expect(await screen.findByText(/How MealRelay protects food safety/i)).toBeInTheDocument();
    expect(screen.getByText(/Dual-Step Cryptographic OTP Handoff/i)).toBeInTheDocument();

    await user.click(screen.getAllByRole('link', { name: /About/i })[0]);
    expect(await screen.findByText(/Reliable infrastructure for/i)).toBeInTheDocument();
  });

  it('lets visitors explore role previews and the rescue workflow interactively', async () => {
    const user = userEvent.setup();
    renderAt('/');

    const ngoOption = screen.getByRole('button', { name: 'NGO' });
    await user.click(ngoOption);
    expect(ngoOption).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByText('Find food that fits your community.')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Join as an NGO/i })).toHaveAttribute('href', '/register/ngo');

    const claimStep = screen.getByRole('tab', { name: /Claim/i });
    await user.click(claimStep);
    expect(claimStep).toHaveAttribute('aria-selected', 'true');
    expect(screen.getByRole('tabpanel')).toHaveTextContent('An NGO claims what it can use.');
  });

  it('redirects unauthenticated /dashboard access back to /login', async () => {
    renderAt('/dashboard');
    expect(await screen.findByRole('heading', { name: /Welcome back/i })).toBeInTheDocument();
  });

  it('restores the session from its refresh token after a page reload', async () => {
    window.sessionStorage.setItem('mealrelay.refreshToken', 'saved-refresh-token');
    authApi.refresh.mockResolvedValueOnce({
      accessToken: 'restored-access-token',
      refreshToken: 'rotated-refresh-token',
    });
    authApi.me.mockResolvedValueOnce({
      userId: 'u-restored',
      email: 'admin@mealrelay.org',
      fullName: 'MealRelay Admin',
      role: 'ADMIN',
      accountStatus: 'ACTIVE',
      verificationStatus: 'VERIFIED',
    });

    renderAt('/dashboard');

    expect(await screen.findByText(/Welcome, MealRelay Admin/i)).toBeInTheDocument();
    expect(authApi.refresh).toHaveBeenCalledWith('saved-refresh-token');
    expect(tokenStore.getAccessToken()).toBe('restored-access-token');
    expect(window.sessionStorage.getItem('mealrelay.refreshToken')).toBe('rotated-refresh-token');
  });

  it('validates Login form, rejects failed login, and stores the refresh token for reload recovery', async () => {
    const user = userEvent.setup();
    renderAt('/login');

    // Empty submit shows inline validation without hitting API
    await user.click(screen.getByRole('button', { name: /^Sign in$/i }));
    expect(await screen.findByText(/Email is required/i)).toBeInTheDocument();
    expect(screen.getByText(/Password is required/i)).toBeInTheDocument();
    expect(authApi.login).not.toHaveBeenCalled();

    // Failed API response renders real error banner and keeps user unauthenticated
    authApi.login.mockRejectedValueOnce(
      new ApiClientError('Invalid email or password', { status: 401, errorCode: 'INVALID_CREDENTIALS' })
    );
    await user.type(screen.getByLabelText(/Email address/i), 'chef@hotel.org');
    await user.type(screen.getByLabelText(/^Password/i, { selector: 'input' }), 'WrongPass!1');
    await user.click(screen.getByRole('button', { name: /^Sign in$/i }));

    expect(await screen.findByText(/Invalid email or password/i)).toBeInTheDocument();
    expect(tokenStore.getAccessToken()).toBeNull();

    // Valid API login keeps the access token in memory and persists only the refresh token in this tab.
    authApi.login.mockResolvedValueOnce({
      accessToken: 'jwt-access-123',
      refreshToken: 'rt_refresh_123',
    });
    authApi.me.mockResolvedValueOnce({
      userId: 'u-1',
      email: 'chef@hotel.org',
      fullName: 'Aarav Mehta',
      role: 'PROVIDER',
      accountStatus: 'ACTIVE',
      verificationStatus: 'VERIFIED',
      organizations: [{ organizationId: 'org-1', name: 'Grand Hotel', organizationType: 'PROVIDER', verificationStatus: 'VERIFIED' }],
    });

    await user.clear(screen.getByLabelText(/^Password/i, { selector: 'input' }));
    await user.type(screen.getByLabelText(/^Password/i, { selector: 'input' }), 'StrongPass!123');
    await user.click(screen.getByRole('button', { name: /^Sign in$/i }));

    expect(await screen.findByText(/Welcome, Aarav Mehta/i)).toBeInTheDocument();
    expect(tokenStore.getAccessToken()).toBe('jwt-access-123');
    expect(window.localStorage.length).toBe(0);
    expect(window.sessionStorage.getItem('mealrelay.refreshToken')).toBe('rt_refresh_123');
  });

  it('exposes only Provider, NGO, and Volunteer registration flows (never ADMIN)', async () => {
    renderAt('/register');
    expect(screen.getByRole('link', { name: /Continue as Food Provider/i })).toHaveAttribute('href', '/register/provider');
    expect(screen.getByRole('link', { name: /Continue as NGO \/ Shelter/i })).toHaveAttribute('href', '/register/ngo');
    expect(screen.getByRole('link', { name: /Continue as Volunteer Courier/i })).toHaveAttribute(
      'href',
      '/register/volunteer'
    );
    expect(screen.getByText(/No Public Admin Signup/i)).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: /Register as Admin/i })).not.toBeInTheDocument();
  });

  it('validates and submits Provider registration contract accurately', async () => {
    const user = userEvent.setup();
    authApi.register.mockResolvedValueOnce({
      userId: 'u-prov',
      email: 'prov@mealrelay.org',
      role: 'PROVIDER',
      verificationStatus: 'PENDING',
      accessToken: 'jwt-prov',
      refreshToken: 'rt-prov',
    });
    authApi.me.mockResolvedValueOnce({
      userId: 'u-prov',
      email: 'prov@mealrelay.org',
      fullName: 'Kitchen Owner',
      role: 'PROVIDER',
      verificationStatus: 'PENDING',
      organizations: [{ organizationId: 'o-1', name: 'Spice House', organizationType: 'PROVIDER', verificationStatus: 'PENDING' }],
    });

    renderAt('/register/provider');

    // Empty submit validates fields cleanly
    await user.click(screen.getByRole('button', { name: /Register as Provider/i }));
    expect(await screen.findByText(/Full name must be between 2 and 120 characters/i)).toBeInTheDocument();
    expect(authApi.register).not.toHaveBeenCalled();

    await user.type(screen.getByLabelText(/Full Name/i), 'Kitchen Owner');
    await user.type(screen.getByLabelText(/Phone Number/i), '+91-9876543210');
    await user.type(screen.getByLabelText(/Email Address/i), 'prov@mealrelay.org');
    await user.type(screen.getByLabelText(/^Password/i, { selector: 'input' }), 'StrongPass!123');
    await user.type(screen.getByLabelText(/^Confirm Password/i, { selector: 'input' }), 'Mismatch!1');
    await user.click(screen.getByRole('button', { name: /Register as Provider/i }));
    expect(await screen.findByText(/Passwords do not match/i)).toBeInTheDocument();

    await user.clear(screen.getByLabelText(/^Confirm Password/i, { selector: 'input' }));
    await user.type(screen.getByLabelText(/^Confirm Password/i, { selector: 'input' }), 'StrongPass!123');
    await user.type(screen.getByLabelText(/Organization Name/i), 'Spice House');
    await user.selectOptions(screen.getByLabelText(/Provider Subtype/i), 'HOTEL');
    await user.type(screen.getByLabelText(/Street Address/i), '14 MG Road');
    await user.type(screen.getByLabelText(/^City/i, { selector: 'input' }), 'Pune');
    await user.type(screen.getByLabelText(/^Pincode/i, { selector: 'input' }), '411001');

    await user.click(screen.getByRole('button', { name: /Register as Provider/i }));

    await waitFor(() => expect(authApi.register).toHaveBeenCalledTimes(1));
    expect(authApi.register).toHaveBeenCalledWith(
      expect.objectContaining({
        email: 'prov@mealrelay.org',
        role: 'PROVIDER',
        volunteerProfile: null,
        organization: expect.objectContaining({
          name: 'Spice House',
          providerSubtype: 'HOTEL',
          city: 'Pune',
        }),
      })
    );
    expect(await screen.findByText(/Registration successful/i)).toBeInTheDocument();
    expect(screen.getByText('PENDING')).toBeInTheDocument();
  });

  it('submits NGO and Volunteer registration payloads cleanly', async () => {
    const user = userEvent.setup();
    authApi.register.mockResolvedValue({
      userId: 'u-ngo',
      role: 'NGO',
      verificationStatus: 'PENDING',
      accessToken: 'jwt-ngo',
      refreshToken: 'rt-ngo',
    });
    authApi.me.mockResolvedValue({
      userId: 'u-ngo',
      email: 'ngo@mealrelay.org',
      fullName: 'Shelter Lead',
      role: 'NGO',
      verificationStatus: 'PENDING',
      organizations: [],
    });

    const { unmount } = renderAt('/register/ngo');
    await user.type(screen.getByLabelText(/Full Name/i), 'Shelter Lead');
    await user.type(screen.getByLabelText(/Phone Number/i), '+91-9876543211');
    await user.type(screen.getByLabelText(/Email Address/i), 'ngo@mealrelay.org');
    await user.type(screen.getByLabelText(/^Password/i, { selector: 'input' }), 'StrongPass!123');
    await user.type(screen.getByLabelText(/^Confirm Password/i, { selector: 'input' }), 'StrongPass!123');
    await user.type(screen.getByLabelText(/Organization Name/i), 'Hope Shelter');
    await user.type(screen.getByLabelText(/Street Address/i), '22 FC Road');
    await user.type(screen.getByLabelText(/^City/i, { selector: 'input' }), 'Pune');
    await user.type(screen.getByLabelText(/^Pincode/i, { selector: 'input' }), '411004');
    await user.click(screen.getByRole('button', { name: /Register as Ngo/i }));

    await waitFor(() => expect(authApi.register).toHaveBeenCalledTimes(1));
    expect(authApi.register).toHaveBeenCalledWith(
      expect.objectContaining({
        role: 'NGO',
        volunteerProfile: null,
        organization: expect.objectContaining({
          name: 'Hope Shelter',
          providerSubtype: null,
          serviceRadiusKm: 15,
          beneficiaryCapacity: 100,
        }),
      })
    );
    unmount();

    vi.clearAllMocks();
    authApi.register.mockResolvedValue({
      userId: 'u-vol',
      role: 'VOLUNTEER',
      verificationStatus: 'PENDING',
      accessToken: 'jwt-vol',
      refreshToken: 'rt-vol',
    });
    authApi.me.mockResolvedValue({
      userId: 'u-vol',
      email: 'vol@mealrelay.org',
      fullName: 'Rider One',
      role: 'VOLUNTEER',
      verificationStatus: 'PENDING',
    });

    renderAt('/register/volunteer');
    await user.type(screen.getByLabelText(/Full Name/i), 'Rider One');
    await user.type(screen.getByLabelText(/Phone Number/i), '+91-9876543212');
    await user.type(screen.getByLabelText(/Email Address/i), 'vol@mealrelay.org');
    await user.type(screen.getByLabelText(/^Password/i, { selector: 'input' }), 'StrongPass!123');
    await user.type(screen.getByLabelText(/^Confirm Password/i, { selector: 'input' }), 'StrongPass!123');
    await user.selectOptions(screen.getByLabelText(/Vehicle Type/i), 'BICYCLE');
    await user.type(screen.getByLabelText(/^City/i, { selector: 'input' }), 'Pune');
    await user.type(screen.getByLabelText(/^Pincode/i, { selector: 'input' }), '411002');
    await user.click(screen.getByRole('button', { name: /Register as Volunteer/i }));

    await waitFor(() => expect(authApi.register).toHaveBeenCalledTimes(1));
    expect(authApi.register).toHaveBeenCalledWith(
      expect.objectContaining({
        role: 'VOLUNTEER',
        organization: null,
        volunteerProfile: expect.objectContaining({
          vehicleType: 'BICYCLE',
          maxCapacityKg: 20,
          city: 'Pune',
          pincode: '411002',
        }),
      })
    );
    expect(await screen.findByText(/Registration successful/i)).toBeInTheDocument();
  });
});
