/* Shared deterministic learning rules. No network or framework dependencies. */
const Learning = (() => {
  const fresh = () => ({ version: 1, onboarded: false, category: 'all', progress: {}, session: null });
  function queue(cards, progress, category, now = Date.now()) {
    const pool = cards.filter(c => category === 'all' || c.category === category);
    const due = pool.filter(c => progress[c.id] && progress[c.id].next <= now).sort((a,b) => progress[a.id].next - progress[b.id].next);
    const unseen = pool.filter(c => !progress[c.id]);
    const later = pool.filter(c => progress[c.id] && progress[c.id].next > now).sort((a,b) => progress[a.id].next-progress[b.id].next);
    return { ids: [...due,...unseen,...later].map(c => c.id), mode: due.length||unseen.length?'learn':'practice', newCount: unseen.length };
  }
  function start(state, cards, category, now = Date.now()) {
    const next = structuredClone(state), q = queue(cards,next.progress,category,now);
    if (!q.ids.length) throw Error('No signs available');
    next.onboarded = true; next.category = category;
    next.session = { ids:q.ids, mode:q.mode, category, index:0, revealed:false, answers:[], excluded:[], undo:null, status:'active' };
    return next;
  }
  function rate(state, rating, now = Date.now()) {
    if (!['left','right'].includes(rating)) throw Error('Invalid rating');
    const next = structuredClone(state), s=next.session;
    if (!s || !['active','paused'].includes(s.status) || s.index >= s.ids.length) throw Error('No active learning card');
    const id=s.ids[s.index], previous=next.progress[id] ? structuredClone(next.progress[id]) : null;
    const streak=rating==='right' ? (previous?.streak || 0)+1 : 0;
    const delay=rating==='left' ? 600000 : [0,86400000,259200000,604800000][streak] || 1209600000;
    next.progress[id]={streak,next:now+delay,last:rating,count:(previous?.count||0)+1};
    s.undo={id,previous,index:s.index};s.answers.push({id,rating});s.index++;s.revealed=false;
    s.status=s.index===s.ids.length ? 'result' : 'active';
    return next;
  }
  function expand(state, cards, now = Date.now()) {
    const next=structuredClone(state),s=next.session;
    if(!s||s.status==='closed'||s.status==='result')return next;
    const included=new Set([...s.ids,...s.excluded]);
    s.ids.push(...queue(cards,next.progress,s.category,now).ids.filter(id=>!included.has(id)));
    return next;
  }
  function undo(state) {
    const next=structuredClone(state),s=next.session,u=s?.undo;
    if(!u) throw Error('No answer to undo');
    if(u.previous) next.progress[u.id]=u.previous; else delete next.progress[u.id];
    s.index=u.index;s.answers.pop();s.revealed=true;s.status='active';s.undo=null;
    return next;
  }
  function skip(state) {
    const next=structuredClone(state),s=next.session;
    s.excluded.push(s.ids[s.index]);s.ids.splice(s.index,1);
    s.revealed=false;s.status=s.index===s.ids.length?'result':'active';
    return next;
  }
  return {fresh,queue,start,expand,rate,undo,skip};
})();
if (typeof module !== 'undefined') module.exports=Learning;
