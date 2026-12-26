'use strict'
const $=id=>document.getElementById(id)
let press=new Press(), picked=[],focusIndex=0,cycle=0,paused=false,goal=null,score=0,round=0,attempt=0
let camera=null,lastReceived=0,missing=true,holding=false,until=0,info='',count=0,cancels=0
let lastTick=performance.now(),lastArt='',phase='reset',lastAngle=0
const local=location.origin==='http://127.0.0.1:4188'
const labels=['scene','ink','message']
const tips={reset:'Rest at center to enable scanning',holding:'Hold steady until the switch arms…',armed:'Armed · return to center to stamp',returning:'Almost there · stay at center',lost:'Signal lost · selection paused',cancel:'Canceled · return to center'}
function note(line){
 const li=document.createElement('li');li.textContent=line;$('log').prepend(li)
 if($('log').children.length>6)$('log').lastChild.remove()
}
function draft(){return [0,1,2].map(i=>picked[i]??(i===picked.length&&focusIndex<3?focusIndex:0))}
function caption(arr){return arr.map((n,i)=>choices[i][n]).join(' / ')}
function artwork(){
 const a=draft(),key=a.join('')
 if(lastArt===key)return
 lastArt=key;$('paper').innerHTML=printArt(a)
 $('recipe').textContent=caption(a.slice(0,2))
 $('edition').textContent='Proof '+String(1+a[0]*9+a[1]*3+a[2]).padStart(2,'0')+' / 27'
}
function clearMotion(){press.clear();phase='reset';holding=false;cycle=0;lastTick=performance.now()}
function start(nextGame=false){
 picked=[];focusIndex=0;paused=false;clearMotion()
 if(nextGame){goal=[[1,2,0],[2,0,1],[0,1,2]][round%3];attempt=0}else{goal=null;round=score=0}
 render()
}
function render(){
 const done=picked.length===3
 $('free').setAttribute('aria-pressed',!goal);$('game').setAttribute('aria-pressed',!!goal)
 $('step').textContent=done?'Final impression':'Layer '+(picked.length+1)+' of 3'
 $('track').textContent='● '.repeat(picked.length)+'○ '.repeat(3-picked.length)
 $('brief').hidden=!goal
 if(goal)$('brief').textContent='Order '+(round+1)+' / 3  •  '+caption(goal)+'  •  '+score+' / 3 filled'
 $('title').textContent=done?(goal?(score===3?'All orders filled!':'Order filled!'):'Fresh off the press'):'Choose '+['a scene','an ink','a message'][picked.length]
 $('proof').textContent=done?'Ready to save':picked.length+' layers locked'
 $('download').disabled=!done
 $('items').replaceChildren()
 const names=done?['Save PNG',goal&&round<2?'Next order':goal?'Play again':'New postcard',goal?'Go to studio':'Edit message']:choices[picked.length].slice()
 if(!done&&picked.length&&!goal)names.push("Undo last layer")
 names.forEach((name,i)=>{
  const btn=document.createElement('button');btn.className='choice'
  btn.innerHTML='<span>0'+(i+1)+'</span>'+name+'<i></i>'
  btn.onclick=()=>pick(i,'Button')
  $('items').append(btn)
 })
 $('undo').disabled=!picked.length||!!goal
 $('pause').textContent=paused?'Resume scan':'Pause scan'
 focusChoice()
}
function focusChoice(){
 Array.from($('items').children).forEach((b,i)=>{b.classList.toggle('on',i===focusIndex);b.querySelector('i').style.width='0%'})
 artwork()
}
function pick(i,source){
 if(paused)return
 traceChoice(source,i)
 const layer=picked.length
 if(layer===3){
   if(i===0){download();focusIndex=1;note("PNG requested");clearMotion();render();return}
   if(i===2){if(goal){finishTake('Returned to studio');start()}else undo();return}
   if(goal){if(++round===3)score=round=0;start(true)}else start()
   return
 }
 if(i===3&&layer&&!goal){undo();return}
 count++;note(source+' · '+choices[layer][i])
 if(goal&&goal[layer]!==i){
  attempt++;clearMotion();focusIndex=(i+1)%3;focusChoice()
  $('brief').textContent='Try again · find “'+choices[layer][goal[layer]]+'” · '+caption(goal)+' · '+attempt+' retries'
  return
 }
 picked.push(i);focusIndex=0
 if(picked.length===3&&goal)score++
 clearMotion();render()
 $('paper').classList.remove('pressed');void $('paper').offsetWidth;$('paper').classList.add('pressed')
}
function undo(){if(!goal&&picked.length){picked.pop();focusIndex=0;paused=false;clearMotion();render()}}
function sample(a,t){
 lastAngle=a
 if(paused||$('modal').open)return
 phase=press.step(a,t)
 if(phase==='print')pick(focusIndex,camera?'Camera':'Practice')
 else if(phase==='cancel'){cancels++;note('Hold canceled')}
}
function lost(reason){
 if(take&&!missing)take.losses++
 if(camera)$('mode').textContent=cameraSource+' · Waiting for signal'
 if(!missing&&['holding','armed','returning'].includes(press.state)){cancels++;note('Stamp canceled · signal interrupted')}
 missing=true;syncRecord();phase='lost';press.clear();lastAngle=0;info=reason;cycle=0
}
// Describe the last accepted sample. Wall-clock time never advances a gesture.
function tiltGuide(){
 const n=Math.abs(lastAngle)
 const neutral=press.threshold*.42
 if(phase==='ready')return 'Tilt either way to '+press.threshold+'° · '+Math.ceil(Math.max(0,press.threshold-n))+'° to go'
 if(phase==='holding'||phase==='returning'){
  const duration=phase==='holding'?press.hold:180
  const remaining=Math.max(0,duration-(press.last-press.at))
  return (phase==='holding'?'Hold steady':'Stay centered')+' · '+Math.ceil(remaining/50)*50+' ms left'
 }
 if(phase==='armed')return 'Locked · return within '+(Math.floor(neutral*10)/10)+'° of center to stamp'
 if(phase==='reset'&&n>=neutral)return 'Return to center · tap Recenter if your resting position changed'
 return tips[phase]||tips.reset
}
function tick(t){
 const dt=t-lastTick;lastTick=t
 if(camera){
  if(!missing&&t-lastReceived>300)lost('Signal paused · recover at center')
 }else if(t<until){lost('Practice dropout · pending stamp canceled')}
 else {missing=false;sample(holding?press.threshold*1.45:0,t)}
 if(!paused&&!missing&&press.state==='ready'&&!$('modal').open){
  cycle+=Math.min(65,Math.max(0,dt))
  if(cycle>=+$('speed').value){focusIndex=(focusIndex+1)%$('items').children.length;cycle=0;focusChoice()}
 }
 const pct=cycle/+$('speed').value*100
 $('items').children[focusIndex].querySelector('i').style.width=pct+'%'
 const msg=paused?'Scan paused · resume when ready':missing?info:camera?tiltGuide():phase==='ready'?'Hold the switch, then release when armed':(tips[phase]||tips.reset)
 if($('tip').textContent!==msg)$('tip').textContent=msg
 $('switch').classList.toggle('armed',phase==='armed')
 $('switch').textContent=camera?'Stop camera':phase==='armed'?'Release to stamp':holding?'Keep holding…':'Hold to stamp'
 $('degree').textContent=missing?'—':lastAngle.toFixed(1)+'°'
 $('dot').style.left='calc('+Math.min(98,Math.max(2,50+lastAngle*25/press.threshold))+'% - 8px)'
 $('source').textContent=(camera?'SmartSpectra · FACE_LANDMARKS · '+info:'Practice · simulated tilt · no sensor input')+' · '+phase+' · threshold ±'+press.threshold+'°'
 $('stats').textContent=count+' selections · '+cancels+' canceled holds · history in memory only'
 requestAnimationFrame(tick)
}
function download(){
 if(picked.length!==3)return
 const img=new Image(),src=URL.createObjectURL(new Blob([printArt(picked)],{type:'image/svg+xml'}))
 img.onload=()=>{
  const c=document.createElement('canvas');c.width=1880;c.height=1416;c.getContext('2d').drawImage(img,0,0)
  URL.revokeObjectURL(src);c.toBlob(blob=>saveFile(blob,'png'))
 };img.src=src
}
function pause(){finishTake('Paused');paused=!paused;clearMotion();render()}
$('pause').onclick=pause;$('undo').onclick=undo;$('download').onclick=download
$('free').onclick=()=>start();$('game').onclick=()=>{score=round=0;start(true)}
$('reset').onclick=()=>{if(goal&&picked.length===3)score--;start(!!goal)}
$('switch').onpointerdown=e=>{
 if(camera||paused)return
 $('switch').setPointerCapture(e.pointerId);holding=true
}
$('switch').onpointerup=()=>{holding=false}
$('switch').onpointercancel=()=>clearMotion()
$('switch').onclick=()=>{if(camera)stop()}
window.addEventListener('keydown',e=>{
 if(e.code==='Escape'&&camera)stop()
 if($('modal').open||e.target.tagName==='SELECT')return
 if(e.code==='Space'&&(e.target===document.body||e.target===$('switch'))&&!camera){e.preventDefault();if(!e.repeat)holding=true}
 if(!paused&&e.target===document.body&&['1','2','3'].includes(e.key)&&!e.repeat)pick(+e.key-1,'Keyboard')
 if(e.key==='p'&&!e.repeat)pause()
})
window.addEventListener('keyup',e=>{if(e.code==='Space')holding=false})
window.addEventListener('blur',()=>{if(holding)clearMotion()})
$('drop').onclick=()=>{until=performance.now()+1800}
$('degrees').onchange=$('duration').onchange=()=>{press=new Press(+$('degrees').value,+$('duration').value);clearMotion()}
$('speed').onchange=clearMotion
$('zero').onclick=()=>{clearMotion();if(camera){lost('Recalibrating');Phone.zero()}}
function modal(html){clearMotion();$('details').innerHTML=html;$('modal').showModal()}
$('modal').onclose=()=>clearMotion()
$('how').onclick=()=>modal('<h2>One switch, three impressions</h2><p>Choose a scene, ink and greeting. The dark arrow moves through the options. Hold the switch on your choice. When it turns green, release. You can also tap any row directly.</p><p>With a camera, keep your head level for a second. Tilt gently toward either shoulder to lock a row. When armed, return to your resting position. If a tilt is uncomfortable, use practice or click instead.</p><p>In Print challenge, match three orders. A mismatch costs a retry, never a life. After printing, choose Save PNG. Tap Record trial when Live appears. Match the order using tilts. Tap Stop recording, then Save video and Save results to Downloads. If unavailable, use Android Screen Record after key entry. Adjust speed, angle and hold under the studio.</p>')

let cameraSource='SDK camera'
function syncRecord(){
 const enabled=!!camera&&!missing&&!preparing
 $('record').disabled=!enabled&&!take
 $('record').hidden=!camera&&!take
 $('trial').hidden=!camera&&!take&&!preparing&&$('clip').hidden&&$('report').hidden
}
function stop(){if(camera)Phone.halt();disconnected()}
function disconnected(){
 finishTake('Camera stopped');camera=null;missing=false;clearMotion()
 document.body.classList.remove('live');syncRecord()
 $('mode').textContent='Practice · Camera off';$('camera').textContent='Use camera';$('label').textContent='Switch input';$('drop').disabled=false
}
function failed(msg,other='',check=false){
 disconnected()
 if($('modal').open)$('modal').close()
 modal('<h2>Camera off</h2><p id="reason"></p><button id="checkPhone" class="dark" hidden>Check phone</button> <button id="alternate" hidden></button>')
 $('reason').textContent=msg
 if(check){
  $('checkPhone').hidden=false
  $('checkPhone').onclick=()=>{$('modal').close();Phone.checkPhone()}
 }
 if(other){
  $('alternate').textContent='Try '+other
  $('alternate').hidden=false
  $('alternate').onclick=()=>{$('modal').close();Phone.switchCamera()}
 }
}
function connected(source='SDK camera'){
 cameraSource=source;stamp=0
 camera=true;paused=false;clearMotion();lastReceived=0
 document.body.classList.add('live')
 $('trial').hidden=false;$('camera').textContent='Stop camera';$('drop').disabled=true
 $('label').textContent='SmartSpectra · Tilt'
 render();lost('Starting · rest at center');syncRecord();window.scrollTo(0,0)
}
function signalHint(msg){if(camera)lost(msg)}
let stamp=0
function signalAngle(angle,time,n){
 if(!camera||!Number.isFinite(angle))return
 const now=performance.now()
 if(now-lastReceived>300||time-stamp>240)lost('Signal gap')
 stamp=time;lastReceived=now;missing=false;info=n+' points'
 $('mode').textContent='Live · Presage SmartSpectra · '+cameraSource;syncRecord()
 sample(angle,now)
}
$('camera').onclick=()=>camera?stop():Phone.request()
let saving=false
async function saveFile(blob,type){
 if(saving||!blob||!blob.size)return
 saving=true
 try{
  for(let off=0;off<blob.size;off+=98304){
   const part=blob.slice(off,off+98304)
   const base64=await new Promise((resolve,reject)=>{
    const reader=new FileReader();reader.onload=()=>resolve(reader.result.split(',')[1]);reader.onerror=reject;reader.readAsDataURL(part)
   })
   if(!Phone.write(type,base64,off===0,off+part.size===blob.size))break
  }
 }finally{saving=false}
}
window.addEventListener('pagehide',()=>{if(camera)stop()})
document.addEventListener('visibilitychange',()=>{if(document.hidden&&camera)stop()})
start();requestAnimationFrame(tick)
