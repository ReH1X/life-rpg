package dev.liferpg.pilot

import java.io.File

fun main() {
    val root = File("app/src/main/assets")
    fun asset(s:String)=root.resolve(s).readBytes()
    val chess=skill(asset("chess.lrskill"))
    val book=skill(asset("bookcraft.lrskill"))
    val courses=Arr(asset("catalog.json").decodeToString()).rows()+listOf(chess,book)
    check(courses.size==14)
    check(courses.sumOf{it.modules().size}==76)
    check(courses.sumOf{it.quests().size}==350)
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
            if(mode==0 && items.length()>0)total++
            repeat(items.length()){i->
                val x=home.arr("items").getJSONObject(items.getInt(i))
                check(atlas.has(x.s("move")) && x.n("sets")>0)
                if(x.b("chain"))check(mode==0 && i<items.length()-1)
            }
        }
    }
    check(total==260)
    check(Arr(asset("menu.json").decodeToString()).length()==12)
    println("OK: 14 courses, 76 modules, 350 quests, chess positions, 365 days, 260 sessions, 12 recipes")
}
