# Generic Android repack (no Gradle): base = previous release APK, web content = live site.
# usage: python3 build_apk.py BASE_APK OLD_VERSION NEW_VERSION OUT_UNSIGNED [SITE_BASE]
import sys,os,re,json,struct,zipfile,urllib.request as U
BASE,OLDV,NEWV,OUT=sys.argv[1:5];SITE=(sys.argv[5] if len(sys.argv)>5 else 'https://mye-med.pages.dev/').rstrip('/')+'/'
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from dd3patch import patch_auth
def get(p):
    r=U.urlopen(U.Request(SITE+p+'?t=%d'%__import__('time').time(),headers={'User-Agent':'Mozilla/5.0'}),timeout=60);return r.read()
s=get('').decode('utf-8')
s=patch_auth(s)
NEWAUTH=open(os.path.join(os.path.dirname(os.path.abspath(__file__)),'newauth.txt')).read()
i0=s.find('if(location.protocol==="file:"){const gs=');j0=s.find('}else{const s=document.createElement("script");s.src="https://accounts.google.com/gsi/client"',i0)
assert i0>0 and j0>i0,'auth block not found';s=s[:i0]+NEWAUTH+s[j0:]
def rep(a,b,cnt=1):
    global s
    c=s.count(a);assert c==cnt,(a[:70],c);s=s.replace(a,b)
rep('const PACKBASE="packs/";','const PACKBASE=(location.protocol==="file:"?"https://mye-med.pages.dev/packs/":"packs/");')
old='function __loadChunk(u){return __CHP[u]||(__CHP[u]=new Promise((res,rej)=>{const s=document.createElement("script");s.src=u;s.onload=res;s.onerror=()=>rej(new Error("chunk load failed: "+u));document.head.appendChild(s)}))}'
new='function __loadChunk(u){return __CHP[u]||(__CHP[u]=new Promise((res,rej)=>{const src=document.querySelector(\'script[data-ck="\'+u+\'"]\');if(!src)return rej(new Error("chunk missing: "+u));const s=document.createElement("script");s.textContent=src.textContent;document.head.appendChild(s);res()}))}'
rep(old,new)
INL={}
for f in ['dis/dis-1.json','ospe/anat-1.json','ospe/anat-2.json','ospe/hist-1.json','data/cases.json','data/ospeimg.json','packs/specialties.json','packs/specialties_global.json']:
    INL[f]=get(f).decode('utf-8')
shim='<script>if(location.protocol==="file:"){(function(){const _f=window.fetch.bind(window);const INL='+json.dumps(INL,ensure_ascii=False).replace('</','<\\/')+';window.fetch=function(u,o){const k=typeof u==="string"?u:(u&&u.url);if(typeof k==="string"){const b=k.split("?")[0];if(INL[b]!==undefined){const fb=()=>new Response(INL[b],{status:200,headers:{"Content-Type":"application/json"}});const ac=new AbortController();const tm=setTimeout(()=>ac.abort(),4000);return _f("https://mye-med.pages.dev/"+b+"?v="+Date.now(),{signal:ac.signal,cache:"no-store"}).then(r=>{clearTimeout(tm);if(!r.ok)return fb();return r.clone().json().then(()=>r,()=>fb())}).catch(()=>fb())}if(/^(dis|rad|ospe|data|packs)\\//.test(k))return _f("https://mye-med.pages.dev/"+k,o)}return _f(u,o)}})()}</script>'
i=s.index('<script');s=s[:i]+shim+s[i:]
m=re.search(r'APP_VER="([0-9.]+)"',s);assert m,'APP_VER missing';s=s.replace(m.group(0),'APP_VER="%s"'%NEWV)
rep('fetch("data/study-notes.json")','fetch((location.protocol==="file:"?"https://mye-med.pages.dev/":"")+"data/study-notes.json")')
rep('src="atlas3d/index.html"','src="${location.protocol===\'file:\'?\'https://mye-med.pages.dev/\':\'\'}atlas3d/index.html"')
chunks=sorted(set(re.findall(r'data/[A-Za-z0-9_.\-]+\.js',s)))
parts=[]
for c in chunks:
    try:t=get(c).decode('utf-8')
    except Exception as e:print('skip chunk',c,e);continue
    n=len(re.findall(r'</script',t,re.I))
    if n:print('chunk',c,'has',n,'script-close; escaping as <\\/script (JS-equivalent in strings/regex)');t=re.sub(r'</(script)',lambda m:'<\\/'+m.group(1),t,flags=re.I)
    parts.append('<script type="text/plain" data-ck="%s">%s</script>'%(c,t))
j=s.rindex('</body>');s=s[:j]+''.join(parts)+s[j:]
html=s.encode('utf-8');print('html bytes',len(html),'chunks',len(parts))
# manifest
def pool_replace(m,old,new):
    m=bytearray(m);t,hs,sz,sc,stc,fl,ss,sts=struct.unpack_from('<HHIIIIII',m,8);assert t==1 and stc==0 and fl==0
    base=8;offs=struct.unpack_from('<%dI'%sc,m,base+28);strs=[]
    for o in offs:
        p0=base+ss+o;L=struct.unpack_from('<H',m,p0)[0];assert L<0x8000;strs.append(bytes(m[p0+2:p0+2+L*2]).decode('utf-16-le'))
    assert strs.count(old)==1,('versionName count',strs.count(old));strs[strs.index(old)]=new
    data=bytearray();no=[]
    for s_ in strs:no.append(len(data));data+=struct.pack('<H',len(s_))+s_.encode('utf-16-le')+b'\x00\x00'
    while len(data)%4:data+=b'\x00'
    ns=28+4*sc;newchunk=struct.pack('<HHIIIIII',1,28,ns+len(data),sc,0,0,ns,0)+struct.pack('<%dI'%sc,*no)+bytes(data)
    out=bytearray(m[:8])+newchunk+bytes(m[base+sz:])
    struct.pack_into('<I',out,4,len(out));return bytes(out)
zin=zipfile.ZipFile(BASE)
NATDIR=os.path.join(os.path.dirname(os.path.abspath(__file__)),'native')
NATIVE_BROWSER=os.environ.get('MYE_NATIVE_BROWSER')=='1'
NAT={}
if NATIVE_BROWSER:
    import hashlib
    # Only valid on top of the 9.0.18 APK (its compiled classes.dex is what the patched one was built from).
    assert OLDV=='9.0.18','native browser overlay is built for base 9.0.18, got '+OLDV
    assert hashlib.md5(zin.read('classes.dex')).hexdigest()=='fe8827a7c62ae3fe87f16c2a22a2b9fa','base classes.dex differs from the one the overlay was built from'
    for k in ('classes.dex','classes3.dex','AndroidManifest.xml'):NAT[k]=open(os.path.join(NATDIR,k),'rb').read()
    print('native in-app browser overlay: ON')
mf=bytearray(NAT['AndroidManifest.xml'] if NATIVE_BROWSER else zin.read('AndroidManifest.xml'))
i=mf.find(struct.pack('<I',0x0101021b));rm=mf.find(struct.pack('<HH',0x0180,8));idx=(i-(rm+8))//4
hits=[p for p in range(len(mf)-20) if struct.unpack_from('<I',mf,p+4)[0]==idx and struct.unpack_from('<H',mf,p+12)[0]==8 and mf[p+15]==0x10]
assert len(hits)==1,('versionCode attr hits',len(hits));p=hits[0]
oldc=struct.unpack_from('<I',mf,p+16)[0];struct.pack_into('<I',mf,p+16,oldc+1);print('versionCode',oldc,'->',oldc+1)
mf=bytearray(pool_replace(bytes(mf),OLDV,NEWV));print('versionName',OLDV,'->',NEWV)
# vendor files from site, with file: origin fixes (same as previous builds)
V={}
for f in ['vstudio.js','vs-thumbs.js','mp4-muxer.js','webm-muxer.js','mp4-muxer-LICENSE.txt','webm-muxer-LICENSE.txt']:
    try:V['assets/www/vendor/'+f]=get('vendor/'+f)
    except Exception as e:print('vendor skip',f,e)
vs=V.get('assets/www/vendor/vstudio.js')
if vs:
    vs=vs.decode('utf-8');O='(location.protocol==="file:"?"https://mye-med.pages.dev/":"")+'
    for a in ['fetch("vendor/fonts/"','fetch("vendor/tr/"+id','fetch("vendor/tr/list.json")']:
        if a in vs:vs=vs.replace(a,'fetch('+O+a[6:])
    V['assets/www/vendor/vstudio.js']=vs.encode('utf-8')

# ---- optional icon swap: env ICON_PNG = path to a square PNG (1024 recommended). Not set = icons untouched.
ICONS={}
def _icons(path):
    from PIL import Image,ImageDraw
    import io
    src=Image.open(path).convert('RGBA');assert src.width==src.height and src.width>=512,'icon must be a square PNG, at least 512px (1024 recommended)'
    def png(im):
        b=io.BytesIO();im.save(b,'PNG',optimize=True);return b.getvalue()
    out={}
    for d,l,a in [('mdpi',48,108),('hdpi',72,162),('xhdpi',96,216),('xxhdpi',144,324),('xxxhdpi',192,432)]:
        sq=src.resize((l,l),Image.LANCZOS)
        mask=Image.new('L',(l*4,l*4),0);ImageDraw.Draw(mask).ellipse((0,0,l*4-1,l*4-1),fill=255);mask=mask.resize((l,l),Image.LANCZOS)
        rd=Image.new('RGBA',(l,l),(0,0,0,0));rd.paste(sq,(0,0),mask)
        fg=src.resize((a,a),Image.LANCZOS)
        k='res/mipmap-%s-v4/'%d
        out[k+'ic_launcher.png']=png(sq);out[k+'ic_launcher_round.png']=png(rd);out[k+'ic_launcher_foreground.png']=png(fg)
    return out
if os.environ.get('ICON_PNG') and os.path.exists(os.environ['ICON_PNG']):
    ICONS=_icons(os.environ['ICON_PNG']);print('icon swap: %d launcher files from %s'%(len(ICONS),os.environ['ICON_PNG']))
zout=zipfile.ZipFile(OUT,'w',zipfile.ZIP_DEFLATED)
for it in zin.infolist():
    fn=it.filename
    if fn.startswith('META-INF/') and fn.endswith(('.SF','.RSA','.MF','.DSA')):continue
    data=zin.read(fn)
    if fn=='AndroidManifest.xml':data=bytes(mf)
    elif NATIVE_BROWSER and fn=='classes.dex':data=NAT['classes.dex']
    elif fn=='assets/www/index.html':data=html
    elif fn in V:data=V[fn]
    elif fn in ICONS:data=ICONS[fn]
    ct=zipfile.ZIP_STORED if fn=='resources.arsc' or fn.endswith(('.png','.mp3','.webp')) else zipfile.ZIP_DEFLATED
    zout.writestr(fn,data,compress_type=ct)
if NATIVE_BROWSER:zout.writestr('classes3.dex',NAT['classes3.dex'],compress_type=zipfile.ZIP_DEFLATED)
missing=[k for k in ICONS if k not in zin.namelist()]
if missing:print('icon swap WARNING, not in base apk:',missing)
zout.close();print('wrote',OUT,os.path.getsize(OUT))
