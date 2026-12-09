/* Local preview + provider proxy. Keep KAKAO_REST_API_KEY on the server only. */
import http from 'node:http';
import {createReadStream} from 'node:fs';
import {pathToFileURL} from 'node:url';
import {communityHandler} from './community.mjs';

export async function nearby(params,{apiKey=process.env.KAKAO_REST_API_KEY,fetchImpl=fetch}={}){
 const query=(params.get('query')||'').trim(),lat=Number(params.get('lat')),lng=Number(params.get('lng')),category=params.get('category')||'';
 if(!query||query.length>80||!params.get('lat')?.trim()||!params.get('lng')?.trim()||!Number.isFinite(lat)||!Number.isFinite(lng)||Math.abs(lat)>90||Math.abs(lng)>180||!['','PM9','BK9','FD6','HP8','SW8'].includes(category))return {status:400,body:{code:'invalid_request'}};
 if(!apiKey)return {status:503,body:{code:'provider_not_configured'}};
 const url=new URL('https://dapi.kakao.com/v2/local/search/keyword.json');url.search=new URLSearchParams({query,x:String(lng),y:String(lat),radius:'20000',sort:'distance',size:'15',...(category?{category_group_code:category}:{})});
 try{
  const response=await fetchImpl(url,{headers:{Authorization:`KakaoAK ${apiKey}`},signal:AbortSignal.timeout(12000)});
  if(!response.ok)return {status:response.status===429?429:502,body:{code:response.status===429?'provider_limit':'provider_unavailable'}};
  const data=await response.json();if(!Array.isArray(data.documents))throw Error('Invalid provider response');
  const places=data.documents.map(p=>({id:String(p.id),name:p.place_name,address:p.road_address_name||p.address_name||'',phone:p.phone||'',lat:Number(p.y),lng:Number(p.x),distance:Number(p.distance)})).filter(p=>p.name&&Number.isFinite(p.lat)&&Number.isFinite(p.lng)&&Number.isFinite(p.distance)&&p.distance>=0&&p.distance<=20000&&Math.abs(p.lat)<=90&&Math.abs(p.lng)<=180).sort((a,b)=>a.distance-b.distance);
  return {status:200,body:{places}};
 }catch{return {status:502,body:{code:'provider_unavailable'}};}
}

// TMAP's official App Invoke URLs require an AppKey; never invent a working connection.
export function tmapLink(params,appKey){
 const kind=params.get('kind'),name=(params.get('name')||'').trim();
 if(!['search','route'].includes(kind)||!name||name.length>100)return {status:400};
 const target=new URL('https://apis.openapi.sk.com/tmap/app/'+(kind==='route'?'routes':'poi'));
 target.searchParams.set('appKey',appKey||'');
 if(kind==='route'){
  const lat=Number(params.get('lat')),lng=Number(params.get('lng'));
  if(!params.get('lat')?.trim()||!params.get('lng')?.trim()||!Number.isFinite(lat)||!Number.isFinite(lng)||Math.abs(lat)>90||Math.abs(lng)>180)return {status:400};
  target.searchParams.set('goalname',name);target.searchParams.set('goalx',String(lng));target.searchParams.set('goaly',String(lat));
 }else target.searchParams.set('name',name);
 return appKey?{status:303,url:target.href}:{status:503};
}

export function createServer({tmapAppKey=process.env.TMAP_APP_KEY,community={}}={}){const shared=communityHandler(community);return http.createServer(async(req,res)=>{
 res.setHeader('X-Content-Type-Options','nosniff');res.setHeader('Cache-Control','no-store');
 let url;try{url=new URL(req.url,'http://localhost');}catch{res.writeHead(400).end();return;}
 if(await shared(req,res,url))return;
 if(req.method!=='GET'){res.writeHead(405).end();return;}
 if(url.pathname==='/api/map-services'){res.writeHead(200,{'Content-Type':'application/json; charset=utf-8'}).end(JSON.stringify({tmap:!!tmapAppKey}));return;}
 if(url.pathname==='/maps/tmap'){
  const result=tmapLink(url.searchParams,tmapAppKey);
  if(result.url){res.writeHead(303,{'Location':result.url,'Referrer-Policy':'no-referrer'}).end();return;}
  res.writeHead(result.status,{'Content-Type':'text/html; charset=utf-8'}).end('<!doctype html><html lang="ko"><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>TMAP 연결 안내</title><p>TMAP 연결을 사용할 수 없어요. koni로 돌아가 다른 지도 서비스를 선택해 주세요.</p></html>');return;
 }
 if(url.pathname==='/api/nearby'){const result=await nearby(url.searchParams);res.writeHead(result.status,{'Content-Type':'application/json; charset=utf-8'}).end(JSON.stringify(result.body));return;}
 if(url.pathname==='/'||url.pathname==='/index.html'){res.writeHead(200,{'Content-Type':'text/html; charset=utf-8'});const file=createReadStream(new URL('./index.html',import.meta.url));file.on('error',()=>res.destroy());file.pipe(res);return;}
 res.writeHead(404).end();
 });}
if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href){const port=Number(process.env.PORT)||4173;const host=process.env.HOST||'127.0.0.1';createServer().listen(port,host,()=>console.log(`koni server: http://${host}:${port} · place search ${process.env.KAKAO_REST_API_KEY?'configured':'not configured'}`));}
