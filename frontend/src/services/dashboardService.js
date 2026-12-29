import { http } from './apiClient';

/** Personal workspace of the signed-in user (any role). */
export async function getMyDashboard() {
  const res = await http.get('/api/dashboard/me');
  return res.data;
}

/** Platform overview (ROLE_ADMIN only). */
export async function getAdminDashboard() {
  const res = await http.get('/api/admin/dashboard');
  return res.data;
}

/** Security team composition (ROLE_CISO or ROLE_ADMIN). */
export async function getTeam() {
  const res = await http.get('/api/dashboard/team');
  return res.data;
}

/** Unified risk, compliance, control, recommendation and activity overview. */
export async function getExecutiveDashboard(days = 30) {
  const res = await http.get('/api/dashboard/executive', { params: { days } });
  return res.data;
}

/** Returns the configured 5x5 risk matrix thresholds and projected cells. */
export async function getRiskMatrix() {
  const res = await http.get('/api/dashboard/risk-matrix');
  return res.data;
}

/** Updates matrix thresholds; the server validates contiguous coverage of scores 1..25. */
export async function updateRiskMatrix(body) {
  const res = await http.put('/api/dashboard/risk-matrix', body);
  return res.data;
}

/** Lists recommendations, optionally filtered by their backend status. */
export async function getDashboardRecommendations(status) {
  const res = await http.get('/api/dashboard/recommendations', status ? { params: { status } } : undefined);
  return res.data;
}

/** Generates fresh recommendations from the current GRC data. */
export async function generateDashboardRecommendations() {
  const res = await http.post('/api/dashboard/recommendations/generate');
  return res.data;
}

/** Applies one recommendation and records the action in recent activity. */
export async function applyDashboardRecommendation(id) {
  const res = await http.post(`/api/dashboard/recommendations/${encodeURIComponent(id)}/apply`);
  return res.data;
}

/** Dismisses one recommendation. */
export async function dismissDashboardRecommendation(id) {
  const res = await http.post(`/api/dashboard/recommendations/${encodeURIComponent(id)}/dismiss`);
  return res.data;
}

/** Downloads the executive dashboard CSV through the authenticated client. */
export async function downloadExecutiveDashboardCsv(days = 30) {
  const res = await http.get('/api/dashboard/executive/export', { params: { days }, responseType: 'blob' });
  const match = /filename="([^"]+)"/.exec(res.headers?.['content-disposition'] || '');
  const url = URL.createObjectURL(res.data);
  const a = document.createElement('a');
  a.href = url;
  a.download = match ? match[1] : 'truvia-executive-dashboard.csv';
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}

/** Active sessions of the signed-in user, newest first; `current` marks this browser. */
export async function listSessions() {
  const res = await http.get('/api/auth/sessions');
  return res.data;
}

/** Signs out one of the user's own sessions. */
export async function revokeSession(sessionId) {
  await http.delete(`/api/auth/sessions/${encodeURIComponent(sessionId)}`);
}

/** Signs out every session except this one. @returns {Promise<number>} number revoked */
export async function revokeOtherSessions() {
  const res = await http.delete('/api/auth/sessions');
  return res.data.revoked;
}
