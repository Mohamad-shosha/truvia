import { Navigate, Route, Routes } from 'react-router-dom';
import { ProtectedRoute, PublicOnlyRoute } from './routes/guards';
import { useAuth } from './context/AuthContext';
import Layout from './components/Layout';
import LoginPage from './pages/auth/LoginPage';
import SettingsPage from './settings/SettingsPage';
import DashboardPage from './pages/DashboardPage';
import RisksPage from './pages/RisksPage';
import AssetsPage from './pages/AssetsPage';
import { ASSET_READ_ROLES } from './services/assetApi';
import CLevelPage from './pages/CLevelPage';
import { CLEVEL_READ_ROLES } from './services/cLevelApi';
import CompliancePage from './pages/CompliancePage';
import { COMPLIANCE_READ_ROLES } from './services/complianceApi';
import CrossFrameworkPage from './pages/CrossFrameworkPage';
import { CROSS_READ_ROLES } from './services/crossFrameworkApi';
import ControlLibraryPage from './pages/ControlLibraryPage';
import { CONTROL_READ_ROLES } from './services/controlLibraryApi';
import EvidencePage from './pages/EvidencePage';
import { EVIDENCE_READ_ROLES } from './services/evidenceApi';
import InternalAuditsPage from './pages/InternalAuditsPage';
import { AUDIT_READ_ROLES } from './services/internalAuditApi';
import SupportPage from './support/SupportPage';
import NotFoundPage from './pages/NotFoundPage';
import AdminDashboard from './admin/pages/AdminDashboard';
import AdminUsers from './admin/pages/AdminUsers';
import AdminAddUser from './admin/pages/AdminAddUser';
import AdminUserDetails from './admin/pages/AdminUserDetails';
import AdminPermissions from './admin/pages/AdminPermissions';
import AdminRoles from './admin/pages/AdminRoles';
import { RISK_READ_ROLES } from './services/riskService';
import LandingPage from './pages/LandingPage';
import BookDemoPage from './pages/BookDemoPage';

function Dashboard() {
  const { hasRole } = useAuth();
  return hasRole('ROLE_ADMIN') ? <AdminDashboard /> : <DashboardPage />;
}

export default function App() {
  return (
    <Routes>
      <Route path="/" element={<LandingPage />} />
      <Route path="/request-demo" element={<BookDemoPage />} />

      <Route element={<PublicOnlyRoute />}>
        <Route path="/login" element={<LoginPage />} />
      </Route>

      <Route element={<ProtectedRoute />}>
        <Route element={<Layout />}>
          <Route path="/dashboard" element={<Dashboard />} />
          <Route path="/settings" element={<SettingsPage />} />
          <Route path="/profile" element={<Navigate to="/settings" replace />} />
          <Route path="/support" element={<SupportPage />} />
          <Route element={<ProtectedRoute roles={CLEVEL_READ_ROLES} />}>
            <Route path="/c-level" element={<CLevelPage />} />
          </Route>
          <Route element={<ProtectedRoute roles={RISK_READ_ROLES} />}>
            <Route path="/risks" element={<RisksPage />} />
          </Route>
          <Route element={<ProtectedRoute roles={ASSET_READ_ROLES} />}>
            <Route path="/assets" element={<AssetsPage />} />
          </Route>
          <Route element={<ProtectedRoute roles={COMPLIANCE_READ_ROLES} />}>
            <Route path="/compliance" element={<CompliancePage />} />
          </Route>
          <Route element={<ProtectedRoute roles={CROSS_READ_ROLES} />}>
            <Route path="/cross-framework" element={<CrossFrameworkPage />} />
          </Route>
          <Route element={<ProtectedRoute roles={CONTROL_READ_ROLES} />}>
            <Route path="/control-library" element={<ControlLibraryPage />} />
          </Route>
          <Route element={<ProtectedRoute roles={EVIDENCE_READ_ROLES} />}>
            <Route path="/evidence-repository" element={<EvidencePage />} />
          </Route>
          <Route element={<ProtectedRoute roles={AUDIT_READ_ROLES} />}>
            <Route path="/internal-audits" element={<InternalAuditsPage />} />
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

      <Route path="*" element={<NotFoundPage />} />
    </Routes>
  );
}
