import test from 'node:test';
import assert from 'node:assert/strict';
import {DatabaseSync} from 'node:sqlite';
import {randomBytes} from 'node:crypto';
import {readFileSync,readdirSync} from 'node:fs';
import {handleCommunity} from '../community-cloud/lib/community-api.mjs';

function database(){
  const sqlite=new DatabaseSync(':memory:');
  sqlite.exec('PRAGMA foreign_keys=ON;');
  const directory=new URL('../community-cloud/drizzle/',import.meta.url);
  for(const file of readdirSync(directory).filter(x=>x.endsWith('.sql')).sort())sqlite.exec(readFileSync(new URL(file,directory),'utf8'));
  return {close:()=>sqlite.close(),prepare(sql){return {bind(...args){const statement=sqlite.prepare(sql);return {async first(){return statement.get(...args)||null;},async all(){return {results:statement.all(...args)};},async run(){statement.run(...args);return {success:true};}};}};}};
}
const secret=()=>randomBytes(32).toString('base64url');
const payload={subject:{kind:'expression',id:'pull-door',title:'당기세요'},text:'이 표현 자주 보여요. 알아두면 편리해요.',rating:5,language:'ko'};
const request=(path,method='GET',token,body)=>new Request('https://reviews.example/api/community'+path,{method,headers:{'cf-connecting-ip':'192.0.2.1',...(token?{authorization:'Bearer '+token}:{}),...(body?{'content-type':'application/json'}:{})},body:body?JSON.stringify(body):undefined});

test('only the public koni web origin receives CORS access; Android remains unchanged',async()=>{
 const origin='https://koni-mobile-test.garden-boot-9725.chatgpt.site';
 const preflight=await handleCommunity(new Request('https://reviews.example/api/community/reviews',{method:'OPTIONS',headers:{origin}}),null,null);
 assert.equal(preflight.status,204);assert.equal(preflight.headers.get('access-control-allow-origin'),origin);
 assert.ok(preflight.headers.get('access-control-allow-headers').includes('Authorization'));
 const foreign=await handleCommunity(new Request('https://reviews.example/api/community/reviews',{method:'OPTIONS',headers:{origin:'https://unrelated.example'}}),null,null);
 assert.equal(foreign.headers.get('access-control-allow-origin'),null);
 const db=database();try{const response=await handleCommunity(new Request('https://reviews.example/api/community/health',{headers:{origin}}),db,null);assert.equal(response.status,200);assert.equal(response.headers.get('access-control-allow-origin'),origin);}finally{db.close();}
});

test('cloud API uses generated schema and preserves Android response contract across two users',async()=>{
  const db=database(),a=secret(),b=secret(),admin=secret();
  try{
    assert.equal((await handleCommunity(request('/health'),db,admin)).status,200);
    const created=await handleCommunity(request('/reviews','PUT',a,{...payload,note:'PRIVATE'}),db,admin);
    assert.equal(created.status,200);
    const mine=(await created.json()).review;assert.equal(mine.mine,true);
    const feed=await (await handleCommunity(request('/reviews?kind=expression&subject=pull-door','GET',b),db,admin)).json();
    assert.equal(feed.reviews[0].id,mine.id);assert.equal(feed.reviews[0].mine,false);assert.equal(feed.mine,null);
    assert.ok(!JSON.stringify(feed).includes('PRIVATE'));
    const edited=await (await handleCommunity(request('/reviews','PUT',a,{...payload,text:'다른 문에서도 자주 보는 유용한 표현이에요.'}),db,admin)).json();
    assert.equal(edited.review.id,mine.id);
    assert.equal((await handleCommunity(request('/reviews/'+mine.id,'DELETE',b),db,admin)).status,401);
    assert.equal((await handleCommunity(request('/reviews/'+mine.id+'/report','POST',b,{reason:'other'}),db,admin)).status,204);
    assert.equal((await handleCommunity(request('/reviews/'+mine.id,'DELETE',b),db,admin)).status,403);
    assert.equal((await handleCommunity(request('/moderation/'+mine.id,'DELETE',admin),db,admin)).status,204);
    assert.equal((await handleCommunity(request('/reviews','PUT',a,payload),db,admin)).status,403);
    assert.equal((await handleCommunity(request('/reviews/'+mine.id,'DELETE',a),db,admin)).status,403);
    const hidden=await (await handleCommunity(request('/reviews?kind=expression&subject=pull-door'),db,admin)).json();assert.deepEqual(hidden.reviews,[]);
  }finally{db.close();}
});
test('cloud API distinguishes actual branches, validates inputs and supports owner deletion',async()=>{
  const db=database(),a=secret();
  try{
    for(const id of ['kakao:1','kakao:2'])assert.equal((await handleCommunity(request('/reviews','PUT',a,{...payload,subject:{kind:'place',id,title:'같은 이름의 카페',address:id}}),db)).status,200);
    const one=await (await handleCommunity(request('/reviews?kind=place&subject=kakao%3A1','GET',a),db)).json();
    const two=await (await handleCommunity(request('/reviews?kind=place&subject=kakao%3A2','GET',a),db)).json();
    assert.notEqual(one.mine.id,two.mine.id);
    assert.equal((await handleCommunity(request('/reviews/'+one.mine.id,'DELETE',a),db)).status,204);
    assert.equal((await handleCommunity(request('/reviews','PUT',a,{...payload,rating:7}),db)).status,400);
    assert.equal((await handleCommunity(request('/reviews','PUT',a,{...payload,subject:{kind:'expression',id:'fake',title:'fake'}}),db)).status,400);
    assert.equal((await handleCommunity(request('/moderation','GET',a),db)).status,401);
  }finally{db.close();}
});
