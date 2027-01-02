import { http } from './apiClient';

export const COMPLIANCE_READ_ROLES = ['ROLE_ADMIN', 'ROLE_CISO', 'ROLE_GRC_ANALYST', 'ROLE_SOC_ANALYST', 'ROLE_IT_MANAGER', 'ROLE_EXEC_MGMT'];
export const COMPLIANCE_WRITE_ROLES = ['ROLE_ADMIN', 'ROLE_CISO', 'ROLE_GRC_ANALYST'];

const clean = (p) => Object.fromEntries(Object.entries(p).filter(([, v]) => v !== '' && v != null && v !== 'ALL'));

export const getComplianceOverview = async () => (await http.get('/api/compliance/overview')).data;
export const runAiGapMapper = async () => (await http.post('/api/compliance/ai-gap-mapper/run')).data;

export const listControls = async (params = {}) => (await http.get('/api/compliance/controls', { params: clean(params) })).data;
export const getControl = async (id) => (await http.get(`/api/compliance/controls/${id}`)).data;
export const createControl = async (body) => (await http.post('/api/compliance/controls', body)).data;
export const updateControl = async (id, body) => (await http.put(`/api/compliance/controls/${id}`, body)).data;
export const escalateToCap = async (id, body = {}) => (await http.post(`/api/compliance/controls/${id}/escalate-cap`, body)).data;

export const listOpenGaps = async (params = {}) => (await http.get('/api/compliance/gaps', { params: clean(params) })).data;
export const markRemediated = async (id) => (await http.post(`/api/compliance/gaps/${id}/remediate`)).data;

export const listCrossMappings = async (params = {}) => (await http.get('/api/compliance/cross-mappings', { params: clean(params) })).data;

export const getChecklist = async () => (await http.get('/api/compliance/checklist')).data;
export const toggleChecklistItem = async (id, completed) => (await http.patch(`/api/compliance/checklist/${id}`, { completed })).data;

export const addEvidence = async (controlId, body) => (await http.post(`/api/compliance/controls/${controlId}/evidence`, body)).data;
export const uploadEvidence = async (formData) => (await http.post('/api/compliance/evidence/upload', formData, {
  headers: { 'Content-Type': 'multipart/form-data' },
})).data;

async function download(path, fallback) {
  const res = await http.get(path, { responseType: 'blob' });
  const m = /filename="([^"]+)"/.exec(res.headers?.['content-disposition'] || '');
  const url = URL.createObjectURL(res.data);
  const a = document.createElement('a');
  a.href = url;
  a.download = m ? m[1] : fallback;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}
export const downloadComplianceReport = () => download('/api/compliance/export', 'truvia-compliance-report.csv');
