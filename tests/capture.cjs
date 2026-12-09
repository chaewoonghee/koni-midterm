const assert=require('node:assert/strict');
const fs=require('node:fs/promises');
const {pathToFileURL}=require('node:url');
const path=require('node:path');
const {chromium}=require(process.env.PLAYWRIGHT_PATH||'playwright');
(async()=>{
 await fs.mkdir('test-results',{recursive:true});
 const browser=await chromium.launch({headless:true,channel:'msedge'});
 try{
  const page=await browser.newPage({viewport:{width:390,height:844}}),errors=[],requests=[];
  page.on('pageerror',e=>errors.push(e.message));page.on('request',r=>{if(r.url().startsWith('https:'))requests.push({method:r.method(),url:r.url()});});
  await page.goto(pathToFileURL(path.resolve('index.html')).href);await page.evaluate(()=>localStorage.clear());await page.reload();
  const action=n=>page.locator(`[data-action="${n}"]`);
  await action('start-intro').click();await action('close').click();await action('capture').click();
  assert.equal(await page.locator('#capture-camera').getAttribute('capture'),'environment');
  await page.locator('#capture-gallery').setInputFiles({name:'bad.txt',mimeType:'text/plain',buffer:Buffer.from('bad')});
  await page.waitForFunction(()=>document.querySelector('#capture-error').textContent.includes('JPG'));
  const data=await page.evaluate(()=>{const c=document.createElement('canvas');c.width=1200;c.height=500;const x=c.getContext('2d');x.fillStyle='white';x.fillRect(0,0,c.width,c.height);x.fillStyle='black';x.font='bold 110px "Malgun Gothic"';x.fillText('포장 가능',100,180);x.font='60px Arial';x.fillText('Takeout available',100,320);return c.toDataURL('image/png').split(',')[1];});
  await page.locator('#capture-gallery').setInputFiles({name:'sign.png',mimeType:'image/png',buffer:Buffer.from(data,'base64')});
  await action('capture-read').waitFor();await action('capture-read').click();
  await page.waitForFunction(()=>document.querySelector('#capture-text')&&document.querySelector('#capture-status').textContent.includes('글자를 확인했어요'),{},{timeout:120000});
  const recognized=await page.locator('#capture-text').inputValue();assert.match(recognized.replace(/\s/g,''),/포장가능/);
  assert.match(await page.locator('#capture-matches').innerText(),/Takeout available/);
  await page.waitForTimeout(250);await page.screenshot({path:'test-results/mobile-capture-recognized.png'});
  assert.ok(requests.length);assert.equal(requests.some(r=>r.method!=='GET'),false);
  await page.locator('#capture-text').fill('<script>출구</script>');await action('capture-check').click();assert.match(await page.locator('#capture-matches').innerText(),/Exit/);assert.equal(await page.locator('#capture-matches script').count(),0);
  await page.locator('#capture-text').fill('이쪽으로 오세요');await action('capture-translate').click();
  await page.locator('.translation-result').waitFor({timeout:30000});assert.match(await page.locator('.translation-result p[lang="en"]').innerText(),/way|here/i);
  await page.waitForTimeout(250);await page.screenshot({path:'test-results/mobile-capture-translated.png'});
  await page.locator('#capture-text').fill('가'.repeat(167));assert.equal(await page.locator('.translation-result').count(),0);await action('capture-translate').click();await page.waitForFunction(()=>document.querySelector('#translate-error').textContent.includes('500바이트'));
  await page.route('https://api.mymemory.translated.net/get?**',route=>route.fulfill({status:200,contentType:'application/json',body:JSON.stringify({responseStatus:429,quotaFinished:true})}));
  await page.locator('#capture-text').fill('매주 화요일 휴무');await action('capture-translate').click();await page.waitForFunction(()=>document.querySelector('#translate-error').textContent.includes('무료 번역 한도'));
  await page.unroute('https://api.mymemory.translated.net/get?**');
  await page.locator('#capture-text').fill('처음 보는 간판');await action('capture-check').click();assert.match(await page.locator('#capture-matches').innerText(),/영어로 번역/);
  await page.evaluate(()=>{window.originalCreate=Tesseract.createWorker;Tesseract.createWorker=async()=>{throw Error('network failed');};});
  await action('capture-read').click();await page.waitForFunction(()=>document.querySelector('#capture-error').textContent.includes('인식하지 못'));
  assert.equal(await page.locator('#capture-text').inputValue(),'처음 보는 간판');assert.equal(await action('capture-read').isDisabled(),false);
  await page.evaluate(()=>{Tesseract.createWorker=window.originalCreate;});
  for(const width of [320,390]){await page.setViewportSize({width,height:844});assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false);await page.screenshot({path:`test-results/mobile-${width}-capture.png`});}
  // Cancel a running operation; late results must not overwrite the home screen.
  await page.evaluate(()=>{window.cancelledWorkers=0;Tesseract.createWorker=async()=>({setParameters:async()=>{},recognize:()=>new Promise(resolve=>window.finishRecognition=resolve),terminate:async()=>{window.cancelledWorkers++;}});});
  await action('capture-read').click();await page.waitForFunction(()=>typeof window.finishRecognition==='function');await action('home').click();
  await page.evaluate(()=>{window.finishRecognition({data:{text:'늦게 도착한 결과'}});Tesseract.createWorker=window.originalCreate;});await page.waitForTimeout(100);
  assert.equal(await page.locator('[data-screen="home"]').count(),1);assert.ok(await page.evaluate(()=>window.cancelledWorkers)>0);
  await action('continue').click();assert.equal(await page.locator('[data-screen="lesson"]').count(),1);
  assert.deepEqual(errors,[]);
  console.log('PASS: real Korean OCR via file URL, camera input, file validation, correction, dictionary matching, unsupported terms, engine failure, local-only photo processing and mobile layouts.');
 }finally{await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
