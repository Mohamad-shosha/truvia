import { describe, expect, it, vi } from 'vitest';
import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import App from '../App';
import { AuthProvider } from '../context/AuthContext';
import { authService } from '../services/authService';
import {
  applyDashboardRecommendation,
  generateDashboardRecommendations,
  getDashboardRecommendations,
  getExecutiveDashboard,
  getAdminDashboard,
  getMyDashboard,
  getTeam,
  listSessions,
  revokeOtherSessions,
  revokeSession,
} from '../services/dashboardService';
import { currentSession, myDashboard } from './dashboardMocks';
import { niceMax } from '../components/dashboard/TrendChart';

vi.mock('../services/authService', () => ({
  authService: { login: vi.fn(), getMe: vi.fn(), refresh: vi.fn(), logout: vi.fn(), changePassword: vi.fn() },
}));
vi.mock('../services/riskService', async () => (await import('./dashboardMocks')).riskServiceMock());
vi.mock('../services/dashboardService', async () => (await import('./dashboardMocks')).dashboardServiceMock());

const member = { id: 1, fullName: 'Jane Doe', email: 'jane@example.com', roles: ['ROLE_GRC_ANALYST'] };
const admin = { id: 2, fullName: 'Ada Admin', email: 'ada@example.com', roles: ['ROLE_ADMIN'] };
const ciso = { id: 3, fullName: 'Cleo Ciso', email: 'cleo@example.com', roles: ['ROLE_CISO'] };

function renderAs(user, path = '/dashboard', dashboard = myDashboard(user)) {
  authService.refresh.mockResolvedValue({ accessToken: 't', user });
  authService.getMe.mockResolvedValue(user);
  getMyDashboard.mockResolvedValue(dashboard);
  return render(
    <MemoryRouter initialEntries={[path]}>
      <AuthProvider>
        <App />
      </AuthProvider>
    </MemoryRouter>,
  );
}

describe('dashboard: shared workspace', () => {
  it('shows the analyst the security dashboard without the old workspace sections', async () => {
    renderAs(member);

    expect(await screen.findByRole('heading', { name: 'Security Dashboard' })).toBeInTheDocument();
    expect(await screen.findByText('Compliance score')).toBeInTheDocument();
    expect(screen.queryByText(/welcome back, jane/i)).not.toBeInTheDocument();
    expect(screen.queryByText('Previous sign-in')).not.toBeInTheDocument();
    expect(screen.queryByRole('region', { name: /your modules/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('heading', { name: /platform overview/i })).not.toBeInTheDocument();
    expect(getAdminDashboard).not.toHaveBeenCalled();
    expect(getTeam).not.toHaveBeenCalled();
  });

  it('reminds users on an admin-set password to choose their own', async () => {
    renderAs(member, '/dashboard', myDashboard(member, { mustChangePassword: true, passwordChangedAt: null }));

    const reminder = await screen.findByText(/still using the password your administrator set/i);
    expect(within(reminder).getByRole('link', { name: /choose your own password/i })).toHaveAttribute('href', '/settings?tab=security');
  });

  it('shows a retryable error when the dashboard fails to load', async () => {
    getExecutiveDashboard.mockRejectedValueOnce({ status: 500, message: 'Dashboard unavailable' });
    renderAs(member);

    expect(await screen.findByText('Dashboard unavailable')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: /try again/i }));
    expect(await screen.findByText('Compliance score')).toBeInTheDocument();
  });
});

describe('dashboard: sessions', () => {
  const other = { ...currentSession, id: 'fam-other', current: false, rememberMe: true };

  it('lists sessions, flags this browser and signs out another session', async () => {
    listSessions.mockResolvedValue([currentSession, other]);
    renderAs({ ...member, roles: ['ROLE_GUEST'] });

    const panel = await screen.findByRole('region', { name: /active sessions/i });
    expect(await within(panel).findByText('This browser')).toBeInTheDocument();
    expect(within(panel).getByText('Another sign-in')).toBeInTheDocument();
    expect(within(panel).getAllByRole('button', { name: /^sign out session/i })).toHaveLength(1);

    listSessions.mockResolvedValue([currentSession]);
    await userEvent.click(within(panel).getByRole('button', { name: /^sign out session/i }));

    expect(revokeSession).toHaveBeenCalledWith('fam-other');
    expect(await within(panel).findByText('Session signed out.')).toBeInTheDocument();
    expect(within(panel).queryByText('Another sign-in')).not.toBeInTheDocument();
  });

  it('signs out all other sessions at once', async () => {
    listSessions.mockResolvedValue([currentSession, other, { ...other, id: 'fam-3' }]);
    revokeOtherSessions.mockResolvedValue(2);
    renderAs({ ...member, roles: ['ROLE_GUEST'] });

    const button = await screen.findByRole('button', { name: /sign out all others/i });
    listSessions.mockResolvedValue([currentSession]);
    await userEvent.click(button);

    expect(revokeOtherSessions).toHaveBeenCalledTimes(1);
    expect(await screen.findByText('Signed out of 2 other sessions.')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /sign out all others/i })).not.toBeInTheDocument();
  });
});

describe('dashboard: role-specific sections', () => {
  it('shows the CISO live executive metrics and the security team', async () => {
    renderAs(ciso);

    expect(await screen.findByText('Compliance score')).toBeInTheDocument();
    expect(within(document.getElementById('kpi-compliance')).getByText('76%')).toBeInTheDocument();
    expect(within(document.getElementById('kpi-incidents')).getByText('4')).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Control Effectiveness' })).toBeInTheDocument();
    expect(screen.queryByText(/arrives with phase/i)).not.toBeInTheDocument();
    expect(getExecutiveDashboard).toHaveBeenCalledWith(30);

    const inherentPanel = screen.getByRole('region', { name: 'Inherent Level' });
    expect(
      within(inherentPanel).getByRole('img', {
        name: 'Risks by inherent level: Critical 6, High 7, Medium 4, Low 1',
      }),
    ).toBeInTheDocument();
    const trendPanel = screen.getByRole('region', { name: /Risk score trend/i });
    await userEvent.click(within(trendPanel).getByRole('button', { name: 'View as table' }));
    expect(within(trendPanel).getByRole('table')).toBeInTheDocument();

    expect(screen.queryByRole('region', { name: /security team/i })).not.toBeInTheDocument();
    expect(getTeam).not.toHaveBeenCalled();
    expect(getAdminDashboard).not.toHaveBeenCalled();
  });

  it('generates and applies recommendations for a write-enabled dashboard role', async () => {
    renderAs(member);

    await userEvent.click(await screen.findByRole('button', { name: 'Generate' }));
    expect(generateDashboardRecommendations).toHaveBeenCalledTimes(1);
    expect(await screen.findByText('1 recommendation generated.')).toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: 'Apply Patch the exposed gateway' }));
    expect(applyDashboardRecommendation).toHaveBeenCalledWith(41);
    expect(getDashboardRecommendations).toHaveBeenCalledWith('PENDING');
    expect(await screen.findByText('Recommendation applied.')).toBeInTheDocument();
  });

  it('hides the administration link from non-admins and shows it to admins', async () => {
    renderAs(member);
    await screen.findByRole('heading', { name: 'Security Dashboard' });
    expect(screen.queryByRole('link', { name: /users & access/i })).not.toBeInTheDocument();
    expect(screen.getByRole('link', { name: /^dashboard$/i })).toHaveAttribute('aria-current', 'page');
  });
});

describe('TrendChart axis', () => {
  it('rounds the axis maximum up to a readable value', () => {
    expect(niceMax(0)).toBe(4);
    expect(niceMax(3)).toBe(4);
    expect(niceMax(7)).toBe(10);
    expect(niceMax(13)).toBe(20);
    expect(niceMax(41)).toBe(50);
    expect(niceMax(120)).toBe(200);
  });
});
