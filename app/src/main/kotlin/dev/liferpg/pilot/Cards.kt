package dev.liferpg.pilot

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.*

internal val MainActivity.green get()=if(p.n("theme") in 6..7)accent else Color.parseColor(if(isDarkTheme)"#7CE2B5" else "#176448")
internal val MainActivity.questFill get()=mix(surface,green,if(isDarkTheme).145f else .115f)
internal fun MainActivity.row()=LinearLayout(this).also{it.gravity=Gravity.CENTER_VERTICAL}
internal fun LinearLayout.put(v:View,w:Int=-2,h:Int=-2,stretch:Boolean=false,left:Int=0,top:Int=0){
    addView(v,LinearLayout.LayoutParams(if(stretch)0 else w,h,if(stretch)1f else 0f).apply{
        setMargins(left,top,0,0)
    })
}
internal fun MainActivity.words(value:String,size:Int=16,tint:Int=ink,strong:Boolean=false)=TextView(this).also{
    it.text=value
    it.textSize=size.toFloat()
    it.setTextColor(tint)
    it.includeFontPadding=false
    if(strong)it.typeface=Typeface.DEFAULT_BOLD
}
internal fun MainActivity.arrow(angle:Float=0f)=ImageView(this).also{
    it.setImageResource(resources.getIdentifier("activity_next","drawable",packageName))
    it.setColorFilter(muted)
    it.rotation=angle
    it.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
}
internal fun MainActivity.touch(view:View,fill:Int,radius:Int=14,action:()->Unit){
    view.background=RippleDrawable(ColorStateList.valueOf((green and 0xffffff) or 0x24000000),
        bg(fill,radius),bg(Color.WHITE,radius))
    clickCard(view,action)
}
internal fun MainActivity.pill(value:String,marked:Boolean=false)=words(value,13,if(marked)green else muted,true).also{
    it.background=bg(if(marked)questFill else mix(surface,muted,.09f),10)
    it.setPadding(dp(9),dp(5),dp(9),dp(5))
}

fun MainActivity.questBar(name:String,help:(()->Unit)?=null){
    val bar=row()
    val prev=arrow(180f)
    prev.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_YES
    prev.contentDescription="Назад"
    prev.setPadding(dp(10),dp(12),dp(14),dp(12))
    touch(prev,Color.TRANSPARENT,24){back()}
    bar.put(prev,dp(48),dp(48))
    bar.put(words(name,21,ink,true),stretch=true)
    if(help!=null){
        val ask=words("?",18,accent,true).apply{
            gravity=Gravity.CENTER
            contentDescription="Справка"
        }
        touch(ask,surface,24,help)
        bar.put(ask,dp(48),dp(48),left=dp(6))
    }
    bar.setPadding(0,0,0,dp(10))
    attach(bar,-2)
}
internal fun MainActivity.topBar(name:String,help:()->Unit){
    val bar=row()
    bar.put(words(name,25,ink,true),stretch=true)
    val ask=words("?",18,accent,true).apply{gravity=Gravity.CENTER;contentDescription="Справка"}
    touch(ask,surface,24,help)
    bar.put(ask,dp(48),dp(48),left=dp(8))
    bar.setPadding(0,0,0,dp(5))
    attach(bar,-2)
}
internal fun MainActivity.symbol(key:String,tint:Int=accent,pad:Int=0)=ImageView(this).also{
    it.setImageResource(resources.getIdentifier(key,"drawable",packageName))
    it.setColorFilter(tint)
    it.setPadding(dp(pad),dp(pad),dp(pad),dp(pad))
    it.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
}
internal fun MainActivity.space(h:Int)=attach(View(this),dp(h))
internal fun MainActivity.barLine(n:Int,total:Int,tint:Int=accent){
    val line=Track(this,tint,mix(surface,tint,.19f))
    line.show(n,total)
    attach(line,dp(5))
}
internal fun MainActivity.pair(label:String,note:String,big:Boolean=false){
    val v=row()
    v.put(words(label,if(big)20 else 15,ink,true),stretch=true)
    if(note.isNotEmpty())v.put(words(note,14,muted),left=dp(6))
    attach(v,-2)
}
internal fun MainActivity.actions(vararg entries:Pair<String,()->Unit>){
    val panel=row()
    entries.forEachIndexed{i,(title,act)->
        val link=words(title,14,accent,true).apply{gravity=Gravity.CENTER;minHeight=dp(48)}
        touch(link,mix(surface,accent,.06f),12,act)
        panel.put(link,stretch=true,left=if(i==0)0 else dp(8))
    }
    attach(panel,-2)
}
internal fun MainActivity.menuRow(label:String,key:String="",badge:String="",sub:Boolean=false,
    subtitle:String="",angle:Float=0f,onClick:()->Unit):LinearLayout{
    val host=LinearLayout(this)
    val v=row()
    v.minimumHeight=dp(if(sub)52 else 60)
    v.setPadding(dp(13),dp(10),dp(12),dp(10))
    if(key.isNotBlank()){
        val image=symbol(key,accent,7)
        image.background=bg(mix(surface,accent,.105f),11)
        v.put(image,dp(35),dp(35))
    }
    val lines=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
    lines.put(words(label,if(sub)15 else 16,ink,true),-1)
    if(subtitle.isNotBlank())lines.put(words(subtitle,13,muted),-1,top=dp(4))
    v.put(lines,stretch=true,left=if(key=="")0 else dp(11))
    if(badge.isNotBlank())v.put(words(badge,13,muted,true),left=dp(5))
    v.put(arrow(angle),dp(17),dp(17),left=dp(7))
    touch(v,if(sub)questFill else surface,14,onClick)
    host.put(v,-1,left=if(sub)dp(12) else 0,top=dp(if(sub)6 else 9))
    attach(host,-2)
    return v
}

// Keep one section open. Preserve the selected section on navigation and rebind on return.
internal class Sections(private val a:MainActivity,private var selected:String?=null,
                        private val remember:(String?)->Unit={}){
    private var visible:LinearLayout?=null
    private var indicator:View?=null
    fun add(label:String,key:String="",badge:String="",body:()->Unit){
        val list=LinearLayout(a).apply{orientation=LinearLayout.VERTICAL}
        fun show(tile:LinearLayout){
            if(list.childCount==0)a.inside(list,body)
            list.visibility=View.VISIBLE
            visible=list
            indicator=tile.getChildAt(tile.childCount-1)
            indicator?.rotation=270f
        }
        lateinit var tile:LinearLayout
        tile=a.menuRow(label,key,badge,angle=90f){
            visible?.visibility=View.GONE
            indicator?.rotation=90f
            if(selected==label){
                selected=null;visible=null;indicator=null
            }else{
                selected=label
                show(tile)
                list.alpha=0f
                list.translationY=-a.dp(6).toFloat()
                list.animate().translationY(0f).alpha(1f).setDuration(160).start()
                a.revealGroup(tile)
            }
            remember(selected)
        }
        a.attach(list,-2)
        if(selected==label)show(tile) else list.visibility=View.GONE
    }
}
