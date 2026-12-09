/* Live POI lookup uses the same-origin server; no provider keys or user location are persisted. */
const NearbyPlaces=(()=>{
 const definitions={
  'tourist-information-sign':['관광안내소','관광안내소',''],
  'customer-service-sign':['고객센터','고객센터',''],
  'post-office-sign':['우체국','우체국',''],
  'hospital-sign':['병원','병원','HP8'],
  'emergency-room-sign':['응급실','응급실',''],
  'police-station-sign':['경찰서','경찰서',''],
  'lost-property-sign':['분실물센터','분실물센터',''],
  'information-desk-sign':['안내데스크','안내데스크',''],
  'coin-laundry-sign':['코인세탁소','코인세탁소',''],
  'bus-stop-sign':['버스 정류장','버스정류장',''],
  'airport-railroad-sign':['공항철도','공항철도역',''],
  'pharmacy-word':['약국','약국','PM9'],'bank-word':['농협은행','농협은행','BK9'],
  'exchange-word':['환전소','환전소',''],'restroom':['화장실','공중화장실',''],
  'laundry':['세탁소','세탁소',''],'repairs':['옷 수선점','옷수선',''],
  'rest-area':['휴게소','휴게소',''],'atm-sign':['현금인출기','현금인출기',''],
  'storage-lockers-sign':['물품보관함','물품보관함',''],
  'smoking-area':['흡연구역','흡연구역',''],
  'taxi-stand-sign':['택시 승강장','택시승강장',''],'platform-sign':['기차역·지하철역','역',''],
  'takeout':['음식점','음식점','FD6'],'snacks':['분식집','분식','FD6'],
  'entrance-word':['지하철역','지하철역','SW8'],'exit':['지하철역','지하철역','SW8']
 };
 const escape=s=>String(s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
 function profile(card){if(!card)return null;if(card.id.startsWith('brand-'))return {label:card.ko,query:card.ko,category:''};const d=definitions[card.id];return d?{label:d[0],query:d[1],category:d[2]}:null;}
 let tmapReady=false;
 let target=null,position=null,results=[],status='idle',message='',mode='walk',sequence=0,controller=null,refresh=()=>{};
 const modes={walk:['도보','walking'],traffic:['대중교통','transit'],car:['자동차','driving']};
 function cancel(){sequence++;controller?.abort();controller=null;}
 function open(p){cancel();target=p;position=null;results=[];status='idle';message='';mode='walk';tmapReady=false;if(/^https?:$/.test(location.protocol)){const requestedTarget=target;fetch('/api/map-services',{cache:'no-store'}).then(r=>r.ok?r.json():{}).then(data=>{if(requestedTarget===target){tmapReady=data.tmap===true;refresh();}}).catch(()=>{});}}
 function naverUrl(path,params){const appname=/^https?:$/.test(location.protocol)?location.origin+location.pathname:'http://localhost/koni';const tail=path+'?'+new URLSearchParams({...params,appname});return /Android/i.test(navigator.userAgent)?'intent://'+tail+'#Intent;scheme=nmap;action=android.intent.action.VIEW;category=android.intent.category.BROWSABLE;package=com.nhn.android.nmap;end':'nmap://'+tail;}
 function routeUrl(provider,item){if(!position)return '';if(provider==='naver')return naverUrl('route/'+({walk:'walk',traffic:'public',car:'car'}[mode]),{slat:position.lat,slng:position.lng,sname:'현재 위치',dlat:item.lat,dlng:item.lng,dname:item.name});if(provider==='tmap')return '/maps/tmap?'+new URLSearchParams({kind:'route',name:item.name,lat:item.lat,lng:item.lng});if(provider==='kakao')return `https://map.kakao.com/link/by/${mode}/${encodeURIComponent('현재 위치')},${position.lat},${position.lng}/${encodeURIComponent(item.name)},${item.lat},${item.lng}`;return 'https://www.google.com/maps/dir/?'+new URLSearchParams({api:'1',origin:`${position.lat},${position.lng}`,destination:`${item.lat},${item.lng}`,travelmode:modes[mode][1]});}
 function searchUrl(provider){const query=target?.query||'';if(provider==='naver')return 'https://map.naver.com/p/search/'+encodeURIComponent(query);if(provider==='tmap')return '/maps/tmap?'+new URLSearchParams({kind:'search',name:query});if(provider==='kakao')return 'https://map.kakao.com/link/search/'+encodeURIComponent(query);return 'https://www.google.com/maps/search/?'+new URLSearchParams({api:'1',query:position?`${query} near ${position.lat},${position.lng}`:`대한민국 ${query}`});}
 function link(href,label,cls='secondary'){return `<a class="${cls}" href="${escape(href)}" target="${/^(nmap:|intent:)/.test(href)?'_self':'_blank'}" rel="noopener noreferrer">${label}<span aria-hidden="true"> ↗</span></a>`;}
 function tmapControl(item){if(item&&mode!=='car')return '<span class="map-unavailable">TMAP은 자동차 선택 시 이용할 수 있어요.</span>';return tmapReady?link(item?routeUrl('tmap',item):searchUrl('tmap'),item?'TMAP 자동차 길안내':'TMAP 검색'):'<span class="map-unavailable">TMAP 연결 준비 중</span>';}
 function naverHelp(){return '<p class="nearby-disclaimer">네이버지도 앱 길찾기는 휴대폰에 앱이 설치되어 있어야 해요. PC 또는 앱이 없다면 아래 네이버지도 웹 검색을 이용하세요.</p>';}
 function distance(m){return m>=1000?(m/1000).toFixed(1)+' km':Math.round(m)+' m';}
 function render(){if(!target)return '';const busy=['locating','searching'].includes(status);return `<div class="nearby-heading"><span class="category-badge">현재 위치 주변</span><h2>${KoniI18n.ui("nearby_title1")}<br>${KoniI18n.ui("nearby_title2")}</h2><p>사진 속 지점이 아닌, 내 주변의 실제 장소를 찾아요.</p></div><div class="nearby-location"><p>현재 위치는 주변 검색과 지도 길찾기에만 사용하며 저장하지 않아요. 주변 검색 시 카카오에 위치와 검색어를 전송해요.</p><button class="primary" data-action="nearby-search" ${busy?'disabled':''}>${status==='locating'?'현재 위치 확인 중…':status==='searching'?'주변 장소 찾는 중…':position?'현재 위치로 다시 찾기':'내 위치로 가까운 곳 찾기'}</button><p class="nearby-status" role="status" aria-live="polite">${escape(message||'버튼을 누르면 브라우저에서 위치 권한을 요청합니다.')}</p>${position?`<small>위치 정확도 약 ${Math.round(position.accuracy)} m · ${new Date(position.time).toLocaleTimeString('ko-KR',{hour:'2-digit',minute:'2-digit'})} 기준</small>`:''}</div>${results.length?`<div class="nearby-result-heading"><h3>가까운 장소 ${results.length}곳</h3><span>직선거리 순 · 반경 20 km</span></div><p class="nearby-disclaimer">이동 거리·시간과 현재 영업 여부는 지도에서 확인하세요.</p><div class="place-tabs nearby-modes" role="group" aria-label="길찾기 이동 수단">${Object.entries(modes).map(([id,[label]])=>`<button data-action="nearby-mode" data-mode="${id}" class="place-tab" aria-pressed="${mode===id}">${label}</button>`).join('')}</div><div class="nearby-results">${results.map((item,i)=>`<article class="nearby-result">${i===0?'<span class="nearby-nearest">검색 결과 중 가장 가까워요</span>':''}<div class="nearby-result-title"><h3 data-i18n-ignore>${escape(item.name)}</h3><strong>${distance(item.distance)}</strong></div><p data-i18n-ignore>${escape(item.address||'주소 정보 없음')}</p>${item.phone?`<p>${escape(item.phone)}</p>`:''}<div class="nearby-directions">${link(routeUrl('kakao',item),'카카오맵 길찾기','primary')}${link(routeUrl('google',item),'Google 지도 길찾기')}${link(routeUrl('naver',item),'네이버지도 앱 길찾기')}${tmapControl(item)}</div></article>`).join('')}</div>${naverHelp()}<p class="nearby-disclaimer">장소 정보: 카카오 장소 검색 · 검색 조건에 맞는 결과의 직선거리 기준입니다.</p>`:''}<div class="nearby-map-search"><h3>지도에서 직접 찾아보기</h3><p>지도에서 주변 지점을 선택한 다음 길찾기를 누르세요. 카카오맵에서는 지도 서비스의 현재 위치 기능을 사용할 수 있어요.</p><div class="nearby-directions">${link(searchUrl('kakao'),'카카오맵 검색')}${link(searchUrl('google'),'Google 지도 검색')}${link(searchUrl('naver'),'네이버지도 웹 검색')}${link(naverUrl('search',{query:target.query}),'네이버지도 앱 검색')}${tmapControl()}</div><p class="nearby-disclaimer">앱 검색·길찾기는 휴대폰에서 해당 지도 앱 설치가 필요해요. TMAP 연결 전에는 다른 지도 서비스를 이용해 주세요.</p></div>`;}
 async function search(){if(!target||['locating','searching'].includes(status))return;cancel();const token=sequence;position=null;results=[];status='locating';message='기기에서 현재 위치를 확인하고 있어요.';refresh();
  try{
   if(!navigator.onLine)throw {code:'offline'};
   if(!navigator.geolocation)throw {code:'unavailable'};
   const p=await new Promise((resolve,reject)=>navigator.geolocation.getCurrentPosition(resolve,reject,{enableHighAccuracy:true,timeout:12000,maximumAge:60000}));if(token!==sequence)return;
   const {latitude:lat,longitude:lng,accuracy}=p.coords;if(!Number.isFinite(lat)||!Number.isFinite(lng)||!Number.isFinite(accuracy)||Math.abs(lat)>90||Math.abs(lng)>180)throw {code:'unavailable'};
   position={lat,lng,accuracy,time:Date.now()};
   if(!/^https?:$/.test(location.protocol))throw {code:'connection'};
   status='searching';message='현재 위치 주변의 실제 지점을 조회하고 있어요.';refresh();controller=new AbortController();
   const timer=setTimeout(()=>controller?.abort(),15000);let response;try{response=await fetch('/api/nearby?'+new URLSearchParams({lat,lng,query:target.query,category:target.category}),{signal:controller.signal,credentials:'same-origin',cache:'no-store'});}finally{clearTimeout(timer);}
   if(token!==sequence)return;const data=await response.json();if(!response.ok)throw {code:data.code||'connection'};
   if(!Array.isArray(data.places))throw {code:'connection'};
   results=data.places.filter(p=>p&&typeof p.name==='string'&&Number.isFinite(p.lat)&&Number.isFinite(p.lng)&&Math.abs(p.lat)<=90&&Math.abs(p.lng)<=180&&Number.isFinite(p.distance)&&p.distance>=0&&p.distance<=20000).sort((a,b)=>a.distance-b.distance).slice(0,15);
   status=results.length?'ready':'empty';message=results.length?'가까운 순서로 정리했어요. 원하는 지점의 길찾기를 선택하세요.':'반경 20 km에서 조건에 맞는 장소를 찾지 못했어요. 아래 지도 검색을 이용해 보세요.';
  }catch(error){if(token!==sequence)return;status='error';const code=error.code;message=code===1?'위치 권한이 꺼져 있어요. 브라우저에서 위치를 허용하거나 아래 지도에서 직접 검색하세요.':code===2||code==='unavailable'?'현재 위치를 확인할 수 없어요. 위치 설정을 확인하고 다시 시도해 주세요.':code===3?'위치 확인 시간이 초과됐어요. 다시 시도하거나 지도에서 직접 검색하세요.':code==='offline'?'인터넷 연결이 필요해요. 연결 후 다시 찾아주세요.':code==='provider_limit'?'지도 검색 요청 한도에 도달했어요. 잠시 후 다시 시도하거나 아래 지도에서 직접 찾아주세요.':'앱 내 주변 장소 검색을 아직 사용할 수 없어요. 아래 지도에서 주변 장소를 찾아보세요.';results=[];
  }finally{if(token===sequence){controller=null;refresh();}}
 }
 function setMode(value){if(modes[value]){mode=value;refresh();}}
 return {profile,open,cancel,render,search,setMode,configure:fn=>{refresh=fn;}};
})();
