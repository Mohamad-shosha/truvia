import { describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import App from '../App';
import { AuthProvider } from '../context/AuthContext';
import { authService } from '../services/authService';
import { accountService } from '../services/accountService';
import { accountFor } from './accountMocks';
import { inQuietHours } from '../components/TopbarMenus';
import { passwordStrength, sessionLength } from '../settings/shared';
import { formatDay } from '../utils/format';

vi.mock('../services/authService', () => ({
  authService: { login: vi.fn(), getMe: vi.fn(), refresh: vi.fn(), logout: vi.fn(), changePassword: vi.fn() },
}));
vi.mock('../services/riskService', async () => (await import('./dashboardMocks')).riskServiceMock());
vi.mock('../services/dashboardService', async () => (await import('./dashboardMocks')).dashboardServiceMock());

const member = { id: 1, fullName: 'Mohand Gamal', email: 'mohand@example.com', roles: ['ROLE_GRC_ANALYST'] };

function renderSettings(path = '/settings', account = accountFor(member, { phone: '+1 (555) 492-8819', country: 'Egypt', gender: 'Male', birthday: '1988-03-14' })) {
  authService.refresh.mockResolvedValue({ accessToken: 't', user: member });
  authService.getMe.mockResolvedValue(member);
  accountService.getAccount.mockResolvedValue(account);
  return render(
    <MemoryRouter initialEntries={[path]}>
      <AuthProvider>
        <App />
      </AuthProvider>
    </MemoryRouter>,
  );
}

describe('Settings → Profile', () => {
  it('shows the profile and saves edited fields with Save Changes', async () => {
    renderSettings();
    expect(await screen.findByText('Mohand Gamal', { selector: '#profile-name' })).toBeInTheDocument();
    expect(screen.getByText('Verified Enterprise User')).toBeInTheDocument();
    expect(screen.getByLabelText('First Name')).toHaveValue('Mohand');
    expect(screen.getByLabelText('Country')).toHaveValue('Egypt');
    expect(screen.getByText('mohand@example.com', { selector: '#profile-email' })).toBeInTheDocument();

    const save = screen.getByRole('button', { name: 'Save Changes' });
    expect(save).toBeDisabled();

    accountService.updateAccount.mockImplementation(async (body) => accountFor({ ...member, fullName: `${body.firstName} ${body.lastName}` }, body));
    const last = screen.getByLabelText('Last Name');
    await userEvent.clear(last);
    await userEvent.type(last, 'Saleh');
    expect(save).toBeEnabled();
    await userEvent.click(save);

    expect(accountService.updateAccount).toHaveBeenCalledWith({
      firstName: 'Mohand',
      lastName: 'Saleh',
      phone: '+1 (555) 492-8819',
      country: 'Egypt',
      birthday: '1988-03-14',
      gender: 'Male',
    });
    expect(await screen.findByText('Your changes have been saved.')).toBeInTheDocument();
    expect(screen.getByText('Mohand Saleh', { selector: '#profile-name' })).toBeInTheDocument();
    expect(save).toBeDisabled();
  });

  it('blocks saving an empty first name', async () => {
    renderSettings();
    const first = await screen.findByLabelText('First Name');
    await userEvent.clear(first);
    await userEvent.click(screen.getByRole('button', { name: 'Save Changes' }));
    expect(await screen.findByText('First name is required')).toBeInTheDocument();
    expect(accountService.updateAccount).not.toHaveBeenCalled();
  });

  it('uploads and removes the profile photo', async () => {
    globalThis.URL.createObjectURL = vi.fn(() => 'blob:photo');
    globalThis.URL.revokeObjectURL = vi.fn();
    renderSettings();
    await screen.findByText('Mohand Gamal', { selector: '#profile-name' });
    expect(screen.getByRole('button', { name: 'Remove Photo' })).toBeDisabled();

    accountService.uploadAvatar.mockResolvedValue(accountFor(member, { avatarUpdatedAt: '2026-12-03T10:00:00Z' }));
    const file = new File([new Uint8Array([137, 80, 78, 71])], 'me.png', { type: 'image/png' });
    await userEvent.upload(screen.getByLabelText('Choose a profile photo'), file);
    expect(accountService.uploadAvatar).toHaveBeenCalledWith(file);
    expect(await screen.findByAltText('Your profile photo')).toHaveAttribute('src', 'blob:photo');

    await userEvent.click(screen.getByRole('button', { name: 'Remove Photo' }));
    expect(accountService.removeAvatar).toHaveBeenCalled();
    await waitFor(() => expect(screen.queryByAltText('Your profile photo')).not.toBeInTheDocument());
  });

  it('rejects a photo that is not an image before uploading', async () => {
    renderSettings();
    await screen.findByText('Mohand Gamal', { selector: '#profile-name' });
    const file = new File(['x'], 'notes.txt', { type: 'text/plain' });
    await userEvent.upload(screen.getByLabelText('Choose a profile photo'), file, { applyAccept: false });
    expect(await screen.findByText('Use a PNG, JPEG or WebP image.')).toBeInTheDocument();
    expect(accountService.uploadAvatar).not.toHaveBeenCalled();
  });

  it('"Change" on the password row opens the Security tab', async () => {
    renderSettings();
    await screen.findByText('Last changed', { exact: false });
    await userEvent.click(screen.getByRole('button', { name: 'Change' }));
    expect(await screen.findByRole('heading', { name: 'Change Password' })).toBeInTheDocument();
  });
});

describe('Settings → Security', () => {
  it('changes the password with validation and a strength meter', async () => {
    authService.changePassword.mockResolvedValue({ message: 'Password changed successfully' });
    renderSettings('/settings?tab=security');
    await screen.findByRole('heading', { name: 'Change Password' });

    await userEvent.click(screen.getByRole('button', { name: 'Update Password' }));
    expect(screen.getByText('Current password is required')).toBeInTheDocument();
    expect(authService.changePassword).not.toHaveBeenCalled();

    await userEvent.type(screen.getByLabelText('Current Password'), 'Old-Password-1');
    await userEvent.type(screen.getByLabelText('New Password'), 'New-Secret-Pass-2');
    expect(screen.getByText(/bits entropy/)).toBeInTheDocument();
    await userEvent.type(screen.getByLabelText('Confirm New Password'), 'New-Secret-Pass-2');
    await userEvent.click(screen.getByRole('button', { name: 'Update Password' }));

    expect(authService.changePassword).toHaveBeenCalledWith({ currentPassword: 'Old-Password-1', newPassword: 'New-Secret-Pass-2' });
    expect(await screen.findByText(/password updated/i)).toBeInTheDocument();
  });

  it('lists active sessions and signs out another one', async () => {
    accountService.getSessions.mockResolvedValue([
      { id: 'a', startedAt: '2026-12-03T08:00:00Z', lastActiveAt: '2026-12-03T10:00:00Z', current: true, device: 'Windows PC', browser: 'Chrome 124.0', ipAddress: '192.0.2.45' },
      { id: 'b', startedAt: '2026-12-02T08:00:00Z', lastActiveAt: '2026-12-02T09:00:00Z', current: false, device: 'iPhone', browser: 'Safari 17.1', ipAddress: '198.51.100.7' },
    ]);
    renderSettings('/settings?tab=security');
    expect(await screen.findByText('Current Active')).toBeInTheDocument();
    expect(screen.getByText('iPhone')).toBeInTheDocument();
    const row = screen.getByText('iPhone').closest('.st-session');
    await userEvent.click(within(row).getByRole('button', { name: 'Log out' }));
    expect(accountService.revokeSession).toHaveBeenCalledWith('b');
    expect(screen.getByRole('switch', { name: 'Two-factor authentication' })).toBeDisabled();
  });
});

describe('Settings → Preferences, Notifications, AI', () => {
  it('saves preferences and applies theme, font size and motion to the page', async () => {
    renderSettings('/settings?tab=preferences');
    await screen.findByRole('heading', { name: 'Theme' });
    await waitFor(() => expect(accountService.getPreferencesWithMeta).toHaveBeenCalled());

    await userEvent.click(screen.getByRole('radio', { name: /dark mode/i }));
    await userEvent.selectOptions(screen.getByLabelText('Font Size'), 'large');
    await userEvent.selectOptions(screen.getByLabelText('Date Format'), 'DD/MM/YYYY');
    await userEvent.click(screen.getByRole('switch', { name: 'Reduce motion' }));
    await userEvent.click(screen.getByRole('button', { name: 'Save Changes' }));

    await waitFor(() => expect(accountService.savePreferences).toHaveBeenCalled());
    const saved = accountService.savePreferences.mock.calls[0][0];
    expect(saved).toMatchObject({ theme: 'dark', fontSize: 'large', dateFormat: 'DD/MM/YYYY', reduceMotion: true });
    expect(document.documentElement.dataset.theme).toBe('dark');
    expect(document.documentElement.classList.contains('fs-large')).toBe(true);
    expect(document.documentElement.classList.contains('reduce-motion')).toBe(true);
    document.documentElement.dataset.theme = 'light';
  });

  it('keeps unsaved edits across tabs and saves notification and AI switches together', async () => {
    renderSettings('/settings?tab=notifications');
    await screen.findByRole('heading', { name: 'In-App Alerts' });
    await userEvent.click(screen.getByRole('switch', { name: 'Critical Risk Alerts' }));
    await userEvent.click(screen.getByRole('switch', { name: 'Enable quiet hours' }));
    expect(screen.getByLabelText('From')).toBeEnabled();

    await userEvent.click(screen.getByRole('tab', { name: 'AI Assistant' }));
    await userEvent.selectOptions(await screen.findByLabelText('AI Tone'), 'technical');
    expect(screen.getByRole('button', { name: /clear chat history/i })).toBeDisabled();
    await userEvent.click(screen.getByRole('button', { name: 'Save Changes' }));

    await waitFor(() => expect(accountService.savePreferences).toHaveBeenCalled());
    const saved = accountService.savePreferences.mock.calls[0][0];
    expect(saved.alerts.criticalRisk).toBe(false);
    expect(saved.quietHours.enabled).toBe(true);
    expect(saved.ai.tone).toBe('technical');
  });

  it('reports a failed save and keeps the edits', async () => {
    accountService.savePreferences.mockRejectedValueOnce({ status: 400, message: 'Theme must be light, dark or system' });
    renderSettings('/settings?tab=ai');
    await userEvent.click(await screen.findByRole('switch', { name: 'Auto-scroll to latest' }));
    await userEvent.click(screen.getByRole('button', { name: 'Save Changes' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Theme must be light, dark or system');
    expect(screen.getByRole('button', { name: 'Save Changes' })).toBeEnabled();
  });
});

describe('settings helpers', () => {
  it('detects quiet hours across midnight', () => {
    const q = { enabled: true, from: '22:00', to: '07:00' };
    expect(inQuietHours(q, new Date(2026, 0, 1, 23, 30))).toBe(true);
    expect(inQuietHours(q, new Date(2026, 0, 1, 6, 59))).toBe(true);
    expect(inQuietHours(q, new Date(2026, 0, 1, 12, 0))).toBe(false);
    expect(inQuietHours({ ...q, enabled: false }, new Date(2026, 0, 1, 23, 30))).toBe(false);
  });

  it('formats session length, password strength and dates', () => {
    const now = Date.parse('2026-12-03T12:00:00Z');
    expect(sessionLength('2026-12-03T07:48:00Z', now)).toBe('4h 12m');
    expect(sessionLength('2026-12-03T11:15:00Z', now)).toBe('45m');
    expect(passwordStrength('abc').level).toBe('weak');
    expect(passwordStrength('New-Secret-Pass-2').level).toBe('strong');
    const d = new Date(2026, 9, 24);
    expect(formatDay(d, 'YYYY-MM-DD')).toBe('2026-10-24');
    expect(formatDay(d, 'DD/MM/YYYY')).toBe('24/10/2026');
    expect(formatDay(d, 'MM/DD/YYYY')).toBe('10/24/2026');
    expect(formatDay(d, 'MMM D, YYYY')).toBe('Oct 24, 2026');
  });
});
