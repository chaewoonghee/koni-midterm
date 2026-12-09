const assert=require('node:assert/strict'),path=require('node:path'),{pathToFileURL}=require('node:url'),{chromium}=require(process.env.PLAYWRIGHT_PATH||'playwright');
(async()=>{const b=await chromium.launch({headless:true,channel:'msedge'});try{
 for(const scenario of [{ids:['food-sampling-sign','pharmacy-word'],index:0},{ids:['food-sampling-sign','pharmacy-word'],index:1},{ids:['brand-muji-word','food-sampling-sign','pharmacy-word'],index:2},{ids:['food-sampling-sign'],index:0}]){
  const p=await b.newPage({viewport:{width:390,height:844}});await p.goto(pathToFileURL(path.resolve('index.html')).href);
  await p.evaluate(scenario=>{localStorage.setItem('side-street-prototype-v1',JSON.stringify({version:1,onboarded:true,category:'all',progress:{'food-sampling-sign':{count:3},'brand-muji-word':{count:1},'pharmacy-word':{count:2,next:0,last:'right',streak:1}},savedPlaces:{'brand-muji':{savedAt:1},pharmacy:{savedAt:1}},session:{...scenario,category:'all',status:'paused',revealed:true,answers:scenario.ids.slice(0,scenario.index).map(id=>({id,rating:'right'})),excluded:['food-sampling-sign'],undo:{id:'food-sampling-sign',previous:null,index:0},mode:'learn'}}));},scenario);
  await p.reload();assert.equal(await p.locator('[data-screen="recovery"]').count(),0);
  await p.locator('[data-action="main-tab"][data-tab="learn"]').click();assert.equal(await p.locator('[data-topic="all"] .learning-category-count').innerText(),'100개');
  await p.locator('[data-action="learn-start"]').click();
  if(scenario.ids.includes('pharmacy-word'))await p.locator('[data-action="continue"]').click();
  const state=await p.evaluate(()=>JSON.parse(localStorage.getItem('side-street-prototype-v1')));
  assert.equal(state.progress['food-sampling-sign'],undefined);assert.equal(state.progress['brand-muji-word'],undefined);assert.equal(state.progress['pharmacy-word'].count,2);
  assert.equal(state.savedPlaces['brand-muji'],undefined);assert.ok(state.savedPlaces.pharmacy);
  assert.ok(!state.session.ids.includes('food-sampling-sign'));assert.ok(!state.session.ids.includes('brand-muji-word'));
  if(scenario.ids.includes('pharmacy-word')){assert.ok(state.session.ids.includes('pharmacy-word'));assert.equal(state.session.index,0);assert.equal(state.session.answers.length,0);assert.equal(state.session.undo,null);}
  await p.close();
 }
 console.log('PASS: retired sampling/MUJI cards removed from active/answered/only-card sessions, 100-card total, old progress/bookmarks cleaned and other records preserved.');
}finally{await b.close();}})().catch(e=>{console.error(e);process.exitCode=1;});
