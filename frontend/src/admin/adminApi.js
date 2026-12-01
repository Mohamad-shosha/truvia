import { http } from '../services/apiClient';

export const OPERATIONAL_ROLES = [
  'ROLE_GRC_ANALYST',
  'ROLE_SOC_ANALYST',
  'ROLE_IT_MANAGER',
  'ROLE_PENTESTER',
  'ROLE_CISO',
  'ROLE_EXEC_MGMT',
];

export async function getOverview(days = 30) {
  return (await http.get('/api/admin/overview', { params: { days } })).data;
}

export async function listConsoleUsers() {
  return (await http.get('/api/admin/console/users')).data;
}

export async function getUserDetail(id) {
  return (await http.get(`/api/admin/console/users/${id}`)).data;
}

export async function updateUser(id, body) {
  return (await http.put(`/api/admin/console/users/${id}`, body)).data;
}

export async function deleteUser(id) {
  await http.delete(`/api/admin/console/users/${id}`);
}

export async function revokeUserSession(id, sessionId) {
  await http.delete(`/api/admin/console/users/${id}/sessions/${encodeURIComponent(sessionId)}`);
}

export async function createUser(body) {
  return (await http.post('/api/admin/users', body)).data;
}

export async function setUserStatus(id, enabled) {
  return (await http.patch(`/api/admin/users/${id}/status`, { enabled })).data;
}

export async function resetUserPassword(id, newPassword) {
  return (await http.post(`/api/admin/users/${id}/reset-password`, { newPassword })).data;
}

export async function getRoleDirectory() {
  return (await http.get('/api/admin/roles')).data;
}

export async function getModuleAccess(id) {
  return (await http.get(`/api/admin/console/users/${id}/modules`)).data;
}

export async function saveModuleAccess(id, modules) {
  return (await http.put(`/api/admin/console/users/${id}/modules`, { modules })).data;
}

export async function getActivity(limit = 3) {
  return (await http.get('/api/activity', { params: { limit } })).data;
}

/** Downloads the users CSV through the authenticated client. */
export async function downloadUsersCsv() {
  const res = await http.get('/api/admin/console/users/export', { responseType: 'blob' });
  const match = /filename="([^"]+)"/.exec(res.headers?.['content-disposition'] || '');
  const url = URL.createObjectURL(res.data);
  const a = document.createElement('a');
  a.href = url;
  a.download = match ? match[1] : 'truvia-users.csv';
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}

/** Random temporary password that satisfies the policy (16 chars, letters, digits and symbols). */
export function generatePassword(length = 16) {
  const lower = 'abcdefghijkmnopqrstuvwxyz';
  const upper = 'ABCDEFGHJKLMNPQRSTUVWXYZ';
  const digits = '23456789';
  const symbols = '!#$%&*?@';
  const all = lower + upper + digits + symbols;
  const rand = (n) => {
    const buf = new Uint32Array(1);
    window.crypto.getRandomValues(buf);
    return buf[0] % n;
  };
  const chars = [lower[rand(lower.length)], upper[rand(upper.length)], digits[rand(digits.length)], symbols[rand(symbols.length)]];
  while (chars.length < length) chars.push(all[rand(all.length)]);
  for (let i = chars.length - 1; i > 0; i--) {
    const j = rand(i + 1);
    [chars[i], chars[j]] = [chars[j], chars[i]];
  }
  return chars.join('');
}
