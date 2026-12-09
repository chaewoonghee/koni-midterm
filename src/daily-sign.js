/* One featured sign per Korean calendar day; no account or random refresh. */
const DailySign=(()=>{
 const ids=['restroom','exchange-word','entrance-word','rest-area','line-four','bank-word','no-smoking'];
 const epoch=Date.UTC(2026,9,14)/86400000;
 function key(date=new Date()){
  const parts=new Intl.DateTimeFormat('en-US',{timeZone:'Asia/Seoul',year:'numeric',month:'2-digit',day:'2-digit'}).formatToParts(date);
  const value=type=>parts.find(p=>p.type===type).value;
  return `${value('year')}-${value('month')}-${value('day')}`;
 }
 function id(date=new Date()){if(key(date)==='2026-10-27')return 'pharmacy-word';const day=Date.parse(key(date)+'T00:00:00Z')/86400000;return ids[((day-epoch)%ids.length+ids.length)%ids.length];}
 return {key,id};
})();
if(typeof module!=='undefined')module.exports=DailySign;
