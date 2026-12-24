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
  label("SIGNAL PRESS     /     1.1",15f)
  label("Choose your camera",31f)
  label("Try CameraX first. Both options use your front camera and Presage SmartSpectra. Tap Use camera inside the studio to give consent.",17f)
  fun action(title:String,custom:Boolean){
   box.addView(Button(this).apply{
    text=title;isAllCaps=false;textSize=17f
    setOnClickListener{startActivity(Intent(this@LaunchActivity,MainActivity::class.java).putExtra("custom",custom))}
   })
  }
  action("Open studio · CameraX",true)
  action("Open studio · SDK camera",false)
  last=label("",15f)
  last.setTextIsSelectable(true)
  setContentView(ScrollView(this).apply{isFillViewport=true;addView(box)})
 }
 override fun onResume(){
  super.onResume()
  val stage=runCatching{filesDir.resolve("stage").readText().take(150)}.getOrDefault("")
  last.text=if(stage.isEmpty()) "No camera or microphone is active here." else
    "Last step — $stage\n\nIf the studio closed unexpectedly, try the other mode. Share only this step if you need help."
 }
}
