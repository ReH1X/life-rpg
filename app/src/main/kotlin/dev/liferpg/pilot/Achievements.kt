package dev.liferpg.pilot

import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import java.time.LocalDate

data class Progress(val xp:Int,val gold:Int,val streak:Int,val best:Int,val values:List<Int>,val metrics:Map<String,Int>)
fun progress(p:Obj,packs:Map<String,Obj>,today:String):Progress{
    var xp=0;var gold=0;var mins=0;var steps=0;var workouts=0;var strength=0
    var read=0;var walk=0;var both=0;var streak=0;var best=0
    var previous=LocalDate.MIN
    val days=p.obj("days")
    for(k in days.keysList().sorted().filter{it<=today}){
        val d=days.obj(k)
        val n=d.obj("books").let{o->o.keysList().sumOf{o.n(it)}}
        val w=d.stepTotal()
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
            best=maxOf(best,streak);previous=date
        }
    }
    if(previous.plusDays(1)<LocalDate.parse(today))streak=0
    val courses=p.obj("courses")
    val counts=packs.mapValues{(k,v)->
        val state=courses.obj(k)
        v.obj("quests").keysList().count{state.b("done:$it")}
    }
    val books=counts[BOOK]?:0
    val quests=counts.values.sum()
    val author=courses.optJSONObject(WRITING)
    val writing=author?.let{s->s.keysList().filter{it.startsWith("day:")}.sumOf{s.n(it)}}?:0
    val values=listOf(strength*2,walk+workouts,(counts[CHESS]?:0)+(counts[CODE]?:0),read+(counts[LANG]?:0),
        read+quests,books*2+(counts[WRITING]?:0)*2+(author?.n("freeTotal")?:0)/60,books+strength,both+workouts+quests)
    return Progress(xp+workouts*30,gold+workouts*50,streak,best,values.map{it.coerceIn(0,1000)},
        mapOf("reading" to mins,"steps" to steps,"workout" to workouts,"streak" to best,"quests" to quests,
            "writing" to writing,"gems" to (p.optJSONObject("gems")?.n("found")?:0)))
}
data class Ladder(val key:String,val name:String,val unit:String,val icon:String,val goals:List<Int>,val finalPoints:Int=100){
    fun points(i:Int)=listOf(5,10,15,25,50,75,finalPoints)[i]
    fun id(i:Int)="$key:$i"
}
val ladders=listOf(
    Ladder("workout","В ритме","тренировок","nav_1",listOf(1,10,25,50,100,200,365)),
    Ladder("reading","За страницей","минут чтения","activity_book",listOf(100,300,900,1800,3600,7200,15000),90),
    Ladder("steps","Дальний путь","шагов","activity_walk",listOf(100000,250000,500000,1000000,2000000,5000000,10000000),90),
    Ladder("streak","Без пропусков","дней подряд","ui_fire",listOf(30,90,180,365,1000,2000,3650)),
    Ladder("quests","Мастерство","квестов","nav_2",listOf(1,5,15,30,75,150,300)),
    Ladder("writing","Голос автора","минут письма","ui_pen",listOf(30,120,300,900,1800,3600,7200),90),
    Ladder("gems","Искатель","собранных точек","activity_gem",listOf(1,5,15,30,75,150,365))
)
data class Unlock(val ladder:Ladder,val level:Int,val points:Int)
val Obj.awardPoints get()=optJSONObject("won")?.let{data->data.keysList().sumOf{data.n(it)}}?:0
// Keep earned tiers even when a manual count is later reduced. Import old milestones silently.
fun Obj.unlock(metrics:Map<String,Int>):List<Unlock>{
    val prior=has("won")
    val data=optJSONObject("won")?:Obj().also{put("won",it)}
    val result=mutableListOf<Unlock>()
    for(ladder in ladders)for((i,goal) in ladder.goals.withIndex()){
        if((metrics[ladder.key]?:0)<goal)break
        val key=ladder.id(i)
        if(data.has(key))continue
        val points=ladder.points(i)
        data.put(key,points)
        if(prior)result.add(Unlock(ladder,i+1,points))
    }
    return result
}
fun MainActivity.achievements(){
    questBar("Достижения"){go(true){questText("Очки достижений","В каждой цепочке семь уровней. Награду за каждый уровень получаешь один раз. Очки хранятся отдельно от золота и кристаллов. Пройденные ранее рубежи уже учтены.")}}
    val won=p.obj("won")
    panel{
        pair("Очки достижений",p.awardPoints.toString(),true)
        space(10)
        pair("Открыто","${won.length()} / ${ladders.size*7}")
        barLine(won.length(),ladders.size*7)
    }
    val list=Sections(this)
    for(ladder in ladders){
        val n=store.progress.metrics.getValue(ladder.key)
        val count=ladder.goals.indices.count{won.has(ladder.id(it))}
        list.add(ladder.name,ladder.icon,"$count / 7"){
            panel{
                val target=ladder.goals.getOrElse(count){ladder.goals.last()}
                pair(ladder.unit.replaceFirstChar{it.uppercase()},"$n / $target")
                space(8);barLine(n,target)
                for((i,goal) in ladder.goals.withIndex()){
                    val reached=won.has(ladder.id(i))
                    space(12)
                    pair((if(reached)"✓" else "○")+"  Ур. "+(i+1)+"   ·   "+goal,"+"+ladder.points(i)+" очк.")
                }
            }
        }
    }
}

// Attach above the current screen without taking focus or blocking exercise buttons.
fun MainActivity.showAward(){
    if(showingAward || store.awards.isEmpty())return
    val host=window.decorView as? FrameLayout?:return
    val earned=store.awards.removeFirst()
    showingAward=true
    val banner=row()
    val pad=dp(14)
    banner.setPadding(pad,pad,pad,pad)
    banner.background=bg(surface,18).apply{setStroke(dp(1),mix(surface,accent,.28f))}
    banner.elevation=dp(7).toFloat()
    banner.put(symbol("ui_trophy",accent,8).apply{background=bg(questFill,13)},dp(42),dp(42))
    val lines=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
    val name=earned.ladder.name+" · "+earned.level+"/7"
    lines.put(words("Новое достижение",13,green,true))
    lines.put(words(name,16,ink,true),top=dp(3))
    banner.put(lines,stretch=true,left=dp(10))
    val amount="+"+earned.points+" очк."
    banner.put(pill(amount,true),left=dp(6))
    val inset=host.rootWindowInsets?.systemWindowInsetTop?:dp(32)
    host.addView(banner,FrameLayout.LayoutParams(-1,-2,Gravity.TOP).apply{setMargins(pad,inset+dp(8),pad,0)})
    banner.alpha=0f
    banner.translationY=-dp(64).toFloat()
    banner.animate().alpha(1f).translationY(0f).setDuration(260).start()
    banner.announceForAccessibility("Новое достижение. $name. $amount")
    handler.postDelayed({
        banner.animate().alpha(0f).translationY(-dp(48).toFloat()).setDuration(200).withEndAction{
            host.removeView(banner);showingAward=false
        }.start()
    },2900)
}
