import { http } from '../services/apiClient';

export async function getSupportInfo() {
  return (await http.get('/api/support/info')).data;
}

/** channel: 'TICKET' (ticket form) or 'EMAIL' (email form). files: File[] (max 3, 25MB total). */
export async function createTicket({ subject, message, channel = 'TICKET', files = [] }) {
  const form = new FormData();
  form.append('subject', subject);
  form.append('message', message);
  form.append('channel', channel);
  files.forEach((f) => form.append('files', f));
  return (await http.post('/api/support/tickets', form, { headers: { 'Content-Type': 'multipart/form-data' } })).data;
}

export async function myTickets() {
  return (await http.get('/api/support/tickets/mine')).data;
}

export async function allTickets(status) {
  return (await http.get('/api/support/tickets', { params: status ? { status } : {} })).data;
}

export async function replyToTicket(id, body) {
  return (await http.post(`/api/support/tickets/${id}/messages`, { body })).data;
}

export async function setTicketStatus(id, status) {
  return (await http.patch(`/api/support/tickets/${id}/status`, { status })).data;
}

/** The open chat conversation, or null when none has been started. */
export async function getChat() {
  const res = await http.get('/api/support/chat');
  return res.status === 204 ? null : res.data;
}

export async function sendChat(body) {
  return (await http.post('/api/support/chat', { body })).data;
}

export async function downloadAttachment(att) {
  const res = await http.get(`/api/support/attachments/${att.id}`, { responseType: 'blob' });
  const url = URL.createObjectURL(res.data);
  const a = document.createElement('a');
  a.href = url;
  a.download = att.filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}

export const MAX_FILES = 3;
export const MAX_TOTAL_BYTES = 25 * 1024 * 1024;
export const ALLOWED_EXTENSIONS = ['png', 'jpg', 'jpeg', 'gif', 'webp', 'pdf', 'csv', 'txt', 'log', 'json', 'xml', 'zip', 'xlsx', 'docx'];
