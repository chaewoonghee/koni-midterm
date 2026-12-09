const assert=require('node:assert/strict'),{chromium}=require(process.env.PLAYWRIGHT_PATH),{pathToFileURL}=require('node:url'),path=require('node:path');
const codes=['ko','en','ja','zh-CN','zh-TW','vi'];
(async()=>{const b=await chromium.launch({headless:true,channel:'msedge'});try{
 const p=await b.newPage({viewport:{width:320,height:740},locale:'ko-KR'}),errors=[];p.on('pageerror',e=>errors.push(e.message));
 await p.addInitScript(()=>{
  localStorage.setItem('side-street-prototype-v1',JSON.stringify({version:1,onboarded:true,category:'all',progress:{},session:null,savedPlaces:{restaurant:{savedAt:Date.now()}},placeNotes:{restaurant:{text:'홈',updatedAt:Date.now()}}}));
  HTMLMediaElement.prototype.play=async function(){window.testAudio=this.src;};
 });
 await p.goto(pathToFileURL(path.resolve('index.html')).href);
 await p.locator('[data-action="topic"][data-topic="all"]').click();
 for(const l of codes){
  await p.evaluate(l=>KoniI18n.set(l),l);
  assert.equal(await p.locator('.romanization').innerText(),'yak-kkuk');
  await p.locator('[data-action="audio"]').click();
  assert.equal(await p.evaluate(()=>window.testAudio===TYPECAST_AUDIO['pharmacy-word']),true);
  await p.locator('[data-action="audio"]').click();
 }
 assert.equal(await p.evaluate(()=>Object.keys(TYPECAST_AUDIO).length),68);
 await p.locator('[data-action="right"]').click();
 await p.waitForFunction(()=>document.querySelector('.card-question')?.textContent==='환전');
 await p.locator('[data-action="compare"]').click();
 for(const l of codes){
  await p.evaluate(l=>KoniI18n.set(l),l);
  const text=require('../locales/'+l+'.json').ui.comparison_10;
  assert.equal(await p.locator('#sign-comparison .comparison-tip').innerText(),text);
  assert.ok(await p.locator('strong[lang="ko"]').allTextContents().then(words=>words.includes('환전')));
  assert.equal(await p.locator('#sign-comparison').evaluate(el=>el.open),true);
 }
 await p.locator('[data-action="close"]').click();
 await p.locator('[data-tab="saved"][data-action="main-tab"]').click();
 assert.equal((await p.locator('.place-note-preview').innerText()).trim(),'홈');
 await p.locator('[data-action="restaurant-guide"]').click();
 await p.locator('#guide-party').selectOption('4');
 for(const l of codes){
  await p.evaluate(l=>KoniI18n.set(l),l);
  const d=require('../locales/'+l+'.json');
  assert.equal(await p.locator('#guide-party').inputValue(),'4');
  assert.ok((await p.locator('.phrase-list').innerText()).includes('네 명이에요.'));
  assert.ok((await p.locator('.phrase-list').innerText()).includes(d.ui.party_count.replace('{count}','4')));
  assert.ok((await p.locator('.phrase-list').innerText()).includes(d.ui.party_size));
  assert.ok((await p.locator('.phrase-list').innerText()).includes(d.ui.restaurant_say));
  if(l!=='en')assert.doesNotMatch(await p.locator('.phrase-list').innerText(),/Party size|You can say/);
  await p.screenshot({path:`docs/qa-screenshots/qa-l10n-guide-${l}-recheck.png`});
  assert.equal(await p.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false);
 }
 await p.locator('[data-action="guide-back"]').click();
 await p.locator('[data-action="reviews"]').click();
 await p.locator('#review-text').fill('편하게 주문하고 즐겁게 식사했어요.');
 await p.locator('#review-form [type="submit"]').click();
 for(const l of codes){await p.evaluate(l=>KoniI18n.set(l),l);const copy=require('../locales/'+l+'.json').ui;assert.equal(await p.locator('.review-section-title').nth(1).innerText(),copy.review_title_edit);await p.screenshot({path:`docs/qa-screenshots/qa-l10n-review-saved-${l}-recheck.png`});}
 await p.locator('[data-action="review-back"]').click();
 await p.locator('[data-action="place-note"]').click();
 for(const l of codes){await p.evaluate(l=>KoniI18n.set(l),l);const copy=require('../locales/'+l+'.json').ui;assert.ok((await p.locator('.foot-hint').first().innerText()).includes(copy.memo_length));assert.doesNotMatch(await p.locator('.foot-hint').first().innerText(),/browser|ブラウザー|瀏覽器|浏览器|trình duyệt/);await p.screenshot({path:`docs/qa-screenshots/qa-l10n-note-${l}-recheck.png`});}
 await p.locator('#place-note-text').fill('아직 저장하지 않은 메모');
 await p.evaluate(()=>KoniI18n.set('ja'));
 assert.equal(await p.locator('#place-note-text').inputValue(),'아직 저장하지 않은 메모');
 assert.deepEqual(errors,[]);
 console.log('PASS six locales: original Korean audio, 68 clips, romanization, live comparison, four-person reply, private notes/drafts and 320px layout');
}finally{await b.close();}})().catch(e=>{console.error(e);process.exitCode=1;});
