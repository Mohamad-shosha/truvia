import { Navigate, Route, Routes } from 'react-router-dom';
import { ProtectedRoute, PublicOnlyRoute } from './routes/guards';
import { useAuth } from './context/AuthContext';
import AppShell from './components/AppShell';
import AdminShell from './admin/AdminShell';
import LoginPage from './pages/auth/LoginPage';
import ProfilePage from './pages/ProfilePage';
import DashboardPage from './pages/DashboardPage';
import RisksPage from './pages/RisksPage';
import NotFoundPage from './pages/NotFoundPage';
import AdminDashboard from './admin/pages/AdminDashboard';
import AdminUsers from './admin/pages/AdminUsers';
import AdminAddUser from './admin/pages/AdminAddUser';
import AdminUserDetails from './admin/pages/AdminUserDetails';
import AdminPermissions from './admin/pages/AdminPermissions';
import AdminRoles from './admin/pages/AdminRoles';
import { RISK_READ_ROLES } from './services/riskService';

/** Administrators get the admin console layout; every other role keeps the workspace layout. */
function Shell() {
  const { hasRole } = useAuth();
  return hasRole('ROLE_ADMIN') ? <AdminShell /> : <AppShell />;
}

function Dashboard() {
  const { hasRole } = useAuth();
  return hasRole('ROLE_ADMIN') ? <AdminDashboard /> : <DashboardPage />;
}

export default function App() {
  return (
    <Routes>
      <Route element={<PublicOnlyRoute />}>
        <Route path="/login" element={<LoginPage />} />
      </Route>

      <Route element={<ProtectedRoute />}>
        <Route element={<Shell />}>
          <Route path="/dashboard" element={<Dashboard />} />
          <Route path="/profile" element={<ProfilePage />} />
          <Route element={<ProtectedRoute roles={RISK_READ_ROLES} />}>
            <Route path="/risks" element={<RisksPage />} />
          </Route>
          <Route element={<ProtectedRoute roles={['ROLE_ADMIN']} />}>
            <Route path="/admin" element={<Navigate to="/admin/users" replace />} />
            <Route path="/admin/users" element={<AdminUsers />} />
            <Route path="/admin/users/new" element={<AdminAddUser />} />
            <Route path="/admin/users/:id" element={<AdminUserDetails />} />
            <Route path="/admin/permissions" element={<AdminPermissions />} />
            <Route path="/admin/roles" element={<AdminRoles />} />
          </Route>
        </Route>
      </Route>

      <Route path="/" element={<Navigate to="/dashboard" replace />} />
      <Route path="*" element={<NotFoundPage />} />
    </Routes>
  );
}
