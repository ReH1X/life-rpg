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
    val plan=store.plan
    val current=plan!=null && store.offset(plan) in 0 until plan.size
    val pending=p.s("year_start")
    topBar("Спорт"){go(true){guide()}}
    if(current && plan!=null)currentDay(plan)
    if(pending.isNotEmpty()){
        box{
            pair("Год дома",pending,true)
            button("Посмотреть год"){go(true){calendar(store.year(pending),true)}}
            button("Отменить запланированный старт"){p.remove("year_start");changed()}
        }
    }else if(!current){
        panel{
            pair("Год дома","52 недели",true)
            space(8)
            button("Домашняя программа",true){go(true){yearPreview()}}
        }
    }else if(plan?.built!=true)menuRow("Домашняя программа","glyph1"){go(true){yearPreview()}}
    if(plan!=null){
        menuRow("Расписание и прогресс","ui_calendar",subtitle=if(current)"" else plan.s("title")){go(true){calendar(plan,false)}}
        if(current && plan.built)menuRow("Дневник нагрузки","ui_journal"){go(true){journal(plan)}}
        if(!current && !plan.built)menuRow("Повторить программу","glyph1"){previewPlan(training(plan.toString().toByteArray()))}
    }
    if(current && plan?.built==true)menuRow("Вес рюкзака","ui_chart"){go(true){weights()}}
    menuRow("Атлас упражнений","activity_book"){go(true){
        questBar("Атлас упражнений"){go(true){questText("Схемы","Зелёным выделены основные мышцы. Схемы условные.")}}
        store.atlas.keysList().forEach{k->menuRow(k){go(true){exercise(k)}}}
    }}
    val list=Sections(this)
    if(!current && pending.isEmpty())list.add("Блок на 8 недель","ui_list"){
        menuRow("Сила и выносливость",sub=true){previewPlan(training(assets.open("demo.lrtraining").use{it.readBytes()}))}
        menuRow("Загрузить .lrtraining",sub=true){pick{previewPlan(training(it))}}
    }
    val archive=p.arr("archives").rows().asReversed()
    if(archive.isNotEmpty())list.add("Архив","ui_archive",archive.size.toString()){
        for(old in archive)menuRow(old.s("title"),sub=true,subtitle=old.s("start")){go(true){calendar(old,false)}}
    }
}
private fun MainActivity.journal(plan:Obj){
    questBar("Дневник нагрузки")
    box{
        val log=input("Вес, повторы, усилие из 10, самочувствие",day.s("training_note"),false)
        button("Сохранить запись",true){
            day.put("training_note",log.text.toString().trim().take(240))
            store.save();back();msg("Дневник сохранён")
        }
    }
    for(i in store.offset(plan)-7 downTo 0 step 7){
        val date=store.at(plan,i)
        val old=p.obj("days").optJSONObject(date)?.s("training_note").orEmpty()
        if(old!=""){panel{hint(date);text(old)};break}
    }
}
fun MainActivity.previewPlan(plan:Obj){
    plan.put("start",store.date)
    go(true){
        questBar(plan.s("title"))
        hint("8 недель · ${plan.arr("days").rows().count{it.arr("items").length()>0}} занятий · старт сегодня")
        menuRow("Состав программы","ui_calendar"){go(true){calendar(plan,true)}}
        button("Начать блок",true){store.activate(plan);store.save();root(1)}
    }
}
private fun MainActivity.guide(){
    questBar("О тренировках")
    val list=Sections(this)
    list.add("Домашняя программа"){
        panel{
            text("6 блоков по 8 недель и 4 недели закрепления. Три силовых дня, два кардиодня и два дня отдыха.")
            hint("Собственный вес, рюкзак, бутылки с водой, стена и устойчивый стул. Турник по желанию.")
        }
    }
    val guide=store.home.arr("guide")
    for(i in 0 until guide.length()){
        val entry=guide.getJSONArray(i)
        list.add(entry.getString(0)){panel{text(entry.getString(1),15)}}
    }
}
private fun MainActivity.yearPreview(){
    questBar("Год дома"){go(true){guide()}}
    val busy=day.n("done")>0 || day.optLong("end")!=0L || day.b("workout")
    val start=LocalDate.parse(store.date).plusDays(if(busy)1L else 0L).toString()
    val jan=maxOf(start,"2027-01-01")
    panel{
        pair("5 занятий в неделю","52 недели",true)
        hint("Разминка перед занятием. Растяжка до мягкого натяжения. При боли остановись.")
        if(store.plan!=null)hint("Со старта годовой программы прежний блок уйдёт в архив.")
        fun startOn(date:String){
            if(date==store.date)store.activate(store.year(date)) else p.put("year_start",date)
            store.save();root(1)
        }
        if(start<jan)button("Старт 1 января 2027",true){startOn(jan)}
        button(if(busy)"Начать завтра" else "Начать сегодня",true){startOn(start)}
    }
    menuRow("Посмотреть год","ui_calendar"){go(true){calendar(store.year(jan),true)}}
    menuRow("Как менять нагрузку","ui_chart"){go(true){guide()}}
}
private fun MainActivity.calendar(plan:Obj,preview:Boolean){
    if(!plan.built){report(plan,0,preview);return}
    questBar("Год дома"){go(true){guide()}}
    hint(plan.s("start")+" — "+store.at(plan,plan.size-1))
    for(k in 0..6){
        val start=k*56
        if(start>=plan.size)break
        val stop=minOf(start+56,plan.size)
        val phase=store.home.arr("phases").getJSONArray(k)
        val total=(start until stop).count{store.row(plan,it,true).arr("items").length()>0}
        val done=if(preview)0 else (start until stop).count{p.obj("days").optJSONObject(store.at(plan,it))?.b("workout")==true}
        val now=if(!preview && store.offset(plan) in start until stop)"Сейчас · " else ""
        val weeks="Недели ${start/7+1}–${minOf(52,(stop+6)/7)}"
        menuRow(phase.getString(0),badge=if(preview)"" else "$done / $total",subtitle=now+weeks){
            var selected:String?=null
            go(true){report(plan,k,preview,selected){selected=it}}
        }
    }
}
private fun MainActivity.report(plan:Obj,k:Int,preview:Boolean,selected:String?=null,remember:(String?)->Unit={}){
    val first=k*56
    val stop=minOf(plan.size,if(k==6)365 else first+56)
    val counts=linkedMapOf<String,Int>()
    val phase=if(plan.built)store.home.arr("phases").getJSONArray(k) else null
    val title=phase?.getString(0)?:plan.s("title")
    questBar(title){go(true){
        questBar("О блоке")
        hint(store.at(plan,first)+" — "+store.at(plan,stop-1))
        if(phase!=null)box{text(phase.getString(1))}
        if(!preview)panel{
            val n=counts["Выполнено"]?:0
            counts.forEach{(key,value)->pair(key,value.toString());space(6)}
            head("+${n*30} XP · +${n*50} золота")
        }
    }}
    val weeks=Sections(this,selected,remember)
    for(start in first until minOf(stop,364) step 7){
        val w=start/7
        val level=if(plan.built)store.home.arr("weeks").getJSONArray(w) else null
        val days=(start until minOf(stop,if(w==51)365 else start+7)).map{i->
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
            val show:()->Unit={
                menuRow(row.s("title"),sub=true,subtitle=listOf(date,status).filter{it!=""}.joinToString(" · "),
                    badge=if(preview || total==0)"" else "$n/$total"){go(true){sheet(plan,row,date,d)}}
                Unit
            }
            show
        }
        weeks.add("Неделя ${w+1}",badge=level?.getString(0).orEmpty()){
            if(level!=null)button("Подробнее"){go(true){questText("Неделя ${w+1}",weeklySummary(w,level.getString(1)))}}
            days.forEach{it()}
        }
    }
}
private fun MainActivity.currentDay(plan:Obj){
    val i=store.offset(plan)
    val row=store.row(plan,i)
    val session=store.session()
    val started=day.n("done")>0 || day.optLong("end")!=0L
    val level=when{
        !plan.built || i>=364->""
        day.b("gentle")->"Лёгкий день"
        else->store.home.arr("weeks").getJSONArray(i/7).getString(0)
    }
    val details:()->Unit={go(true){
        questBar(row.s("title")){go(true){guide()}}
        hint(plan.s("title")+" · день ${i+1} из ${plan.size}")
        if(row.s("note").isNotBlank())box{text(row.s("note"))}
        if(session.isNotEmpty() && !day.b("sick") && !day.b("workout"))button("Отменить по болезни"){
            day.put("sick",true).put("end",0).put("rest",false)
            store.save();back()
        }
    }}
    panel{
        pair(row.s("title"),if(row.n("minutes")>0)"≈ ${row.n("minutes")} мин" else "",true)
        space(4)
        hint(listOf("День ${i+1}",if(i<364)"Неделя ${i/7+1}" else "",level).filter{it!=""}.joinToString(" · "))
        when{
            session.isEmpty()->hint("Сегодня отдых")
            day.b("sick")->button("Вернуть занятие"){day.put("sick",false);changed()}
            day.b("workout")->head("✓ Тренировка выполнена")
            else->{
                if(row.has("warm"))pair("Разминка","20 мин")
                text("${day.n("done")} / ${session.size} этапов",14,accent,true)
                barLine(day.n("done"),session.size);space(10)
                button(if(started)"Продолжить тренировку" else "Начать тренировку",true){go(true){sessionScreen()}}
            }
        }
        space(4)
        if(plan.built && session.isNotEmpty() && !started && !day.b("sick") && !day.b("workout")){
            actions("Подробнее" to details,(if(day.b("gentle"))"Вернуть план дня" else "Лёгкий день") to {
                day.put("gentle",!day.b("gentle"));changed()
            })
        }else actions("Подробнее" to details)
    }
    if(session.isNotEmpty())menuRow("Упражнения на сегодня","glyph1",store.items(plan,row).size.toString()){
        go(true){sheet(plan,row,store.date,day)}
    }
}
fun goal(x:Obj):String{
    val s=x.n("seconds")
    return if(s==0)"${x.n("reps")} повт." else if(s%60==0)"${s/60} мин" else "$s с"
}
private fun MainActivity.sheet(plan:Obj,row:Obj,date:String,d:Obj){
    val notes=listOf(date,row.s("note"),d.s("training_note")).filter{it.isNotBlank()}.joinToString("\n\n")
    val items=store.items(plan,row)
    if(items.isEmpty()){questText(row.s("title"),notes);return}
    questBar(row.s("title")){go(true){questText("Подробнее",notes)}}
    val list=Sections(this)
    items.forEachIndexed{i,item->
        if(item.b("warm")){
            if(i==0)list.add("Разминка","ui_clock","20 мин"){
                panel{items.filter{it.b("warm")}.forEach{text(it.s("name")+" · "+goal(it),15)}}
            }
            return@forEachIndexed
        }
        val name=item.s("name")
        list.add("${i+1-items.count{it.b("warm")}}. "+name.substringBefore(" · "),badge=if(item.b("paired"))"${item.n("sets")/2} × ${goal(item)} на бок" else "${item.n("sets")} × ${goal(item)}"){
            panel{
                name.substringAfter(" · ","").takeIf{it!=""}?.let{text(it,15)}
                hint("Отдых · ${item.n("rest")} с")
                if(plan.built){
                    val key=item.s("move")
                    hint(store.atlas.arr(key).getString(1))
                    button("Техника и мышцы"){go(true){exercise(key)}}
                }
            }
        }
    }
}
private fun MainActivity.exercise(k:String){
    questBar(k)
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
    if(plan.built && day.n("done")==0 && day.optLong("end")==0L){
        day.put("annual411",true).put("load48",true).put("rowKg",p.optInt("rowKg",4)).put("bridgeKg",p.optInt("bridgeKg",2))
        store.save()
    }
    val all=store.session()
    val i=day.n("done")
    if(i>=all.size){head("Тренировка завершена");return}
    val x=all[i]
    val rest=day.b("rest")
    val end=day.optLong("end")
    val row=store.row(plan,store.offset(plan))
    questBar(if(x.b("warm"))"Разминка · ${i+1}/${all.count{it.b("warm")}}" else "Этап ${i+1} из ${all.size}"){go(true){questText(row.s("title"),row.s("note").ifBlank{plan.s("title")})}}
    barLine(i,all.size);space(8)
    panel{
        val key=if(x.b("warm") && x.s("name").startsWith("Репетиция ·"))
            all.firstOrNull{!it.b("warm")}?.let{poseKey(it)}.orEmpty() else poseKey(x)
        if(!rest && hasPose(key)){
            val line=this@sessionScreen.row()
            val copy=android.widget.LinearLayout(this).apply{orientation=android.widget.LinearLayout.VERTICAL}
            inside(copy){
                if(plan.built && x.s("move")=="Присед к стулу"){
                    head(x.s("name").substringBefore(" · стул у стены"))
                    text("Стул у стены. Отведи таз назад. За 2–3 с коснись сиденья и встань. Стопы на полу.",15)
                }else{
                    val name=x.s("name")
                    head(name.substringBefore(" · "))
                    val cue=name.substringAfter(" · ","")
                    if(cue.isNotBlank())text(cue,15)
                }
            }
            line.put(copy,stretch=true)
            val pose=poseIcon(key).apply{
                importantForAccessibility=android.view.View.IMPORTANT_FOR_ACCESSIBILITY_YES
                contentDescription=if(key!="Присед к стулу")"Силуэт · $key" else "Вид сбоку. Таз касается края стула, руки вытянуты вперёд."
            }
            val side=dp(if(resources.configuration.screenWidthDp<350)72 else 88)
            line.put(pose,side,side,left=dp(8))
            attach(line,-2)
        }else{
            head(if(rest)"Отдых" else x.s("name").substringBefore(" · "))
            val cue=if(rest)"Далее · "+x.s("name") else x.s("name").substringAfter(" · ","")
            if(cue.isNotBlank())text(cue)
        }
        val ordinal=1+all.subList(0,i).asReversed().takeWhile{it===x}.size
        if(x.b("paired")){
            val side=if(ordinal%2==1)"Левое" else "Правое"
            head("$side предплечье · "+goal(x))
            hint("Пара ${(ordinal+1)/2} из ${x.n("sets")/2}")
        }else{
            head("Подход $ordinal из ${x.n("sets")} · "+goal(x))
            if(key=="Баланс на одной ноге")hint(if(ordinal%2==1)"На левой ноге" else "На правой ноге")
            if(key=="Передняя поверхность бедра")hint(if(ordinal%2==1)"Левая нога сзади" else "Правая нога сзади")
            if(key=="Грудные мышцы")hint(if(ordinal%2==1)"Левая рука у стены" else "Правая рука у стены")
        }
        fun setTimer(value:Long){if(x.b("warm"))day.put("warm20",true);day.put("end",value).put("rest",false);store.save();render()}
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
    if(!rest && x.s("name").startsWith("Заминка ·")){
        button("Пропустить ходьбу"){
            store.advance(i,true);store.save()
            if(day.b("workout")){back();refreshUsage()}else render()
        }
    }
    hint("При боли остановись.")
    if(plan.built && (!x.b("warm") || i==0))menuRow("Техника и мышцы","glyph1"){go(true){exercise(x.s("move"))}}
    menuRow("Сегодня по плану","ui_list"){go(true){sheet(plan,row,store.date,day)}}
    button("Продолжить позже"){back()}
}

private val warmSteps=listOf(
    3 to "Ходьба на месте · начни медленно, подключи руки. Дыши свободно, сохраняй разговорный темп",
    1 to "Пятки вперёд · поочерёдно касайся пола пяткой, носок к себе. Опорное колено мягкое",
    1 to "Приставной шаг · два шага вправо и два влево, без прыжков",
    1 to "Плечи · шагай и чередуй по пять мягких кругов плечами вперёд и назад",
    1 to "Локти и кисти · сгибай руки, раскрывай ладони и плавно поворачивай предплечья без усилия",
    1 to "Лопатки · потянись руками вперёд, затем отведи локти назад. Плечи держи низко",
    1 to "Грудной отдел · плавно раскрывай по одной руке в сторону, без рывков и прогиба в пояснице",
    1 to "Голеностоп · у опоры мягко выводи колено над носком, пятка на полу. Чередуй стороны",
    1 to "Икры · у опоры выполни 8–10 плавных подъёмов на носки, затем шагай",
    1 to "Тазобедренные суставы · держась за опору, отводи ногу в сторону и возвращай. Чередуй ноги",
    1 to "Ягодицы и бёдра · 6–8 раз отведи таз назад с мягкими коленями и ровной спиной. Затем шагай",
    1 to "Полуприсед · 6–8 раз слегка присядь к устойчивому стулу. Пятки на полу. Затем шагай",
    1 to "Корпус · поднимай колени поочерёдно к противоположной ладони. Держи спину ровно",
    1 to "Руки и грудь · шагай, плавно выпрямляя руки перед собой и возвращая локти к бокам",
    1 to "Бодрый шаг · чуть прибавь темп без одышки. В лёгкий день оставь спокойный шаг"
)
fun warmed(row:Obj):Obj{
    val ids=row.arr("items")
    if(ids.length()==0 || row.has("warm"))return row
    val strength=ids.optInt(2)==2
    val finish=if(strength)"Репетиция · по 3–5 лёгких повторов первых двух движений без груза, между ними шагай"
        else "Подготовка · начни с лёгкой ходьбы и постепенно приближайся к темпу занятия без ускорений"
    val warm=Arr()
    val steps=warmSteps+(3 to finish)
    steps.forEachIndexed{i,(minutes,name)->
        warm.put(Obj().put("name",name).put("seconds",minutes*60).put("sets",1).put("rest",0)
            .put("warm",true).put("chain",i<steps.lastIndex).put("move",if(i==0)"Шаг" else "Разминка"))
    }
    return Obj(row.toString()).put("warm",warm).put("minutes",row.n("minutes")+if(strength)9 else 12)
}
