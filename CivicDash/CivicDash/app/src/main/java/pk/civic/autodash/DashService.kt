package pk.civic.autodash
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.Surface
import androidx.car.app.*
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Template
import androidx.car.app.navigation.NavigationManager
import androidx.car.app.navigation.NavigationManagerCallback
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.validation.HostValidator
import java.util.Locale

private val ICE=0xFF5CC8FF.toInt();private val MUTED=0xFF7D8B9D.toInt();private val INK=0xFFF2F6FB.toInt()
private val WARN=0xFFFFB74A.toInt();private val BAD=0xFFFF5F56.toInt();private val CARD=0xFF10151C.toInt()

class DashService:CarAppService(){
 override fun createHostValidator():HostValidator=HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
 override fun onCreateSession():Session=object:Session(){
  override fun onCreateScreen(intent:Intent):Screen{
   if(!Obd.alive)carContext.getSharedPreferences("c",0).getString("addr",null)?.let{Obd.start(it)}
   return DashScreen(carContext)
  }
 }
}

class DashScreen(c:CarContext):Screen(c){
 private val h=Handler(Looper.getMainLooper())
 private var surf:Surface?=null
 private val p=Paint(Paint.ANTI_ALIAS_FLAG)
 private val tick=object:Runnable{override fun run(){draw();h.postDelayed(this,100)}}
 init{
  val nm=carContext.getCarService(NavigationManager::class.java)
  nm.setNavigationManagerCallback(object:NavigationManagerCallback{override fun onStopNavigation(){} override fun onAutoDriveEnabled(){}})
  nm.navigationStarted()
  carContext.getCarService(AppManager::class.java).setSurfaceCallback(object:SurfaceCallback{
   override fun onSurfaceAvailable(c:SurfaceContainer){surf=c.surface;h.post(tick)}
   override fun onSurfaceDestroyed(c:SurfaceContainer){h.removeCallbacks(tick);surf=null}
  })
 }
 override fun onGetTemplate():Template=NavigationTemplate.Builder()
  .setActionStrip(ActionStrip.Builder().addAction(Action.Builder().setTitle("Reset trip").setOnClickListener{Obd.reset()}.build()).build()).build()

 private fun f(v:Double,n:Int)=String.format(Locale.US,"%.${n}f",v)
 private fun tx(c:Canvas,s:String,x:Float,y:Float,z:Float,col:Int,a:Paint.Align=Paint.Align.LEFT,b:Boolean=false){
  p.color=col;p.textSize=z;p.textAlign=a;p.typeface=if(b)Typeface.DEFAULT_BOLD else Typeface.DEFAULT;c.drawText(s,x,y,p)
 }
 private fun draw(){
  val s=surf?:return
  val c=try{s.lockCanvas(null)}catch(e:Exception){null}?:return
  try{
   val W=c.width.toFloat();val H=c.height.toFloat();val d=Obd.d
   c.drawColor(0xFF07090D.toInt())
   val lw=W*0.55f
   tx(c,"${d.speed}",lw/2,H*0.5f,H*0.42f,INK,Paint.Align.CENTER,true)
   tx(c,"KM/H",lw/2,H*0.58f,H*0.07f,MUTED,Paint.Align.CENTER)
   tx(c,"${d.rpm} rpm",lw/2,H*0.7f,H*0.08f,ICE,Paint.Align.CENTER)
   val n=(d.rpm.coerceAtMost(7000)/7000f*30).toInt();val sw=(lw-60f)/30f
   for(k in 0 until 30){p.color=if(k<n){if(k>=27)BAD else if(k>=23)WARN else ICE}else 0xFF1A232E.toInt()
    c.drawRoundRect(30f+k*sw,H*0.75f,30f+k*sw+sw-5f,H*0.81f,6f,6f,p)}
   val fuel=if(d.speed>5)f(d.lph/d.speed*100,1)+" L/100" else f(d.lph,1)+" L/h"
   val tiles=listOf(
    Triple("COOLANT","${d.cool} C",if(d.cool>105)BAD else if(d.cool>100)WARN else INK),
    Triple("BATTERY",f(d.volt,1)+" V",if(d.live&&d.rpm>0&&(d.volt<12.5||d.volt>15))WARN else INK),
    Triple("FUEL",fuel,INK),Triple("THROTTLE","${d.thr}%",INK),
    Triple("ENGINE LOAD","${d.load}%",INK),Triple("INTAKE AIR","${d.iat} C",INK))
   val cw=(W-lw-30f)/2;val ch=H*0.27f
   tiles.forEachIndexed{i,t->
    val x=lw+10f+(i%2)*(cw+10f);val y=H*0.03f+(i/2)*(ch+10f)
    p.color=CARD;c.drawRoundRect(x,y,x+cw,y+ch,24f,24f,p)
    tx(c,t.first,x+20f,y+ch*0.3f,H*0.05f,MUTED)
    tx(c,t.second,x+20f,y+ch*0.78f,H*0.1f,t.third,Paint.Align.LEFT,true)
   }
   val m=(Obd.secs/60).toInt();val avg=if(Obd.km>0.3)f(Obd.litres/Obd.km*100,1) else "--"
   tx(c,"Trip ${f(Obd.km,1)} km   ${m/60}:${String.format(Locale.US,"%02d",m%60)}   avg $avg L/100   ${f(Obd.litres,1)} L   top ${Obd.top}   ${Obd.status}",30f,H*0.95f,H*0.05f,MUTED)
  }finally{s.unlockCanvasAndPost(c)}
 }
}
