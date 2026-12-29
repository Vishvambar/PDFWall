package dev.pdfwall.reader
import kotlin.math.abs
fun main(){
    check(Zoom().shift(-25)==Zoom())
    check(Zoom(400).shift(25).percent==400)
    check(Zoom(125,0f,1f).shift(-25)==Zoom())
    check(Zoom(200).drag(-100f,100f,50f,40f)==Zoom(200,1f,0f))
    var n=0
    for(w in listOf(540,1080,1440))for(h in listOf(w*2,w*20/9))
    for((bw,bh) in listOf(800 to 1100,800 to 500,500 to 1500))
    for(z in 100..400 step 25)for(pad in listOf(0,5,20))for(pos in listOf(0f,.5f,1f)){
        val f=Frame(w,h,bw,bh,pad,Zoom(z,pos,pos))
        check(abs(f.left+f.rx*pos+minOf(f.width,f.scale*bw)/2-w/2f)<.01f)
        check(abs(f.y+f.ry*pos+minOf(f.height,f.scale*bh)/2-h*.42f)<.01f)
        if(z==100)check(f.rx<.01f && f.ry<.01f)
        val start=Reading(0,Zoom(z,pos,pos))
        val steps=Steps(f)
        fun Reading.tap(a:String,on:Boolean=false)=move(a,steps,2,on)
        check(start.tap("reset")==Reading(0,Zoom()))
        check(start.tap("back")==start && start.tap("forward").tap("forward").page==1)
        for((a,b) in listOf("left" to "right","up" to "down")){
            val horizontal=a=="left"
            val range=if(horizontal)f.rx else f.ry
            val size=if(horizontal)f.width else f.height
            fun Reading.coord()=if(horizontal)this.z.x else this.z.y
            if(range<=.5f){
                check(start.tap(a)==start && start.tap(b)==start)
            }else{
                check(abs((start.tap(b).coord()-pos)*range-minOf((1-pos)*range,.2f*size))<.1f)
                var r=start
                repeat(18){r=r.tap(a)}
                check(r.coord()==0f && r.tap(a)==r)
                repeat(18){r=r.tap(b)}
                check(r.coord()==1f && r.tap(b)==r)
                if(!horizontal){
                    check(r.tap("down",true)==Reading(1,Zoom(z,0f,0f)))
                    val last=r.copy(page=1)
                    check(last.tap("down",true)==last)
                }
            }
        }
        n++
    }
    println("$n frame cases passed")
}
