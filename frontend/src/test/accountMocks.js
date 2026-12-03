import { vi } from 'vitest';

/** Profile returned by GET /api/account for a user from the tests. */
export function accountFor(user, extra = {}) {
  const [firstName, ...rest] = user.fullName.split(' ');
  return {
    id: user.id,
    fullName: user.fullName,
    firstName,
    lastName: rest.join(' '),
    email: user.email,
    roles: user.roles,
    phone: null,
    country: null,
    birthday: null,
    gender: null,
    passwordChangedAt: '2026-10-22T10:00:00Z',
    lastLoginAt: null,
    createdAt: '2026-01-01T00:00:00Z',
    avatarUpdatedAt: null,
    ...extra,
  };
}

/** A fresh accountService mock: empty inbox, defaults for preferences, no photo, one current session. */
export function makeAccountService() {
  return {
    getAccount: vi.fn().mockRejectedValue({ status: 500, message: 'not mocked' }),
    updateAccount: vi.fn(async (body) => ({ ...body })),
    getAvatar: vi.fn().mockResolvedValue(null),
    uploadAvatar: vi.fn(),
    removeAvatar: vi.fn().mockResolvedValue(undefined),
    getPreferences: vi.fn().mockResolvedValue({}),
    getPreferencesWithMeta: vi.fn().mockResolvedValue({ prefs: {}, saved: false }),
    savePreferences: vi.fn(async (p) => p),
    getNotifications: vi.fn().mockResolvedValue({ unread: 0, items: [] }),
    markAllRead: vi.fn().mockResolvedValue({ unread: 0, items: [] }),
    markRead: vi.fn().mockResolvedValue({ unread: 0, items: [] }),
    getSessions: vi.fn().mockResolvedValue([
      { id: 'fam-1', startedAt: new Date(Date.now() - 252 * 60000).toISOString(), lastActiveAt: new Date().toISOString(), current: true, device: 'Windows PC', browser: 'Chrome 124.0', ipAddress: '192.0.2.45' },
    ]),
    revokeSession: vi.fn().mockResolvedValue(undefined),
    revokeOtherSessions: vi.fn().mockResolvedValue({ revoked: 0 }),
  };
}

/** Factory for vi.mock('../services/accountService', ...) keeping the real helpers (withDefaults, defaults). */
export async function accountServiceModule(importOriginal) {
  const actual = await importOriginal();
  return { ...actual, accountService: makeAccountService() };
}
