const test=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');

const languages=['ko','en','ja','zh-CN','zh-TW','vi'];
const locales=Object.fromEntries(languages.map(code=>[code,JSON.parse(fs.readFileSync(`locales/${code}.json`,'utf8'))]));

test('all six locale files provide the same complete UI key set',()=>{
  const expected=Object.keys(locales.en.ui).sort();
  for(const code of languages){
    assert.deepEqual(Object.keys(locales[code].ui).sort(),expected,`${code} UI keys`);
    for(const key of expected){
      assert.ok(typeof locales[code].ui[key]==='string'&&locales[code].ui[key].trim(),`${code}.${key} is missing`);
      assert.deepEqual((locales[code].ui[key].match(/\{[a-z]+\}/g)||[]).sort(),(locales.en.ui[key].match(/\{[a-z]+\}/g)||[]).sort(),`${code}.${key} interpolation slots`);
    }
  }
});

test('translated learning content covers every sign ID and all travel topics',()=>{
  const ids=Object.keys(locales.en.signs).sort();
  assert.equal(ids.length,100);
  for(const code of languages.slice(1)){
    assert.deepEqual(Object.keys(locales[code].signs).sort(),ids,`${code} sign IDs`);
    for(const id of ids)for(const field of ['meaning','context','tip'])assert.ok(locales[code].signs[id][field]?.trim(),`${code}.${id}.${field}`);
    assert.equal(new Set(ids.map(id=>locales[code].signs[id].tip)).size,100,`${code} has a distinct tip for each sign`);
    assert.ok(locales[code].contextTemplate?.includes('{meaning}'),`${code} context template`);
    assert.deepEqual(Object.keys(locales[code].topicTips).sort(),['brands','food','notices','places','shops','transport']);
  }
  for(const code of languages.slice(1))for(const id of ['break-time-sign','prepay-sign','postpay-sign','self-service-sign','ingredients-sold-out-sign','one-menu-sign','staff-only-sign','remove-shoes-sign'])assert.ok(locales[code].signs[id].context?.trim(),`${code}.${id}.context`);
});

test('Korean study text remains separate from translated meanings',()=>{
  const KoreanQuiz=require('../assets/quiz-sentences.json');
  const app=fs.readFileSync('src/app.js','utf8');
  assert.match(app,/<h2 class="quiz-question" lang="ko"/);
  assert.ok(app.includes("'data-choice=\"'+id+'\" "));
  assert.equal(KoreanQuiz['약국'].split('[빈칸]').length,2);
  assert.ok(locales.en.signs['pharmacy-word'].meaning==='Pharmacy');
});
