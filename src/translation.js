/* MyMemory public API: no key, photos or private translation-memory uploads. */
const SignTranslation=(()=>{
  const cache=new Map();
  const knownPlaceNames={
    '인정국수':{
      en:'Injeong Guksu (Korean noodle shop)',
      ja:'インジョングクス（韓国の麺料理店）',
      'zh-CN':'Injeong Guksu（韩国面馆）',
      'zh-TW':'Injeong Guksu（韓國麵店）',
      vi:'Quán mì Hàn Quốc Injeong Guksu'
    }
  };
  async function translate(text,signal,target='en'){
    target=['en','ja','zh-CN','zh-TW','vi'].includes(target)?target:'en';
    text=String(text).trim();
    if(!text)throw Error('번역할 글자를 입력해 주세요.');
    if(new TextEncoder().encode(text).length>500)throw Error('글자가 길어요. 번역할 부분만 남겨 주세요. 한 번에 최대 500바이트(한글 약 160자)까지 지원해요.');
    const known=knownPlaceNames[text.replace(/\s+/g,'')];if(known?.[target])return known[target];
    const cacheKey=target+'\0'+text;if(cache.has(cacheKey))return cache.get(cacheKey);
    const url=new URL('https://api.mymemory.translated.net/get');url.searchParams.set('q',text);url.searchParams.set('langpair','ko|'+target);url.searchParams.set('mt','1');
    const response=await fetch(url,{signal,credentials:'omit',referrerPolicy:'no-referrer'});
    if(response.status===429)throw Error('오늘의 무료 번역 한도를 사용했어요. 나중에 다시 시도해 주세요.');
    if(!response.ok)throw Error('번역 서비스에 연결하지 못했어요. 잠시 후 다시 시도해 주세요.');
    const data=await response.json();
    if(data.quotaFinished||Number(data.responseStatus)===429)throw Error('오늘의 무료 번역 한도를 사용했어요. 나중에 다시 시도해 주세요.');
    if(Number(data.responseStatus)!==200||typeof data.responseData?.translatedText!=='string'||!data.responseData.translatedText.trim())throw Error('번역 결과를 받지 못했어요. 글자를 확인하고 다시 시도해 주세요.');
    const result=data.responseData.translatedText.trim();cache.set(cacheKey,result);if(cache.size>100)cache.delete(cache.keys().next().value);return result;
  }
  return {translate};
})();
if(typeof module!=='undefined')module.exports=SignTranslation;
