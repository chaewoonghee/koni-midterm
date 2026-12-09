const assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path'),{pathToFileURL}=require('node:url'),{chromium}=require(process.env.PLAYWRIGHT_PATH);
const codes=['ko','en','ja','zh-CN','zh-TW','vi'];
(async()=>{
 const {createServer}=await import('../server.mjs'),server=createServer({});
 await new Promise(r=>server.listen(0,'127.0.0.1',r));
 let browser;
 try{
  browser=await chromium.launch({headless:true,channel:'msedge'});
  const page=await browser.newPage({viewport:{width:320,height:740},locale:'ko-KR',geolocation:{latitude:37.5665,longitude:126.978},permissions:['geolocation']});
  const errors=[];page.on('pageerror',e=>errors.push(e.message));
  await page.addInitScript(()=>localStorage.setItem('side-street-prototype-v1',JSON.stringify({version:1,onboarded:true,category:'all',progress:{},session:null})));
  await page.goto('http://127.0.0.1:'+server.address().port);
  await page.locator('[data-topic="all"][data-action="topic"]').click();
  await page.locator('[data-action="select-word"]').click();
  await page.locator('[data-action="known-sign-word"]').first().click();
  await page.locator('#selected-text').waitFor();
  for(const code of codes){
   await page.evaluate(code=>KoniI18n.set(code),code);
   const expected=require('../locales/'+(code==='ko'?'en':code)+'.json').signs['pharmacy-word'];
   await page.waitForFunction(expected=>document.querySelector('#selection-result [data-i18n-ignore]')?.textContent===expected,expected.meaning);
   assert.equal(await page.locator('#selected-text').inputValue(),'약국');
   assert.equal(await page.locator('.context-copy').innerText(),code==='ko'?require('../assets/sign-notes.json')['pharmacy-word'].context:expected.context);
  }
  await page.route('**/api/nearby?*',route=>{assert.equal(new URL(route.request().url()).searchParams.get('query'),'약국');return route.fulfill({json:{places:[{id:'test',name:'홈',address:'서울 약국',lat:37.566,lng:126.979,distance:120}]}});});
  await page.locator('[data-action="nearby"]').click();
  await page.locator('[data-action="nearby-search"]').click();
  await page.locator('.nearby-result').waitFor();
  const google=await page.locator('.nearby-result a').nth(1).getAttribute('href');
  for(const code of codes){
   await page.evaluate(code=>KoniI18n.set(code),code);
   const copy=require('../locales/'+code+'.json').ui;
   assert.equal((await page.locator('.nearby-heading h2').innerText()).replace(/\s+/g,' '),`${copy.nearby_title1} ${copy.nearby_title2}`);
   assert.ok(!(await page.locator('.nearby-heading h2').innerText()).includes('약국'),`${code} nearby title leaked Korean category`);
   await page.screenshot({path:`docs/qa-screenshots/qa-l10n-nearby-${code}-recheck.png`});
   assert.equal(await page.locator('.nearby-result h3').innerText(),'홈','Provider names must remain canonical');
   assert.equal(await page.locator('.nearby-result a').nth(1).getAttribute('href'),google);
   const search=new URL(await page.locator('.nearby-map-search a').nth(1).getAttribute('href'));
   assert.ok(search.searchParams.get('query').includes('약국'));
  }
  assert.equal((await page.evaluate(()=>localStorage.getItem('side-street-prototype-v1'))).includes('126.978'),false);
  await page.locator('[data-action="nearby-back"]').click();await page.locator('[data-action="close"]').click();
  await page.locator('[data-tab="photo"]').click();
  await page.evaluate(()=>{
   const c=document.createElement('canvas');c.width=500;c.height=300;
   c.getContext('2d').fillText('안녕',100,100);
   SignCapture.restore({photo:c.toDataURL(),name:'i18n OCR test'});
   window.ocrLanguages=[];window.targets=[];
   window.Tesseract={createWorker:async language=>{window.ocrLanguages.push(language);return {terminate:async()=>{}}}};
   KoreanOCR.run=async()=>({text:'안녕',rawText:'안녕',confidence:96,uncertain:false,candidates:[]});
   SignTranslation.translate=async(text,signal,target)=>{window.targets.push([text,target]);return target+' hello';};
  });
  for(const code of codes){
   await page.evaluate(code=>KoniI18n.set(code),code);
   await page.locator('[data-action="capture-read"]').click();
   await page.waitForFunction(()=>document.querySelector('#capture-text')?.value==='안녕'&&!document.querySelector('[data-action="capture-read"]').disabled);
   await page.locator('[data-action="capture-translate"]').click();
   await page.waitForFunction(code=>document.querySelector('#capture-translation [data-i18n-ignore]')?.textContent===code+' hello',code);
   assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false);
  }
  assert.deepEqual(await page.evaluate(()=>window.ocrLanguages),codes.map(()=>'kor'));
  assert.deepEqual(await page.evaluate(()=>window.targets),codes.map(l=>['안녕',l]));
  // A slow response in the old language must not replace the new language's result.
  await page.evaluate(()=>{SignTranslation.translate=()=>new Promise(r=>window.finishOldTranslation=r);});
  await page.locator('[data-action="capture-translate"]').click();
  await page.evaluate(()=>{KoniI18n.set('ja');window.finishOldTranslation('stale English');});
  await page.waitForTimeout(100);
  assert.equal(await page.locator('#capture-translation').innerText(),'');
  assert.equal(await page.locator('#capture-text').inputValue(),'안녕');
  await page.locator('[data-tab="more"]').click();
  await page.locator('[data-action="offline"]').click();
  for(const code of codes){
   await page.evaluate(code=>KoniI18n.set(code),code);
   const copy=require('../locales/'+code+'.json').ui;
   assert.ok((await page.locator('.settings-body h2').innerText()).includes(copy.offline_title1.trim()),`${code} offline title line 1`);
   assert.ok((await page.locator('.settings-body h2').innerText()).includes(copy.offline_title2),`${code} offline title line 2`);
   await page.screenshot({path:`docs/qa-screenshots/qa-l10n-offline-${code}-recheck.png`});
  }
  await page.evaluate(()=>KoniI18n.set('ja'));
  const downloaded=page.waitForEvent('download');
  await page.locator('[data-action="offline-download"]').click();
  const download=await downloaded;
  fs.mkdirSync('test-results',{recursive:true});
  const file=path.resolve('test-results/i18n-offline.html');await download.saveAs(file);
  const offline=await browser.newPage({viewport:{width:320,height:740}});
  await offline.context().setOffline(true);
  await offline.goto(pathToFileURL(file).href);
  assert.equal(await offline.locator('html').getAttribute('lang'),'ja');
  assert.equal(await offline.locator('.meaning h3').innerText(),require('../locales/ja.json').signs['pharmacy-word'].meaning);
  assert.equal(await offline.locator('.pronunciation-row h2').innerText(),'약국');
  await offline.locator('[data-action="right"]').click();
  assert.equal(await offline.locator('.meaning h3').innerText(),require('../locales/ja.json').signs['exchange-word'].meaning);
  assert.equal(await offline.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false);
  await offline.close();
  assert.deepEqual(errors,[]);
  console.log('PASS six locales: verified photo text/meanings, Korean OCR worker, translation target, stale response, map query/coordinates, provider names, 320px UI; Japanese offline export and ratings without network');
 }finally{if(browser)await browser.close();await new Promise(r=>server.close(r));}
})().catch(e=>{console.error(e);process.exitCode=1;});
