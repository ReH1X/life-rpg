package dev.liferpg.pilot

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.content.ContentValues
import org.json.JSONArray
import org.json.JSONObject
import java.time.*
import kotlin.math.*

typealias Obj = JSONObject
typealias Arr = JSONArray
val MSK: ZoneId = ZoneId.of("Europe/Moscow")
fun today() = LocalDate.now(MSK).toString()
fun Obj.keysList() = keys().asSequence().toList()
fun Obj.obj(k:String) = getJSONObject(k)
fun Obj.arr(k:String) = getJSONArray(k)
fun Obj.s(k:String) = optString(k,"")
fun Obj.n(k:String) = optInt(k,0)
fun Obj.b(k:String) = optBoolean(k,false)
fun Arr.ids() = (0 until length()).map { getString(it) }
fun Arr.rows() = (0 until length()).map { getJSONObject(it) }
fun Context.raw(name:String) = assets.open(name).bufferedReader().use { it.readText() }
fun duration(n:Int) = if(n<60) "$n мин" else "${n/60} ч ${n%60} мин"
const val CHESS = "life.skills.chess"
const val BOOK = "life.crafts.bookcraft"

const val SKILLS_PER_DAY=2
fun selectForDay(current:List<String>,id:String):List<String>{
    if(id in current)return current
    require(current.size<SKILLS_PER_DAY){"На сегодня уже выбрано два навыка"}
    return current+id
}
fun migrateSelection(day:Obj,legacy:List<String>,eligible:(String)->Boolean){
    if(day.has("selected"))return
    val earned=day.optJSONObject("screen_skills")?.keysList().orEmpty()
    val ids=(earned+legacy).distinct().filter(eligible).take(SKILLS_PER_DAY)
    day.put("selected",Arr(ids))
}

class Store(val ctx:Context){
    // Retain the Python edition's SQLite file, keys and unknown fields.
    private val db = SQLiteDatabase.openOrCreateDatabase(ctx.filesDir.resolve("python.db"), null)
    val awards=java.util.ArrayDeque<Unlock>()
    lateinit var progress:Progress
        private set
    val packs = linkedMapOf<String,Obj>()
    lateinit var profile:Obj
    lateinit var day:Obj
    var date = today()
    val dictionary by lazy { terms(ctx.raw("terms.txt")) }
    val home by lazy { Obj(ctx.raw("home.json")) }
    val atlas by lazy { Obj(ctx.raw("atlas.json")).apply { addChapterAtlas() } }
    val explanations by lazy { Obj(ctx.raw("explanations.json")) }
    val plan get() = profile.optJSONObject("block")
    val pins get() = day.arr("selected").ids()
    val read get() = day.obj("books").let { books -> books.keysList().sumOf { books.n(it) } }
    val goals get() = day.arr("goals")
    val base get() = profile.optInt("screen_base",180)
    init {
        db.execSQL("CREATE TABLE IF NOT EXISTS game (slot TEXT PRIMARY KEY, data TEXT NOT NULL)")
        db.rawQuery("SELECT slot,data FROM game",null).use { cursor ->
            while(cursor.moveToNext()){
                val key = cursor.getString(0)
                val data = Obj(cursor.getString(1))
                if(key=="profile") profile=data else packs[key]=data
            }
        }
        if(!::profile.isInitialized) profile=Obj("""{"name":"","theme":1,"days":{},"pins":[],"courses":{},"archives":[],"food":[3000,170,92,373],"connected":false}""")
        if(CODE in packs || LANG in packs)for(pack in Arr(ctx.raw("catalog.json")).rows()){
            val k=pack.s("id")
            val previous=packs[k]?:continue
            if(sameBaseCourse(previous,pack)){
                write(k,pack)
                packs[k]=pack
            }
        }
        rollover()
    }
    fun close()=db.close()
    fun state(k:String) = profile.obj("courses").obj(k)
    fun next(k:String):Obj? {
        val s=state(k)
        val qs=packs.getValue(k).obj("quests")
        return qs.keysList().asSequence().map { qs.obj(it) }.firstOrNull {
            !s.b("done:"+it.s("id")) && it.arr("after").ids().all { id->s.b("done:"+id) }
        }
    }
    fun hasPractice(k:String)=k==WRITING || next(k)!=null
    fun select(k:String){
        require(k in packs && hasPractice(k)){"Курс уже пройден"}
        val chosen=selectForDay(pins,k)
        state(k).put("active",true)
        day.put("selected",Arr(chosen))
        save()
    }
    fun started(k:String)=state(k).n("day:$date")>0 || day.optJSONObject("screen_skills")?.has(k)==true
    fun removeSelection(k:String){
        day.put("selected",Arr(pins-k))
    }
    fun rollover(){
        date=today()
        val days=profile.obj("days")
        if(!days.has(date)){
            val prev=days.keysList().filter{it<date}.maxOrNull()
            val goals=prev?.let { days.obj(it).arr("goals") } ?: Arr("[30,15000]")
            days.put(date,Obj("""{"books":{},"meals":[],"steps":0,"source":"","complete":false}""").put("goals",goals))
        }
        day=days.obj(date)
        // Migrate old permanent pins once. Further days start with two free places.
        migrateSelection(day,profile.optJSONArray("pins")?.ids().orEmpty()){
            it in packs && state(it).b("active") && hasPractice(it)
        }
        profile.remove("pins")
        val start=profile.s("year_start")
        if(start.isNotEmpty() && start<=date)activate(chapterPlan(start))
        // Archive the old calendar at the next free day, never between two sets.
        val existing=plan
        if(existing!=null && existing.built && !existing.chapter && offset(existing) in 0 until existing.size && !profile.has("year_start")){
            val first=chapterStart(date,day)
            if(first==date)activate(chapterPlan(first)) else profile.put("year_start",first)
        }
        val p=plan
        if(p!=null)p.setCutover(offset(p),day)
        if(p!=null && p.built && offset(p) in 7 until p.size && !day.has("gentle")){
            day.put("gentle",day.n("done")==0 && day.optLong("end")==0L &&
                (1L..7L).none { days.optJSONObject(LocalDate.parse(date).minusDays(it).toString())?.b("workout")==true })
        }
        save()
    }
    fun rewards()=buildList {
        if(read>=goals.getInt(0)) add("Чтение")
        if(day.stepTotal()>=goals.getInt(1)) add("Шаги")
        if(day.b("workout")) add("Тренировка")
        day.optJSONObject("screen_skills")?.let { o->o.keysList().forEach { add(o.s(it)) } }
    }
    private fun write(slot:String,value:Obj){
        val row=ContentValues().apply{put("slot",slot); put("data",value.toString())}
        check(db.replaceOrThrow("game",null,row)!=-1L)
    }
    fun save(){
        val skills=day.optJSONObject("screen_skills")?:Obj()
        for(k in pins) if(skills.length()<SKILLS_PER_DAY && state(k).n("day:$date")>=60)
            skills.put(k,packs.getValue(k).s("title"))
        day.put("screen_skills",skills)
        day.put("complete",read>=goals.getInt(0) && day.stepTotal()>=goals.getInt(1) &&
            (day.b("sick") || day.b("workout") || session().isEmpty()) && pins.all{state(it).n("day:$date")>=60 || !hasPractice(it)})
        day.put("limitSnapshot",base+60*rewards().size)
        progress=progress(profile,packs,date)
        val earned=profile.unlock(progress.metrics)
        write("profile",profile)
        awards.addAll(earned)
        ctx.getSharedPreferences("focus",0).edit().putInt("base",base).putString("day",date)
            .putInt("bonus",60*rewards().size).apply()
    }
    fun install(p:Obj){
        val k=p.getString("id")
        require(k!="profile")
        packs[k]?.let { old ->
            fun version(v:Obj)=v.getString("version").split('.').joinToString(""){it.padStart(8,'0')}
            require(version(p)>version(old)){"Эта или более новая версия уже установлена"}
        }
        db.beginTransaction()
        try {
            write(k,p)
            if(!profile.obj("courses").has(k)) profile.obj("courses").put(k,Obj().put("active",false))
            write("profile",profile)
            db.setTransactionSuccessful()
        } finally {db.endTransaction()}
        packs[k]=p
    }

    fun offset(p:Obj)= (LocalDate.parse(date).toEpochDay()-LocalDate.parse(p.s("start")).toEpochDay()).toInt()
    fun at(p:Obj,i:Int)=LocalDate.parse(p.s("start")).plusDays(i.toLong()).toString()
    fun activate(p:Obj){
        val start=p.s("start")
        if(start==date) require(!day.b("workout") && day.n("done")==0 && day.optLong("end")==0L)
        plan?.let { if(it.s("start")<start) profile.arr("archives").put(it.put("until",start)) }
        profile.put("block",p).remove("year_start")
        if(start==date) day.remove("sick")
    }
    fun row(p:Obj,i:Int,preview:Boolean=false):Obj {
        if(!p.built)return p.arr("days").getJSONObject(i)
        val d=if(preview)null else profile.obj("days").optJSONObject(at(p,i))
        val lite=d?.b("gentle")==true
        if(p.chapter)return chapterDay(i,lite,if(d!=null && d.engaged())d else profile,p.legacyDay(i))
        val id=home.arr("days").getJSONArray(i).getInt(if(lite)1 else 0)
        val source=home.arr("rows").getJSONObject(id)
        val legacy=!preview && d!=null && !d.b("warm20") && (d.n("done")>0 || d.optLong("end")!=0L || d.b("workout"))
        if(legacy)return source
        val row=warmed(source)
        if(!row.has("warm"))return row
        val started=d!=null && (d.n("done")>0 || d.optLong("end")!=0L || d.b("workout"))
        if(!preview && started && d?.b("load48")!=true)return row
        val light=lite || source.b("easy") || (i<364 && home.arr("weeks").getJSONArray(i/7).getString(0).contains("Разгруз"))
        val weights=if(!preview && started && d!=null)d else profile
        val old=items(p,row)
        if(preview || !started || d?.b("annual411")==true){
            val updated=old.map{annualDose(it,i/7,lite || source.b("easy"),weights)}
            return row.put("adjusted",Arr(updated)).put("minutes",annualMinutes(updated))
        }
        val next=old.map{if(it.b("warm"))it else revised(it,light,weights)}
        fun time(xs:List<Obj>)=xs.sumOf{(it.n("seconds")+it.n("reps")*4+it.n("rest"))*it.n("sets")}
        return row.put("adjusted",Arr(next)).put("minutes",maxOf(20,row.n("minutes")+(time(next)-time(old))/60))
    }
    fun items(p:Obj,row:Obj):List<Obj>{
        row.optJSONArray("adjusted")?.let{return it.rows()}
        val list=row.arr("items")
        if(!p.built)return list.rows()
        val skip=if(!row.has("warm"))0 else if(list.optInt(2)==2)3 else 2
        return row.optJSONArray("warm")?.rows().orEmpty()+
            (skip until list.length()).map{home.arr("items").getJSONObject(list.getInt(it))}
    }
    fun session():List<Obj>{
        val p=plan?:return emptyList()
        val i=offset(p)
        if(i !in 0 until p.size)return emptyList()
        return items(p,row(p,i)).flatMap{item->List(item.n("sets")){item}}
    }
    fun advance(index:Int,skip:Boolean=false){
        val all=session()
        require(index==day.n("done") && !day.b("sick"))
        val item=all[index]
        if(skip){
            require(item.s("name").startsWith("Заминка ·") && !day.b("rest"))
            day.put("skippedCool",index)
        }else require(day.optLong("end")==if(item.has("seconds")) -1L else 0L)
        val rest=if(index==all.lastIndex)0 else item.n("rest")
        day.put("done",index+1).put("rest",rest>0).put("end",if(rest>0) System.currentTimeMillis()+rest*1000L else 0L)
        if(index==all.lastIndex){
            day.put("workout",true).put("strength",all.any{it.has("reps")})
            if(day.s("source").isEmpty() && !profile.b("connected")){
                val estimate=all.filterIndexed{j,_->j!=day.optInt("skippedCool",-1)}.sumOf { it.n("seconds")*cadence(it.s("name")) }
                day.put("steps",(estimate+30)/60).put("source","estimate")
            }
        }
    }
}
val Obj.built get()=n("annual")==1 && !has("days")
val Obj.size:Int get(){
    val total=when{chapter->CHAPTER_DAYS;built->365;else->arr("days").length()}
    return if(has("until"))min(total,(LocalDate.parse(s("until")).toEpochDay()-LocalDate.parse(s("start")).toEpochDay()).toInt()) else total
}
fun cadence(text:String):Int{
    val n=text.lowercase().replace('ё','е').replace(Regex("без (спринта|бега|ходьбы)"),"")
    return when{
        "спринт" in n || "sprint" in n->180
        Regex("(?<![а-яa-z])(бег|беж|пробеж|джогг|run|jog)").containsMatchIn(n)->160
        Regex("ходьб|марш на месте|шагаем|walk|шаг на месте").containsMatchIn(n)->when{
            "быстр" in n || "бодр" in n->120
            "спокойн" in n || "замедл" in n->80
            else->100
        }
        else->0
    }
}

// Health Connect replaces only the measured count, never the missing-distance entry.
fun Obj.stepTotal()=n("steps")+n("missedSteps")
fun Obj.adjustSteps(amount:Int,replace:Boolean){
    val next=if(replace)amount else n("missedSteps")+amount
    require(amount>=0 && next in 0..999999){"Проверь число шагов"}
    put("missedSteps",next)
}
