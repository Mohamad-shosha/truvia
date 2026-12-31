import { http } from './apiClient';

export const CLEVEL_READ_ROLES = ['ROLE_ADMIN','ROLE_CISO','ROLE_EXEC_MGMT','ROLE_GRC_ANALYST'];
export const CLEVEL_WRITE_ROLES = ['ROLE_ADMIN','ROLE_CISO','ROLE_EXEC_MGMT'];
const clean=(p)=>Object.fromEntries(Object.entries(p).filter(([,v])=>v!==''&&v!=null&&v!=='ALL'));
export const getCLevelOverview=async(params={})=>(await http.get('/api/c-level/overview',{params:clean(params)})).data;
export const getQuadrant=async(params={})=>(await http.get('/api/c-level/heatmap/quadrant',{params:clean(params)})).data;
export const generateAiBriefing=async(params={})=>(await http.post('/api/c-level/ai-briefing',null,{params:clean(params)})).data;
export const listCLevelServices=async(params={})=>(await http.get('/api/c-level/services',{params:clean(params)})).data;
export const getCLevelService=async(id)=>(await http.get(`/api/c-level/services/${id}`)).data;
export const authorizeMitigation=async(id)=>(await http.post(`/api/c-level/services/${id}/authorize-mitigation`)).data;
export const listRegulatoryPosture=async()=>(await http.get('/api/c-level/regulatory-posture')).data;
export const listConvergence=async()=>(await http.get('/api/c-level/convergence')).data;
export const listApprovals=async(params={})=>(await http.get('/api/c-level/approvals',{params:clean(params)})).data;
export const approveDecision=async(id)=>(await http.post(`/api/c-level/approvals/${id}/approve`)).data;
export const requestReview=async(id)=>(await http.post(`/api/c-level/approvals/${id}/request-review`,{})).data;
async function download(path,fallback){const res=await http.get(path,{responseType:'blob'});const m=/filename="([^"]+)"/.exec(res.headers?.['content-disposition']||'');const url=URL.createObjectURL(res.data);const a=document.createElement('a');a.href=url;a.download=m?m[1]:fallback;document.body.appendChild(a);a.click();a.remove();URL.revokeObjectURL(url);}
export const downloadBoardPack=(params={})=>{const q=new URLSearchParams(clean(params)).toString();return download(`/api/c-level/export${q?`?${q}`:''}`,'truvia-c-level-board-pack.csv');};
export const downloadServiceBrief=(id)=>download(`/api/c-level/services/${id}/brief`,`executive-risk-brief-${id}.md`);
