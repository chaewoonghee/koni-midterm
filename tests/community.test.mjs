import test from 'node:test';
import assert from 'node:assert/strict';
import {randomBytes} from 'node:crypto';
import {mkdtempSync, rmSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import {CommunityStore} from '../community.mjs';
import {createServer} from '../server.mjs';

const secret=()=>randomBytes(32).toString('base64url');
const expression={kind:'expression',id:'pull-door',title:'ignored client title'};
const input=(subject=expression,text='이 표현 많이 보이니까 꼭 알아두세요')=>({subject,text,rating:5,language:'ko'});
const expressions=()=>new Map([['pull-door','당기세요'],['push-door','미세요']]);

test('two installations share expression tips; update, ownership and deletion survive restart',()=>{
  const directory=mkdtempSync(join(tmpdir(),'koni-community-')),path=join(directory,'reviews.sqlite');
  let store=new CommunityStore(path,expressions());
  try {
    const a=secret(),b=secret();
    const first=store.publish(a,input());
    assert.equal(first.subject.title,'당기세요');
    const feed=store.list('expression','pull-door',b);
    assert.equal(feed.reviews[0].text,input().text); assert.equal(feed.reviews[0].mine,false);
    assert.equal(feed.mine,null);
    assert.throws(()=>store.remove(b,first.id),{message:'unauthorized'});
    store.publish(b,input(expression,'문을 밀면 안 열린다는 뜻이에요.'));
    assert.throws(()=>store.remove(b,first.id),{message:'not_owner'});
    const edit=store.publish(a,input(expression,'아래쪽 작은 글씨에도 자주 나오는 표현이에요.'));
    assert.equal(edit.id,first.id); assert.equal(store.list('expression','pull-door',a).reviews.length,2);
    store.close(); store=new CommunityStore(path,expressions());
    assert.equal(store.list('expression','pull-door',a).mine.id,first.id);
    store.remove(a,first.id);
    assert.equal(store.list('expression','pull-door',b).reviews.length,1);
    assert.equal(store.list('expression','push-door',b).reviews.length,0);
  } finally { store.close(); rmSync(directory,{recursive:true,force:true}); }
});

test('actual branches and expression discussions remain separate even when their names match',()=>{
  const store=new CommunityStore(':memory:',expressions()),owner=secret();
  try {
    store.publish(owner,input({kind:'place',id:'kakao:101',title:'카페',address:'서울'}));
    store.publish(owner,input({kind:'place',id:'kakao:102',title:'카페',address:'부산'}));
    store.publish(owner,input());
    assert.equal(store.list('place','kakao:101',owner).reviews[0].subject.address,'서울');
    assert.equal(store.list('place','kakao:102',owner).reviews[0].subject.address,'부산');
    assert.equal(store.list('expression','pull-door',owner).reviews.length,1);
    for(const invalid of [{...input(),text:'tiny'},{...input(),rating:6},{...input(),language:'fake'},input({kind:'expression',id:'missing',title:'가짜'})])
      assert.throws(()=>store.publish(owner,invalid));
  } finally { store.close(); }
});

test('pagination has no gaps, and authors never expose installation secrets',()=>{
  const store=new CommunityStore(':memory:',expressions());
  try {
    const tokens=Array.from({length:25},secret);
    tokens.forEach((token,index)=>store.publish(token,input(expression,`여러 사람의 공개 학습 후기 ${index}`)));
    const first=store.list('expression','pull-door',tokens[0]);
    const second=store.list('expression','pull-door',tokens[0],first.cursor);
    assert.equal(new Set([...first.reviews,...second.reviews].map(x=>x.id)).size,25);
    assert.equal(first.reviews.length,20); assert.equal(second.reviews.length,5);
    assert.ok(first.mine); assert.equal(second.cursor,null);
    const wire=JSON.stringify(first);
    assert.ok(tokens.every(t=>!wire.includes(t))); assert.ok(!wire.includes('token_hash'));
    assert.throws(()=>store.list('expression','pull-door',null,'bad cursor'));
  } finally { store.close(); }
});

test('HTTP API shares real records, preserves privacy, and supports reports and moderator hiding',async()=>{
  const store=new CommunityStore(':memory:',expressions()),admin=secret(),a=secret(),b=secret();
  const server=createServer({community:{store,adminToken:admin}});
  await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
  const base=`http://127.0.0.1:${server.address().port}/api/community`;
  const request=(path,method='GET',token,body)=>fetch(base+path,{method,headers:{...(token?{Authorization:`Bearer ${token}`} : {}),...(body?{'Content-Type':'application/json'}:{})},body:body?JSON.stringify(body):undefined});
  try {
    const published=await request('/reviews','PUT',a,{...input(),note:'PRIVATE MEMO MUST NEVER BE PUBLISHED'});
    assert.equal(published.status,200);
    const review=(await published.json()).review;
    assert.equal((await request(`/reviews/${review.id}`,'DELETE',b)).status,401);
    const publicResponse=await request('/reviews?kind=expression&subject=pull-door');
    const wire=await publicResponse.text(); assert.ok(!wire.includes('PRIVATE MEMO'));
    assert.equal(JSON.parse(wire).reviews[0].id,review.id);
    assert.equal((await request(`/reviews/${review.id}/report`,'POST',b,{reason:'other'})).status,204);
    assert.equal((await request('/moderation')).status,401);
    const reports=await (await request('/moderation','GET',admin)).json(); assert.equal(reports.reports[0].reports,1);
    assert.equal((await request(`/moderation/${review.id}`,'DELETE',admin)).status,204);
    const hidden=await (await request('/reviews?kind=expression&subject=pull-door')).json(); assert.equal(hidden.reviews.length,0);
    assert.equal((await request('/reviews','PUT',a,input())).status,403);
    assert.equal((await request(`/reviews/${review.id}`,'DELETE',a)).status,403);
    assert.equal((await request('/reviews','PUT',undefined,input())).status,401);
  } finally { await new Promise(resolve=>server.close(resolve)); store.close(); }
});
