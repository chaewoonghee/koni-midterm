const assert=require('node:assert/strict');
const fs=require('node:fs/promises');
const path=require('node:path');
const {pathToFileURL}=require('node:url');
const {chromium}=require(process.env.PLAYWRIGHT_PATH||'playwright');

(async()=>{
 const notes=JSON.parse(await fs.readFile('assets/sign-notes.json','utf8'));
 const ids=Object.keys(notes),key='side-street-prototype-v1';
 const browser=await chromium.launch({headless:true,channel:'msedge'});
 try{
  const context=await browser.newContext({acceptDownloads:true,viewport:{width:390,height:844},reducedMotion:'reduce'});
  const page=await context.newPage(),errors=[];
  page.on('pageerror',e=>errors.push(e.message));
  const action=n=>page.locator(`[data-action="${n}"]`);
  await page.goto(process.env.TEST_URL||pathToFileURL(path.resolve('index.html')).href);
  await page.evaluate(({key,ids})=>localStorage.setItem(key,JSON.stringify({version:1,onboarded:true,category:'all',progress:{},session:{ids,mode:'learn',category:'all',index:0,revealed:false,answers:[],excluded:[],undo:null,status:'paused'}})),{key,ids});
  await page.reload();await page.locator('[data-action="topic"][data-topic="all"]').click();
  for(const [index,id] of ids.entries()){
   assert.equal(await action('reveal').count(),0,'no reveal button');
   const note=notes[id];
   assert.equal(await page.locator('#learning-notes .comparison-tip').first().innerText(),note.tip);
   if(note.context)assert.equal(await page.locator('.context-copy').innerText(),note.context);
   if(note.phrase)assert.ok((await page.locator('#learning-notes').innerText()).includes(note.phrase));
   if(note.source)assert.equal(await page.locator('#learning-notes a').getAttribute('href'),note.source);
   const before=await page.evaluate(key=>localStorage.getItem(key),key);
   await page.locator('#learning-notes summary').click();
   await action('learning-tip').click();
   assert.equal(await page.locator('#learning-notes').evaluate(e=>e.open),true);
   assert.equal(await page.evaluate(key=>localStorage.getItem(key),key),before,'reading tips does not rate a card');
   if(id==='tax-free-sign'){
    await page.setViewportSize({width:320,height:568});
    assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false);
    await page.setViewportSize({width:390,height:844});
   }
   await action('right').click();await page.waitForTimeout(350);
   assert.equal(await page.evaluate(key=>JSON.parse(localStorage.getItem(key)).session.index,key),index+1);
  }
  await action('home').click();await page.locator('[data-tab="more"]').click();await action('offline').click();
  const wait=page.waitForEvent('download');await action('offline-download').click();
  const download=await wait;await fs.mkdir('test-results',{recursive:true});
  const file=path.resolve('test-results/sign-notes-offline.html');await download.saveAs(file);
  const html=await fs.readFile(file,'utf8');
  const data=JSON.parse(html.match(/<script id="pack-data" type="application\/json">([\s\S]*?)<\/script>/)[1]);
  assert.equal(data.cards.length,ids.length);
  for(const c of data.cards)assert.equal(c.tip,notes[c.id].tip);
  await context.setOffline(true);const offline=await context.newPage();offline.on('pageerror',e=>errors.push(e.message));
  await offline.goto(pathToFileURL(file).href);assert.equal(await offline.locator('[data-action="reveal"]').count(),0);
  assert.ok((await offline.locator('[aria-label="여행 팁"]').innerText()).includes(notes['pharmacy-word'].tip));
  assert.deepEqual(errors,[]);
  console.log(`PASS: ${ids.length} cards, descriptions/tips/phrases, source link, tip navigation, unchanged learning state, narrow layout, offline export and offline rendering.`);
 }finally{await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
