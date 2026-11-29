// Panel media: upload to private repo, publish/unpublish via manifest. Token = env.GH_MEDIA_TOKEN (never sent to browser).
const REPO='mye-svg/mye-med-media',API='https://api.github.com/repos/'+REPO+'/contents/';
const MAX=20*1024*1024;
const J=(o,s=200)=>new Response(JSON.stringify(o),{status:s,headers:{'content-type':'application/json','cache-control':'no-store'}});
const gh=(env,path,init={})=>fetch(API+path,{...init,headers:{authorization:'Bearer '+env.GH_MEDIA_TOKEN,'user-agent':'mye-ctl','accept':'application/vnd.github+json',...(init.headers||{})}});
function b64(buf){const u=new Uint8Array(buf);let s='';for(let i=0;i<u.length;i+=0x8000)s+=String.fromCharCode.apply(null,u.subarray(i,i+0x8000));return btoa(s)}
async function getManifest(env){
  const r=await gh(env,'manifest.json');
  if(r.status===404)return{m:{items:[]},sha:null};
  if(!r.ok)throw new Error('GitHub '+r.status);
  const j=await r.json();const txt=new TextDecoder().decode(Uint8Array.from(atob(j.content.replace(/\n/g,'')),c=>c.charCodeAt(0)));
  return{m:JSON.parse(txt),sha:j.sha};
}
async function putManifest(env,m,sha,msg){
  const body={message:msg,content:btoa(unescape(encodeURIComponent(JSON.stringify(m,null,1))))};if(sha)body.sha=sha;
  const r=await gh(env,'manifest.json',{method:'PUT',body:JSON.stringify(body)});
  if(!r.ok)throw new Error('manifest write '+r.status);
}
const EXT={'image/jpeg':'jpg','image/png':'png','image/webp':'webp','image/gif':'gif','video/mp4':'mp4','video/webm':'webm'};
export async function media(c,p,authOk){
  if(!authOk)return J({ok:false},401);
  const env=c.env;
  if(!env.GH_MEDIA_TOKEN)return J({ok:false,error:'GH_MEDIA_TOKEN not set on this project'},503);
  const m=c.request.method;
  try{
    if(p==='media/list'){const {m:man}=await getManifest(env);return J({ok:true,items:man.items,max_mb:MAX/1048576})}
    if(p==='media/upload'&&m==='POST'){
      const ct=(c.request.headers.get('content-type')||'').split(';')[0];const ext=EXT[ct];
      if(!ext)return J({ok:false,error:'type not allowed (jpg, png, webp, gif, mp4, webm)'},400);
      const buf=await c.request.arrayBuffer();
      if(!buf.byteLength)return J({ok:false,error:'empty file'},400);
      if(buf.byteLength>MAX)return J({ok:false,error:'file over '+(MAX/1048576)+' MB'},413);
      const u=new URL(c.request.url);const title=(u.searchParams.get('title')||'').slice(0,120)||'بدون عنوان';
      const id=Date.now().toString(36)+Math.random().toString(36).slice(2,6);const file='media/'+id+'.'+ext;
      const r=await gh(env,file,{method:'PUT',body:JSON.stringify({message:'upload '+id,content:b64(buf)})});
      if(!r.ok)return J({ok:false,error:'GitHub '+r.status},502);
      const {m:man,sha}=await getManifest(env);
      man.items.unshift({id,title,file,mime:ct,type:ct.startsWith('video')?'video':'image',size:buf.byteLength,ts:new Date().toISOString(),published:false});
      await putManifest(env,man,sha,'add '+id);
      return J({ok:true,id});
    }
    if(p==='media/publish'&&m==='POST'){
      const b=await c.request.json();const {m:man,sha}=await getManifest(env);
      const it=man.items.find(x=>x.id===b.id);if(!it)return J({ok:false,error:'not found'},404);
      it.published=!!b.published;it.pubTs=it.published?new Date().toISOString():null;
      if(typeof b.title==='string'&&b.title.trim())it.title=b.title.trim().slice(0,120);
      await putManifest(env,man,sha,(it.published?'publish ':'unpublish ')+it.id);
      return J({ok:true,item:it});
    }
    return J({ok:false,error:'unknown'},404);
  }catch(e){return J({ok:false,error:String(e.message||e)},500)}
}
