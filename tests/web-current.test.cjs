const test=require('node:test'),assert=require('node:assert/strict'),fs=require('node:fs'),vm=require('node:vm');
test('web initialization and reset preserve five tabs, saved content and user preferences',()=>{
 const source=fs.readFileSync('src/web-current.js','utf8');
 let state={onboarded:true,progress:{x:{count:1}},session:{index:1},quizSession:{status:'result'},savedPlaces:{p:{savedAt:1}},placeNotes:{p:{text:'keep'}},ratingReversed:true};
 const context={screen:'intro',state,home:()=>'',learningCategories:()=>'',lesson:()=>'',offline:()=>'',offlineData:()=>({cards:[],comparisonCards:[]}),downloadOffline:()=>{},action:()=>{},render:()=>{},renders:{},SignCapture:{render:()=>''},PhotoArchive:{render:()=>''},bottomNavigation:()=>'<nav>five tabs</nav>',document:{addEventListener(){}},CommunityReviews:{render(){},configure(){}},save:next=>{context.state=next;return true;},closeModal(){},broken:new Set(),navigate:next=>context.screen=next,toast(){},storageError:false};
 vm.createContext(context);vm.runInContext(source,context);
 assert.equal(context.screen,'home');assert.equal(context.bottomNavigation(),'<nav>five tabs</nav>');
 context.action('confirm-reset');
 assert.equal(Object.keys(context.state.progress).length,0);assert.equal(context.state.session,null);assert.equal(context.state.quizSession,undefined);
 assert.equal(context.state.savedPlaces.p.savedAt,1);assert.equal(context.state.placeNotes.p.text,'keep');assert.equal(context.state.ratingReversed,true);assert.equal(context.screen,'home');
});
test('shared-review requests cannot replace a different subject with a stale response',async()=>{
 const source=fs.readFileSync('src/community-reviews.js','utf8')+';globalThis.reviews=CommunityReviews;';let pending=[];
 const context={crypto:require('node:crypto').webcrypto,btoa:s=>Buffer.from(s,'binary').toString('base64'),URLSearchParams,AbortSignal,Uint8Array,localStorage:{getItem:()=> 'a'.repeat(43),setItem(){}},fetch:()=>new Promise(resolve=>pending.push(resolve)),KoniI18n:{locale:'en'},confirm:()=>false,alert(){}};
 vm.createContext(context);vm.runInContext(source,context);const reviews=context.reviews;
 reviews.open({kind:'expression',id:'pull-door',title:'당기세요'});reviews.open({kind:'expression',id:'exit',title:'출구'});
 pending[1]({status:200,ok:true,json:async()=>({reviews:[{id:'new',author:'Traveler',text:'right subject',rating:5,mine:false}],mine:null,cursor:null})});await new Promise(r=>setImmediate(r));
 pending[0]({status:200,ok:true,json:async()=>({reviews:[{id:'old',author:'Traveler',text:'wrong subject',rating:5,mine:false}],mine:null,cursor:null})});await new Promise(r=>setImmediate(r));
 assert.ok(reviews.render().includes('right subject'));assert.ok(!reviews.render().includes('wrong subject'));
});
