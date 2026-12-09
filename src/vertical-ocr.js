/* Arrange upright, top-to-bottom glyphs horizontally for Korean OCR. No rotation of letters. */
const VerticalOCR={reflow(canvas){
 const ctx=canvas.getContext('2d'),{width:w,height:h}=canvas;if(h<w*1.35)return null;
 const data=ctx.getImageData(0,0,w,h).data,gray=new Uint8Array(w*h),hist=new Uint32Array(256);const pad=12;
 for(let y=pad;y<h-pad;y++)for(let x=pad;x<w-pad;x++){const i=y*w+x,g=Math.round(.299*data[i*4]+.587*data[i*4+1]+.114*data[i*4+2]);gray[i]=g;hist[g]++;}
 const total=hist.reduce((a,b)=>a+b,0);let sum=0;for(let i=0;i<256;i++)sum+=i*hist[i];let wb=0,sb=0,best=-1,threshold=128;
 for(let i=0;i<256;i++){wb+=hist[i];sb+=i*hist[i];if(!wb||wb===total)continue;const variance=wb*(total-wb)*(sb/wb-(sum-sb)/(total-wb))**2;if(variance>best){best=variance;threshold=i;}}
 const corners=[gray[(pad+2)*w+pad+2],gray[(pad+2)*w+w-pad-3],gray[(h-pad-3)*w+pad+2],gray[(h-pad-3)*w+w-pad-3]].sort((a,b)=>a-b),darkText=(corners[1]+corners[2])/2>threshold;
 const rows=[];let xmin=w,xmax=0;
 for(let y=pad;y<h-pad;y++){let n=0;for(let x=pad;x<w-pad;x++){const ink=darkText?gray[y*w+x]<=threshold:gray[y*w+x]>threshold;if(ink){n++;xmin=Math.min(xmin,x);xmax=Math.max(xmax,x);}}rows[y]=n;}
 if(xmax<=xmin)return null;const glyphWidth=xmax-xmin+1,runs=[];let start=null,last=-1,gap=Math.max(2,Math.round(glyphWidth*.12));
 for(let y=pad;y<h-pad;y++){if(rows[y]>=Math.max(2,glyphWidth*.025)){if(start===null)start=y;last=y;}else if(start!==null&&y-last>gap){runs.push([start,last+1]);start=null;}}if(start!==null)runs.push([start,last+1]);
 const valid=[];
 for(const [a,b] of runs.filter(([a,b])=>b-a>glyphWidth*.25)){if(b-a<=glyphWidth*1.5){valid.push([a,b]);continue;}const count=Math.max(2,Math.round((b-a)/glyphWidth)),step=(b-a)/count,cuts=[a];for(let j=1;j<count;j++){const center=a+j*step;let cut=Math.round(center),min=Infinity;for(let y=Math.max(cuts.at(-1)+Math.round(step*.5),Math.round(center-step*.16));y<=Math.min(b-1,Math.round(center+step*.16));y++){const score=(rows[y-1]||0)+(rows[y]||0)+(rows[y+1]||0);if(score<min){min=score;cut=y;}}cuts.push(cut);}cuts.push(b);for(let j=1;j<cuts.length;j++)valid.push([cuts[j-1],cuts[j]]);}
 if(valid.length<2||valid.length>16)return null;
 const cell=100,out=document.createElement('canvas');out.width=valid.length*(cell+12)+24;out.height=cell+24;const dest=out.getContext('2d');dest.fillStyle=darkText?'white':'black';dest.fillRect(0,0,out.width,out.height);
 valid.forEach(([top,bottom],i)=>{const sx=Math.max(pad,xmin-5),sy=Math.max(pad,top-5),sw=Math.min(w-pad,xmax+6)-sx,sh=Math.min(h-pad,bottom+5)-sy,scale=Math.min((cell-10)/sw,(cell-10)/sh);dest.drawImage(canvas,sx,sy,sw,sh,12+i*(cell+12)+(cell-sw*scale)/2,12+(cell-sh*scale)/2,sw*scale,sh*scale);});return out;
}};
