const assert=require('node:assert/strict'),path=require('node:path'),{pathToFileURL}=require('node:url');
const {chromium}=require(process.env.PLAYWRIGHT_PATH||'playwright');
(async()=>{const browser=await chromium.launch({headless:true,channel:'msedge'});try{
 const page=await browser.newPage({viewport:{width:390,height:844}});
 await page.goto(pathToFileURL(path.resolve('index.html')).href);await page.evaluate(()=>localStorage.clear());await page.reload();await page.locator('[data-action="start-intro"]').click();
 await page.evaluate(()=>{const key='side-street-prototype-v1',s=JSON.parse(localStorage.getItem(key));s.session.ids[0]='line-four';s.session.index=0;localStorage.setItem(key,JSON.stringify(s));});await page.reload();await page.locator('[data-action="continue"]').click();
 for(const width of [390,320]){await page.setViewportSize({width,height:844});await page.waitForTimeout(300);
  const geometry=await page.evaluate(()=>{const circle=document.querySelector('#photo-focus'),rect=circle.getBoundingClientRect(),img=document.querySelector('#sign-photo').getBoundingClientRect(),style=getComputedStyle(circle),panel=document.querySelector('.card-content').getBoundingClientRect();return {width:rect.width,height:rect.height,radius:rect.width/2,diagonal:Math.hypot(img.width*.087,img.height*.017),borderRadius:style.borderRadius,background:style.backgroundColor,belowPhoto:panel.top>=document.querySelector('.photo-area').getBoundingClientRect().top+parseFloat(document.querySelector('.photo-area').style.getPropertyValue('--photo-visible-height')),connector:!!document.querySelector('.lens-connector'),dot:!!document.querySelector('#lens-connector-dot')};});
  assert.ok(Math.abs(geometry.width-geometry.height)<.1);assert.equal(geometry.borderRadius,'50%');assert.equal(geometry.background,'rgba(0, 0, 0, 0)');assert.ok(geometry.width>=geometry.diagonal+13);assert.equal(geometry.belowPhoto,true);assert.equal(geometry.connector,false);assert.equal(geometry.dot,false);
 }
 await page.setViewportSize({width:390,height:844});await page.waitForTimeout(300);await page.screenshot({path:'test-results/target-circle.png'});console.log('PASS: clear circular target and bottom panel outside photo at mobile widths.');
}finally{await browser.close();}})().catch(e=>{console.error(e);process.exitCode=1;});
