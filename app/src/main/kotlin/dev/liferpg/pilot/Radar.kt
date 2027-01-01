package dev.liferpg.pilot

import android.graphics.*
import android.view.View
import android.view.Gravity
import kotlin.math.*

fun MainActivity.craft(name:String,tint:Int=accent):View{
    val mark=when(name){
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
        var zoom=false
        val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        val labels=listOf("Сила","Выносл.","Логика","Память","Внимание","Творч.","Ловкость","Дисц.")
        override fun onDraw(c:Canvas){
            val limit=if(zoom)max(5,values.max().coerceAtMost(100)) else 100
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
                paint.color=accent;c.drawText(values[i].coerceAtMost(100).toString(),tx,ty+paint.textSize*1.2f,paint)
            }
        }
    }
    box{
        attach(v,dp(280))
        actions("Шкала 0–100" to {v.zoom=false;v.invalidate()},"Приблизить" to {v.zoom=true;v.invalidate()})
    }
}
