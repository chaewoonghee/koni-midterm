const assert=require('node:assert/strict');
const fs=require('node:fs'),path=require('node:path'),{pathToFileURL}=require('node:url');
const {chromium}=require(process.env.PLAYWRIGHT_PATH);
const locales=['ko','en','ja','zh-CN','zh-TW','vi'];
const data=Object.fromEntries(locales.map(l=>[l,require('../locales/'+l+'.json')]));
const ids=Object.keys(data.en.signs).slice(0,6);
const seed={version:1,onboarded:true,category:'all',progress:Object.fromEntries(ids.map(id=>[id,{count:1,last:'right',streak:1,next:Date.now()+86400000}])),session:null};
(async()=>{
 const browser=await chromium.launch({headless:true,channel:'msedge'});
 fs.mkdirSync('test-results',{recursive:true});
 try{
  for(const width of [320,390,430]){
   const page=await browser.newPage({viewport:{width,height:844},locale:'ko-KR'});
   const errors=[];page.on('pageerror',e=>errors.push(e.message));
   await page.addInitScript(seed=>localStorage.setItem('side-street-prototype-v1',JSON.stringify(seed)),seed);
   await page.goto(pathToFileURL(path.resolve('index.html')).href);
   const original=await page.evaluate(()=>localStorage.getItem('side-street-prototype-v1'));
   for(const locale of [...locales,'ko']){
    await page.locator('[data-language-select]').selectOption(locale);
    assert.equal(await page.locator('html').getAttribute('lang'),locale);
    assert.equal(await page.locator('.screen[data-screen="home"] .travel-eyebrow').innerText(),data[locale].ui.home_eyebrow,`${locale} home tagline`);
    const signCount=await page.evaluate(()=>KoniI18n.translate('간판 100개'));
    const expectedCount={ko:'간판 100개',en:'100 signs',ja:'看板 100枚','zh-CN':'100个招牌','zh-TW':'100 個招牌',vi:'100 biển hiệu'}[locale];
    assert.equal(signCount,expectedCount,`${locale} localized sign count`);
    assert.equal(await page.evaluate(()=>localStorage.getItem('side-street-prototype-v1')),original);
    assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false,`${locale} home ${width}`);
    if(width===390)await page.screenshot({path:`docs/qa-screenshots/qa-l10n-home-${locale}-recheck.png`});
    if(width===320&&locale==='vi')await page.screenshot({path:'test-results/i18n-home-vi-320.png'});
   }
   await page.locator('[data-action="main-tab"][data-tab="learn"]').click();
   await page.locator('[data-action="quiz-open"]').click();
   await page.locator('[data-action="quiz-start"]').click();
   const quiz=await page.evaluate(()=>JSON.parse(localStorage.getItem('side-street-prototype-v1')).quizSession);
   const question=await page.locator('.quiz-question').innerText();
   const originalMeaning=await page.locator(`[data-choice="${quiz.questions[0].id}"] .quiz-option-meaning`).innerText();
   for(const locale of locales){
    await page.evaluate(l=>KoniI18n.set(l),locale);
    await page.waitForTimeout(30);
    assert.equal(await page.locator('.quiz-question').innerText(),question);
    const q=quiz.questions[0];
    const option=page.locator(`[data-choice="${q.id}"] .quiz-option-meaning`);
    assert.equal(await option.innerText(),locale==='ko'?originalMeaning:data[locale].signs[q.id].meaning,`${locale} quiz meaning`);
    assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false,`${locale} quiz ${width}`);
    if(width===320&&locale==='vi')await page.screenshot({path:'test-results/i18n-quiz-vi-320.png'});
   }
   await page.locator(`[data-choice="${quiz.questions[0].id}"]`).click();
   for(const locale of [...locales,'ko']){
    await page.evaluate(l=>KoniI18n.set(l),locale);
    const s=await page.evaluate(()=>JSON.parse(localStorage.getItem('side-street-prototype-v1')));
    assert.equal(s.quizSession.answers.length,1);assert.equal(s.quizSession.answers[0].choice,s.quizSession.questions[0].id);
    assert.deepEqual(s.progress,seed.progress);
    assert.equal(await page.locator('.quiz-option:not(:disabled)').count(),0);
   }
   // Attributes must return to Korean too; user text must never be translated.
   await page.evaluate(()=>{
    const el=document.createElement('div');el.id='i18n-regression';
    el.innerHTML='<button aria-label="홈으로 돌아가기">홈</button><p data-i18n-ignore>홈</p><textarea>홈</textarea>';
    document.body.append(el);KoniI18n.apply();
   });
   for(const l of ['en','ja','ko'])await page.evaluate(l=>KoniI18n.set(l),l);
   assert.equal(await page.locator('#i18n-regression button').getAttribute('aria-label'),'홈으로 돌아가기');
   assert.equal(await page.locator('#i18n-regression button').innerText(),'홈');
   assert.equal(await page.locator('#i18n-regression [data-i18n-ignore]').innerText(),'홈');
   assert.equal(await page.locator('#i18n-regression textarea').inputValue(),'홈');
   assert.deepEqual(errors,[]);
   console.log(`PASS ${width}px: six locales, switch back, Korean quiz, stable answer/progress, attributes, user text`);
   await page.close();
  }
 }finally{await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
