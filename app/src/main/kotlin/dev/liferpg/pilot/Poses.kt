package dev.liferpg.pilot

import android.graphics.*
import android.view.View

// Side or front view on a 96-unit grid. Head, torso, limbs, equipment and motion.
private data class Pose(val head:String,val body:String,val limbs:String,val support:String="",val arrow:String="")
private val upright="48 27 48 53"
private val feet="44 53 38 87 32 87|52 53 58 87 64 87"
private val lying="23 80 50 80"
private val wall="86 13 86 89"
private val chair="10 25 12 54 46 54|13 54 11 89|42 54 44 89"
private val raise=Pose("43 12","43 26 43 50","43 27 60 39 80 35|43 50 41 80 52 88","80 34 80 89","22 78 22 58")
private val walk=Pose("49 12","47 26 44 51","46 28 31 39 23 54|47 28 60 42 73 32|44 51 35 71 19 83 26 87|44 51 63 65 68 86 77 86","","68 16 84 16")
private val split=Pose("47 13","46 27 44 51","46 28 65 40 84 37|44 51 64 59 64 86 74 86|44 51 32 75 12 81 18 88",wall,"15 35 15 57")
private val shoulders=Pose("48 12",upright,feet+"|48 27 34 30 28 51|48 27 62 30 68 51","", "29 16 17 20 15 33 23 38")
private val squat=Pose("51 14","45 28 30 52","45 28 83 28|30 52 62 55 56 86 70 86","","27 18 14 39")
private val pull=Pose("48 17","48 31 48 56","48 32 26 42 23 15|48 32 70 42 73 15|45 56 41 84 35 86|51 56 55 84 61 86","10 14 86 14","83 60 83 36")
private val incline=Pose("74 23","63 32 42 52","42 52 13 83 22 87|63 32 56 49 73 54","64 59 87 59 87 89","36 21 47 32")
private val poses=mapOf(
    "Отжимания на упорах" to Pose("82 43","69 47 42 55","42 55 10 66 14 76|69 47 52 62 69 70","58 78 58 74 80 74 80 78|4 79 90 79","47 16 47 36"),
    "Тяга рюкзака с опорой" to Pose("69 17","58 26 33 50","33 50 41 66 30 86 40 86|57 26 71 49 88 49|56 28 33 27 46 45","66 53 91 53 91 88|44 48 50 48 55 62 44 62 44 48","19 49 19 26"),
    "Ягодичный мост" to Pose("12 73","25 74 48 59","24 75 48 77|48 59 66 47 75 77 86 77","5 82 91 82","44 45 44 24"),
    "Подъём на носки у опоры" to raise,
    "Полуприсед у стены" to Pose("25 15","23 29 23 54","23 30 63 30|23 54 51 63 58 86 71 86","15 6 15 90","78 35 78 56"),
    "Опускание пятки лёжа" to Pose("10 78",lying,"22 81 42 85|50 80 50 48 79 48 81 41|50 80 68 59 81 81 89 76","","87 51 87 67"),
    "Боковая планка на предплечье" to Pose("17 37","25 50 52 65","25 51 25 77 8 77|25 51 49 46 53 63|52 65 76 77 88 59","4 82 90 82","64 48 64 27"),
    "Подтягивания" to pull,
    "Присед в разножке" to split,
    "Жим бутылок лёжа" to Pose("11 77",lying,"50 80 66 58 78 82 88 82|23 78 23 36|31 77 38 36","15 30 30 30|33 30 46 30","55 45 55 21"),
    "Мост с упором на пятки" to Pose("11 74","24 75 48 62","23 77 44 78|48 62 65 53 83 78 90 69","4 83 91 83","44 47 44 25"),
    "Разведение рук с лёгкими бутылками" to Pose("48 12",upright,feet+"|48 28 28 30 10 36|48 28 68 30 86 36","7 31 12 42|89 31 84 42","23 61 14 48|73 61 82 48"),
    "Удержание на носках" to raise.copy(arrow="",support=raise.support+"|30 89 56 89"),
    "Подъём на носки сидя" to Pose("25 12","24 26 24 47","24 47 56 49 55 80 68 88|25 27 37 40 49 42",chair,"77 75 77 57"),
    "Баланс на одной ноге" to Pose("48 12",upright,"48 27 66 36 85 33|48 27 28 38 37 49|48 53 50 87 58 87|48 53 29 67 34 79 26 79",wall,"15 81 15 66"),
    "Планка на предплечьях" to Pose("80 46","66 49 41 58","41 58 9 70 13 79|66 49 66 78 86 78","4 83 92 83"),
    "Икры у стены" to Pose("67 14","60 27 43 52","60 27 84 29|43 52 61 64 57 86 67 86|43 52 10 86 21 86",wall,"15 49 15 68"),
    "Передняя поверхность бедра" to split.copy(arrow="12 39 32 39"),
    "Грудные мышцы" to Pose("48 13",upright,feet+"|48 28 27 39 36 52|48 28 79 34 79 11",wall,"31 13 13 24"),
    "Задняя поверхность бедра" to Pose("10 77",lying,"50 80 54 49 72 20 80 22|50 80 87 82|22 78 27 57 53 54","","82 49 83 30"),
    "Ягодицы лёжа" to Pose("10 77",lying,"50 80 61 45 86 56|50 80 39 36 69 48|22 78 29 55 56 56","","79 35 58 27"),
    "Плечи" to Pose("48 13",upright,feet+"|62 28 22 32|36 28 41 48 55 24","","30 20 13 20"),
    "Шаг" to walk,"Разминка" to shoulders,"Подготовка" to walk,
    "Ходьба на месте" to walk,"Бодрый шаг" to walk,
    "Пятки вперёд" to Pose("43 12","43 26 43 53","43 53 37 86 46 86|43 53 72 85 78 75|43 28 68 37|43 28 22 48","","66 65 78 55"),
    "Приставной шаг" to Pose("42 12","42 26 42 51","42 51 34 86 25 86|42 51 72 85 82 85|42 27 19 45|42 27 67 42","","58 17 81 17"),
    "Плечи круги" to shoulders,
    "Локти и кисти" to Pose("48 12",upright,feet+"|48 27 29 44 13 26|48 27 67 44 83 26","","14 16 27 22|82 16 69 22"),
    "Лопатки" to Pose("48 12",upright,feet+"|48 27 27 37 37 28|48 27 69 37 59 28","","7 26 22 26|89 26 74 26"),
    "Грудной отдел" to Pose("48 12",upright,feet+"|10 30 48 27 80 35","","68 16 87 23"),
    "Голеностоп" to split.copy(arrow="61 48 77 48"),
    "Икры" to raise,
    "Тазобедренные суставы" to Pose("48 12",upright,"48 28 83 34|48 28 28 42 40 48|48 53 52 87 61 87|48 53 16 76 8 74",wall,"32 84 14 84"),
    "Ягодицы и бёдра" to Pose("66 18","55 27 31 51","31 51 48 67 44 86 58 86|55 27 67 54","","32 35 10 35"),
    "Полуприсед" to squat,
    "Корпус" to Pose("48 12",upright,"48 53 51 87 61 87|48 53 22 51 20 73 13 73|57 28 25 46|39 27 17 31","","9 63 9 45"),
    "Руки и грудь" to squat.copy(head="44 12",body="44 26 44 53",limbs="44 26 83 26|44 53 38 87 49 87",arrow="61 14 83 14"),
    "Резинка" to Pose("37 12","37 26 37 53","37 26 19 39 50 43|37 53 24 87 34 87|37 53 52 86 63 86",wall+"|50 43 86 39","77 27 57 27"),
    "Наклон" to incline,
    "С опорой" to pull.copy(support=pull.support+"|29 90 69 90")
)

fun poseKey(item:Obj):String{
    val name=item.s("name")
    val title=name.substringBefore(" · ")
    if(item.b("warm"))return when(title){
        "Плечи"->"Плечи круги"
        "Подготовка"->"Шаг"
        else->title
    }
    if(item.s("move").isNotBlank())return item.s("move")
    return when{
        "ходьб" in name.lowercase()->"Шаг"
        "круги плечами" in name->"Разминка"
        name.startsWith("Тяга резинки")->"Резинка"
        name.startsWith("Подтягивания с опорой")->"С опорой"
        name.startsWith("Подтягивания")->"Подтягивания"
        name.startsWith("Отжимания") && ("возвышения" in name || "высокой" in name)->"Наклон"
        name.startsWith("Отжимания на упорах") || name.startsWith("Отжимания на устойчивых упорах")->"Отжимания на упорах"
        name.startsWith("Приседания до стула")->"Присед к стулу"
        name.startsWith("Приседания до удобной")->"Полуприсед"
        name.startsWith("Подъёмы на носки с опорой")->"Икры"
        name.startsWith("Выпады назад")->"Присед в разножке"
        name.startsWith("Ягодичный мост")->"Ягодичный мост"
        "опускай пятки" in name->"Опускание пятки лёжа"
        else->title
    }
}
fun hasPose(key:String)=key=="Присед к стулу" || poses.containsKey(key)

fun MainActivity.poseIcon(key:String):View{
    val pose=poses[key]?:return symbol("chair_squat")
    val brush=Paint(Paint.ANTI_ALIAS_FLAG).apply{
        color=accent;strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND
    }
    val head=pose.head.split(" ").map{it.toFloat()}
    fun lines(data:String,motion:Boolean=false)=Path().apply{
        for(part in data.split('|').filter{it.isNotBlank()}){
            val p=part.split(" ").map{it.toFloat()}
            moveTo(p[0],p[1])
            for(j in 2 until p.size step 2)lineTo(p[j],p[j+1])
            if(motion){
                val j=p.size-2
                val dx=p[j]-p[j-2];val dy=p[j+1]-p[j-1]
                val f=6f/kotlin.math.hypot(dx,dy)
                for(sign in listOf(-1,1)){
                    moveTo(p[j],p[j+1])
                    lineTo(p[j]-f*(dx+sign*dy),p[j+1]-f*(dy-sign*dx))
                }
            }
        }
    }
    val equipment=lines(pose.support);val body=lines(pose.body)
    val limbs=lines(pose.limbs);val motion=lines(pose.arrow,true)
    return object:View(this){
        override fun onDraw(canvas:Canvas){
            canvas.scale(width/96f,height/96f)
            fun draw(path:Path,size:Float,opacity:Int){
                brush.style=Paint.Style.STROKE;brush.strokeWidth=size;brush.alpha=opacity
                canvas.drawPath(path,brush)
            }
            draw(equipment,4f,155);draw(body,14f,255);draw(limbs,8f,255)
            brush.style=Paint.Style.FILL
            canvas.drawCircle(head[0],head[1],7.6f,brush)
            draw(motion,3f,180)
        }
    }
}
