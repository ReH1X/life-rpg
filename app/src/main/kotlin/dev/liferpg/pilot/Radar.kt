package dev.liferpg.pilot

import android.graphics.*
import android.view.View
import android.view.Gravity
import android.widget.*
import android.app.Dialog
import kotlin.math.*

fun MainActivity.craft(name:String,tint:Int=accent):View{
    val mark=when(name){
        "Писательство"->return symbol("ui_pen",tint,6)
        "Шахматы"->"♟"
        "Иностранные языки"->"Eng"
        "Программирование"->"</>"
        "Книжное ремесло"->return symbol("activity_book",tint,7)
        "Малярное дело"->"🖌"
        "Кулинария"->return symbol("ui_plate",tint,6)
        "Шитьё"->"✂"
        "Вождение"->"🚗"
        "Слесарное дело"->"⚒"
        "Мастер на все руки"->"🛠"
        "Рисование"->return symbol("ui_palette",tint,6)
        "3D-моделирование"->"3D"
        "Автомеханика"->"🔧"
        "Игра на музыкальных инструментах"->"♫"
        else->name.take(1)
    }
    return words(mark,if(mark.length==3)13 else 21,tint,true).apply{
        gravity=Gravity.CENTER
        importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
}
fun MainActivity.radar(values:List<Int>){
    val v=object:View(this){
        var zoom=values.max() in 1..100
        val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        val labels=listOf("Сила","Выносл.","Логика","Память","Внимание","Творч.","Ловкость","Дисц.")
        override fun onDraw(c:Canvas){
            val limit=if(zoom)max(5,values.max().coerceAtMost(1000)) else 1000
            val radius=min(width*.31f,height*.34f)
            c.translate(width/2f,height/2f)
            fun x(i:Int)=sin(i*Math.PI/4).toFloat()
            fun y(i:Int)=-cos(i*Math.PI/4).toFloat()
            fun polygon(r:(Int)->Float)=Path().apply{
                for(i in 0..7){
                    val a=x(i)*r(i);val b=y(i)*r(i)
                    if(i==0)moveTo(a,b) else lineTo(a,b)
                }
                close()
            }
            paint.style=Paint.Style.STROKE;paint.strokeWidth=dp(1).toFloat()
            paint.color=mix(surface,accent,.24f)
            for(j in 1..5)c.drawPath(polygon{radius*j/5},paint)
            for(i in 0..7)c.drawLine(0f,0f,radius*x(i),radius*y(i),paint)
            fun length(i:Int)=radius*values[i].coerceIn(0,limit)/limit
            val shape=polygon(::length)
            paint.style=Paint.Style.FILL;paint.color=mix(surface,accent,.35f)
            c.drawPath(shape,paint)
            paint.style=Paint.Style.STROKE;paint.color=accent;paint.strokeWidth=dp(2).toFloat()
            c.drawPath(shape,paint)
            paint.style=Paint.Style.FILL;paint.textAlign=Paint.Align.CENTER
            paint.textSize=min(dp(12).toFloat(),width/26f)
            for(i in 0..7){
                paint.color=accent
                c.drawCircle(length(i)*x(i),length(i)*y(i),dp(3).toFloat(),paint)
                val tx=x(i)*width*.39f;val ty=y(i)*(radius+dp(22))
                paint.color=ink;c.drawText(labels[i],tx,ty,paint)
                paint.color=accent;c.drawText(values[i].coerceAtMost(1000).toString(),tx,ty+paint.textSize*1.2f,paint)
            }
        }
    }
    box{
        v.contentDescription="Диаграмма характеристик"
        attach(v,dp(264))
        val controls=row()
        fun scaleLabel()=if(v.zoom)"Шкала 0–${max(5,values.max().coerceAtMost(1000))}" else "Шкала 0–1000"
        val scale=words(scaleLabel(),14,accent,true).apply{gravity=Gravity.CENTER}
        val more=words("Подробнее",15,surface,true).apply{gravity=Gravity.CENTER}
        fun describe(){scale.contentDescription=if(v.zoom)"Показать шкалу 0–1000" else "Приблизить"}
        describe()
        touch(scale,mix(surface,accent,.09f),12){
            v.zoom=!v.zoom;scale.text=scaleLabel();describe();v.invalidate()
        }
        touch(more,accent,12){showTraits(values)}
        controls.put(scale,h=dp(48),stretch=true)
        controls.put(more,h=dp(48),stretch=true,left=dp(8))
        attach(controls,-2)
    }
}

private fun MainActivity.showTraits(values:List<Int>){
    val tips=listOf("Силовая тренировка +2","Цель шагов и тренировка +1 каждая","Квест по шахматам или программированию +1","Цель чтения или языковой квест +1","Цель чтения и квест +1 каждый","Книжный или писательский квест +2, час свободного письма +1","Книжный квест и силовая тренировка +1 каждый","Обе цели дня, тренировка и квест +1 каждый")
    val dialog=Dialog(this)
    dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
    val card=LinearLayout(this).apply{
        orientation=LinearLayout.VERTICAL
        background=bg(surface,22)
        setPadding(dp(16),dp(12),dp(16),dp(12))
    }
    val top=row()
    top.put(words("Характеристики",19,ink,true),stretch=true)
    val close=words("×",25,accent).apply{gravity=Gravity.CENTER;contentDescription="Закрыть"}
    touch(close,Color.TRANSPARENT,24){dialog.dismiss()}
    top.put(close,dp(48),dp(48));card.put(top,-1)
    val list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
    var last:android.view.View?=null
    listOf("Сила","Выносливость","Логика","Память","Внимание","Творчество","Ловкость","Дисциплина").forEachIndexed{i,name->
        val value=values[i].coerceIn(0,1000)
        val line=row().apply{minimumHeight=dp(48);setPadding(dp(10),0,dp(10),0)}
        line.put(words(name,15,ink,true),stretch=true)
        line.put(words("$value / 1000",14,accent,true),left=dp(5))
        val tip=words(tips[i],14,muted).apply{
            setPadding(dp(10),dp(6),dp(10),dp(10));visibility=View.GONE
        }
        touch(line,mix(surface,accent,.075f),11){
            val expand=tip.visibility!=View.VISIBLE
            last?.visibility=View.GONE
            if(expand){tip.visibility=View.VISIBLE;last=tip}
        }
        list.put(line,-1,top=dp(4));list.put(tip,-1)
    }
    card.put(ScrollView(this).apply{addView(list,-1,-2)},-1)
    dialog.setContentView(card)
    dialog.window?.apply{
        setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
        setLayout(min(dp(440),resources.displayMetrics.widthPixels-dp(32)), -2)
        setDimAmount(.46f)
    }
    dialog.show()
}
