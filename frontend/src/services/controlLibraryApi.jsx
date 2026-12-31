import { http } from './apiClient';
export const CONTROL_READ_ROLES = ['ROLE_ADMIN','ROLE_CISO','ROLE_GRC_ANALYST','ROLE_SOC_ANALYST','ROLE_IT_MANAGER','ROLE_EXEC_MGMT'];
export const CONTROL_WRITE_ROLES = ['ROLE_ADMIN','ROLE_CISO','ROLE_GRC_ANALYST'];
const clean=(p)=>Object.fromEntries(Object.entries(p).filter(([,v])=>v!==''&&v!=null&&v!=='ALL'));
export const getControlOverview=async()=>(await http.get('/api/control-library/overview')).data;
export const listControls=async(p={})=>(await http.get('/api/control-library/controls',{params:clean(p)})).data;
export const getControl=async(id)=>(await http.get(`/api/control-library/controls/${id}`)).data;
export const createControl=async(b)=>(await http.post('/api/control-library/controls',b)).data;
export const toggleApplicability=async(id,b)=>(await http.patch(`/api/control-library/controls/${id}/applicability`,b)).data;
export const attachEvidence=async(id,b)=>(await http.post(`/api/control-library/controls/${id}/evidence`,b)).data;
export const listSoa=async(p={})=>(await http.get('/api/control-library/soa',{params:clean(p)})).data;
export const getSoaSummary=async()=>(await http.get('/api/control-library/soa/summary')).data;
export const listCrossRows=async(p={})=>(await http.get('/api/control-library/cross-framework',{params:clean(p)})).data;
export const listAttributes=async(p={})=>(await http.get('/api/control-library/attributes',{params:clean(p)})).data;
async function download(path,fallback){const r=await http.get(path,{responseType:'blob'});const m=/filename="([^"]+)"/.exec(r.headers?.['content-disposition']||'');const u=URL.createObjectURL(r.data);const a=document.createElement('a');a.href=u;a.download=m?m[1]:fallback;document.body.appendChild(a);a.click();a.remove();URL.revokeObjectURL(u);}
export const downloadCatalog=()=>download('/api/control-library/export','truvia-control-library.csv');
export const downloadSoa=()=>download('/api/control-library/soa/export','truvia-iso27001-soa.csv');
export const updateControl=async(id,b)=>(await http.put(`/api/control-library/controls/${id}`,b)).data;
export const createControlCap=async(id,b={})=>(await http.post(`/api/control-library/controls/${id}/cap`,b)).data;
