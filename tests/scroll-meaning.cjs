const assert=require('node:assert/strict'),path=require('node:path'),{pathToFileURL}=require('node:url');
const {chromium}=require(process.env.PLAYWRIGHT_PATH||'playwright');
(async()=>{const b=await chromium.launch({headless:true,channel:'msedge'});try{
 for(const viewport of [{width:320,height:568},{width:390,height:844},{width:1100,height:1000}]){
  const c=await b.newContext({viewport,hasTouch:true,isMobile:viewport.width<500}),p=await c.newPage(),cdp=await c.newCDPSession(p),errors=[];
  p.on('pageerror',e=>errors.push(e.message));
  const a=n=>p.locator(`[data-action="${n}"]`),saved=()=>p.evaluate(()=>JSON.parse(localStorage.getItem('side-street-prototype-v1')));
  async function touch(x,y,dx,dy){await cdp.send('Input.dispatchTouchEvent',{type:'touchStart',touchPoints:[{x,y,id:1}]});for(let i=1;i<=12;i++)await cdp.send('Input.dispatchTouchEvent',{type:'touchMove',touchPoints:[{x:x+dx*i/12,y:y+dy*i/12,id:1}]});await cdp.send('Input.dispatchTouchEvent',{type:'touchEnd',touchPoints:[]});await p.waitForTimeout(350);}
  await p.goto(process.env.TEST_URL||pathToFileURL(path.resolve('index.html')).href);await p.locator('[data-action="topic"][data-topic="all"]').click();
  assert.equal(await a('reveal').count(),0);assert.equal(await a('right').isEnabled(),true);
  const layout=await p.locator('.card-deck').evaluate(e=>{const front=e.querySelector('.study-card').getBoundingClientRect(),backs=[...e.querySelectorAll('.deck-back')].map(b=>b.getBoundingClientRect());return {header:document.querySelector('.lesson-top').getBoundingClientRect().height,track:document.querySelector('.progress-track').getBoundingClientRect().height,sideVisible:backs.some(b=>b.right>front.right+1),noBottomStack:backs.every(b=>b.bottom<=front.bottom+1)};});
  assert.ok(layout.header<=44.5&&layout.track<=3.5,'compact progress header');
  assert.ok(layout.sideVisible&&layout.noBottomStack,'card edges appear beside the front card');
  await p.waitForFunction(()=>document.querySelector('#sign-photo').naturalWidth>0);
  await p.waitForFunction(()=>document.querySelector('.photo-area').getBoundingClientRect().height<=380.5);
  const geometry=await p.locator('.photo-area').evaluate(e=>{const photo=e.getBoundingClientRect(),body=document.querySelector('.lesson-body').getBoundingClientRect(),meaning=document.querySelector('.card-content').getBoundingClientRect();return {photoTop:photo.top-body.top,photoHeight:photo.height,meaningAfterPhoto:meaning.top>=photo.bottom};});
  assert.ok(geometry.photoTop<160&&geometry.photoHeight<=380.5&&geometry.meaningAfterPhoto,`photo is near the title; meaning follows naturally: ${JSON.stringify(geometry)}`);
  const heart=await p.locator('.lesson-toolbar .place-save').evaluate(e=>{const b=e.getBoundingClientRect(),i=e.querySelector('svg').getBoundingClientRect(),title=document.querySelector('.category-badge').getBoundingClientRect();return {x:Math.abs(b.x+b.width/2-i.x-i.width/2),y:Math.abs(b.y+b.height/2-i.y-i.height/2),besideTitle:b.left>=title.right};});
  assert.ok(heart.x<1&&heart.y<1&&heart.besideTitle,'heart is centered beside the title');
  assert.equal(await p.locator('.lesson-toolbar .place-save,.lesson-toolbar .reviews-link').count(),2);
  let area=await p.locator('.photo-area').boundingBox(),body=await p.locator('.lesson-body').boundingBox();
  let y=Math.max(area.y,body.y)+Math.min(100,(body.y+body.height-Math.max(area.y,body.y))/2);
  await touch(area.x+area.width*.75,y,-area.width*.5,0);
  assert.equal((await saved()).session.index,1);assert.equal((await saved()).session.answers.length,1);
  area=await p.locator('.photo-area').boundingBox();body=await p.locator('.lesson-body').boundingBox();y=Math.max(area.y,body.y)+100;
  await touch(area.x+area.width*.5,y,0,-90);assert.equal((await saved()).session.index,1);
  await p.locator('.translation').scrollIntoViewIfNeeded();assert.ok(await p.locator('.lesson-body').evaluate(e=>e.scrollTop)>0);
  assert.equal(await p.locator('.card-content').evaluate(e=>getComputedStyle(e).maxHeight),'none');
  await a('right').click();await p.waitForTimeout(350);assert.equal((await saved()).session.index,2);
  assert.equal(await p.locator('.lesson-body').evaluate(e=>e.scrollTop),0);
  await a('undo').click();assert.equal((await saved()).session.index,1);
  await a('close').click();await p.reload();await p.locator('[data-action="topic"][data-topic="all"]').click();assert.equal((await saved()).session.index,1);assert.equal(await a('reveal').count(),0);
  assert.equal(await p.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false);assert.deepEqual(errors,[]);
  console.log('PASS',viewport.width,'meaning below photo; one swipe/one rating; vertical scroll; buttons; undo; resume; no overflow');await c.close();
 }
}finally{await b.close();}})().catch(e=>{console.error(e);process.exitCode=1;});
