package pk.civic.autodash
import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.*

class MainActivity:Activity(){
 private var info:TextView?=null
 private val h=Handler(Looper.getMainLooper())
 private val tick=object:Runnable{override fun run(){
  val perm=if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED)"Bluetooth permission: NOT granted (Settings > Apps > Civic Dash > Permissions > Nearby devices)\n" else ""
  info?.text=perm+"Selected: ${getSharedPreferences("c",0).getString("addr","none")}\nStatus: ${Obd.status}\nLast reply: ${Obd.raw}\nRPM ${Obd.d.rpm}  Speed ${Obd.d.speed}  Coolant ${Obd.d.cool}"
  h.postDelayed(this,700)}}
 override fun onCreate(b:Bundle?){
  super.onCreate(b)
  if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED)
   requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT),1)
 }
 override fun onResume(){super.onResume();build();h.post(tick)}
 override fun onPause(){super.onPause();h.removeCallbacks(tick)}
 override fun onRequestPermissionsResult(r:Int,p:Array<out String>,g:IntArray){super.onRequestPermissionsResult(r,p,g);build()}
 @SuppressLint("MissingPermission")
 private fun build(){
  val prefs=getSharedPreferences("c",0)
  val l=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(40,80,40,40)}
  l.addView(TextView(this).apply{textSize=18f;text="Pick your OBD adapter (pair it in Bluetooth settings first)."})
  info=TextView(this).apply{textSize=16f;setPadding(0,20,0,20)}
  l.addView(info)
  try{
   BluetoothAdapter.getDefaultAdapter()?.bondedDevices?.forEach{dv->
    l.addView(Button(this).apply{text="${dv.name}  ${dv.address}";setOnClickListener{prefs.edit().putString("addr",dv.address).apply();Obd.start(dv.address)}})
   }
  }catch(e:SecurityException){}
  setContentView(ScrollView(this).apply{addView(l)})
 }
}
