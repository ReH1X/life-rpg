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
    "Грудной отдел" to Pose("48 12",upright,feet+"|48 27 10 30|48 27 80 35","","68 16 87 23"),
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
    if(item.s("section").isNotEmpty() && item.s("move").isNotEmpty()){
        if(item.s("move")=="Подтягивания" && item.n("kg")>0)return "Подтягивания с рюкзаком"
        if(item.s("move")=="Ягодичный мост" && item.n("kg")>0)return "Ягодичный мост с рюкзаком"
        return item.s("move")
    }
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
private val straight=Pose("43 12","43 26 43 51","43 26 60 41 80 38|43 51 43 86 55 86")
private val highPlank=Pose("78 24","67 31 43 47","43 47 10 69 14 79|67 31 67 77 78 77","5 81 91 81","44 17 44 31")
private val lowBridge=Pose("12 73","25 75 49 75","25 75 48 78|49 75 66 50 78 77 87 77","4 82 92 82","42 54 42 32")
private val band=Pose("48 13",upright,feet+"|40 27 24 30 8 30|56 27 72 30 88 30","8 30 88 30","27 44 10 44|69 44 86 44")
private val hanging=Pose("48 32","48 44 48 62","40 44 31 31 22 17|56 44 65 31 74 17|44 62 41 75 41 89 35 91|52 62 55 75 55 89 61 91","9 16 87 16")
private val pullTop=Pose("48 10","48 22 48 40","40 22 26 38 22 17|56 22 70 38 74 17|44 40 41 53 41 67 35 69|52 40 55 53 55 67 61 69","9 16 87 16","84 61 84 39")
private val running=Pose("56 13","51 26 43 50","43 50 21 66 8 55 5 63|43 50 62 57 53 84 64 87|51 26 33 33 22 49|51 26 63 43 77 30","","73 15 89 15")
private val bandStep=Pose("48 15","48 29 48 52","43 52 28 65 21 85 12 86|53 52 68 65 75 85 84 86|40 29 27 42 46 36|56 29 69 42 50 36","31 60 65 60 65 64 31 64 31 60","63 17 81 17")
private val additions=mapOf(
    CORE to Pose("10 73","23 76 43 76","21 78 39 80|43 76 43 48 70 48 73 42|43 76 65 70 87 65 89 57","4 85 92 85","61 58 79 58"),
    LOOP to bandStep,
    RUN_BOX to running.copy(limbs="43 50 22 67 9 55 5 61|43 50 62 57 53 84 64 87|51 26 65 43 66 24|51 26 70 27 89 27"),
    QUICK to Pose("54 17","49 31 39 53","39 53 56 65 44 87 55 87|39 53 36 62 23 75 34 78|49 31 31 41 46 49|49 31 66 46 79 32","","18 54 18 67|68 78 68 65"),
    SKATE to Pose("62 19","54 33 41 54","41 54 31 66 10 82 18 88|41 54 65 64 57 86 69 86|54 33 33 35 15 43|54 33 68 44 64 59","","28 16 11 16"),
    JOG to running,CURL to running.copy(arrow="13 75 13 57"),

    "Подтягивания" to pullTop,
    "Подтягивания с рюкзаком" to pullTop,
    "Опускание пятки лёжа" to Pose("10 78",lying,"22 81 42 85|50 80 50 48 79 48 81 41|50 80 69 57 82 82 90 76","4 89 92 89","87 51 87 67"),
    "Ягодичный мост с рюкзаком" to Pose("12 73","25 74 48 59","24 75 33 60 46 51|48 59 66 47 75 77 86 77","5 82 91 82","44 36 44 15"),
    "Присед к стулу" to squat.copy(support=chair.replace("54","59")),
    "Колени к ладоням" to Pose("48 12",upright,"51 53 52 87 60 87|45 53 23 49 22 73 15 73|55 27 43 42 24 46|41 27 23 37 16 26","","9 65 9 48"),
    "Разведение резины" to band,
    "Жим резины" to straight.copy(limbs="43 27 64 28 83 28|43 51 37 86 48 86",support="36 28 80 32",arrow="60 15 82 15"),
    "Шаг назад" to Pose("48 19","47 32 46 53","47 32 55 19 58 5|47 32 30 44 42 50|46 53 23 86 33 86|46 53 59 63 58 86 69 86","","30 63 13 63"),
    "Бокс с шагом" to Pose("48 13","45 27 43 52","43 52 29 69 15 82 22 87|43 52 59 67 63 86 74 86|45 27 59 43 61 24|45 27 67 28 87 28","","67 15 85 15"),
    "Отжимания от пола" to Pose("81 52","68 55 43 61","43 61 10 70 14 80|68 55 50 62 64 78 75 78","4 82 91 82","44 23 44 45"),
    "Боковая планка на предплечье" to Pose("15 41","26 49 52 61","26 49 26 77 9 77|26 49 42 42 52 59|52 61 82 75 87 66","4 82 92 82","64 50 64 28"),
    "Тяга рюкзака с опорой" to Pose("70 17","59 25 33 47","33 47 43 64 34 85 46 85|59 25 76 46 89 46|57 26 33 29 45 45","67 50 92 50 92 89","18 50 18 27"),
    "Плечи" to Pose("48 13",upright,feet+"|57 27 36 33 18 31|39 27 41 46 53 27","","29 18 12 18")
)
private val starts=mapOf(
    CORE to Pose("10 73","23 76 43 76","21 78 39 80|43 76 43 48 70 48 73 42","4 85 92 85"),
    LOOP to bandStep.copy(limbs="43 52 36 65 32 85 24 86|53 52 60 65 64 85 72 86|40 29 27 42 46 36|56 29 69 42 50 36",support="37 60 59 60 59 64 37 64 37 60"),
    RUN_BOX to running,

    "Подтягивания" to hanging,
    "Подтягивания с рюкзаком" to hanging,
    "Присед к стулу" to straight.copy(support=chair.replace("54","59"),limbs="43 26 82 26|43 51 55 86 67 86"),
    "Отжимания от пола" to highPlank,
    "Ягодичный мост" to lowBridge,
    "Ягодичный мост с рюкзаком" to lowBridge.copy(limbs="25 75 34 63 48 65|49 75 66 50 78 77 87 77"),
    "Мост с упором на пятки" to lowBridge,
    "Тяга рюкзака с опорой" to additions.getValue("Тяга рюкзака с опорой").copy(limbs="33 47 43 64 34 85 46 85|59 25 76 46 89 46|57 26 57 43 57 59",arrow="24 44 24 23"),
    "Жим резины" to straight.copy(limbs="43 27 27 42 57 32|43 51 37 86 48 86",support="35 28 57 32",arrow="60 23 82 23"),
    "Разведение резины" to band.copy(limbs=feet+"|40 27 34 35 31 32|56 27 62 35 65 32",support="31 32 65 32"),
    "Присед в разножке" to straight.copy(limbs="43 26 63 33 83 35|43 51 20 85 28 88|43 51 60 85 70 85",support=wall),
    "Подъём на носки у опоры" to straight.copy(support="80 38 80 89"),
    "Полуприсед у стены" to straight.copy(head="25 12",body="23 26 23 51",limbs="23 28 63 28|23 51 48 86 60 86",support="15 6 15 90"),
    "Опускание пятки лёжа" to Pose("10 78",lying,"22 81 42 85|50 80 50 48 79 48 81 41","","87 51 87 67"),
    "Боковая планка на предплечье" to Pose("15 49","26 56 52 75","26 56 26 77 9 77|26 56 44 50 53 68|52 75 82 75 87 66","4 82 92 82","64 50 64 28")
)
fun hasStart(key:String)=key in starts
fun hasPose(key:String)=key in additions || key in poses

// Vector outlines in a common coordinate system. Layers are generated only once per view.
private data class Mark(val shape:Path,val width:Float,val tint:Int)
private data class Pt(val x:Float,val y:Float){
    operator fun plus(b:Pt)=Pt(x+b.x,y+b.y)
    operator fun minus(b:Pt)=Pt(x-b.x,y-b.y)
    operator fun times(t:Float)=Pt(t*x,t*y)
    fun normal():Pt {
        val n=kotlin.math.hypot(x,y).coerceAtLeast(.001f)
        return Pt(-y/n,x/n)
    }
    fun distance(b:Pt)=kotlin.math.hypot(x-b.x,y-b.y)
}
private fun String.points()=split(" ").chunked(2).map{Pt(it[0].toFloat(),it[1].toFloat())}
private fun Path.start(a:Pt)=moveTo(a.x,a.y)
private fun Path.to(a:Pt)=lineTo(a.x,a.y)
private fun Path.bend(a:Pt,b:Pt)=quadTo(a.x,a.y,b.x,b.y)

private fun silhouette(p:Pose,key:String,initial:Boolean):List<Mark> = buildList{
    val head=p.head.points().first()
    val (shoulder,hip)=p.body.points()
    val front=key.startsWith("Подтягивания") || p.body==upright || key in listOf("Приставной шаг","Баланс на одной ноге","Тазобедренные суставы")
    fun mark(width:Float=0f,tint:Int=100,make:Path.()->Unit){
        add(Mark(Path().apply(make),width,tint))
    }
    fun dot(a:Pt,r:Float,tone:Int)=mark(tint=tone){addCircle(a.x,a.y,r,Path.Direction.CW)}
    fun segment(a:Pt,b:Pt,width:Float,tint:Int)=mark(width,tint){start(a);to(b)}
    fun box(a:Pt,w:Float,h:Float,r:Float,tone:Int){
        mark(tint=tone){addRoundRect(a.x,a.y,a.x+w,a.y+h,r,r,Path.Direction.CW)}
    }
    fun contour(a:Pt,b:Pt,startWidth:Float,bulge:Float,endWidth:Float,tone:Int){
        val axis=b-a
        val edge=axis.normal()
        val mid=a+axis*.4f
        mark(tint=tone){
            start(a+edge*startWidth)
            bend(mid+edge*bulge,b+edge*endWidth)
            bend(b+axis*.12f,b-edge*endWidth)
            bend(mid-edge*(bulge*.85f),a-edge*startWidth)
            bend(a-axis*.22f,a+edge*startWidth)
            close()
        }
        dot(a,startWidth,tone)
        dot(b,endWidth,tone)
    }
    fun limb(line:List<Pt>,leg:Boolean,tone:Int){
        val a=line.first()
        val tip=if(leg && line.size>2 || line.size==4)line.lastIndex-1 else line.lastIndex
        val b=line[tip]
        val joint=if(tip==1)a+(b-a)*.51f else line[1]
        if(leg){
            contour(a,joint,4.7f,6f,3.05f,tone)
            contour(joint,b,3f,4.8f,1.9f,tone)
            if(tip<line.lastIndex)contour(b,line.last(),2.5f,3.1f,1.65f,tone)
        }else{
            contour(a,joint,3.75f,4.05f,2.4f,tone)
            contour(joint,b,2.35f,3.55f,1.65f,tone)
            if(tip<line.lastIndex)segment(b,line.last(),4f,tone)
            else dot(b,2.55f,tone)
        }
    }
    val lines=p.limbs.split('|').map{it.points()}
    val (legs,arms)=lines.partition{it.first().distance(hip)<it.first().distance(shoulder)}
    val strap=key==LOOP || key=="Жим резины" || key=="Разведение резины"
    fun equipment(){
        for(line in p.support.split('|').filter{it.isNotBlank()}){
            val points=line.points()
            mark(if(strap)1.9f else 3.25f,if(strap)70 else 50){
                start(points.first());points.drop(1).forEach{to(it)}
            }
        }
    }
    if(!strap)equipment()
    if(arms.size>1)limb(arms.first(),false,if(front)100 else 60)
    legs.forEachIndexed{i,line->limb(line,true,if(!front && i==0 && legs.size>1)60 else 100)}
    val width=if(front)9f else 6.7f
    val axis=hip-shoulder
    val norm=axis.normal()
    val waist=shoulder+axis*.76f
    segment(shoulder,head,6.6f,98)
    mark{
        start(shoulder+norm*width)
        bend(shoulder+axis*.32f+norm*(width+1f),waist+norm*5.7f)
        to(hip+norm*6.9f)
        bend(hip+axis*.37f,hip-norm*6.9f)
        to(waist-norm*5.7f)
        bend(shoulder+axis*.32f-norm*(width+1f),shoulder-norm*width)
        bend(shoulder-axis*.36f,shoulder+norm*width)
        close()
    }
    dot(hip,6.3f,100)
    dot(head,6.35f,100)
    if(!front && head.y<shoulder.y-5){
        mark{moveTo(head.x+1,head.y+1);lineTo(head.x+5.9f,head.y-.8f);lineTo(head.x+7.5f,head.y+2)
            lineTo(head.x+5.8f,head.y+2.5f);lineTo(head.x+5,head.y+6.6f);lineTo(head.x-1,head.y+5);close()}
    }
    if(arms.isNotEmpty())limb(arms.last(),false,if(!front && arms.size>1)86 else 100)
    if(strap)equipment()
    if(key=="Подтягивания с рюкзаком"){
        val a=shoulder+Pt(-7.3f,-1f)
        box(a,14.6f,18f,4f,30)
        box(a+Pt(1.5f,1.5f),11.6f,15f,3f,95)
        box(a+Pt(3f,9f),8.6f,5.5f,1.4f,43)
        segment(a+Pt(5f,5f),a+Pt(9.6f,5f),1.6f,25)
    }
    if(key=="Ягодичный мост с рюкзаком"){
        val a=hip+Pt(-7f,-13f)
        box(a,14f,10f,2f,58)
        box(a+Pt(2f,2f),10f,6f,1f,94)
    }
    if(key=="Тяга рюкзака с опорой"){
        val a=arms.last().last()
        mark(2.2f,85){start(a+Pt(-4f,6f));bend(a+Pt(0f,-4f),a+Pt(4f,6f))}
        box(a+Pt(-7f,4f),14f,14f,3f,85)
        box(a+Pt(-4f,10f),8f,5f,1.2f,32)
    }
    if(!initial)for(line in p.arrow.split('|').filter{it.isNotBlank()}){
        val points=line.points()
        val b=points.last()
        val edge=(b-points[points.lastIndex-1]).normal()
        val base=b+Pt(-edge.y,edge.x)*5f
        mark(2.7f,74){
            start(points.first());points.drop(1).forEach{to(it)}
            start(base+edge*4.4f);to(b);to(base-edge*4.4f)
        }
    }
}
fun MainActivity.poseIcon(key:String,initial:Boolean=false):View{
    val pose=(if(initial)starts[key] else null)?:additions[key]?:poses[key]?:return symbol("chair_squat")
    val layers=silhouette(pose,key,initial)
    val brush=Paint(Paint.ANTI_ALIAS_FLAG).apply{strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND}
    val palette=layers.map{mix(questFill,accent,it.tint/100f)}
    return object:View(this){
        override fun onDraw(canvas:Canvas){
            val side=minOf(width,height).toFloat()
            canvas.translate((width-side)/2,(height-side)/2)
            canvas.scale(side/96f,side/96f)
            for((i,m) in layers.withIndex()){
                brush.color=palette[i]
                brush.style=if(m.width==0f)Paint.Style.FILL else Paint.Style.STROKE
                brush.strokeWidth=m.width
                canvas.drawPath(m.shape,brush)
            }
        }
    }
}
