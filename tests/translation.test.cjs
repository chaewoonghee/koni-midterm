const test=require('node:test'),assert=require('node:assert/strict');
const translation=require('../src/translation.js');
test('translation validates UTF-8 size and handles quota, empty and failed responses',async()=>{
 const original=global.fetch;let calls=0;
 try{
  global.fetch=async()=>{calls++;throw Error('must not send');};
  await assert.rejects(translation.translate('  '),/입력/);await assert.rejects(translation.translate('가'.repeat(167)),/500바이트/);assert.equal(calls,0);
  global.fetch=async()=>({ok:true,status:200,json:async()=>({responseStatus:429,quotaFinished:true})});
  await assert.rejects(translation.translate('휴무 안내'),/무료 번역 한도/);
  global.fetch=async()=>({ok:true,status:200,json:async()=>({responseStatus:200,responseData:{translatedText:''}})});
  await assert.rejects(translation.translate('새로운 표현'),/결과를 받지/);
  global.fetch=async()=>({ok:false,status:503});await assert.rejects(translation.translate('새로운 표현'),/연결하지/);
 }finally{global.fetch=original;}
});
test('translation sends Korean text with no credentials, and caches successful results',async()=>{
 const original=global.fetch;let calls=0;
 try{
  global.fetch=async(url,options)=>{calls++;assert.equal(url.origin,'https://api.mymemory.translated.net');assert.equal(url.searchParams.get('langpair'),'ko|en');assert.equal(url.searchParams.get('q'),'매주 월요일 휴무');assert.equal(options.credentials,'omit');assert.equal(options.referrerPolicy,'no-referrer');return {ok:true,status:200,json:async()=>({responseStatus:200,responseData:{translatedText:'Closed every Monday'}})};};
  assert.equal(await translation.translate('매주 월요일 휴무'),'Closed every Monday');assert.equal(await translation.translate('매주 월요일 휴무'),'Closed every Monday');assert.equal(calls,1);
 }finally{global.fetch=original;}
});
test('translation targets the selected display language and keeps caches separate',async()=>{
 const original=global.fetch;const pairs=[];
 try{
  global.fetch=async url=>{pairs.push(url.searchParams.get('langpair'));const code=url.searchParams.get('langpair').split('|')[1];return {ok:true,status:200,json:async()=>({responseStatus:200,responseData:{translatedText:`meaning-${code}`}})};};
  for(const code of ['en','ja','zh-CN','zh-TW','vi'])assert.equal(await translation.translate('약국 다국어 확인',undefined,code),`meaning-${code}`);
  assert.deepEqual(pairs,['ko|en','ko|ja','ko|zh-CN','ko|zh-TW','ko|vi']);
 }finally{global.fetch=original;}
});
test('known Korean place names use reviewed localized names instead of unreliable machine output',async()=>{
 const original=global.fetch;let calls=0;
 try{
  global.fetch=async()=>{calls++;throw Error('known place names must not be sent to machine translation');};
  const expected={en:'Injeong Guksu (Korean noodle shop)',ja:'インジョングクス（韓国の麺料理店）','zh-CN':'Injeong Guksu（韩国面馆）','zh-TW':'Injeong Guksu（韓國麵店）',vi:'Quán mì Hàn Quốc Injeong Guksu'};
  for(const [locale,meaning] of Object.entries(expected))assert.equal(await translation.translate('인정국 수',undefined,locale),meaning);
  assert.equal(calls,0);
 }finally{global.fetch=original;}
});
