import GUIDE from '../../lib/guide.js';
import {media} from '../../lib/media.js';
import {deploys} from '../../lib/deploys.js';
import {ghadmin} from '../../lib/ghadmin.js';
import {logs} from '../../lib/logs.js';
const W='https://medmaster-bot.mye-med.workers.dev/admin/api/';
const RW='https://mye-drug-reports.mye-med.workers.dev/admin/';
export async function onRequest(c){
  const u=new URL(c.request.url);
  const p=(c.params.path||[]).join('/');
  if(p.startsWith('reports/')){
    const ck0=c.request.headers.get('cookie')||'';
    const a=await fetch(W+'cfg',{headers:{cookie:ck0}});
    if(!a.ok)return new Response('{"ok":false}',{status:401,headers:{'content-type':'application/json','cache-control':'no-store'}});
    const r=await fetch(RW+p.slice(8),{method:c.request.method,headers:{'x-admin-key':c.env.REPORTS_KEY,'content-type':'application/json'},body:['GET','HEAD'].includes(c.request.method)?undefined:await c.request.text()});
    return new Response(r.body,{status:r.status,headers:{'content-type':'application/json','cache-control':'no-store'}});
  }
  if(p.startsWith('media/')){
    const a=await fetch(W+'cfg',{headers:{cookie:c.request.headers.get('cookie')||''}});
    return media(c,p,a.ok);
  }
  if(p.startsWith('ver/')||p.startsWith('gh/')||p.startsWith('ios/')||p.startsWith('content/')||p.startsWith('panel/')||p.startsWith('build/')){
    const a=await fetch(W+'cfg',{headers:{cookie:c.request.headers.get('cookie')||''}});
    return ghadmin(c,p,a.ok);
  }
  if(p.startsWith('logs/')){
    const a=await fetch(W+'cfg',{headers:{cookie:c.request.headers.get('cookie')||''}});
    return logs(c,p,a.ok);
  }
  if(p.startsWith('deploy/')){
    const a=await fetch(W+'cfg',{headers:{cookie:c.request.headers.get('cookie')||''}});
    return deploys(c,p,a.ok);
  }
  if(p==='status'){
    const cks=c.request.headers.get('cookie')||'';
    const rs=await fetch(W+'cfg',{headers:{cookie:cks}});
    if(!rs.ok)return new Response('{"ok":false}',{status:401,headers:{'content-type':'application/json','cache-control':'no-store'}});
    const S='https://mye-med.pages.dev/';const out={ok:true,checks:[],releases:[]};
    const add=(n,ok,d)=>out.checks.push({n,ok,d});
    let ver=null;
    try{const t=Date.now();const r=await fetch(S+'version.json?x='+t,{cache:'no-store'});ver=await r.json();add('الموقع شغال (version.json)',r.ok,'الإصدار '+ver.version+' / ويندوز '+ver.winver+' ('+(Date.now()-t)+'ms)')}catch(e){add('الموقع شغال (version.json)',false,String(e.message||e))}
    try{const r=await fetch(S+'build.json?x='+Date.now(),{cache:'no-store'});const j=await r.json();out.build=j.build;add('رقم نسخة النشر الحالية',r.ok,String(j.build))}catch(e){add('رقم نسخة النشر الحالية',false,String(e.message||e))}
    try{const r=await fetch(S+'content-index.json?x='+Date.now(),{cache:'no-store'});const j=await r.json();add('فهرس المحتوى',r.ok,Object.keys(j.subjects||{}).length+' مادة/قسم')}catch(e){add('فهرس المحتوى',false,String(e.message||e))}
    if(ver){for(const [k,u] of [['لينك تحميل أندرويد',ver.apk],['لينك تحميل ويندوز',ver.exe]]){try{const r=await fetch(u,{method:'HEAD',redirect:'follow'});add(k,r.ok,u.split('/').slice(-2).join('/')+' ('+r.status+')')}catch(e){add(k,false,String(e.message||e))}}}
    try{const r=await fetch('https://api.github.com/repos/mye-svg/mye-med/releases?per_page=30',{headers:{'user-agent':'mye-ctl','accept':'application/vnd.github+json'}});if(r.ok){const j=await r.json();out.releases=j.map(x=>({tag:x.tag_name,n:(x.assets||[]).length,mb:Math.round((x.assets||[]).reduce((a,b)=>a+b.size,0)/1048576),url:x.html_url}));add('GitHub releases',true,j.length+' release')}else add('GitHub releases',false,'HTTP '+r.status+' (حد الطلبات غالبًا، جرّب بعد شوية)')}catch(e){add('GitHub releases',false,String(e.message||e))}
    return new Response(JSON.stringify(out),{status:200,headers:{'content-type':'application/json','cache-control':'no-store'}});
  }
  if(p==='guide'){
    const ckg=c.request.headers.get('cookie')||'';
    const rg=await fetch(W+'cfg',{headers:{cookie:ckg}});
    if(!rg.ok)return new Response('{"ok":false}',{status:401,headers:{'content-type':'application/json','cache-control':'no-store'}});
    return new Response(JSON.stringify({ok:true,sections:GUIDE}),{status:200,headers:{'content-type':'application/json','cache-control':'no-store'}});
  }
  if(p==='health'){
    const ck1=c.request.headers.get('cookie')||'';
    const r0=await fetch(W+'health',{headers:{cookie:ck1}});
    if(!r0.ok)return new Response('{"ok":false}',{status:r0.status,headers:{'content-type':'application/json','cache-control':'no-store'}});
    const j=await r0.json();
    try{const t=Date.now();const r1=await fetch(RW+'list',{headers:{'x-admin-key':c.env.REPORTS_KEY}});const d=await r1.json();const e={n:'drug reports worker',ok:r1.ok&&d.ok===true,d:r1.ok?('pending '+(d.pending||[]).length+', approved '+(d.approved||0)):('HTTP '+r1.status),ms:Date.now()-t};const i=(j.checks||[]).findIndex(x=>x.n==='drug reports worker');if(i>=0)j.checks[i]=e;else (j.checks=j.checks||[]).push(e)}catch(e){}
    return new Response(JSON.stringify(j),{status:200,headers:{'content-type':'application/json','cache-control':'no-store'}});
  }
  const h=new Headers();
  const ct=c.request.headers.get('content-type');if(ct)h.set('content-type',ct);
  const ck=c.request.headers.get('cookie');if(ck)h.set('cookie',ck);
  h.set('cf-connecting-ip',c.request.headers.get('cf-connecting-ip')||'');
  const r=await fetch(W+p+u.search,{method:c.request.method,headers:h,body:['GET','HEAD'].includes(c.request.method)?undefined:await c.request.text()});
  const o=new Headers();
  o.set('content-type',r.headers.get('content-type')||'application/json');o.set('cache-control','no-store');
  const sc=r.headers.get('set-cookie');if(sc)o.set('set-cookie',sc.replace('Path=/admin','Path=/'));
  return new Response(r.body,{status:r.status,headers:o});
}
