package dev.pdfwall.reader
import android.app.*
import android.appwidget.*
import android.content.*
import android.graphics.*
import android.graphics.pdf.PdfRenderer
import android.os.*
import android.widget.*
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.*

val work=Executors.newSingleThreadExecutor()
val ui=Handler(Looper.getMainLooper())
val backgrounds=listOf(0xff143633.toInt(),0xff15191f.toInt(),0xffe8e1d2.toInt(),Color.BLACK)
fun Context.notifyUser(msg:String){ui.post{Toast.makeText(applicationContext,msg,Toast.LENGTH_LONG).show()}}
fun bounds(b:Bitmap):Rect{
    val line=IntArray(b.width)
    var l=b.width;var r=-1;var t=b.height;var bottom=-1
    for(y in 0 until b.height){
        b.getPixels(line,0,b.width,0,y,b.width,1)
        for(x in line.indices){
            val c=line[x]
            if(Color.red(c)<247 || Color.green(c)<247 || Color.blue(c)<247){
                l=min(x,l);r=max(x,r);t=min(t,y);bottom=y
            }
        }
    }
    if(r<=l || bottom<=t || r-l<b.width/5 || bottom-t<b.height/5)return Rect(0,0,b.width,b.height)
    val pad=b.width/45
    return Rect(max(0,l-pad),max(0,t-pad),min(b.width,r+pad+1),min(b.height,bottom+pad+1))
}
fun SharedPreferences.zoom()=Zoom(getInt("magnification",100),getFloat("focusX",.5f),getFloat("focusY",.5f))
fun Context.render(i:Int,preview:Boolean,z:Zoom,measure:(Frame)->Unit={}):Bitmap{
    val p=settings()
    val w=if(preview)540 else p.getInt("width",1080)
    val h=(w*p.getFloat("aspect",2.22f)).roundToInt()
    val output=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
    val canvas=Canvas(output)
    canvas.drawColor(backgrounds[p.getInt("bg",0)])
    File(filesDir,"current.pdf").reader().use{pdf->pdf.openPage(i).use{page->
        val scale=min(800.0/page.width,1500.0/page.height)
        val source=Bitmap.createBitmap(max(1,(page.width*scale).roundToInt()),max(1,(page.height*scale).roundToInt()),Bitmap.Config.ARGB_8888)
        try{
            source.eraseColor(Color.WHITE)
            page.render(source,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            val box=if(p.getBoolean("crop",true))bounds(source) else Rect(0,0,source.width,source.height)
            val f=Frame(w,h,box.width(),box.height(),p.getInt("padding",5),z)
            measure(f)
            val area=RectF(max(f.margin,f.left),max(f.top,f.y),min(w-f.margin,f.left+box.width()*f.scale),min(f.top+f.height,f.y+box.height()*f.scale))
            val tile=Bitmap.createBitmap(ceil(area.width()).toInt().coerceAtLeast(1),ceil(area.height()).toInt().coerceAtLeast(1),Bitmap.Config.ARGB_8888)
            tile.eraseColor(Color.WHITE)
            val matrix=Matrix()
            matrix.setScale(source.width*f.scale/page.width,source.height*f.scale/page.height)
            matrix.postTranslate(f.left-area.left-box.left*f.scale,f.y-area.top-box.top*f.scale)
            page.render(tile,null,matrix,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            val paint=Paint(Paint.FILTER_BITMAP_FLAG)
            if(p.getBoolean("dark",false))paint.colorFilter=ColorMatrixColorFilter(floatArrayOf(-1f,0f,0f,0f,255f,0f,-1f,0f,0f,255f,0f,0f,-1f,0f,255f,0f,0f,0f,1f,0f))
            canvas.drawBitmap(tile,null,area,paint)
            tile.recycle()
        }finally{source.recycle()}
    }}
    return output
}
fun Context.applyPage(i:Int,z:Zoom):Boolean{
    val p=settings()
    if(i !in 0 until p.getInt("count",0))return false
    try{
        val wm=WallpaperManager.getInstance(this)
        if(wm.getWallpaperId(WallpaperManager.FLAG_LOCK)<=0){
            notifyUser("Set a separate lock screen image in phone settings first to keep your PDF private.")
            return false
        }
        lateinit var steps:Steps
        val b=render(i,false,z){steps=Steps(it)}
        val id=try{wm.setBitmap(b,null,false,WallpaperManager.FLAG_SYSTEM)}finally{b.recycle()}
        check(id>0)
        p.edit().putInt("page",i).putInt("magnification",z.percent).putFloat("focusX",z.x).putFloat("focusY",z.y).putFloat("stepX",steps.dx).putFloat("stepY",steps.dy).putInt("applied",id).commit()
        return true
    }catch(e:Exception){notifyUser("Could not set wallpaper. Check the PDF and wallpaper settings.");return false}
}
private val actions=listOf("back","forward","minus","plus","left","right","up","down","reset")
private fun SharedPreferences.next(name:String,steps:Steps=Steps(getFloat("stepX",0f),getFloat("stepY",0f)))=
    Reading(getInt("page",0),zoom()).move(name,steps,getInt("count",0),getBoolean("advance",false))
fun Context.refresh(){
    val manager=AppWidgetManager.getInstance(this)
    val component=ComponentName(this,Controls::class.java)
    fun id(name:String,type:String="id")=resources.getIdentifier(name,type,packageName)
    val view=RemoteViews(packageName,id("controls","layout"))
    val p=settings()
    val i=p.getInt("page",0);val n=p.getInt("count",0)
    val ready=p.getInt("applied",0)>0 && n>0
    val flags=PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    val open=PendingIntent.getActivity(this,0,Intent(this,Main::class.java),flags)
    view.setTextViewText(id("count"),if(ready)"${i+1} / $n\n${p.zoom().percent}%" else "Open app")
    view.setOnClickPendingIntent(id("count"),open)
    for((step,name) in actions.withIndex()){
        val allowed=ready && (p.next(name)!=Reading(i,p.zoom()) ||
            (!p.contains("stepX") && p.zoom().percent>100 && name in listOf("left","right","up","down")))
        view.setTextColor(id(name),if(allowed)0xffbef7db.toInt() else 0xff708885.toInt())
        view.setOnClickPendingIntent(id(name),if(!ready)open else PendingIntent.getBroadcast(this,step,Intent(this,Controls::class.java).setAction(name),flags))
    }
    manager.updateAppWidget(component,view)
}
class Controls:AppWidgetProvider(){
    override fun onUpdate(c:Context,m:AppWidgetManager,ids:IntArray){c.refresh()}
    override fun onReceive(c:Context,intent:Intent){
        val action=intent.action
        if(action==null || action !in actions)return super.onReceive(c,intent)
        val pending=goAsync()
        work.execute{
            try{
                val p=c.settings()
                val old=p.getInt("applied",0)
                if(old>0 && WallpaperManager.getInstance(c).getWallpaperId(WallpaperManager.FLAG_SYSTEM)==old)
                    {
                    val page=p.getInt("page",0)
                    val z=p.zoom()
                    val next=if(!p.contains("stepX") && action in listOf("left","right","up","down")){
                        var measured=Steps(0f,0f)
                        c.render(page,false,z){measured=Steps(it)}.recycle()
                        p.next(action,measured)
                    }else p.next(action)
                    if(next!=Reading(page,z))c.applyPage(next.page,next.z)
                }
                else{p.edit().remove("applied").apply();c.notifyUser("Open PDFWall to apply a page first.")}
                c.refresh()
            }catch(e:Exception){c.notifyUser("Reapply your page in PDFWall.")}finally{pending.finish()}
        }
    }
}
