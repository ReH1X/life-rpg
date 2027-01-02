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
    check(courses.size==15)
    check(courses.sumOf{it.modules().size}==87)
    check(courses.sumOf{it.quests().size}==397)
    checkNewFeatures(courses,asset("terms.txt").decodeToString())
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
    check(explained==397)
    val imported=Obj().put("action","Sample").put("details","More").put("after",Arr().put("first"))
    check(instruction(imported)=="Sample" && questExplanation("custom",imported,examples)=="More")
    check(!availableQuest(imported,Obj()) && availableQuest(imported,Obj().put("done:first",true)))
    println("OK: 397 instructions, explanations, prerequisites, completion, imported details")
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
    checkChapter(atlas)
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
    println("OK: 15 courses, 87 modules, 397 quests, chess positions, 365 days, 260 sessions, 12 recipes")
}

private fun checkChapter(atlas:Obj){
    atlas.addChapterAtlas()
    val plan=chapterPlan("2027-01-02")
    check(plan.chapter && plan.size==56)
    check(!Obj().put("annual",1).chapter && Obj().put("annual",1).size==365)
    val today="2027-01-02"
    check(chapterStart(today,Obj())==today)
    for(d in listOf(Obj().put("done",1),Obj().put("end",-1),Obj().put("workout",true),Obj().put("sick",true))){
        check(chapterStart(today,d)=="2027-01-03")
    }
    check(Obj(plan.toString()).put("until","2027-01-05").size==3)
    check(chapterWeeks.map{it.level}==listOf("Лёгкая","Лёгкая","Средняя","Средняя","Средняя","Средняя","Тяжёлая","Разгрузка"))
    val kg=Obj().put("pullKg",1).put("rowKg",5).put("bridgeKg",3)
    for(i in listOf(-1,56,364))check(runCatching{chapterDay(i,false,kg)}.isFailure)
    check(hasStart("Подтягивания с рюкзаком"))
    for(d in listOf(Obj(),Obj().put("done",28),Obj().put("end",1),Obj().put("workout",true),Obj().put("sick",true))){
        val old=Obj(plan.toString()).apply{remove("v6From")}
        val before=d.toString()
        old.setCutover(8,d);old.setCutover(28,d)
        check(d.toString()==before && old.legacyDay(7) && !old.legacyDay(9))
        check(old.legacyDay(8)==(d.length()!=0))
        val prior=chapterDay(7,false,kg,old.legacyDay(7)).arr("adjusted").rows()
        check(prior.any{it.s("move")=="Опускание пятки лёжа"} && prior.none{it.s("move")==LOOP})
        check(prior.filter{it.b("recover")}.all{it.n("seconds")==60})
    }
    val seen=mutableSetOf<String>()
    for(lite in listOf(false,true))for(weights in listOf(Obj(),kg)){
        val rows=(0 until 56).map{chapterDay(it,lite,weights)}
        val duration=mutableListOf<Int>()
        for((i,day) in rows.withIndex()){
            val xs=day.arr("adjusted").rows()
            if(i%7 in listOf(3,6)){
                check(xs.isEmpty() && day.n("minutes")==0)
                continue
            }
            val warm=xs.takeWhile{it.b("warm")}
            check(warm.size==10 && warm.sumOf{it.n("seconds")}==600)
            check(warm.all{it.n("sets")==1 && it.n("rest")==0} && warm.dropLast(1).all{it.b("chain")} && !warm.last().b("chain"))
            check(xs.last().s("section")=="Заминка")
            check(xs.count{it.s("name").startsWith("Заминка ·")}==1)
            val actual=xs.flatMap{x->List(x.n("sets")){x}}
            val seconds=actual.mapIndexed{j,x->
                val work=x.n("seconds")+x.n("reps")*(if(x.s("move")==CORE)5 else 4)*(if(x.b("each"))2 else 1)
                work+if(j==actual.lastIndex)0 else x.n("rest")
            }.sum()
            check(day.n("minutes")==((seconds+30)/60))
            duration.add(day.n("minutes"))
            val active=!lite && i/7!=7
            check(xs.none{it.s("move")=="Опускание пятки лёжа" || it.s("move")=="Бокс с шагом"})
            check(xs.filter{it.b("recover")}.all{it.n("seconds")==30})
            for((j,x) in xs.withIndex())if(x.b("fast")){
                check(active && x.s("move") in listOf(RUN_BOX,SKATE,QUICK))
                check(x.n("seconds")==chapterWeeks[i/7].work && xs[j+1].b("recover"))
            }
            if(i%7==0){
                val leg=xs.single{it.s("move")==CORE}
                check(leg.b("each") && leg.n("reps")==if(active)10 else 6)
            }
            if(active && i%7 in listOf(0,2,4)){
                check(xs.single{it.s("move")==LOOP}.n("sets")==2)
                check(xs.count{it.b("fast")}==9)
            }
            check(day.n("minutes") in (if(lite)25..40 else if(i/7==7)40..53 else 54..69)){"Day $i lite $lite minutes "+day.n("minutes")}
            for((j,x) in xs.withIndex()){
                val pose=poseKey(x)
                seen.add(pose)
                check(hasPose(pose) && atlas.has(x.s("move"))){x.toString()}
                check(x.n("sets")>0 && ((x.n("reps")>0) xor (x.n("seconds")>0)))
                check(x.n("rest") in 0..45 || (x.s("move")=="Подтягивания" && x.n("rest")==120))
                if(x.b("chain"))check(x.n("rest")==0 && x.n("sets")==1 && x.has("seconds") && xs[j+1].has("seconds"))
                if(x.b("paired") || x.b("sides"))check(x.n("sets")%2==0)
                check("бутыл" !in x.s("name") && "упорах" !in x.s("name"))
            }
            if(i%7 in listOf(0,4)){
                val pull=xs.first{!it.b("warm")}
                val loaded=i%7==0 && !lite && i/7!=7 && weights.has("pullKg")
                check(pull.s("move")=="Подтягивания" && (pull.n("kg")==1)==loaded)
                if(loaded){
                    check(pull.n("reps")==listOf(3,4,5,4,5,5,6,4)[i/7] && pull.n("sets")==listOf(3,3,3,4,4,4,4,2)[i/7])
                    check(poseKey(pull)=="Подтягивания с рюкзаком")
                }
                check(chapterSummary(i/7,weights.n("pullKg")).contains("Турник"))
            }
            if(i%7==5 && !lite && i/7!=7){
                val fast=xs.filter{it.s("section")=="Интервалы" && it.b("fast") && it.n("seconds")==chapterWeeks[i/7].work}
                check(fast.size==18)
            }
        }
        check(duration.size==40)
        if(!lite)println("Weekly estimates: $duration")
        if(!lite)check(duration.average() in 57.0..63.0)
        println("Chapter 1: ${duration.size} sessions, easy=$lite, load=${weights.n("pullKg")}, mean=${duration.average()}")
    }
    println("OK: 56 days, 4 variants, 600s warm-ups, rests, timing, timers, ${seen.size} poses, recovery, archive")
}

private fun checkNewFeatures(courses:List<Obj>,text:String){
    val dictionary=terms(text)
    check(courses.all{dictionary.getValue(it.s("id")).size>=5})
    check(dictionary.getValue(CODE).size>=40)
    for((k,branches) in mapOf(CODE to listOf("py","cpp","java","js","kotlin"),LANG to listOf("en","ja"))){
        val pack=courses.single{it.s("id")==k}
        for(id in branches)check(pack.modules().getValue(id).count{availableQuest(it,Obj())}==1)
        val old=Obj(pack.toString()).put("version","1.0.0")
        for(id in old.obj("quests").keysList().filterNot{it.startsWith("unit")})old.obj("quests").remove(id)
        old.obj("quests").obj("unit1_1").put("day",1)
        check(sameBaseCourse(old,pack))
        val state=Obj().put("time:unit1_1",123).put("done:unit1_1",true)
        check(pack.quests().actual(state)==123 && !availableQuest(pack.obj("quests").obj("unit1_1"),state))
        old.obj("quests").obj("unit1_1").put("title","Мой курс")
        check(!sameBaseCourse(old,pack))
    }
    val day="2027-01-03"
    val writer=Obj()
    writer.logWriting(day,12,100);writer.logWriting(day,48,900)
    check(writer.n("words")==1000 && writer.n("day:$day")==60 && writer.n("freeTotal")==60)
    check(runCatching{writer.logWriting(day,1440,0)}.isFailure)
    val profile=Obj().put("days",Obj()).put("courses",Obj().put(WRITING,writer))
    val stats=progress(profile,mapOf(WRITING to courses.single{it.s("id")==WRITING}),day)
    check(stats.metrics["writing"]==60 && stats.values[5]==1)
    check(profile.unlock(stats.metrics).isEmpty() && profile.awardPoints==5)
    check(ladders.all{it.goals.size==7 && it.goals==it.goals.sorted() && it.finalPoints in listOf(90,100)})
    val full=ladders.associate{it.key to it.goals.last()}
    check(profile.unlock(full).size==48)
    val total=ladders.sumOf{180+it.finalPoints}
    check(profile.awardPoints==total)
    check(profile.unlock(emptyMap()).isEmpty() && Obj(profile.toString()).unlock(full).isEmpty() && profile.awardPoints==total)
    writer.put("freeTotal",60060)
    check(progress(profile,emptyMap(),day).values[5]==1000)
    val geo=Geo(56.0,179.999)
    val data=Obj()
    val random=kotlin.random.Random(3)
    val t=1000L
    val h=3600000L
    check(data.refreshGems(geo,t,random))
    for(gem in Gem.values()){
        val target=data.obj(gem.name).point()
        val meters=geo.relative(target).meters
        check(if(gem==Gem.COMMON)meters in 499.99..1000.01 else kotlin.math.abs(meters-gem.radius(random))<.01)
        check(runCatching{data.collect(gem,geo,t,4f,1)}.isFailure)
        check(runCatching{data.collect(gem,target,t,40f,1)}.isFailure)
        check(runCatching{data.collect(gem,target,t,4f,31000)}.isFailure)
        check(data.collect(gem,target,t,4f,1)==gem.reward)
        check(runCatching{data.collect(gem,target,t,4f,1)}.isFailure)
    }
    check(data.n("balance")==21 && data.n("found")==3)
    check(!data.refreshGems(geo,t+h-1,random) && data.refreshGems(geo,t+h,random))
    check(!data.obj("COMMON").b("taken") && data.obj("RARE").b("taken"))
    check(data.refreshGems(geo,t+h*5,random) && !data.obj("RARE").b("taken") && data.obj("LEGEND").b("taken"))
    check(data.refreshGems(geo,t+h*24,random) && !data.obj("LEGEND").b("taken"))
    for(rest in listOf(false,true)){
        val pending=Obj().put("done",28).put("end",50000L).put("rest",rest)
        check(pending.deferTimer(32500L) && !pending.deferTimer(49000L))
        val reopened=Obj(pending.toString())
        check(reopened.engaged() && reopened.resumeTimer(111000L))
        check(reopened.optLong("end")==128500L && reopened.n("done")==28 && reopened.b("rest")==rest)
        check(!reopened.resumeTimer(121000L))
    }
    check(!Obj().put("end",-1L).deferTimer(1L))
    val ranges=spans("5/15,10/15,15/19,21/40",10,30)
    check(ranges==listOf(Span(10,19),Span(21,30)) && ranges.overlap(14,22)==6L)
    val now=java.time.LocalDate.parse(day)
    val history=(0..35).map{ScreenDay(now.minusDays(it.toLong()),if(it%2==0)200 else 100,180)}
    val week=period(history,now,false)
    check(week.length==7 && week.excess==80 && week.total==1100)
    check(period(history,now,false,1).excess==60)
    check(period(history,now,true).excess==40 && period(history,now,true,1).length==31)
    println("OK: 15 glossaries, independent branches, upgrades, writing, stats, 49 milestones, 3 GPS cycles and calendar totals")
}
