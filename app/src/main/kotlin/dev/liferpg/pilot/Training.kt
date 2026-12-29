package dev.liferpg.pilot

import android.media.*
import android.os.*
import android.view.WindowManager
import java.time.LocalDate

fun training(bytes:ByteArray):Obj{
    val plan=parseJson(bytes.decodeToString(throwOnInvalidSequence=true))
    val days=plan.arr("days")
    require(days.length()==56 && plan.n("version")==1 && plan.s("title").length in 1..90)
    var count=0
    for(row in days.rows()){
        val items=row.arr("items").rows()
        require(row.s("title").length in 1..90 && items.size<=40)
        for(x in items){
            require(x.s("name").length in 1..90 && x.n("sets") in 1..30 && x.getInt("rest") in 0..1800)
            require(x.has("seconds") xor x.has("reps"))
            require(if(x.has("seconds"))x.n("seconds") in 1..3600 else x.n("reps") in 1..999)
        }
        require(items.sumOf{it.n("sets")}<=150)
        count+=items.size
    }
    require(count>0)
    return Obj().put("title",plan.s("title")).put("version",1).put("days",days)
}
fun MainActivity.sport(){
    title("Спорт")
    val plan=store.plan
    val current=plan!=null && store.offset(plan) in 0 until plan.size
    val pending=p.s("year_start")
    if(pending.isNotEmpty()){
        box{
            head("Год дома · старт $pending")
            button("Посмотреть год"){go{calendar(store.year(pending),true)}}
            button("Отменить запланированный старт"){p.remove("year_start");changed()}
        }
    }else if(!current || plan?.built!=true){
        box{
            head("Год дома")
            hint("6 блоков по 8 недель и 4 недели закрепления. Три силовых дня, два кардиодня и два дня отдыха.")
            button("Домашняя программа",true){go{yearPreview()}}
        }
    }
    if(plan!=null){
        head(plan.s("title"))
        if(current)currentDay(plan)
        button("Расписание и прогресс"){go{calendar(plan,false)}}
        if(current && plan.built){
            button("Как менять нагрузку"){go{guide()}}
            box{
                head("Дневник нагрузки")
                for(i in store.offset(plan)-7 downTo 0 step 7){
                    val date=store.at(plan,i)
                    val old=p.obj("days").optJSONObject(date)?.s("training_note").orEmpty()
                    if(old!=""){hint("$date · $old");break}
                }
                val log=input("Вес, повторы, усилие из 10, самочувствие",day.s("training_note"),false)
                button("Сохранить запись"){day.put("training_note",log.text.toString().trim().take(240));changed();msg("Дневник сохранён")}
            }
        }
        if(!current && !plan.built)button("Повторить программу"){previewPlan(training(plan.toString().toByteArray()))}
    }
    button("Атлас упражнений"){go{
        title("Атлас упражнений")
        hint("Зелёным выделены основные мышцы. Схемы условные.")
        store.atlas.keysList().forEach{k->button(k){go{exercise(k)}}}
    }}
    if(!current && pending.isEmpty())box{
        head("Отдельный блок на 8 недель")
        button("Сила и выносливость"){previewPlan(training(assets.open("demo.lrtraining").use{it.readBytes()}))}
        button("Загрузить .lrtraining"){pick{previewPlan(training(it))}}
    }
    for(old in p.arr("archives").rows().asReversed()){
        button(old.s("start")+" · "+old.s("title")){go{calendar(old,false)}}
    }
}
fun MainActivity.previewPlan(plan:Obj){
    plan.put("start",store.date)
    go{
        title(plan.s("title"))
        hint("8 недель · ${plan.arr("days").rows().count{it.arr("items").length()>0}} занятий. Первый день сегодня.")
        button("Состав программы"){go{calendar(plan,true)}}
        button("Начать блок",true){store.activate(plan);store.save();root(1)}
    }
}
fun MainActivity.guide(){
    title("Как менять нагрузку")
    val guide=store.home.arr("guide")
    for(i in 0 until guide.length())box{
        head(guide.getJSONArray(i).getString(0))
        text(guide.getJSONArray(i).getString(1))
    }
}
fun MainActivity.yearPreview(){
    title("Год дома")
    val busy=day.n("done")>0 || day.optLong("end")!=0L || day.b("workout")
    val start=LocalDate.parse(store.date).plusDays(if(busy)1L else 0L).toString()
    val jan=maxOf(start,"2027-01-01")
    box{
        text("Собственный вес, рюкзак, бутылки с водой, стена и устойчивый стул. Турник по желанию.")
        hint("Разминка перед занятием. Растяжка до мягкого натяжения. При боли остановись.")
        if(store.plan!=null)hint("Со старта годовой программы прежний блок уйдёт в архив.")
        button("Как менять нагрузку"){go{guide()}}
        button("Посмотреть год"){go{calendar(store.year(jan),true)}}
        fun startOn(date:String){
            if(date==store.date)store.activate(store.year(date)) else p.put("year_start",date)
            store.save();root(1)
        }
        if(start<jan)button("Старт 1 января 2027",true){startOn(jan)}
        button(if(busy)"Начать завтра" else "Начать сегодня",true){startOn(start)}
    }
}
fun MainActivity.calendar(plan:Obj,preview:Boolean){
    if(!plan.built){report(plan,0,preview);return}
    title("Год дома")
    hint(plan.s("start")+" — "+store.at(plan,364)+" · 260 занятий")
    hint("Входная → средняя → тяжёлая → разгрузка. В финале четыре недели закрепления.")
    for(k in 0..6)box{
        val phase=store.home.arr("phases").getJSONArray(k)
        val start=k*56
        val stop=minOf(start+56,365)
        hint((if(!preview && store.offset(plan) in start until stop)"Сейчас · " else "")+if(k==6)"Финал" else "Блок ${k+1}")
        head(phase.getString(0));hint(store.at(plan,start)+" — "+store.at(plan,stop-1))
        text(phase.getString(1))
        if(!preview)meter((start until stop).count{p.obj("days").optJSONObject(store.at(plan,it))?.b("workout")==true},if(k==6)20 else 40,"занятий")
        button("Недели ${start/7+1}–${stop/7}  ›"){go{report(plan,k,preview)}}
    }
}
fun MainActivity.report(plan:Obj,k:Int,preview:Boolean){
    title(if(plan.built)store.home.arr("phases").getJSONArray(k).getString(0)else plan.s("title"))
    val first=k*56
    val stop=minOf(plan.size,if(k==6)365 else first+56)
    val counts=linkedMapOf<String,Int>()
    for(i in first until stop){
        if(i%7==0 && i<364){
            val w=i/7
            if(plan.built){
                val level=store.home.arr("weeks").getJSONArray(w)
                head("Неделя ${w+1} · "+level.getString(0))
                hint(level.getString(1))
            }else head("Неделя ${w+1}")
        }
        val date=store.at(plan,i)
        val d=if(preview)Obj() else p.obj("days").optJSONObject(date)?:Obj()
        val row=store.row(plan,i,preview)
        val total=store.items(plan,row).sumOf{it.n("sets")}
        val n=d.n("done")
        val status=when{
            total==0->"Отдых"
            preview->""
            d.b("sick")->"По болезни"
            n==total->"Выполнено"
            n>0->"Частично"
            date<store.date->"Пропущено"
            else->""
        }
        if(status!="")counts[status]=(counts[status]?:0)+1
        val label="$date · "+row.s("title")
        if(total>0)button(label+if(preview)"" else "\n$status  $n/$total"){go{sheet(plan,row,date,d)}}
        else hint(label+" "+row.s("note")+" "+d.s("training_note"))
    }
    if(!preview){
        val n=counts["Выполнено"]?:0
        box{counts.forEach{(key,value)->text("$key · $value")};head("+${n*30} XP · +${n*50} золота")}
    }
}
fun MainActivity.currentDay(plan:Obj){
    val i=store.offset(plan)
    val row=store.row(plan,i)
    val session=store.session()
    box{
        hint("День ${i+1} из ${plan.size}"+if(i<364)" · Неделя ${i/7+1}" else "")
        if(plan.built && i<364)text(if(day.b("gentle"))"Лёгкий день" else store.home.arr("weeks").getJSONArray(i/7).getString(0),16,accent,true)
        head(row.s("title"))
        if(row.n("minutes")>0)hint("Около ${row.n("minutes")} мин")
        if(row.s("note")!="")text(row.s("note"))
        when{
            session.isEmpty()->hint("Сегодня отдых")
            day.b("sick")->button("Вернуть занятие"){day.put("sick",false);changed()}
            day.b("workout")->head("✓ Тренировка выполнена")
            else->{
                val started=day.n("done")>0 || day.optLong("end")!=0L
                meter(day.n("done"),session.size,"этапов")
                button(if(started)"Продолжить тренировку" else "Начать тренировку",true){go{sessionScreen()}}
                if(plan.built && !started)button(if(day.b("gentle"))"Вернуть план дня" else "Лёгкий день"){day.put("gentle",!day.b("gentle"));changed()}
                button("Отменить по болезни"){
                    day.put("sick",true).put("end",0).put("rest",false);changed()
                }
            }
        }
        if(session.isNotEmpty())button("Упражнения на сегодня"){go{sheet(plan,row,store.date,day)}}
    }
}
fun goal(x:Obj):String{
    val s=x.n("seconds")
    return if(s==0)"${x.n("reps")} повт." else if(s%60==0)"${s/60} мин" else "$s с"
}
fun MainActivity.sheet(plan:Obj,row:Obj,date:String,d:Obj){
    title(row.s("title"))
    hint(date+" · "+row.s("note")+" "+d.s("training_note"))
    for(item in store.items(plan,row))box{
        head(item.s("name"))
        text("${item.n("sets")} × ${goal(item)} · отдых ${item.n("rest")} с")
        if(plan.built){
            val key=item.s("move")
            hint(store.atlas.arr(key).getString(1))
            button("Техника и мышцы"){go{exercise(key)}}
        }
    }
}
fun MainActivity.exercise(k:String){
    title(k)
    val a=store.atlas.arr(k)
    box{
        image(resources.getIdentifier("move"+a.getInt(0),"drawable",packageName))
        head(a.getString(1));text(a.getString(2));hint(a.getString(3))
    }
}
fun MainActivity.signal(){
    runCatching{
        val tone=ToneGenerator(android.media.AudioManager.STREAM_MUSIC,85)
        tone.startTone(ToneGenerator.TONE_PROP_ACK,650)
        android.os.Handler(Looper.getMainLooper()).postDelayed({tone.release()},900)
    }
    runCatching{getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(350,-1))}
}
fun MainActivity.sessionScreen(){
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    val plan=store.plan!!
    val all=store.session()
    val i=day.n("done")
    if(i>=all.size){head("Тренировка завершена");return}
    val x=all[i]
    val rest=day.b("rest")
    val end=day.optLong("end")
    meter(i,all.size,"этапов")
    hint(store.row(plan,store.offset(plan)).s("note"))
    box{
        title(if(rest)"Отдых" else x.s("name").substringBefore(" · "))
        text(if(rest)"Далее · "+x.s("name") else x.s("name").substringAfter(" · ",""))
        val ordinal=1+all.subList(0,i).asReversed().takeWhile{it===x}.size
        head("Подход $ordinal из ${x.n("sets")} · "+goal(x))
        fun setTimer(value:Long){day.put("end",value).put("rest",false);store.save();render()}
        when{
            end>0->{
                val timer=text("",40,accent,true)
                tick={
                    val left=(end-System.currentTimeMillis()+999)/1000
                    timer.text="%02d:%02d".format(left/60,left%60)
                    if(left<=0){
                        signal()
                        if(!rest && plan.built && x.b("chain") && i<all.lastIndex){
                            day.put("done",i+1)
                            setTimer(System.currentTimeMillis()+all[i+1].n("seconds")*1000L)
                        }else setTimer(if(rest)0L else -1L)
                    }
                }
                button(if(rest)"Закончить отдых" else "Сбросить таймер подхода"){setTimer(0)}
            }
            end==0L && x.has("seconds")->button("Запустить таймер подхода",true){setTimer(System.currentTimeMillis()+1000L*x.n("seconds"))}
            else->button("Подход выполнен",true){
                store.advance(i);store.save()
                if(day.b("workout")){back();refreshUsage()}else render()
            }
        }
    }
    button("Выйти и продолжить позже"){back()}
    if(plan.built)exercise(x.s("move"))
    button("Сегодня по плану"){go{sheet(plan,store.row(plan,store.offset(plan)),store.date,day)}}
}
