package dev.liferpg.pilot

import android.Manifest
import android.content.*
import android.graphics.*
import android.location.*
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import java.util.Locale
import kotlin.math.*
import kotlin.random.Random

const val MAP_REQUEST=74
private const val EARTH=6371008.8
private const val HOUR=3600000L
const val PICKUP_METERS=60
data class Geo(val lat:Double,val lon:Double){
    fun towards(degrees:Double,meters:Double):Geo{
        val a=Math.toRadians(lat);val b=Math.toRadians(degrees);val d=meters/EARTH
        val y=asin((sin(a)*cos(d)+cos(a)*sin(d)*cos(b)).coerceIn(-1.0,1.0))
        val x=atan2(sin(b)*sin(d)*cos(a),cos(d)-sin(a)*sin(y))
        return Geo(Math.toDegrees(y),(lon+Math.toDegrees(x)+540.0)%360-180)
    }
    fun relative(other:Geo):Vector{
        val a=Math.toRadians(lat);val b=Math.toRadians(other.lat);val dx=Math.toRadians(other.lon-lon)
        val hav=sin((b-a)/2).pow(2)+cos(a)*cos(b)*sin(dx/2).pow(2)
        val angle=atan2(sin(dx)*cos(b),cos(a)*sin(b)-sin(a)*cos(b)*cos(dx))
        return Vector(2*EARTH*asin(sqrt(hav.coerceIn(0.0,1.0))),angle)
    }
}
data class Vector(val meters:Double,val angle:Double){
    fun label():String{
        val dir=listOf("С","СВ","В","ЮВ","Ю","ЮЗ","З","СЗ")[((angle*4/PI).roundToInt()+8)%8]
        return if(meters>=1000)"%.2f км · %s".format(Locale("ru"),meters/1000,dir) else "${meters.roundToInt()} м · $dir"
    }
}
enum class Gem(val label:String,val hours:Int,val reward:Int,val tone:String,val dark:String){
    COMMON("Обычный",1,1,"#007C76","#4EE7D8"),
    RARE("Редкий",5,5,"#7540B5","#CEAAFF"),
    LEGEND("Легендарный",24,15,"#AE5700","#FFBF58");
    val period get()=hours*HOUR
    fun radius(r:Random)=when(this){COMMON->r.nextInt(500,1001);RARE->3000;LEGEND->7000}
}
fun Obj.point()=Geo(getDouble("lat"),getDouble("lon"))
fun Obj.refreshGems(location:Geo,now:Long,random:Random=Random.Default):Boolean{
    var changed=false
    if(!has("epoch"))put("epoch",now)
    for(type in Gem.values()){
        val slot=maxOf(0L,now-getLong("epoch"))/type.period
        if(optJSONObject(type.name)?.optLong("slot",-1L)?.let{it>=slot}==true)continue
        val target=location.towards(random.nextDouble(360.0),type.radius(random).toDouble())
        put(type.name,Obj().put("slot",slot).put("until",getLong("epoch")+(slot+1)*type.period)
            .put("lat",target.lat).put("lon",target.lon))
        changed=true
    }
    return changed
}
fun Obj.collect(type:Gem,location:Geo,now:Long,accuracy:Float,age:Long):Int{
    val gem=obj(type.name)
    require(age in 0..30000 && accuracy>0 && accuracy<=35){"Дождись точного сигнала GPS"}
    require(now in getLong("epoch") until gem.getLong("until") && !gem.b("taken")){"Точка уже недоступна"}
    require(location.relative(gem.point()).meters<=PICKUP_METERS){"Подойди ближе к кристаллу"}
    gem.put("taken",true)
    gem.remove("lat");gem.remove("lon")
    put("balance",n("balance")+type.reward)
    put("found",n("found")+1)
    return type.reward
}
val Obj.crystals get()=optJSONObject("gems")?.n("balance")?:0

// Only the foreground map owns a location subscription. Never persist a trail.
class CrystalMap(private val a:MainActivity):LocationListener{
    private val gps get()=a.getSystemService(LocationManager::class.java)
    private var subscribed=false
    var visible=false
    var resumed=false
    private var fix:Location?=null
    private var scale=0
    private var lastDraw=0L
    private var error=""
    private fun fine()=a.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==0
    private fun enabled()=runCatching{gps?.isProviderEnabled(LocationManager.GPS_PROVIDER)==true}.getOrDefault(false)
    fun sync(){
        if(!visible || !resumed || !fine() || !enabled()){
            if(subscribed)runCatching{gps?.removeUpdates(this)}
            subscribed=false;fix=null
            return
        }
        if(!subscribed)runCatching{
            gps!!.requestLocationUpdates(LocationManager.GPS_PROVIDER,3000L,0f,this)
            subscribed=true
        }.onFailure{error="GPS недоступен. Проверь разрешение и геолокацию."}
    }
    private fun age(l:Location)=(SystemClock.elapsedRealtimeNanos()-l.elapsedRealtimeNanos)/1000000L
    private fun valid()=fix?.takeIf{it.hasAccuracy() && it.accuracy>0 && it.accuracy<=35 && age(it) in 0..30000}
    private fun update(){
        if(!visible || !resumed)return
        lastDraw=SystemClock.elapsedRealtime()
        val l=valid()
        if(l!=null){
            val data=a.p.optJSONObject("gems")?:Obj().also{a.p.put("gems",it)}
            if(data.refreshGems(Geo(l.latitude,l.longitude),System.currentTimeMillis()))a.store.save()
        }
        a.render(true)
    }
    fun pulse(){
        if(visible && resumed && SystemClock.elapsedRealtime()-lastDraw>10000L)update()
    }
    override fun onLocationChanged(location:Location){
        if(!visible || !resumed || !fine())return
        error="";fix=location
        update()
    }
    override fun onProviderEnabled(provider:String){update()}
    override fun onProviderDisabled(provider:String){fix=null;update()}
    @Deprecated("Compatibility with older Android versions")
    override fun onStatusChanged(provider:String,status:Int,extras:Bundle?){}
    fun show()=with(a){
        visible=true
        questBar("Карта кристаллов"){go(true){questText("Кристаллы","Каждый вид имеет одну активную точку. Первая тройка появится при точном GPS. Обновление от первого поиска — раз в час, 5 часов и 24 часа. Пропущенные точки не копятся.\n\nОбычный · 500–1000 м · +1\nРедкий · 3 км · +5\nЛегендарный · 7 км · +15\n\nСевер сверху. Расстояния по прямой. Подойди на 60 м и нажми «Собрать». Карта не проверяет дороги, воду и ограждения. Оставайся в доступных общественных местах. Опасную точку пропусти.\n\nGPS работает только на этом экране. Координаты целей хранятся на телефоне. Кнопка «На карте» передаёт выбранную цель приложению карт.")}}
        val data=p.optJSONObject("gems")
        panel{pair("Кристаллы",p.crystals.toString(),true)}
        if(!fine()){
            box{
                text("Для поиска нужен точный GPS. Местоположение используется только при открытой карте.")
                button("Включить поиск",true){
                    requestPermissions(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.ACCESS_FINE_LOCATION),MAP_REQUEST)
                }
                button("Настройки приложения"){startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:$packageName")))}
            }
        }else if(!enabled())button("Включить геолокацию",true){startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))}
        else {
            val l=valid()
            if(l==null || data==null)box{
                head(if(error.isEmpty())"Ищу точный сигнал GPS" else error)
                hint("Выйди на открытое место. Нужна точность до 35 м.")
                button("Повторить поиск"){sync();update()}
            }else{
                val center=Geo(l.latitude,l.longitude)
                val now=System.currentTimeMillis()
                val remaining=Gem.values().filter{!data.obj(it.name).b("taken") && data.obj(it.name).getLong("until")>now}
                val targets=remaining.associateWith{center.relative(data.obj(it.name).point())}
                val extent=when(scale){1->1200.0;2->3500.0;else->maxOf(7500.0,(targets.values.maxOfOrNull{it.meters}?:0.0)*1.08)}
                fun tint(type:Gem)=Color.parseColor(if(isDarkTheme)type.dark else type.tone)
                box{
                    val canvasView=object:View(a){
                        val brush=Paint(Paint.ANTI_ALIAS_FLAG)
                        override fun onDraw(c:Canvas){
                            val r=minOf(width,height)*.417f
                            c.translate(width/2f,height/2f)
                            brush.style=Paint.Style.STROKE;brush.strokeWidth=dp(1).toFloat()
                            brush.color=mix(surface,accent,.16f)
                            for(i in 1..4)c.drawCircle(0f,0f,r*i/4f,brush)
                            c.drawLine(-r,0f,r,0f,brush);c.drawLine(0f,-r,0f,r,brush)
                            brush.style=Paint.Style.FILL;brush.color=muted;brush.textAlign=Paint.Align.CENTER;brush.textSize=dp(11).toFloat()
                            c.drawText("С",0f,-r-dp(6),brush);c.drawText("Ю",0f,r+dp(13),brush)
                            c.drawText("З",-r-dp(11),dp(4).toFloat(),brush);c.drawText("В",r+dp(11),dp(4).toFloat(),brush)
                            brush.color=mix(surface,accent,.20f);c.drawCircle(0f,0f,dp(11).toFloat(),brush)
                            brush.color=accent;c.drawCircle(0f,0f,dp(5).toFloat(),brush)
                            for((gem,v) in targets){
                                if(v.meters>extent)continue
                                val d=(r*v.meters/extent).toFloat()
                                c.save();c.translate(d*sin(v.angle).toFloat(),-d*cos(v.angle).toFloat())
                                val h=dp(7+gem.ordinal*2).toFloat()
                                val diamond=Path().apply{moveTo(0f,-h);lineTo(h*.8f,0f);lineTo(0f,h);lineTo(-h*.8f,0f);close()}
                                brush.color=surface;brush.style=Paint.Style.STROKE;brush.strokeWidth=dp(3).toFloat();c.drawPath(diamond,brush)
                                brush.style=Paint.Style.FILL;brush.color=tint(gem);c.drawPath(diamond,brush)
                                brush.color=mix(surface,tint(gem),.48f)
                                c.drawPath(Path().apply{moveTo(0f,-h);lineTo(0f,h);lineTo(-h*.8f,0f);close()},brush)
                                c.restore()
                            }
                        }
                    }
                    canvasView.contentDescription="Карта GPS · север сверху"
                    attach(canvasView,dp(244))
                    pair("Радиус %.1f км".format(Locale("ru"),extent/1000),"GPS ±${l.accuracy.roundToInt()} м")
                    actions("1,2 км" to {scale=1;render(true)},"3,5 км" to {scale=2;render(true)},"Все" to {scale=0;render(true)})
                }
                for(type in Gem.values())box{
                    val g=data.obj(type.name)
                    val v=targets[type]
                    val label=row()
                    label.put(symbol("activity_gem",tint(type)),dp(20),dp(20))
                    label.put(words(type.label+"  +"+type.reward,16,tint(type),true),stretch=true,left=dp(7))
                    label.put(words(v?.label()?:"Собран",14,muted))
                    attach(label,-2)
                    hint("Обновление через "+briefTime(maxOf(1,((g.getLong("until")-now+59999L)/60000).toInt())))
                    if(v!=null){
                        if(v.meters<=PICKUP_METERS)button("Собрать +${type.reward}",true){
                            val current=requireNotNull(valid()){"Дождись точного GPS"}
                            val reward=data.collect(type,Geo(current.latitude,current.longitude),System.currentTimeMillis(),current.accuracy,age(current))
                            changed();msg("Кристаллы +$reward")
                        }else button("На карте"){
                            val pt=g.point()
                            val intent=Intent(Intent.ACTION_VIEW,Uri.parse("geo:${pt.lat},${pt.lon}?q=${pt.lat},${pt.lon}"))
                            runCatching{startActivity(intent)}.onFailure{msg("На устройстве нет приложения карт")}
                        }
                    }
                }
            }
        }
        hint("Расстояние по прямой. Не заходи на закрытую территорию, на лёд или проезжую часть ради награды.")
    }
}
