package dev.pdfwall.reader
import kotlin.math.*

data class Zoom(val percent:Int=100,val x:Float=.5f,val y:Float=.5f){
    fun shift(delta:Int):Zoom{
        val new=(percent+delta).coerceIn(100,400)
        return if(new==100)Zoom() else copy(percent=new)
    }
    fun drag(dx:Float,dy:Float,rx:Float,ry:Float)=copy(
        x=if(rx>0)(x-dx/rx).coerceIn(0f,1f) else .5f,
        y=if(ry>0)(y-dy/ry).coerceIn(0f,1f) else .5f)
}
class Frame(w:Int,h:Int,bw:Int,bh:Int,pad:Int,z:Zoom){
    val margin=w*pad/100f
    val top=h*.06f
    val width=w-2*margin
    val height=h*.72f
    val scale=min(width/bw,height/bh)*z.percent/100f
    val rx=max(0f,bw*scale-width)
    val ry=max(0f,bh*scale-height)
    val left=margin+max(0f,width-bw*scale)/2-rx*z.x
    val y=top+max(0f,height-bh*scale)/2-ry*z.y
}

data class Steps(val dx:Float,val dy:Float){
    constructor(f:Frame):this(if(f.rx>0.5f) .2f*f.width/f.rx else 0f,
                              if(f.ry>0.5f) .2f*f.height/f.ry else 0f)
}
data class Reading(val page:Int,val z:Zoom){
    fun move(action:String,s:Steps,total:Int,advance:Boolean):Reading{
        fun clamp(v:Float)=when{v<.00001f->0f;v>.99999f->1f;else->v}
        return when(action){
            "left"->copy(z=z.copy(x=clamp(z.x-s.dx)))
            "right"->copy(z=z.copy(x=clamp(z.x+s.dx)))
            "up"->copy(z=z.copy(y=clamp(z.y-s.dy)))
            "down"->if(advance && page+1<total && (s.dy==0f || z.y>=1f))
                Reading(page+1,z.copy(x=0f,y=0f)) else copy(z=z.copy(y=clamp(z.y+s.dy)))
            "reset"->copy(z=Zoom())
            "minus"->copy(z=z.shift(-25))
            "plus"->copy(z=z.shift(25))
            "back"->copy(page=max(0,page-1))
            "forward"->copy(page=min(total-1,page+1))
            else->this
        }
    }
}
