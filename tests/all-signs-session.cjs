const assert=require('node:assert/strict');
const path=require('node:path');
const {pathToFileURL}=require('node:url');
const {chromium}=require(process.env.PLAYWRIGHT_PATH||'playwright');
(async()=>{
 const browser=await chromium.launch({headless:true,channel:'msedge'});
 try{
  const context=await browser.newContext({viewport:{width:390,height:844}}),page=await context.newPage(),errors=[];
  page.on('pageerror',e=>errors.push(e.message));
  const key='side-street-prototype-v1',action=n=>page.locator(`[data-action="${n}"]`);
  const state=()=>page.evaluate(key=>JSON.parse(localStorage.getItem(key)),key);
  const counts={all:100,food:23,shops:20,transport:22,places:15,notices:20,brands:16};
  await page.goto(process.env.TEST_URL||pathToFileURL(path.resolve('index.html')).href);
  let allIds;
  for(const [category,total] of Object.entries(counts).filter(([id])=>id!=='brands')){
   await page.locator(`[data-action="topic"][data-topic="${category}"]`).click();
   await page.locator('[data-screen="lesson"]').waitFor();
   const s=await state();assert.equal(s.session.ids.length,total);assert.equal(new Set(s.session.ids).size,total);
   assert.equal(s.session.category,category);assert.ok((await page.locator('.progress-title').innerText()).includes('/ '+total));
   assert.ok(await page.locator('.deck-back').count()<=9);
   if(category==='all')allIds=s.session.ids;
   await action('close').click();
  }
  await page.locator('[data-tab="learn"]').click();
  for(const [category,total] of Object.entries(counts)){
   await page.locator(`[data-action="learn-topic"][data-topic="${category}"]`).click();
   assert.ok((await page.locator('.learning-selection').innerText()).includes(`이번 학습 ${total}개`));
   await action('learn-start').click();await action('confirm-start').click();
   await page.locator('[data-screen="lesson"]').waitFor();
   assert.equal((await state()).session.ids.length,total);
   await action('close').click();await page.locator('[data-tab="learn"]').click();
  }
  await page.evaluate(({key,ids})=>{const s=JSON.parse(localStorage.getItem(key));s.category='all';s.progress={[ids[0]]:{last:'right',streak:1,count:1,next:Date.now()+86400000}};s.session={ids:ids.slice(0,10),mode:'learn',category:'all',index:1,revealed:true,answers:[{id:ids[0],rating:'right'}],excluded:[],undo:null,status:'paused'};localStorage.setItem(key,JSON.stringify(s));},{key,ids:allIds});
  await page.reload();await page.locator('[data-action="topic"][data-topic="all"]').click();
  const migrated=await state();assert.equal(migrated.session.ids.length,100);assert.equal(migrated.session.index,1);assert.equal(migrated.session.revealed,true);assert.equal(migrated.session.answers.length,1);assert.equal(migrated.progress[allIds[0]].count,1);
  await page.setViewportSize({width:320,height:568});assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false);
  assert.deepEqual(errors,[]);
  console.log('PASS: all 100 signs, all six home categories, seven learning choices, displayed totals, bounded deck, old 10-card session expansion, preserved progress and narrow layout.');
 }finally{await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
