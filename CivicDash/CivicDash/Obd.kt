package pk.civic.autodash
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothSocket
import java.io.IOException
import java.util.UUID

data class Dash(val rpm:Int=0,val speed:Int=0,val cool:Int=0,val iat:Int=0,val thr:Int=0,val load:Int=0,val map:Int=0,val volt:Double=0.0,val lph:Double=0.0,val live:Boolean=false)

object Obd{
 @Volatile var d=Dash()
 @Volatile var status="Not started"
 @Volatile var km=0.0; @Volatile var litres=0.0; @Volatile var secs=0.0; @Volatile var top=0
 @Volatile var alive=false
 @Volatile var raw=""
 @Volatile private var gen=0
 @Volatile private var sock:BluetoothSocket?=null
 fun reset(){km=0.0;litres=0.0;secs=0.0;top=0}
 fun stop(){gen++;try{sock?.close()}catch(e:Exception){}}
 fun start(addr:String){stop();val g=gen;alive=true;Thread{loop(addr,g)}.start()}
 @SuppressLint("MissingPermission")
 private fun loop(addr:String,g:Int){
  while(g==gen){
   try{
    val dev=BluetoothAdapter.getDefaultAdapter().getRemoteDevice(addr)
    val spp=UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    status="Connecting (method 1)..."
    var s=dev.createRfcommSocketToServiceRecord(spp);sock=s
    try{s.connect()}catch(e1:Exception){
     try{s.close()}catch(x:Exception){}
     if(g!=gen)return
     status="Method 1 failed: ${e1.message}. Trying method 2..."
     s=dev.createInsecureRfcommSocketToServiceRecord(spp);sock=s
     try{s.connect()}catch(e2:Exception){
      try{s.close()}catch(x:Exception){}
      if(g!=gen)return
      status="Method 2 failed: ${e2.message}. Trying method 3..."
      s=dev.javaClass.getMethod("createRfcommSocket",Int::class.javaPrimitiveType).invoke(dev,1) as BluetoothSocket;sock=s
      s.connect()
     }
    }
    val i=s.inputStream;val o=s.outputStream
    fun q(c:String):String{
     o.write((c+"\r").toByteArray());o.flush();val sb=StringBuilder()
     while(true){val b=i.read();if(b<0)throw IOException("closed");if(b==62)break;sb.append(b.toChar())}
     return sb.toString().filter{!it.isWhitespace()}
    }
    fun pid(c:String,n:Int):IntArray?{
     val r=q(c);raw=c+" -> "+r;val k=r.indexOf("41"+c.substring(2));if(k<0)return null
     val h=r.substring(k+4);if(h.length<n*2)return null
     return try{IntArray(n){h.substring(it*2,it*2+2).toInt(16)}}catch(e:NumberFormatException){null}
    }
    for(c in listOf("ATZ","ATE0","ATL0","ATS0","ATH0","ATSP0"))q(c)
    status="Connected, reading data..."
    var t0=System.nanoTime()
    while(g==gen){
     val rpm=pid("010C",2)?.let{(it[0]*256+it[1])/4}
     val spd=pid("010D",1)?.get(0)
     val cool=pid("0105",1)?.let{it[0]-40}
     val iat=pid("010F",1)?.let{it[0]-40}
     val thr=pid("0111",1)?.let{it[0]*100/255}
     val ld=pid("0104",1)?.let{it[0]*100/255}
     val map=pid("010B",1)?.get(0)
     val volt=q("ATRV").replace("V","").toDoubleOrNull()
     val p=d;val now=System.nanoTime();val dt=(now-t0)/1e9;t0=now
     val r=rpm?:0;val sp=spd?:0;val m=map?:0;val ia=iat?:p.iat
     // Honda D17 has no MAF: estimate airflow from manifold pressure (speed-density, VE 0.8, 1.668 L)
     val air=if(r>0&&m>0)(r/120.0)*0.001668*0.8*(m*1000.0)*28.97/(8.314*(ia+273.15)) else 0.0
     val lph=air/14.7*3600/745
     if(r>0){secs+=dt;km+=sp*dt/3600;litres+=lph*dt/3600;top=maxOf(top,sp)}
     d=Dash(r,sp,cool?:p.cool,ia,thr?:p.thr,ld?:p.load,m,volt?:p.volt,lph,rpm!=null)
    }
   }catch(e:Exception){
    status="Failed: ${e.javaClass.simpleName} ${e.message}. Retrying in 3s";d=d.copy(live=false)
    try{Thread.sleep(3000)}catch(x:InterruptedException){}
   }
  }
  if(g==gen)alive=false
 }
}
