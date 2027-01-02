package dev.liferpg.pilot

fun revised(x:Obj,light:Boolean,weights:Obj):Obj{
    val y=Obj(x.toString())
    val move=y.s("move")
    val circuit=y.s("name").startsWith("Круг")
    val regular=!light && !circuit
    val n=y.n("reps")
    fun cue(t:String){y.put("name",y.s("name").substringBefore(move)+move+" · "+t)}
    fun kg(k:String,initial:Int)=if(light)0 else weights.optInt(k,initial)
    if(y.n("rest")>30)y.put("rest",if(regular && y.n("rest")>=90)45 else 30)
    when(move){
        "Присед к стулу","Отжимания на упорах"->if(regular){
            y.put("sets",maxOf(3,y.n("sets"))).put("reps",maxOf(10,n+2))
        }
        "Тяга рюкзака с опорой"->{
            if(!light)y.put("reps",(n+2).coerceIn(8,10))
            cue("${kg("rowKg",4)} кг · каждой рукой. Обопрись на стол, тяни локоть к тазу.")
        }
        "Ягодичный мост"->{
            if(!light)y.put("reps",maxOf(10,n))
            cue("${kg("bridgeKg",2)} кг на тазу. Удерживай рюкзак руками. Подними таз без прогиба, пауза 1 с.")
        }
        "Подъём на носки у опоры"->if(regular)y.put("reps",maxOf(15,n+4))
        "Полуприсед у стены"->if(regular)y.put("seconds",30)
        "Опускание пятки лёжа"->if(regular){
            y.put("reps",maxOf(10,n))
            cue("На каждую ногу. Опускай пятку 3 с, задержи над полом на 1 с. Поясница неподвижна.")
        }
        "Боковая планка на предплечье"->{
            y.put("sets",if(light)2 else 4).put("seconds",if(light)15 else 20).put("paired",true)
            cue("Локоть под плечом. Подними таз, выстрой тело в линию. Опора на стопы или согнутые колени.")
        }
        "Передняя поверхность бедра"->cue("Держись за стену. Одну ногу назад, согни переднее колено. Слегка подай таз вперёд до натяжения спереди у задней ноги. Не прогибайся.")
        "Грудные мышцы"->cue("Предплечье на стене, локоть чуть ниже плеча. Поверни грудь от стены до лёгкого натяжения в груди. Не дави рукой.")
    }
    return y
}
fun MainActivity.weights(){
    questBar("Вес рюкзака")
    box{
        hint("Общий вес с содержимым. Начни легче, если нужно. Оставляй 2–4 повтора в запасе. Ноль — без груза.")
        val pull=input("Подтягивания, кг",p.n("pullKg").toString())
        hint("0–5 кг. Первая проба — 1 кг только при уверенной технике. Проверь турник, лямки и фиксацию груза.")
        val a=input("Тяга, кг",p.optInt("rowKg",4).toString())
        val b=input("Мост, кг",p.optInt("bridgeKg",2).toString())
        button("Сохранить",true){
            val row=a.num(99);val bridge=b.num(99);val kg=pull.num(5)
            p.put("rowKg",row).put("bridgeKg",bridge).put("pullKg",kg)
            store.save();back()
        }
    }
}

// Seven phase-specific starting doses. One circuit entry represents one round.
// Timed unilateral moves store the number of pairs, not individual sides.
private data class Dose(val start:List<Int>,val sets:List<Int>,val increment:Int=1,val cap:Int=25)
private val mainSets=listOf(3,3,4,3,3,3,2)
private val supportSets=listOf(2,3,3,2,2,3,2)
private val two=List(7){2}
private val one=List(7){1}
private val programme=mapOf(
    "Присед к стулу" to Dose(listOf(10,11,7,12,10,9,10),mainSets),
    "Отжимания на упорах" to Dose(listOf(10,10,6,10,9,8,9),mainSets),
    "Тяга рюкзака с опорой" to Dose(listOf(8,8,8,8,8,8,8),supportSets,1,10),
    "Ягодичный мост" to Dose(listOf(10,11,8,12,10,10,10),supportSets),
    "Подъём на носки у опоры" to Dose(listOf(15,16,12,17,15,14,14),supportSets,2,22),
    "Полуприсед у стены" to Dose(listOf(30,35,30,40,30,35,25),two,5,50),
    "Опускание пятки лёжа" to Dose(listOf(10,10,8,10,9,10,8),two,1,13),
    "Боковая планка на предплечье" to Dose(listOf(20,25,25,30,25,30,20),two,5,40),
    "Подтягивания" to Dose(listOf(4,4,3,4,4,5,4),mainSets,1,7),
    "Присед в разножке" to Dose(listOf(7,8,6,9,8,8,7),supportSets),
    "Жим бутылок лёжа" to Dose(listOf(10,11,8,12,10,10,9),supportSets),
    "Мост с упором на пятки" to Dose(listOf(8,9,7,10,8,9,8),two),
    "Разведение рук с лёгкими бутылками" to Dose(listOf(8,10,8,11,9,10,8),two),
    "Удержание на носках" to Dose(listOf(25,30,25,35,30,35,25),two,5,45),
    "Подъём на носки сидя" to Dose(listOf(12,14,10,15,12,14,12),two,2,20),
    "Баланс на одной ноге" to Dose(listOf(30,35,30,35,30,35,25),two,5,45)
)
private val rounds=mapOf(
    "Присед к стулу" to Dose(listOf(9,10,8,9,8,9,8),one),
    "Отжимания на упорах" to Dose(listOf(7,8,6,7,6,7,6),one),
    "Тяга рюкзака с опорой" to Dose(List(7){8},one,1,10),
    "Ягодичный мост" to Dose(listOf(10,11,9,10,9,10,9),one),
    "Подъём на носки у опоры" to Dose(listOf(12,14,10,12,11,12,10),one,2,20),
    "Планка на предплечьях" to Dose(listOf(30,35,30,30,25,30,25),one,5,45)
)
fun annualDose(x:Obj,week:Int,easy:Boolean,weights:Obj):Obj{
    if(x.b("warm"))return x
    val phase=week/8
    val wave=week%4
    val deload=wave==3
    val light=easy || deload
    val y=revised(x,light,weights)
    val move=x.s("move")
    val circuit=x.s("name").startsWith("Круг")
    val dose=(if(circuit)rounds else programme)[move]?:return y
    val sides=move=="Боковая планка на предплечье" || move=="Баланс на одной ноге"
    val timed=x.has("seconds")
    val key=if(timed)"seconds" else "reps"
    val base=dose.start[phase]
    val rise=when{
        phase==6 && wave==2->0
        phase<6 && week%8>=4 && dose.cap>10->wave+1
        else->wave
    }
    val count=when{
        easy->minOf(x.n(key),maxOf(1,base*2/3))
        deload->maxOf(1,base*4/5)
        else->minOf(dose.cap,base+rise*dose.increment)
    }
    val sets=when{
        circuit->1
        easy->1
        deload->maxOf(1,dose.sets[phase]-1)
        else->dose.sets[phase]
    }
    y.put(key,count).put("sets",sets*(if(sides)2 else 1))
    if(move=="Опускание пятки лёжа" && !light)y.put("rest",30)
    if(!circuit && !light && (move=="Подтягивания" || phase==2))y.put("rest",45)
    if(light && move=="Подъём на носки сидя")y.put("name","$move · без рюкзака, плавно опусти пятки")
    if(move=="Подтягивания")y.put("name","$move · без рывков. При необходимости помогай ногами или замени тягой с опорой.")
    return y
}

fun annualMinutes(items:List<Obj>):Int{
    val seconds=items.sumOf{x->
        val both=x.b("each") || x.s("move") in listOf("Тяга рюкзака с опорой","Присед в разножке","Опускание пятки лёжа")
        val tempo=if(x.s("move") in listOf(CORE,"Опускание пятки лёжа"))5 else 4
        (x.n("seconds")+x.n("reps")*tempo*(if(both)2 else 1)+x.n("rest"))*x.n("sets")
    }-items.last().n("rest")
    return (seconds+30)/60
}

fun weeklySummary(week:Int,original:String):String{
    val first=listOf("Присед к стулу","Отжимания на упорах","Тяга рюкзака с опорой","Подтягивания","Присед в разножке","Жим бутылок лёжа")
    return first.joinToString("\n"){move->
        val item=annualDose(Obj().put("move",move).put("name",move).put("reps",1),week,false,Obj())
        "$move · ${item.n("sets")} × ${item.n("reps")}"
    }+"\n\n"+original.lines().drop(1).joinToString("\n")
}
