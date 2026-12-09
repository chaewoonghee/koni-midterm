const assert=require('node:assert/strict'),test=require('node:test'),DailySign=require('../src/daily-sign.js');
test('changes at Korean midnight and stays stable during the day',()=>{
 assert.equal(DailySign.id(new Date('2026-10-14T03:00:00Z')),'restroom');
 assert.equal(DailySign.id(new Date('2026-10-14T14:59:59Z')),'restroom');
 assert.equal(DailySign.id(new Date('2026-10-14T15:00:00Z')),'exchange-word');
 assert.equal(DailySign.key(new Date('2026-10-14T15:00:00Z')),'2026-10-15');
});
test('cycles through seven non-pharmacy signs, including dates before the anchor',()=>{
 const ids=Array.from({length:7},(_,i)=>DailySign.id(new Date(Date.UTC(2026,9,14+i,3))));
 assert.equal(new Set(ids).size,7);assert.equal(ids.includes('pharmacy-word'),false);
 assert.equal(DailySign.id(new Date('2026-10-21T03:00:00Z')),ids[0]);
 assert.equal(DailySign.id(new Date('2026-10-13T03:00:00Z')),ids[6]);
});

test('pharmacy override lasts only October 27 in Korea',()=>{
 assert.equal(DailySign.id(new Date('2026-10-26T14:59:59Z')),'bank-word');
 assert.equal(DailySign.id(new Date('2026-10-26T15:00:00Z')),'pharmacy-word');
 assert.equal(DailySign.id(new Date('2026-10-27T14:59:59Z')),'pharmacy-word');
 assert.equal(DailySign.id(new Date('2026-10-27T15:00:00Z')),'restroom');
});
