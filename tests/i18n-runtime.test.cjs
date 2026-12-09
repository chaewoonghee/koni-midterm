const test=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const vm=require('node:vm');

const data=Object.fromEntries(['ko','en','ja','zh-CN','zh-TW','vi'].map(code=>[code,JSON.parse(fs.readFileSync(`locales/${code}.json`,'utf8'))]));
function runtime(language='ja-JP',saved=null){
  const listeners={};const stored=new Map(saved?[["koni-interface-language-v1",saved]]:[]);
  const document={documentElement:{},body:{},title:'',addEventListener:(name,fn)=>(listeners[name]||=[]).push(fn),dispatchEvent:event=>(listeners[event.type]||[]).forEach(fn=>fn(event)),createTreeWalker:()=>({nextNode:()=>null}),querySelector:()=>null,querySelectorAll:()=>[]};
  class Observer{observe(){}}
  const context={I18N_DATA:data,document,navigator:{languages:[language],language},localStorage:{getItem:key=>stored.get(key)||null,setItem:(key,value)=>stored.set(key,value)},NodeFilter:{SHOW_TEXT:4},MutationObserver:Observer,CustomEvent:class{constructor(type,options){this.type=type;Object.assign(this,options);}}};
  return {api:vm.runInNewContext(fs.readFileSync('src/i18n.js','utf8')+';KoniI18n',context),document,stored};
}

test('browser language is used initially, then the chosen language persists across visits',()=>{
  const first=runtime();assert.equal(first.api.locale,'ja');assert.equal(first.document.documentElement.lang,'ja');
  first.api.set('vi');assert.equal(first.document.documentElement.lang,'vi');assert.equal(first.stored.get('koni-interface-language-v1'),'vi');
  assert.equal(first.api.ui('language'),'Ngôn ngữ giao diện');
  assert.equal(runtime('ja-JP','zh-TW').api.locale,'zh-TW');
});

test('language changes translate UI and sign content while preserving Korean source',()=>{
  const {api}=runtime('en');
  const pharmacy={id:'pharmacy-word',ko:'약국',en:'Pharmacy',category:'places',context:'약을 살 수 있는 곳이에요.',tip:'약국 팁'};
  assert.equal(api.cardField(pharmacy,'meaning'),'Pharmacy');
  api.set('zh-CN');assert.equal(api.translate('홈'),'首页');assert.equal(api.cardField(pharmacy,'meaning'),'药店');
  const breakTime={id:'break-time-sign',ko:'브레이크 타임',en:'Break time',category:'food',context:'원문 설명',tip:''};
  assert.match(api.cardField(breakTime,'context'),/暂停接单/);
  api.set('ko');assert.equal(api.cardField(pharmacy,'meaning'),'Pharmacy');assert.equal(api.cardField(pharmacy,'context'),pharmacy.context);assert.equal(pharmacy.ko,'약국');
});

test('unsupported language selection falls back to English',()=>{
  const {api}=runtime('ko');api.set('fr');assert.equal(api.locale,'en');assert.equal(api.ui('home'),'Home');
});

test('Chinese regional variants and missing keys have safe fallbacks',()=>{
  assert.equal(runtime('zh-HK').api.locale,'zh-TW');
  assert.equal(runtime('zh-MO').api.locale,'zh-TW');
  assert.equal(runtime('zh').api.locale,'zh-CN');
  assert.equal(runtime('zh-Hans-SG').api.locale,'zh-CN');
  const {api}=runtime('ja');
  assert.equal(api.ui('missing_internal_identifier'),'');
  assert.equal(api.cardField({id:'unlisted',en:'New sign'},'meaning'),'New sign');
});

test('registered descriptions and tips return to the exact Korean source',()=>{
  const {api}=runtime('ko');
  const card={id:'pharmacy-word',en:'Pharmacy',...require('../assets/sign-notes.json')['pharmacy-word']};
  api.registerCards([card]);
  api.set('ja');
  const tip=api.cardField(card,'tip');
  assert.notEqual(tip,data.ja.topicTips.places);
  assert.equal(api.translate(card.tip),tip);
  api.set('ko');
  assert.equal(api.translate(tip),card.tip);
});
