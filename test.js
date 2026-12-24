const test=require('node:test'), assert=require('node:assert/strict')
const {Press,angle,shape}=require('./engine')
const Sensor=require('./sensor')
const {Metrics}=require('@smartspectra/node-sdk/messages')
const points=(angle,scale=1,dx=0,dy=0)=>{
 const t=angle*Math.PI/180
 return [[-2,-1],[2,-1],[0,0],[-1,2],[1,2],[0,4]].map(([x,y])=>({x:dx+scale*(x*Math.cos(t)-y*Math.sin(t)),y:dy+scale*(x*Math.sin(t)+y*Math.cos(t))}))
}
const frame=(deg,t,flags={})=>Metrics.encode({face:{landmarks:[{timestamp:t*1000,stable:true,value:points(deg,1+t/10000,t/90,35),...flags}]}}).finish()
test('relative roll survives scale and translation',()=>{
 for(let i=-25;i<=25;i++)assert.ok(Math.abs(angle(shape(points(0)),shape(points(i,4,800,65)))-i)<1e-6)
 assert.equal(shape(Array(7).fill({x:0,y:0})),null)
 assert.equal(angle([],null),null)
})
test('real protobuf schema with artificial point sets, including reset and duplicate',()=>{
 let s=new Sensor()
 for(let t=50;t<=1100;t+=50)s.packet(frame(0,t),t*1000)
 assert.ok(Math.abs(s.packet(frame(11,1150),1150000).angle-11)<.01)
 assert.equal(s.packet(frame(11,1150),1150000),undefined)
 assert.ok(s.packet(frame(11,1200,{stable:false}),1200000).hint)
 assert.ok(s.packet(frame(5,1250,{reset:true}),1250000).hint)
 assert.ok(s.packet(frame(5,1300),1300000).hint)
})
test('a short impulse, reverse, prolonged hold and stale input do not print',()=>{
 for(let f of [[0,12,12,0],[0,12,12,-12,0],[0,...Array(50).fill(11),0],[0,10,10,10,10,10,10,null,0]]){
 let p=new Press();assert.equal([0,0,0,0,...f,0,0,0,0].map((a,i)=>p.step(a,i*100)).includes('print'),false)
 }
})
test('200 seeded artificial streams against a naive threshold switch',()=>{
 let rand=42;const noise=()=>((rand=rand*16807%2147483647)/2147483647-.5)*2
 let good=0,bad=0,naive=0,naiveGood=0
 const names=['left','right','short bump','camera gap','unstable face','rest','reverse','overlong']
 for(let k=0;k<200;k++){
  const scenario=k%8
  const press=new Press(),sensor=new Sensor()
  let fired=0,crossed=false
  for(let i=1;i<=150;i++){
   let t=i*40,deg=0
   if(i>=46&&i<(scenario===2?49:scenario===7?141:66)&&scenario!==5)deg=(scenario===1||scenario===6&&i>=58?-1:1)*12
   if(scenario===3&&i>=60&&i<=69)continue
   const obs=sensor.packet(frame(deg+noise()*.7,t,{stable:!(scenario===4&&i===61)}),t*1000)
   if(Math.abs(obs?.angle)>=8)crossed=true
   if(press.step(obs?.angle,t)==='print')fired++
  }
  if(scenario<2){good+=+(fired===1);naiveGood+=+crossed}
  else {bad+=+(fired!==0);naive+=+crossed}
 }
 console.log({good,bad,naiveGood,naive})
 assert.equal(good,50);assert.equal(bad,0)
})
test('a selection survives different frame rates, settings and mild jitter',()=>{
 let trials=0
 for(const hz of [15,24,30,60])for(const threshold of [5,8,12])for(const dwell of [300,460,800])for(const side of [-1,1]){
  const p=new Press(threshold,dwell)
  let prints=0
  for(let i=0;i<hz*4;i++){
   const t=i*1000/hz
   const amount=Math.max(0,Math.min(1,(t-620)/220,(2200-t)/240))
   if(p.step(side*(threshold+3)*amount+Math.sin(i*.83)*.75,t)==='print')prints++
  }
  assert.equal(prints,1);trials++
 }
 assert.equal(trials,72)
})
test('losing the signal at any point before commit disarms the switch',()=>{
 for(let drop=0;drop<21;drop++){
  let p=new Press(),prints=0
  for(let i=0;i<65;i++){
   const a=i===15+drop?null:i>=15&&i<32?12:0
   if(p.step(a,i*40)==='print')prints++
  }
  assert.equal(prints,0)
 }
})
