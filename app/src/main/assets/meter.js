'use strict';
const api=window.MeterApp, $=id=>document.getElementById(id);
const paths={
 activity:'<path d="M2 13h4l3-8 4 15 3-10 2 3h4"/>',
 tape:'<rect x="3" y="5" width="18" height="14" rx="3"/><path d="m10 9 5 3-5 3z"/>',
 settings:'<path d="m9 3 1-1h4l1 2 3 1 2 1 1 3-1 2v2l1 2-1 3-3 1-2 1-1 2h-4l-1-2-3-1-2-1-1-3 1-2v-2L3 9l1-3 3-1z"/><circle cx="12" cy="12" r="3"/>',
 play:'<path fill="currentColor" stroke="none" d="M6 3.5 21 12 6 20.5z"/>',
 pause:'<path fill="currentColor" stroke="none" d="M5 4h5v16H5zM14 4h5v16h-5z"/>',
 stop:'<rect x="5" y="5" width="14" height="14" rx="2" fill="currentColor" stroke="none"/>',
 lock:'<rect x="5" y="10" width="14" height="11" rx="2"/><path d="M8 10V7a4 4 0 0 1 8 0v3"/><path d="M12 14v3"/>'
};
function icon(key){return '<svg class="icon" viewBox="0 0 24 24" aria-hidden="true">'+paths[key]+'</svg>';}
document.querySelectorAll('[data-i]').forEach(el=>el.innerHTML=icon(el.dataset.i));
const titles={monitor:document.title,recordings:'录音片段',settings:'监测设置'};
let page='monitor', cfg=JSON.parse(api.settings()), live={}, clips=[], revision=-1, expanded='', wave=[], waveFile='', lastPlot='', lastClipState='', dots={};
let selecting=false, menuFile='', checked=new Set(), savedTimes=new Set();
function tab(name){
 if(page==='recordings' && name!==page){selecting=false;checked.clear();closeMenu(false);}
 page=name; Object.keys(titles).forEach(k=>$(k).hidden=k!==name); $('title').textContent=titles[name];
 document.querySelectorAll('nav button').forEach(b=>{if(b.dataset.page===name)b.setAttribute('aria-current','page');else b.removeAttribute('aria-current');});
 window.scrollTo(0,0); if(name==='recordings'){refreshClips();renderClips();} if(name==='monitor')lastPlot='';
 update();
}
document.querySelectorAll('nav button').forEach(b=>b.onclick=()=>tab(b.dataset.page));
window.goBack=()=>{if(menuFile){closeMenu(true);return true;}if(selecting){setSelecting(false);return true;}if(page!=='monitor'){tab('monitor');return true;}return false;};
const rangeUnits={threshold:'dB',minDuration:'秒',release:'秒'};
function settings(){
 ['auto','ai','lock'].forEach(k=>$(k).checked=cfg[k]);
 Object.keys(rangeUnits).forEach(k=>{
  $(k).value=cfg[k];
  rangePaint(k);
 });
 $('correction').value=Number(cfg.correction).toFixed(1);
}
$('appVersion').textContent=api.version();
$('checkUpdate').onclick=()=>{
 $('checkUpdate').disabled=true;$('updateStatus').textContent='正在检查…';$('openRelease').hidden=true;
 api.checkUpdate();
};
window.updateResult=(message,showLink)=>{
 $('checkUpdate').disabled=false;$('updateStatus').textContent=message;$('openRelease').hidden=!showLink;
};
$('openRelease').onclick=()=>api.openRelease();
function rangePaint(k){
 const input=$(k), min=Number(input.min), max=Number(input.max);
 const valueText=input.value+' '+rangeUnits[k];
 $(k+'Value').textContent=valueText;
 input.setAttribute('aria-valuetext',valueText);
 input.style.setProperty('--pct',((Number(input.value)-min)/(max-min)*100)+'%');
}
['auto','ai','lock','correction'].concat(Object.keys(rangeUnits)).forEach(k=>{
 $(k).onchange=()=>{
  let v=['auto','ai','lock'].indexOf(k)!==-1?$(k).checked:$(k).value;
  if(k==='correction' && (v==='' || !isFinite(Number(v)) || Math.abs(Number(v))>30)){
   api.tip('请输入 −30 至 +30 dB 的修正值'); settings(); return;
  }
  api.save(k,String(v));cfg=JSON.parse(api.settings());settings();lastPlot='';
 };
});
Object.keys(rangeUnits).forEach(k=>$(k).oninput=()=>rangePaint(k));
settings();
$('toggle').onclick=()=>{if(live.mode==='running')api.stop();else if(live.mode==='idle')api.start();};
function chart(){
 const history=live.history||[], running=live.mode==='running';
 const end=running?Date.now():(history.length?history[history.length-1][0]:Date.now());
 const rows=history.filter(p=>p[0]>=end-60000);
 const plot=$('plot'), W=Math.max(200,plot.clientWidth), H=Math.max(90,plot.clientHeight);
 const key=[W,H,history.length,end>>9,live.event,revision,cfg.threshold,cfg.auto].join('/');
 if(lastPlot===key)return;lastPlot=key;
 const scale=rows.map(p=>p[1]); scale.push(cfg.threshold,40,80);
 const lo=Math.max(0,Math.floor(Math.min.apply(null,scale)/10)*10);
 const hi=Math.max(lo+20,Math.ceil(Math.max.apply(null,scale)/10)*10);
 const L=31,R=W-8,T=17,B=H-22, mid=(L+R)/2;
 const xx=t=>L+(t-(end-60000))/60000*(R-L);
 const yy=v=>B-(v-lo)/(hi-lo)*(B-T);
 const gridStep=hi-lo>70 || H<144?20:10;
 let svg='<svg viewBox="0 0 '+W+' '+H+'" role="group" aria-label="声级趋势"><text x="4" y="12" fill="#b1b7b8" font-size="10">dB</text>';
 for(let v=lo;v<=hi;v+=gridStep){const y=yy(v);svg+='<path stroke="#353d40" d="M'+L+' '+y+'H'+R+'"/><text x="25" y="'+(y+3)+'" text-anchor="end" fill="#b1b7b8" font-size="10">'+v+'</text>';}
 [0,15,30,45,60].forEach(t=>{let x=L+(R-L)*t/60;svg+='<path stroke="#30373a" d="M'+x+' '+T+'V'+B+'"/>';});
 svg+='<g fill="#b1b7b8" font-size="10"><text x="'+L+'" y="'+(H-5)+'">−60 s</text><text x="'+mid+'" y="'+(H-5)+'" text-anchor="middle">−30 s</text><text x="'+R+'" y="'+(H-5)+'" text-anchor="end">现在</text></g>';
 if(cfg.auto){const y=yy(cfg.threshold);svg+='<path stroke="#ffcc66" stroke-dasharray="5 4" d="M'+L+' '+y+'H'+R+'"/><text x="'+(R-1)+'" y="'+(y-3)+'" text-anchor="end" fill="#ffcc66" font-size="10">'+cfg.threshold+' dB</text>';}
 let line='',prev=0;dots={};
 rows.forEach(p=>{line+=(p[0]-prev>1400?'M':'L')+xx(p[0]).toFixed(1)+' '+yy(p[1]).toFixed(1)+' ';prev=p[0];if(p[2] && (p[2]===live.event || savedTimes.has(p[2])) && (!dots[p[2]]||dots[p[2]][1]<p[1]))dots[p[2]]=p;});
 svg+='<path fill="none" stroke="#ecf0ee" stroke-width="1.8" stroke-linejoin="round" d="'+line+'"/>';
 Object.keys(dots).forEach(id=>{let p=dots[id],x=xx(p[0]),y=yy(p[1]);svg+='<g role="button" tabindex="0" aria-label="查看 '+p[1]+' 分贝的录音" data-event="'+id+'"><circle cx="'+x+'" cy="'+y+'" r="12" fill="transparent"/><circle cx="'+x+'" cy="'+y+'" r="4" fill="#ffcc66"/></g>';});
 $('plot').innerHTML=svg+'</svg>';
 $('plotHint').textContent=Object.keys(dots).length?'点金色标记查看对应录音':(running?(cfg.auto?'虚线为录音触发阈值':'自动录音已关闭'):(rows.length?'本次监测已结束':'开始监测后显示曲线'));
}
function openEvent(target){
 const hit=target.closest('[data-event]');if(!hit)return;
 const id=hit.getAttribute('data-event');refreshClips();
 const c=clips.find(x=>String(x.time)===id);
 if(!c){api.tip(Number(id)===live.event?'片段录制中，结束后可回听':'此片段已删除');return;}
 expanded=c.file;tab('recordings');
 const node=document.querySelector('.clip.selected');if(node)node.scrollIntoView({block:'center'});
}
$('plot').onclick=e=>openEvent(e.target);$('plot').onkeydown=e=>{if(e.key==='Enter'||e.key===' '){e.preventDefault();openEvent(e.target);}};
const pad=n=>String(n).padStart(2,'0');
const clock=ms=>pad(Math.floor(ms/60000))+':'+pad(Math.floor(ms/1000)%60);
function timeOf(t){let d=new Date(t);return [d.getHours(),d.getMinutes(),d.getSeconds()].map(pad).join(':');}
function refreshClips(){
 clips=JSON.parse(api.clips());
 const files=new Set(clips.map(c=>c.file));
 savedTimes=new Set(clips.map(c=>c.time));
 checked.forEach(file=>{if(!files.has(file))checked.delete(file);});
 if(!files.has(expanded))expanded='';
 if(menuFile && !files.has(menuFile))closeMenu(false);
 if(!clips.length){selecting=false;checked.clear();}
}
function setSelecting(value){
 selecting=value;checked.clear();renderClips();
}
function updateToolbar(){
 $('recordTools').hidden=!clips.length;
 $('clipCount').textContent=selecting?'已选 '+checked.size+' 段':'共 '+clips.length+' 段';
 $('selectClips').textContent=selecting?'完成':'多选';
 $('clearClips').textContent=selecting?(checked.size===clips.length?'取消全选':'全选'):'清空全部';
 $('mergeBar').hidden=!selecting;
 $('mergeClips').disabled=checked.size<2;
 $('mergeClips').textContent=checked.size<2?'合并导出 WAV（至少选 2 段）':'合并导出 WAV（'+checked.size+' 段）';
 $('recordings').classList.toggle('selectMode',selecting);
}
$('selectClips').onclick=()=>setSelecting(!selecting);
$('clearClips').onclick=()=>{
 if(!selecting){api.removeAll();return;}
 checked=checked.size===clips.length?new Set():new Set(clips.map(c=>c.file));
 renderClips();
};
$('mergeClips').onclick=()=>{if(checked.size>=2)api.exportSelection(JSON.stringify(Array.from(checked)));};
function closeMenu(restoreFocus){
 const file=menuFile;menuFile='';$('clipMenu').hidden=true;
 if(restoreFocus && file){
  const target=document.querySelector('[data-file="'+file+'"] [data-do=more]');
  if(target)target.focus();
 }
}
function openMenu(file,time){
 menuFile=file;$('menuTitle').textContent=time+' · 录音操作';
 $('clipActions').hidden=false;$('labelForm').hidden=true;
 $('clipMenu').hidden=false;$('clipActions').querySelector('[data-do=rename]').focus();
}
$('clipMenu').onclick=e=>{
 const button=e.target.closest('[data-do]');
 if(!button && e.target!==$('clipMenu'))return;
 if(button && button.dataset.do==='rename'){
  const clip=clips.find(c=>c.file===menuFile);
  if(!clip){closeMenu(false);return;}
  $('menuTitle').textContent=timeOf(clip.time)+' · 自我标记';
  $('clipActions').hidden=true;$('labelForm').hidden=false;
  const input=$('clipLabel');input.value=clip.label;input.focus();input.select();
  return;
 }
 const file=menuFile;closeMenu(true);
 if(!button)return;
 if(button.dataset.do==='export')api.exportAudio(file);
 if(button.dataset.do==='delete')api.remove(file);
};
$('labelForm').onsubmit=e=>{
 e.preventDefault();
 if(!menuFile || $('labelForm').hidden)return;
 const error=api.renameClip(menuFile,$('clipLabel').value.trim());
 if(error){api.tip(error);return;}
 update();closeMenu(true);
};
$('clipMenu').onkeydown=e=>{
 if(e.key==='Escape'){e.preventDefault();closeMenu(true);return;}
 if(e.key!=='Tab')return;
 const panel=$('labelForm').hidden?$('clipActions'):$('labelForm');
 const controls=panel.querySelectorAll('input,button'),first=controls[0],last=controls[controls.length-1];
 if(e.shiftKey && document.activeElement===first){e.preventDefault();last.focus();}
 else if(!e.shiftKey && document.activeElement===last){e.preventDefault();first.focus();}
};
function renderClips(){
 updateToolbar();
 const box=$('clipList');
 if(!clips.length){
  box.innerHTML='<div class="card empty">'+icon('tape')+'<h2>暂无录音片段</h2><p>开始监测后，声音达到 '+cfg.threshold+' dB 时会自动保存片段。</p><button class="outline" id="toMonitor">前往监测</button></div>';
  $('toMonitor').onclick=()=>tab('monitor');return;
 }
 let html='',previous='';const today=new Date().toDateString();
 clips.forEach(c=>{
  const date=new Date(c.time),group=date.toDateString()===today?'今天':date.getFullYear()+'年'+(date.getMonth()+1)+'月'+date.getDate()+'日';
  if(group!==previous){html+='<h2 class="date">'+group+'</h2>';previous=group;}
  const time=timeOf(c.time), playback=!selecting && live.player===c.file;
  const active=playback && live.playing;
  const label=c.label.replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;');
  const heading='<b>'+time+'　'+label+'</b>';
  const summary=heading+'<small>峰值 '+(c.peak<0?'—':c.peak.toFixed(1)+' dB')+' · '+Math.max(0.1,Math.round(c.ms/100)/10)+' 秒</small>';
  const chosen=selecting?checked.has(c.file):(playback || expanded===c.file);
  html+='<article class="card clip'+(chosen?' selected':'')+'" data-file="'+c.file+'">';
  if(selecting){
   html+='<label class="cliphead pick"><input type="checkbox" aria-label="选择 '+time+' 的录音" '+(chosen?'checked':'')+'><span class="clipInfo">'+summary+'</span></label>';
  }else{
   html+='<div class="cliphead"><button class="play" data-do="play" aria-label="'+(active?'暂停':'播放')+' '+time+'">'+icon(active?'pause':'play')+'</button>';
   if(playback){
    html+='<div class="clipInfo"><div class="playingLine">'+heading+'<small id="clock"></small></div><div class="wavebox"><canvas id="wave" aria-hidden="true"></canvas><input id="seek" aria-label="回放进度" type="range" min="0" max="'+c.ms+'" step="50" value="0"></div></div>';
   }else{
    html+='<button class="clipInfo" data-do="play">'+summary+'</button>';
   }
   html+='<button class="more" data-do="more" aria-haspopup="dialog" aria-label="'+time+' 的录音操作"><svg viewBox="0 0 16 10" aria-hidden="true"><circle cx="2" cy="5" r="1.4"/><circle cx="8" cy="5" r="1.4"/><circle cx="14" cy="5" r="1.4"/></svg></button></div>';
  }
  html+='</article>';
 });
 box.innerHTML=html;
 if($('seek'))$('seek').onchange=e=>api.seek(live.player,Number(e.target.value));
 playerProgress();
}
$('clipList').onchange=e=>{
 if(!selecting || e.target.type!=='checkbox')return;
 const row=e.target.closest('[data-file]'),file=row.dataset.file;
 if(e.target.checked)checked.add(file);else checked.delete(file);
 row.classList.toggle('selected',e.target.checked);updateToolbar();
};
$('clipList').onclick=e=>{
 const b=e.target.closest('[data-do]');if(!b)return;
 const file=b.closest('[data-file]').dataset.file;
 if(b.dataset.do==='more'){openMenu(file,timeOf(clips.find(c=>c.file===file).time));return;}
 if(b.dataset.do==='play'){expanded=file;api.play(file);}
};
function playerProgress(){
 const canvas=$('wave');if(!canvas)return;
 const seek=$('seek'),pos=live.pos,total=Number(seek.max);
 if(waveFile!==live.player){waveFile=live.player;wave=JSON.parse(api.waveform(waveFile));}
 if(!seek.matches(':active'))seek.value=pos;
 $('clock').textContent=clock(pos)+' / '+clock(total);
 const w=canvas.clientWidth,h=canvas.clientHeight;if(!w||!h)return;
 const ratio=window.devicePixelRatio||1;canvas.width=w*ratio;canvas.height=h*ratio;
 const ctx=canvas.getContext('2d');ctx.scale(ratio,ratio);const max=Math.max(1,Math.max.apply(null,wave));
 wave.forEach((v,i)=>{let bar=Math.max(2,Math.sqrt(v/max)*(h-3));ctx.fillStyle=i/wave.length<=pos/total?'#ffcc66':'#858f93';ctx.fillRect(i*w/wave.length,(h-bar)/2,Math.max(1,w/wave.length-1.2),bar);});
}
function update(){
 live=JSON.parse(api.live());
 if(live.rev!==revision){revision=live.rev;refreshClips();if(page==='recordings')renderClips();}
 if(page==='monitor'){
 const active=live.mode==='running',pending=live.mode==='starting'||live.mode==='stopping';
 const state=pending?(live.mode==='starting'?'启动中':'正在结束'):active?(live.playing?'回听中 · 暂缓测量':live.event?'录音中':'监测中'):(live.has?'已结束':'待监测');
 $('status').textContent=state;$('status').className='status'+(active?' live':'');
 ['db','avg','max'].forEach(k=>$(k).textContent=live.has?Number(live[k]).toFixed(1):'—');
 $('source').textContent=cfg.ai?live.source:'已关闭';$('scene').textContent=cfg.ai?live.scene:'已关闭';
 $('toggle').disabled=pending;$('toggleText').textContent=pending?state:active?'结束监测':'开始监测';
 $('toggleIcon').innerHTML=icon(active?'stop':'play');$('error').textContent=live.err||'';$('error').hidden=!live.err;chart();
 }else if(page==='recordings'){let key=live.player+'/'+live.playing;if(key!==lastClipState){lastClipState=key;renderClips();}else playerProgress();}
}
window.addEventListener('resize',()=>{if(page==='monitor')chart();});
update();setInterval(()=>{if(!document.hidden)update();},350);
