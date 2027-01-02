import { http } from './apiClient';

export const CROSS_READ_ROLES = ['ROLE_ADMIN', 'ROLE_CISO', 'ROLE_GRC_ANALYST', 'ROLE_SOC_ANALYST', 'ROLE_IT_MANAGER', 'ROLE_EXEC_MGMT'];
export const CROSS_WRITE_ROLES = ['ROLE_ADMIN', 'ROLE_CISO', 'ROLE_GRC_ANALYST'];

const clean = (p) => Object.fromEntries(Object.entries(p).filter(([, v]) => v !== '' && v != null && v !== 'ALL'));

export const getCrossOverview = async () => (await http.get('/api/cross-framework/overview')).data;
export const listUcms = async (params = {}) => (await http.get('/api/cross-framework/ucms', { params: clean(params) })).data;
export const getUcm = async (id) => (await http.get(`/api/cross-framework/ucms/${id}`)).data;
export const createUcm = async (body) => (await http.post('/api/cross-framework/ucms', body)).data;
export const updateUcm = async (id, body) => (await http.put(`/api/cross-framework/ucms/${id}`, body)).data;
export const compareFrameworks = async (source, target) => (await http.get('/api/cross-framework/cross-walk', { params: { source, target } })).data;
export const listSharedEvidence = async () => (await http.get('/api/cross-framework/evidence')).data;
export const verifyEvidence = async (id) => (await http.post(`/api/cross-framework/evidence/${id}/verify`)).data;
export const listCascades = async () => (await http.get('/api/cross-framework/cascades')).data;
export const analyzeOverlap = async (body) => (await http.post('/api/cross-framework/ai-harmonizer/analyze', body)).data;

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
export const downloadCrossWalk = () => download('/api/cross-framework/export', 'truvia-cross-framework-ucm.csv');
