/* Offline restaurant phrases: English explanations of staff questions and usable replies. */
const RestaurantGuide=(()=>{
 const escape=s=>String(s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
 const tabs=[['arrival','입장·인사'],['order','주문'],['meal','식사 중'],['pay','계산·마무리']];
 const phrases={
  arrival:[
   {ko:'안녕하세요.',en:'Hello.'},
   {ko:'몇 분이세요?',alt:'몇 명이에요?',en:'How many people are in your party?',staff:true,note:'The staff is asking how many people came with you, including yourself.',party:true},
   {ko:'예약하셨어요?',en:'Do you have a reservation?',staff:true,note:'The staff is asking whether you booked a table.',reply:'예약 안 했어요.',replyEn:'I don’t have a reservation.'},
   {ko:'드시고 가세요, 포장하세요?',en:'For here or to go?',staff:true,note:'The staff is asking whether you will eat here or take the food away.',reply:'여기서 먹고 갈게요.',replyEn:'I’ll eat here.',other:'포장해 주세요.',otherEn:'To go, please.'}
  ],
  order:[
   {ko:'주문하시겠어요?',en:'Are you ready to order?',staff:true,note:'The staff is asking whether you would like to place your order now.',reply:'네, 주문할게요.',replyEn:'Yes, I’m ready to order.'},
   {ko:'메뉴판 주세요.',en:'Could I have the menu, please?'},
   {ko:'이거 하나 주세요.',en:'I’ll have one of this, please.',note:'Point to the item on the menu.'},
   {ko:'추천해 주세요.',en:'What would you recommend?'},
   {ko:'맵나요?',en:'Is it spicy?'},
   {ko:'덜 맵게 해 주세요.',en:'Please make it less spicy.'},
   {ko:'포장해 주세요.',en:'To go, please.'}
  ],
  meal:[
   {ko:'물 좀 주세요.',en:'Could I have some water, please?'},
   {ko:'휴지 좀 주세요.',en:'Could I have some napkins, please?'},
   {ko:'반찬 더 주세요.',en:'Could I have some more side dishes, please?'},
   {ko:'화장실 어디예요?',en:'Where is the restroom?'}
  ],
  pay:[
   {ko:'계산해 주세요.',en:'I’d like to pay, please.'},
   {ko:'카드 돼요?',en:'Can I pay by card?'},
   {ko:'영수증 주세요.',en:'Could I have a receipt, please?'},
   {ko:'잘 먹었습니다.',en:'Thank you for the meal.'},
   {ko:'감사합니다.',en:'Thank you.'}
  ]
 };
 let tab='arrival',party=2;
 const names=['한','두','세','네','다섯','여섯','일곱','여덟','아홉','열'];
 const audio=ko=>`<button class="phrase-audio" data-action="guide-speak" data-phrase="${escape(ko)}" aria-label="${escape(ko)} 발음 듣기"><svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" aria-hidden="true"><path d="m11 5-6 4H2v6h3l6 4V5m4 3a6 6 0 0 1 0 8m3-11a10 10 0 0 1 0 14"/></svg></button>`;
 const reply=(ko,en)=>`<div class="phrase-reply"><span>${KoniI18n.ui("restaurant_say")}</span><div class="phrase-line"><strong lang="ko">${escape(ko)}</strong>${audio(ko)}</div><p lang="en">${escape(en)}</p></div>`;
 function render(name){return `<div class="scroll-body restaurant-guide"><div class="guide-heading"><span class="kicker">식당에서 쓰는 한국어</span><h2 class="serif">${escape(name)}</h2><p>인사부터 주문·계산까지, 상황에 맞게 골라 보세요.</p><p lang="en">Useful Korean for your restaurant visit.</p></div><div class="guide-tabs" role="group" aria-label="식당 상황 선택">${tabs.map(([id,label])=>`<button data-action="guide-tab" data-tab="${id}" aria-pressed="${tab===id}">${label}</button>`).join('')}</div><div class="phrase-list">${phrases[tab].map(p=>`<article class="phrase-card ${p.staff?'staff-phrase':''}"><span class="phrase-role">${p.staff?'직원이 물어봐요 · Staff asks':'내가 말해요 · You say'}</span><div class="phrase-line"><h3 lang="ko">${p.ko}</h3>${audio(p.ko)}</div>${p.alt?`<p class="phrase-alternative">이렇게도 물어봐요: <strong lang="ko">${p.alt}</strong>${audio(p.alt)}</p>`:''}<p class="phrase-english" lang="en">${p.en}</p>${p.note?`<p class="phrase-explanation" lang="en">${p.note}</p>`:''}${p.party?`<label class="party-label" for="guide-party"><span>${KoniI18n.ui("party_size")}</span><select id="guide-party">${Array.from({length:10},(_,i)=>`<option value="${i+1}" ${party===i+1?'selected':''}>${KoniI18n.ui("people_count").replace("{count}",i+1)}</option>`).join('')}</select></label>${reply(names[party-1]+' 명이에요.',KoniI18n.ui('party_count').replace('{count}',party))}`:''}${p.reply?reply(p.reply,p.replyEn):''}${p.other?reply(p.other,p.otherEn):''}</article>`).join('')}</div><p id="guide-audio-status" role="status" class="foot-hint"></p><p class="foot-hint">일반적인 식당 표현이에요. 영어 뜻은 인터넷 없이 볼 수 있어요.</p></div>`;}
 return {render,reset:()=>{tab='arrival';},setTab:id=>{if(tabs.some(t=>t[0]===id))tab=id;},setParty:n=>{if(Number.isInteger(n)&&n>=1&&n<=10)party=n;}};
})();
