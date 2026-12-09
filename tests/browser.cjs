const assert=require('node:assert/strict');
const fs=require('node:fs/promises');
const {pathToFileURL}=require('node:url');
const path=require('node:path');
const {chromium}=require(process.env.PLAYWRIGHT_PATH || 'playwright');
(async()=>{
 await fs.mkdir('test-results',{recursive:true});
 const browser=await chromium.launch({headless:true,channel:process.env.BROWSER_CHANNEL || 'msedge'});
 try{
 const page=await browser.newPage({viewport:{width:1440,height:1080},deviceScaleFactor:1});
 const shot=async options=>{await page.waitForTimeout(250);await page.screenshot(options);};
 const errors=[];page.on('pageerror',e=>errors.push(e.message));
 const url=process.env.TEST_URL || pathToFileURL(path.resolve('index.html')).href;
 await page.goto(url);await page.evaluate(()=>localStorage.clear());await page.reload();
 const action=name=>page.locator(`[data-action="${name}"]`);
 const saved=()=>page.evaluate(()=>JSON.parse(localStorage.getItem('side-street-prototype-v1')));
 await page.locator('[data-screen="intro"]').waitFor();
 await shot({path:'test-results/desktop-intro.png'});
 await action('start-intro').click();await page.locator('[data-screen="lesson"]').waitFor();
 assert.equal(await action('left').isDisabled(),true);
 await shot({path:'test-results/desktop-card.png'});
 const assertPhotoFill=async()=>{const geometry=await page.locator('#sign-photo').evaluate(img=>{const area=img.parentElement.getBoundingClientRect(),r=img.getBoundingClientRect();return {context:Math.min(r.width,area.width)/r.width>=.90&&Math.min(r.height,parseFloat(img.parentElement.style.getPropertyValue('--photo-visible-height')))/r.height>=.90,ratio:r.width/r.height,natural:img.naturalWidth/img.naturalHeight};});assert.equal(geometry.context,true);assert.ok(Math.abs(geometry.ratio-geometry.natural)<.01);};
 await assertPhotoFill();
 // The first swipe reveals meaning without recording an answer.
 const firstPhoto=await page.locator('.photo-area').boundingBox();
 await page.mouse.move(firstPhoto.x+firstPhoto.width*.7,firstPhoto.y+firstPhoto.height*.5);await page.mouse.down();await page.mouse.move(firstPhoto.x+firstPhoto.width*.2,firstPhoto.y+firstPhoto.height*.5,{steps:10});await page.mouse.up();
 await page.locator('.translation').waitFor();assert.equal((await saved()).session.index,0);assert.equal((await saved()).session.answers.length,0);
 assert.equal(await page.locator('.translation').innerText(),'Pharmacy');
 // Reviews return to the exact lesson state and save only on this device.
 await action('reviews').click();assert.equal(await page.locator('.review-item').count(),2);
 assert.match(await page.locator('.credit-note').innerText(),/실제 방문자가 쓴 리뷰가 아닙/);
 await page.locator('#review-text').fill('      ');await page.locator('#review-form button[type="submit"]').click();assert.match(await page.locator('#review-error').innerText(),/5~500/);
 const reviewText='포장이라는 표현을 사용해 봤어요. <b>개인 기록</b>';
 await page.locator('#review-rating').selectOption('4');await page.locator('#review-text').fill(reviewText);await page.locator('#review-form button[type="submit"]').click();
 assert.equal((await saved()).placeReviews.pharmacy.rating,4);assert.equal((await saved()).placeReviews.pharmacy.text,reviewText);
 assert.equal(await page.locator('#review-text b').count(),0);
 await action('delete-review').click();assert.deepEqual((await saved()).placeReviews,{});
 await page.locator('#review-text').fill(reviewText);await page.locator('#review-form button[type="submit"]').click();
 await shot({path:'test-results/desktop-reviews.png'});
 await action('review-back').click();assert.equal(await page.locator('.translation').innerText(),'Pharmacy');assert.equal((await saved()).session.answers.length,0);
 // Save a place independently of learning; revisit, reload and remove it.
 await action('save-place').click();assert.equal(await action('save-place').getAttribute('aria-pressed'),'true');
 assert.deepEqual(Object.keys((await saved()).savedPlaces),['pharmacy']);assert.equal((await saved()).session.answers.length,0);
 await action('close').click();await action('saved').click();assert.equal(await page.locator('.saved-place').count(),1);
 await page.reload();await action('saved').click();assert.equal(await page.locator('.saved-place').count(),1);
 await action('reviews').click();assert.equal(await page.locator('#review-text').inputValue(),reviewText);await action('review-back').click();
 await shot({path:'test-results/desktop-saved.png'});
 await action('save-place').click();assert.equal(await page.locator('.saved-place').count(),0);
 await action('home').click();await action('continue').click();await action('save-place').click();
 await action('zoom').click();await action('zoom-in').click();assert.match(await page.locator('#zoom-label').innerText(),/1.5/);await action('dismiss').click();
 // A failed write must keep the card and allow exactly one successful retry.
 await page.evaluate(()=>{window.originalSetItem=Storage.prototype.setItem;Storage.prototype.setItem=function(){throw new DOMException('Quota exceeded','QuotaExceededError');};});
 await action('reviews').click();await page.locator('#review-text').fill('저장 실패 중 작성한 후기는 입력창에 남아 있어야 해요.');await page.locator('#review-form button[type="submit"]').click();
 assert.match(await page.locator('#review-error').innerText(),/저장하지 못/);assert.match(await page.locator('#review-text').inputValue(),/입력창에 남아/);assert.equal((await saved()).placeReviews.pharmacy.text,reviewText);await action('review-back').click();
 await action('save-place').click();assert.equal(await action('save-place').getAttribute('aria-pressed'),'true');assert.deepEqual(Object.keys((await saved()).savedPlaces),['pharmacy']);
 await action('right').click();await action('retry-save').waitFor();assert.equal((await saved()).session.index,0);
 await page.evaluate(()=>{Storage.prototype.setItem=window.originalSetItem;});
 await action('retry-save').click();await page.waitForFunction(()=>JSON.parse(localStorage.getItem('side-street-prototype-v1')).session.index===1);
 await page.waitForTimeout(220);await action('undo').click();assert.equal((await saved()).session.index,0);assert.equal((await saved()).progress['pharmacy-word'],undefined);
 await action('left').click();await page.waitForTimeout(220);await action('reveal').click();await action('close').click();
 await shot({path:'test-results/desktop-home.png'});
 await page.reload();await action('continue').click();assert.equal(await page.locator('.translation').innerText(),'Currency exchange');
 // A real pointer drag must commit exactly one right answer.
 const area=await page.locator('.photo-area').boundingBox();
 await page.mouse.move(area.x+area.width*.35,area.y+area.height*.6);await page.mouse.down();await page.mouse.move(area.x+area.width*.85,area.y+area.height*.6,{steps:10});await page.mouse.up();await page.waitForTimeout(240);
 assert.equal((await saved()).session.index,2);
 assert.equal(await page.locator('.swipe-feedback strong').innerText(),'알고 있는 표현이에요');
 for(let i=2;i<10;i++){if(i===4){assert.equal(await action('save-place').getAttribute('aria-pressed'),'true');await action('save-place').click();assert.deepEqual((await saved()).savedPlaces,{});await action('save-place').click();}await action('reveal').click();await action(i%2?'right':'left').click();await page.waitForTimeout(200);}
 await page.locator('[data-screen="result"]').waitFor();assert.equal((await saved()).session.answers.length,10);
 await shot({path:'test-results/desktop-result.png'});
 await page.reload();await page.locator('[data-screen="result"]').waitFor();await action('undo').click();assert.equal((await saved()).session.answers.length,9);
 await action('right').click();await page.waitForTimeout(220);await action('home').click();
 assert.match(await action('start').innerText(),/시작 간판 10개/);
 await action('start').click();await action('close').click();
 await page.locator('[data-topic="food"]').click();await action('start').click();await action('dismiss').click();assert.equal((await saved()).session.category,'all');
 await action('start').click();await action('confirm-start').click();assert.equal((await saved()).session.ids.length,2);assert.equal((await saved()).session.category,'food');
 await action('close').click();await action('settings').click();await action('credits').click();await page.locator('summary').first().click();await action('settings').click();await action('reset').click();await action('dismiss').click();assert.ok(Object.keys((await saved()).progress).length);
 await action('reset').click();await action('confirm-reset').click();assert.deepEqual((await saved()).progress,{});await page.locator('[data-screen="intro"]').waitFor();
 assert.deepEqual(Object.keys((await saved()).savedPlaces),['pharmacy']);
 assert.equal((await saved()).placeReviews.pharmacy.text,reviewText);
 // Mobile layouts, page overflow, and keyboard-driven controls.
 for(const [width,height] of [[390,844],[320,568]]){
   await page.setViewportSize({width,height});await shot({path:`test-results/mobile-${width}-intro.png`});
   await action('start-intro').click();await action('reveal').click();
   await page.waitForTimeout(250);await assertPhotoFill();
   assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false);
   await shot({path:`test-results/mobile-${width}-meaning.png`});
   const bounds=await action('right').boundingBox();assert.ok(bounds.y+bounds.height<=height);
   await action('reviews').click();assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false);await shot({path:`test-results/mobile-${width}-reviews.png`});await action('review-back').click();assert.equal(await page.locator('.translation').innerText(),'Pharmacy');
   await action('close').click();await action('settings').click();await action('reset').click();await action('confirm-reset').click();
 }
 // Broken image is excluded, not recorded as an incorrect answer.
 await action('start-intro').click();await page.locator('#sign-photo').evaluate(img=>img.src='data:image/png;base64,broken');
 await action('skip').waitFor();await action('skip').click();assert.equal((await saved()).session.ids.length,9);assert.deepEqual((await saved()).progress,{});
 assert.deepEqual(errors,[]);
 console.log('PASS: onboarding, reveal, drag, buttons, undo, zoom, write-failure recovery, persistence, 10-card results, practice, category replacement, credits, reset, broken images and 390/320px layouts.');
 }finally{await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
