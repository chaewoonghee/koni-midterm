const test=require('node:test'),assert=require('node:assert/strict'),fs=require('node:fs'),vm=require('node:vm');
const read=f=>JSON.parse(fs.readFileSync(f,'utf8'));
const plan=read('assets/expansion-100.json'),generated=read('assets/generated-signs.json'),real=read('assets/real-photos.json'),notes=read('assets/sign-notes.json'),quiz=read('assets/quiz-sentences.json');
const source=fs.readFileSync('src/app.js','utf8'),a=source.indexOf('  const cards=['),b=source.indexOf('  // Each displayed photograph',a);
const pronunciation=vm.runInNewContext(fs.readFileSync('src/pronunciation.js','utf8')+';Pronunciation');
const cards=vm.runInNewContext(source.slice(a,b)+';cards',{GENERATED_PHOTOS:generated,PHOTO_SOURCES:real,Pronunciation:pronunciation});
test('100 unique learning signs, 32 additions and the requested replacement',()=>{
 assert.equal(cards.length,100);for(const word of ['정찰제','무지','시식'])assert.ok(!cards.some(c=>c.ko===word));for(const word of ['영수증','일방통행'])assert.ok(cards.some(c=>c.ko===word));assert.equal(new Set(cards.map(c=>c.id)).size,100);assert.equal(new Set(cards.map(c=>c.ko)).size,100);
 assert.equal(plan.cards.length,32);assert.ok(plan.cards.some(c=>c.word==='고객센터'));assert.ok(!plan.cards.some(c=>c.word==='편의점'));
 const counts={};for(const c of cards)counts[c.category]=(counts[c.category]||0)+1;
 for(const category of ['food','shops','transport','places','notices'])assert.ok(counts[category]>=15,category);
});
test('each addition has an independent inspected photo, provenance and a bounded target region',()=>{
 const files=new Set();let photographs=0,examples=0;
 for(const c of plan.cards){const p=[...generated,...real].find(p=>p.cardId===c.cardId);assert.ok(p,c.word);assert.ok(fs.statSync('assets/'+p.file).size>1000);files.add(p.file);assert.equal(p.word,c.word);
  const [x,y,w,h]=p.region;assert.ok(x>=0&&y>=0&&w>0&&h>0&&x+w<=1&&y+h<=1,c.word);
  if(p.kind==='generated'){examples++;assert.ok(p.prompt.includes(c.word));assert.ok(p.generator);}else{photographs++;assert.match(p.source,/commons.wikimedia.org/);assert.ok(p.author&&p.license&&p.licenseUrl);}
 }
 assert.equal(files.size,32);assert.equal(photographs,3);assert.equal(examples,29);
});
test('new signs retain Korean explanations, unique quiz stems, reading aids and five translated explanations',()=>{
 const audio=read('typecast.config.json');
 for(const c of plan.cards){assert.equal(quiz[c.word].split('[빈칸]').length,2,c.word);assert.ok(notes[c.cardId].tip&&notes[c.cardId].context&&notes[c.cardId].phrase);assert.match(pronunciation.get(c.word),/^[a-z -]+$/);assert.equal(audio.phrases[c.cardId],c.word);
  for(const lang of ['en','ja','zh-CN','zh-TW','vi'])for(const field of ['meaning','context','tip'])assert.ok(read('locales/'+lang+'.json').signs[c.cardId][field]?.trim(),lang+' '+c.word+' '+field);
 }
 assert.equal(new Set(plan.cards.map(c=>quiz[c.word])).size,32);
});
