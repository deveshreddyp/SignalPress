package studio.signalpress

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.*
import android.graphics.Color
import android.view.Gravity

// This screen lives outside the native camera process and never receives the key.
class LaunchActivity: Activity(){
 private lateinit var last:TextView
 override fun onCreate(state:Bundle?){
  super.onCreate(state)
  val box=LinearLayout(this).apply{
   orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER_VERTICAL
   val pad=(26*resources.displayMetrics.density).toInt()
   setPadding(pad,pad*2,pad,pad*2);setBackgroundColor(Color.rgb(247,244,235))
  }
  fun label(msg:String,size:Float)=TextView(this).apply{
   text=msg;textSize=size;setTextColor(Color.rgb(18,52,58));setPadding(0,16,0,22);box.addView(this)
  }
  label("SIGNAL PRESS     /     1.4",15f)
  label("Make a postcard with a head tilt",29f)
  label("Prop your phone upright at eye level. Have your Presage API key ready. You can start recording once the tilt angle moves.",17f)
  fun action(title:String,setup:Boolean){
   box.addView(Button(this).apply{
    text=title;isAllCaps=false;textSize=17f
    if(setup){setBackgroundColor(Color.rgb(18,52,58));setTextColor(Color.WHITE)}
    setOnClickListener{
     isEnabled=false
     runCatching{filesDir.resolve("stage").writeText("S0 · loading studio and SDK")}
     startActivity(Intent(this@LaunchActivity,MainActivity::class.java).putExtra("setup",setup))
     postDelayed({isEnabled=true},600)
    }
   })
  }
  action("Set up camera",true)
  action("Practice without camera",false)
  last=label("",15f)
  last.setTextIsSelectable(true)
  setContentView(ScrollView(this).apply{isFillViewport=true;addView(box)})
 }
 override fun onResume(){
  super.onResume()
  val stage=runCatching{filesDir.resolve("stage").readText().take(215)}.getOrDefault("")
  val exit=if(android.os.Build.VERSION.SDK_INT>=30)runCatching{
   val previous=getSystemService(android.app.ActivityManager::class.java).getHistoricalProcessExitReasons(packageName,0,6).firstOrNull{it.processName==packageName}
   when(previous?.reason){
    android.app.ApplicationExitInfo.REASON_CRASH_NATIVE -> "Last studio exit · native crash"
    android.app.ApplicationExitInfo.REASON_CRASH -> "Last studio exit · Android exception"
    android.app.ApplicationExitInfo.REASON_ANR -> "Last studio exit · unresponsive"
    android.app.ApplicationExitInfo.REASON_LOW_MEMORY -> "Last studio exit · low memory"
    else -> ""
   }
  }.getOrDefault("") else ""
  last.text=if(stage.isEmpty()) "No camera or microphone is active here." else
    "Last step — $stage\n$exit\n\nIf the studio closed unexpectedly, share this last step. Keep your API key private."
 }
}
