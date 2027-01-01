package dev.liferpg.pilot

import java.io.*
import java.util.zip.ZipInputStream
import android.widget.*
import android.view.Gravity
import android.graphics.Color
import android.app.AlertDialog

fun InputStream.bounded(max:Int):ByteArray{
    val out=ByteArrayOutputStream()
    val buf=ByteArray(8192)
    while(true){
        val n=read(buf)
        if(n<0)break
        require(out.size()+n<=max){"Файл слишком большой"}
        out.write(buf,0,n)
    }
    return out.toByteArray()
}

fun parseJson(s:String):Obj{
    var depth=0;var quoted=false;var escape=false
    for(c in s){
        if(escape){escape=false;continue}
        if(quoted && c=='\\'){escape=true;continue}
        if(c=='"')quoted=!quoted
        if(!quoted){
            if(c=='{'||c=='[')depth++
            if(c=='}'||c==']')depth--
            require(depth in 0..32)
        }
    }
    return Obj(s)
}
fun skill(bytes:ByteArray):Obj{
    require(bytes.size<=524288)
    val files=mutableMapOf<String,String>()
    var budget=786432
    ZipInputStream(bytes.inputStream()).use{z->
        while(true){
            val e=z.nextEntry?:break
            require(files.size<5 && e.name.matches(Regex("[A-Za-z0-9_-]{1,80}[.](json|txt)")) && e.name !in files)
            val b=z.bounded(budget)
            budget-=b.size
            files[e.name]=b.decodeToString(throwOnInvalidSequence=true)
        }
    }
    val m=parseJson(files.getValue("manifest.json"))
    val paths=m.obj("files")
    val id=Regex("[a-zA-Z0-9_-][a-zA-Z0-9_.-]{0,95}")
    require(m.s("id").matches(id)&& m.s("id")!="profile" && m.s("format")=="lrskill" && m.n("schemaVersion")==1)
    require(m.s("version").matches(Regex("[0-9]{1,8}([.][0-9]{1,8}){2}")))
    val keys=listOf("skill","practice","guide")+if(paths.has("tests"))listOf("tests")else emptyList()
    require(files.size==keys.size+1 && files.keys==(keys.map{paths.getString(it)}+"manifest.json").toSet())
    require(paths.s("guide").endsWith(".txt"))
    for(k in listOf("author","title","description"))require(m.getString(k).length in 1..4096)
    val info=parseJson(files.getValue(paths.s("skill")))
    val practice=parseJson(files.getValue(paths.s("practice")))
    require(info.s("title")==m.s("title") && info.obj("dependencies").arr("required").length()==0)
    fun index(list:Arr,edge:String):Obj{
        require(list.length() in 1..1000)
        val rows=Obj()
        val degree=mutableMapOf<String,Int>()
        val links=mutableMapOf<String,MutableList<String>>()
        for(r in list.rows()){
            val key=r.s("id")
            require(key.matches(id) && !rows.has(key) && r.s("title").length in 1..4096)
            rows.put(key,r)
            val deps=r.arr(edge).ids()
            degree[key]=deps.size
            deps.forEach{links.getOrPut(it){mutableListOf()}.add(key)}
        }
        val todo=java.util.ArrayDeque(degree.filterValues{it==0}.keys)
        var count=0
        while(todo.isNotEmpty()){
            count++
            links[todo.remove()].orEmpty().forEach{
                degree[it]=degree.getValue(it)-1
                if(degree[it]==0)todo.add(it)
            }
        }
        require(count==list.length()){"Неверные зависимости курса"}
        return rows
    }
    val nodes=index(info.arr("nodes"),"requires")
    val qs=index(practice.arr("quests"),"after")
    for(k in nodes.keysList())require(nodes.obj(k).s("lesson").length in 1..4096)
    for(k in qs.keysList()){
        val q=qs.obj(k)
        require(nodes.has(q.s("node")) && q.n("minutes") in 1..1440 && q.n("day") in 1..10000)
        require(q.s("mode") in listOf("practice","correction") && q.s("action").length in 1..4096 && q.s("doneWhen").length in 1..4096)
    }
    val goal=practice.obj("schedule").n("activeMinutes")
    require(goal in 1..1440)
    return m.put("nodes",nodes).put("quests",qs).put("goal",goal).put("materials",info.optJSONArray("materials")?:Arr())
}
fun Obj.quests()=obj("quests").let{o->o.keysList().map{o.obj(it)}}
fun Obj.modules()=quests().groupBy{it.s("node")}
fun List<Obj>.planned()=sumOf{it.n("minutes")}
fun List<Obj>.actual(state:Obj)=sumOf{state.n("time:"+it.s("id"))}
fun MainActivity.skills(){
    title("Навыки")
    for((k,pack) in store.packs)box{
        val state=store.state(k)
        head(pack.s("title"))
        val qs=pack.quests()
        meter(qs.count{state.b("done:"+it.s("id"))},qs.size,"квестов")
        hint("План · "+duration(qs.planned())+"    Записано · "+duration(qs.actual(state)))
        button("Открыть  ›"){go{course(k)}}
    }
    button("Импортировать .lrskill"){pick{previewSkill(skill(it))}}
    head("Каталог курсов")
    if(CHESS !in store.packs)button("Шахматы",true){previewSkill(skill(assets.open("chess.lrskill").use{it.readBytes()}))}
    if(BOOK !in store.packs)button("Книжное ремесло",true){previewSkill(skill(assets.open("bookcraft.lrskill").use{it.readBytes()}))}
    for(pack in Arr(raw("catalog.json")).rows())if(pack.s("id") !in store.packs)box{
        hint("Подкурсов · ${pack.modules().size}    ${duration(pack.quests().planned())}")
        button(pack.s("title")){previewSkill(pack)}
    }
}
fun MainActivity.previewSkill(pack:Obj){
    go{
        title(pack.s("title"))
        box{
            hint(pack.s("author")+" · "+pack.s("version"))
            text(pack.s("description"))
            head("План · "+duration(pack.quests().planned()))
            val k=pack.s("id")
            val update=k in store.packs
            val full=store.pins.size>=SKILLS_PER_DAY
            if(!update && full)hint("На сегодня выбрано 2 из 2")
            button(when{update->"Обновить курс";full->"Сохранить в библиотеку";else->"Добавить навык"},true){
                store.install(pack)
                if(!update && !full){store.select(k);root(0)}
                else{root(2);go{course(k)}}
            }
        }
        syllabus(pack,null)
    }
}
fun MainActivity.chooseSkill(){
    title("Добавить навык")
    val saved=store.packs.filterKeys{it !in store.pins && store.next(it)!=null}
    if(saved.isNotEmpty()){
        head("Мои курсы")
        for((k,pack) in saved)button(pack.s("title")){store.select(k);root(0)}
    }
    head("Каталог")
    fun add(pack:Obj){
        store.install(pack)
        store.select(pack.s("id"))
        root(0)
    }
    if(CHESS !in store.packs)button("Шахматы"){add(skill(assets.open("chess.lrskill").use{it.readBytes()}))}
    if(BOOK !in store.packs)button("Книжное ремесло"){add(skill(assets.open("bookcraft.lrskill").use{it.readBytes()}))}
    for(pack in Arr(raw("catalog.json")).rows())if(pack.s("id") !in store.packs)
        button(pack.s("title")){add(pack)}
    button("Импортировать .lrskill"){pick{previewSkill(skill(it))}}
}
fun MainActivity.syllabus(pack:Obj,s:Obj?){
    head("Подкурсы")
    for((key,qs) in pack.modules()){
        val node=pack.obj("nodes").obj(key)
        val done=qs.count{s?.b("done:"+it.s("id"))==true}
        box{
            button(node.s("title")+" · "+duration(qs.planned())){
                go{
                    title(node.s("title"));text(node.s("lesson"))
                    if(s!=null)hint("Записано · "+duration(qs.actual(s)))
                    for(q in qs){
                        val prefix=if(s?.b("done:"+q.s("id"))==true)"✓ " else ""
                        button(prefix+q.s("title")+" · "+duration(q.n("minutes"))){go{quest(pack,q,s)}}
                    }
                }
            }
            if(s!=null)meter(done,qs.size,"квестов · "+duration(qs.actual(s)))
        }
    }
}
fun MainActivity.quest(pack:Obj,q:Obj,s:Obj?){
    val key=pack.s("id")
    head(q.s("title"))
    if(key==BOOK){
        val pic=listOf(0,0,1,2,3,2,4,5,6,6,-1,2,3,8,7,7,-1,-1,7,2,7,8,7,3,4,8,5,6,6,8).getOrNull(q.n("day")-1)
        if(pic!=null && pic>=0)picture("book$pic.webp")
    }
    text(q.s("action"));head("Готово, когда");text(q.s("doneWhen"))
    hint("План · "+duration(q.n("minutes"))+"    Записано · "+duration(s?.n("time:"+q.s("id"))?:0))
    if(key==CHESS && q.has("chess"))button("Открыть доску",true){go{board(q)}}
}
fun MainActivity.course(k:String){
    val pack=store.packs.getValue(k)
    val s=store.state(k)
    val q=store.next(k)
    title(pack.s("title"))
    hint("План · ${duration(pack.quests().planned())}    Записано · ${duration(pack.quests().actual(s))}")
    val pinned=k in store.pins
    if(q!=null && !pinned){
        if(store.pins.size<SKILLS_PER_DAY)button("Добавить на сегодня",true){store.select(k);root(0)}
        else hint("На сегодня выбрано 2 из 2")
    }
    if(pinned && !store.started(k))button("Убрать из плана на сегодня"){
        store.removeSelection(k);store.save();root(0)
    }
    if(q==null)head("✓ Курс освоен")
    else if(!s.b("active")){
        button("Начать курс",true){s.put("active",true);changed()}
        text(pack.s("description"))
    }else{
        val date="day:"+store.date
        meter(s.n(date),if(pinned)60 else pack.n("goal"),"мин сегодня")
        box{
            hint(pack.obj("nodes").obj(q.s("node")).s("title"))
            quest(pack,q,s)
            val n=input("Минуты занятия")
            fun log(done:Boolean){
                val id=q.s("id")
                require(store.next(k)?.s("id")==id)
                val add=if(done&&n.text.isBlank())0 else n.num(1440-s.n(date),if(done)0 else 1)
                for(field in listOf(date,"time:$id"))s.put(field,s.n(field)+add)
                if(done)s.put("done:$id",true)
                store.save();render()
            }
            button("Записать время",true){log(false)}
            button("Завершить квест"){log(true)}
        }
        button("Приостановить навык"){
            if(pinned && !store.started(k))store.removeSelection(k)
            s.put("active",false);changed()
        }
    }
    button("Материалы"){go{
        title("Материалы")
        pack.arr("materials").ids().forEach{text(it)}
        val nodes=pack.obj("nodes")
        nodes.keysList().forEach{id->box{
            val node=nodes.obj(id)
            head(node.s("title"));node.arr("requires").ids().forEach{hint("Сначала · "+nodes.obj(it).s("title"))}
            text(node.s("lesson"))
        }}
    }}
    button("Все квесты"){go{syllabus(pack,s)}}
    syllabus(pack,s)
}

fun MainActivity.board(q:Obj){
    val c=q.obj("chess")
    val steps=c.arr("steps").rows()
    val white=c.b("white")
    var index=0
    var from=""
    head(q.s("title"))
    val status=hint("")
    val size=(resources.displayMetrics.widthPixels-dp(32))/8
    val grid=GridLayout(this).apply{columnCount=8}
    attach(grid,size*8)
    val feedback=text(q.s("action"))
    val explain=hint("")
    fun draw(){
        grid.removeAllViews()
        val step=steps[index]
        val pos=step.s("f").replace("/","").replace(Regex("[1-8]")){" ".repeat(it.value.toInt())}
        require(pos.length==64)
        val over=index==steps.lastIndex
        val options=step.optJSONObject("opts")?:Obj()
        status.text=if(over)"✓ Вариант пройден" else (if(white)"Ход белых" else "Ход чёрных")+" · ${index/2+1}"
        fun play(move:String){
            from=""
            if(step.s("u")==move){
                index=minOf(index+2,steps.lastIndex)
                feedback.text=if(index==steps.lastIndex)"Готово" else "Ответ соперника · "+steps[index-1].s("m")
                if(index==steps.lastIndex)explain.text=c.s("line")+"\n"+c.s("why")
            }else feedback.text="Возможный ответ · "+options.s(move)+". Попробуй другую линию."
            draw()
        }
        repeat(64){i->
            val n=if(white)i else 63-i
            val sq="abcdefgh"[n%8].toString()+(8-n/8)
            val piece=pos[n]
            val moves=options.keysList().filter{it.startsWith(from+sq)}
            val square=FrameLayout(this)
            val shade=when{
                from==sq->"#f5bf54"
                from!="" && moves.isNotEmpty()->"#8edc94"
                (n/8+n%8)%2==0->"#dce6d6"
                else->"#6a9582"
            }
            square.setBackgroundColor(Color.parseColor(shade))
            val symbol="kqrbnp".indexOf(piece.lowercaseChar())
            if(symbol>=0)square.addView(TextView(this).apply{
                text=(9818+symbol).toChar().toString();gravity=Gravity.CENTER
                setTextSize(0,size*0.68f);setTextColor(if(piece.isUpperCase())Color.WHITE else Color.BLACK)
                setShadowLayer(2f,1f,1f,Color.DKGRAY)
            },size,size)
            square.addView(TextView(this).apply{text=sq;textSize=8f;setTextColor(Color.DKGRAY)})
            square.contentDescription=sq
            square.setOnClickListener{
                if(!over)when{
                    symbol>=0 && piece.isUpperCase()==white->{from=if(from==sq)"" else sq;draw()}
                    from=="" || moves.isEmpty()->feedback.text="Выбери допустимый ход"
                    moves.size==1->play(moves.first())
                    else->AlertDialog.Builder(this).setItems(moves.toTypedArray()){_,j->play(moves[j])}.show()
                }
            }
            grid.addView(square,android.view.ViewGroup.LayoutParams(size,size))
        }
    }
    draw()
    button("Подсказка"){from=steps[index].s("u").take(2);draw()}
    button("Объяснение"){explain.text=c.s("line")+"\n"+c.s("why")}
    button("Начать заново"){index=0;from="";explain.text="";feedback.text=q.s("action");draw()}
}
