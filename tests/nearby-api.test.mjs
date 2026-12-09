import test from 'node:test';
import assert from 'node:assert/strict';
import {nearby,createServer} from '../server.mjs';
const params=()=>new URLSearchParams({query:'약국',lat:'37.5665',lng:'126.978',category:'PM9'});
test('validates inputs and requires server-side key',async()=>{
 assert.equal((await nearby(params(),{apiKey:''})).status,503);
 for(const [k,v] of [['lat',''],['lng','181'],['category','oops'],['query','']]){const p=params();p.set(k,v);assert.equal((await nearby(p,{apiKey:'test'})).status,400);}
});
test('hospital profile category is accepted by the proxy',async()=>{
 const p=params();p.set('query','병원');p.set('category','HP8');
 let called=false;const result=await nearby(p,{apiKey:'test',fetchImpl:async(url)=>{called=true;assert.equal(url.searchParams.get('category_group_code'),'HP8');return {ok:true,json:async()=>({documents:[]})};}});
 assert.equal(result.status,200);assert.ok(called);
});
test('Kakao coordinates, radius, category and sorting; never returns key',async()=>{
 let called=false;const result=await nearby(params(),{apiKey:'unit-secret',fetchImpl:async(url,options)=>{
  called=true;assert.equal(url.hostname,'dapi.kakao.com');assert.equal(url.searchParams.get('x'),'126.978');assert.equal(url.searchParams.get('y'),'37.5665');assert.equal(url.searchParams.get('radius'),'20000');assert.equal(url.searchParams.get('sort'),'distance');assert.equal(url.searchParams.get('category_group_code'),'PM9');assert.equal(options.headers.Authorization,'KakaoAK unit-secret');
  return {ok:true,json:async()=>({documents:[{id:'2',place_name:'먼 약국',x:'126.98',y:'37.57',distance:'900'},{id:'1',place_name:'가까운 약국',x:'126.979',y:'37.566',distance:'120'},{id:'0',place_name:'잘못된 좌표',x:'999',y:'37',distance:'0'}]})};
 }});assert.ok(called);assert.equal(result.status,200);assert.deepEqual(result.body.places.map(p=>p.distance),[120,900]);assert.ok(!JSON.stringify(result).includes('unit-secret'));
});
test('provider errors and malformed results are normalized',async()=>{
 for(const code of [401,429]){const r=await nearby(params(),{apiKey:'test',fetchImpl:async()=>({ok:false,status:code})});assert.equal(r.status,code===429?429:502);}
 assert.equal((await nearby(params(),{apiKey:'test',fetchImpl:async()=>({ok:true,json:async()=>({bad:1})})})).status,502);
});
test('server exposes no config or arbitrary files',async()=>{
 const server=createServer();await new Promise(r=>server.listen(0,'127.0.0.1',r));try{const base='http://127.0.0.1:'+server.address().port;
 assert.equal((await fetch(base+'/server.mjs')).status,404);assert.equal((await fetch(base+'/api/nearby',{method:'POST'})).status,405);
 const r=await fetch(base+'/api/nearby?'+params());assert.equal(r.headers.get('cache-control'),'no-store');assert.equal(r.status,503);
 }finally{await new Promise(r=>server.close(r));}
});

// Official TMAP App Invoke contract: longitude -> goalx, latitude -> goaly.
test('TMAP redirect requires a configured key and validates destinations',async()=>{
 const {tmapLink}=await import('../server.mjs');
 const p=new URLSearchParams({kind:'route',name:'약국 & 은행',lat:'37.566',lng:'126.979'});
 assert.equal(tmapLink(p,'').status,503);
 const r=tmapLink(p,'test-appkey');const url=new URL(r.url);assert.equal(r.status,303);assert.equal(url.hostname,'apis.openapi.sk.com');assert.equal(url.pathname,'/tmap/app/routes');assert.equal(url.searchParams.get('goalx'),'126.979');assert.equal(url.searchParams.get('goaly'),'37.566');assert.equal(url.searchParams.get('goalname'),'약국 & 은행');
 p.set('lat','');assert.equal(tmapLink(p,'test').status,400);
 const search=tmapLink(new URLSearchParams({kind:'search',name:'CU'}),'test');assert.equal(new URL(search.url).pathname,'/tmap/app/poi');assert.equal(new URL(search.url).searchParams.get('name'),'CU');
 const server=createServer({tmapAppKey:'test-appkey'});await new Promise(r=>server.listen(0,'127.0.0.1',r));try{const base='http://127.0.0.1:'+server.address().port;
 const response=await fetch(base+'/maps/tmap?kind=search&name=CU',{redirect:'manual'});assert.equal(response.status,303);assert.equal(new URL(response.headers.get('location')).searchParams.get('name'),'CU');assert.deepEqual(await (await fetch(base+'/api/map-services')).json(),{tmap:true});
 }finally{await new Promise(r=>server.close(r));}
});
