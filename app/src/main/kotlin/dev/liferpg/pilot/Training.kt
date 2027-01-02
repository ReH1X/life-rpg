package dev.liferpg.pilot

import android.media.*
import android.os.*
import android.view.WindowManager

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
    when{
        pending.isNotEmpty()->{
            menuRow("Глава 1","ui_calendar",subtitle="Старт · $pending"){openCalendar(chapterPlan(pending),true)}
            if(plan?.built!=true)button("Отменить запланированный старт"){p.remove("year_start");changed()}
        }
        plan?.chapter==true->{
            val done=(0 until plan.size).count{p.obj("days").optJSONObject(store.at(plan,it))?.b("workout")==true}
            menuRow("Глава 1","ui_calendar","$done / 40",subtitle="Сила и выносливость · 8 недель"){openCalendar(plan,false)}
        }
        else->menuRow("Глава 1","ui_calendar","8 недель",subtitle="Сила и выносливость"){go(true){chapterPreview()}}
    }
    space(7)
    panel(mix(surface,muted,.045f),13){
        val line=row()
        line.put(words("Глава 2",16,muted,true),stretch=true)
        line.put(pill("Coming soon"))
        attach(line,-2)
    }
    if(plan!=null && !plan.chapter){
        menuRow("Расписание и прогресс","ui_calendar",subtitle=plan.s("title")){openCalendar(plan,false)}
        if(!current && !plan.built)menuRow("Повторить программу","glyph1"){previewPlan(training(plan.toString().toByteArray()))}
    }
    if(plan?.built==true){
        if(current)menuRow("Дневник нагрузки","ui_journal"){go(true){journal(plan)}}
        if(plan.chapter && (!current || store.offset(plan)>=49))menuRow("Итоги главы","ui_chart"){go(true){summary(plan)}}
    }
    menuRow("Вес рюкзака","ui_chart",subtitle=if(p.n("pullKg")==0)"Турник · свой вес" else "Турник · +${p.n("pullKg")} кг"){go(true){weights()}}
    menuRow("Атлас упражнений","activity_book"){go(true){
        questBar("Атлас упражнений"){go(true){questText("Схемы","Нажми на силуэт во время тренировки для увеличения. Стрелка показывает направление движения.")}}
        val moves=(0..6).flatMap{chapterDay(it,false,p).arr("adjusted").rows()}.map{it.s("move")}.distinct()
        val first=listOf("Подтягивания","Присед к стулу","Отжимания от пола","Жим резины","Тяга рюкзака с опорой")
        (first+moves).distinct().forEach{k->menuRow(k){go(true){exercise(k)}}}
        Sections(this).add("Другие упражнения"){
            (store.atlas.keysList()-moves.toSet()).forEach{k->menuRow(k,sub=true){go(true){exercise(k)}}}
        }
    }}
    val list=Sections(this)
    if(!current && pending.isEmpty())list.add("Другие программы","ui_list"){
        menuRow("Сила и выносливость",sub=true){previewPlan(training(assets.open("demo.lrtraining").use{it.readBytes()}))}
        menuRow("Загрузить .lrtraining",sub=true){pick{previewPlan(training(it))}}
    }
    val archive=p.arr("archives").rows().asReversed()
    if(archive.isNotEmpty())list.add("Архив","ui_archive",archive.size.toString()){
        for(old in archive)menuRow(old.s("title"),sub=true,subtitle=old.s("start")){openCalendar(old,false)}
    }
}
private fun MainActivity.journal(plan:Obj){
    questBar("Дневник нагрузки")
    box{
        val log=input("Вес, повторы, усилие из 10, самочувствие",day.s("training_note"),false)
        val valid=plan.chapter && store.offset(plan)%7 in listOf(0,4)
        val count=if(valid)input("Первый подход на турнике, повт.",day.s("actualPull")) else null
        val kg=if(valid)input("Фактический груз, кг",day.s("actualKg")) else null
        val reserve=if(valid)input("Сколько оставалось в запасе",day.s("actualReserve")) else null
        button("Сохранить запись",true){
            if(count!=null && kg!=null && reserve!=null){
                if(listOf(count,kg,reserve).all{it.text.isBlank()}){
                    for(key in listOf("actualPull","actualKg","actualReserve"))day.remove(key)
                }else{
                    val reps=count.num(100);val weight=kg.num(99);val left=reserve.num(100)
                    day.put("actualPull",reps).put("actualKg",weight).put("actualReserve",left)
                }
            }
            day.put("training_note",log.text.toString().trim().take(240))
            store.save();back();msg("Дневник сохранён")
        }
    }
    if(plan.chapter)menuRow("Итоги главы","ui_chart"){go(true){summary(plan)}}
    for(i in store.offset(plan)-7 downTo 0 step 7){
        val date=store.at(plan,i)
        val old=p.obj("days").optJSONObject(date)?.s("training_note").orEmpty()
        if(old!=""){panel{hint(date);text(old)};break}
    }
}
private fun MainActivity.summary(plan:Obj){
    questBar("Итоги главы")
    val records=(0 until plan.size).mapNotNull{index->
        val date=store.at(plan,index)
        val d=p.obj("days").optJSONObject(date)?:return@mapNotNull null
        if(!d.has("actualPull") && d.s("training_note").isBlank())return@mapNotNull null
        Triple(index,date,d)
    }
    panel{
        head("К следующей главе")
        hint("Сравни первый подход при одинаковом весе и запасе. Отметь, как восстановился и что далось тяжело.")
    }
    if(records.isEmpty())hint("Здесь появятся твои записи из дневника нагрузки.")
    for((i,date,d) in records.asReversed())box{
        pair("Неделя ${i/7+1}",date)
        if(d.has("actualPull"))text("${d.n("actualPull")} повт. · +${d.n("actualKg")} кг · запас ${d.n("actualReserve")}",16,accent,true)
        if(d.s("training_note").isNotBlank())text(d.s("training_note"),15)
    }
}
fun MainActivity.previewPlan(plan:Obj){
    plan.put("start",store.date)
    go(true){
        questBar(plan.s("title"))
        hint("8 недель · ${plan.arr("days").rows().count{it.arr("items").length()>0}} занятий · старт сегодня")
        menuRow("Состав программы","ui_calendar"){openCalendar(plan,true)}
        button("Начать блок",true){store.activate(plan);store.save();root(1)}
    }
}
private fun MainActivity.guide(){
    questBar("О тренировках")
    val list=Sections(this)
    fun topic(title:String,body:String)=list.add(title){panel{text(body,15)}}
    topic("Глава 1","Пять занятий в неделю. Турник и ноги, кардио, тяга и жим, отдых, круги, интервалы, отдых. В начале занятия 10 минут динамической разминки. В конце — спокойный шаг и растяжка.\n\nНедели 1–2 лёгкие, 3–6 средние. Неделя 7 тяжёлая, запиши контрольные подходы с запасом. На восьмой снизь нагрузку и подведи итоги.")
    topic("Подтягивания с весом","В первый день недели можно добавить рюкзак. Проверь крепление и допустимую нагрузку турника с учётом веса тела. Закрепи груз внутри рюкзака, подтяни обе лямки. При сомнениях оставь 0 кг.\n\nСначала разогрейся без груза. Попробуй 1 кг только при уверенных повторах без боли. Никаких прыжков и раскачки. Между сериями отдохни 2–3 минуты. В день кругов работай без веса.")
    topic("Как прибавлять","Запас — сколько повторов ещё получилось бы без потери техники. План на экране — верхняя граница. После двух уверенных занятий с запасом можно прибавить 1 кг, оставив прежнее число повторов. В неделю роста повторов сохрани вес. При усталости выбери лёгкий день.")
    topic("Кардио и отдых","В ровном темпе можно говорить фразами. На быстрых отрезках — короткими фразами. Ускоряй шаг, сохраняя контроль. Количество пота не показывает качество тренировки. Если не восстановился, снизь темп или продли отдых.")
    topic("Безопасность","Проверь устойчивость стула и стола, целостность резины. Растягивайся до мягкого натяжения. При боли, онемении, головокружении или необычной одышке остановись. После травм до добавления веса обсуди нагрузку со специалистом.")
}
private fun MainActivity.chapterPreview(){
    questBar("Глава 1"){go(true){guide()}}
    val start=chapterStart(store.date,day)
    panel{
        head("Сила и выносливость")
        hint("8 недель · 40 занятий · около часа")
        hint("10 минут разминки, основная часть и заминка")
        if(store.plan!=null)hint("Со старта главы предыдущий план уйдёт в архив.")
        button(if(start==store.date)"Начать сегодня" else "Начать завтра",true){
            if(start==store.date)store.activate(chapterPlan(start)) else p.put("year_start",start)
            store.save();root(1)
        }
    }
    menuRow("Посмотреть недели","ui_calendar"){openCalendar(chapterPlan(start),true)}
    menuRow("Вес рюкзака","ui_chart"){go(true){weights()}}
}
private fun MainActivity.openCalendar(plan:Obj,preview:Boolean){
    var selected:String?=null
    if(plan.chapter || !plan.built)go(true){report(plan,0,preview,selected){selected=it}}
    else go(true){archiveCalendar(plan,preview)}
}
private fun MainActivity.archiveCalendar(plan:Obj,preview:Boolean){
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
    val phase=if(plan.built && !plan.chapter)store.home.arr("phases").getJSONArray(k) else null
    val title=if(plan.chapter)"Глава 1" else phase?.getString(0)?:plan.s("title")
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
        val level=if(plan.built && !plan.chapter)store.home.arr("weeks").getJSONArray(w) else null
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
                    badge=if(preview || total==0)"" else "$n/$total"){openSheet(plan,row,date,d)}
                Unit
            }
            show
        }
        weeks.add("Неделя ${w+1}",badge=if(plan.chapter)plan.weekAt(minOf(start+6,stop-1)).level else level?.getString(0).orEmpty()){
            if(plan.chapter)button("Подробнее"){go(true){questText("Неделя ${w+1}",chapterSummary(w,p.n("pullKg"),plan.legacyDay(minOf(start+6,stop-1))))}}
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
        plan.chapter->plan.weekAt(i).level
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
                if(plan.chapter || row.has("warm"))pair("Разминка",if(plan.chapter)"10 мин" else "20 мин")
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
    if(session.isNotEmpty())menuRow("Упражнения на сегодня","glyph1",if(plan.chapter)"" else store.items(plan,row).size.toString()){
        openSheet(plan,row,store.date,day)
    }
}
fun goal(x:Obj):String{
    val s=x.n("seconds")
    return when{
        s==0->"${x.n("reps")} повт."
        s%60==0->"${s/60} мин"
        s>60->"${s/60} мин ${s%60} с"
        else->"$s с"
    }
}
private fun MainActivity.openSheet(plan:Obj,row:Obj,date:String,d:Obj){
    var selected:String?=null
    go(true){sheet(plan,row,date,d,Sections(this,selected){selected=it})}
}
private fun MainActivity.sheet(plan:Obj,row:Obj,date:String,d:Obj,list:Sections){
    val notes=listOf(date,row.s("note"),d.s("training_note")).filter{it.isNotBlank()}.joinToString("\n\n")
    val items=store.items(plan,row)
    if(items.isEmpty()){questText(row.s("title"),notes);return}
    questBar(row.s("title")){go(true){questText("Подробнее",notes)}}
    if(plan.chapter){
        items.groupBy{it.s("section")}.forEach{(label,group)->
            val minutes=annualMinutes(group)
            val note=if(label=="Разминка")"10 мин" else "≈ $minutes мин"
            list.add(label,if(group.first().has("seconds"))"ui_clock" else "glyph1",note){
                val active=group.filter{it.b("fast")}
                val steady=group.filter{it.b("steady")}
                if(steady.size>4)hint("Повтори связку из 4 движений ${steady.size/4} раз.")
                if(active.isNotEmpty()){
                    val count=if(steady.isEmpty())active.size else active.size*4/steady.size
                    val work=active.first().n("seconds")
                    hint(if(steady.isEmpty())"Чередуй три движения. Всего $count ускорений." else "После каждой связки — $count ускорений. Чередуй три движения.")
                    hint("$work с быстро · ${group.first{it.b("recover")}.n("seconds")} с шагом")
                }
                val compact=if(active.isEmpty() && steady.isEmpty())group else
                    steady.take(4)+active.take(3)+group.filter{it.b("recover")}.take(1)
                for(x in compact){
                    val move=x.s("move")
                    val n=x.n("sets")
                    val dose=when{
                        x.b("paired")->"${n/2} × ${goal(x)} на бок"
                        x.b("sides")->"${n/2} × ${goal(x)} на сторону"
                        n>1->"$n × ${goal(x)}"+if(x.b("each"))" на сторону" else ""
                        else->goal(x)+if(x.b("each"))" на сторону" else ""
                    }
                    val rest=if(x.n("rest")>0)" · отдых ${x.n("rest")} с" else ""
                    val load=if(x.n("kg")>0)" · +${x.n("kg")} кг" else ""
                    menuRow(x.s("name").substringBefore(" · "),sub=true,subtitle=dose+load+rest){
                        go(true){exercise(move,x)}
                    }
                }
            }
        }
        return
    }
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
private fun MainActivity.exercise(k:String,item:Obj?=null){
    questBar(k)
    val a=store.atlas.arr(k)
    panel{
        val key=item?.let{poseKey(it)}?:k
        if(hasStart(key)){
            val line=row()
            val side=dp(158)
            line.put(poseIcon(key,true).apply{contentDescription="Старт · $key"},h=side,stretch=true)
            line.put(arrow(),dp(20),dp(20))
            line.put(poseIcon(key).apply{contentDescription="Силуэт · $key"},h=side,stretch=true)
            attach(line,-2)
        }else attach(poseIcon(key).apply{contentDescription="Силуэт · $key"},dp(180))
        head(a.getString(1))
        if(item!=null)text(item.s("name").substringAfter(" · ",""),15,accent,true)
    }
    box{
        text(a.getString(2),15)
        hint(a.getString(3))
    }
    if(k=="Подтягивания")menuRow("Как добавить вес","ui_chart"){go(true){guide()}}
    if(k=="Отжимания от пола")menuRow("Замена · жим резины"){go(true){exercise("Жим резины")}}
    if(a.getInt(0)>=0)Sections(this).add("Схема мышц"){image(resources.getIdentifier("move"+a.getInt(0),"drawable",packageName))}
}
fun MainActivity.signal(){
    runCatching{
        val tone=ToneGenerator(android.media.AudioManager.STREAM_MUSIC,85)
        tone.startTone(ToneGenerator.TONE_PROP_ACK,650)
        android.os.Handler(Looper.getMainLooper()).postDelayed({tone.release()},900)
    }
    runCatching{getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(350,-1))}
}
// 0 = ready, -1 = timed set finished, -2 = explicitly deferred.
// Keep the type of interval (rest, movement or recovery) and its precise remainder.
fun Obj.deferTimer(now:Long):Boolean{
    val end=optLong("end")
    if(end<=0L || b("workout") || b("sick"))return false
    put("remainingMs",maxOf(1L,end-now)).put("end",-2L)
    return true
}
fun Obj.resumeTimer(now:Long):Boolean{
    if(optLong("end")!=-2L || !has("remainingMs"))return false
    put("end",now+optLong("remainingMs").coerceAtLeast(1L))
    remove("remainingMs")
    return true
}
fun MainActivity.sessionScreen(){
    trainerActive()
    if(day.resumeTimer(System.currentTimeMillis()))store.save()
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    val plan=store.plan!!
    if(plan.chapter && !day.engaged()){
        day.put("pullKg",p.n("pullKg")).put("rowKg",p.optInt("rowKg",4)).put("bridgeKg",p.optInt("bridgeKg",2))
        store.save()
    }else if(plan.built && day.n("done")==0 && day.optLong("end")==0L){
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
            if(plan.chapter && !x.b("warm")){
                val phase=when{
                    x.b("fast")->" · УСКОРЕНИЕ"
                    x.b("recover")->" · Легко"
                    x.b("steady")->" · Ровно"
                    else->""
                }
                if(x.b("fast")){
                    val label=words("↑  УСКОРЕНИЕ",15,surface,true)
                    label.gravity=android.view.Gravity.CENTER
                    label.background=bg(accent,10)
                    attach(label,dp(34));space(6)
                }else if(x.s("section")=="Резина" && all.getOrNull(i+1)?.s("section")=="Финиш")hint("После подхода сними резину")
                else text(x.s("section")+phase,13,accent,true)
            }
            val line=this@sessionScreen.row()
            val copy=android.widget.LinearLayout(this).apply{orientation=android.widget.LinearLayout.VERTICAL}
            inside(copy){
                if(plan.built && !plan.chapter && x.s("move")=="Присед к стулу"){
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
            if(plan.built)clickCard(pose){go(true){exercise(x.s("move"),if(plan.chapter)x else null)}}
            val side=dp(if(resources.configuration.screenWidthDp<350)78 else 100)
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
            val dose=if(x.s("move")==CORE)"${x.n("reps")} на ногу · подход $ordinal/${x.n("sets")}" else if(plan.chapter && x.n("sets")==1)goal(x) else "Подход $ordinal из ${x.n("sets")} · "+goal(x)
            head(dose)
            if(x.b("sides") && key !in listOf("Баланс на одной ноге","Передняя поверхность бедра","Грудные мышцы"))
                hint(if(ordinal%2==1)"Левая сторона" else "Правая сторона")
            if(key=="Баланс на одной ноге")hint(if(ordinal%2==1)"На левой ноге" else "На правой ноге")
            if(key=="Передняя поверхность бедра")hint(if(ordinal%2==1)"Левая нога сзади" else "Правая нога сзади")
            if(key=="Грудные мышцы")hint(if(ordinal%2==1)"Левая рука у стены" else "Правая рука у стены")
        }
        fun setTimer(value:Long){if(!plan.chapter && x.b("warm"))day.put("warm20",true);day.put("end",value).put("rest",false);store.save();render()}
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
                if(!rest && plan.chapter && x.b("chain") && i<all.lastIndex)
                    hint((if(all[i+1].b("fast"))"Далее ускорение · " else "Далее · ")+all[i+1].s("name").substringBefore(" · "))
                button(if(rest)"Закончить отдых" else "Сбросить таймер подхода"){setTimer(0)}
            }
            end==0L && x.has("seconds")->button("Запустить таймер подхода",true){setTimer(System.currentTimeMillis()+1000L*x.n("seconds"))}
            else->button("Подход выполнен",true){
                store.advance(i);store.save()
                if(day.b("workout")){back();refreshUsage()}else render()
            }
        }
    }
    if(plan.chapter && x.s("move")=="Подтягивания" && x.n("kg")>0){
        button("Продолжить без рюкзака"){
            day.put("pullKg",0).put("dropPack",true)
            store.save();render()
        }
    }
    if(!rest && x.b("fast") && end>0 && plan.chapter && !plan.legacyDay(store.offset(plan))){
        button("Перейти на шаг"){
            day.put("done",i+1).put("end",System.currentTimeMillis()+30000L);store.save();render()
        }
    }
    if(!rest && x.s("name").startsWith("Заминка ·")){
        button("Пропустить ходьбу"){
            store.advance(i,true);store.save()
            if(day.b("workout")){back();refreshUsage()}else render()
        }
    }
    hint("При боли остановись.")
    if(plan.built && (plan.chapter || !x.b("warm") || i==0))menuRow("Техника и мышцы","glyph1"){go(true){exercise(x.s("move"),if(plan.chapter)x else null)}}
    menuRow("Сегодня по плану","ui_list"){openSheet(plan,row,store.date,day)}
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
