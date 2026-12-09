// Execute only the project's local data initialization, never its browser/event code.
import {readFileSync, writeFileSync, mkdirSync} from 'node:fs';
import {resolve, dirname} from 'node:path';
import {fileURLToPath} from 'node:url';
import {createHash} from 'node:crypto';
import vm from 'node:vm';

const root=resolve(dirname(fileURLToPath(import.meta.url)),'../..');
const text=p=>readFileSync(resolve(root,p),'utf8').replace(/\r\n/g,'\n');
const json=p=>JSON.parse(text(p));
const sha=p=>createHash('sha256').update(readFileSync(resolve(root,p))).digest('hex');
const languages=['ko','en','ja','zh-CN','zh-TW','vi'];
const output=resolve(root,'android/adapters/src/main/assets/koni/catalog.json');
const manifest=resolve(root,'android/adapters/bundle-files.tsv');
const requireValue=(value,message)=>{if(!value)throw Error(message);};

export async function extractCatalog() {
  const generated=json('assets/generated-signs.json'), real=json('assets/real-photos.json');
  const source=text('src/app.js');
  const pronunciation=vm.runInNewContext(text('src/pronunciation.js')+';Pronunciation');
  const start=source.indexOf('  const cards=['), end=source.indexOf('  KoniI18n.registerCards(cards);',start);
  requireValue(start>=0 && end>start,'final card extraction boundary changed');
  const cards=JSON.parse(JSON.stringify(vm.runInNewContext(source.slice(start,end)+';cards',{
    GENERATED_PHOTOS:generated,PHOTO_SOURCES:real,Pronunciation:pronunciation,SIGN_NOTES:json('assets/sign-notes.json'),
  })));
  const locales=Object.fromEntries(languages.map(l=>[l,json(`locales/${l}.json`)]));
  const audio=json('assets/audio/manifest.json').clips, quiz=json('assets/quiz-sentences.json');
  const files=new Map();
  function file(source) {
    const path=source.replace(/^assets\//,'');
    files.set(path,{path,source,sha256:sha(source)});
    return path;
  }
  const signs=cards.map(c=>{
    const image=c.imageAsset||c.asset;
    const initialPrompt=text('assets/PROVENANCE.md').split(`## ${image}.png\n`)[1]?.split('\n## ')[0]?.trim();
    const photo=[...generated,...real].find(p=>p.id===image)||(['restaurant','station','laundry'].includes(image)?{
      id:image,file:image+'.png',kind:'generated',generator:'OpenAI ImageGen',prompt:initialPrompt,
    }:null);
    requireValue(photo,`photo metadata missing: ${c.id}/${image}`);
    // The prototype shows an English gloss even when the interface language is Korean.
    const translations={ko:{meaning:c.en,context:c.context,tip:c.tip,phrase:c.phrase||''}};
    for(const l of languages.slice(1)) translations[l]={...locales[l].signs[c.id]};
    return {id:c.id,ko:c.ko,category:c.category,brand:c.id.startsWith('brand-'),reading:c.romanization,
      region:c.region,hint:c.hint,phrase:c.phrase||'',quiz:quiz[c.ko],translations,
      photo:{...photo,kind:photo.kind==='generated'?'generated':'real',file:file('assets/'+photo.file)},
      audio:audio[c.id]?file('assets/audio/'+audio[c.id].file):null};
  });
  const comparisons=vm.runInNewContext(text('src/sign-comparisons.js').replace('return {forCard,render};','return {groups};')+';SignComparisons.groups');
  const restaurant=vm.runInNewContext(text('src/restaurant-guide.js').replace('return {render,reset:', 'return {tabs,phrases,render,reset:')+';({tabs:RestaurantGuide.tabs,phrases:RestaurantGuide.phrases})');
  const dailySource=text('src/daily-sign.js');
  const daily=vm.runInNewContext(dailySource.replace('return {key,id};','return {key,id,ids,epoch};')+';({ids:DailySign.ids,epoch:DailySign.epoch})');
  return JSON.parse(JSON.stringify({version:1,languages,signs,dailyIds:daily.ids,dailyEpoch:new Date(daily.epoch*86400000).toISOString().slice(0,10),
    locales,comparisons,restaurant,registeredText:json('assets/known-sign-text.json'),
    ocrCorpus:signs.map(s=>({signId:s.id,imageFile:s.photo.file,region:s.region,expectedText:s.ko,evidence:'curated catalog text; not a successful OCR prediction'})),
    logo:file('assets/brand-logo.png'),files:[...files.values()].sort((a,b)=>a.path.localeCompare(b.path))}));
}

export function validateCatalog(data,{expectedCount}={}) {
  if(expectedCount!==undefined)requireValue(data.signs.length===expectedCount,'baseline count changed');
  requireValue(new Set(data.signs.map(s=>s.id)).size===data.signs.length,'duplicate ID');
  requireValue(new Set(data.signs.map(s=>s.ko)).size===data.signs.length,'duplicate Korean expression');
  const ids=new Set(data.signs.map(s=>s.id)), paths=new Set(data.files.map(f=>f.path));
  for(const f of data.files) {
    requireValue(/^assets\//.test(f.source)&&!f.source.includes('..')&&!f.path.includes('..'),'unsafe path');
    requireValue(f.source==='assets/'+f.path && sha(f.source)===f.sha256,'file missing or SHA-256 mismatch: '+f.source);
  }
  for(const s of data.signs) {
    const [x,y,w,h]=s.region;
    requireValue(s.region.length===4&&[x,y,w,h].every(Number.isFinite)&&x>=0&&y>=0&&w>0&&h>0&&x+w<=1.000001&&y+h<=1.000001,'invalid region: '+s.id);
    requireValue(['food','shops','transport','places','notices'].includes(s.category),'invalid category');
    requireValue(s.reading&&s.quiz?.split('[빈칸]').length===2,'missing reading or quiz: '+s.id);
    for(const l of languages)for(const field of ['meaning','context','tip'])requireValue(s.translations[l]?.[field]?.trim(),'missing translation: '+s.id+'/'+l+'/'+field);
    if(s.phrase)for(const l of languages)requireValue(s.translations[l]?.phrase?.trim(),'missing example translation: '+s.id+'/'+l);
    requireValue(paths.has(s.photo.file)&&(!s.audio||paths.has(s.audio)),'unlisted reference');
    requireValue(s.photo.kind==='generated'?s.photo.prompt&&s.photo.generator:s.photo.source&&s.photo.author&&s.photo.license&&s.photo.licenseUrl,'missing provenance: '+s.id);
  }
  requireValue(data.dailyIds.length===7&&new Set(data.dailyIds).size===7&&data.dailyIds.every(id=>ids.has(id)),'invalid daily rotation');
  for(const group of data.comparisons)requireValue(group.ids.every(id=>ids.has(id)),'broken comparison');
}

if(process.argv[1] && resolve(process.argv[1])===fileURLToPath(import.meta.url)) {
  const data=await extractCatalog(); validateCatalog(data,{expectedCount:100});
  const encoded=JSON.stringify(data,null,2)+'\n';
  const fileList=data.files.map(f=>`${f.source}\t${f.path}\t${f.sha256}`).join('\n')+'\n';
  if(process.argv.includes('--check')) {
    requireValue(text('android/adapters/src/main/assets/koni/catalog.json')===encoded,'catalog stale: run export-catalog.mjs');
    requireValue(text('android/adapters/bundle-files.tsv')===fileList,'file list stale');
  } else { mkdirSync(dirname(output),{recursive:true});writeFileSync(output,encoded);writeFileSync(manifest,fileList); }
  console.log(`PASS catalog: ${data.signs.length} signs / ${data.signs.filter(s=>s.brand).length} brands / ${data.signs.filter(s=>s.audio).length} clips`);
}
