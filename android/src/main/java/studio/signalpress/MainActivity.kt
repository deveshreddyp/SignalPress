package studio.signalpress

import android.Manifest
import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.camera.core.ImageProxy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.core.view.WindowCompat
import android.app.AlertDialog
import android.content.ContentValues
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.MediaStore
import android.text.InputType
import android.util.Base64
import android.view.View
import android.view.WindowManager
import android.webkit.*
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.presagetech.smartspectra.*
import com.presagetech.smartspectra.proto.MetricTypesProto.MetricType
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.OutputStream
import kotlin.math.*
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.lifecycle.Lifecycle
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
 companion object {
  private var handlerInstalled=false
  private var stopping:Job?=null
 }
 private lateinit var web: WebView
 private var sensor: SmartSpectraSdk?=null
 private var active=false
 private var needsSetup=false
 private var dialogOpen=false
 private var ready=true
 private var limit:Job?=null
 private var session:Job?=null
 private var ref:DoubleArray?=null
 private var first=0L
 private var last=-1L
 private var count=0
 private var custom=false
 private var starting=false
 private var opened=false
 private var checking=false
 private var gate=SessionGate()
 private var hasStarted=false
 private var checkJob:Job?=null
 private var provider:ProcessCameraProvider?=null
 private var analysis:ImageAnalysis?=null
 private val worker=Executors.newSingleThreadExecutor()
 private var stage="Studio"
 private var received=false
 @Volatile private var generation=0
 private fun mark(text:String){
  stage=text
  val mode=if(custom)"CameraX" else "SDK camera"
  runCatching{filesDir.resolve("stage").writeText("$mode · $text")}
 }
 private val permission=registerForActivityResult(ActivityResultContracts.RequestPermission()){allowed->
  if(allowed){needsSetup=true;setupIfReady()}
  else {needsSetup=false;fail("P1 · Allow Camera in Android app permissions.")}
 }
 private fun setupIfReady(){
  if(!needsSetup)return
  web.postDelayed({
   if(needsSetup && !isDestroyed && !isFinishing && lifecycle.currentState==Lifecycle.State.RESUMED){
    needsSetup=false
    prepareSdk()
   }
  },350)
 }
 override fun onResume(){super.onResume();setupIfReady()}
 private fun call(code:String){ if(!isDestroyed) web.evaluateJavascript(code,null) }
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState)
  custom=false
  mark("Studio loaded")
  SmartSpectraSdk.shared.config.enableTelemetry=false
  val original=Thread.getDefaultUncaughtExceptionHandler()
  if(original!=null && !handlerInstalled){
   handlerInstalled=true
   val record=filesDir.resolve("stage")
   Thread.setDefaultUncaughtExceptionHandler{thread,err->
    runCatching{
     val root=err.cause?:err
     val frame=root.stackTrace.firstOrNull()
     record.appendText(" · "+root.javaClass.simpleName+" at "+frame?.className?.substringAfterLast('.')+"."+frame?.methodName)
    }
    original.uncaughtException(thread,err)
   }
  }
  web=WebView(this)
  WindowCompat.setDecorFitsSystemWindows(window,false)
  val root=FrameLayout(this)
  root.addView(web,FrameLayout.LayoutParams(-1,-1))
  setContentView(root)
  ViewCompat.setOnApplyWindowInsetsListener(root){v,w->
   val i=w.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
   v.setPadding(i.left,i.top,i.right,i.bottom); WindowInsetsCompat.CONSUMED
  }
  ViewCompat.requestApplyInsets(root)
  web.settings.apply{
   javaScriptEnabled=true
   allowFileAccess=false
   allowContentAccess=false
   blockNetworkLoads=true
   domStorageEnabled=false
  }
  web.webViewClient=object:WebViewClient(){
   override fun onPageFinished(view:WebView,url:String){
    if(!opened && url=="file:///android_asset/index.html"){
     opened=true
     if(savedInstanceState==null && intent.getBooleanExtra("setup",false)){
      lifecycleScope.launch {
       stopping?.join()
       if(lifecycle.currentState==Lifecycle.State.RESUMED && !isFinishing)prompt()
      }
     }
    }
   }
   override fun shouldOverrideUrlLoading(view:WebView,request:WebResourceRequest)=true
  }
  web.addJavascriptInterface(Bridge(),"Phone")
  web.loadUrl("file:///android_asset/index.html")
 }
 private fun prompt(){
  if(stopping?.isActive==true){toast("Finishing the last session. Please try again in a moment.");return}

  if(active||starting||checking||isFinishing||needsSetup||dialogOpen)return
  mark("C1 · consent")
  dialogOpen=true
  AlertDialog.Builder(this).setTitle("1 / 2   Camera permission")
   .setMessage("Adults only. Sit alone. By continuing, you agree to Presage using your front camera for tilt control. Setup needs internet. The app saves no face video or audio. The optional recording shows your art and tilt. Tap Allow setup to continue.")
   .setNegativeButton("Cancel",null)
   .setPositiveButton("Allow setup"){_,_->
    try{
     mark("P0 · camera permission")
     if(checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED){
      needsSetup=true;setupIfReady()
     }else permission.launch(Manifest.permission.CAMERA)
    }catch(t:Throwable){needsSetup=false;fail("P2 · Cannot request camera permission.")}
   }.setOnDismissListener{dialogOpen=false}.show()
 }
 private fun prepareSdk(){
  try{
   mark("S1 · Presage Android initializer")
   val instance=SmartSpectraSdk.shared
   mark("S1b · configuring landmarks")
   instance.config.enableTelemetry=false
   instance.config.imageOutputEnabled=false
   instance.config.requestedMetrics=listOf(MetricType.FACE_LANDMARKS)
   if(sensor==null){sensor=instance;bind(instance)}
   keyPrompt()
  }catch(t:Throwable){fail(stage+" · "+(t.cause?:t).javaClass.simpleName)}
 }
 private fun keyPrompt(){
  mark("K1 · waiting for key")
  val field=EditText(this).apply{
   hint="Presage API key"
   inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
   setSingleLine(true)
   importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
   isSaveEnabled=false
   imeOptions=android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or android.view.inputmethod.EditorInfo.IME_ACTION_DONE
  }
  val d=AlertDialog.Builder(this).setTitle("2 / 2   Enter your key")
   .setMessage("${if(custom)"Backup camera" else "Front camera"} · Paste your Presage API key, then tap Start camera. Keep your face centered and still.")
   .setView(field).setNeutralButton("Paste key",null).setNegativeButton("Cancel",null)
   .setPositiveButton("Start camera",null).create()
  d.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
  dialogOpen=true
  d.setOnDismissListener{dialogOpen=false}
  d.show()
  d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener{
   val clip=runCatching{getSystemService(android.content.ClipboardManager::class.java).primaryClip?.getItemAt(0)?.text}.getOrNull()
   if(clip.isNullOrBlank())field.error="Copy your key first" else field.setText(clip.toString().trim())
  }
  d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
   val key=field.text.toString().trim()
   if(key.isBlank()||key.any{it.isWhitespace()||it.isISOControl()}||key.startsWith("https://")){
    field.error="Paste just the key without spaces or links"
    return@setOnClickListener
   }
   d.dismiss()
   web.postDelayed({
    if(!isDestroyed && !isFinishing && lifecycle.currentState==Lifecycle.State.RESUMED)begin(key)
   },250)
  }
 }
 private fun state(s:SmartSpectraSdk)=s.processingStatus.value?.name?:"UNKNOWN"
 private fun diagnostics(s:SmartSpectraSdk)=
  (if(custom)"CameraX" else "SDK camera")+" · "+state(s)+(if(custom)" · "+gate.acceptedCount()+" frames accepted" else "")
 private fun statusFailure(s:SmartSpectraSdk,token:Int){
  web.postDelayed({
   if(active && token==generation && state(s)!="RUNNING"){
    val code=s.error.value?.code?.name?:"INVALID_STATE"
    failure("S6",code)
   }
  },350)
 }
 private fun reset(){ref=null;count=0;first=0}
 private fun hint(s:String){call("signalHint("+JSONObject.quote(s)+")")}
 private fun bind(s:SmartSpectraSdk){
  s.processingStatus.observe(this){status->
   if(!active || status==null)return@observe
   when(status){
    ProcessingStatus.STARTING -> hint("Starting Presage…")
    ProcessingStatus.RUNNING -> {
     if(!received)hint("Face forward and stay still for calibration")
    }
    ProcessingStatus.ERROR,ProcessingStatus.IDLE,ProcessingStatus.STOPPING ->
     if(hasStarted||status==ProcessingStatus.ERROR)statusFailure(s,generation)
   }
  }
  s.validationStatus.observe(this){status->
   if(!active)return@observe
   val code=status?.code?.name ?: return@observe
   ready=code=="OK"||code=="CHEST_NOT_VISIBLE"
   if(!ready){reset();hint(code.replace('_',' '))}
  }
  s.error.observe(this){error->
   if(active && error!=null)failure("E1",error.code.name)
  }
  s.metrics.observe(this){m->
   if(!active||!ready||!gate.maySend(state(s),true))return@observe
   val f=m?.face?.landmarksList?.lastOrNull()?:return@observe
   if(!received){received=true;mark("L1 · receiving landmarks")}
   val now=android.os.SystemClock.elapsedRealtime()
   if(f.timestamp>0 && f.timestamp<=last)return@observe
   last=f.timestamp
   val pts=f.valueList
   if(f.reset||!f.stable||pts.size<5){reset();hint("Tracking unstable · face forward");return@observe}
   val x=pts.sumOf{it.x.toDouble()}/pts.size
   val y=pts.sumOf{it.y.toDouble()}/pts.size
   val a=DoubleArray(pts.size*2){i->if(i%2==0)pts[i/2].x-x else pts[i/2].y-y}
   val norm=sqrt(a.sumOf{it*it})
   if(!norm.isFinite()||norm<1e-7){reset();hint("Recenter");return@observe}
   for(i in a.indices)a[i]/=norm
   if(ref?.size!=a.size){reset();ref=a;first=now}
   val b=ref!!
   var dot=0.0;var cross=0.0
   for(i in a.indices step 2){dot+=b[i]*a[i]+b[i+1]*a[i+1];cross+=b[i]*a[i+1]-b[i+1]*a[i]}
   val deg=Math.toDegrees(atan2(cross,dot))
   if(hypot(dot,cross)<0.96){reset();hint("Recenter");return@observe}
   if(count<12||now-first<900){
    if(abs(deg)>3)reset() else count++
    hint("Calibrating · rest at center");return@observe
   }
   call("signalAngle($deg,$now,${pts.size})")
  }
 }
 private fun failure(where:String,code:String,detail:String=""){
  val advice=when(code){
   "AUTHENTICATION_FAILED" -> "Check that you copied the complete Presage API key."
   "CREDIT_EXHAUSTED" -> "Check your remaining Presage credits."
   "METRIC_NOT_AUTHORIZED" -> "Check face landmark access on your Presage account."
   "NETWORK_ERROR","SERVER_ERROR" -> "Check the internet connection and retry."
   "TIMESTAMP_GAP","NON_MONOTONIC_TIMESTAMP" -> "The frame timing was interrupted. Restart the camera."
   "INVALID_STATE" -> if(custom)"The backup camera stopped. Tap Use camera to start a new session." else "Presage stopped. Tap Check phone to test the front camera and account."
   "SUSTAINED_LOW_FRAME_RATE" -> "Close other camera apps and try again in good light."
   "INPUT_UNAVAILABLE" -> "Close other camera apps and check camera permission."
   "CONFIGURATION_FAILED" -> "Check your Presage configuration."
   else -> if(custom)"Tap Use camera to restart." else "Tap Check phone for more information."
  }
  val context=sensor?.let{diagnostics(it)}?:""
  fail("$advice\n\n$where · $code$detail\n$context",code !in setOf("AUTHENTICATION_FAILED","METRIC_NOT_AUTHORIZED","CREDIT_EXHAUSTED","NETWORK_ERROR","SERVER_ERROR"))
 }
 // CameraX supplies RGBA. Preserve capture time and apply its orientation once.
 private fun submit(input:CustomInput, frame:ImageProxy, us:Long):FrameSubmissionResult {
  val pixels=frame.toBitmap()
  try{
   val r=frame.imageInfo.rotationDegrees
   val upright=if(r==0)pixels else Bitmap.createBitmap(pixels,0,0,pixels.width,pixels.height,
    Matrix().apply{postRotate(r.toFloat())},false)
   try{return input.sendFrame(upright,us)}
   finally{if(upright!==pixels)upright.recycle()}
  }finally{pixels.recycle()}
 }
 private suspend fun prepareProvider():ProcessCameraProvider=suspendCancellableCoroutine { waiting->
  val future=ProcessCameraProvider.getInstance(this)
  future.addListener({if(waiting.isActive)waiting.resumeWith(runCatching{future.get()})},mainExecutor)
 }
 private fun requestCheck(){
  if(active||checking||starting||dialogOpen||isFinishing)return
  if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){
   toast("Allow camera permission first.");return
  }
  val s=sensor?:return
  dialogOpen=true
  AlertDialog.Builder(this).setTitle("Check this phone?")
   .setMessage("Presage will briefly use your front camera, internet and the current key to check compatibility. Sit alone. No trial will be recorded. You can cancel at any time.")
   .setNegativeButton("Cancel",null)
   .setPositiveButton("Run check"){_,_-> web.post{
    if(!active&&!checking&&!isFinishing&&lifecycle.currentState==Lifecycle.State.RESUMED)runCheck(s)
   }}.setOnDismissListener{dialogOpen=false}.show()
 }
 private fun runCheck(s:SmartSpectraSdk){
  checking=true
  val progress=AlertDialog.Builder(this).setTitle("Checking phone")
   .setMessage("Keep your face centered. Allow up to a minute.")
   .setNegativeButton("Cancel"){_,_->checkJob?.cancel()}
   .setOnCancelListener{checkJob?.cancel()}.show()
  val cleanup=stopping
  val job=lifecycleScope.launch(start=CoroutineStart.LAZY){
   var resultTitle="Check incomplete"
   var next="Please try again on a stable connection."
   try{
    cleanup?.join()
    ensureActive()
    mark("D1 · checking phone")
    s.config.enableTelemetry=false
    s.config.requestedMetrics=listOf(MetricType.FACE_LANDMARKS)
    s.useCamera(CameraSelection.Front)
    val check=withTimeout(60000){s.checkDeviceReadiness()}
    ensureActive()
    resultTitle="Phone check · "+check.verdict.name
    mark("D2 · "+check.verdict.name)
    val key=s.config.apiKey.orEmpty()
    val original=check.reason.orEmpty()
    val text=if(key.isEmpty())original else original.replace(key,"[hidden]")
    next=text.replace(Regex("""[A-Za-z0-9_./+=-]{25,}"""),"[hidden]").take(400)
    if(next.isBlank())next="Return to the studio to start a new session."
   }catch(e:TimeoutCancellationException){next="The phone check timed out. Check the connection and try again."}
   catch(e:CancellationException){return@launch}
   catch(e:SmartSpectraException){next=e.error.code.name}
   catch(e:Exception){next="Check failed · "+e.javaClass.simpleName}
   finally{
    checking=false
    if(!isDestroyed)progress.dismiss()
   }
   if(isActive&&!isDestroyed&&!isFinishing&&lifecycle.currentState==Lifecycle.State.RESUMED){
    dialogOpen=true
    AlertDialog.Builder(this@MainActivity).setTitle(resultTitle).setMessage(next)
     .setPositiveButton("Close",null).setOnDismissListener{dialogOpen=false}.show()
   }
  }
  checkJob=job
  job.start()
  if(job.isActive)stopping=lifecycleScope.launch(NonCancellable){cleanup?.join();job.join()}
 }
 private fun begin(key:String){
  if(active||isFinishing||starting||checking||stopping?.isActive==true)return
  starting=true
  val token=++generation
  val runGate=SessionGate()
  gate=runGate
  hasStarted=false
  active=true;ready=true;received=false;reset();last=-1
  web.keepScreenOn=true;call(if(custom)"connected('CameraX')" else "connected('SDK camera')")
  limit=lifecycleScope.launch{
   delay(25000)
   if(active && !received)hint("Sit in good light and face the camera")
   delay(35000)
   if(active && !received){
    fail("T3 · No face points arrived in 60 seconds. Face the light and try again.",true)
    return@launch
   }
   delay(240000);if(active)fail("T1 · Five-minute limit reached")
  }
  session=lifecycleScope.launch(start=CoroutineStart.LAZY){
   try{
    val s=checkNotNull(sensor)
    val engine=if(custom){
     mark("X1 · preparing front camera")
     withTimeout(12000){prepareProvider()}
    }else null
    ensureActive()
    if(!active||token!=generation)return@launch
    mark("K3 · applying SDK key")
    if(s.config.apiKey!=key)s.config.apiKey=key
    mark("S2 · selecting input")
    val input=if(custom)s.useCustomInput() else {s.useCamera(CameraSelection.Front);null}
    mark("S3 · starting engine")
    hint("Starting Presage…")
    withTimeout(35000){s.start()}
    ensureActive()
    if(token!=generation||!active)return@launch
    hasStarted=true
    withTimeout(4000){
     while(state(s)!="RUNNING"){
      if(state(s)=="ERROR" || state(s)=="STOPPING"){
       failure("S4",s.error.value?.code?.name?:"INVALID_STATE")
       return@withTimeout
      }
      delay(40)
     }
    }
    ensureActive()
    if(token!=generation||!active)return@launch
    runGate.started()
    mark("S4 · running · waiting for landmarks")
    if(input!=null && engine!=null){
         provider=engine
         val resolution=ResolutionSelector.Builder().setResolutionStrategy(
          ResolutionStrategy(android.util.Size(640,480),ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)
         ).build()
         val useCase=ImageAnalysis.Builder()
          .setTargetRotation(web.display?.rotation?:0)
          .setResolutionSelector(resolution)
          .setOutputImageRotationEnabled(false)
          .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
          .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
         analysis=useCase
         val frames=FrameGate()
         var halted=false
         fun reject(code:String,message:String?=null){
          if(frames.skip(code)){
           web.post{if(active&&token==generation)hint("Frame skipped · $code")}
          }else{
           halted=true
           val detail=if(code=="INVALID_STATE")" · "+SessionGate.classify(message) else ""
           web.postDelayed({
            if(active&&token==generation){
             val specific=s.error.value?.code?.name
             failure("X3",specific?:code,detail)
            }
           },if(code=="INVALID_STATE")350L else 0L)
          }
         }
         useCase.setAnalyzer(worker){frame->
          try{
           if(!halted&&runGate.maySend(state(s),generation==token)){
            val ns=frame.imageInfo.timestamp
            val us=if(ns<0)-1L else ns/1000L
            when(frames.check(us)){
             FrameGate.Decision.DROP -> Unit
             FrameGate.Decision.RESTART -> reject("TIMESTAMP_GAP")
             FrameGate.Decision.SEND -> {
              if(!runGate.maySend(state(s),generation==token))return@setAnalyzer
              when(val result=submit(input,frame,us)){
               FrameSubmissionResult.Accepted -> {frames.accepted();runGate.accepted()}
               is FrameSubmissionResult.Rejected -> reject(result.error.code.name,result.error.message)
              }
             }
            }
           }
          }catch(e:SmartSpectraException){reject(e.error.code.name,e.error.message)}
          catch(e:Exception){reject("FRAME_CONVERSION_FAILED")}
          finally{frame.close()}
         }
         engine.bindToLifecycle(this@MainActivity,CameraSelector.DEFAULT_FRONT_CAMERA,useCase)
         mark("X2 · camera streaming")
    }
   }catch(e:TimeoutCancellationException){
    if(active && generation==token){
     if(hasStarted)sensor?.let{failure("S4",it.error.value?.code?.name?:"INVALID_STATE")}
     else fail("T2 · Startup timed out. Check your internet and try again.",true)
    }
   }catch(e:CancellationException){if(active&&generation==token)fail("S5 · Startup interrupted.")}
   catch(e:SmartSpectraException){if(active&&generation==token)failure(if(hasStarted)"X2" else "S3",e.error.code.name)}
   catch(e:Throwable){if(active&&generation==token)fail(stage+" · "+e.javaClass.simpleName,true)}
   finally{if(token==generation)starting=false}
  }
  session?.start()
 }
 private fun fail(msg:String,showCheck:Boolean=false){
  val backup=custom
  end();mark(msg)
  val diagnostic=showCheck && !backup && sensor!=null
  val alternate=if(diagnostic)"backup camera" else ""
  custom=false
  call("failed("+JSONObject.quote(msg)+","+JSONObject.quote(alternate)+","+diagnostic+")")
 }
 private fun end(){
  if(!active)return
  val previous=session
  gate.close()
  active=false;starting=false;hasStarted=false;generation++;web.keepScreenOn=false;limit?.cancel();previous?.cancel();reset()
  analysis?.let{a->runCatching{a.clearAnalyzer();provider?.unbind(a)}}
  analysis=null;provider=null
  stopping=lifecycleScope.launch(NonCancellable){
   previous?.join()
   if(!worker.isShutdown){
    val drained=CompletableDeferred<Unit>()
    worker.execute{drained.complete(Unit)}
    drained.await()
   }
   sensor?.let{s->
    if(state(s) in setOf("STARTING","RUNNING","STOPPING"))runCatching{s.stop()}
    runCatching{s.reset()}
   }
  }
  mark("Camera stopped")
  call("disconnected()")
 }
 override fun onPause(){checkJob?.cancel();end();super.onPause()}

 override fun onDestroy(){needsSetup=false;end();worker.shutdown();web.removeJavascriptInterface("Phone");web.destroy();super.onDestroy()}
 private fun toast(s:String){runOnUiThread{Toast.makeText(this,s,Toast.LENGTH_LONG).show()}}
 inner class Bridge {
  @JavascriptInterface fun switchCamera(){runOnUiThread{
   if(!active&&!starting&&!dialogOpen&&!isFinishing){
    custom=true
    lifecycleScope.launch{
     stopping?.join()
     if(lifecycle.currentState==Lifecycle.State.RESUMED && !active)prompt()
    }
   }
  }}
  @JavascriptInterface fun request(){runOnUiThread{if(!active&&!checking&&!dialogOpen){custom=false;prompt()}}}
  @JavascriptInterface fun checkPhone(){runOnUiThread{requestCheck()}}
  @JavascriptInterface fun halt(){runOnUiThread{end()}}
  @JavascriptInterface fun zero(){runOnUiThread{reset()}}
  private var stream:OutputStream?=null
  private var uri:android.net.Uri?=null
  private var total=0
  @JavascriptInterface fun write(kind:String,chunk:String,start:Boolean,finish:Boolean):Boolean{
   val mime=mapOf("webm" to "video/webm","json" to "application/json","png" to "image/png")[kind]?:return false
   val resolver=contentResolver
   try{
    if(start){
     if(stream!=null)return false
     total=0
     uri=resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,ContentValues().apply{
      put("_display_name","SignalPress-${System.currentTimeMillis()}.$kind");put("mime_type",mime);put("is_pending",1)
     })?:error("Unable to create file")
     stream=resolver.openOutputStream(uri!!)?:error("Unable to write")
    }
    val bytes=Base64.decode(chunk,Base64.DEFAULT)
    total+=bytes.size;require(total<=64000000)
    stream!!.write(bytes)
    if(finish){
     stream!!.close();stream=null
     resolver.update(uri!!,ContentValues().apply{put("is_pending",0)},null,null)
     uri=null;toast("Saved .$kind to Downloads")
    }
    return true
   }catch(e:Exception){
    runCatching{stream?.close();uri?.let{resolver.delete(it,null,null)}};stream=null;uri=null;toast("Save failed. Check storage.");return false
   }
  }
 }
}
