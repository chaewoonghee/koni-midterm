const assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path'),{pathToFileURL}=require('node:url');
const {chromium}=require(process.env.PLAYWRIGHT_PATH||'playwright');
const names=['승강장','급행','교통카드 충전','택시 승강장','재료 소진','대기 등록','1인 1메뉴','물은 셀프','계산대','면세','현금인출기','물품보관함','비상구','미끄럼 주의','임시휴무'];
const manifest=[...require('../assets/generated-signs.json'),...require('../assets/real-photos.json')];
const photos=names.map(word=>{const rows=manifest.filter(p=>p.newCard&&p.word===word);assert.equal(rows.length,1,word);assert.ok(fs.statSync(path.join('assets',rows[0].file)).size>10000);return rows[0];});
(async()=>{const browser=await chromium.launch({headless:true,channel:'msedge'});try{
 const page=await browser.newPage({viewport:{width:390,height:844}}),errors=[];page.on('pageerror',e=>errors.push(e.message));
 const action=name=>page.locator(`[data-action="${name}"]`);
 await page.goto(pathToFileURL(path.resolve('index.html')).href);await action('start-intro').click();
 await page.evaluate(ids=>{const key='side-street-prototype-v1',s=JSON.parse(localStorage.getItem(key));s.session.ids=ids;s.session.index=0;s.session.answers=[];s.session.revealed=false;localStorage.setItem(key,JSON.stringify(s));},photos.map(p=>p.cardId));
 await page.reload();await action('continue').click();
 for(const photo of photos){
  await page.waitForFunction(word=>document.querySelector('.card-content h2')?.textContent===word,photo.word);
  await page.waitForFunction(()=>document.querySelector('#sign-photo')?.naturalWidth>0);await page.waitForTimeout(220);
  assert.equal(await page.locator('#sign-photo').evaluate((img,id)=>img.src===ASSETS[id],photo.id),true);
  const geometry=await page.evaluate(region=>{const img=document.querySelector('#sign-photo').getBoundingClientRect(),circle=document.querySelector('#photo-focus').getBoundingClientRect();return {deltaX:Math.abs(circle.x+circle.width/2-img.x-(region[0]+region[2]/2)*img.width),deltaY:Math.abs(circle.y+circle.height/2-img.y-(region[1]+region[3]/2)*img.height)};},photo.region);
  assert.ok(geometry.deltaX<2&&geometry.deltaY<2,photo.word+' target position');
  if(photo.kind==='generated')assert.equal(await page.locator('.photo-credit').count(),0);else assert.match(await page.locator('.photo-credit').innerText(),/실제 촬영.*Mobius6/);
  await action('save-place').click();await action('reveal').click();
  assert.equal(await page.locator('.translation').innerText(),photo.en);
  assert.match(await page.locator('.romanization').innerText(),/^[a-z -]+$/);
  if(['교통카드 충전','물품보관함','미끄럼 주의'].includes(photo.word)){await page.waitForTimeout(250);await page.screenshot({path:'test-results/'+photo.id+'-verified.png'});}
  await action('right').click();
 }
 await page.waitForSelector('[data-screen="result"]');await action('home').click();await action('saved').click();
 assert.equal(await page.locator('.saved-place').count(),15);await page.reload();await action('saved').click();assert.equal(await page.locator('.saved-place').count(),15);
 await page.setViewportSize({width:320,height:568});assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false);
 assert.deepEqual(errors,[]);
 console.log('PASS: 15 additional signs, matching images, accurate target positions, meanings/readings, real/AI credits, saved places and reload.');
}finally{await browser.close();}})().catch(error=>{console.error(error);process.exitCode=1;});
