// Native SDK isolated from the HTTP server. Only reduced, non-image data crosses IPC.
const {SmartSpectraSDK,MetricType,CameraSelection,ValidationCode,SmartSpectraLogLevel}=require('@smartspectra/node-sdk')
const Sensor=require('./sensor')
const sensor=new Sensor()
let sdk,closing=false,status=null
const emit=o=>{if(process.connected&&!closing)process.send(o)}
async function stop(){
  if(closing)return
  closing=true
  try{await sdk?.stopAsync()}catch{}
  try{await sdk?.destroy()}catch{}
  process.exit(0)
}
function fail(hint){emit({fatal:hint});stop()}
process.on('disconnect',stop)
process.on('message',m=>{if(m==='stop')stop();if(m==='zero')sensor.reset()})
process.on('SIGTERM',stop)
try{
  if(!process.env.SMARTSPECTRA_API_KEY)throw Error('key')
  const devices=SmartSpectraSDK.availableCameras()
  if(!devices.length)throw Error('camera')
  const key=process.env.SIGNALPRESS_DEVICE
  const selected=key&&devices.find(d=>Buffer.from(d.id).toString('base64url')===key)
  if(key&&!selected)throw Error('device')
  sdk=new SmartSpectraSDK({apiKey:process.env.SMARTSPECTRA_API_KEY,
    requestedMetrics:[MetricType.FACE_LANDMARKS],enableTelemetry:false,
    enableAccumulatedOutput:false,logLevel:SmartSpectraLogLevel.kNone})
  sdk.on('error',code=>fail('SDK error '+code+' · check key, network and camera access'))
  sdk.on('validationStatus',code=>{
    status=code
    if(code!==0&&code!==7){
      sensor.reset()
      const label=Object.keys(ValidationCode).find(k=>ValidationCode[k]===code)
      emit({hint:label?label.slice(1).replace(/[A-Z]/g,s=>' '+s).trim():'Center your face'})
    }
  })
  sdk.on('metrics',(buf,t)=>{
    if(status!==0&&status!==7)return
    try{const out=sensor.packet(buf,t);if(out)emit(out)}catch{fail('Could not decode landmarks')}
  })
  sdk.useCamera(selected?CameraSelection.byId(selected.id):CameraSelection.default)
  sdk.start()
}catch(e){fail(e.message==='key'?'Set SMARTSPECTRA_API_KEY in .env and restart':e.message==='device'?'Selected camera disconnected. Reconnect and refresh the list.':e.message==='camera'?'No camera detected':'Unable to open camera. Check permissions and SDK key.')}
