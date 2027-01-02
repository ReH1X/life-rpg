package dev.liferpg.pilot

import android.app.*
import android.content.*
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.text.InputType
import android.view.*
import android.widget.*
import java.time.*

typealias Page = MainActivity.()->Unit
class MainActivity: Activity(){
    lateinit var store:Store
    val p get()=store.profile
    val day get()=store.day
    val handler=Handler(Looper.getMainLooper())
    private class Route(val compact:Boolean,val content:Page,var y:Int=0,var trainer:Boolean=false)
    val map by lazy{CrystalMap(this)}
    private val coach by lazy{CoachClock(this)}
    var showingAward=false
    private var foreground=false
    fun trainerActive(){stack.lastOrNull()?.trainer=true}
    fun markCoach(flush:Boolean=false){
        coach.mark(foreground && tab==1 && stack.any{it.trainer} && day.engaged() && !day.b("workout") && !day.b("sick"),flush)
    }
    private val stack=mutableListOf<Route>()
    var mealGroup="Завтрак"
    private var tab=0
    private lateinit var parent:LinearLayout
    private lateinit var scroll:ScrollView
    private var color= listOf<Int>()
    val surface get()=color[0]
    val muted get()=color[3]
    var updateDashboard:(()->Unit)?=null
    val accent get()=color[4]
    val ink get()=color[1]
    var counter:TextView?=null
    var tick:(()->Unit)?=null
    var healthText=""
    var healthSteps:TextView?=null
    var usage:TextView?=null
    var screenReading=ScreenReading(Access.CHECKING)
    var usageRequest=0
    var readId=0
    var request:((ByteArray)->Unit)?=null
    val themes=listOf("Песок","Хвойный лес","Полночь","Аметист","Фарфор","Классика","Тёмный песок","Розовый кварц")
    private val palettes=listOf("FFFCF6 302821 F6F1E8 6B5C4E 984718","172927 ECFFF8 0D1918 ADCBC2 65E4B4",
        "171E30 F1F4FF 0D111F B2BBD3 8CB8FF","251937 FFF6FF 170F24 CEBDD9 CB9DFF",
        "FFFFFF 162339 F0F4FA 52617A 214FBD","FFFFFF 173D35 F3F4ED 52675F 17624E",
        "332921 FFF0D9 211A15 D0BDA7 F2B978","FFFCFE 422239 FBEAF2 79556C A12F69")
    val isDarkTheme get()=p.n("theme") in 1..3 || p.n("theme")==6
    private val tabs=listOf("Задания","Спорт","Навыки","Питание","Профиль")
    private val pages=listOf<Page>({todayPage()},{sport()},{skills()},{food()},{profile()})
    private var revision=0
    fun dp(x:Int)=(x*resources.displayMetrics.density+0.5).toInt()
    fun bg(c:Int,r:Int=16)=GradientDrawable().apply{setColor(c);cornerRadius=dp(r).toFloat()}
    fun msg(t:String){Toast.makeText(this,t,Toast.LENGTH_SHORT).show()}
    fun runAction(f:()->Unit){
        if(today()!=store.date){newDay();return}
        try{f()}catch(e:Exception){msg(if(e is IllegalArgumentException && e.message?.contains(Regex("[а-я]"))==true)e.message!! else "Проверь данные и доступ к файлу")}
    }
    fun text(t:String,size:Int=16,c:Int=ink,bold:Boolean=false):TextView {
        val v=TextView(this).apply{
            text=t;textSize=size.toFloat();setTextColor(c)
            if(bold)setTypeface(Typeface.DEFAULT,Typeface.BOLD)
            setPadding(0,dp(5),0,dp(5));setLineSpacing(dp(2).toFloat(),1f)
        }
        parent.addView(v,-1,-2);return v
    }
    fun title(t:String)=text(t,26,ink,true)
    fun head(t:String)=text(t,19,ink,true)
    fun hint(t:String)=text(t,14,color[3])
    fun button(t:String,primary:Boolean=false,action:()->Unit){
        val token=revision
        val v=text(t,16,if(primary) if(isDarkTheme)Color.rgb(16,26,31) else Color.WHITE else accent,true)
        v.gravity=if(primary)Gravity.CENTER else Gravity.CENTER_VERTICAL
        v.minHeight=dp(48);v.setPadding(dp(8),dp(10),dp(8),dp(10))
        if(primary)v.background=bg(accent,12)
        v.isFocusable=true
        v.setOnClickListener{if(token==revision)runAction(action)}
        (v.layoutParams as LinearLayout.LayoutParams).setMargins(0,dp(3),0,dp(3))
    }
    fun input(label:String,value:String="",num:Boolean=true):EditText{
        hint(label)
        val v=EditText(this).apply{
            inputType=if(num)InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL else InputType.TYPE_CLASS_TEXT
            setText(value);setTextColor(ink);minHeight=dp(48);textSize=16f
            background=bg(color[2],10);setPadding(dp(12),dp(6),dp(12),dp(6))
            contentDescription=label
        }
        parent.addView(v,-1,-2);return v
    }
    fun box(block:()->Unit)=panel(surface,15,block)
    fun panel(fill:Int=questFill,inset:Int=15,block:()->Unit){
        val old=parent
        val v=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;background=bg(fill,16)
            val pad=dp(inset);setPadding(pad,pad,pad,pad)}
        old.addView(v,LinearLayout.LayoutParams(-1,-2).apply{setMargins(0,dp(6),0,dp(6))})
        inside(v,block)
    }
    fun inside(v:LinearLayout,block:()->Unit){
        val old=parent
        parent=v
        try{block()}finally{parent=old}
    }
    fun meter(n:Int,max:Int,label:String){
        text("$n / $max $label",15,accent,true)
        parent.addView(ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{
            this.max=max.coerceAtLeast(1);progress=n;progressTintList=android.content.res.ColorStateList.valueOf(accent)
        },-1,dp(10))
    }
    fun picture(asset:String){
        val v=ImageView(this)
        assets.open(asset).use{v.setImageBitmap(BitmapFactory.decodeStream(it))}
        v.adjustViewBounds=true;v.maxHeight=dp(230);parent.addView(v,-1,-2)
    }
    fun image(id:Int){
        val v=ImageView(this);v.setImageResource(id);v.setBackgroundColor(Color.rgb(16,36,44))
        parent.addView(v,-1,dp(275))
    }
    fun clickCard(v:View,action:()->Unit){
        val token=revision
        v.isFocusable=true
        v.setOnClickListener{if(token==revision)runAction(action)}
    }
    fun attach(v:View,height:Int){parent.addView(v,-1,height)}
    fun go(compact:Boolean=false,page:Page){
        stack.lastOrNull()?.y=scroll.scrollY
        stack.add(Route(compact,page))
        render()
    }
    fun revealGroup(row:View){
        val view=scroll
        view.post{
            if(view!==scroll || !row.isAttachedToWindow)return@post
            val rect=android.graphics.Rect()
            row.getDrawingRect(rect)
            view.offsetDescendantRectToMyCoords(row,rect)
            if(rect.top<view.scrollY || rect.bottom+dp(120)>view.scrollY+view.height)
                view.smoothScrollTo(0,(rect.top-dp(10)).coerceAtLeast(0))
        }
    }
    private fun leaveTrainer(){
        if(day.deferTimer(System.currentTimeMillis()))store.save()
    }
    fun root(i:Int){
        if(stack.any{it.trainer})leaveTrainer()
        tab=i;stack.clear();render()
    }
    fun back(){
        if(stack.isNotEmpty()){
            if(stack.last().trainer)leaveTrainer()
            stack.removeAt(stack.lastIndex)
            render()
        }else if(tab!=0)root(0) else finish()
    }
    override fun onBackPressed(){back()}
    fun changed(){store.save();render(true)}
    fun render(keep:Boolean=false){
        val route=stack.lastOrNull()
        val simple=route?.compact==true
        val y=if(keep && ::scroll.isInitialized)scroll.scrollY else if(simple)route!!.y else 0
        map.visible=false
        revision++;updateDashboard=null;healthSteps=null;usage=null;counter=null;tick=null
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        color=palettes[p.n("theme").coerceIn(0,palettes.lastIndex)].split(" ").map{Color.parseColor("#$it")}
        val wrap=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(color[2])}
        val dashboard=tab==0 && stack.isEmpty() && p.s("name").isNotBlank()
        val compact=dashboard && resources.configuration.screenHeightDp<=680
        parent=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(if(compact)8 else 16),dp(16),dp(if(compact)8 else 28))}
        scroll=ScrollView(this).apply{addView(this@MainActivity.parent,-1,-2)}
        wrap.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        window.statusBarColor=color[2];window.navigationBarColor=color[0]
        window.decorView.systemUiVisibility=if(isDarkTheme)0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        if(!simple && route!=null)text("L I F E   R P G     /     "+store.date+"   МСК",12,accent,true)
        if(p.s("name").isBlank()){
            title("Начало пути")
            box{
                val name=input("Как тебя называть?",num=false)
                hint("Прогресс хранится на этом устройстве.")
                button("Открыть задания на сегодня",true){p.put("name",name.label(32));changed()}
            }
        }else{
            if(route!=null && !simple) button("‹ Назад"){back()}
            (route?.content?:pages[tab]).invoke(this)
            wrap.addView(View(this).apply{setBackgroundColor(mix(surface,muted,.14f))},-1,1)
            val nav=row().apply{setBackgroundColor(surface)}
            tabs.forEachIndexed{i,t->
                val active=i==tab
                val tint=if(active)accent else muted
                val cell=LinearLayout(this).apply{
                    gravity=Gravity.CENTER
                    orientation=LinearLayout.VERTICAL
                    isSelected=active
                    contentDescription=t
                }
                val icon=symbol("nav_$i",tint)
                icon.scaleType=ImageView.ScaleType.FIT_CENTER
                icon.setPadding(0,dp(4),0,dp(4))
                if(active)icon.background=bg(mix(surface,accent,.14f),17)
                cell.put(icon,dp(52),dp(32))
                val label=words(t,if(resources.configuration.screenWidthDp<360)11 else 12,tint,active)
                label.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
                label.maxLines=1
                label.setAutoSizeTextTypeUniformWithConfiguration(9,if(resources.configuration.screenWidthDp<360)11 else 12,1,android.util.TypedValue.COMPLEX_UNIT_SP)
                label.gravity=Gravity.CENTER
                cell.put(label,-1,dp(19),top=dp(1))
                touch(cell,surface,16){root(i)}
                nav.put(cell,h=dp(66),stretch=true)
            }
            wrap.addView(nav,-1,-2)
        }
        setContentView(wrap)
        map.sync()
        markCoach()
        if(y>0)scroll.post{scroll.scrollTo(0,y)}
    }
    private fun newDay(){coach.mark(false);screenReading=ScreenReading(Access.CHECKING);store.rollover();root(0);refreshUsage()}
    private val pulse=object:Runnable{
        override fun run(){
            if(today()!=store.date)newDay() else tick?.invoke()
            markCoach();map.pulse();showAward()
            handler.postDelayed(this,350)
        }
    }
    val refresh=Runnable{refreshUsage()}
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        store=Store(this)
        render()
    }
    override fun onResume(){
        super.onResume()
        foreground=true;markCoach()
        map.resumed=true
        if(map.visible)render(true)
        handler.post(pulse);refreshUsage()
        if(p.b("connected"))syncHealth()
    }
    override fun onPause(){map.resumed=false;map.sync();foreground=false;markCoach();usageRequest++;handler.removeCallbacks(pulse);handler.removeCallbacks(refresh);super.onPause()}
    override fun onDestroy(){readId++;handler.removeCallbacksAndMessages(null);store.close();super.onDestroy()}
    fun pick(callback:(ByteArray)->Unit){
        request=callback
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),44)
    }
    override fun onActivityResult(code:Int,result:Int,intent:Intent?){
        super.onActivityResult(code,result,intent)
        val callback=request?:return
        request=null
        if(result==RESULT_OK && code==44)runAction{
            val uri=requireNotNull(intent?.data)
            require(uri.scheme=="content")
            callback(contentResolver.openInputStream(uri)!!.use{it.bounded(524288)})
        }
    }
    override fun onRequestPermissionsResult(code:Int,permissions:Array<out String>,results:IntArray){
        super.onRequestPermissionsResult(code,permissions,results)
        if(code==MAP_REQUEST && map.visible)render(true)
        if(code==49){
            p.put("connected",results.any{it==0});changed();syncHealth()
        }
        refreshUsage()
    }
}
fun EditText.label(limit:Int=90)=text.toString().trim().also{require(it.length in 1..limit){"Введи от 1 до $limit символов"}}
fun EditText.num(max:Int=999999,min:Int=0)=text.toString().toIntOrNull()?.takeIf{it in min..max}?:throw IllegalArgumentException("Введи число от $min до $max")
