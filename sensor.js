const {shape,angle}=require('./engine')
const {decodeMetrics}=require('@smartspectra/node-sdk/messages')
class Sensor {
  constructor(){this.reset();this.time=-1}
  reset(){this.base=null;this.t0=null;this.count=0}
  packet(buf,us){
    const rows=decodeMetrics(buf).face?.landmarks
    if(!rows?.length)return
    const frame=rows.at(-1),stamp=Number(frame.timestamp)||us
    if(stamp<=this.time)return
    if(stamp-this.time>300000||frame.reset)this.reset()
    this.time=stamp
    const next=shape(frame.value)
    if(!next||frame.reset||frame.stable===false){this.reset();return {hint:'Signal unstable · face forward'}}
    if(!this.base){this.base=next;this.t0=stamp}
    const a=angle(this.base,next)
    if(a===null){this.reset();return {hint:'Recenter your face'}}
    if(this.count<12 || stamp-this.t0<900000){
      if(Math.abs(a)>3){this.reset();return {hint:'Rest at center'}}
      this.count++;return {hint:'Calibrating · hold still'}
    }
    return {angle:+a.toFixed(2),ms:stamp/1000,points:next.length}
  }
}
module.exports=Sensor
