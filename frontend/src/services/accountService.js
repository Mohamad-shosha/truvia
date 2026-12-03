import { http } from './apiClient';

/** The signed-in user's own account: Settings page, top-bar notifications and account menus. */
export const accountService = {
  async getAccount() {
    return (await http.get('/api/account')).data;
  },

  async updateAccount(body) {
    return (await http.put('/api/account', body)).data;
  },

  /** @returns {Promise<Blob|null>} null when no photo is set. */
  async getAvatar() {
    try {
      return (await http.get('/api/account/avatar', { responseType: 'blob' })).data;
    } catch (err) {
      if (err?.status === 404) return null;
      throw err;
    }
  },

  async uploadAvatar(file) {
    const form = new FormData();
    form.append('file', file);
    // The client defaults to JSON; the photo must go as multipart (axios adds the boundary).
    return (await http.put('/api/account/avatar', form, { headers: { 'Content-Type': 'multipart/form-data' } })).data;
  },

  async removeAvatar() {
    await http.delete('/api/account/avatar');
  },

  async getPreferences() {
    return (await http.get('/api/account/preferences')).data;
  },

  /** @returns {Promise<{prefs: object, saved: boolean}>} saved=false while the user still has the defaults. */
  async getPreferencesWithMeta() {
    const res = await http.get('/api/account/preferences');
    return { prefs: res.data, saved: String(res.headers?.['x-preferences-saved']) === 'true' };
  },

  async savePreferences(prefs) {
    return (await http.put('/api/account/preferences', prefs)).data;
  },

  async getNotifications(limit = 20) {
    return (await http.get('/api/notifications', { params: { limit } })).data;
  },

  async markAllRead() {
    return (await http.post('/api/notifications/read-all')).data;
  },

  async markRead(id) {
    return (await http.post(`/api/notifications/${id}/read`)).data;
  },

  async getSessions() {
    return (await http.get('/api/auth/sessions')).data;
  },

  async revokeSession(id) {
    await http.delete(`/api/auth/sessions/${encodeURIComponent(id)}`);
  },

  async revokeOtherSessions() {
    return (await http.delete('/api/auth/sessions')).data;
  },
};

/** Mirrors the server defaults so the UI renders before (or without) a saved document. */
export const DEFAULT_PREFERENCES = {
  language: 'en',
  dateFormat: 'YYYY-MM-DD',
  fontSize: 'default',
  theme: 'light',
  reduceMotion: false,
  highContrast: false,
  alerts: {
    criticalRisk: true,
    newVulnerability: true,
    compliance: true,
    aiRemediation: true,
    desktopPush: false,
    audioCues: false,
    badgeCounts: true,
    weeklySummary: true,
    incidentEmail: true,
    boardReport: true,
    pentestDigest: true,
  },
  quietHours: { enabled: false, from: '22:00', to: '07:00' },
  ai: { responseLength: 'balanced', tone: 'professional', showRemediation: true, autoScroll: true, autoSummarize: true },
};

/** Defaults overlaid with whatever the server returned (tolerates missing nested objects). */
export function withDefaults(p = {}) {
  return {
    ...DEFAULT_PREFERENCES,
    ...p,
    alerts: { ...DEFAULT_PREFERENCES.alerts, ...(p.alerts || {}) },
    quietHours: { ...DEFAULT_PREFERENCES.quietHours, ...(p.quietHours || {}) },
    ai: { ...DEFAULT_PREFERENCES.ai, ...(p.ai || {}) },
  };
}
