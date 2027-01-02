package dev.liferpg.pilot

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
    val extra=day.n("missedSteps")
    panel{
        healthSteps=head("Шаги · ${day.stepTotal()} / ${store.goals.getInt(1)}")
        if(extra>0)hint("Из них вручную · $extra")
        if(day.s("source")=="estimate")hint("Включена оценка по тренировке")
    }
    fun edit(replace:Boolean){
        go(true){
            questBar(if(replace)"Исправить добавленные" else "Добавить шаги")
            box{
                hint(if(replace)"Укажи новый итог пропущенных шагов. Ноль отменит добавку." else
                    "Введи только шаги, которые не попали в счётчик. Если они позже появятся в Health Connect, исправь добавку.")
                val field=input("Пропущенные шаги",if(replace)extra.toString() else "")
                button(if(replace)"Сохранить добавку" else "Засчитать шаги",true){
                    day.adjustSteps(field.num(min=if(replace)0 else 1),replace)
                    store.save();back()
                }
            }
        }
    }
    button("Добавить шаги",true){edit(false)}
    if(extra>0)menuRow("Исправить добавленные","ui_journal"){edit(true)}
    if(!hasSteps())Sections(this).add("Показания шагомера","activity_walk"){
        box{
            val n=input("Без добавленных вручную",day.n("steps").toString())
            button("Сохранить шаги"){
                require(!hasSteps())
                day.put("steps",n.num()).put("source","manual");changed()
            }
        }
    }
    menuRow("Health Connect","glyph2"){go(true){health()}}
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
    val stats=store.progress
    var xp=stats.xp
    val gold=stats.gold
    val streak=stats.streak
    val best=stats.best
    val values=stats.values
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
    radar(values)
    menuRow("Достижения","ui_trophy","${p.awardPoints} очк."){go(true){achievements()}}
    menuRow("Темы приложения","ui_palette"){
        go(true){
            questBar("Темы приложения")
            themes.forEachIndexed{i,name->menuRow(name,badge=if(i==p.n("theme"))"✓" else ""){p.put("theme",i);changed()}}
        }
    }
    menuRow("Карта кристаллов","activity_gem",p.crystals.toString()){go(true){map.show()}}
    menuRow("Health Connect","glyph2"){go(true){health()}}
}
