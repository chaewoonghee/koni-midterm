/* Anonymous, owner-authorized reviews shared with the Android app. Notes stay local. */
const CommunityReviews = (() => {
 const base='https://koni-community-reviews.garden-boot-9725.chatgpt.site/api/community/';
 const escape=s=>String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
 let subject=null,rows=[],mine=null,cursor=null,loading=false,error='',generation=0,refresh=()=>{},draft='',rating=5,dirty=false;
 const drafts=new Map();
 function identity(){
  const key='koni-community-browser-identity-v1';let token=localStorage.getItem(key);
  if(!token){const bytes=crypto.getRandomValues(new Uint8Array(32));token=btoa(String.fromCharCode(...bytes)).replaceAll('+','-').replaceAll('/','_').replace(/=+$/,'');localStorage.setItem(key,token);}
  return token;
 }
 async function request(path,method='GET',body){
  const signal=AbortSignal.timeout?AbortSignal.timeout(15000):undefined;
  const response=await fetch(base+path,{method,signal,credentials:'omit',headers:{Authorization:'Bearer '+identity(),...(body?{'Content-Type':'application/json'}:{})},...(body?{body:JSON.stringify(body)}:{})});
  if(response.status===204)return {};
  const data=await response.json();if(!response.ok)throw Error(data.code||'unavailable');return data;
 }
 function remember(){if(subject)drafts.set(subject.kind+':'+subject.id,{draft,rating,dirty});}
 function open(value){remember();subject=value;generation++;loading=false;rows=[];mine=null;cursor=null;error='';const prior=drafts.get(value.kind+':'+value.id);draft=prior?.draft||'';rating=prior?.rating||5;dirty=!!prior?.dirty;load();}
 async function load(more=false){
  if(!subject||loading)return;loading=true;error='';const token=generation,current=subject;refresh();
  try{const data=await request('reviews?'+new URLSearchParams({kind:current.kind,subject:current.id,...(more&&cursor?{cursor}:{})}));if(token!==generation)return;
   rows=more?[...rows,...data.reviews]:data.reviews;mine=data.mine;cursor=data.cursor;
   if(!dirty){draft=mine?.text||'';rating=mine?.rating||5;}
  }catch{if(token===generation)error='공개 후기를 불러오지 못했어요. 인터넷 연결을 확인하고 다시 시도해 주세요.';}
  finally{if(token===generation){loading=false;refresh();}}
 }
 function cancel(){remember();generation++;loading=false;}
 function edit(text,value){draft=text;rating=value;dirty=true;remember();}
 async function publish(){
  if(loading)return;if(draft.trim().length<5||draft.trim().length>500){error='후기는 5~500자로 입력해 주세요.';refresh();return;}
  loading=true;error='';const token=generation,current=subject,body={subject:current,text:draft.trim(),rating,language:KoniI18n.locale};refresh();
  try{await request('reviews','PUT',body);if(token!==generation)return;dirty=false;drafts.delete(current.kind+':'+current.id);loading=false;await load();}
  catch{if(token===generation){loading=false;error='공개하지 못했어요. 작성한 내용은 유지됩니다. 연결 후 다시 시도해 주세요.';refresh();}}
 }
 async function remove(){if(!mine||loading||!confirm('작성한 공개 후기를 삭제할까요?'))return;const token=generation,id=mine.id;loading=true;refresh();try{await request('reviews/'+id,'DELETE');if(token!==generation)return;draft='';rating=5;dirty=false;remember();loading=false;await load();}catch{if(token===generation){loading=false;error='삭제하지 못했어요. 다시 시도해 주세요.';refresh();}}}
 async function report(id){if(loading||!confirm('이 후기를 신고할까요?'))return;try{await request('reviews/'+id+'/report','POST',{reason:'other'});alert('신고를 접수했어요.');}catch{alert('신고하지 못했어요. 다시 시도해 주세요.');}}
 function render(){return `<section class="screen" data-screen="reviews"><header class="topbar"><button class="icon-button" data-action="review-back" aria-label="뒤로">←</button><strong>공개 후기</strong><span></span></header><div class="scroll-body review-body"><h2 lang="ko">${escape(subject?.title)}</h2><p class="saved-description">장소 경험과 표현 활용 팁을 다른 사용자와 나눠 보세요.</p><button class="secondary" data-action="community-refresh" ${loading?'disabled':''}>새로고침</button><p role="status">${loading?'불러오는 중…':''}</p><p class="review-error" role="alert">${escape(error)}</p>${rows.map(r=>`<article class="review-item"><strong data-i18n-ignore>${escape(r.author)}</strong><span> ${'★'.repeat(r.rating)}</span><p data-i18n-ignore>${escape(r.text)}</p>${r.mine?'':`<button class="text-button" data-action="community-report" data-review="${r.id}">신고</button>`}</article>`).join('')}${!rows.length&&!loading&&!error?'<p>아직 공개 후기가 없어요.</p>':''}${cursor?'<button class="secondary" data-action="community-more">더 보기</button>':''}<h3>${mine?'공개 후기 수정':'공개 후기 작성'}</h3><form id="community-review-form"><label for="community-rating">평점</label><select id="community-rating">${[5,4,3,2,1].map(n=>`<option value="${n}" ${n===rating?'selected':''}>${n}</option>`).join('')}</select><label for="community-text">공개할 내용</label><textarea id="community-text" minlength="5" maxlength="500" required>${escape(draft)}</textarea><p class="foot-hint">공개 후기는 인터넷에 저장되며 다른 사용자에게 표시됩니다. 개인 메모는 공개되지 않아요. 브라우저 데이터를 삭제하면 후기 수정·삭제 권한을 복구할 수 없어요.</p><button class="primary" ${loading?'disabled':''}>${mine?'공개 후기 수정':'공개하기'}</button>${mine?'<button type="button" class="text-button" data-action="community-delete">내 공개 후기 삭제</button>':''}</form></div></section>`;}
 return {open,cancel,render,edit,publish,remove,report,load,configure:fn=>{refresh=fn;}};
})();
