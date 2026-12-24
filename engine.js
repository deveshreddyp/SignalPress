// The browser and test harness run this same state machine.
// A switch closes on either tilt direction, then opens only near neutral.
class Press {
  constructor(degrees=8,hold=460) {
    this.threshold=degrees; this.hold=hold; this.clear()
  }
  clear(){this.state='reset';this.at=null;this.last=null;this.side=0;this.start=null}
  step(a,t) {
    if(!Number.isFinite(a)||!Number.isFinite(t)){this.clear();return 'lost'}
    if(this.last!==null && (t<=this.last||t-this.last>240))this.clear()
    this.last=t
    const n=Math.abs(a), center=n<this.threshold*.42
    if(this.state==='reset'){
      if(!center){this.at=null;return 'reset'}
      this.at??=t
      if(t-this.at>=300)this.state='ready'
    }else if(this.state==='ready'){
      if(n>=this.threshold){this.at=this.start=t;this.side=Math.sign(a);this.state='holding'}
    }else if(t-this.start>3600 || a*this.side<=-this.threshold){
      this.clear();return 'cancel'
    }else if(this.state==='holding'){
      if(n<this.threshold*.74){this.clear();return 'cancel'}
      if(t-this.at>=this.hold)this.state='armed'
    }else if(this.state==='armed'){
      if(center){this.at=t;this.state='returning'}
    }else if(this.state==='returning'){
      if(!center)this.state='armed'
      else if(t-this.at>=180){this.clear();return 'print'}
    }
    return this.state
  }
}
// Best-fit in-plane rotation. All point correspondences are used. No assumptions about eye indices.
function shape(points){
  if(!points||points.length<5)return null
  const x=points.reduce((s,p)=>s+p.x,0)/points.length,y=points.reduce((s,p)=>s+p.y,0)/points.length
  let size=Math.sqrt(points.reduce((s,p)=>s+(p.x-x)**2+(p.y-y)**2,0))
  return Number.isFinite(size)&&size>1e-7?points.map(p=>[(p.x-x)/size,(p.y-y)/size]):null
}
function angle(base,next){
  if(!base||!next||base.length!==next.length)return null
  let dot=0,cross=0
  for(let i=0;i<base.length;i++){
    const [x,y]=base[i],[u,v]=next[i]
    dot+=x*u+y*v;cross+=x*v-y*u
  }
  if(Math.hypot(dot,cross)<.96)return null
  return Math.atan2(cross,dot)*180/Math.PI
}
if(typeof module!=='undefined')module.exports={Press,shape,angle}
