package dev.liferpg.pilot

import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.RippleDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

fun briefTime(minutes:Int)=when{
    minutes<60 -> "$minutes мин"
    minutes%60==0 -> "${minutes/60} ч"
    else -> duration(minutes)
}
private fun grouped(value:Int)=value.toString().reversed().chunked(3).joinToString(" ").reversed()
internal fun mix(base:Int,tint:Int,ratio:Float):Int{
    fun blend(a:Int,b:Int)=(a+(b-a)*ratio).toInt()
    return Color.rgb(blend(Color.red(base),Color.red(tint)),blend(Color.green(base),Color.green(tint)),
        blend(Color.blue(base),Color.blue(tint)))
}

internal class Track(a:MainActivity,val tint:Int,val rail:Int):View(a){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private var fraction=0f
    fun show(n:Int,total:Int){
        fraction=(n.toFloat()/total.coerceAtLeast(1)).coerceIn(0f,1f)
        invalidate()
    }
    override fun onDraw(canvas:Canvas){
        val h=height.toFloat()
        paint.color=rail
        canvas.drawRoundRect(0f,0f,width.toFloat(),h,h/2,h/2,paint)
        paint.color=tint
        if(fraction>0f)canvas.drawRoundRect(0f,0f,width*fraction,h,h/2,h/2,paint)
    }
}

fun MainActivity.todayPage(){
    val dark=isDarkTheme
    val gold=Color.parseColor(if(dark)"#F1C677" else "#96601C")
    val narrow=resources.configuration.screenWidthDp<355 || resources.configuration.fontScale>1.18f
    val compact=resources.configuration.screenHeightDp<=680
    fun line(vertical:Boolean=false)=LinearLayout(this).also{
        it.orientation=if(vertical)LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        it.gravity=Gravity.CENTER_VERTICAL
    }
    fun LinearLayout.place(v:View,w:Int=-2,h:Int=-2,grow:Boolean=false,left:Int=0,top:Int=0){
        addView(v,LinearLayout.LayoutParams(if(grow)0 else w,h,if(grow)1f else 0f).apply{
            setMargins(dp(left),dp(top),0,0)
        })
    }
    fun label(value:String,sp:Int,c:Int=ink,bold:Boolean=false)=TextView(this).also{
        it.text=value;it.setTextColor(c);it.textSize=sp.toFloat()
        it.includeFontPadding=false
        if(bold)it.typeface=Typeface.DEFAULT_BOLD
    }
    fun icon(key:String,c:Int=accent,pad:Int=0)=ImageView(this).also{
        it.setImageResource(resources.getIdentifier("activity_"+key,"drawable",packageName))
        it.setColorFilter(c);it.setPadding(dp(pad),dp(pad),dp(pad),dp(pad))
        it.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    val screen=line(true)
    attach(screen,-2)
    fun card(vertical:Boolean=false,hero:Boolean=false,add:Boolean=false,action:()->Unit):LinearLayout{
        val tile=line(vertical)
        val fill=if(hero)mix(surface,accent,if(dark).12f else .095f) else surface
        val base=bg(if(add)Color.TRANSPARENT else fill,if(hero)16 else 14)
        if(hero)base.setStroke(dp(1),mix(surface,accent,.22f))
        if(add)base.setStroke(dp(1),mix(surface,accent,.38f),dp(5).toFloat(),dp(4).toFloat())
        tile.background=RippleDrawable(ColorStateList.valueOf((accent and 0xffffff) or 0x21000000),base,bg(Color.WHITE))
        val x=dp(if(hero)16 else 14)
        val y=dp(when{hero->if(compact)12 else 15;compact->9;else->13})
        tile.setPadding(x,y,x,y)
        tile.minimumHeight=dp(if(add)52 else if(compact)66 else 78)
        clickCard(tile,action)
        screen.place(tile,-1,top=if(compact)7 else if(hero)8 else 10)
        return tile
    }

    val header=line()
    header.place(label("Сегодня",25,ink,true),grow=true)
    val date=LocalDate.parse(store.date).format(DateTimeFormatter.ofPattern("d MMMM",Locale("ru")))
    val gems=line()
    gems.contentDescription="Карта кристаллов · ${p.crystals}"
    gems.setPadding(dp(7),dp(5),dp(7),dp(5))
    gems.place(icon("gem",accent),dp(18),dp(18))
    gems.place(label(p.crystals.toString(),13,accent,true),left=4)
    touch(gems,questFill,16){go(true){map.show()}}
    if(!narrow)header.place(label(date,13,muted))
    header.place(gems,h=dp(40),left=7)
    val settings=icon("goals",accent,13)
    settings.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_YES
    settings.contentDescription="Дневные цели"
    settings.background=RippleDrawable(ColorStateList.valueOf(0x22000000),null,bg(Color.WHITE,24))
    clickCard(settings){go{dailyGoals()}}
    header.place(settings,dp(48),dp(48),left=4)
    screen.place(header,-1)

    val hero=card(vertical=true,hero=true){go(true){focus()}}
    val heading=line()
    heading.place(icon("time"),dp(21),dp(21))
    heading.place(label("Экранное время",16,ink,true),grow=true,left=7)
    val extra=label("",13,accent,true)
    extra.setPadding(dp(8),dp(3),dp(8),dp(3))
    extra.background=bg(mix(surface,accent,.18f),10)
    heading.place(extra)
    heading.place(icon("next"),dp(17),dp(17),left=6)
    hero.place(heading,-1)
    val metric=line()
    val balance=label("",30,accent,true)
    val caption=label("",14,muted)
    metric.place(balance)
    metric.place(caption,grow=true,left=8)
    hero.place(metric,-1,top=11)
    val spent=Track(this,accent,mix(surface,accent,.22f))
    hero.place(spent,-1,dp(6),top=11)
    val footer=line()
    val consumed=label("",13,muted)
    val limit=label("",13,muted)
    footer.place(consumed,grow=true)
    footer.place(limit,left=6)
    hero.place(footer,-1,top=8)

    fun task(name:String,key:String,goal:Int,count:Int,skillId:String?=null,action:()->Unit):(Int)->Unit{
        val skill=skillId!=null
        val tint=if(skill)gold else accent
        val tile=card(action=action)
        if(skillId!=null)tile.setOnLongClickListener{
            runAction{confirmUnpin(skillId,name)}
            true
        }
        val symbol=if(skill)craft(name,tint) else icon(key,tint,10)
        symbol.background=bg(mix(surface,tint,.115f),if(skill)12 else 24)
        tile.place(symbol,dp(44),dp(44))
        val body=line(true)
        val title=label(name,16,ink,true)
        title.maxLines=2;title.ellipsize=TextUtils.TruncateAt.END
        body.place(title,-1)
        val stats=line()
        val numbers=label("",13,muted)
        val track=Track(this,tint,mix(surface,tint,.16f))
        stats.place(numbers)
        stats.place(track,h=dp(5),grow=true,left=12)
        body.place(stats,-1,top=7)
        tile.place(body,grow=true,left=12)
        tile.place(icon("next",muted),dp(16),dp(16),left=10)
        val refresh:(Int)->Unit={n->
            val unit=if(key=="walk")"" else " мин"
            numbers.text=(if(n>=goal)"✓ " else "")+grouped(n)+" / "+grouped(goal)+unit
            numbers.setTextColor(if(n>=goal)tint else muted)
            track.show(n,goal)
        }
        refresh(count)
        return refresh
    }
    val walk=task("Ходьба","walk",store.goals.getInt(1),day.stepTotal()){go(true){questBar("Ходьба");walkingPage()}}
    task("Чтение","book",store.goals.getInt(0),store.read){go{readingPage()}}
    val chosen=store.pins
    for(k in chosen){
        task(store.packs.getValue(k).s("title"),"gem",60,store.state(k).n("day:"+store.date),k){openCourse(k)}
    }
    if(chosen.size<SKILLS_PER_DAY){
        val add=card(add=true){go{chooseSkill()}}
        add.place(icon("add"),dp(22),dp(22),left=10)
        add.place(label("Добавить навык",15,accent,true),grow=true,left=24)
        add.place(label("${chosen.size} / $SKILLS_PER_DAY",13,muted))
    }

    updateDashboard={
        walk(day.stepTotal())
        val bonus=store.rewards().size
        val total=store.base+bonus*60
        val used=screenReading.used?:manualMinutes()
        extra.visibility=if(bonus==0)View.GONE else View.VISIBLE
        extra.text="+$bonus ч"
        balance.textSize=if(used==null)20f else if(narrow)26f else 30f
        balance.text=if(used==null)when(screenReading.status){
            Access.CHECKING->"…"
            Access.DENIED->"Настроить доступ"
            Access.UNSUPPORTED->"Ввести время"
            else->"Нет данных"
        }else briefTime(kotlin.math.abs(total-used))
        val over=used!=null && used>total
        if(over)balance.text="+ "+briefTime(used!!-total)
        balance.setTextColor(if(over)overColor else accent)
        caption.setTextColor(if(over)overColor else muted)
        caption.text=when{
            used==null->""
            used>total->"сверх лимита"
            used==total->"лимит исчерпан"
            else->"осталось"
        }
        consumed.text=if(used==null)"Лимит и бонусы" else
            (if(screenReading.used==null)"Вручную " else "На экране ")+briefTime(used)
        limit.text="Лимит "+briefTime(total)
        spent.show(used?:0,total)
    }
    updateDashboard?.invoke()
}

private fun MainActivity.confirmUnpin(id:String,name:String){
    val date=store.date
    val dialog=android.app.Dialog(this)
    dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
    val content=LinearLayout(this).apply{
        orientation=LinearLayout.VERTICAL
        background=bg(surface,20)
        setPadding(dp(18),dp(16),dp(18),dp(16))
    }
    inside(content){
        head("Убрать «$name» с главной?")
        hint("Навык останется в «Навыках». Прогресс и полученные бонусы сохранятся.")
        space(10)
        actions("Отмена" to {dialog.dismiss()},"Убрать" to {
            dialog.dismiss()
            if(store.date==date && id in store.pins){
                store.removeSelection(id)
                changed()
            }
        })
    }
    dialog.setContentView(content)
    dialog.window?.apply{
        setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
        setLayout(minOf(dp(420),resources.displayMetrics.widthPixels-dp(32)),-2)
    }
    dialog.show()
}
