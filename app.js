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
   if(i===2){if(goal)start();else undo();return}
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
 if(camera)$('mode').textContent='Camera · Waiting for signal'
 if(!missing&&['holding','armed','returning'].includes(press.state)){cancels++;note('Stamp canceled · signal interrupted')}
 missing=true;phase='lost';press.clear();lastAngle=0;info=reason;cycle=0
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
 $('switch').textContent=camera?'Stop camera':phase==='armed'?'Release to stamp':holding?'Keep holding…':'Hold to stamp · Space'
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
  URL.revokeObjectURL(src);c.toBlob(blob=>{const a=document.createElement('a');a.href=URL.createObjectURL(blob);a.download='SignalPress.png';a.click();setTimeout(()=>URL.revokeObjectURL(a.href),8000)})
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
$('zero').onclick=()=>{clearMotion();if(camera){lost('Recalibrating');fetch('/zero',options()).catch(()=>stop())}}
function modal(html){clearMotion();$('details').innerHTML=html;$('modal').showModal()}
$('modal').onclose=()=>clearMotion()
$('how').onclick=()=>modal('<h2>One switch, three impressions</h2><p>Choose a scene, ink and greeting. The dark arrow moves through the options. Hold the switch on your choice. When it turns green, release. You can also tap any row directly.</p><p>With a camera, keep your head level for a second. Tilt gently toward either shoulder to lock a row. When armed, return to your resting position. If a tilt is uncomfortable, use practice or click instead.</p><p>In Print challenge, match three orders. A mismatch costs a retry, never a life. After printing, choose Save PNG. P pauses the scan. Esc stops the camera. With focus on the page, hold Space or use keys 1–3. Adjust speed, angle and hold under the studio.</p>')
const options=()=>({method:'POST',headers:{'X-SignalPress':'consent'}})
function stop(){
 finishTake('Camera stopped')

 if(camera)camera.abort();camera=null;missing=false;clearMotion()
 $('mode').textContent='Practice · Camera off';$('camera').textContent='Use camera';$('label').textContent='Switch input';$('drop').disabled=false;note('Camera stopped')
}
async function live(device){
 $('trial').hidden=false
 const id=camera=new AbortController()
 clearMotion();lost('Starting camera · hold still');paused=false;render()
 $('mode').textContent='Camera · Waiting for signal';$('camera').textContent='Stop camera';$('label').textContent='SmartSpectra · Tilt';$('drop').disabled=true
 try{
  const res=await fetch('/camera',{...options(),headers:{...options().headers,'X-Device':device},signal:id.signal})
  if(!res.ok)throw Error(await res.text())
  const reader=res.body.pipeThrough(new TextDecoderStream()).getReader()
  let carry='',lastStamp=0
  while(camera===id){
   const {value,done}=await reader.read()
   if(done)throw Error('Camera stream ended')
   if(camera!==id)return
   const lines=(carry+value).split('\n');carry=lines.pop()
   for(const l of lines){
    if(!l)continue
    const x=JSON.parse(l)
    if(x.fatal)throw Error(x.fatal)
    if(x.hint){lost(x.hint);$('mode').textContent='Camera · Waiting for signal';continue}
    if(!Number.isFinite(x.angle)||!Number.isFinite(x.ms))continue
    const now=performance.now()
    if(now-lastReceived>300||x.ms-lastStamp>240)lost('Signal gap')
    lastReceived=now;lastStamp=x.ms;missing=false;info=x.points+' points · '+Math.round(x.ms)+' ms'
    $('mode').textContent='Live · Presage SmartSpectra'
    sample(x.angle,now)
   }
  }
 }catch(e){
  if(camera===id){stop();if($('modal').open)$('modal').close();modal('<h2>Camera off</h2><p id="reason"></p><p>Practice is still available. Reconnect only when ready.</p>');$('reason').textContent=e.message}
 }
}
$('camera').onclick=()=>{
 if(camera){stop();return}
 if(!local){modal('<h2>Practice edition</h2><p>Camera mode needs the local SmartSpectra server in the source package. Run npm ci, set your own SDK key in .env, then npm start. This preview never opens your webcam.</p>');return}
 modal('<h2>Before the press starts</h2><p>Adults only. Sit alone. SmartSpectra opens the selected camera and extracts face landmarks locally. The app uses a temporary reference and tilt angle. Optional trial recording saves artwork, tilt and choices only. Delete downloaded files to remove them. Optional telemetry is off. Presage services handle authentication, resource downloads and usage. No medical assessment or identification.</p><p>Stop with Esc or Stop camera. Hiding the tab stops capture. PNG exports contain only postcard art. <a href="https://smartspectra.presagetech.com/docs/telemetry-and-privacy/" target="_blank" rel="noreferrer">SDK privacy</a></p><p><label>Video source <select id="device" style="max-width:100%"><option value="">System default</option></select></label> <button id="devices">List cameras</button></p><p id="deviceStatus" role="status">For a linked Android phone, list cameras and choose your phone.</p><label><input id="consent" type="checkbox"> I agree to camera use and SDK processing.</label><br><button id="go" class="dark" disabled>Start camera</button>')
 const device=$('device'),list=$('devices'),status=$('deviceStatus'),agree=$('consent'),go=$('go')
 const resetConsent=()=>{agree.checked=false;go.disabled=true}
 device.onchange=resetConsent
 list.onclick=async()=>{
  resetConsent();list.disabled=agree.disabled=device.disabled=true
  status.textContent='Checking available devices…'
  try{
   const response=await fetch('/devices',options())
   if(!response.ok)throw Error()
   const rows=await response.json()
   device.replaceChildren(new Option('Choose a camera','',true,true))
   device.options[0].disabled=true
   rows.forEach(row=>device.add(new Option(row.label,row.key)))
   status.textContent=rows.length?'Select your camera, then confirm consent.':'No camera detected. Connect your phone, then list cameras again.'
   device.onchange=()=>{resetConsent();agree.disabled=!device.value}
  }catch{status.textContent='Device list unavailable. Reconnect and retry.'}
  finally{list.disabled=device.disabled=false;agree.disabled=!device.value}
 }
 $('consent').onchange=()=>$('go').disabled=!$('consent').checked
 $('go').onclick=()=>{if(!$('consent').checked)return;$('modal').close();live(device.value)}
}
window.addEventListener('pagehide',()=>{if(camera)stop()})
document.addEventListener('visibilitychange',()=>{if(document.hidden&&camera)stop()})
start();requestAnimationFrame(tick)
