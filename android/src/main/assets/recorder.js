const byId=id=>document.getElementById(id)
// A local, purpose-built capture surface. Never request screen, face or audio tracks.
let take=null,preparing=false
function traceChoice(source,i){
 if(!take)return
 if(source!=='Camera'){finishTake('Manual input');return}
 take.events.push({seconds:Math.round((performance.now()-take.start)/100)/10,
  order:round+1,layer:picked.length+1,selected:i+1,target:goal?.[picked.length]+1||null,
  correct:picked.length<3?goal?.[picked.length]===i:null})
}
function finishTake(reason){
 const t=take
 if(!t)return
 take=null;preparing=true;syncRecord();clearInterval(t.timer)
 t.reason=reason;t.canceled=cancels-t.previous
 t.duration=Math.round((performance.now()-t.start)/100)/10
 if(t.rec.state!=='inactive')t.rec.stop()
 t.stream.getTracks().forEach(track=>track.stop())
 byId('record').textContent='Record trial'
 byId('takeInfo').textContent='Preparing clip…'
}
function startTake(){
 if(take){finishTake('Stopped by operator');return}
 if(preparing)return
 if(!camera||missing||performance.now()-lastReceived>300){
  byId('takeInfo').textContent='Connect a camera and wait for Live before starting.';return
 }
 const canvas=document.createElement('canvas')
 canvas.width=1280;canvas.height=720
 const ctx=canvas.getContext('2d')
 let stream,rec
 try{
  stream=canvas.captureStream(15)
  const codec=['video/webm;codecs=vp8','video/webm;codecs=vp9','video/webm'].find(c=>MediaRecorder.isTypeSupported(c))
  if(!codec)throw Error('No WebM encoder')
  rec=new MediaRecorder(stream,{mimeType:codec,videoBitsPerSecond:2200000})
  rec.start(1000)
 }catch{
  stream?.getTracks().forEach(tr=>tr.stop())
  stream={getTracks:()=>[]}
  rec={state:'recording',reportOnly:true,stop(){this.state='inactive';setTimeout(()=>this.onstop(),0)}}
 }
 const chunks=[]
 const t=take={stream,rec,source:cameraSource,start:performance.now(),events:[],previous:cancels,losses:0,
  settings:{threshold:press.threshold,hold:press.hold,scan:+byId('speed').value}}
 rec.ondataavailable=e=>{if(e.data.size)chunks.push(e.data)}
 rec.onerror=()=>finishTake('Recording error')
 rec.onstop=()=>{
  const report={sdk:'SmartSpectra 3.5.0',mode:'camera challenge',source:t.source,settings:t.settings,seconds:t.duration,
   reason:t.reason,signalLosses:t.losses,canceled:t.canceled,events:t.events}
  for(const [key,blob] of [['clip',new Blob(chunks,{type:'video/webm'})],['report',new Blob([JSON.stringify(report,null,2)],{type:'application/json'})]]){
   const el=byId(key);
   el.href='#';el.hidden=!blob.size
   el.onclick=e=>{e.preventDefault();saveFile(blob,key==='clip'?'webm':'json')}
  }
  preparing=false;syncRecord()
  const attempts=t.events.filter(e=>e.correct!==null)
  byId('takeInfo').textContent=(chunks.length?t.reason:'No video · use Screen Record')+' · '+attempts.filter(e=>e.correct).length+' matches in '+attempts.length+' attempts · '+t.losses+' signal losses'
 }
 byId('report').hidden=byId('clip').hidden=true
 round=score=0;start(true)
 byId('record').textContent=rec.reportOnly?'Stop trial':'Stop recording'
 let key='',img,ready=false,history=[]
 const box=(x,y,w,h,color)=>{ctx.fillStyle=color;ctx.fillRect(x,y,w,h)}
 const line=(value,x,y,size,color='#152f37',font='sans-serif',width=1220-x)=>{
  ctx.fillStyle=color;ctx.font='bold '+size+'px '+font;ctx.fillText(value,x,y,width)
 }
 function draw(){
  const sec=(performance.now()-t.start)/1000
  byId('takeInfo').textContent=rec.reportOnly?'Results only · use Android Screen Record':'● REC  '+Math.floor(sec)+'s / 120s'
  if(rec.reportOnly){if(sec>=120)finishTake('Time limit');return}
  const a=draft().join('')
  if(a!==key){
   key=a;ready=false
   const next=new Image();next.onload=()=>{if(key===a){img=next;ready=true}}
   next.src='data:image/svg+xml;charset=utf-8,'+encodeURIComponent(printArt(draft()))
  }
  box(0,0,1280,720,'#f6f2e6')
  line('Signal Press',46,63,42,'#122e38','Georgia')
  line('PRESAGE   /   FACE_LANDMARKS   /   '+t.source,715,53,17,'#007363')
  box(45,95,630,480,'#fff')
  if(ready)ctx.drawImage(img,52,102,616,464)
  line('ORDER '+(round+1)+'  /  3     ·     '+picked.length+' LAYERS LOCKED',715,117,18)
  line(byId('title').textContent,715,170,35,'#152f37','Georgia')
  line(picked.length===3?'Print complete':'Find  '+choices[picked.length][goal[picked.length]],715,210,23,'#a33821')
  Array.from(byId('items').children).forEach((el,i)=>{
   const active=i===focusIndex
   box(715,239+i*72,505,61,active?'#14333b':'#e7e4d9')
   line(el.innerText.replace(/\s+/g,'  '),735,279+i*72,24,active?'white':'#14333b')
  })
  line(missing?'Tracking paused':lastAngle.toFixed(1)+'°   /   '+phase.toUpperCase(),715,498,23)
  history.push(missing?null:lastAngle);if(history.length>100)history.shift()
  box(715,541,500,2,'#c2bca8')
  history.forEach((v,i)=>{if(v!==null)box(715+i*5,540-Math.max(-32,Math.min(32,v*2)),5,5,'#007363')})
  box(0,600,1280,120,'#13343b')
  line(byId('tip').textContent,46,649,29,'white')
  line('Tilt to lock   /   Hold to arm   /   Return to print',46,688,19,'#9de0c9')
  line('CAMERA    '+sec.toFixed(1)+' s',1000,690,18,'#f3bd64')
  if(sec>=120)finishTake('Time limit')
 }
 draw();t.timer=setInterval(draw,67)
}
byId('record').onclick=startTake
for(const id of ['free','game','reset','speed','duration','degrees','zero','download','pause','how']){
 byId(id).addEventListener(byId(id).tagName==='SELECT'?'change':'click',()=>finishTake('Controls changed'),true)
}
