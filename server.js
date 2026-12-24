const http=require('node:http'),fs=require('node:fs'), {fork}=require('node:child_process')
const origin='http://127.0.0.1:4188'
const assets={'/recorder.js':['recorder.js','text/javascript'],'/':['index.html','text/html'],'/engine.js':['engine.js','text/javascript'],'/art.js':['art.js','text/javascript'],'/app.js':['app.js','text/javascript'],'/style.css':['style.css','text/css']}
let active
const server=http.createServer((req,res)=>{
  const finish=(n,s='')=>{res.writeHead(n);res.end(s)}
  res.setHeader('Content-Security-Policy',"default-src 'self'; img-src 'self' blob: data:; style-src 'self' 'unsafe-inline'; frame-ancestors 'none'; object-src 'none'; base-uri 'none'")
  res.setHeader('Cache-Control','no-store')
  if(req.headers.host!=='127.0.0.1:4188')return finish(403)
  if(req.method==='GET'&&Object.hasOwn(assets,req.url)){
    const [name,kind]=assets[req.url]
    res.setHeader('Content-Type',kind+'; charset=utf-8');return finish(200,fs.readFileSync(__dirname+'/'+name))
  }
  if(req.method!=='POST'||req.headers.origin!==origin||req.headers['x-signalpress']!=='consent')return finish(403)
  if(req.url==='/devices'){
    if(active)return finish(409)
    try{
      const devices=require('@smartspectra/node-sdk').SmartSpectraSDK.availableCameras()
      res.setHeader('Content-Type','application/json')
      return finish(200,JSON.stringify(devices.map(({id,name},i)=>({key:Buffer.from(id).toString('base64url'),label:name||'Camera '+(i+1)}))))
    }catch{return finish(503)}
  }
  if(req.url==='/zero'){if(active?.connected)active.send('zero');return finish(204)}
  if(req.url!=='/camera')return finish(404)
  if(active)return finish(409,'A camera session is already active')
  if(!process.env.SMARTSPECTRA_API_KEY)return finish(400,'Missing key · set SMARTSPECTRA_API_KEY in .env and restart')
  res.writeHead(200,{'Content-Type':'application/x-ndjson'});res.flushHeaders()
  const worker=active=fork(__dirname+'/camera.js',[],{silent:true,env:{...process.env,SIGNALPRESS_DEVICE:req.headers['x-device']||''}})
  worker.stdout.resume();worker.stderr.resume()
  const send=obj=>{if(!res.destroyed)res.write(JSON.stringify(obj)+'\n')}
  worker.on('message',send)
  worker.on('error',()=>{send({fatal:'Camera process unavailable'});res.end()})
  const limit=setTimeout(()=>{send({fatal:'Five-minute camera limit reached'});res.end()},300000)
  worker.on('exit',()=>{active=null;clearTimeout(limit);res.end()})
  res.on('close',()=>{
    if(worker.connected)worker.send('stop',()=>{})
    setTimeout(()=>{if(worker.exitCode===null)worker.kill('SIGKILL')},2000).unref()
  })
})
server.listen(4188,'127.0.0.1',()=>console.log('Open '+origin+' in your browser. Camera off until consent.'))
