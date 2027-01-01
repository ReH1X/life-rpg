package dev.liferpg.pilot

import java.io.File

fun main() {
    val pair=selectForDay(selectForDay(emptyList(),CHESS),BOOK)
    check(pair==listOf(CHESS,BOOK))
    check(selectForDay(pair,CHESS)==pair)
    check(runCatching{selectForDay(pair,"third")}.isFailure)
    check(selectForDay(pair-CHESS,"third")==listOf(BOOK,"third"))
    val oldDay=Obj().put("screen_skills",Obj().put("earned","Уже получен"))
    migrateSelection(oldDay,listOf("inactive",BOOK,CHESS,BOOK)){it!="inactive"}
    check(oldDay.arr("selected").ids()==listOf("earned",BOOK))
    migrateSelection(oldDay,listOf(CHESS)){true}
    check(oldDay.arr("selected").ids()==listOf("earned",BOOK))
    val tomorrow=Obj()
    migrateSelection(tomorrow,emptyList()){true}
    check(tomorrow.arr("selected").length()==0)
    check(briefTime(0)=="0 мин" && briefTime(172)=="2 ч 52 мин" && briefTime(300)=="5 ч")
    println("OK: 2 slots, duplicate, replacement, migration, restart, next day, time labels")
    val denied=ScreenReading(Access.DENIED)
    val ready=ScreenReading(Access.READY,75)
    check("осталось" !in usageSummary(180,0,denied,null))
    check("Вручную 1 ч 0 мин · осталось 2 ч 0 мин" in usageSummary(180,0,denied,60))
    check("осталось 3 ч 0 мин" in usageSummary(240,1,denied,60))
    check("лимит исчерпан" in usageSummary(180,0,denied,180))
    check("сверх лимита 10 мин" in usageSummary(180,0,ScreenReading(Access.EMPTY),190))
    check("На экране 1 ч 15 мин · осталось 1 ч 45 мин" in usageSummary(180,0,ready,60))
    check("Вручную" !in usageSummary(180,0,ready,60))
    check("осталось 3 ч 0 мин" in usageSummary(180,0,ScreenReading(Access.READY,0),60))
    println("OK: permission denied, manual fallback, limits, rewards, automatic priority")
    val root = File("app/src/main/assets")
    fun asset(s:String)=root.resolve(s).readBytes()
    val chess=skill(asset("chess.lrskill"))
    val book=skill(asset("bookcraft.lrskill"))
    val courses=Arr(asset("catalog.json").decodeToString()).rows()+listOf(chess,book)
    check(courses.size==14)
    check(courses.sumOf{it.modules().size}==76)
    check(courses.sumOf{it.quests().size}==350)
    val examples=Obj(asset("explanations.json").decodeToString())
    var explained=0
    for(course in courses){
        val qs=course.quests()
        val state=Obj()
        val k=course.s("id")
        for((nodeId,group) in course.modules()){
            check(course.obj("nodes").obj(nodeId).s("title").isNotBlank())
            for(q in group){
                check(instruction(q).isNotBlank())
                check(!instruction(q).contains("Записывай только минуты текущего занятия"))
                check(questExplanation(k,q,examples).isNotBlank()){q.s("title")}
                check(q.s("doneWhen").isNotBlank())
                explained++
            }
        }
        check(course.modules().values.sumOf{it.planned()}==qs.planned())
        repeat(qs.size){
            val current=qs.firstOrNull{availableQuest(it,state)}?:error("Blocked course $k")
            val key="done:"+current.s("id")
            check(current.arr("after").ids().all{state.b("done:$it")})
            state.put(key,true)
            check(!availableQuest(current,state))
        }
        check(qs.none{availableQuest(it,state)})
    }
    check(explained==350)
    val imported=Obj().put("action","Sample").put("details","More").put("after",Arr().put("first"))
    check(instruction(imported)=="Sample" && questExplanation("custom",imported,examples)=="More")
    check(!availableQuest(imported,Obj()) && availableQuest(imported,Obj().put("done:first",true)))
    println("OK: 350 instructions, explanations, prerequisites, completion, imported details")
    check(chess.quests().planned()==12000 && book.quests().planned()==1800)
    for(q in chess.quests()){
        val positions=q.obj("chess").arr("steps").rows()
        for((i,step) in positions.withIndex()){
            check(step.s("f").sumOf{c->if(c=='/')0 else c.digitToIntOrNull()?:1}==64)
            if(i%2==0 && i<positions.lastIndex)check(step.obj("opts").has(step.s("u")))
        }
    }
    val legacy=training(asset("demo.lrtraining"))
    check(legacy.size==56)
    legacy.arr("days").rows().flatMap{it.arr("items").rows()}.forEach{
        check(hasPose(poseKey(it))){it.s("name")}
    }
    check(legacy.arr("days").rows().count{it.arr("items").length()>0}==40)
    check(runCatching{training("{}".toByteArray())}.isFailure)
    check(runCatching{skill(ByteArray(100))}.isFailure)
    val home=Obj(asset("home.json").decodeToString())
    val atlas=Obj(asset("atlas.json").decodeToString())
    val days=home.arr("days")
    check(days.length()==365 && home.arr("weeks").length()==52)
    var total=0
    repeat(365){d->
        repeat(2){mode->
            val row=home.arr("rows").getJSONObject(days.getJSONArray(d).getInt(mode))
            val items=row.arr("items")
            val updated=warmed(row)
            if(items.length()==0)check(!updated.has("warm")) else {
                check(items.getInt(0)==0 && items.getInt(1)==1)
                val warm=updated.arr("warm").rows()
                warm.forEach{
                    val key=poseKey(it)
                    check(hasPose(if(key=="Репетиция") poseKey(home.arr("items").getJSONObject(items.getInt(3))) else key)){key}
                }
                check(warm.sumOf{it.n("seconds")}==1200)
                check(warm.dropLast(1).all{it.b("chain")} && !warm.last().b("chain"))
                check(updated.n("minutes")==row.n("minutes")+(if(items.optInt(2)==2)9 else 12))
                check(warmed(updated)===updated)
                val skip=if(items.optInt(2)==2)3 else 2
                val work=(skip until items.length()).map{
                    annualDose(home.arr("items").getJSONObject(items.getInt(it)),d/7,mode==1,Obj())
                }
                check(work.all{it.n("sets")>0 && it.n("seconds")+it.n("reps")>0 && it.n("rest") in 0..45})
                check(annualMinutes(warm+work) in 21..120)
                if(mode==0 && d<28 && d%7==0){
                    check(work.take(2).all{it.n("reps")==listOf(10,11,12,8)[d/7] && it.n("sets")==listOf(3,3,3,2)[d/7]})
                }
                if(mode==0 && d%7==2)println("Week ${d/7+1} "+work.take(4).joinToString{"${it.n("sets")}x${it.n("reps")}"})
            }
            if(mode==0 && items.length()>0)total++
            repeat(items.length()){i->
                val x=home.arr("items").getJSONObject(items.getInt(i))
                check(hasPose(poseKey(x))){x.s("name")}
                check(atlas.has(x.s("move")) && x.n("sets")>0)
                if(x.b("chain"))check(mode==0 && i<items.length()-1)
            }
        }
    }
    check(total==260)
    repeat(52){check(weeklySummary(it,home.arr("weeks").getJSONArray(it).getString(1)).contains("Подтягивания"))}
    val walking=Obj().put("steps",12000)
    walking.adjustSteps(2000,false);walking.adjustSteps(1000,false)
    check(walking.stepTotal()==15000)
    val synced=Obj(walking.toString()).put("steps",12500)
    check(synced.stepTotal()==15500)
    synced.adjustSteps(500,true);check(synced.stepTotal()==13000)
    synced.adjustSteps(0,true);check(synced.stepTotal()==12500 && Obj().stepTotal()==0)
    check(runCatching{synced.adjustSteps(-1,false)}.isFailure)
    val load=Obj().put("rowKg",6).put("bridgeKg",3)
    val first=home.arr("rows").getJSONObject(0).arr("items")
    val revisedDay=(3 until first.length()).map{revised(home.arr("items").getJSONObject(first.getInt(it)),false,load)}
    check(revisedDay.all{it.n("rest")<=45})
    check(revisedDay.take(2).all{it.n("sets")==3 && it.n("reps")==10})
    check(revisedDay[2].n("reps")==8 && "6 кг" in revisedDay[2].s("name"))
    check(revisedDay[3].n("reps")==10 && "3 кг" in revisedDay[3].s("name"))
    check(revisedDay[4].n("reps")==15 && revisedDay[5].n("seconds")==30)
    check(revisedDay[6].n("reps")==10 && revisedDay[7].n("sets")==4 && revisedDay[7].n("seconds")==20)
    home.arr("items").rows().forEach{x->
        for(light in listOf(false,true)){
            val y=revised(x,light,load)
            check(y.n("rest") in 0..45 && y.n("sets")>0)
            check(y.s("move")==x.s("move"))
        }
    }
    println("OK: load, sides, rests and light variants")
    val menu=Arr(asset("menu.json").decodeToString())
    check(menu.length()==12)
    repeat(menu.length()){i->
        val r=menu.getJSONArray(i)
        check(asset("food$i.webp").isNotEmpty())
        check(r.getString(2).split("\n\n").count{it.isNotBlank()}>=3)
        val portions=Arr().put(serving(r,"0,5")).put(serving(r,"0.5"))
        for(j in 0..3)check(mealTotal(portions,j)==mealTotal(Arr().put(r),j))
    }
    val dish=menu.getJSONArray(0)
    check((0..3).map{mealTotal(Arr().put(dish),it)}==listOf(612,37,31,46))
    val diary=Arr().put(serving(dish,"0,5")).put(Arr(listOf("","Обед","",500,30,10,40)))
    check((0..3).map{mealTotal(diary,it)}==listOf(806,48,26,63))
    for(value in listOf("0","-1","","1.2.3"))check(runCatching{serving(dish,value)}.isFailure)
    println("OK: 14 courses, 76 modules, 350 quests, chess positions, 365 days, 260 sessions, 12 recipes")
}
