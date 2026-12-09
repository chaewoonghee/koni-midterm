/* Quiz answers are separate from the spaced-repetition ratings. */
const SignQuiz=(()=>{
 const sentences=/*__QUIZ_SENTENCES__*/{};
 const eligible=(cards,progress)=>cards.filter(c=>progress[c.id]?.count>0&&sentences[c.ko]);
 function shuffle(items,random=Math.random){const a=[...items];for(let i=a.length-1;i>0;i--){const j=Math.floor(random()*(i+1));[a[i],a[j]]=[a[j],a[i]];}return a;}
 function start(cards,progress,{ids=null,random=Math.random}={}){const pool=eligible(cards,progress);if(pool.length<2)throw Error('간판을 2개 이상 학습하면 퀴즈를 시작할 수 있어요.');const selected=shuffle(ids?pool.filter(c=>ids.includes(c.id)):pool,random).slice(0,10);if(!selected.length)throw Error('다시 풀 문제가 없어요.');return {questions:selected.map(c=>{const others=pool.filter(o=>o.id!==c.id&&o.ko!==c.ko),near=shuffle(others.filter(o=>o.category===c.category),random),rest=shuffle(others.filter(o=>o.category!==c.category),random),options=shuffle([c,...near,...rest].slice(0,4),random).map(o=>o.id);return {id:c.id,options};}),index:0,answers:[],status:'active'};}
 function valid(s,cards){const ids=new Set(cards.map(c=>c.id));return !!s&&Array.isArray(s.questions)&&s.questions.length>0&&s.questions.length<=10&&new Set(s.questions.map(q=>q.id)).size===s.questions.length&&s.questions.every(q=>ids.has(q.id)&&sentences[cards.find(c=>c.id===q.id).ko]&&Array.isArray(q.options)&&q.options.length>=2&&q.options.length<=4&&q.options.includes(q.id)&&new Set(q.options).size===q.options.length&&q.options.every(id=>ids.has(id)))&&Number.isInteger(s.index)&&s.index>=0&&s.index<s.questions.length&&['active','result'].includes(s.status)&&Array.isArray(s.answers)&&s.answers.length<=s.questions.length&&s.answers.every((a,i)=>a.id===s.questions[i].id&&s.questions[i].options.includes(a.choice))&&(s.status==='result'?s.answers.length===s.questions.length:s.answers.length===s.index||s.answers.length===s.index+1);}
 function answer(s,choice){if(s.status!=='active'||s.answers.length!==s.index||!s.questions[s.index].options.includes(choice))return s;const next=structuredClone(s);next.answers.push({id:s.questions[s.index].id,choice});return next;}
 function advance(s){if(s.status!=='active'||s.answers.length!==s.index+1)return s;const next=structuredClone(s);if(s.index===s.questions.length-1)next.status='result';else next.index++;return next;}
 const correct=s=>s.answers.filter(a=>a.choice===a.id).length;
 return {sentences,eligible,start,valid,answer,advance,correct};
})();
if(typeof module!=='undefined')module.exports=SignQuiz;
