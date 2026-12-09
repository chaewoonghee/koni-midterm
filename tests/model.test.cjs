const {test}=require('node:test');
const assert=require('node:assert/strict');
const L=require('../src/model.js');
const cards=Array.from({length:20},(_,i)=>({id:`s${i}`,category:i<10?'a':'b'}));
test('all signs are queued: due first, unseen next, future reviews last; categories stay isolated',()=>{
 const p=Object.fromEntries(cards.slice(0,9).map((c,i)=>[c.id,{next:i}]));
 p.s19={next:1000};
 const q=L.queue(cards,p,'all',100);
 assert.deepEqual(q.ids,cards.map(c=>c.id));
 assert.equal(q.newCount,10);
 const a=L.queue(cards,p,'a',100);assert.equal(a.ids.length,10);assert.ok(a.ids.every(id=>Number(id.slice(1))<10));
});
test('ratings schedule 10 minutes or 1/3/7/14 days, undo exactly restores history',()=>{
 let s=L.start(L.fresh(),cards,'a',0);
 assert.equal(L.rate(s,'right',0).session.index,1,'rating works without a reveal step');
 s.session.revealed=true;const before=structuredClone(s);
 s=L.rate(s,'left',0);assert.equal(s.progress.s0.next,600000);
 s=L.undo(s);assert.deepEqual(s.progress,before.progress);assert.equal(s.session.index,0);assert.equal(s.session.revealed,true);assert.equal(s.session.undo,null);assert.throws(()=>L.undo(s));
 for(const days of [1,3,7,14,14]){s=L.start(s,[cards[0]],'a',0);s.session.revealed=true;s=L.rate(s,'right',0);assert.equal(s.progress.s0.next,days*86400000);}
 s=L.start(s,[cards[0]],'a',0);s.session.revealed=true;s=L.rate(s,'left',0);assert.equal(s.progress.s0.streak,0);
});
test('practice is offered only after all unseen and due signs are exhausted',()=>{
 const p=Object.fromEntries(cards.slice(0,10).map((c,i)=>[c.id,{next:1000+i}]));
 const q=L.queue(cards,p,'a',0);assert.equal(q.mode,'practice');assert.equal(q.ids.length,10);
 assert.equal(L.queue(cards,p,'b',0).mode,'learn');
 const allKnown=Object.fromEntries(cards.map((c,i)=>[c.id,{next:1000+i}]));
 assert.equal(L.queue(cards,allKnown,'all',0).ids.length,20);
});

test('old limited sessions expand without losing answers, undo, progress or excluded signs',()=>{
 let s=L.start(L.fresh(),cards.slice(0,10),'all',0);
 s.session.revealed=true;s=L.rate(s,'right',0);
 s=L.skip(s);s.session.revealed=true;s.session.status='paused';
 const before=structuredClone(s),expanded=L.expand(s,cards,0);
 assert.equal(expanded.session.ids.length,19);
 assert.equal(new Set(expanded.session.ids).size,19);
 assert.ok(!expanded.session.ids.includes('s1'));
 assert.deepEqual(expanded.session.ids.slice(0,before.session.ids.length),before.session.ids);
 for(const field of ['index','revealed','answers','undo','status','excluded'])assert.deepEqual(expanded.session[field],before.session[field]);
 assert.deepEqual(expanded.progress,before.progress);
 assert.deepEqual(s,before);
 assert.deepEqual(L.expand(expanded,cards,0),expanded);
});
test('result undo reopens final card; image skips never change learning progress',()=>{
 let s=L.start(L.fresh(),[cards[0],cards[1]],'a',0);s=L.skip(s);assert.equal(s.session.ids.length,1);assert.deepEqual(s.progress,{});
 s.session.revealed=true;s=L.rate(s,'right',0);assert.equal(s.session.status,'result');
 s=L.undo(s);assert.equal(s.session.status,'active');assert.equal(s.session.index,0);assert.equal(s.session.answers.length,0);
});
