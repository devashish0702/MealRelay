import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { ProtectedRoute } from './components/layout';
import { AuthProvider, useAuth } from './context/AuthContext';
import { AboutPage } from './pages/AboutPage';
import { DashboardShellPage } from './pages/DashboardShellPage';
import { HowItWorksPage } from './pages/HowItWorksPage';
import { LandingPage } from './pages/LandingPage';
import { LoginPage } from './pages/LoginPage';
import { NotificationsPage } from './pages/NotificationsPage';
import { OrganizationProfilePage } from './pages/OrganizationProfilePage';
import { RegisterPage } from './pages/RegisterPage';
import { RoleRegistrationPage } from './pages/RoleRegistrationPage';
import { WorkspaceSectionPage } from './pages/WorkspaceSectionPage';
import { DiscoverDonationsPage } from './pages/ngo/DiscoverDonationsPage';
import { MyClaimsPage } from './pages/ngo/MyClaimsPage';
import { NgoDashboardPage } from './pages/ngo/NgoDashboardPage';
import { NgoDeliveriesPage } from './pages/ngo/NgoDeliveriesPage';
import { NgoDonationDetailsPage } from './pages/ngo/NgoDonationDetailsPage';
import { DonationDetailsPage } from './pages/provider/DonationDetailsPage';
import { DonationFormPage } from './pages/provider/DonationFormPage';
import { IncomingClaimsPage } from './pages/provider/IncomingClaimsPage';
import { MyDonationsPage } from './pages/provider/MyDonationsPage';
import { ProviderDashboardPage } from './pages/provider/ProviderDashboardPage';
import { OpenTasksPage } from './pages/volunteer/OpenTasksPage';
import { VolunteerDashboardPage } from './pages/volunteer/VolunteerDashboardPage';
import { VolunteerDeliveriesPage } from './pages/volunteer/VolunteerDeliveriesPage';
import { VolunteerProfilePage } from './pages/volunteer/VolunteerProfilePage';
import { AdminDashboardPage } from './pages/admin/AdminDashboardPage';
import { AdminMonitoringPage } from './pages/admin/AdminMonitoringPage';
import { AdminOrganizationsPage } from './pages/admin/AdminOrganizationsPage';
import { AdminReportsPage } from './pages/admin/AdminReportsPage';
import { AdminUsersPage } from './pages/admin/AdminUsersPage';
import { AdminVerificationsPage } from './pages/admin/AdminVerificationsPage';

function RoleDashboardEntry() {
  const { user } = useAuth();
  if (user?.role === 'PROVIDER') {
    return <ProviderDashboardPage />;
  }
  if (user?.role === 'NGO') {
    return <NgoDashboardPage />;
  }
  if (user?.role === 'VOLUNTEER') {
    return <VolunteerDashboardPage />;
  }
  if (user?.role === 'ADMIN') {
    return <AdminDashboardPage />;
  }
  return <DashboardShellPage />;
}

export function AppRoutes() {
  return (
    <Routes>
      <Route path="/" element={<LandingPage />} />
      <Route path="/how-it-works" element={<HowItWorksPage />} />
      <Route path="/about" element={<AboutPage />} />
      <Route path="/login" element={<LoginPage />} />
      <Route path="/register" element={<RegisterPage />} />
      <Route path="/register/provider" element={<RoleRegistrationPage key="PROVIDER" role="PROVIDER" />} />
      <Route path="/register/ngo" element={<RoleRegistrationPage key="NGO" role="NGO" />} />
      <Route path="/register/volunteer" element={<RoleRegistrationPage key="VOLUNTEER" role="VOLUNTEER" />} />

      <Route
        path="/dashboard"
        element={
          <ProtectedRoute>
            <RoleDashboardEntry />
          </ProtectedRoute>
        }
      />
      <Route
        path="/donations"
        element={
          <ProtectedRoute allowedRoles={['PROVIDER']}>
            <MyDonationsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/donations/new"
        element={
          <ProtectedRoute allowedRoles={['PROVIDER']}>
            <DonationFormPage key="create" />
          </ProtectedRoute>
        }
      />
      <Route
        path="/donations/:donationId"
        element={
          <ProtectedRoute allowedRoles={['PROVIDER']}>
            <DonationDetailsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/donations/:donationId/edit"
        element={
          <ProtectedRoute allowedRoles={['PROVIDER']}>
            <DonationFormPage key="edit" />
          </ProtectedRoute>
        }
      />
      <Route
        path="/claims/incoming"
        element={
          <ProtectedRoute allowedRoles={['PROVIDER']}>
            <IncomingClaimsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/discover"
        element={
          <ProtectedRoute allowedRoles={['NGO']}>
            <DiscoverDonationsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/discover/:donationId"
        element={
          <ProtectedRoute allowedRoles={['NGO']}>
            <NgoDonationDetailsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/claims"
        element={
          <ProtectedRoute allowedRoles={['NGO']}>
            <MyClaimsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/deliveries/active"
        element={
          <ProtectedRoute allowedRoles={['NGO']}>
            <NgoDeliveriesPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/organizations"
        element={
          <ProtectedRoute allowedRoles={['PROVIDER', 'NGO']}>
            <OrganizationProfilePage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/tasks"
        element={
          <ProtectedRoute allowedRoles={['VOLUNTEER']}>
            <OpenTasksPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/deliveries"
        element={
          <ProtectedRoute allowedRoles={['VOLUNTEER']}>
            <VolunteerDeliveriesPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/volunteer/profile"
        element={
          <ProtectedRoute allowedRoles={['VOLUNTEER']}>
            <VolunteerProfilePage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/notifications"
        element={
          <ProtectedRoute>
            <NotificationsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/verifications"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminVerificationsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/users"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminUsersPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/organizations"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminOrganizationsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/monitoring"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminMonitoringPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/reports"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminReportsPage />
          </ProtectedRoute>
        }
      />

      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}

export function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <AppRoutes />
      </BrowserRouter>
    </AuthProvider>
  );
}

export default App;
