/* Offline-first interface localization. The Korean sign text remains canonical. */
const KoniI18n=(()=>{
  const supported=['ko','en','ja','zh-CN','zh-TW','vi'],storageKey='koni-interface-language-v1';
  const labels=Object.fromEntries(supported.map(code=>[code,I18N_DATA[code].name]));
  const koreanToKey=new Map(Object.entries(I18N_DATA.ko.ui).map(([key,value])=>[value,key]));
  const textSources=new WeakMap(),lastText=new WeakMap(),attributeSources=new WeakMap(),lastAttribute=new WeakMap();
  const uiKeys=new Map(),signFields=new Map(),canonicalCards=new Map();
  for(const data of Object.values(I18N_DATA))for(const [key,value] of Object.entries(data.ui))if(!uiKeys.has(value))uiKeys.set(value,key);
  function registerCards(cards){for(const card of cards){canonicalCards.set(card.id,card);for(const field of ['meaning','context','tip']){const original=field==='meaning'?card.en:card[field];if(original)signFields.set(original,[card.id,field]);for(const data of Object.values(I18N_DATA)){const value=data.signs?.[card.id]?.[field];if(value)signFields.set(value,[card.id,field]);}}}}
  let current='en',observer=null;
  function normalize(code){if(!code)return null;const value=String(code).trim().replace(/_/g,'-').toLowerCase();if(['zh-tw','zh-hk','zh-mo','zh-hant'].includes(value)||value.startsWith('zh-hant-'))return'zh-TW';if(value==='zh'||value==='zh-cn'||value==='zh-sg'||value==='zh-hans'||value.startsWith('zh-hans-'))return'zh-CN';const base=value.split('-')[0];return supported.includes(base)?base:null;}
  function initial(){try{const saved=localStorage.getItem(storageKey);if(saved&&supported.includes(saved))return saved;}catch{}for(const language of navigator.languages||[navigator.language||'']){const match=normalize(language);if(match)return match;}return'en';}
  function translate(source){const trimmed=source.trim();if(!trimmed)return source;let result;
    const field=signFields.get(trimmed);if(field)return source.replace(trimmed,cardField(canonicalCards.get(field[0]),field[1]));
    let key=koreanToKey.get(trimmed)||uiKeys.get(trimmed);
    if(key){result=I18N_DATA[current].ui[key]||I18N_DATA.en.ui[key]||trimmed;}
    else result=trimmed;
    const dynamic=key?null:translateDynamic(result,trimmed);if(dynamic!==null)result=dynamic;
    const leading=source.match(/^\s*/)?.[0]||'',trailing=source.match(/\s*$/)?.[0]||'';
    return leading+result+trailing;
  }
  function translateDynamic(value,source){
    let m;
    if((m=source.match(/^\/\s*(\d+)\s*완료$/)))return '/ '+m[1]+' '+ui('completed_suffix');
    if((m=source.match(/^(\d+)\s*\/\s*(\d+)개 학습$/)))return ui('learned_fraction').replace('{done}',m[1]).replace('{total}',m[2]);
    if((m=source.match(/^(\d+)개$/))){const n=m[1];return current==='en'?`${n} words`:current==='ja'?`${n}語`:current==='zh-CN'?`${n}个词`:current==='zh-TW'?`${n} 個詞`:current==='vi'?`${n} từ`:`${n}개`;}
    if((m=source.match(/^(\d+)\s*\/\s*(\d+)\s*문제$/))){const [,a,b]=m;return current==='en'?`${a} / ${b} questions`:current==='ja'?`${a} / ${b} 問`:current==='zh-CN'?`第 ${a} / ${b} 题`:current==='zh-TW'?`第 ${a} / ${b} 題`:current==='vi'?`Câu ${a} / ${b}`:`${a} / ${b} 문제`;}
    if(source==='곧')return current==='en'?'Soon':current==='ja'?'まもなく':current==='zh-CN'?'即将':current==='zh-TW'?'即將':current==='vi'?'Sắp tới':'곧';
    if((m=source.match(/^(\d+)분 후$/))){const n=m[1];return current==='en'?`in ${n} min`:current==='ja'?`${n}分後`:current==='zh-CN'?`${n}分钟后`:current==='zh-TW'?`${n}分鐘後`:current==='vi'?`sau ${n} phút`:`${n}분 후`;}
    if((m=source.match(/^(\d+)시간 후$/))){const n=m[1];return current==='en'?`in ${n} hr`:current==='ja'?`${n}時間後`:current==='zh-CN'?`${n}小时后`:current==='zh-TW'?`${n}小時後`:current==='vi'?`sau ${n} giờ`:`${n}시간 후`;}
    if((m=source.match(/^간판\s*(\d+)개$/))){const n=m[1];return current==='en'?`${n} signs`:current==='ja'?`看板 ${n}枚`:current==='zh-CN'?`${n}个招牌`:current==='zh-TW'?`${n} 個招牌`:current==='vi'?`${n} biển hiệu`:`간판 ${n}개`;}
    if((m=source.match(/^(\d+)\s*\/\s*(\d+)\s*완료$/))){const [,a,b]=m;return current==='en'?`${a} / ${b} complete`:current==='ja'?`${a} / ${b} 完了`:current==='zh-CN'?`已完成 ${a} / ${b}`:current==='zh-TW'?`已完成 ${a} / ${b}`:current==='vi'?`${a} / ${b} hoàn thành`:`${a} / ${b} 완료`;}
    if((m=source.match(/^남은 간판\s*(\d+)개\s*·\s*현재 카드 포함$/))){const n=m[1];return current==='en'?`${n} signs left · including this card`:current==='ja'?`残り ${n}枚 · このカードを含む`:current==='zh-CN'?`剩余${n}个招牌 · 含当前卡片`:current==='zh-TW'?`剩餘 ${n} 個招牌 · 包含目前卡片`:current==='vi'?`${n} biển hiệu còn lại · bao gồm thẻ này`:`남은 간판 ${n}개 · 현재 카드 포함`;}
    return null;
  }
  function sourceFor(node){const previous=textSources.get(node),applied=lastText.get(node);if(previous===undefined||node.data!==applied)textSources.set(node,node.data);return textSources.get(node);}
  function shouldSkip(node){const parent=node.parentElement;if(!parent)return true;if(parent.closest('script,style,textarea,[contenteditable="true"],[lang="ko"]:not(html),[data-i18n-ignore],[data-i18n-sign],[data-i18n-progress],[data-i18n-key]'))return true;return false;}
  function apply(root=document.body){if(!root)return;document.documentElement.lang=current;document.title=`koni — ${I18N_DATA[current].ui.tagline||I18N_DATA.en.ui.tagline}`;document.querySelector('meta[name="description"]')?.setAttribute('content',I18N_DATA[current].ui.tagline||I18N_DATA.en.ui.tagline);const walker=document.createTreeWalker(root,NodeFilter.SHOW_TEXT);let node;while((node=walker.nextNode())){if(shouldSkip(node))continue;const source=sourceFor(node),value=translate(source);if(node.data!==value)node.data=value;lastText.set(node,value);}
    const attrs=['aria-label','placeholder','title','alt'];const elements=root.querySelectorAll?.('[aria-label],[placeholder],[title],img[alt]')||[];for(const el of elements)for(const name of attrs){if(!el.hasAttribute(name)||el.closest('[data-i18n-ignore]'))continue;const key=el.tagName+':'+name;let memo=attributeSources.get(el);if(!memo){memo={};attributeSources.set(el,memo);}let applied=lastAttribute.get(el)||{};if(memo[key]===undefined||el.getAttribute(name)!==applied[key])memo[key]=el.getAttribute(name);const original=memo[key],translated=translate(original);if(el.getAttribute(name)!==translated)el.setAttribute(name,translated);applied[key]=translated;lastAttribute.set(el,applied);}
    for(const el of root.querySelectorAll?.('[data-i18n-sign]')||[]){const card=canonicalCards.get(el.dataset.i18nSign);if(!card)continue;const value=cardField(card,el.dataset.i18nField||'meaning');if(el.textContent!==value)el.textContent=value;el.lang=current==='ko'&&(!el.dataset.i18nField||el.dataset.i18nField==='meaning')?'en':current;}
    for(const el of root.querySelectorAll?.('[data-i18n-key]')||[]){const value=ui(el.dataset.i18nKey);if(el.textContent!==value)el.textContent=value;}
    for(const el of root.querySelectorAll?.('[data-i18n-progress]')||[]) {const value=' / '+el.dataset.i18nProgress+' '+ui('completed_suffix');if(el.textContent!==value)el.textContent=value;}
    for(const select of document.querySelectorAll('[data-language-select]'))select.value=current;
  }
  function set(code){const next=supported.includes(code)?code:'en';if(next===current){apply();return;}current=next;try{localStorage.setItem(storageKey,current);}catch{}apply();document.dispatchEvent(new CustomEvent('koni:locale-change',{detail:{locale:current}}));}
  function menu(){return `<label class="language-control"><span class="visually-hidden">${I18N_DATA[current].ui.language||I18N_DATA.en.ui.language}</span><select data-language-select aria-label="${I18N_DATA[current].ui.language||I18N_DATA.en.ui.language}">${supported.map(code=>`<option value="${code}">${labels[code]}</option>`).join('')}</select></label>`;}
  function sign(id,field,fallback=''){const record=I18N_DATA[current].signs?.[id];return record?.[field]||I18N_DATA.en.signs?.[id]?.[field]||fallback;}
  function cardField(card,field){if(current==='ko'){if(field==='meaning')return card?.en||card?.ko||'';return card?.[field]||'';}const record=I18N_DATA[current].signs?.[card?.id]||I18N_DATA.en.signs?.[card?.id]||{};if(field==='meaning'){const fallback=card?.en||card?.ko||'',key=uiKeys.get(fallback);return record.meaning||(key?ui(key):fallback);}if(record[field])return record[field];if(field==='context')return card?.context||'';if(field==='tip')return card?.tip||'';return card?.[field]||'';}
  const escape=s=>String(s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  function fieldMarkup(card,field='meaning'){return `<span data-i18n-sign="${escape(card.id)}" data-i18n-field="${field}">${escape(cardField(card,field))}</span>`;}
  function ui(key){return I18N_DATA[current].ui[key]||I18N_DATA.en.ui[key]||I18N_DATA.ko.ui[key]||'';}
  function snapshot(){const translations={};for(const [key,source] of Object.entries(I18N_DATA.ko.ui))translations[source]=ui(key);for(const [source,[id,field]] of signFields)translations[source]=cardField(canonicalCards.get(id),field);return {locale:current,translations};}
  function start(){current=initial();document.addEventListener('change',event=>{if(event.target.matches('[data-language-select]'))set(event.target.value);});apply();observer=new MutationObserver(records=>{for(const record of records){if(record.type==='characterData'){const node=record.target;if(node.data!==lastText.get(node))textSources.set(node,node.data);}for(const added of record.addedNodes||[]){if(added.nodeType===Node.TEXT_NODE)textSources.set(added,added.data);}}apply();});observer.observe(document.body,{subtree:true,childList:true,characterData:true});}
  return{start,set,menu,sign,cardField,fieldMarkup,registerCards,ui,snapshot,get locale(){return current;},translate,apply};
})();
KoniI18n.start();
