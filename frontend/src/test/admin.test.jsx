import { describe, expect, it, vi } from 'vitest';
import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import App from '../App';
import { AuthProvider } from '../context/AuthContext';
import { authService } from '../services/authService';
import {
  createUser,
  deleteUser,
  downloadUsersCsv,
  getModuleAccess,
  getOverview,
  getUserDetail,
  saveModuleAccess,
  setUserStatus,
  updateUser,
} from '../admin/adminApi';
import { formatDelta } from '../admin/ui';

vi.mock('../services/authService', () => ({
  authService: { login: vi.fn(), getMe: vi.fn(), refresh: vi.fn(), logout: vi.fn(), changePassword: vi.fn() },
}));
vi.mock('../services/dashboardService', async () => (await import('./dashboardMocks')).dashboardServiceMock());
vi.mock('../services/riskService', async () => (await import('./dashboardMocks')).riskServiceMock());

const admin = { id: 1, fullName: 'Adam Ahmed', email: 'adam@truvia.sec', roles: ['ROLE_ADMIN'] };
const now = new Date().toISOString();
const users = [
  { id: 1, fullName: 'Adam Ahmed', email: 'adam@truvia.sec', role: 'ROLE_ADMIN', roles: ['ROLE_ADMIN'], enabled: true, createdAt: '2025-01-02T10:00:00Z', lastActiveAt: now, usingInitialPassword: false },
  { id: 2, fullName: 'Sarah Jenkins', email: 'sarah.jenkins@truvia.sec', role: 'ROLE_CISO', roles: ['ROLE_CISO'], enabled: true, createdAt: '2025-01-12T10:00:00Z', lastActiveAt: new Date(Date.now() - 12 * 60000).toISOString(), usingInitialPassword: true },
  { id: 3, fullName: 'David Kim', email: 'd.kim@truvia.sec', role: 'ROLE_IT_MANAGER', roles: ['ROLE_IT_MANAGER'], enabled: false, createdAt: '2024-11-02T10:00:00Z', lastActiveAt: null, usingInitialPassword: true },
  ...Array.from({ length: 10 }, (_, i) => ({
    id: 10 + i, fullName: `User ${i}`, email: `user${i}@truvia.sec`, role: 'ROLE_GRC_ANALYST', roles: ['ROLE_GRC_ANALYST'], enabled: true,
    createdAt: '2025-03-01T10:00:00Z', lastActiveAt: null, usingInitialPassword: true,
  })),
];
const overview = {
  days: 30, totalUsers: 72, totalUsersPrevious: 67, activeUsers: 63, inactiveUsers: 9, totalRoles: 6, rbacDrift: 0,
  usersByRole: [
    { role: 'ROLE_GRC_ANALYST', count: 18 }, { role: 'ROLE_SOC_ANALYST', count: 16 }, { role: 'ROLE_IT_MANAGER', count: 14 },
    { role: 'ROLE_PENTESTER', count: 11 }, { role: 'ROLE_CISO', count: 7 }, { role: 'ROLE_EXEC_MGMT', count: 6 },
  ],
  addedToday: 2, addedTodayPending: 2, addedThisWeek: 8, rolesAddedThisWeek: ['ROLE_SOC_ANALYST', 'ROLE_GRC_ANALYST'],
  addedThisMonth: 15, addedLastMonth: 11, recentUsers: users.slice(1, 3),
};
const detail = {
  user: { ...users[1], phone: '+1 (555) 492-8819', country: 'Egypt', birthday: '1988-03-14', gender: 'Female', lastLoginAt: now },
  passwordChangedAt: null,
  sessions: [{ id: 'fam-1', device: 'Mac', browser: 'Chrome 124.0', ipAddress: '192.0.2.45', startedAt: now, lastActiveAt: now, rememberMe: false }],
  workHours: { dailyMinutes: 510, dailyTargetMinutes: 480, weeklyMinutes: 2535, weeklyTargetMinutes: 2400, weeklyAverageMinutes: 2415, monthlyMinutes: 10560, monthlyTargetMinutes: 10560, daysLoggedThisMonth: 22 },
};
const modules = {
  userId: 2, role: 'ROLE_CISO', total: 2, enabledCount: 2, updatedAt: null, updatedBy: null,
  modules: [{ key: 'dashboard', label: 'Dashboard', enabled: true }, { key: 'risk-register', label: 'Risk Register', enabled: true }],
};

vi.mock('../admin/adminApi', async () => {
  const actual = await vi.importActual('../admin/adminApi');
  return {
    ...actual,
    getOverview: vi.fn(),
    listConsoleUsers: vi.fn(),
    getUserDetail: vi.fn(),
    updateUser: vi.fn(),
    deleteUser: vi.fn(() => Promise.resolve()),
    revokeUserSession: vi.fn(() => Promise.resolve()),
    createUser: vi.fn(),
    setUserStatus: vi.fn(),
    resetUserPassword: vi.fn(),
    getRoleDirectory: vi.fn(),
    getModuleAccess: vi.fn(),
    saveModuleAccess: vi.fn(),
    getActivity: vi.fn(),
    downloadUsersCsv: vi.fn(() => Promise.resolve()),
  };
});

async function renderAdmin(path = '/dashboard') {
  const api = await import('../admin/adminApi');
  api.getOverview.mockResolvedValue(overview);
  api.listConsoleUsers.mockResolvedValue(users);
  api.getUserDetail.mockResolvedValue(detail);
  api.getActivity.mockResolvedValue([
    { id: 1, type: 'USER_CREATED', title: 'Adam Ahmed added a new user: Mohand Gamal (GRC Analyst)', actorName: 'Adam Ahmed', createdAt: now },
  ]);
  api.getRoleDirectory.mockResolvedValue([
    { role: 'ROLE_CISO', title: 'CISO (Chief Information Security Officer)', description: 'Oversees governance.', icon: 'trend', modules: [{ key: 'dashboard', label: 'Dashboard' }] },
    { role: 'ROLE_GRC_ANALYST', title: 'GRC Analyst', description: 'Maps frameworks.', icon: 'shield', modules: [{ key: 'risk-register', label: 'Risk Register' }] },
  ]);
  api.getModuleAccess.mockResolvedValue(modules);
  authService.refresh.mockResolvedValue({ accessToken: 't', user: admin });
  authService.getMe.mockResolvedValue(admin);
  return render(
    <MemoryRouter initialEntries={[path]}>
      <AuthProvider>
        <App />
      </AuthProvider>
    </MemoryRouter>,
  );
}

describe('admin console shell', () => {
  it('gives administrators the admin sidebar instead of the workspace one', async () => {
    await renderAdmin();
    const nav = await screen.findByRole('navigation', { name: 'Primary' });
    for (const name of ['Dashboard', 'Users', 'Add User', 'Permissions', 'Role Directory']) {
      expect(within(nav).getByRole('link', { name })).toBeInTheDocument();
    }
    expect(screen.queryByRole('link', { name: /^risks$/i })).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: /sign out/i })).toBeInTheDocument();
  });
});

describe('admin dashboard', () => {
  it('shows totals, growth, role distribution, recent users and activity', async () => {
    await renderAdmin();
    const total = await screen.findByText('72');
    expect(within(total.closest('.a-kpi')).getByText(/\+7%/)).toBeInTheDocument();
    expect(screen.getByText('87.5% active')).toBeInTheDocument();
    expect(screen.getByText('6 Roles')).toBeInTheDocument();
    expect(screen.getByText('Pen Tester')).toBeInTheDocument();
    expect(screen.getByText('18 users')).toBeInTheDocument();
    expect(screen.getByText('25.0%')).toBeInTheDocument();
    expect(screen.getByText('2 pending initial enrollment in platform')).toBeInTheDocument();
    expect(screen.getByText('Surpassing last month (11 added)')).toBeInTheDocument();
    const recent = screen.getByRole('region', { name: /recently added users/i });
    expect(within(recent).getByText('CISOs')).toBeInTheDocument();
    expect(within(recent).getByText('Inactive')).toBeInTheDocument();
    expect(await screen.findByText('Adam Ahmed added a new user: Mohand Gamal (GRC Analyst)')).toBeInTheDocument();
  });

  it('changes the period and exports users', async () => {
    await renderAdmin();
    await screen.findByText('72');
    const adminHeader = within(document.querySelector('.a-page > .a-head'));
    await userEvent.click(adminHeader.getByRole('button', { name: /period: last 30 days/i }));
    await userEvent.click(adminHeader.getByRole('menuitemradio', { name: /last 90 days/i }));
    expect(getOverview).toHaveBeenLastCalledWith(90);
    await userEvent.click(adminHeader.getByRole('button', { name: /export/i }));
    expect(downloadUsersCsv).toHaveBeenCalled();
  });
});

describe('user management', () => {
  it('lists ten users per page with plural roles, status, last activity and paging', async () => {
    await renderAdmin('/admin/users');
    expect(await screen.findByRole('heading', { name: 'User Management' })).toBeInTheDocument();
    const table = await screen.findByRole('table');
    expect(within(table).getAllByRole('row')).toHaveLength(11);
    expect(within(table).getByText('CISOs')).toBeInTheDocument();
    expect(within(table).getByText('Just now')).toBeInTheDocument();
    expect(screen.getByText('Showing', { exact: false })).toHaveTextContent('Showing 1 to 10 of 13 users');
    await userEvent.click(screen.getByRole('button', { name: '2' }));
    expect(screen.getByText('Showing', { exact: false })).toHaveTextContent('Showing 11 to 13 of 13 users');
  });

  it('filters by search, role and status and resets', async () => {
    await renderAdmin('/admin/users');
    await screen.findByRole('table');
    await userEvent.type(screen.getByRole('searchbox', { name: 'Filter users' }), 'sarah');
    expect(screen.getByText('Showing', { exact: false })).toHaveTextContent('of 1 users');
    await userEvent.click(screen.getByRole('button', { name: /reset/i }));
    await userEvent.selectOptions(screen.getByRole('combobox', { name: 'Status' }), 'inactive');
    expect(screen.getByText('David Kim')).toBeInTheDocument();
    expect(screen.queryByText('Sarah Jenkins')).not.toBeInTheDocument();
  });

  it('toggles access, but never for the signed-in admin', async () => {
    setUserStatus.mockResolvedValue({ ...users[1], enabled: false });
    await renderAdmin('/admin/users');
    await screen.findByRole('table');
    expect(screen.getByRole('switch', { name: 'Access for Adam Ahmed' })).toBeDisabled();
    await userEvent.click(screen.getByRole('switch', { name: 'Access for Sarah Jenkins' }));
    expect(setUserStatus).toHaveBeenCalledWith(2, false);
    expect(await screen.findByText(/sarah jenkins was disabled/i)).toBeInTheDocument();
  });
});

describe('add user', () => {
  it('creates an account from first/last name with the chosen options', async () => {
    createUser.mockResolvedValue({ id: 99, fullName: 'Elena Rostova', email: 'elena@truvia.sec' });
    await renderAdmin('/admin/users/new');
    await screen.findByRole('heading', { name: 'Add New User' });
    expect(screen.getByLabelText('Temporary Password').value).toMatch(/^.{16}$/);
    await userEvent.type(screen.getByLabelText('First Name'), 'Elena');
    await userEvent.type(screen.getByLabelText('Last Name'), 'Rostova');
    await userEvent.type(screen.getByLabelText('Email Address'), 'elena@truvia.sec');
    await userEvent.selectOptions(screen.getByLabelText('Platform Role'), 'ROLE_PENTESTER');
    await userEvent.click(screen.getByLabelText('Require password reset on first login'));
    await userEvent.click(screen.getByRole('button', { name: /create user/i }));
    expect(createUser).toHaveBeenCalledWith(
      expect.objectContaining({
        fullName: 'Elena Rostova',
        email: 'elena@truvia.sec',
        role: 'ROLE_PENTESTER',
        country: 'United States',
        requirePasswordReset: false,
        enabled: true,
      }),
    );
    expect(await screen.findByText(/account created for elena rostova/i)).toBeInTheDocument();
  });

  it('validates required fields client-side', async () => {
    await renderAdmin('/admin/users/new');
    await screen.findByRole('heading', { name: 'Add New User' });
    await userEvent.click(screen.getByRole('button', { name: /create user/i }));
    expect(screen.getByText('First name is required')).toBeInTheDocument();
    expect(createUser).not.toHaveBeenCalled();
  });
});

describe('user details', () => {
  it('shows working hours, profile, sessions and saves edits', async () => {
    updateUser.mockResolvedValue(detail.user);
    await renderAdmin('/admin/users/2');
    expect(await screen.findByText('8h 30m')).toBeInTheDocument();
    expect(screen.getByText('42h 15m')).toBeInTheDocument();
    expect(screen.getByText('+2h')).toBeInTheDocument();
    expect(screen.getByText('176h 0m')).toBeInTheDocument();
    expect(screen.getByLabelText('Birthday')).toHaveValue('March 14, 1988');
    expect(screen.getByText(/IP 192.0.2.45/)).toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: 'Edit Last Name' }));
    const last = screen.getByLabelText('Last Name');
    await userEvent.clear(last);
    await userEvent.type(last, 'Smith');
    await userEvent.selectOptions(screen.getByLabelText('Platform Role'), 'ROLE_SOC_ANALYST');
    await userEvent.click(screen.getByRole('button', { name: 'Save Changes' }));
    expect(updateUser).toHaveBeenCalledWith(2, expect.objectContaining({ fullName: 'Sarah Smith', role: 'ROLE_SOC_ANALYST', gender: 'Female' }));
  });

  it('confirms before deleting a user', async () => {
    await renderAdmin('/admin/users/2');
    await userEvent.click(await screen.findByRole('button', { name: /delete user/i }));
    const dialog = screen.getByRole('dialog', { name: /are you sure you want to delete this user/i });
    expect(within(dialog).getByText('User: Sarah Jenkins')).toBeInTheDocument();
    expect(within(dialog).getByText('Status: Active')).toBeInTheDocument();
    await userEvent.click(within(dialog).getByRole('button', { name: 'Delete' }));
    expect(deleteUser).toHaveBeenCalledWith(2);
    expect(await screen.findByText('Sarah Jenkins was deleted.')).toBeInTheDocument();
  });
});

describe('permissions and roles', () => {
  it('toggles modules for a user and saves', async () => {
    saveModuleAccess.mockResolvedValue({ ...modules, enabledCount: 1, updatedAt: now, updatedBy: 'Adam Ahmed',
      modules: [modules.modules[0], { ...modules.modules[1], enabled: false }] });
    await renderAdmin('/admin/permissions');
    expect(await screen.findByText(/sidebar navigation visibility for: sarah jenkins \(ciso\)/i)).toBeInTheDocument();
    expect(getModuleAccess).toHaveBeenCalledWith(2);
    expect(screen.getByText('100%')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('switch', { name: 'Risk Register' }));
    expect(screen.getByText('50%')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Save Changes' }));
    expect(saveModuleAccess).toHaveBeenCalledWith(2, { dashboard: true, 'risk-register': false });
    expect(await screen.findByText(/by adam ahmed \(admin\)\. 1 of 2 modules enabled/i)).toBeInTheDocument();
  });

  it('renders the role directory', async () => {
    await renderAdmin('/admin/roles');
    expect(await screen.findByRole('heading', { name: 'GRC Analyst' })).toBeInTheDocument();
    const headings = screen.getAllByRole('heading', { level: 2 }).map((h) => h.textContent);
    expect(headings.indexOf('GRC Analyst')).toBeLessThan(headings.indexOf('CISO (Chief Information Security Officer)'));
  });
});

describe('admin helpers', () => {
  it('formats signed duration deltas', () => {
    expect(formatDelta(120)).toBe('+2h');
    expect(formatDelta(45)).toBe('+45m');
    expect(formatDelta(-90)).toBe('−1h 30m');
    expect(formatDelta(0)).toBe('+0m');
  });
});
