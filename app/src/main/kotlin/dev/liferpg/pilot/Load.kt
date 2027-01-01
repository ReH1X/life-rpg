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
        val a=input("Тяга, кг",p.optInt("rowKg",4).toString())
        val b=input("Мост, кг",p.optInt("bridgeKg",2).toString())
        button("Сохранить",true){
            val row=a.num(99);val bridge=b.num(99)
            p.put("rowKg",row).put("bridgeKg",bridge)
            store.save();back()
        }
    }
}
