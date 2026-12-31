import { http } from './apiClient';

export const ASSET_READ_ROLES = ['ROLE_ADMIN','ROLE_CISO','ROLE_GRC_ANALYST','ROLE_SOC_ANALYST','ROLE_PENTESTER','ROLE_IT_MANAGER','ROLE_EXEC_MGMT'];
export const ASSET_WRITE_ROLES = ['ROLE_ADMIN','ROLE_CISO','ROLE_GRC_ANALYST','ROLE_IT_MANAGER'];
const clean=(p)=>Object.fromEntries(Object.entries(p).filter(([,v])=>v!==''&&v!=null));
export const getAssetOverview=async()=>(await http.get('/api/assets/overview')).data;
export const listAssets=async(params={})=>(await http.get('/api/assets',{params:clean(params)})).data;
export const getAsset=async(id)=>(await http.get(`/api/assets/${id}`)).data;
export const createAsset=async(body)=>(await http.post('/api/assets',body)).data;
export const updateAsset=async(id,body)=>(await http.put(`/api/assets/${id}`,body)).data;
export const deleteAsset=async(id)=>{await http.delete(`/api/assets/${id}`);};
export const attestAsset=async(id)=>(await http.post(`/api/assets/${id}/attest`)).data;
export const listBusinessServices=async(params={})=>(await http.get('/api/business-services',{params:clean(params)})).data;
export const createBusinessService=async(body)=>(await http.post('/api/business-services',body)).data;
export const listDependencies=async(params={})=>(await http.get('/api/assets/dependencies',{params:clean(params)})).data;
export const listExposure=async(params={})=>(await http.get('/api/assets/exposure',{params:clean(params)})).data;
export const getGovernance=async()=>(await http.get('/api/assets/governance')).data;
export async function downloadAssetCsv(){const res=await http.get('/api/assets/export',{responseType:'blob'});const m=/filename="([^"]+)"/.exec(res.headers?.['content-disposition']||'');const url=URL.createObjectURL(res.data);const a=document.createElement('a');a.href=url;a.download=m?m[1]:'truvia-asset-inventory.csv';document.body.appendChild(a);a.click();a.remove();URL.revokeObjectURL(url);}
