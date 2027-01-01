package dev.liferpg.pilot

import android.graphics.BitmapFactory
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import kotlin.math.roundToInt

private val names=listOf("Ккал","Белки, г","Жиры, г","Углеводы, г")
private val short=listOf("ккал","Б","Ж","У")
private val icons=listOf("ui_fire","ui_protein","ui_fat","ui_carb")
private val dayColors=listOf("#AE481A","#2262A2","#91600B","#217050")
private val nightColors=listOf("#FFAA74","#8DC8FF","#F0C46A","#77E1AD")
private fun MainActivity.tone(i:Int)=Color.parseColor((if(p.n("theme") in 1..3)nightColors else dayColors)[i])
fun mealTotal(meals:Arr,i:Int)=(0 until meals.length()).sumOf{meals.getJSONArray(it).getDouble(3+i)}.roundToInt()
fun serving(r:Arr,value:String):Arr{
    val v=value.trim().replace(',','.')
    require(v.matches(Regex("[0-9]{1,2}([.][0-9]{1,2})?")) && v.toDouble()>0){"Например, 0,5"}
    val food=Arr().put("").put(r.getString(1)+" × "+v).put("")
    for(j in 3..6)food.put(r.getDouble(j)*v.toDouble())
    return food
}
private fun MainActivity.metric(i:Int,n:Int,goal:Int?=null):LinearLayout{
    val line=row()
    val color=tone(i)
    val caption=when{
        goal!=null->"${short[i]} $n/$goal"
        i==0->"$n ккал"
        else->"${short[i]} $n г"
    }
    val spoken=listOf("килокалорий","белков","жиров","углеводов")[i]
    line.contentDescription=if(goal==null)"$spoken $n" else "$spoken $n из $goal"
    line.put(symbol(icons[i],color),dp(17),dp(17))
    line.put(words(caption,if(goal==null)13 else 12,ink,true),stretch=true,left=dp(4))
    return line
}
private fun MainActivity.nutrients(r:Arr):LinearLayout{
    val panel=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
    val cols=if(resources.configuration.fontScale>1.3f || resources.configuration.screenWidthDp<320)1 else 2
    for(i in 0..3 step cols){
        val pair=row()
        for(j in i until i+cols)pair.put(metric(j,r.getDouble(j+3).roundToInt()),stretch=true)
        panel.put(pair,-1,top=if(i==0)0 else dp(7))
    }
    return panel
}
private fun MainActivity.mealCard(i:Int,r:Arr,open:Boolean){
    val frame=row()
    val container=LinearLayout(this)
    val photo=ImageView(this).apply{
        val bitmap=assets.open("food$i.webp").use{BitmapFactory.decodeStream(it)}
        setImageBitmap(bitmap)
        scaleType=ImageView.ScaleType.CENTER_CROP
        background=bg(mix(surface,accent,.07f),12)
        clipToOutline=true
        importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    val width=resources.configuration.screenWidthDp
    val thumb=dp(((width-32)*.29f).toInt().coerceIn(68,108)).coerceAtMost(320)
    frame.put(photo,thumb,(thumb*1.14f).toInt().coerceAtMost(354))
    val info=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
    if(open)info.put(words(r.getString(1),16,ink,true),-1)
    info.put(nutrients(r),-1,top=if(open)dp(9) else 0)
    if(open){
        val recipeLink=row()
        recipeLink.gravity=Gravity.CENTER_VERTICAL
        recipeLink.minimumHeight=dp(34)
        recipeLink.put(words("Рецепт",14,accent,true))
        recipeLink.put(arrow(),dp(15),dp(15),left=dp(4))
        info.put(recipeLink,-1,top=dp(3))
        touch(frame,surface,16){go(true){recipe(r,i)}}
    }else frame.background=bg(surface,16)
    frame.setPadding(dp(11),dp(11),dp(9),dp(11))
    frame.put(info,stretch=true,left=dp(12))
    container.put(frame,-1,top=dp(8))
    attach(container,-2)
}
private fun MainActivity.recipe(r:Arr,i:Int){
    val parts=r.getString(2).split("\n\n")
    questBar(r.getString(1)){go(true){questText("О порции",parts.first()+"\n\nКБЖУ приблизительные.")}}
    mealCard(i,r,false)
    val list=Sections(this,"Ингредиенты")
    list.add("Ингредиенты","ui_list"){panel{text(parts[1],15)}}
    list.add("Приготовление","ui_plate"){
        panel{for(step in parts.drop(2))text(step,15)}
    }
    box{
        val portion=input("Число порций","1")
        button("Добавить в дневник",true){
            day.arr("meals").put(serving(r,portion.label()))
            store.save();back()
            msg("Добавлено в дневник")
        }
    }
}
private fun MainActivity.mealForm(goal:Boolean){
    go(true){
        questBar(if(goal)"Изменить цели" else "Своё блюдо")
        box{
            val name=if(goal)null else input("Название",num=false)
            val fields=names.mapIndexed{i,t->input(t,if(goal)p.arr("food").getString(i)else "")}
            button("Сохранить",true){
                val values=fields.mapIndexed{i,e->e.num(99999,if(goal||i==0)1 else 0)}
                if(goal)p.put("food",Arr(values)) else day.arr("meals").put(Arr(listOf("",name!!.label(),"")+values))
                store.save();back()
            }
        }
    }
}
fun MainActivity.food(){
    val meals=day.arr("meals")
    val targets=p.arr("food")
    topBar("Питание"){
        go(true){
            questBar("О питании")
            box{
                head("КБЖУ на порцию")
                hint("Значения приблизительные. В дневнике учитывается выбранное число порций.")
                names.forEachIndexed{i,n->
                    val line=row()
                    line.setPadding(0,dp(8),0,dp(8))
                    line.put(symbol(icons[i],tone(i)),dp(20),dp(20))
                    line.put(words(n),stretch=true,left=dp(8))
                    line.put(words("${mealTotal(meals,i)} / ${targets.getInt(i)}",14,muted))
                    attach(line,-2)
                }
                button("Изменить цели",true){mealForm(true)}
            }
        }
    }
    panel{
        val kcal=mealTotal(meals,0)
        pair("Сегодня","$kcal / ${targets.getInt(0)} ккал",true)
        space(10);barLine(kcal,targets.getInt(0));space(12)
        val totals=row()
        for(i in 1..3)totals.put(metric(i,mealTotal(meals,i)),stretch=true)
        attach(totals,-2)
    }
    actions("Дневник · ${meals.length()}" to {
        go(true){
            questBar("Дневник питания")
            button("Записать своё блюдо",true){mealForm(false)}
            if(meals.length()==0)hint("Сегодня записей нет")
            for(i in meals.length()-1 downTo 0)box{
                val r=meals.getJSONArray(i)
                head(r.getString(1));space(6);attach(nutrients(r),-2)
                button("Убрать запись"){meals.remove(i);changed()}
            }
        }
    },"＋ Своё блюдо" to {mealForm(false)})
    val menu=Arr(raw("menu.json"))
    val groups=(0 until menu.length()).groupBy{menu.getJSONArray(it).getString(0)}
    val list=Sections(this,mealGroup){mealGroup=it.orEmpty()}
    groups.forEach{(name,ids)->
        list.add(name,badge=ids.size.toString()){for(i in ids)mealCard(i,menu.getJSONArray(i),true)}
    }
}
