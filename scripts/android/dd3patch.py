def patch(s):
    def rep(a,b):
        assert s.count(a)==1,(a[:60],s.count(a));return s.replace(a,b)
    s=rep('window.mkLink=function(v){return location.origin+location.pathname+"#go="','window.mkLink=function(v){return (location.protocol==="file:"?"https://mye-med.pages.dev/":location.origin+location.pathname)+"#go="')
    s=rep('const url=mkLink(JSON.parse(d.dataset.l));','const url=d.dataset.u||mkLink(JSON.parse(d.dataset.l));')
    s=rep('e.appendChild(d)})}finally{busy=false}}','e.appendChild(d)});extra()}finally{busy=false}}')
    extra='''function extra(){const base=location.protocol==="file:"?"https://mye-med.pages.dev/":location.origin+location.pathname;document.querySelectorAll("#mlist .mpill").forEach(e=>{if(e.querySelector(":scope > .dd3"))return;let u=null,l=null;if(e.tagName==="A")u=e.href;else if(e.id==="vs-open")l='{"p":"studio"}';else if(e.id==="pwa-inst"||e.dataset.jump)u=base;else return;const d=document.createElement("span");d.setAttribute("role","button");d.className="dd3";d.textContent="\\u22ef";d.setAttribute("aria-label",lang==="ar"?"نسخ رابط":"Copy link");if(u)d.dataset.u=u;else d.dataset.l=l;e.classList.add("hasdd3t");e.appendChild(d)})}
'''
    s=rep('let busy=false;\nfunction deco(){',extra+'let busy=false;\nfunction deco(){')
    s=rep('if(!v||!v.p||NOP.has(v.p))return;try{go(clean(v))}catch(e){}}','if(v&&v.p==="studio"){setTimeout(()=>{const b=document.getElementById("vs-open");if(b)b.click()},900);return}if(!v||!v.p||NOP.has(v.p))return;try{go(clean(v))}catch(e){}}')
    return s

def patch_auth(s):
    a='const s=document.createElement("script");s.src="https://accounts.google.com/gsi/client";s.async=true;\n s.onload=()=>{try{google.accounts.id.initialize({client_id:AUTH_GCID'
    assert s.count(a)==1
    b='if(location.protocol==="file:"){const gs=document.getElementById("gsign");if(gs){gs.innerHTML=\'<iframe id="gbridge" title="Google sign-in" style="border:0;width:100%;max-width:320px;height:96px;background:transparent" src="https://mye-med.pages.dev/auth-bridge.html?l=\'+lang+\'&v=\'+encodeURIComponent(typeof BUILD_ID!=="undefined"?BUILD_ID:"apk")+\'"></iframe>\';if(!window.__gbm){window.__gbm=1;window.addEventListener("message",ev=>{const fr=document.getElementById("gbridge");if(!fr||ev.source!==fr.contentWindow||ev.origin!=="https://mye-med.pages.dev")return;const d=ev.data;if(d&&d.mmauth&&d.j&&d.j.ok)authSave(d.j)})}}}else{'
    s=s.replace(a,b+a)
    # close else after document.head.appendChild(s);
    c1='document.head.appendChild(s);\n const send=document.getElementById("auth-send")'
    c2='document.head.appendChild(s)}\n const send=document.getElementById("auth-send")'
    if s.count(c1)==1:
        s=s.replace(c1,'document.head.appendChild(s)}\n const send=document.getElementById("auth-send")')
    else:
        # site already wraps the Google branch in else{...} (after Electron check): close our extra else too
        assert s.count(c2)==1,('auth close anchor',s.count(c1),s.count(c2))
        s=s.replace(c2,'document.head.appendChild(s)}}\n const send=document.getElementById("auth-send")')
    return s
