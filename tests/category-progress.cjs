const assert=require('node:assert/strict'),fs=require('node:fs'),vm=require('node:vm'),path=require('node:path'),{pathToFileURL}=require('node:url');
const {chromium}=require(process.env.PLAYWRIGHT_PATH||'playwright');
const source=fs.readFileSync('src/app.js','utf8');
const base=vm.runInNewContext(source.slice(source.indexOf('const cards=['),source.indexOf('  for(const image of'))+';cards;');
const ids=[...base.map(c=>c.id),...[...require('../assets/generated-signs.json'),...require('../assets/real-photos.json')].filter(p=>p.newCard).map(p=>p.cardId)];
(async()=>{const browser=await chromium.launch({headless:true,channel:'msedge'});try{
 const page=await browser.newPage({viewport:{width:390,height:844}}),errors=[];page.on('pageerror',e=>errors.push(e.message));
 const key='side-street-prototype-v1',action=n=>page.locator(`[data-action="${n}"]`),learn=()=>page.locator('[data-action="main-tab"][data-tab="learn"]').click();
 const category=id=>page.locator(`[data-action="learn-topic"][data-topic="${id}"]`);
 const check=async(id,done,total)=>{const block=category(id),percent=Math.round(done/total*100);assert.equal(await block.locator('.category-progress-count').innerText(),`${done} / ${total}개 학습`);assert.equal(await block.locator('.category-progress-percent').innerText(),percent+'%');assert.equal(await block.locator('[role="progressbar"]').getAttribute('aria-valuenow'),String(done));assert.equal(await block.locator('[role="progressbar"]').getAttribute('aria-valuemax'),String(total));};
 await page.goto(pathToFileURL(path.resolve('index.html')).href);
 await page.evaluate(key=>{const progress={};for(const [id,count] of [['pharmacy-word',3],['takeout',1],['brand-starbucks-word',2],['brand-cu-word',1],['removed-word',99]])progress[id]={count,streak:0,next:0,last:'left'};localStorage.setItem(key,JSON.stringify({version:1,onboarded:true,category:'all',progress,session:null}));},key);
 await page.reload();await learn();
 for(const args of [['all',4,100],['food',2,23],['shops',1,20],['transport',0,22],['places',1,15],['notices',0,20],['brands',2,16]])await check(...args);
 await page.waitForTimeout(250);await page.screenshot({path:'test-results/category-progress.png'});
 await category('places').click();await action('learn-start').click();assert.equal(await page.locator('.card-content h2').innerText(),'약국');
 await action('reveal').click();await action('right').click();await page.waitForTimeout(250);
 await action('reveal').click();await action('left').click();await page.waitForTimeout(250);await action('close').click();await learn();
 await check('all',5,100);await check('places',2,15);
 await action('learn-start').click();await action('continue').click();await action('undo').click();await action('close').click();await learn();
 await check('all',4,100);await check('places',1,15);
 await page.reload();await learn();await check('all',4,100);
 await page.setViewportSize({width:320,height:568});await category('brands').scrollIntoViewIfNeeded();assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false);await check('brands',2,16);await page.screenshot({path:'test-results/category-progress-small.png'});
 for(const complete of [true,false]){
  await page.evaluate(({key,ids,complete})=>{const s=JSON.parse(localStorage.getItem(key));s.progress=complete?Object.fromEntries(ids.map(id=>[id,{count:1,streak:1,next:0,last:'right'}])):{};localStorage.setItem(key,JSON.stringify(s));},{key,ids,complete});await page.reload();await learn();
  for(const id of ['all','food','shops','transport','places','notices','brands']){const bar=category(id).locator('[role="progressbar"]');const total=Number(await bar.getAttribute('aria-valuemax'));await check(id,complete?total:0,total);}
 }
 assert.deepEqual(errors,[]);console.log('PASS: per-category counts and percentages, unique signs, both ratings, repeat deduplication, undo, stale IDs, reload, 0/100 percent and narrow layout.');
}finally{await browser.close();}})().catch(e=>{console.error(e);process.exitCode=1;});
