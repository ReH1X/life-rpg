package dev.liferpg.pilot

import android.text.Editable
import android.text.TextWatcher
import android.widget.LinearLayout

const val WRITING="life.study.writing"
const val CODE="life.study.code"
const val LANG="life.study.language"

fun terms(text:String):Map<String,Map<String,String>>{
    val all=linkedMapOf<String,MutableMap<String,String>>()
    var entries=linkedMapOf<String,String>()
    for(line in text.lineSequence().filter{it.isNotBlank()}){
        if(line.startsWith('[')){
            entries=linkedMapOf()
            all[line.removeSurrounding("[","]")]=entries
        }else{
            val (word,body)=line.split('|',limit=2)
            require(word.isNotBlank() && body.isNotBlank() && entries.put(word,body)==null)
        }
    }
    return all
}

fun sameBaseCourse(old:Obj,new:Obj):Boolean{
    if(old.s("id") !in setOf(CODE,LANG) || old.s("id")!=new.s("id") ||
        old.s("author")!="LIFE RPG" || old.s("version")!="1.0.0")return false
    val qs=old.obj("quests")
    val updated=new.obj("quests")
    return qs.length()==10 && qs.keysList().all{key->
        val before=qs.obj(key)
        val after=updated.optJSONObject(key)?:return@all false
        before.keysList().all{it=="day" || before.s(it)==after.s(it)}
    }
}

fun MainActivity.dictionary(k:String){
    var query=""
    go(true){
        questBar("Словарь")
        val base=store.dictionary[k].orEmpty()
        val own=p.optJSONObject("glossary")?.optJSONObject(k)?:Obj()
        val search=input("Термин или часть объяснения",query,false)
        fun edit(word:String?=null){
            go(true){
                questBar(if(word==null)"Новый термин" else "Мой термин")
                box{
                    val name=if(word==null)input("Термин",query,false) else null
                    if(word!=null)head(word)
                    val value=input("Объяснение",word?.let{own.s(it)}?:"",false)
                    value.setSingleLine(false)
                    value.maxLines=8
                    button("Сохранить термин",true){
                        val id=word?:name!!.label(64)
                        if(word==null)require((base.keys+own.keysList()).none{it.equals(id,true)}){"Такой термин уже есть"}
                        own.put(id,value.label(1200))
                        p.put("glossary",(p.optJSONObject("glossary")?:Obj()).put(k,own))
                        query=id
                        store.save()
                        back()
                    }
                    if(word!=null)button("Удалить термин"){
                        android.app.AlertDialog.Builder(this).setMessage("Удалить «$word»?")
                            .setNegativeButton("Отмена",null).setPositiveButton("Удалить"){_,_->
                                own.remove(word);query="";store.save();back()
                            }.show()
                    }
                }
            }
        }
        button("Добавить термин"){edit()}
        val results=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        attach(results,-2)
        val entries=own.keysList().associateWith{own.s(it)}+base
        fun update(){
            results.removeAllViews()
            inside(results){
                val sections=Sections(this)
                val found=entries.filter{(term,meaning)->term.contains(query,true)||meaning.contains(query,true)}
                if(found.isEmpty())hint(if(query.isBlank())"Здесь будут твои термины" else "Ничего не найдено")
                for((word,body) in found)sections.add(word,badge=if(own.has(word))"Мой" else ""){
                    panel{
                        text(body)
                        if(own.has(word))button("Изменить"){edit(word)}
                    }
                }
            }
        }
        update()
        search.addTextChangedListener(object:TextWatcher{
            override fun afterTextChanged(s:Editable?){query=s.toString().trim();update()}
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){}
        })
    }
}

fun Obj.logWriting(date:String,add:Int,words:Int){
    val key="day:$date"
    require(add in 1..(1440-n(key)) && words in 0..999999){"Проверь время и количество слов"}
    put("active",true).put(key,n(key)+add).put("freeTotal",n("freeTotal")+add)
    put("words",optLong("words")+words)
    put("free:$date",n("free:$date")+add)
}

fun MainActivity.writing(s:Obj){
    questBar("Работа над книгой")
    panel{
        pair("Сегодня",briefTime(s.n("day:"+store.date)),true)
        pair("Свободная практика",briefTime(s.n("freeTotal")))
        if(s.optLong("words")>0)pair("Написано слов",s.optLong("words").toString())
    }
    box{
        val time=input("Минуты работы")
        val words=input("Новые слова · необязательно")
        button("Записать время",true){
            val add=time.num(1440,1)
            s.logWriting(store.date,add,if(words.text.isBlank())0 else words.num())
            store.save();back();msg("Записано · "+briefTime(add))
        }
        hint("Если ты уже записал это время в квест, повторно добавлять его не нужно.")
    }
    val dates=s.keysList().filter{it.startsWith("free:")}.sortedDescending()
    if(dates.isNotEmpty())Sections(this).add("Дневник"){
        panel{for(id in dates)pair(id.removePrefix("free:"),briefTime(s.n(id)))}
    }
}
