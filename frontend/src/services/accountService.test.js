import { afterEach, describe, expect, it, vi } from 'vitest';

// setup.js mocks this module for page tests; here the real request is under test.
vi.unmock('./accountService');

const { http } = await import('./apiClient');
const { accountService } = await import('./accountService');

describe('accountService.uploadAvatar', () => {
  afterEach(() => {
    delete http.defaults.adapter;
  });

  it('sends the photo as multipart/form-data, not as JSON (the server answers 415 to JSON)', async () => {
    let seen;
    http.defaults.adapter = async (config) => {
      seen = config;
      return { status: 200, data: { avatarUpdatedAt: '2026-12-03T10:00:00Z' }, headers: {}, config };
    };
    const file = new File([new Uint8Array([137, 80, 78, 71])], 'me.png', { type: 'image/png' });

    await accountService.uploadAvatar(file);

    expect(String(seen.headers['Content-Type'])).toMatch(/^multipart\/form-data/);
    expect(seen.data).toBeInstanceOf(FormData);
    expect(seen.data.get('file')).toBe(file);
  });
});
