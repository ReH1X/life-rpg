package dev.liferpg.pilot

import android.animation.ValueAnimator
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.view.animation.DecelerateInterpolator

private const val OLD_HINT="Раздели работу на занятия. Записывай только минуты текущего занятия."

fun availableQuest(q:Obj,state:Obj)=!state.b("done:"+q.s("id")) &&
    q.arr("after").ids().all{state.b("done:$it")}

fun instruction(q:Obj):String{
    val a=q.s("action").trim()
    return if(a==OLD_HINT || a.isBlank())q.s("title") else a
}

fun questExplanation(k:String,q:Obj,examples:Obj):String{
    val notes=q.s("details").trim()
    return notes.ifEmpty{q.optJSONObject("chess")?.s("why").orEmpty()}
        .ifEmpty{examples.optJSONObject(k)?.s(q.s("title")).orEmpty()}
}

private val MainActivity.green get()=Color.parseColor(if(p.n("theme") in 1..3)"#7CE2B5" else "#176448")
private val MainActivity.questFill get()=mix(surface,green,if(p.n("theme") in 1..3).145f else .115f)
private fun MainActivity.row()=LinearLayout(this).also{it.gravity=Gravity.CENTER_VERTICAL}
private fun LinearLayout.put(v:View,w:Int=-2,h:Int=-2,stretch:Boolean=false,left:Int=0,top:Int=0){
    addView(v,LinearLayout.LayoutParams(if(stretch)0 else w,h,if(stretch)1f else 0f).apply{
        setMargins(left,top,0,0)
    })
}
private fun MainActivity.words(value:String,size:Int=16,tint:Int=ink,strong:Boolean=false)=TextView(this).also{
    it.text=value
    it.textSize=size.toFloat()
    it.setTextColor(tint)
    it.includeFontPadding=false
    if(strong)it.typeface=Typeface.DEFAULT_BOLD
}
private fun MainActivity.arrow(angle:Float=0f)=ImageView(this).also{
    it.setImageResource(resources.getIdentifier("activity_next","drawable",packageName))
    it.setColorFilter(muted)
    it.rotation=angle
    it.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
}
private fun MainActivity.touch(view:View,fill:Int,radius:Int=14,action:()->Unit){
    view.background=RippleDrawable(ColorStateList.valueOf((green and 0xffffff) or 0x24000000),
        bg(fill,radius),bg(Color.WHITE,radius))
    clickCard(view,action)
}
private fun MainActivity.pill(value:String,marked:Boolean=false)=words(value,13,if(marked)green else muted,true).also{
    it.background=bg(if(marked)questFill else mix(surface,muted,.09f),10)
    it.setPadding(dp(9),dp(5),dp(9),dp(5))
}

fun MainActivity.questBar(name:String,help:(()->Unit)?=null){
    val bar=row()
    val prev=arrow(180f)
    prev.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_YES
    prev.contentDescription="Назад"
    prev.setPadding(dp(10),dp(12),dp(14),dp(12))
    touch(prev,Color.TRANSPARENT,24){back()}
    bar.put(prev,dp(48),dp(48))
    bar.put(words(name,21,ink,true),stretch=true)
    if(help!=null){
        val ask=words("?",18,accent,true).apply{
            gravity=Gravity.CENTER
            contentDescription="Справка"
        }
        touch(ask,surface,24,help)
        bar.put(ask,dp(48),dp(48),left=dp(6))
    }
    bar.setPadding(0,0,0,dp(10))
    attach(bar,-2)
}
fun MainActivity.questText(name:String,value:String){
    questBar(name)
    box{text(value)}
}

private fun MainActivity.libraryRow(name:String,note:String,action:()->Unit){
    val host=LinearLayout(this)
    val tile=row()
    tile.minimumHeight=dp(58)
    tile.setPadding(dp(14),dp(11),dp(12),dp(11))
    tile.put(words(name,16,ink,true),stretch=true)
    if(note.isNotBlank())tile.put(pill(note),left=dp(8))
    tile.put(arrow(),dp(16),dp(16),left=dp(6))
    touch(tile,surface,action=action)
    host.put(tile,-1,top=dp(8))
    attach(host,-2)
}

fun MainActivity.skills(){
    title("Навыки")
    for((k,pack) in store.packs){
        val qs=pack.quests()
        val done=qs.count{store.state(k).b("done:"+it.s("id"))}
        libraryRow(pack.s("title"),"$done / ${qs.size}"){openCourse(k)}
    }
    button("Импортировать .lrskill"){pick{previewSkill(skill(it))}}
    head("Каталог")
    if(CHESS !in store.packs)libraryRow("Шахматы",""){
        previewSkill(skill(assets.open("chess.lrskill").use{it.readBytes()}))
    }
    if(BOOK !in store.packs)libraryRow("Книжное ремесло",""){
        previewSkill(skill(assets.open("bookcraft.lrskill").use{it.readBytes()}))
    }
    for(pack in Arr(raw("catalog.json")).rows())if(pack.s("id") !in store.packs)
        libraryRow(pack.s("title"),""){previewSkill(pack)}
}

private class Group(val key:String,val row:View,val chevron:View,val list:LinearLayout,val quests:List<Obj>)

// Every entry point (Today, library, preview and imported packs) uses the same accordion.
fun MainActivity.openCourse(k:String,preview:Obj?=null){
    var expanded:String?=null
    go(true){
        val pack=preview?:store.packs.getValue(k)
        val state=if(preview==null)store.state(k) else null
        questBar(pack.s("title")){go(true){courseInfo(pack,state)}}
        if(preview!=null){
            val update=k in store.packs
            val full=store.pins.size>=SKILLS_PER_DAY
            if(!update && full)hint("На сегодня выбрано 2 из 2")
            button(when{update->"Обновить курс";full->"Сохранить в библиотеку";else->"Добавить навык"},true){
                store.install(pack)
                if(!update && !full){store.select(k);root(0)}
                else{root(2);openCourse(k)}
            }
        }else if(k !in store.pins && store.pins.size<SKILLS_PER_DAY && store.next(k)!=null){
            button("Добавить на сегодня"){store.select(k);root(0)}
        }
        val host=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        attach(host,-2)
        val groups=mutableListOf<Group>()
        var changing=false
        fun fill(g:Group){
            if(g.list.childCount!=0)return
            for(q in g.quests){
                val item=row()
                item.minimumHeight=dp(52)
                item.setPadding(dp(13),dp(11),dp(12),dp(11))
                val complete=state?.b("done:"+q.s("id"))==true
                val ready=state!=null && availableQuest(q,state)
                val badge=words(when{complete->"✓";ready->"▶";else->"•"},if(ready)12 else 18,green,true)
                badge.gravity=Gravity.CENTER
                badge.contentDescription=when{complete->"Выполнено";ready->"Доступно";else->"Просмотр"}
                item.put(badge,dp(20),dp(24))
                item.put(words(q.s("title"),15,ink,ready),stretch=true,left=dp(9))
                item.put(arrow(),dp(16),dp(16),left=dp(6))
                touch(item,questFill,12){go(true){questPage(pack,q,state)}}
                g.list.put(item,-1,left=dp(16),top=dp(6))
            }
        }
        fun toggle(g:Group){
            if(changing)return
            val old=groups.firstOrNull{it.key==expanded}
            old?.let{it.list.visibility=View.GONE;it.chevron.rotation=90f}
            if(g===old){expanded=null;return}
            expanded=g.key
            fill(g)
            g.list.visibility=View.VISIBLE
            g.chevron.rotation=270f
            val width=host.width
            if(width<=0 || !ValueAnimator.areAnimatorsEnabled()){
                revealGroup(g.row)
                return
            }
            g.list.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED))
            val height=g.list.measuredHeight
            changing=true
            ValueAnimator.ofInt(0,height).apply{
                duration=190
                interpolator=DecelerateInterpolator()
                addUpdateListener{
                    g.list.layoutParams=g.list.layoutParams.apply{this.height=it.animatedValue as Int}
                }
                addListener(object:android.animation.AnimatorListenerAdapter(){
                    override fun onAnimationEnd(animation:android.animation.Animator){
                        g.list.layoutParams=g.list.layoutParams.apply{this.height=-2}
                        changing=false
                        revealGroup(g.row)
                    }
                })
                start()
            }
        }
        pack.modules().entries.forEachIndexed{i,(key,qs)->
            val node=pack.obj("nodes").obj(key)
            val done=qs.count{state?.b("done:"+it.s("id"))==true}
            val open=key==expanded
            val tile=row()
            tile.minimumHeight=dp(64)
            tile.setPadding(dp(12),dp(12),dp(12),dp(12))
            val number=words((i+1).toString().padStart(2,'0'),13,accent,true)
            number.gravity=Gravity.CENTER
            number.background=bg(mix(surface,accent,.10f),10)
            tile.put(number,dp(34),dp(34))
            tile.put(words(node.s("title"),16,ink,true),stretch=true,left=dp(11))
            tile.put(words(if(state==null)"${qs.size}" else "$done/${qs.size}",13,muted),left=dp(7))
            val arrow=arrow(if(open)270f else 90f)
            tile.put(arrow,dp(19),dp(19),left=dp(7))
            val list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
            val g=Group(key,tile,arrow,list,qs)
            groups.add(g)
            touch(tile,surface){toggle(g)}
            host.put(tile,-1,top=dp(9))
            host.put(list,-1)
            if(open)fill(g) else list.visibility=View.GONE
        }
    }
}

private fun MainActivity.courseInfo(pack:Obj,s:Obj?){
    val k=pack.s("id")
    val qs=pack.quests()
    questBar("О курсе")
    box{
        head(pack.s("title"))
        hint("План · "+briefTime(qs.planned()))
        if(s!=null){
            hint("Записано · "+briefTime(qs.actual(s)))
            meter(s.n("day:"+store.date),if(k in store.pins)60 else pack.n("goal"),"мин сегодня")
        }
        if(s!=null && k in store.pins && !store.started(k))button("Убрать из плана на сегодня"){
            store.removeSelection(k);store.save();root(0)
        }
        if(s!=null && store.next(k)!=null)button(if(s.b("active"))"Приостановить навык" else "Начать курс"){
            if(s.b("active") && k in store.pins && !store.started(k))store.removeSelection(k)
            s.put("active",!s.b("active"));store.save();back()
        }
        if(s!=null && k !in store.pins && store.pins.size>=SKILLS_PER_DAY)hint("На сегодня выбрано 2 из 2")
    }
    box{
        hint("▶  Можно выполнить      ✓  Готово      •  Просмотр")
        text(pack.s("description"))
        hint(pack.s("author")+" · "+pack.s("version"))
        if(pack.arr("materials").length()>0)button("Материалы"){go(true){
            questBar("Материалы")
            pack.arr("materials").ids().forEach{item->box{text(item)}}
        }}
    }
}

private fun MainActivity.questPage(pack:Obj,q:Obj,s:Obj?){
    val k=pack.s("id")
    val id=q.s("id")
    val node=pack.obj("nodes").obj(q.s("node"))
    val action=instruction(q)
    val theory=q.s("theory").ifBlank{if(q.s("action")==OLD_HINT)"" else node.s("lesson")}.trim()
    val missing=q.arr("after").ids().filter{s?.b("done:$it")!=true}
    questBar(if(action==q.s("title"))node.s("title") else q.s("title")){
        go(true){
            questBar("О квесте")
            box{
                head(q.s("title"))
                hint(node.s("title"))
                hint("План · "+briefTime(q.n("minutes")))
                if(s!=null)hint("Записано · "+briefTime(s.n("time:$id")))
                val qs=pack.modules().getValue(q.s("node"))
                hint("План раздела · "+briefTime(qs.planned()))
                if(s!=null)hint("В разделе · "+briefTime(qs.actual(s)))
                node.arr("requires").ids().forEach{hint("Сначала · "+pack.obj("nodes").obj(it).s("title"))}
                if(k==BOOK && q.n("day")>0)hint("Занятие "+q.n("day"))
            }
        }
    }
    val card=LinearLayout(this).apply{
        orientation=LinearLayout.VERTICAL
        background=bg(questFill,16)
        setPadding(dp(16),dp(17),dp(16),dp(5))
    }
    val summary=words(action,18,ink,true)
    summary.maxLines=5
    summary.ellipsize=android.text.TextUtils.TruncateAt.END
    summary.setLineSpacing(dp(2).toFloat(),1f)
    card.put(summary,-1)
    val links=row()
    fun link(name:String,click:()->Unit){
        val v=words(name,15,green,true)
        v.gravity=Gravity.CENTER_VERTICAL
        v.minHeight=dp(48)
        touch(v,Color.TRANSPARENT,10,click)
        links.put(v,stretch=true)
    }
    if(theory.isNotBlank())link("Теория"){go(true){questText("Теория",theory)}}
    link("Подробнее"){go(true){
        questBar("Подробнее")
        box{
            head(q.s("title"))
            if(action!=q.s("title"))text(action)
            if(k==BOOK){
                val pic=listOf(0,0,1,2,3,2,4,5,6,6,-1,2,3,8,7,7,-1,-1,7,2,7,8,7,3,4,8,5,6,6,8).getOrNull(q.n("day")-1)
                if(pic!=null && pic>=0)picture("book$pic.webp")
            }
            val explain=questExplanation(k,q,store.explanations)
            if(explain.isNotBlank())text(explain)
            q.optJSONObject("chess")?.s("line")?.takeIf{it.isNotBlank()}?.let{hint(it)}
        }
        box{head("Готово, когда");text(q.s("doneWhen"))}
    }}
    card.put(links,-1,top=dp(8))
    attach(card,-2)
    attach(View(this),dp(10))
    if(k==CHESS && q.has("chess"))button("Открыть доску",true){openBoard(q)}
    when{
        s==null -> return
        s.b("done:$id")->head("✓ Выполнено")
        missing.isNotEmpty()->{
            hint("Сначала выполни")
            missing.forEach{key->
                val before=pack.obj("quests").obj(key)
                button(before.s("title")){go(true){questPage(pack,before,s)}}
            }
        }
        !s.b("active")->button("Начать курс",true){s.put("active",true);changed()}
        else->{
            fun log(finish:Boolean){
                go(true){
                    questBar(if(finish)"Завершить квест" else "Записать время")
                    box{
                        head(q.s("title"))
                        val n=input(if(finish)"Минуты занятия · необязательно" else "Минуты занятия")
                        button("Сохранить",true){
                            require(s.b("active") && availableQuest(q,s)){"Обнови список квестов"}
                            val date="day:"+store.date
                            val add=if(finish && n.text.isBlank())0 else n.num(1440-s.n(date),if(finish)0 else 1)
                            for(field in listOf(date,"time:$id"))s.put(field,s.n(field)+add)
                            if(finish)s.put("done:$id",true)
                            store.save()
                            back()
                            if(finish)back() else msg("Сохранено · "+briefTime(add))
                        }
                    }
                }
            }
            button("Записать время",k!=CHESS){log(false)}
            button("Завершить квест"){log(true)}
        }
    }
}
