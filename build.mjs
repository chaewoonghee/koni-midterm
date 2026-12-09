import {readFile,writeFile} from 'node:fs/promises';
const root=new URL('./',import.meta.url);
const text=async path=>readFile(new URL(path,root),'utf8');
const assets={};
const typecastAudio={};
try {
  const manifest=JSON.parse(await text('assets/audio/manifest.json'));
  for(const [id,clip] of Object.entries(manifest.clips||{})) {
    const bytes=await readFile(new URL(`assets/audio/${clip.file}`,root));
    const mime=clip.format==='wav'?'audio/wav':'audio/mpeg';
    typecastAudio[id]=`data:${mime};base64,${bytes.toString('base64')}`;
  }
} catch {}
assets.brandLogo=`data:image/png;base64,${(await readFile(new URL('assets/brand-logo.png',root))).toString('base64')}`;
assets.homeTraveler=`data:image/png;base64,${(await readFile(new URL('assets/home-traveler.png',root))).toString('base64')}`;
const comparisonScript=await text('src/sign-comparisons.js');
const nearbyScript=await text('src/nearby-places.js');
const nearbyCss=await text('src/nearby-theme.css');
const comparisonCss=await text('src/comparison-theme.css');
const offlineScript=(await text('src/offline-pack.js')).replace("/*__COMPARISON_SOURCE__*/''",()=>JSON.stringify(comparisonScript)).replace("/*__COMPARISON_CSS__*/''",()=>JSON.stringify(comparisonCss));
const photos=JSON.parse(await text('assets/real-photos.json'));
const generated=JSON.parse(await text('assets/generated-signs.json'));
for(const photo of generated){const bytes=await readFile(new URL(`assets/${photo.file}`,root));assets[photo.id]=`data:image/jpeg;base64,${bytes.toString('base64')}`;}
for(const photo of photos){const bytes=await readFile(new URL(`assets/${photo.file}`,root));assets[photo.id]=`data:image/jpeg;base64,${bytes.toString('base64')}`;}
for(const name of ['restaurant','station','laundry']) {
  const bytes=await readFile(new URL(`assets/${name}.png`,root));
  assets[name]=`data:image/png;base64,${bytes.toString('base64')}`;
}
const phraseReadings=JSON.parse(await text('assets/phrase-readings.json'));
const pronunciationScript=(await text('src/pronunciation.js')).replace('  return {get:',()=>`  Object.assign(readings,${JSON.stringify(phraseReadings)});\n  return {get:`);
let html=await text('src/template.html');
const quizSentences=JSON.parse(await text('assets/quiz-sentences.json'));
const i18nScript=await text('src/i18n.js');
const locales={};
for(const locale of ['ko','en','ja','zh-CN','zh-TW','vi']) locales[locale]=JSON.parse(await text(`locales/${locale}.json`));
const webUi=JSON.parse(await text('src/web-ui.json'));
for(const [key,values] of Object.entries(webUi))for(const [i,locale] of ['ko','en','ja','zh-CN','zh-TW','vi'].entries())locales[locale].ui[key]=values[i];
const localeKeys=Object.keys(locales.en.ui).sort().join('\n');
for(const [locale,data] of Object.entries(locales)) if(Object.keys(data.ui).sort().join('\n')!==localeKeys) throw Error(`Locale keys differ: ${locale}`);
const quizScript=(await text('src/quiz.js')).replace('/*__QUIZ_SENTENCES__*/{}',()=>JSON.stringify(quizSentences));
html=html.replace('/*__QUIZ__*/',()=>quizScript);
html=html.replace('/*__I18N_DATA__*/',()=>JSON.stringify(locales));
html=html.replace('/*__I18N__*/',()=>i18nScript);
html=html.replace('/*__BRAND_LOGO__*/',()=>assets.brandLogo);
html=html.replace('/*__TYPECAST_AUDIO__*/',()=>JSON.stringify(typecastAudio));
html=html.replace('/*__PRONUNCIATION__*/',()=>pronunciationScript);
html=html.replace('/*__OFFLINE_PACK__*/',()=>offlineScript);
html=html.replace('/*__SIGN_COMPARISONS__*/',()=>comparisonScript);
html=html.replace('/*__NEARBY_PLACES__*/',()=>nearbyScript);
html=html.replace('/*__PHOTOS__*/',()=>JSON.stringify(photos));
html=html.replace('/*__GENERATED_PHOTOS__*/',()=>JSON.stringify(generated));
const signNotes=JSON.parse(await text('assets/sign-notes.json'));
html=html.replace('/*__SIGN_NOTES__*/',()=>JSON.stringify(signNotes));
const inferenceScript=await text('src/korean-inference.js');
const koreanOcrScript=await text('src/korean-ocr.js');
const archiveScript=await text('src/photo-archive.js');
html=html.replace('/*__PHOTO_ARCHIVE__*/',()=>archiveScript);
html=html.replace('/*__KOREAN_INFERENCE__*/',()=>inferenceScript);
html=html.replace('/*__KOREAN_OCR__*/',()=>koreanOcrScript);
const captureScript=await text('src/capture.js');
html=html.replace('/*__CAPTURE__*/',()=>captureScript);
const verticalOCR=await text('src/vertical-ocr.js');
html=html.replace('/*__VERTICAL_OCR__*/',()=>verticalOCR);
const translationScript=await text('src/translation.js');
html=html.replace('/*__TRANSLATION__*/',()=>translationScript);
const restaurantGuide=await text('src/restaurant-guide.js');
const dailySign=await text('src/daily-sign.js');
const knownText=JSON.parse(await text('assets/known-sign-text.json'));
const wordLens=(await text('src/word-lens.js')).replace('/*__KNOWN_SIGN_TEXT__*/[]',()=>JSON.stringify(knownText));
html=html.replace('/*__WORD_LENS__*/',()=>wordLens);
html=html.replace('/*__RESTAURANT_GUIDE__*/',()=>restaurantGuide);
html=html.replace('/*__DAILY_SIGN__*/',()=>dailySign);
const appSource=await text('src/app.js');
const finalRender=appSource.lastIndexOf('  render();');
if(finalRender<0)throw Error('App initialization boundary missing');
const currentApp=(await text('src/community-reviews.js'))+'\n'+appSource.slice(0,finalRender)+(await text('src/web-current.js'))+'\n'+appSource.slice(finalRender);
for(const [token,value] of [['/*__STYLES__*/',(await text('src/styles.css'))+'\n'+(await text('src/global-theme.css'))+'\n'+(await text('src/reference-theme.css'))+'\n'+(await text('src/buddy-theme.css'))+'\n'+(await text('src/travel-theme.css'))+'\n'+(await text('src/deck-theme.css'))+'\n'+(await text('src/navigation-theme.css'))+'\n'+comparisonCss+'\n'+nearbyCss+'\n'+await text('src/web-current.css')],['/*__MODEL__*/',await text('src/model.js')],['/*__APP__*/',currentApp],['/*__ASSETS__*/',JSON.stringify(assets)]]) html=html.replace(token,()=>value);
await writeFile(new URL('index.html',root),html,'utf8');
console.log(`Built self-contained index.html (${(Buffer.byteLength(html)/1048576).toFixed(1)} MB)`);
