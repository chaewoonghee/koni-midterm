// Golden schedule cases computed by the unchanged web implementation.
import {createRequire} from 'node:module';
import {readFileSync, writeFileSync, mkdirSync} from 'node:fs';
import {dirname, resolve} from 'node:path';
import {fileURLToPath} from 'node:url';
const root=resolve(dirname(fileURLToPath(import.meta.url)),'../..');
const require=createRequire(import.meta.url);
const Learning=require(resolve(root,'src/model.js'));
const rows=['previousStreak\tpreviousCount\trating\tnextSeconds\tstreak\tcount'];
for(const previous of [-1,0,1,2,3,4,5]) for(const direction of ['left','right']) {
  const state=Learning.fresh();
  if(previous>=0)state.progress.s0={streak:previous,count:9,next:0,last:previous===0?'left':'right'};
  const started=Learning.start(state,[{id:'s0',category:'food'}],'all',0);
  const p=Learning.rate(started,direction,0).progress.s0;
  rows.push([previous,previous<0?0:9,direction==='left'?'REVIEW_AGAIN':'KNOWN',p.next/1000,p.streak,p.count].join('\t'));
}
const output=resolve(root,'android/core/src/test/resources/learning-reference.tsv');
const expected=rows.join('\n')+'\n';
if(process.argv.includes('--check')) {
  if(readFileSync(output,'utf8').replace(/\r\n/g,'\n')!==expected)throw Error('Web learning reference changed; review native rules');
} else { mkdirSync(dirname(output),{recursive:true});writeFileSync(output,expected); }
console.log('PASS 14 web/native schedule reference cases');
