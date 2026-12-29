import { http } from './apiClient';

const clean = (params) => Object.fromEntries(Object.entries(params).filter(([, v]) => v !== '' && v != null));

export async function getRiskRegister(params = {}) {
  return (await http.get('/api/risks/register', { params: clean(params) })).data;
}

export async function getRiskDetail(id) {
  return (await http.get(`/api/risks/${id}/detail`)).data;
}

export async function getAiCorrelation() {
  return (await http.get('/api/risks/ai-correlation')).data;
}

export async function resolveRisk(id) {
  return (await http.post(`/api/risks/${id}/resolve`)).data;
}

export async function assignRisk(id, body) {
  return (await http.patch(`/api/risks/${id}/assign`, body)).data;
}

export async function addRiskComment(id, body) {
  return (await http.post(`/api/risks/${id}/comments`, { body })).data;
}
