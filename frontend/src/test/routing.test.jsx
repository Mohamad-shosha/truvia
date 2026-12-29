import { describe, expect, it, vi } from 'vitest';
import { act, render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import App from '../App';
import { AuthProvider } from '../context/AuthContext';
import { authService } from '../services/authService';
import { notifySessionExpired } from '../services/apiClient';
import { accountService } from '../services/accountService';
import { accountFor } from './accountMocks';

vi.mock('../services/authService', () => ({
  authService: {
    login: vi.fn(),
    getMe: vi.fn(),
    refresh: vi.fn(),
    logout: vi.fn(),
    changePassword: vi.fn(),
  },
}));
vi.mock('../services/riskService', async () => (await import('./dashboardMocks')).riskServiceMock());
vi.mock('../services/dashboardService', async () => (await import('./dashboardMocks')).dashboardServiceMock());

const member = { id: 1, fullName: 'Jane Doe', email: 'jane@example.com', roles: ['ROLE_GRC_ANALYST'] };
const admin = { id: 2, fullName: 'Ada Admin', email: 'ada@example.com', roles: ['ROLE_ADMIN'] };

function renderApp(path = '/') {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <AuthProvider>
        <App />
      </AuthProvider>
    </MemoryRouter>,
  );
}

const signedOut = () => authService.refresh.mockRejectedValue({ status: 401, message: 'no session' });
const signedIn = (user) => {
  authService.refresh.mockResolvedValue({ accessToken: 't', user });
  authService.getMe.mockResolvedValue(user);
  accountService.getAccount.mockResolvedValue(accountFor(user));
};

describe('auth initialization and protected routes', () => {
  it('does not flash protected content while restoring the session, then redirects to login', async () => {
    let reject;
    authService.refresh.mockReturnValue(new Promise((_, r) => (reject = r)));
    renderApp('/profile');

    expect(screen.getByRole('status', { name: /restoring your session/i })).toBeInTheDocument();
    expect(screen.queryByText(/your profile/i)).not.toBeInTheDocument();
    expect(screen.queryByRole('heading', { name: 'Welcome back' })).not.toBeInTheDocument();

    reject({ status: 401 });
    expect(await screen.findByRole('heading', { name: 'Welcome back' })).toBeInTheDocument();
    expect(authService.getMe).not.toHaveBeenCalled();
  });

  it('restores an existing session and opens Settings (old /profile links redirect there)', async () => {
    signedIn(member);
    renderApp('/profile');
    expect(await screen.findByText('Jane Doe', { selector: '#profile-name' })).toBeInTheDocument();
    expect(screen.getByText('jane@example.com', { selector: '#profile-email' })).toBeInTheDocument();
    expect(screen.getByText('GRC Analyst', { selector: '#profile-roles' })).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Settings' })).toBeInTheDocument();
    expect(accountService.getAccount).toHaveBeenCalled();
  });

  it('redirects signed-in users away from login to the dashboard (no redirect loop)', async () => {
    signedIn(member);
    renderApp('/login');
    expect(await screen.findByRole('heading', { name: 'Security Dashboard' })).toBeInTheDocument();
  });

  it('renders the public landing page at the root path', async () => {
    signedIn(member);
    renderApp('/');
    expect(await screen.findByRole('heading', { name: /see the risk\. know your next move\./i })).toBeInTheDocument();
  });

  it('keeps FAQ answers closed until selected and lets each question toggle independently', async () => {
    signedIn(member);
    renderApp('/');

    const firstQuestion = await screen.findByText('Who is TRUVIA for?');
    const firstAnswer = firstQuestion.closest('details');
    const secondAnswer = screen.getByText('Does TRUVIA perform active security scans?').closest('details');

    expect(firstAnswer).not.toHaveAttribute('open');
    expect(secondAnswer).not.toHaveAttribute('open');

    await userEvent.click(firstQuestion);
    expect(firstAnswer).toHaveAttribute('open');
    expect(secondAnswer).not.toHaveAttribute('open');

    await userEvent.click(firstQuestion);
    expect(firstAnswer).not.toHaveAttribute('open');
  });

  it('unknown routes render 404', async () => {
    signedOut();
    renderApp('/nope');
    expect(await screen.findByText(/page not found/i)).toBeInTheDocument();
  });

  it('shows a retryable error state when the profile cannot be loaded', async () => {
    authService.refresh.mockResolvedValue({ accessToken: 't', user: member });
    accountService.getAccount.mockRejectedValueOnce({ status: 500, message: 'boom' });
    accountService.getAccount.mockResolvedValueOnce(accountFor(member));
    renderApp('/settings');
    expect(await screen.findByRole('alert')).toHaveTextContent('boom');
    await userEvent.click(screen.getByRole('button', { name: /try again/i }));
    expect(await screen.findByText('Jane Doe', { selector: '#profile-name' })).toBeInTheDocument();
  });
});

describe('role-aware navigation', () => {
  it('hides the admin link and shows Access denied for non-admins', async () => {
    signedIn(member);
    renderApp('/admin');
    expect(await screen.findByRole('heading', { name: /access denied/i })).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: /users & access/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('heading', { name: 'User Management' })).not.toBeInTheDocument();
  });

});

describe('logout and session expiry', () => {
  it('logout clears the session and tells the user it was revoked on the server', async () => {
    signedIn(member);
    authService.logout.mockResolvedValue({ serverRevoked: true });
    renderApp('/settings');
    await userEvent.click(await screen.findByRole('button', { name: /sign out/i }));
    const dialog = await screen.findByRole('alertdialog', { name: 'Confirm Sign Out' });
    expect(authService.logout).not.toHaveBeenCalled();
    await userEvent.click(within(dialog).getByRole('button', { name: 'Sign Out' }));
    expect(await screen.findByRole('heading', { name: 'Welcome back' })).toBeInTheDocument();
    expect(screen.getByText(/you have been signed out/i)).toBeInTheDocument();
  });

  it('logout is honest when the server could not be reached', async () => {
    signedIn(member);
    authService.logout.mockResolvedValue({ serverRevoked: false });
    renderApp('/settings');
    await userEvent.click(await screen.findByRole('button', { name: /sign out/i }));
    const dialog = await screen.findByRole('alertdialog', { name: 'Confirm Sign Out' });
    expect(authService.logout).not.toHaveBeenCalled();
    await userEvent.click(within(dialog).getByRole('button', { name: 'Sign Out' }));
    expect(await screen.findByText(/could not confirm the server session was revoked/i)).toBeInTheDocument();
  });

  it('redirects to login with an expiry notice when the API client reports session expiry', async () => {
    signedIn(member);
    renderApp('/settings');
    await screen.findByText('Jane Doe', { selector: '#profile-name' });

    // Exactly what the API client calls after a refresh is rejected while signed in.
    act(() => notifySessionExpired());

    expect(await screen.findByRole('heading', { name: 'Welcome back' })).toBeInTheDocument();
    expect(screen.getByText(/your session has expired/i)).toBeInTheDocument();
    expect(screen.queryByText('Jane Doe', { selector: '#profile-name' })).not.toBeInTheDocument();
  });
});

describe('top-bar menus', () => {
  it('signing out can be cancelled from the confirmation dialog', async () => {
    signedIn(member);
    renderApp('/dashboard');
    await userEvent.click(await screen.findByRole('button', { name: /sign out/i }));
    const dialog = await screen.findByRole('alertdialog', { name: 'Confirm Sign Out' });
    expect(within(dialog).getByText('jane@example.com')).toBeInTheDocument();
    expect(within(dialog).getByText('GRC Analyst')).toBeInTheDocument();
    await userEvent.click(within(dialog).getByRole('button', { name: 'Cancel' }));
    expect(screen.queryByRole('alertdialog')).not.toBeInTheDocument();
    expect(authService.logout).not.toHaveBeenCalled();
  });

  it('shows the notification inbox with an unread count and marks everything read', async () => {
    signedIn(member);
    accountService.getNotifications.mockResolvedValue({
      unread: 1,
      items: [
        { id: 7, category: 'CRITICAL_RISK', title: 'RSK-002 registered as Critical', body: 'Ransomware on backups.', tag: 'RSK-002', link: '/risks?q=RSK-002&status=ALL', createdAt: new Date().toISOString(), read: false },
        { id: 6, category: 'SUPPORT', title: 'Support replied to ticket #3', body: 'Heat map empty', tag: '#3', link: '/support', createdAt: new Date().toISOString(), read: true },
      ],
    });
    renderApp('/dashboard');
    await userEvent.click(await screen.findByRole('button', { name: 'Notifications, 1 unread' }));
    const panel = screen.getByRole('dialog', { name: 'Notifications' });
    expect(within(panel).getByText('1 New')).toBeInTheDocument();
    expect(within(panel).getByText('RSK-002 registered as Critical')).toBeInTheDocument();
    expect(within(panel).getByText('RSK-002')).toHaveClass('mx-tag--bad');

    accountService.markAllRead.mockResolvedValue({ unread: 0, items: [] });
    await userEvent.click(within(panel).getByRole('button', { name: 'Mark all as read' }));
    expect(accountService.markAllRead).toHaveBeenCalled();
    expect(await within(panel).findByText(/all caught up/i)).toBeInTheDocument();
  });

  it('shows the account card with the session length and a link to the profile', async () => {
    signedIn(member);
    renderApp('/dashboard');
    await userEvent.click(await screen.findByRole('button', { name: 'Your account' }));
    const card = screen.getByRole('dialog', { name: 'Your account' });
    expect(within(card).getByText('Jane Doe')).toBeInTheDocument();
    expect(await within(card).findByText('Session: 4h 12m')).toBeInTheDocument();
    await userEvent.click(within(card).getByRole('link', { name: 'View my profile' }));
    expect(await screen.findByRole('heading', { name: 'Settings' })).toBeInTheDocument();
  });
});
