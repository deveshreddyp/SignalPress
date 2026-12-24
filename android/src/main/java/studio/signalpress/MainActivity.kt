package studio.signalpress

import android.Manifest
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

class MainActivity : ComponentActivity() {
 private lateinit var web: WebView
 private var sensor: SmartSpectraSdk?=null
 private var active=false
 private var pending:String?=null
 private var ready=true
 private var limit:Job?=null
 private var session:Job?=null
 private var ref:DoubleArray?=null
 private var first=0L
 private var last=-1L
 private var count=0
 private val permission=registerForActivityResult(ActivityResultContracts.RequestPermission()){allowed->
  val key=pending; pending=null
  if(allowed && key!=null) begin(key) else call("failed('Camera permission required')")
 }
 private fun call(code:String){ if(!isDestroyed) web.evaluateJavascript(code,null) }
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState)
  web=WebView(this)
  setContentView(web)
  ViewCompat.setOnApplyWindowInsetsListener(web){v,w->
   val i=w.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
   v.setPadding(i.left,i.top,i.right,i.bottom); w
  }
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
  if(active||isFinishing)return
  val field=EditText(this).apply{
   hint="Presage API key"
   inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
   importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
   isSaveEnabled=false
  }
  val dialog=AlertDialog.Builder(this).setTitle("Use front camera?")
   .setMessage("Adults only. Sit alone. I agree to SmartSpectra processing my face landmarks for tilt control. The SDK uses the internet for authentication and usage. Optional telemetry is off. No face video or audio is saved. Your key stays in memory. Record trial separately to save the artwork, motion graph and choices. Delete exports from Downloads.")
   .setView(field).setNegativeButton("Cancel",null).setPositiveButton("Agree and start",null).create()
  dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
  dialog.show()
  dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
   val key=field.text.toString().trim()
   if(key.isBlank()){field.error="Enter your own SDK key";return@setOnClickListener}
   field.text.clear(); dialog.dismiss()
   if(checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)begin(key)
   else{pending=key;permission.launch(Manifest.permission.CAMERA)}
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
   if(active && error!=null)fail("SDK error. Check your key, camera and internet.")
  }
  s.metrics.observe(this){m->
   if(!active||!ready)return@observe
   val f=m?.face?.landmarksList?.lastOrNull()?:return@observe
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
 private fun begin(key:String){
  if(active||isFinishing)return
  try{
   val s=sensor?:SmartSpectraSdk.initialize(applicationContext,SmartSpectraConfig().apply{
    enableTelemetry=false; imageOutputEnabled=false; apiKey=key
    requestedMetrics=listOf(MetricType.FACE_LANDMARKS)
   }).also{sensor=it;bind(it)}
   s.config.apiKey=key
   s.useCamera(CameraSelection.Front)
   active=true;ready=true;reset();last=-1
   web.keepScreenOn=true
   call("connected()")
   limit=lifecycleScope.launch{delay(300000);fail("Five-minute limit reached")}
   session=lifecycleScope.launch{
    try{s.start()}catch(e:CancellationException){throw e}catch(e:Exception){fail("Unable to start. Check SDK key and camera access.")}
   }
  }catch(e:Throwable){fail("SmartSpectra unavailable. Check phone compatibility and key.")}
 }
 private fun fail(msg:String){end();call("failed("+JSONObject.quote(msg)+")")}
 private fun end(){
  if(!active)return
  active=false;web.keepScreenOn=false;limit?.cancel();session?.cancel();reset()
  lifecycleScope.launch(NonCancellable){runCatching{sensor?.stop()}}
  call("disconnected()")
 }
 override fun onPause(){end();super.onPause()}
 override fun onDestroy(){pending=null;end();web.removeJavascriptInterface("Phone");web.destroy();super.onDestroy()}
 private fun toast(s:String){runOnUiThread{Toast.makeText(this,s,Toast.LENGTH_LONG).show()}}
 inner class Bridge {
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
