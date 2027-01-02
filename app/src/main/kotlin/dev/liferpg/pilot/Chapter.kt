package dev.liferpg.pilot

// The schedule is a prescription, not a record of what the athlete lifted.
const val CHAPTER_DAYS = 56
const val CHAPTER_TITLE = "Глава 1 · Сила и выносливость"
data class Week(
    val level:String, val effort:Int, val reserve:Int,
    val pullSets:Int, val pull:Int, val technique:Int,
    val squat:Int, val press:Int, val split:Int, val row:Int, val bridge:Int,
    val calves:Int, val hold:Int, val side:Int, val work:Int, val theme:String
)
val chapterWeeks=listOf(
    // effort, reserve, weighted sets/reps, bodyweight, squat, press, split, row, bridge, calves, holds, interval
    Week("Лёгкая",  5,4, 3,3,5, 10, 9, 7, 8,10,15,30,20,25,"Подбери сопротивление. Запиши чистые повторы первого подхода и запас."),
    Week("Лёгкая",  6,4, 3,4,5, 11,10, 8, 8,11,16,30,20,30,"Сохрани вес. Прибавь повторы, сохраняя скорость и амплитуду."),
    Week("Средняя", 6,3, 3,5,6, 12,10, 8, 9,12,17,35,25,35,"Добавь время под нагрузкой. На последних повторах сохраняй ровный темп."),
    Week("Средняя", 7,3, 4,4,6, 12,11, 9, 9,12,18,35,25,40,"Четвёртый подход на турнике. Сократи серию при раскачке."),
    Week("Средняя", 7,3, 4,5,7, 13,11, 9,10,13,18,40,30,45,"Доведи тягу до десяти на руку. В кругах держи одинаковый темп."),
    Week("Средняя", 7,3, 4,5,7, 14,12,10,10,14,19,40,30,50,"Закрепи объём, чуть удлини быстрые отрезки. Оставь вес прежним."),
    Week("Разгрузка",5,4,2,4,4,  9, 8, 6, 8,10,12,25,15,20,"Сними груз, сократи подходы. Ускорения замени спокойным шагом."),
    Week("Тяжёлая", 8,2, 4,6,8, 14,12,10,10,14,20,45,35,55,"Повтори условия первой недели. Запиши фактические повторы, вес, запас и ощущения. До отказа не иди.")
)
fun chapterPlan(start:String)=Obj().put("annual",1).put("chapter",1).put("title",CHAPTER_TITLE).put("start",start)
val Obj.chapter get()=built && n("chapter")==1
fun Obj.engaged()=n("done")>0 || optLong("end")!=0L || b("workout")
fun chapterStart(date:String,d:Obj)=java.time.LocalDate.parse(date)
    .plusDays(if(d.engaged() || d.b("sick"))1L else 0L).toString()

private const val PULL="Подтягивания"
private const val BAND="Разведение резины"
private const val PRESS="Отжимания от пола"
private const val BAND_PRESS="Жим резины"
private const val CHAIR="Присед к стулу"
private const val ROW="Тяга рюкзака с опорой"
private const val BRIDGE="Ягодичный мост"
private const val CALF="Подъём на носки у опоры"
private const val PLANK="Планка на предплечьях"
private const val SIDE="Боковая планка на предплечье"
private const val KNEE="Колени к ладоням"
private const val STEP="Приставной шаг"
private const val BOX="Бокс с шагом"
private const val MARCH="Ходьба на месте"

fun Obj.addChapterAtlas(){
    fun card(name:String,muscles:String,how:String,tip:String){
        put(name,Arr(listOf(-1,muscles,how,tip)))
    }
    card(PRESS,"Грудь, трицепсы, плечи","Опора под плечами или чуть шире. Удерживай корпус прямым. Сгибай локти по диагонали назад, затем оттолкнись всем телом.","Можно с колен. При ограничении движения кисти выбери жим резины с прямым запястьем. При боли остановись.")
    card(BAND_PRESS,"Грудь, трицепсы, плечи","Проведи середину целой резины за спиной ниже лопаток. Держи концы у груди. На выдохе плавно выжми руки вперёд. Медленно вернись.","Резина не должна скользить к шее. Уменьши натяжение, если не удерживаешь кисти прямо.")
    card(BAND,"Задняя часть плеч, мышцы между лопатками","Возьми лёгкую резину обеими руками шире плеч. Держи перед грудью, локти мягкие. Плавно разведи руки, сведи лопатки и вернись без рывка.","Проверь целостность резины. Для облегчения возьмись шире.")
    card(BOX,"Плечи, руки, ноги и корпус","Шагай на месте. С каждым шагом вытягивай перед грудью противоположную руку. Верни кулак к плечу. Держи кисть ровно.","Не запирай локти, не скручивай поясницу. Для облегчения просто шагай.")
    card(KNEE,"Бёдра, живот, мышцы таза","Поднимай колено к противоположной ладони. Оставайся прямо, не тяни голову к колену. Верни стопу на пол и смени ногу.","Уменьши высоту подъёма или перейди на шаг.")
    card(STEP,"Ягодичные, бёдра, икры","Сделай шаг в сторону. Подтяни вторую ногу. Повтори и перемени направление. Держи колени мягкими.","Чем короче шаг, тем легче. Без скрещивания ног и прыжков.")
    card(MARCH,"Бёдра, ягодичные и голени","Шагай на месте, перекатывая стопы. Двигай руками в такт, наращивай темп постепенно.","Восстанови дыхание спокойной ходьбой.")
    card("Шаг назад","Передняя поверхность бедра и плечи","Сделай короткий шаг назад. Потянись вверх одноимённой рукой, удержи таз ровно. Вернись и поменяй сторону.","Для равновесия держись другой рукой за стул.")
    card("Пятки вперёд","Голени, задняя поверхность бедра","Поочерёдно выставляй ногу на пятку носком вверх. Опорное колено чуть согнуто.","Начни с коротких шагов.")
    card("Плечи круги","Плечевой пояс","Плавно подними плечи, отведи назад, опусти и верни вперёд. Поменяй направление.","Работай в удобной амплитуде.")
    card("Лопатки","Верх спины и грудь","Потянись вперёд обеими руками. Подтяни локти к бокам, мягко сведи лопатки.","Не поднимай плечи к ушам.")
    card("Голеностоп","Голени и стопы","У опоры сделай короткий шаг. Плавно веди переднее колено над носком, не отрывая пятку. Вернись и поменяй ноги.","Амплитуда небольшая.")
    card("Полуприсед","Бёдра и ягодицы","Отводи таз назад. Согни колени в направлении носков и встань через всю стопу.","Начни неглубоко.")
    card("Бодрый шаг","Бёдра и голени","Иди на месте, постепенно увеличивая частоту шага. Работай согнутыми руками.","Не задерживай дыхание.")
}

fun chapterSummary(w:Int,pack:Int):String {
    val v=chapterWeeks[w]
    val kg=if(w==6)0 else pack
    return listOf(v.theme,
        "Усилие до ${v.effort}/10 · запас от ${v.reserve} повт.",
        "Турник · ${v.pullSets} × ${v.pull+if(kg==0 && w!=6)2 else 0} · "+if(kg>0)"+$kg кг" else "свой вес",
        "Второй день на турнике · ${if(w==6)2 else 3} × ${v.technique} без груза",
        "Присед · ${if(w==6)2 else 3} × ${v.squat}",
        "Тяга · ${if(w==6)2 else 3} × ${v.row} на руку",
        if(w==6)"Ровная ходьба без ускорений" else "Интервалы · ${v.work} с быстро / ${90-v.work} с легко"
    ).joinToString("\n\n")
}

fun chapterDay(index:Int,gentle:Boolean,weights:Obj):Obj{
    require(index in 0 until CHAPTER_DAYS)
    val week=index/7
    val day=index%7
    val titles=listOf("Турник и ноги","Кардио и баланс","Тяга и жим","Восстановление","Силовые круги","Интервалы","Отдых")
    val result=Obj().put("title",titles[day]).put("adjusted",Arr())
    if(day==3 || day==6)return result.put("note","Свободный день. Прогулка по самочувствию.")
    val reduced=gentle || week==6
    val v=chapterWeeks[if(gentle)6 else week]
    val sets=if(gentle)1 else if(reduced)2 else 3
    val pairs=if(reduced)1 else 2
    val pullKg=if(reduced)0 else weights.n("pullKg").coerceIn(0,5)
    val rowKg=if(reduced)0 else weights.optInt("rowKg",4)
    val hipKg=if(reduced)0 else weights.optInt("bridgeKg",2)
    val focus=when(day){
        0->"Начни с турника. Подходы с грузом только при уверенной технике. Отдыхай минимум две минуты, при необходимости дольше."
        1->"Держи ровный ритм. Ты можешь говорить фразами. После ходьбы поработай над равновесием."
        2->"Сначала тяга и разножка, затем жим и задняя цепь. На каждую сторону сделай одинаковое число повторов."
        4->"Турник без груза, затем ${listOf("","один круг","два круга","три круга")[sets]}. Запиши первый подход подтягиваний в дневник."
        else->if(reduced)"Всё занятие в разговорном темпе." else "Чередуй быстрый отрезок и спокойный шаг. Не восстановилось дыхание — пропусти ускорение."
    }
    val target=when(day){
        1->"Разговорный темп. Дыши ровно."
        5->"Усилие до ${v.effort}/10 на быстрых отрезках."
        else->"Усилие до ${v.effort}/10. Запас от ${v.reserve} повторов."
    }
    result.put("note","$target\n\n$focus\n\n${v.theme}")
    val items=mutableListOf<Obj>()
    var section="Разминка"
    fun move(title:String,cue:String,key:String=title)=Obj().put("name","$title · $cue")
        .put("move",key).put("section",section).put("sets",1).put("rest",0).also{items.add(it)}
    fun timed(name:String,seconds:Int,cue:String,key:String=name,n:Int=1,rest:Int=0)=
        move(name,cue,key).put("sets",n).put("seconds",seconds).put("rest",rest)
    fun reps(name:String,n:Int,count:Int,cue:String,rest:Int=45)=
        move(name,cue).put("sets",n).put("reps",count).put("rest",rest)
    fun flow(block:()->Unit){
        val first=items.size
        block()
        for(i in first until items.lastIndex)items[i].put("chain",true)
    }
    fun prep(key:String,cue:String,pose:String=key){
        timed(key,60,cue,pose).put("warm",true)
    }
    flow{
        prep(MARCH,"Начни с мягкого шага. Подключи руки и плавно ускорься.")
        prep(STEP,"Два шага вправо, два влево. Разводи руки до высоты плеч.")
        prep("Пятки вперёд","Выставляй пятки по очереди, тяни носок к себе. Опорное колено мягкое.")
        prep("Круги плечами","Шагай. По пять кругов вперёд и назад. Разожми пальцы, плавно поверни предплечья.","Плечи круги")
        prep("Лопатки","Поочерёдно тяни руки вперёд и локти назад, мягко раскрывая грудь.")
        prep("Голеностоп","У стула плавно веди колено вперёд над стопой. Пятка на полу. Меняй ноги.")
        prep("Шаг назад","Чередуй короткие шаги назад с подъёмом руки на той же стороне. Не прогибай спину.")
        prep("Полуприсед","Отводи таз назад и неглубоко приседай. На подъёме вытяни руки вперёд.")
        prep(KNEE,"Касайся коленом противоположной ладони. Постепенно прибавь темп.")
        when(day){
            0,4->prep("Разогрев на турнике","Сделай 2 лёгких подтягивания без груза и рывков. Остаток минуты отдыхай.",PULL)
            2->prep(BAND,"6–8 раз плавно разведи лёгкую резину у груди. Закончи минуту шагом.")
            else->prep("Бодрый шаг","Увеличь частоту шага, помогай руками. Сохрани ровное дыхание.")
        }
    }
    section="Сила"
    fun row(n:Int,rest:Int=45){
        reps(ROW,n,v.row,if(rowKg==0)"Без груза. Веди локоть к тазу и своди лопатки. На каждую руку."
            else "$rowKg кг на каждую руку. Опора предплечьем на устойчивый стол. Тяни локоть к тазу.",rest).put("each",true)
    }
    fun bridge(n:Int,rest:Int=45){
        val cue=if(hipKg>0)"Придерживай рюкзак $hipKg кг на тазу." else "Без груза."
        reps(BRIDGE,n,v.bridge,"$cue Подними таз без прогиба, пауза 1 с.",rest).put("kg",hipKg)
    }
    fun squat(n:Int,rest:Int=45){
        reps(CHAIR,n,v.squat,"Стул зафиксирован. Отведи таз назад, коснись сиденья за 2–3 с и встань.",rest)
    }
    fun press(n:Int,rest:Int=45){
        reps(PRESS,n,v.press,"Грудь и таз двигаются вместе. Только удобная опора для кистей. Замена — жим резины.",rest)
    }
    fun calf(n:Int){
        reps(CALF,n,v.calves,"Придерживайся за стул. Пауза вверху, опускай пятки 3 с.",30)
    }
    fun pull(technique:Boolean){
        val kg=if(technique)0 else pullKg
        val count=if(technique)v.technique else v.pull+if(kg==0 && !reduced && !weights.b("dropPack"))2 else 0
        val cue=if(kg>0)"Рюкзак +$kg кг. Затяни обе лямки, закрепи груз высоко и плотно." else "Свой вес."
        reps(PULL,if(gentle)1 else if(technique)sets else v.pullSets,count,
            "$cue Локти вниз, без раскачки. Плавно опустись.",120).put("kg",kg)
    }
    fun slow(s:Int)=timed("Спокойная ходьба",s,"Шагай на месте. Расслабь руки и восстанови дыхание.",MARCH).put("recover",true)
    fun aerobic(rounds:Int,seconds:Int){
        val cues=listOf(MARCH to "Энергично шагай на месте, двигай согнутыми руками.",
            STEP to "Два шага в каждую сторону. Мягко согни колени, подключи руки.",
            BOX to "На каждый шаг плавно выпрямляй противоположную руку, локоть мягкий.",
            KNEE to "Поднимай колени по очереди к ладоням. Сохраняй прямой корпус.")
        repeat(rounds){
            for((name,cue) in cues)timed(name,seconds,cue).put("steady",true)
        }
    }
    fun intervals(rounds:Int){
        repeat(rounds){i->
            val (key,cue)=when(i%3){
                0->KNEE to "Чаще поднимай колени к ладоням, без прыжков."
                1->STEP to "Ускорь шаг из стороны в сторону. Сохрани мягкие колени."
                else->BOX to "Частые шаги с короткими ударами вперёд. Локти слегка согнуты."
            }
            timed(key,v.work,cue).put("fast",true)
            slow(90-v.work)
        }
    }
    when(day){
        0->{
            pull(false)
            squat(sets)
            press(sets)
            bridge(sets)
            calf(pairs)
            timed(SIDE,v.side,"Локоть под плечом. Подними таз. Выпрямись в линию от головы до стоп или колен.",n=2*pairs,rest=15).put("paired",true)
            reps("Опускание пятки лёжа",pairs,if(reduced)7 else v.row+2,"На каждую ногу. Опускай пятку 3 с, задержи над полом на 1 с. Поясница неподвижна.",30).put("each",true)
        }
        1->{
            section="Ровный темп"
            flow{aerobic(if(gentle)2 else 5,if(reduced)90 else if(week<2)110 else 120)}
            section="Баланс"
            timed("Баланс на одной ноге",v.hold,"Приподними одну стопу рядом со стулом. Держи таз ровно.",n=2*pairs,rest=15).put("sides",true)
            timed("Удержание на носках",v.hold,"Держись за стул. Подними обе пятки и удерживай без покачивания.",n=pairs,rest=30)
        }
        2->{
            row(sets)
            reps("Присед в разножке",sets,v.split,"Стопы врозь, одна впереди. Держись за спинку стула, опускай таз вниз. На каждую ногу.").put("each",true)
            reps(BAND_PRESS,sets,v.press+1,"Резина за спиной ниже плеч. Выпрями обе руки перед грудью. Кисти ровно.")
            reps("Мост с упором на пятки",sets,v.bridge,"Пятки чуть дальше от таза. Подними таз без прогиба и мягко опусти.")
            reps(BAND,pairs,v.press+3,"Прямые руки перед грудью. Разведи резину в стороны, опусти плечи.",30)
            timed("Полуприсед у стены",v.hold,"Спина у стены, стопы чуть впереди. Удерживай комфортную глубину.",n=pairs,rest=30)
            calf(pairs)
            timed(PLANK,v.hold+5,"Локти под плечами. Тело в линию, дыши ровно.",n=pairs,rest=30)
        }
        4->{
            pull(true)
            repeat(sets){i->
                section="Круг ${i+1}"
                squat(1,30);press(1,30);row(1,30);bridge(1,30);calf(1)
                timed(PLANK,v.hold,"Опора на предплечья. Удерживай прямую линию корпуса.",rest=45)
            }
        }
        5->{
            section=if(reduced)"Ровный темп" else "Интервалы"
            flow{
                if(reduced)aerobic(if(gentle)2 else 4,120)
                else repeat(3){
                    aerobic(1,100)
                    intervals(5)
                }
            }
        }
    }
    if(day==0 || day==2 || day==4){
        section="Финиш"
        flow{
            if(reduced)aerobic(1,if(gentle)60 else 120)
            else intervals(if(week<3)8 else 7)
        }
    }
    section="Заминка"
    timed("Заминка",180,"Ходьба на месте. Постепенно замедляй шаг до спокойного дыхания.",MARCH)
    fun stretch(key:String,cue:String){
        timed(key,30,cue,n=2).put("sides",true)
    }
    stretch("Икры у стены","Отставь ногу назад, пятку прижми к полу. Наклонись к стене.")
    stretch("Передняя поверхность бедра","У опоры сделай короткий шаг назад. Согни переднее колено. Таз чуть вперёд до натяжения спереди на задней ноге.")
    if(day==0 || day==2 || day==4)stretch("Грудные мышцы","Предплечье на стене, локоть ниже плеча. Чуть поверни грудь от стены.")
    else stretch("Плечи","Прижми прямую руку поперёк груди, придерживая выше локтя.")
    stretch("Задняя поверхность бедра","Ляг, обхвати бедро сзади. Мягко разогни колено до лёгкого натяжения.")
    return result.put("adjusted",Arr(items)).put("minutes",annualMinutes(items))
}
