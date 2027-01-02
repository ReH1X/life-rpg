package dev.liferpg.pilot

import java.io.File

// Build against 0.6.0 with the original Chapter.kt and annualMinutes from
// 148daa3 moved into package "before" (import dev.liferpg.pilot.*).
fun main(args:Array<String>){
    val today="2027-01-03"
    var compared=0
    for(light in listOf(false,true))for(kg in listOf(0,1,5)){
        val weights=Obj().put("pullKg",kg).put("rowKg",kg+4).put("bridgeKg",kg+1)
        for(i in 0 until CHAPTER_DAYS){
            val old=before.chapterPlan(today)
            val snapshot=before.chapterDay(i,light,weights)
            val recorded=Obj(weights.toString()).put("done",if(i==0)29 else 1)
            old.setCutover(i,recorded)
            val plan=Obj(old.toString())
            check(plan.s("start")==today && plan.legacyDay(i) && !plan.legacyDay(i+1))
            val output=chapterDay(i,light,recorded,plan.legacyDay(i))
            check(snapshot.toString()==output.toString()){"Plan changed at day $i, $kg kg, light=$light"}
            compared++
        }
    }
    val old=Arr(File(args.single()).readText()).rows()
    val now=Arr(File("app/src/main/assets/catalog.json").readText()).rows().associateBy{it.s("id")}
    for(course in old){
        val id=course.s("id")
        val update=now.getValue(id)
        check(sameBaseCourse(course,update)==(id==CODE || id==LANG))
        val s=Obj()
        for(q in course.quests()){
            val key=q.s("id")
            s.put("done:$key",true).put("time:$key",15)
            check(update.obj("quests").obj(key).s("title")==q.s("title"))
        }
        check(course.quests().actual(s)==update.quests().actual(s))
        check(update.quests().count{s.b("done:"+it.s("id"))}==course.quests().size)
    }
    println("OK: $compared complete daily plans identical to 0.5.0, installed course progress retained")
}
