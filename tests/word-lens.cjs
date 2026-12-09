const assert=require('node:assert/strict'),fs=require('node:fs/promises'),path=require('node:path');
const {pathToFileURL}=require('node:url');const {chromium}=require(process.env.PLAYWRIGHT_PATH||'playwright');
(async()=>{await fs.mkdir('test-results',{recursive:true});const browser=await chromium.launch({headless:true,channel:'msedge'});try{
 const page=await browser.newPage({viewport:{width:390,height:844}}),errors=[];page.on('pageerror',e=>errors.push(e.message));await page.goto(pathToFileURL(path.resolve('index.html')).href);await page.evaluate(()=>localStorage.clear());await page.reload();
 const action=n=>page.locator(`[data-action="${n}"]`);await action('start-intro').click();await page.waitForTimeout(300);
 assert.equal(await page.locator('.word-lens,.lens-connector').count(),0);
 assert.equal(await page.locator('#photo-focus').isVisible(),true);
 await action('select-word').click();assert.equal(await action('select-word').getAttribute('aria-pressed'),'true');
 const img=await page.locator('#sign-photo').boundingBox();
 // Select the displayed pharmacy sign. Curated matching must use the displayed image, not other cards sharing a place.
 await page.mouse.move(img.x+img.width*.36,img.y+img.height*.18);await page.mouse.down();await page.mouse.move(img.x+img.width*.88,img.y+img.height*.39,{steps:12});await page.mouse.up();
 await page.waitForFunction(()=>document.querySelector('#selection-result small')||document.querySelector('#selection-result button'),{},{timeout:75000});
 assert.match(await page.locator('#selection-result').innerText(),/Pharmacy/);
 assert.match(await page.locator('#selection-result').innerText(),/약국/);assert.equal(await page.evaluate(()=>JSON.parse(localStorage.getItem('side-street-prototype-v1')).session.index),0);
 await page.waitForTimeout(250);await page.screenshot({path:'test-results/mobile-word-selection.png'});
 await page.locator('#selected-text').fill('환전');await action('correct-selection').click();await page.waitForFunction(()=>document.querySelector('#selection-result').innerText.includes('Currency exchange'));
 // Real OCR for an unannotated region, using a deterministic Korean image fixture.
 await page.evaluate(()=>{const c=document.createElement('canvas');c.width=900;c.height=500;const x=c.getContext('2d');x.fillStyle='white';x.fillRect(0,0,900,500);x.fillStyle='black';x.font='bold 80px "Malgun Gothic"';x.fillText('출구',70,160);document.querySelector('#sign-photo').src=c.toDataURL();});
 await page.waitForFunction(()=>document.querySelector('#sign-photo').naturalWidth===900);await page.locator('.photo-area').scrollIntoViewIfNeeded();await page.waitForTimeout(250);const fixture=await page.locator('#sign-photo').boundingBox();
 await page.mouse.move(fixture.x+fixture.width*.04,fixture.y+fixture.height*.1);await page.mouse.down();await page.mouse.move(fixture.x+fixture.width*.35,fixture.y+fixture.height*.38,{steps:12});await page.mouse.up();
 await page.waitForFunction(()=>document.querySelector('#selection-result small')||document.querySelector('#selection-result button'),{},{timeout:75000});console.log('Fixture OCR:',await page.locator('#selection-result').innerText());assert.match(await page.locator('#selection-result').innerText(),/출구/);
 // Uncertain text must stay editable and must not be sent to translation.
 await page.evaluate(()=>{window.originalRegion=SignCapture.recognizeRegion;window.originalTranslation=SignTranslation.translate;window.translationCalls=0;SignCapture.recognizeRegion=async()=>({text:'그+약국',confidence:20,uncertain:true,candidates:[{id:'pharmacy-word',ko:'약국',en:'Pharmacy',similarity:.62}]});SignTranslation.translate=(...args)=>{window.translationCalls++;return window.originalTranslation(...args);};});
 const dragFixture=async()=>{await page.locator('.photo-area').scrollIntoViewIfNeeded();const box=await page.locator('#sign-photo').boundingBox();await page.mouse.move(box.x+box.width*.04,box.y+box.height*.1);await page.mouse.down();await page.mouse.move(box.x+box.width*.35,box.y+box.height*.38,{steps:10});await page.mouse.up();};
 await dragFixture();await page.waitForFunction(()=>document.querySelector('[data-action="selection-candidate"]'));assert.equal(await page.evaluate(()=>window.translationCalls),0);assert.equal(await page.locator('#selected-text').inputValue(),'그+약국');assert.equal(await page.locator('.selection-preview').count(),1);
 await page.locator('[data-action="selection-candidate"]').click();assert.equal(await page.locator('#selected-text').inputValue(),'약국');assert.equal(await page.locator('[data-action="selection-candidate"]').getAttribute('aria-pressed'),'true');assert.equal(await page.evaluate(()=>window.translationCalls),0);assert.equal(await page.locator('#selection-result [data-i18n-ignore]').count(),0);
 await action('correct-selection').click();await page.waitForFunction(()=>document.querySelector('#selection-result').innerText.includes('Pharmacy'));
 await page.evaluate(()=>{SignCapture.recognizeRegion=async()=>{throw Error('인식 엔진 오류');};});await dragFixture();await page.waitForFunction(()=>document.querySelector('#selection-result').innerText.includes('인식 엔진 오류'));assert.equal(await page.locator('#selected-text').count(),1);
 await page.locator('#selected-text').fill('은행');await action('correct-selection').click();await page.waitForFunction(()=>document.querySelector('#selection-result').innerText.includes('Bank'));
 await page.evaluate(()=>{SignCapture.recognizeRegion=window.originalRegion;SignTranslation.translate=window.originalTranslation;});
 await action('select-word').click();assert.equal(await action('select-word').getAttribute('aria-pressed'),'false');
 await action('right').click();await page.waitForTimeout(250);assert.equal(await page.locator('#selection-result').innerText(),'');
 assert.equal(await page.locator('.card-content h2').innerText(),'환전');
 for(const width of [320,390]){await page.setViewportSize({width,height:844});await page.waitForTimeout(250);assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false);const r=await page.locator('#sign-photo').boundingBox(),a=await page.locator('.photo-area').boundingBox();assert.ok(r.width<=a.width*1.11&&r.height>0);}
 assert.deepEqual(errors,[]);console.log('PASS: circle-only photo, real drag-region OCR, uncertain OCR candidates require explicit confirmation, dictionary meaning, no swipe rating during selection, mode exit, next-card reset and mobile fit.');
}finally{await browser.close();}})().catch(e=>{console.error(e);process.exitCode=1;});
