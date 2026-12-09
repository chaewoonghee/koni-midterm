const assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path'),{pathToFileURL}=require('node:url'),{chromium}=require(process.env.PLAYWRIGHT_PATH);
const plan=require('../assets/expansion-100.json'),desired=new Set(plan.cards.map(c=>c.cardId));
(async()=>{const browser=await chromium.launch({headless:true,channel:'msedge'});try{
 const page=await browser.newPage({viewport:{width:390,height:844},locale:'ko-KR'}),errors=[];page.on('pageerror',e=>errors.push(e.message));
 await page.addInitScript(()=>{if(!localStorage.getItem('side-street-prototype-v1'))localStorage.setItem('side-street-prototype-v1',JSON.stringify({version:1,onboarded:true,category:'all',progress:{},session:null}));});
 await page.goto(pathToFileURL(path.resolve('index.html')).href);await page.locator('[data-action="topic"][data-topic="all"]').click();
 const all=await page.evaluate(()=>JSON.parse(localStorage.getItem('side-street-prototype-v1')).session.ids);assert.equal(all.length,100);
 await page.locator('[data-action="close"]').click();
 // Old cards have a future review date; newly added unseen cards must be offered first.
 await page.evaluate(ids=>{const key='side-street-prototype-v1',s=JSON.parse(localStorage.getItem(key));s.progress=Object.fromEntries(ids.map(id=>[id,{count:1,last:'right',streak:1,next:Date.now()+86400000}]));s.session=null;localStorage.setItem(key,JSON.stringify(s));},all.filter(id=>!desired.has(id)));
 await page.reload();await page.locator('[data-action="topic"][data-topic="all"]').click();
 if(await page.locator('[data-action="continue"]').count())await page.locator('[data-action="continue"]').click();
 const visited=new Set();
 for(let i=0;i<plan.cards.length;i++){
  const saved=await page.evaluate(()=>JSON.parse(localStorage.getItem('side-street-prototype-v1'))),id=saved.session.ids[saved.session.index];assert.ok(desired.has(id));visited.add(id);const c=plan.cards.find(x=>x.cardId===id);
  await page.waitForFunction(()=>document.querySelector('#sign-photo')?.naturalWidth>0);assert.equal(await page.locator('.card-question').innerText(),c.word);
  await page.locator('[data-action="select-word"]').click();await page.locator('[data-action="known-sign-word"]').first().click();assert.equal(await page.locator('#selected-text').inputValue(),c.word);
  if(i<6){const locale=['ko','en','ja','zh-CN','zh-TW','vi'][i];await page.evaluate(l=>KoniI18n.set(l),locale);const expected=locale==='ko'?c.en:c.translations[locale].meaning;await page.waitForFunction(expected=>document.querySelector('#selection-result [data-i18n-ignore]')?.textContent===expected,expected);await page.evaluate(()=>KoniI18n.set('ko'));}
  await page.setViewportSize({width:320,height:740});assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false);
  if(['receipt-sign','one-way-sign'].includes(id)){fs.mkdirSync('test-results',{recursive:true});await page.screenshot({path:'test-results/100-signs-'+id+'.png'});}
  await page.locator('[data-action="right"]').click();await page.waitForTimeout(240);
 }
 assert.equal(visited.size,plan.cards.length);const state=await page.evaluate(()=>JSON.parse(localStorage.getItem('side-street-prototype-v1')));assert.equal(state.progress['pharmacy-word'].count,1);assert.deepEqual(errors,[]);
 console.log('PASS 32 new front-facing photos, registered text, six languages, 320px layout, ratings and old progress preserved');
}finally{await browser.close();}})().catch(e=>{console.error(e);process.exitCode=1;});
