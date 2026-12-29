package dev.liferpg.pilot

import java.time.LocalDate
import kotlin.math.*

fun MainActivity.todayPage(){
    title("Сегодня")
    box{
        head("Экранное время")
        usage=text("");updateUsage()
        button("Лимит и бонусы  ›"){go{focus()}}
    }
    box{
        head("Чтение")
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
    box{
        healthSteps=head("Шаги · ${day.n("steps")} / ${store.goals.getInt(1)}")
        if(day.s("source")=="estimate")hint("Оценка по тренировке")
        if(!hasSteps()){
            val n=input("Итог с шагомера",day.n("steps").toString())
            button("Сохранить шаги"){require(!hasSteps());day.put("steps",n.num()).put("source","manual");changed()}
        }
        button("Health Connect  ›"){go{health()}}
    }
    for(k in store.daily())box{
        head(store.packs.getValue(k).s("title"))
        meter(store.state(k).n("day:"+store.date),60,"мин")
        button(store.next(k)!!.s("title")){go{course(k)}}
        button("Поднять выше ↑"){
            val pins=store.pins.toMutableList()
            val i=pins.indexOf(k)
            if(i>0){pins.removeAt(i);pins.add(i-1,k);p.put("pins",Arr(pins));changed()}
        }
        button("Открепить"){pin(k)}
    }
    button("＋  Добавить умение"){root(2)}
    button("Дневные цели"){
        go{
            title("Дневные цели")
            box{
                val read=input("Чтение, мин",store.goals.getString(0))
                val steps=input("Шаги",store.goals.getString(1))
                button("Сохранить",true){day.put("goals",Arr().put(read.num(1440,1)).put(steps.num(min=1)));store.save();back()}
            }
        }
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
    title(p.s("name"))
    box{
        head("Уровень $level")
        if(level<110)meter(xp,cost(level+1),"XP")
        text("Золото · $gold")
        text("Дни подряд · $streak    Рекорд · $best")
        hint("Для серии выполни дневные цели чтения и шагов, тренировку по плану и по часу каждого закреплённого навыка.")
    }
    box{
        button("Характеристики  ›"){go{
            title("Характеристики")
            val tips=listOf("Силовая тренировка +2","Цель шагов и тренировка +1 каждая","Шахматный квест +1","Цель чтения +1","Цель чтения и квест +1 каждый","Книжный квест +2","Книжный квест и силовая тренировка +1 каждый","Обе цели дня, тренировка и квест +1 каждый")
            listOf("Сила","Выносливость","Логика","Память","Внимание","Творчество","Ловкость","Дисциплина").forEachIndexed{i,name->
                box{head(name);meter(values[i].coerceAtMost(100),100,"");hint(tips[i])}
            }
        }}
        button("Достижения"){go{
            title("Достижения")
            fun badge(name:String,n:Int,vararg goals:Int){
                val next=goals.firstOrNull{it>n}?:goals.last()
                box{head(name);text(goals.joinToString("  "){if(n>=it)"● $it" else "○ $it"});meter(n.coerceAtMost(next),next,"")}
            }
            badge("Первая сотня · минуты",mins,100);badge("Дальний путь · шаги",steps,100000)
            badge("Первый финиш",workouts,1);badge("В ритме",workouts,10)
            badge("Без пропусков",best,30,90,180,365,1000,2000,3650)
        }}
        button("Темы приложения"){go{
            title("Темы приложения")
            themes.forEachIndexed{i,name->button(name,i==p.n("theme")){p.put("theme",i);changed()}}
        }}
        button("Health Connect"){go{health()}}
    }
    hint("LIFE RPG Native · 0.4.0")
}

fun nutrition(row:Arr)=listOf("ккал","Б","Ж","У").mapIndexed{i,t->"$t ${row.getDouble(i+3).roundToInt()}"}.joinToString(" · ")
fun MainActivity.food(){
    title("Питание за сегодня")
    val meals=day.arr("meals")
    val names=listOf("Ккал","Белки, г","Жиры, г","Углеводы, г")
    fun form(goal:Boolean){
        go{
            title(if(goal)"Изменить цели" else "Своё блюдо")
            box{
                val name=if(goal)null else input("Название",num=false)
                val fields=names.mapIndexed{i,t->input(t,if(goal)p.arr("food").getString(i)else "")}
                button("Сохранить",true){
                    val values=fields.mapIndexed{i,e->e.num(99999,if(goal||i==0)1 else 0)}
                    if(goal)p.put("food",Arr(values)) else meals.put(Arr(listOf("",name!!.label(),"")+values))
                    store.save();back()
                }
            }
        }
    }
    box{
        names.forEachIndexed{i,t->meter((0 until meals.length()).sumOf{meals.getJSONArray(it).getDouble(3+i)}.roundToInt(),p.arr("food").getInt(i),t)}
        button("Изменить цели"){form(true)}
        button("Записать своё блюдо",true){form(false)}
    }
    for(i in 0 until meals.length())box{
        val r=meals.getJSONArray(i)
        head(r.getString(1));hint(nutrition(r))
        button("Убрать запись"){meals.remove(i);changed()}
    }
    hint("КБЖУ на порцию приблизительные.")
    val menu=Arr(raw("menu.json"))
    var group=""
    for(i in 0 until menu.length()){
        val r=menu.getJSONArray(i)
        if(r.getString(0)!=group){group=r.getString(0);head(group)}
        box{
            picture("food$i.webp")
            head(r.getString(1));hint(nutrition(r))
            button("Открыть рецепт"){go{
                title(r.getString(1))
                box{
                    text(r.getString(2));hint(nutrition(r))
                    val portion=input("Число порций","1")
                    button("Добавить в дневник",true){
                        val v=portion.label().replace(',','.')
                        require(v.matches(Regex("[0-9]{1,2}([.][0-9]{1,2})?")) && v.toDouble()>0){"Например, 0,5"}
                        val food=Arr().put("").put(r.getString(1)+" × "+v).put("")
                        for(j in 3..6)food.put(r.getDouble(j)*v.toDouble())
                        meals.put(food);store.save();back()
                    }
                }
            }}
        }
    }
}
