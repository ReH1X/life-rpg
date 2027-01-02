package dev.liferpg.pilot

import android.content.Context
import android.graphics.Color
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

// Half-open intervals. Merge overlapping heartbeats and clip both sides to the day.
data class Span(val start:Long,val end:Long)
fun spans(value:String,from:Long,to:Long):List<Span>{
    val list=mutableListOf<Span>()
    for(part in value.split(',')){
        val start=part.substringBefore('/').toLongOrNull()?:continue
        val end=part.substringAfter('/').toLongOrNull()?:continue
        if(start>=end || start>=to || end<=from)continue
        val a=maxOf(from,start);val b=minOf(to,end)
        val prev=list.lastOrNull()
        if(prev!=null && prev.end>=a)list[list.lastIndex]=Span(minOf(prev.start,a),maxOf(prev.end,b))
        else list.add(Span(a,b))
    }
    return list
}
fun List<Span>.overlap(a:Long,b:Long)=sumOf{maxOf(0L,minOf(it.end,b)-maxOf(it.start,a))}
val MainActivity.overColor get()=Color.parseColor(if(isDarkTheme)"#FF9698" else "#B02331")
fun Context.focusPrefs()=getSharedPreferences("focus",0)
fun LocalDate.ms()=atStartOfDay(MSK).toInstant().toEpochMilli()
class CoachClock(private val ctx:Context){
    private var since=0L
    fun mark(active:Boolean,flush:Boolean=false,now:Long=System.currentTimeMillis()){
        if(since!=0L && (!active || flush || now-since>=15000)){
            var t=since
            val prefs=ctx.focusPrefs()
            while(t<now && now-t<86400000L){
                val date=Instant.ofEpochMilli(t).atZone(MSK).toLocalDate()
                val until=minOf(now,date.plusDays(1).ms())
                val key="coach:$date"
                val raw=prefs.getString(key,"").orEmpty()
                val ranges=spans("$raw,$t/$until",date.ms(),until)
                prefs.edit().putString(key,ranges.joinToString(","){"${it.start}/${it.end}"}).apply()
                t=until
            }
            since=0L
        }
        if(active && since==0L)since=now
    }
}
fun MainActivity.manualMinutes():Int?=day.optInt(MANUAL,-1).takeIf{it in 0..1440}?.let{
    (it-day.n("manualCoach")).coerceAtLeast(0)
}

data class ScreenDay(val date:LocalDate,val used:Int,val limit:Int){
    val excess get()=maxOf(0,used-limit)
}
fun Context.screenDays(profile:Obj,now:LocalDate):List<ScreenDay>{
    val data=focusPrefs().all
    val entries=profile.obj("days")
    val keys=entries.keysList()+data.keys.filter{it.startsWith("net:")}.map{it.removePrefix("net:")}
    return keys.distinct().sortedDescending().mapNotNull{key->
        val date=LocalDate.parse(key)
        if(date>now)return@mapNotNull null
        val day=entries.optJSONObject(key)
        val used=data["net:$key"] as? Int ?: day?.let{
            if(it.has(MANUAL))maxOf(0,it.n(MANUAL)-it.n("manualCoach")) else null
        }?:return@mapNotNull null
        val limit=day?.optInt("limitSnapshot",-1)?.takeIf{it>=0} ?: data["limit:$key"] as? Int ?: return@mapNotNull null
        ScreenDay(date,used,limit)
    }
}
data class WindowStats(val start:LocalDate,val end:LocalDate,val rows:List<ScreenDay>){
    val excess get()=rows.sumOf{it.excess}
    val total get()=rows.sumOf{it.used}
    val length get()=(end.toEpochDay()-start.toEpochDay()).toInt()+1
}
fun period(days:List<ScreenDay>,date:LocalDate,month:Boolean,back:Int=0):WindowStats{
    val start=if(month)date.withDayOfMonth(1).minusMonths(back.toLong())
        else date.minusDays(date.dayOfWeek.value-1L).minusWeeks(back.toLong())
    val end=if(back==0)date else if(month)start.plusMonths(1).minusDays(1) else start.plusDays(6)
    return WindowStats(start,end,days.filter{it.date in start..end})
}
private fun change(current:WindowStats,older:WindowStats):String{
    if(current.rows.isEmpty() || older.rows.isEmpty())return "Для сравнения пока мало данных"
    if(current.rows.size!=current.length || older.rows.size!=older.length)return "Неполные данные · сравнение отложено"
    val n=current.excess-older.excess
    return if(n==0)"Превышение без изменений" else if(n>0)"Превышение выросло на "+briefTime(n)
        else "Превышение снизилось на "+briefTime(-n)
}
fun MainActivity.timeReport(){
    questBar("Итоги времени"){go(true){questText("Как считать","Суммируем превышение отдельно за каждый день с учётом заработанных часов. Нулевые дни без измерений не подставляем. Неделя начинается с понедельника, смена дня — в полночь по Москве. Текущий период сравнивается с теми же днями прошлого, закрытые периоды — целиком.")}}
    val date=LocalDate.parse(store.date)
    val days=screenDays(p,date).toMutableList()
    val now=screenReading.used?:manualMinutes()
    if(now!=null){
        days.removeAll{it.date==date}
        days.add(0,ScreenDay(date,now,store.base+store.rewards().size*60))
    }
    val fmt=DateTimeFormatter.ofPattern("d MMM",Locale("ru"))
    fun periodCard(q:WindowStats){
        pair("${q.start.format(fmt)} — ${q.end.format(fmt)}","${q.rows.size} / ${q.length} дн.")
        if(q.rows.isEmpty()){hint("Нет измерений");return}
        text("На экране · "+briefTime(q.total),15)
        text("Сверх лимита · "+briefTime(q.excess),16,if(q.excess>0)overColor else green,true)
    }
    for(month in listOf(false,true)){
        val cur=period(days,date,month)
        val last=period(days,date,month,1)
        val older=period(days,date,month,2)
        val cutoff=minOf(last.end,last.start.plusDays(cur.length-1L))
        val peer=WindowStats(last.start,cutoff,last.rows.filter{it.date<=cutoff})
        val same=WindowStats(cur.start,cur.start.plusDays(peer.length-1L),cur.rows.filter{it.date<cur.start.plusDays(peer.length.toLong())})
        panel{
            head(if(month)"Этот месяц" else "Эта неделя")
            periodCard(cur)
            hint(change(same,peer))
        }
        Sections(this).add(if(month)"Прошлый месяц" else "Прошлая неделя","ui_calendar"){
            box{periodCard(last);hint(change(last,older))}
            box{periodCard(older)}
        }
    }
    if(days.isNotEmpty()){
        val groups=Sections(this)
        for((m,entries) in days.groupBy{YearMonth.from(it.date)}){
            groups.add("По дням · $m","ui_clock"){
                box{for(d in entries){
                    pair(d.date.format(fmt),briefTime(d.used)+" из "+briefTime(d.limit))
                    if(d.excess>0)text("+ "+briefTime(d.excess),14,overColor,true)
                    space(8)
                }}
            }
        }
    }
}
