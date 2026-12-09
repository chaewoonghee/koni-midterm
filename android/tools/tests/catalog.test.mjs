import test from 'node:test';
import assert from 'node:assert/strict';
import {extractCatalog, validateCatalog} from '../export-catalog.mjs';

test('final merged catalog has 100 signs, normalized categories, 16 brands and 68 clips', async () => {
  const data = await extractCatalog();
  validateCatalog(data, {expectedCount: 100});
  assert.deepEqual(Object.fromEntries(['food','shops','transport','places','notices'].map(k => [k,data.signs.filter(s=>s.category===k).length])), {food:23,shops:20,transport:22,places:15,notices:20});
  assert.equal(data.signs.filter(s=>s.brand).length,16);
  assert.equal(data.signs.filter(s=>s.audio).length,68);
  assert.equal(data.signs.find(s=>s.id==='pharmacy-word').translations.ko.meaning,'Pharmacy');
  assert.equal(data.signs.find(s=>s.id==='sold-out').category,'shops');
  for (const id of ['fixed-price-sign','brand-muji-word','food-sampling-sign']) assert.ok(!data.signs.some(s=>s.id===id));
});

test('all six translations, provenance, readings, quiz and OCR corpus are retained', async () => {
  const data = await extractCatalog();
  for(const sign of data.signs) {
    for(const language of data.languages) for(const field of ['meaning','context','tip']) assert.ok(sign.translations[language][field]?.trim(),`${sign.id}/${language}/${field}`);
    if(sign.phrase) for(const language of data.languages) {
      const translation=sign.translations[language].phrase;
      assert.ok(translation?.trim(),`${sign.id}/${language}/phrase`);
      if(language==='ko') assert.equal(translation,sign.phrase);
      else {
        assert.notEqual(translation,sign.phrase,`${sign.id}/${language}: example was not translated`);
        assert.notEqual(translation,sign.translations[language].context,`${sign.id}/${language}: definition used as example translation`);
      }
    }
    assert.ok(sign.reading && sign.quiz.split('[빈칸]').length===2);
    assert.ok(sign.photo.kind==='generated' ? sign.photo.prompt : sign.photo.source && sign.photo.license);
  }
  assert.ok(data.registeredText.length>0 && data.comparisons.length>0 && data.restaurant.phrases.arrival.length>0);
  assert.equal(data.ocrCorpus.length,100);
});

test('invalid coordinates, duplicate ID, missing translation or tampered file block bundle', async () => {
  const original = await extractCatalog();
  for(const mutate of [d=>d.signs[0].region=[-1,0,1,1],d=>d.signs[1].id=d.signs[0].id,d=>d.signs[0].translations.ja.tip='',d=>d.signs[0].translations.vi.phrase='',d=>d.files[0].sha256='0'.repeat(64),d=>d.files[0].source='assets/missing.jpg']) {
    const data=structuredClone(original); mutate(data);
    assert.throws(()=>validateCatalog(data));
  }
});

test('runtime contract accepts a 101st sign while baseline acceptance still detects changed count', async () => {
  const data = await extractCatalog();
  data.signs.push({...structuredClone(data.signs[0]),id:'future-sign',ko:'추가 표현',brand:false});
  validateCatalog(data);
  assert.equal(data.signs.length,101);
  assert.throws(()=>validateCatalog(data,{expectedCount:100}));
});

test('restaurant guide keeps all four situations and translated copy for each phrase', async () => {
  const data = await extractCatalog();
  const groups = data.restaurant.phrases;
  assert.deepEqual(Object.keys(groups), ['arrival','order','meal','pay']);
  assert.deepEqual(Object.values(groups).map(rows=>rows.length), [4,7,4,5]);
  for(const rows of Object.values(groups)) for(const row of rows) assert.ok(row.ko?.trim() && row.en?.trim());
  for(const language of data.languages) {
    const ui = data.locales[language].ui;
    for(let index=0; index<=28; index++) assert.ok(ui[`restaurant_phrase_${index}`]?.trim(), `${language}/restaurant_phrase_${index}`);
    for(const key of ['restaurant_title','restaurant_intro','guide_staff','guide_you','guide_reply','guide_alternative','party_size','party_count','guide_offline_note']) assert.ok(ui[key]?.trim(), `${language}/${key}`);
  }
});
