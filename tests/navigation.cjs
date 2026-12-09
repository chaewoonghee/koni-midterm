const assert=require('node:assert/strict');
const path=require('node:path');
const {pathToFileURL}=require('node:url');
const {chromium}=require(process.env.PLAYWRIGHT_PATH||'playwright');
(async()=>{
  const browser=await chromium.launch({headless:true,channel:'msedge'});
  try{
    const page=await browser.newPage({viewport:{width:390,height:844}});
    const errors=[];page.on('pageerror',error=>errors.push(error.message));
    const action=name=>page.locator(`[data-action="${name}"]`);
    const tab=name=>page.locator(`.main-nav-item[data-tab="${name}"]`);
    const screen=()=>page.locator('[data-screen]').getAttribute('data-screen');
    const session=()=>page.evaluate(()=>JSON.parse(localStorage.getItem('side-street-prototype-v1')).session);
    await page.goto(pathToFileURL(path.resolve('index.html')).href);
    await page.evaluate(()=>localStorage.clear());await page.reload();
    assert.equal(await page.locator('.main-navigation').count(),0);
    await action('start-intro').click();await action('reveal').click();
    const original=await session();await action('close').click();
    assert.equal(await tab('home').getAttribute('aria-current'),'page');
    assert.deepEqual(await page.locator('.main-nav-item').allTextContents(),['홈','학습','사진 읽기','여행 수첩','더보기']);
    await tab('photo').click();assert.equal(await screen(),'capture');
    await tab('photo').click();assert.equal(await screen(),'capture');
    await tab('saved').click();assert.equal(await screen(),'saved');
    await tab('more').click();assert.equal(await screen(),'more');
    await action('photo-library').click();assert.equal(await screen(),'photo-library');
    await action('photo-library-back').click();assert.equal(await screen(),'more');
    await action('offline').click();assert.equal(await screen(),'offline');
    assert.equal(await tab('more').getAttribute('aria-current'),'page');
    await tab('more').click();await action('settings').click();assert.equal(await screen(),'settings');
    await tab('learn').click();assert.equal(await screen(),'learn');
    assert.equal(await tab('learn').getAttribute('aria-current'),'page');
    assert.equal(await page.locator('[data-action="learn-topic"]').count(),7);
    assert.equal(await page.locator('[data-action="learn-topic"][data-topic="all"] .learning-category-count').innerText(),'69개');
    assert.deepEqual(await session(),{...original,status:'paused'});
    assert.equal(await action('continue').count(),0);
    await action('learn-start').click();
    await action('continue').click();assert.equal(await screen(),'lesson');
    assert.equal(await page.locator('.main-navigation').count(),0);
    const resumed=await session();assert.equal(resumed.index,original.index);assert.equal(resumed.revealed,true);assert.deepEqual(resumed.ids,original.ids);
    await action('close').click();
    await tab('learn').click();
    await page.locator('[data-action="learn-topic"][data-topic="food"]').click();
    assert.equal(await page.locator('[data-action="learn-topic"][data-topic="food"]').getAttribute('aria-checked'),'true');
    assert.deepEqual((await session()).ids,original.ids);
    await action('learn-start').click();await action('dismiss').click();assert.equal(await screen(),'learn');
    assert.deepEqual((await session()).ids,original.ids);
    await action('learn-start').click();await action('confirm-start').click();
    assert.equal(await screen(),'lesson');assert.equal((await session()).category,'food');
    const foodIds=['takeout','snacks',...[...require('../assets/generated-signs.json'),...require('../assets/real-photos.json')].filter(p=>p.newCard&&p.category==='food').map(p=>p.cardId)];
    assert.ok((await session()).ids.every(id=>foodIds.includes(id)));
    await action('close').click();await tab('learn').click();
    await page.locator('[data-action="learn-topic"][data-topic="brands"]').click();
    await action('learn-start').click();await action('confirm-start').click();
    assert.equal((await session()).ids.length,17);assert.ok((await session()).ids.every(id=>id.startsWith('brand-')));
    await action('close').click();
    for(const [width,height] of [[390,844],[320,568]]){
      await page.setViewportSize({width,height});
      for(const name of ['home','learn','photo','saved','more']){
        await tab(name).click();
        const geometry=await page.evaluate(()=>{
          const nav=document.querySelector('.main-navigation').getBoundingClientRect();
          const view=document.querySelector('.app>.screen').getBoundingClientRect();
          return {navTop:nav.top,navBottom:nav.bottom,viewBottom:view.bottom,overflow:document.documentElement.scrollWidth>innerWidth};
        });
        assert.ok(geometry.navBottom<=height,`${name}: menu fits viewport`);
        assert.ok(geometry.viewBottom<=geometry.navTop,`${name}: content does not overlap menu`);
        assert.equal(geometry.overflow,false);
      }
    }
    await page.setViewportSize({width:390,height:844});await tab('home').click();
    await page.waitForTimeout(250);await page.screenshot({path:'test-results/navigation-home.png'});
    await tab('more').click();await page.waitForTimeout(250);await page.screenshot({path:'test-results/navigation-more.png'});
    await tab('learn').click();await page.waitForTimeout(250);await page.screenshot({path:'test-results/learning-categories.png'});
    await page.setViewportSize({width:320,height:568});await page.screenshot({path:'test-results/learning-categories-small.png'});
    assert.deepEqual(errors,[]);
    console.log('PASS: five navigation tabs, more menu destinations, archive return, preserved learning session, hidden lesson dock, unobstructed 390px/320px layouts.');
  }finally{await browser.close();}
})().catch(error=>{console.error(error);process.exitCode=1;});
