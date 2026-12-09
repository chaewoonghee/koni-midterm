const assert=require('node:assert/strict'),path=require('node:path'),{pathToFileURL}=require('node:url');
const {chromium}=require(process.env.PLAYWRIGHT_PATH||'playwright');
(async()=>{const b=await chromium.launch({headless:true,channel:'msedge'});try{
 const p=await b.newPage({viewport:{width:390,height:844}}),errors=[];p.on('pageerror',e=>errors.push(e.message));
 await p.addInitScript(()=>{const NativeDate=Date;window.__testNow=NativeDate.parse('2026-10-14T03:00:00Z');window.Date=class extends NativeDate{constructor(...args){super(...(args.length?args:[window.__testNow]));}static now(){return window.__testNow;}};});
 await p.goto(pathToFileURL(path.resolve('index.html')).href);await p.evaluate(()=>localStorage.clear());await p.reload();
 assert.equal(await p.locator('.travel-postcard').getAttribute('data-daily-sign'),'restroom');assert.equal(await p.locator('.postcard-word strong').innerText(),'화장실');assert.match(await p.locator('.postcard-word span').innerText(),/Restroom/);assert.match(await p.locator('.postcard-source').innerText(),/AI로 만든/);
 await p.waitForTimeout(250);await p.screenshot({path:'test-results/daily-restroom-intro.png'});await p.reload();assert.equal(await p.locator('.postcard-word strong').innerText(),'화장실');
 await p.locator('[data-action="start-intro"]').click();await p.locator('[data-action="close"]').click();assert.equal(await p.locator('.postcard-word strong').innerText(),'화장실');
 await p.evaluate(()=>{window.__testNow=Date.parse('2026-10-14T15:00:00Z');document.dispatchEvent(new Event('visibilitychange'));});
 assert.equal(await p.locator('.postcard-word strong').innerText(),'환전');assert.equal(await p.locator('.travel-postcard').getAttribute('data-daily-date'),'2026-10-15');assert.match(await p.locator('.postcard-source').innerText(),/AI 생성 예시/);assert.match(await p.locator('.postcard-photo img').getAttribute('alt'),/환전/);
 await p.setViewportSize({width:320,height:568});await p.waitForTimeout(250);assert.equal(await p.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false);assert.deepEqual(errors,[]);
 console.log('PASS: daily photo, word, English meaning and attribution stay in sync; stable reload, midnight refresh and mobile layout.');
}finally{await b.close();}})().catch(e=>{console.error(e);process.exitCode=1;});
