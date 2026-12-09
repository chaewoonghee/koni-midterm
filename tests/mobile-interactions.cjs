const assert=require('node:assert/strict'),path=require('node:path'),{pathToFileURL}=require('node:url');
const {chromium,devices}=require(process.env.PLAYWRIGHT_PATH||'playwright');
(async()=>{const browser=await chromium.launch({headless:true,channel:'msedge'});try{for(const device of ['iPhone 13','Pixel 7']){
 const ctx=await browser.newContext({...devices[device]});const p=await ctx.newPage(),cdp=await ctx.newCDPSession(p),errors=[];p.on('pageerror',e=>errors.push(e.message));
 const action=n=>p.locator(`[data-action="${n}"]`),stored=()=>p.evaluate(()=>JSON.parse(localStorage.getItem('side-street-prototype-v1')));
 async function touch(x,y,dx,dy){await cdp.send('Input.dispatchTouchEvent',{type:'touchStart',touchPoints:[{x,y,id:1}]});for(let i=1;i<=12;i++){await cdp.send('Input.dispatchTouchEvent',{type:'touchMove',touchPoints:[{x:x+dx*i/12,y:y+dy*i/12,id:1}]});await p.waitForTimeout(16);}await cdp.send('Input.dispatchTouchEvent',{type:'touchEnd',touchPoints:[]});await p.waitForTimeout(280);}
 await p.goto(pathToFileURL(path.resolve('index.html')).href);await p.waitForTimeout(250);
 assert.equal(await p.locator('.topic').count(),6);const scroller=await p.locator('.scroll-body').boundingBox();await touch(scroller.x+scroller.width*.5,scroller.y+scroller.height*.85,0,-Math.min(260,scroller.height*.5));assert.ok(await p.locator('.scroll-body').evaluate(e=>e.scrollTop)>50,'first visit categories can be reached by vertical touch');
 await p.locator('.topic[data-topic="notices"]').scrollIntoViewIfNeeded();await p.screenshot({path:`test-results/${device.replaceAll(' ','-')}-categories-fixed.png`});await p.locator('.topic[data-topic="notices"]').click();assert.equal((await stored()).category,'notices');await p.locator('.topic[data-topic="all"]').click();await action('start-intro').click();await p.waitForTimeout(200);
 async function photoSwipe(direction,vertical=false,short=false){await p.locator('.lesson-body').evaluate(e=>e.scrollTop=0);const a=await p.locator('.photo-area').boundingBox();await touch(a.x+a.width*(direction<0?.75:.25),a.y+Math.min(110,a.height*.35),vertical?3:(short?22:a.width*.5)*direction,vertical?-90:5);}
 await photoSwipe(-1);assert.equal((await stored()).session.revealed,true);assert.equal((await stored()).session.index,0);
 await photoSwipe(-1,false,true);assert.equal((await stored()).session.index,0);
 await photoSwipe(-1,true);assert.equal((await stored()).session.index,0,'vertical touch does not rate');
 await photoSwipe(-1);assert.equal((await stored()).session.index,1);assert.equal((await stored()).session.answers[0].rating,'left');
 await action('reveal').click();await photoSwipe(1);assert.equal((await stored()).session.index,2);assert.equal((await stored()).session.answers[1].rating,'right');
 await action('close').click();assert.equal(await p.locator('.topic').count(),6);assert.equal(await p.locator('.session-mix').count(),0);assert.equal(await p.locator('[data-screen="home"] .bottom-actions').count(),0);assert.equal(await action('start').count(),0);assert.ok(await p.locator('[data-tab="learn"]').isVisible());await p.locator('.topic[data-topic="places"]').scrollIntoViewIfNeeded();await p.screenshot({path:`test-results/${device.replaceAll(' ','-')}-compact-home.png`});assert.deepEqual(errors,[]);await ctx.close();console.log(device+': first-visit six categories, vertical touch scroll, left/right real touch swipes, short-drag safety and home without start footer passed');
 }}finally{await browser.close();}})().catch(e=>{console.error(e);process.exitCode=1;});

