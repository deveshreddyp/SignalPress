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
  custom=intent.getBooleanExtra("custom",false)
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
   override fun shouldOverrideUrlLoading(view:WebView,request:WebResourceRequest)=true
  }
  web.addJavascriptInterface(Bridge(),"Phone")
  web.loadUrl("file:///android_asset/index.html")
 }
 private fun prompt(){
  if(stopping?.isActive==true){toast("Finishing the last session. Please try again in a moment.");return}

  if(active||starting||isFinishing||needsSetup||dialogOpen)return
  mark("C1 · consent")
  dialogOpen=true
  AlertDialog.Builder(this).setTitle("1 / 3   Camera permission")
   .setMessage("Adults only. Sit alone. I agree to SmartSpectra processing my front camera for tilt control. SDK setup uses network services. Optional telemetry is disabled before measurement. No face footage or microphone audio is saved. The optional recorder saves art, tilt and choices. Camera access starts only after the last step.")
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
  val d=AlertDialog.Builder(this).setTitle("2 / 3   Enter your key")
   .setMessage("SDK loaded. Camera off. Paste only your Presage key. The next step checks the text locally.")
   .setView(field).setNeutralButton("Paste key",null).setNegativeButton("Cancel",null)
   .setPositiveButton("Continue",null).create()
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
   web.post{
    if(isFinishing||isDestroyed||lifecycle.currentState!=Lifecycle.State.RESUMED)return@post
    mark("K2 · awaiting final confirmation")
    dialogOpen=true
    AlertDialog.Builder(this).setTitle("3 / 3   Ready to start")
     .setMessage("Camera permission granted. Key format checked locally. Start to authenticate with Presage and begin live tracking.")
     .setNegativeButton("Cancel",null)
     .setPositiveButton("Start camera"){_,_->
      web.postDelayed({
       if(!isDestroyed && !isFinishing && lifecycle.currentState==Lifecycle.State.RESUMED)begin(key)
      },300)
     }.setOnDismissListener{dialogOpen=false}.show()
   }
  }
 }
 private fun reset(){ref=null;count=0;first=0}
 private fun hint(s:String){call("signalHint("+JSONObject.quote(s)+")")}
 private fun bind(s:SmartSpectraSdk){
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
   if(!active||!ready)return@observe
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
 private fun failure(where:String,code:String){
  val other=if(custom)"SDK camera" else "CameraX"
  val advice=when(code){
   "AUTHENTICATION_FAILED" -> "Check that you copied the complete Presage API key."
   "CREDIT_EXHAUSTED" -> "Check your remaining Presage credits."
   "METRIC_NOT_AUTHORIZED" -> "Check face landmark access on your Presage account."
   "NETWORK_ERROR","SERVER_ERROR" -> "Check the internet connection and retry."
   "TIMESTAMP_GAP","NON_MONOTONIC_TIMESTAMP","INVALID_STATE" -> "Start a fresh session. If it repeats, try $other."
   "SUSTAINED_LOW_FRAME_RATE" -> "Close other camera apps and try again in good light."
   "INPUT_UNAVAILABLE" -> "Close other camera apps and check camera permission."
   "CONFIGURATION_FAILED" -> "Check your Presage configuration."
   else -> "Try $other."
  }
  fail("$where · $code · $advice")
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
 private fun begin(key:String){
  if(active||isFinishing||starting)return
  starting=true
  val token=++generation
  try{
   val s=checkNotNull(sensor)
   mark("K3 · applying SDK key")
   if(s.config.apiKey!=key)s.config.apiKey=key
   mark("S2 · selecting input")
   val input=if(custom)s.useCustomInput() else {s.useCamera(CameraSelection.Front);null}
   active=true;ready=true;received=false;reset();last=-1
   web.keepScreenOn=true;call(if(custom)"connected('CameraX')" else "connected('SDK camera')")
   limit=lifecycleScope.launch{
    delay(45000)
    if(active && !received)hint("No landmarks yet · face the light or switch camera mode")
    delay(255000);if(active)fail("T1 · Five-minute limit reached")
   }
   session=lifecycleScope.launch{
    try{
     mark("S3 · starting engine")
     withTimeout(35000){s.start()}
     ensureActive()
     if(token!=generation||!active)return@launch
     if(input!=null){
      mark("X1 · opening front camera")
      val future=ProcessCameraProvider.getInstance(this@MainActivity)
      future.addListener({
       if(active && generation==token){
        try{
         val engine=future.get()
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
         val gate=FrameGate()
         var halted=false
         fun reject(code:String){
          if(gate.skip(code)){
           web.post{if(active&&token==generation)hint("Frame skipped · $code")}
          }else{
           halted=true
           web.post{if(active&&token==generation)failure("X3",code)}
          }
         }
         useCase.setAnalyzer(worker){frame->
          try{
           if(!halted&&generation==token){
            val ns=frame.imageInfo.timestamp
            val us=if(ns<0)-1L else ns/1000L
            when(gate.check(us)){
             FrameGate.Decision.DROP -> Unit
             FrameGate.Decision.RESTART -> reject("TIMESTAMP_GAP")
             FrameGate.Decision.SEND -> {
              when(val result=submit(input,frame,us)){
               FrameSubmissionResult.Accepted -> gate.accepted()
               is FrameSubmissionResult.Rejected -> reject(result.error.code.name)
              }
             }
            }
           }
          }catch(e:SmartSpectraException){reject(e.error.code.name)}
          catch(e:Exception){reject("FRAME_CONVERSION_FAILED")}
          finally{frame.close()}
         }
         engine.bindToLifecycle(this@MainActivity,CameraSelector.DEFAULT_FRONT_CAMERA,useCase)
         mark("X2 · camera streaming")
        }catch(e:Throwable){fail("X2 · "+e.javaClass.simpleName+" · Try SDK camera.")}
       }
      },mainExecutor)
     }else if(!received)mark("S4 · waiting for landmarks")
    }catch(e:TimeoutCancellationException){if(active)fail("T2 · Startup timed out. Check internet and retry.")}
    catch(e:CancellationException){if(active && generation==token)fail("S5 · Startup interrupted.")}
    catch(e:SmartSpectraException){if(active && generation==token)failure("S3",e.error.code.name)}
    catch(e:Throwable){if(active && generation==token)fail("S3 · "+e.javaClass.simpleName+" · Try the other mode.")}
   }
  }catch(e:SmartSpectraException){failure("S2",e.error.code.name)}
  catch(e:Throwable){fail(stage+" · "+e.javaClass.simpleName)}
  finally{starting=false}
 }
 private fun fail(msg:String){
  end();mark(msg)
  val other=if(custom)"SDK camera" else "CameraX"
  val offer=msg.contains(other)
  call("failed("+JSONObject.quote(msg)+","+JSONObject.quote(if(offer)other else "")+")")
 }
 private fun end(){
  if(!active)return
  active=false;generation++;web.keepScreenOn=false;limit?.cancel();session?.cancel();reset()
  analysis?.let{a->runCatching{a.clearAnalyzer();provider?.unbind(a)}}
  analysis=null;provider=null
  stopping=lifecycleScope.launch(NonCancellable){
   if(!worker.isShutdown){
    val drained=CompletableDeferred<Unit>()
    worker.execute{drained.complete(Unit)}
    withTimeoutOrNull(1500){drained.await()}
   }
   runCatching{sensor?.stop()}
  }
  mark("Camera stopped")
  call("disconnected()")
 }
 override fun onPause(){end();super.onPause()}

 override fun onDestroy(){needsSetup=false;end();worker.shutdown();web.removeJavascriptInterface("Phone");web.destroy();super.onDestroy()}
 private fun toast(s:String){runOnUiThread{Toast.makeText(this,s,Toast.LENGTH_LONG).show()}}
 inner class Bridge {
  @JavascriptInterface fun switchCamera(){runOnUiThread{
   if(!active&&!starting&&!dialogOpen&&!isFinishing){
    custom=!custom
    lifecycleScope.launch{
     stopping?.join()
     if(lifecycle.currentState==Lifecycle.State.RESUMED && !active)prompt()
    }
   }
  }}
  @JavascriptInterface fun request(){runOnUiThread{prompt()}}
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
