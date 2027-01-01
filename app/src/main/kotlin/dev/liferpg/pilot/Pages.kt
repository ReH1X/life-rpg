package dev.liferpg.pilot

import java.time.LocalDate
import kotlin.math.*

fun MainActivity.readingPage(){
    title("Чтение")
    box{
        meter(store.read,store.goals.getInt(0),"мин")
        val books=day.obj("books")
        fun edit(key:String?){
            go{
                title(key?:"Добавить книгу")
                box{
                    val name=if(key==null)input("Название",num=false)else null
                    val n=input(if(key==null)"Минуты" else "Минуты · 0 для удаления",key?.let{books.n(it).toString()}?:"")
                    button("Записать минуты",true){
                        val id=key?:name!!.label()
                        require(key!=null || books.keysList().none{it.equals(id,true)}){"Эта книга уже записана"}
                        val value=n.num(1440,if(key==null)1 else 0)
                        require(store.read-books.n(id)+value<=1440){"За сутки доступно 1440 минут"}
                        if(value==0)books.remove(id) else books.put(id,value)
                        store.save();back()
                    }
                }
            }
        }
        books.keysList().forEach{k->button("$k · ${books.n(k)} мин"){edit(k)}}
        button("Добавить книгу"){edit(null)}
    }
}
fun MainActivity.walkingPage(){
    title("Ходьба")
    box{
        healthSteps=head("Шаги · ${day.n("steps")} / ${store.goals.getInt(1)}")
        if(day.s("source")=="estimate")hint("Оценка по тренировке")
        if(!hasSteps()){
            val n=input("Итог с шагомера",day.n("steps").toString())
            button("Сохранить шаги"){require(!hasSteps());day.put("steps",n.num()).put("source","manual");store.save();back()}
        }
        button("Health Connect  ›"){go(true){health()}}
    }
}

fun MainActivity.dailyGoals(){
    title("Дневные цели")
    box{
        val steps=input("Шаги",store.goals.getString(1))
        val read=input("Чтение, мин",store.goals.getString(0))
        button("Сохранить",true){day.put("goals",Arr().put(read.num(1440,1)).put(steps.num(min=1)));store.save();back()}
    }
}

fun MainActivity.profile(){
    var xp=0;var gold=0;var mins=0;var steps=0;var workouts=0;var strength=0
    var read=0;var walk=0;var both=0;var streak=0;var best=0
    var previous=LocalDate.MIN
    val days=p.obj("days")
    for(k in days.keysList().sorted().filter{it<=store.date}){
        val d=days.obj(k)
        val n=d.obj("books").let{o->o.keysList().sumOf{o.n(it)}}
        val w=d.n("steps")
        mins+=n;steps+=w;xp+=n+w/250;gold+=n*2+w/125
        val r=n>=d.arr("goals").getInt(0)
        val m=w>=d.arr("goals").getInt(1)
        if(r)read++
        if(m)walk++
        if(r&&m)both++
        if(d.b("workout"))workouts++
        if(d.b("strength"))strength++
        if(d.b("complete")){
            val date=LocalDate.parse(k)
            streak=if(date==previous.plusDays(1))streak+1 else 1
            best=max(best,streak);previous=date
        }
    }
    if(previous.plusDays(1)<LocalDate.parse(store.date))streak=0
    val counts=store.packs.mapValues{(k,v)->v.obj("quests").keysList().count{store.state(k).b("done:$it")}}
    val books=counts[BOOK]?:0
    val quests=counts.values.sum()
    val values=listOf(strength*2,walk+workouts,counts[CHESS]?:0,read,read+quests,books*2,books+strength,both+workouts+quests)
    xp+=workouts*30;gold+=workouts*50
    var level=1
    fun cost(n:Int)=(if(n<=20)7500*8.0.pow((n-10)/10.0) else if(n<=100)60000*2.0.pow((n-20)/10.0) else 15360000*2.0.pow(n-100)).roundToInt()
    while(level<110 && xp>=cost(level+1)){xp-=cost(++level)}
    topBar(p.s("name")){
        go(true){
            questBar("О профиле")
            box{
                head("Серия")
                text("Выполни цели чтения и ходьбы, тренировку по плану и по часу каждого выбранного навыка.")
            }
            box{
                head("Награды")
                hint("Минута чтения · 1 XP и 2 золота")
                hint("250 шагов · 1 XP, 125 шагов · 1 золото")
                hint("Тренировка · 30 XP и 50 золота")
            }
            hint("LIFE RPG Native · "+packageManager.getPackageInfo(packageName,0).versionName)
        }
    }
    panel{
        pair("Уровень $level",if(level<110)"$xp / ${cost(level+1)} XP" else "Максимум",true)
        space(11)
        barLine(xp,if(level<110)cost(level+1) else xp.coerceAtLeast(1))
        space(18)
        val strip=row()
        listOf(Triple("ui_coin","Золото",gold),Triple("ui_fire","Серия",streak),Triple("ui_trophy","Рекорд",best)).forEach{(icon,label,n)->
            val column=android.widget.LinearLayout(this).apply{
                orientation=android.widget.LinearLayout.VERTICAL
                gravity=android.view.Gravity.CENTER_HORIZONTAL
            }
            val number=row()
            number.put(symbol(icon),dp(19),dp(19))
            number.put(words(n.toString(),17,ink,true),left=dp(4))
            column.put(number)
            column.put(words(label,13,muted),top=dp(4))
            strip.put(column,stretch=true)
        }
        attach(strip,-2)
    }
    menuRow("Характеристики","ui_chart"){
        go(true){
            questBar("Характеристики")
            radar(values)
            val tips=listOf("Силовая тренировка +2","Цель шагов и тренировка +1 каждая","Шахматный квест +1","Цель чтения +1","Цель чтения и квест +1 каждый","Книжный квест +2","Книжный квест и силовая тренировка +1 каждый","Обе цели дня, тренировка и квест +1 каждый")
            val list=Sections(this)
            listOf("Сила","Выносливость","Логика","Память","Внимание","Творчество","Ловкость","Дисциплина").forEachIndexed{i,name->
                val n=values[i].coerceAtMost(100)
                list.add(name,badge="$n / 100"){panel{barLine(n,100);space(6);text(tips[i],15)}}
            }
        }
    }
    menuRow("Достижения","ui_trophy"){
        go(true){
            questBar("Достижения")
            val list=Sections(this)
            fun badge(name:String,n:Int,vararg goals:Int){
                val next=goals.firstOrNull{it>n}?:goals.last()
                list.add(name,badge=if(n>=next)"✓" else "$n / $next"){
                    panel{
                        barLine(n,next)
                        space(6)
                        text(goals.joinToString("   "){if(n>=it)"✓ $it" else "○ $it"},15)
                    }
                }
            }
            badge("Первая сотня · минуты",mins,100);badge("Дальний путь · шаги",steps,100000)
            badge("Первый финиш",workouts,1);badge("В ритме",workouts,10)
            badge("Без пропусков",best,30,90,180,365,1000,2000,3650)
        }
    }
    menuRow("Темы приложения","ui_palette"){
        go(true){
            questBar("Темы приложения")
            themes.forEachIndexed{i,name->menuRow(name,badge=if(i==p.n("theme"))"✓" else ""){p.put("theme",i);changed()}}
        }
    }
    menuRow("Health Connect","glyph2"){go(true){health()}}
}
