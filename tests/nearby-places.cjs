const assert=require('node:assert/strict');
const {chromium}=require(process.env.PLAYWRIGHT_PATH||'playwright');
(async()=>{
 const {createServer}=await import('../server.mjs');const server=createServer({tmapAppKey:'test-only-app-key'});await new Promise(r=>server.listen(0,'127.0.0.1',r));
 const browser=await chromium.launch({headless:true,channel:'msedge'});const errors=[];
 try{
  const context=await browser.newContext({viewport:{width:390,height:844},geolocation:{latitude:37.5665,longitude:126.978},permissions:['geolocation']});
  const page=await context.newPage();page.on('pageerror',e=>errors.push(e.message));const base='http://127.0.0.1:'+server.address().port;
  let calls=0;await page.route('**/api/nearby?*',async route=>{calls++;await route.fulfill({json:{places:[{id:'2',name:'먼 약국',address:'서울 2',lat:37.57,lng:126.98,distance:900},{id:'1',name:'가까운 약국',address:'서울 1',lat:37.566,lng:126.979,distance:120}]}});});
  const action=n=>page.locator(`[data-action="${n}"]`);
  await page.goto(base);await action('start-intro').click();await action('save-place').click();
  await action('nearby').click();assert.equal(calls,0);assert.equal(await page.locator('.nearby-result').count(),0);
  await action('nearby-search').click();await page.locator('.nearby-result').first().waitFor();
  assert.equal(await page.locator('.nearby-result h3').first().textContent(),'가까운 약국');assert.equal(calls,1);
  let url=new URL(await page.locator('.nearby-result a').nth(1).getAttribute('href'));assert.equal(url.searchParams.get('origin'),'37.5665,126.978');assert.equal(url.searchParams.get('destination'),'37.566,126.979');assert.equal(url.searchParams.get('travelmode'),'walking');
  let naver=new URL(await page.locator('.nearby-result a').nth(2).getAttribute('href'));assert.equal(naver.protocol,'nmap:');assert.equal(naver.hostname,'route');assert.equal(naver.pathname,'/walk');assert.equal(naver.searchParams.get('dlat'),'37.566');assert.equal(naver.searchParams.get('dlng'),'126.979');assert.equal(naver.searchParams.get('appname'),base+'/');assert.equal(await page.locator('.nearby-result a[href^="/maps/tmap"]').count(),0);
  await page.locator('[data-mode="car"]').click();await page.locator('.nearby-result a[href^="/maps/tmap"]').first().waitFor();const tmap=new URL(await page.locator('.nearby-result a[href^="/maps/tmap"]').first().getAttribute('href'),base);assert.equal(tmap.searchParams.get('kind'),'route');assert.equal(tmap.searchParams.get('lng'),'126.979');assert.equal(tmap.searchParams.get('name'),'가까운 약국');
  await page.locator('[data-mode="traffic"]').click();url=new URL(await page.locator('.nearby-result a').nth(1).getAttribute('href'));assert.equal(url.searchParams.get('travelmode'),'transit');assert.ok((await page.locator('.nearby-result a').first().getAttribute('href')).includes('/by/traffic/'));
  assert.ok(!(await page.evaluate(()=>localStorage.getItem('side-street-prototype-v1'))).includes('126.978'));
  await page.screenshot({path:'test-results/nearby-results.png'});
  await action('nearby-back').click();assert.equal(await page.locator('[data-screen]').getAttribute('data-screen'),'lesson');
  await action('close').click();await page.locator('[data-tab="saved"]').click();await action('nearby').click();await action('nearby-back').click();assert.equal(await page.locator('[data-screen]').getAttribute('data-screen'),'saved');
  // Config missing: a real same-origin server response, with mocked device position.
  await action('nearby').click();await page.unroute('**/api/nearby?*');await action('nearby-search').click();await page.waitForFunction(()=>document.querySelector('.nearby-status').textContent.includes('아직 사용할 수'));
  assert.equal(await page.locator('.nearby-result').count(),0);assert.equal(await page.locator('.nearby-map-search a').count(),5);
  // Empty and offline results do not manufacture a nearest place.
  await page.route('**/api/nearby?*',route=>route.fulfill({json:{places:[]}}));await action('nearby-search').click();await page.waitForFunction(()=>document.querySelector('.nearby-status').textContent.includes('찾지 못했어요'));assert.equal(await page.locator('.nearby-result').count(),0);
  await context.setOffline(true);await action('nearby-search').click();assert.ok((await page.locator('.nearby-status').textContent()).includes('인터넷 연결'));await context.setOffline(false);
  // Permission failure never issues a provider request.
  await page.evaluate(()=>Object.defineProperty(navigator,'geolocation',{configurable:true,value:{getCurrentPosition:(ok,bad)=>bad({code:1})}}));await action('nearby-search').click();assert.ok((await page.locator('.nearby-status').textContent()).includes('위치 권한'));
  // Small screen keeps both the new entry and existing controls accessible.
  await action('nearby-back').click();await page.setViewportSize({width:320,height:740});await page.screenshot({path:'test-results/nearby-saved-small.png'});
  await page.locator('[data-tab="home"]').click();await page.locator('[data-tab="learn"]').click();await action('learn-start').click();await action('continue').click();await page.screenshot({path:'test-results/nearby-lesson-small.png'});
  assert.ok(await action('nearby').isVisible());assert.ok(await action('reviews').isVisible());
  assert.deepEqual(errors,[]);await context.close();
  const filePage=await browser.newPage({viewport:{width:390,height:844}});await filePage.goto(require('node:url').pathToFileURL(require('node:path').resolve('index.html')).href);await filePage.locator('[data-action="start-intro"]').click();await filePage.locator('[data-action="nearby"]').click();await filePage.evaluate(()=>Object.defineProperty(navigator,'geolocation',{value:{getCurrentPosition:ok=>ok({coords:{latitude:37.56,longitude:126.97,accuracy:10}})}}));await filePage.locator('[data-action="nearby-search"]').click();assert.ok((await filePage.locator('.nearby-status').textContent()).includes('아직 사용할 수'));assert.equal(await filePage.locator('.nearby-map-search a').count(),4);await filePage.close();console.log('Nearby browser flows passed');
 }finally{await browser.close();await new Promise(r=>server.close(r));}
})().catch(e=>{console.error(e);process.exitCode=1;});
