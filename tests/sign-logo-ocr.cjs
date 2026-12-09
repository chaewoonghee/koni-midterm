const assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path'),{pathToFileURL}=require('node:url');
const {chromium}=require(process.env.PLAYWRIGHT_PATH||'playwright');
(async()=>{const browser=await chromium.launch({headless:true,channel:'msedge'});try{
 const page=await browser.newPage();await page.goto(pathToFileURL(path.resolve('index.html')).href);
 const input=process.env.OCR_REGRESSION_IMAGE?fs.readFileSync(process.env.OCR_REGRESSION_IMAGE).toString('base64'):null;
 const photo=await page.evaluate(async input=>{const c=document.createElement('canvas');c.width=389;c.height=194;const x=c.getContext('2d');
  if(input){const i=new Image();i.src='data:image/png;base64,'+input;await i.decode();x.drawImage(i,36,29,389,194,0,0,389,194);}
  else{x.fillStyle='#795038';x.fillRect(0,0,389,194);x.fillStyle='#ffe075';x.beginPath();x.arc(195,48,15,0,Math.PI*2);x.fill();x.fillStyle='#795038';x.beginPath();x.arc(203,42,15,0,Math.PI*2);x.fill();x.fillStyle='white';x.font='40px "Malgun Gothic"';x.fillText('심야식당',112,118);x.beginPath();x.moveTo(150,132);x.quadraticCurveTo(194,192,238,132);x.closePath();x.fill();x.fillRect(185,151,20,13);}
  return c.toDataURL('image/jpeg',.92);
 },input);
 const result=await page.evaluate(photo=>SignCapture.recognizeRegion(photo,new AbortController().signal),photo);console.log('Photo with decoration:',result);assert.equal(result.text,'심야식당');
 // Exercise the upload/read UI too, including its JPEG preprocessing.
 await page.locator('[data-action="start-intro"]').click();await page.locator('[data-action="close"]').click();await page.locator('[data-action="capture"]').click();
 await page.locator('#capture-gallery').setInputFiles({name:'restaurant.jpg',mimeType:'image/jpeg',buffer:Buffer.from(photo.split(',')[1],'base64')});await page.waitForSelector('#capture-text');await page.locator('[data-action="capture-read"]').click();
 await page.waitForFunction(()=>document.querySelector('#capture-text')?.value,{},{timeout:120000});assert.equal(await page.locator('#capture-text').inputValue(),'심야식당');
 console.log('PASS: restaurant name without bowl/moon text through region OCR and actual photo upload.');
}finally{await browser.close();}})().catch(e=>{console.error(e);process.exitCode=1;});
