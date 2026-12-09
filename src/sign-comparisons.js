/* Curated contrasts: relationships are editorial, never inferred from spelling alone. */
const SignComparisons=(()=>{
 const groups=[
  {ids:['entrance-sign','exit'],type:'반대 뜻 · 비슷한 글자',tip:'입구는 들어가는 곳, 출구는 나가는 곳이에요.',en:'Enter through the entrance; leave through the exit.'},
  {ids:['boarding-sign','alighting-sign'],type:'반대 뜻',tip:'타는 곳은 탑승하는 곳, 내리는 곳은 하차하는 곳이에요.',en:'Board at the boarding area; get off at the alighting area.'},
  {ids:['prepay-sign','postpay-sign'],type:'비슷한 글자 · 결제 시점',tip:'선불은 이용 전에, 후불은 이용한 뒤에 결제해요.',en:'Pay before using the service for 선불; pay afterwards for 후불.'},
  {ids:['no-smoking','smoking-area'],type:'비슷한 글자 · 반대 안내',tip:'금연구역에서는 흡연할 수 없고, 흡연구역은 흡연하도록 지정된 곳이에요.',en:'Smoking is prohibited in 금연구역 and permitted in designated 흡연구역.'},
  {ids:['open','business-closed-sign'],type:'반대 뜻',tip:'영업 중은 손님을 받는 상태, 영업 종료는 그날 영업을 마친 상태예요.',en:'영업 중 means open; 영업 종료 means business has ended for the day.'},
  {ids:['service-ended-sign','business-closed-sign'],type:'비슷한 글자 · 쓰는 대상',tip:'운행 종료는 교통수단의 운행이 끝남, 영업 종료는 매장의 영업이 끝남을 뜻해요.',en:'운행 종료 refers to transport services; 영업 종료 refers to a business.'},
  {ids:['closed','temporarily-closed-sign'],type:'비슷한 뜻',tip:'오늘 휴무는 오늘 쉰다는 안내예요. 임시휴무는 일시적으로 쉬는 것으로 기간이 하루보다 길 수도 있어요.',en:'오늘 휴무 means closed today. 임시휴무 means a temporary closure of unspecified duration.'},
  {ids:['break-time-sign','business-closed-sign'],type:'비슷한 상황 · 재개 여부',tip:'브레이크 타임은 영업 도중 잠시 쉬는 시간, 영업 종료는 그날 영업을 마친 상태예요.',en:'A break is a pause during business hours; closing ends business for the day.'},
  {ids:['sold-out','ingredients-sold-out-sign'],type:'비슷한 뜻 · 품절 이유',tip:'품절은 판매할 재고가 없는 상태, 재료 소진은 준비한 재료가 떨어졌다는 안내예요.',en:'품절 means an item is sold out; 재료 소진 specifically means ingredients have run out.'},
  {ids:['no-entry-sign','staff-only-sign'],type:'비슷한 글자 · 출입 대상',tip:'출입금지는 들어가지 말라는 안내예요. 관계자 외 출입금지는 허가된 관계자만 들어갈 수 있어요.',en:'출입금지 prohibits entry; 관계자 외 출입금지 allows authorized personnel only.'},
  {ids:['exchange-word','transfer-sign'],type:'비슷한 글자',tip:'환전은 돈의 통화를 바꾸는 것, 환승은 다른 교통수단이나 노선으로 갈아타는 것이에요.',en:'환전 exchanges currency; 환승 transfers between transport services or lines.'},
  {ids:['exit','emergency-exit-sign'],type:'비슷한 뜻 · 이용 상황',tip:'출구는 일반적인 나가는 길, 비상구는 비상 상황에 대피하는 출구예요.',en:'출구 is a general exit; 비상구 is an emergency escape exit.'},
  {ids:['bank-word','atm-sign'],type:'비슷한 용도 · 시설과 기기',tip:'은행은 금융 업무를 보는 곳, 현금인출기는 현금을 찾는 기기예요.',en:'은행 is a bank; 현금인출기 is a cash machine.'},
  {ids:['entrance-word','entrance-sign'],type:'비슷한 글자 · 출입 방향',tip:'출입구는 들어가거나 나오는 통로를 함께 가리키고, 입구는 들어가는 곳을 뜻해요.',en:'출입구 can serve entry and exit; 입구 refers specifically to an entrance.'}
 ];
 const escape=s=>String(s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
 function forCard(id,cards){const byId=new Map(cards.map(c=>[c.id,c]));return groups.filter(g=>g.ids.includes(id)&&g.ids.every(x=>byId.has(x))).map(g=>({...g,cards:g.ids.map(x=>byId.get(x))}));}
 function highlighted(word,other){let start=0,end=0;while(start<Math.min(word.length,other.length)&&word[start]===other[start])start++;while(end<Math.min(word.length,other.length)-start&&word[word.length-1-end]===other[other.length-1-end])end++;const stop=word.length-end;return escape(word.slice(0,start))+`<mark>${escape(word.slice(start,stop))}</mark>`+escape(word.slice(stop));}
 function render(id,cards,assets,credits={}){const matches=forCard(id,cards);if(!matches.length)return '';return `<details class="sign-comparison" id="sign-comparison"><summary><span>헷갈리는 표현 비교</span><small>${matches.length}가지 비교</small><span class="comparison-chevron" aria-hidden="true">⌄</span></summary><div class="comparison-body"><p class="comparison-intro">다른 글자에 색을 표시했어요. 두 표현의 차이를 살펴보세요.</p>${matches.map(g=>`<section class="comparison-pair"><h3>${escape(g.type)}</h3><div class="comparison-grid">${g.cards.map((c,i)=>`<div class="comparison-item${c.id===id?' comparison-current':''}"><span class="comparison-tag">${c.id===id?'지금 학습 중':'함께 비교'}</span><img src="${assets[c.imageAsset||c.asset]}" alt="${escape(c.ko)} 간판 사진" loading="lazy" draggable="false"><strong lang="ko">${highlighted(c.ko,g.cards[1-i].ko)}</strong>${c.romanization?`<span class="comparison-reading" lang="en">${escape(c.romanization)}</span>`:''}<span class="comparison-meaning">${typeof KoniI18n==='undefined'?escape(c.en):KoniI18n.fieldMarkup(c,'meaning')}</span>${credits[c.id]?`<div class="comparison-photo-credit">${credits[c.id]}</div>`:''}</div>`).join('')}</div><p class="comparison-tip">${escape(g.tip)}</p><p class="comparison-tip-en" lang="en" data-i18n-ignore>${escape(g.en)}</p></section>`).join('')}<p class="comparison-note">비교 표현은 학습 진도에 추가되지 않아요. 사진 종류와 출처는 각 간판의 사진 출처에서 확인할 수 있어요.</p></div></details>`;}
 return {forCard,render};
})();
