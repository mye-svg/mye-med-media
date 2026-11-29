const fs=require('fs'),path=require('path');
const {NtExecutable,NtExecutableResource,Data,Resource}=require('resedit');
exports.default=async function(ctx){
  if(ctx.electronPlatformName!=='win32')return;
  const exePath=path.join(ctx.appOutDir,'MYE_N.exe');
  const exe=NtExecutable.from(fs.readFileSync(exePath));
  const res=NtExecutableResource.from(exe);
  const ico=Data.IconFile.from(fs.readFileSync(path.join(__dirname,'assets','icon.ico')));
  const groups=Resource.IconGroupEntry.fromEntries(res.entries);
  const gid=groups.length?groups[0].id:1, lang=groups.length?groups[0].lang:1033;
  Resource.IconGroupEntry.replaceIconsForResource(res.entries,gid,lang,ico.icons.map(i=>i.data));
  res.outputResource(exe);
  fs.writeFileSync(exePath,Buffer.from(exe.generate()));
  console.log('afterPack: icon stamped into',exePath,'group',gid,lang);
};
