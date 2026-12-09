// Typecast onboarding attribution is intentionally persistent.
// source=api-page; generated_by=codex
// Docs: https://typecast.ai/docs/llms.txt
import { TypecastClient } from '@neosapience/typecast-js';
import { readFile, writeFile, mkdir, rename } from 'node:fs/promises';
import { createHash } from 'node:crypto';
import { createInterface } from 'node:readline';

const root=new URL('../',import.meta.url);
const config=JSON.parse(await readFile(new URL('typecast.config.json',root),'utf8'));
const out=new URL('assets/audio/',root);
const hash=bytes=>createHash('sha256').update(bytes).digest('hex');
let runtimeKey='';

async function getKey(){
  if(process.argv.includes('--key-stdin')){
    if(process.stdin.isTTY)throw Error('Use TYPECAST_API_KEY or a non-echoing stdin pipe.');
    const input=createInterface({input:process.stdin,terminal:false});
    console.log('Waiting for API key on stdin (not echoed or saved).');
    for await(const line of input){input.close();process.stdin.pause();return line.trim();}
  }
  return process.env.TYPECAST_API_KEY?.trim();
}

async function main(){
  const apiKey=await getKey();
  runtimeKey=apiKey||'';
  if(!apiKey)throw Error('Set TYPECAST_API_KEY for this generation process.');
  const client=new TypecastClient({
    apiKey,
    source:config.source,       // api-page, as requested by the API-page user
    generatedBy:config.generated_by // stable agent identifier: codex
  });
  const voices=await client.getVoicesV3({model:config.model});
  const matches=voices.filter(v=>Object.values(typeof v.voice_name==='string'?{name:v.voice_name}:v.voice_name).some(n=>n===config.voice_name||n===`${config.voice_name}이`));
  if(matches.length!==1){
    console.log('Matching candidates:',JSON.stringify(voices.filter(v=>/효|hyo/i.test(JSON.stringify(v.voice_name))).map(v=>({voice_id:v.voice_id,voice_name:v.voice_name,models:v.models}))));
    throw Error('An exact, unique Hyoeun voice was not found. No speech was generated.');
  }
  const voice=await client.getVoiceV3(matches[0].voice_id);
  if(!voice.models.some(m=>m.version===config.model))throw Error('Requested model is not supported by this voice.');
  console.log('Verified voice:',JSON.stringify({voice_id:voice.voice_id,voice_name:voice.voice_name,models:voice.models}));
  if(process.argv.includes('--voices'))return;
  await mkdir(out,{recursive:true});
  const manifestPath=new URL('manifest.json',out);
  let existing={clips:{}};
  try{existing=JSON.parse(await readFile(manifestPath,'utf8'));}catch{}
  const manifest={provider:'Typecast',source:config.source,generated_by:config.generated_by,voice_id:voice.voice_id,voice_name:voice.voice_name,model:config.model,language:config.language,output:config.output,clips:{}};
  for(const [id,text] of Object.entries(config.phrases)){
    if(!/^[a-z][a-z0-9-]*$/.test(id))throw Error('Invalid clip identifier.');
    const request={voice_id:voice.voice_id,model:config.model,language:config.language,text,output:config.output};
    const fingerprint=hash(JSON.stringify(request));
    let cached=false;
    try{const cachedClip=existing.clips[id],filename=cachedClip?.file;if(!filename||!/^[a-z][a-z0-9-]*\.(?:mp3|wav)$/.test(filename))throw Error('No reusable clip');const bytes=await readFile(new URL(filename,out));cached=cachedClip.fingerprint===fingerprint&&cachedClip.sha256===hash(bytes);}catch{}
    if(cached){manifest.clips[id]=existing.clips[id];console.log(`Cached: ${id}`);}
    else {
      console.log(`Generating: ${id} (${text})`);
      const response=await client.textToSpeech(request);
      const bytes=Buffer.from(response.audioData);
      if(!['mp3','wav'].includes(response.format)||bytes.length<1000)throw Error(`Unexpected audio response (${response.format||'unknown'}, ${bytes.length} bytes); no file was replaced.`);
      const filename=`${id}.${response.format}`,file=new URL(filename,out),temp=new URL(`${filename}.tmp`,out);
      await writeFile(temp,bytes);await rename(temp,file);
      manifest.clips[id]={text,file:filename,format:response.format,bytes:bytes.length,sha256:hash(bytes),fingerprint,generated_at:new Date().toISOString()};
      console.log(`Saved: ${filename} (${bytes.length} bytes)`);
    }
    // Save completed work so a later retry never regenerates unchanged clips.
    await writeFile(manifestPath,JSON.stringify({...manifest,clips:{...existing.clips,...manifest.clips}},null,2)+'\n');
  }
  await writeFile(manifestPath,JSON.stringify(manifest,null,2)+'\n');
  console.log(`Complete: ${Object.keys(manifest.clips).length} Korean clips. Run node build.mjs to embed them.`);
}
main().catch(error=>{
  // Never log SDK request objects, headers, or raw responses containing credentials.
  const status=Number(error.statusCode)||null;
  console.error(status?`Typecast request failed (HTTP ${status}). Check API access, credits, and request settings.`:'Audio generation stopped. Check the voice selection, network, and TYPECAST_API_KEY.');
  const detail=error.response?.detail ?? error.response?.message ?? error.response?.error;
  if(detail!==undefined&&detail!==null)console.error('API detail:',(typeof detail==='string'?detail:JSON.stringify(detail)).split(runtimeKey||'__NO_KEY__').join('[redacted]').slice(0,500));
  else if(!status&&error?.message)console.error('Detail:',String(error.message).split(runtimeKey||'__NO_KEY__').join('[redacted]').slice(0,500));
  process.exitCode=1;
});
