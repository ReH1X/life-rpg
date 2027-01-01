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
fun MainActivity.previewSkill(pack:Obj)=openCourse(pack.s("id"),pack)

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
fun MainActivity.openBoard(q:Obj){
    var index=0
    var from=""
    go(true){
        val c=q.obj("chess")
        val steps=c.arr("steps").rows()
        val white=c.b("white")
        questBar(q.s("title")){go(true){questText("Объяснение",c.s("why"))}}
        val status=hint("")
        val size=(resources.displayMetrics.widthPixels-dp(32))/8
        val grid=GridLayout(this).apply{columnCount=8}
        attach(grid,size*8)
        val feedback=text(q.s("action"))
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
        button("Разбор ходов"){go(true){questText("Разбор ходов",c.s("line")+"\n\n"+c.s("why"))}}
        button("Начать заново"){index=0;from="";feedback.text=q.s("action");draw()}
    }
}
