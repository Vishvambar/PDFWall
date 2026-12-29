package dev.pdfwall.reader
import android.app.*
import android.content.*
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.graphics.pdf.PdfRenderer
import android.os.*
import android.provider.OpenableColumns
import android.view.*
import android.widget.*
import java.io.File
import kotlin.math.roundToInt

fun Context.settings() = getSharedPreferences("reader",0)
fun File.reader() = ParcelFileDescriptor.open(this,ParcelFileDescriptor.MODE_READ_ONLY).let {
    try { PdfRenderer(it) } catch(e:Exception){it.close();throw e}
}

class Main:Activity(){
    val p by lazy{settings()}
    val green=0xff106456.toInt()
    val ink=0xff153432.toInt()
    fun dp(i:Int)=(i*resources.displayMetrics.density).roundToInt()
    lateinit var col:LinearLayout
    lateinit var image:ImageView
    lateinit var field:EditText
    lateinit var titleLine:TextView
    lateinit var apply:Button
    lateinit var pick:Button
    var i=0
    @Volatile var token=0
    var zoom=Zoom()
    var frame:Frame?=null
    lateinit var reset:Button
    var busy=false
    fun preview(){
        reset.text="${zoom.percent}% · Fit"
        val n=p.getInt("count",0)
        field.setText(if(n>0)(i+1).toString() else "")
        titleLine.text=if(n>0)"${p.getString("name","Document")}  ·  $n pages" else "Select a PDF to preview a page."
        apply.isEnabled=n>0 && !busy
        image.visibility=if(n>0)View.VISIBLE else View.GONE
        val t=++token
        if(n==0)return
        val page=i
        val z=zoom
        var measured:Frame?=null
        work.execute{
            if(token!=t)return@execute
            val b=try{render(page,true,z){measured=it}}catch(e:Exception){null}
            ui.post{
                if(token==t && !isDestroyed){
                    frame=measured;image.setImageBitmap(b)
                    if(b==null){titleLine.text="Preview unavailable. Choose an unlocked PDF.";apply.isEnabled=false}
                }else b?.recycle()
            }
        }
    }
    override fun onResume(){
        super.onResume()
        if(!busy){i=p.getInt("page",0);zoom=p.zoom();preview()}
    }
    fun button(label:String,parent:LinearLayout=col,primary:Boolean=false,action:()->Unit)=Button(this).apply{
        text=label;textSize=16f;isAllCaps=false;setTextColor(if(primary)Color.WHITE else ink)
        background=GradientDrawable().apply{cornerRadius=dp(15).toFloat();setColor(if(primary)green else 0xffdcebe3.toInt())}
        parent.addView(this,LinearLayout.LayoutParams(if(parent==col)-1 else 0,dp(49),if(parent==col)0f else 1f).apply{topMargin=dp(8)})
        setOnClickListener{if(!busy)action()}
    }
    fun label(s:String,size:Int=15)=TextView(this).apply{
        text=s;textSize=size.toFloat();setTextColor(ink);setPadding(0,dp(10),0,dp(5))
        if(size>=20)setTypeface(Typeface.DEFAULT_BOLD)
        col.addView(this)
    }
    fun selected():Int?{
        val page=field.text.toString().toIntOrNull()
        if(page==null || page !in 1..p.getInt("count",0)){notifyUser("Enter a valid page number");return null}
        return page-1
    }
    override fun onCreate(b:Bundle?){
        super.onCreate(b)
        val size=Point()
        windowManager.defaultDisplay.getRealSize(size)
        val w=minOf(size.x,size.y).coerceAtLeast(1)
        val ratio=(maxOf(size.x,size.y).toFloat()/w).coerceIn(1f,2.6f)
        p.edit().putInt("width",w.coerceIn(480,1440)).putFloat("aspect",ratio).apply()
        val scroll=ScrollView(this)
        scroll.setBackgroundColor(0xfff5f7f1.toInt())
        scroll.setOnApplyWindowInsetsListener{v,j->v.setPadding(j.systemWindowInsetLeft,j.systemWindowInsetTop,j.systemWindowInsetRight,j.systemWindowInsetBottom);j}
        col=LinearLayout(this).apply{orientation=1;setPadding(dp(20),dp(12),dp(20),dp(32))}
        scroll.addView(col)
        label("PDFWall",31)
        titleLine=label("")
        pick=button("Choose PDF"){
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply{type="application/pdf";addCategory(Intent.CATEGORY_OPENABLE)},1)
        }
        image=ImageView(this).apply{contentDescription="Page preview";scaleType=ImageView.ScaleType.FIT_CENTER}
        col.addView(image,LinearLayout.LayoutParams(-1,dp(260)).apply{topMargin=dp(14)})
        val bar=LinearLayout(this)
        col.addView(bar)
        button("−",bar){zoom=zoom.shift(-25);preview()}.contentDescription="Zoom out"
        reset=button("Fit",bar){zoom=Zoom();preview()}
        reset.textSize=13f
        button("+",bar){zoom=zoom.shift(25);preview()}.contentDescription="Zoom in"
        var lastX=0f
        var lastY=0f
        var span=0f
        var base=Zoom()
        image.setOnTouchListener{v,e->
            if(busy)return@setOnTouchListener false
            val f=frame?:return@setOnTouchListener false
            when(e.actionMasked){
                MotionEvent.ACTION_DOWN->{
                    lastX=e.x;lastY=e.y
                    v.parent.requestDisallowInterceptTouchEvent(true)
                }
                MotionEvent.ACTION_POINTER_DOWN->if(e.pointerCount==2){
                    span=kotlin.math.hypot(e.getX(0)-e.getX(1),e.getY(0)-e.getY(1)).coerceAtLeast(1f)
                    base=zoom
                }
                MotionEvent.ACTION_MOVE->{
                    val next=if(e.pointerCount==2 && span>0){
                        val now=kotlin.math.hypot(e.getX(0)-e.getX(1),e.getY(0)-e.getY(1))
                        base.shift((base.percent*(now/span-1)/25).roundToInt()*25)
                    }else{
                        val factor=minOf(v.width/540f,v.height/(540f*ratio))
                        val result=zoom.drag(e.x-lastX,e.y-lastY,f.rx*factor,f.ry*factor)
                        lastX=e.x;lastY=e.y
                        result
                    }
                    if(next!=zoom){zoom=next;preview()}
                }
                MotionEvent.ACTION_POINTER_UP->{
                    val k=if(e.actionIndex==0)1 else 0
                    lastX=e.getX(k);lastY=e.getY(k);span=0f
                }
                MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->v.parent.requestDisallowInterceptTouchEvent(false)
            }
            true
        }
        label("Pinch or tap + to zoom. Drag the preview to position the text. Fit restores the whole page.",14)
        val row=LinearLayout(this)
        col.addView(row)
        button("Previous",row){if(i>0){i--;preview()}}
        field=EditText(this).apply{
            inputType=2;isSingleLine=true;gravity=Gravity.CENTER;hint="Page";imeOptions=6
            setOnEditorActionListener{_,_,_->selected()?.let{i=it;preview()};false}
        }
        row.addView(field,LinearLayout.LayoutParams(dp(92),dp(60)))
        button("Next",row){if(i+1<p.getInt("count",0)){i++;preview()}}
        apply=button("Set home wallpaper",primary=true){
            selected()?.let{page->
                i=page;busy=true;preview();apply.text="Applying…"
                work.execute{
                    val ok=applyPage(page,zoom)
                    if(ok){refresh();notifyUser("Page ${page+1} set on home screen")}
                    ui.post{busy=false;apply.text="Set home wallpaper";preview()}
                }
            }
        }
        label("Hold an empty home screen area, open Widgets and add PDFWall pages near the bottom. Use ‹ › for pages and − / + for zoom. The lower arrows move around magnified text. Reset fits the page.")
        label("Page style",21)
        fun option(key:String,s:String,default:Boolean){
            col.addView(Switch(this).apply{
                text=s;textSize=16f;minHeight=dp(46);isChecked=p.getBoolean(key,default)
                setOnCheckedChangeListener{_,v->p.edit().putBoolean(key,v).apply();if(key=="advance")refresh();preview()}
            })
        }
        option("advance","Down at bottom opens next page",false)
        option("crop","Trim white margins",true)
        option("dark","Invert page colours",false)
        val names=listOf("Forest","Slate","Sand","Black")
        fun bgLabel()="Background · "+names[p.getInt("bg",0)]
        lateinit var bg:Button
        bg=button(bgLabel()){p.edit().putInt("bg",(p.getInt("bg",0)+1)%4).apply();bg.text=bgLabel();preview()}
        label("Side margins")
        col.addView(SeekBar(this).apply{
            max=20;progress=p.getInt("padding",5);minimumHeight=dp(44)
            setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onProgressChanged(s:SeekBar,v:Int,user:Boolean){}
                override fun onStartTrackingTouch(s:SeekBar){}
                override fun onStopTrackingTouch(s:SeekBar){p.edit().putInt("padding",s.progress).apply();preview()}
            })
        })
        label("Tap Set home wallpaper to apply changes. A private copy of your PDF stays on this device. The wallpaper can remain after uninstalling.")
        setContentView(scroll)
    }
    override fun onActivityResult(request:Int,result:Int,data:Intent?){
        super.onActivityResult(request,result,data)
        if(result!=RESULT_OK)return
        val uri=data?.data?:return
        busy=true;titleLine.text="Reading PDF…";apply.isEnabled=false
        work.execute{
            val temp=File(filesDir,"import.tmp")
            try{
                val name=contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{if(it.moveToFirst())it.getString(0) else null}?:"Document"
                contentResolver.openInputStream(uri)!!.use{input->temp.outputStream().use{input.copyTo(it)}}
                val n=temp.reader().use{it.openPage(0).close();it.pageCount}
                check(temp.renameTo(File(filesDir,"current.pdf")))
                p.edit().putString("name",name).putInt("count",n).putInt("page",0).remove("applied").remove("magnification").remove("focusX").remove("focusY").commit()
                refresh()
            }catch(e:Exception){notifyUser("Could not open PDF. Choose an unlocked local file.")}
            finally{temp.delete();ui.post{busy=false;i=p.getInt("page",0);zoom=p.zoom();preview()}}
        }
    }
}
