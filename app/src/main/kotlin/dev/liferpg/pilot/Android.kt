package dev.liferpg.pilot

import android.app.*
import android.app.job.*
import android.app.usage.*
import android.content.*
import android.health.connect.*
import android.health.connect.datatypes.*
import android.os.*
import android.provider.Settings
import java.time.*
import java.util.concurrent.Executors

const val NOTICE="LIFE RPG читает разрешённые сводки Health Connect за сегодня по Москве. Шаги заменяют дневной итог. Обновление можно отключить. История сохраняется на устройстве."
class Disclosure:Activity(){
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        setContentView(android.widget.TextView(this).apply{text=NOTICE;textSize=18f;setPadding(44,56,44,40)})
    }
}
val healthPerms=listOf("STEPS","DISTANCE","EXERCISE","ACTIVE_CALORIES_BURNED","SLEEP","HEART_RATE","WEIGHT").map{"android.permission.health.READ_$it"}
fun MainActivity.hasSteps()=Build.VERSION.SDK_INT>=34 && p.b("connected") && checkSelfPermission(healthPerms[0])==0
fun MainActivity.health(){
    title("Health Connect")
    box{
        hint(NOTICE)
        if(Build.VERSION.SDK_INT<34){text("Нужен Android 14 или новее");return@box}
        val out=text(healthText)
        button("Выдать разрешения",true){requestPermissions(healthPerms.toTypedArray(),49)}
        button("Настройки доступа"){startActivity(Intent("android.health.connect.action.MANAGE_HEALTH_PERMISSIONS").putExtra(Intent.EXTRA_PACKAGE_NAME,packageName))}
        if(p.b("connected")){
            button("Обновить"){syncHealth{out.text=healthText}}
            button("Отключить"){readId++;healthText="";p.put("connected",false);changed()}
            syncHealth{out.text=healthText}
        }else if(healthPerms.any{checkSelfPermission(it)==0})button("Включить обновления"){p.put("connected",true);changed()}
    }
}
fun MainActivity.syncHealth(ready:()->Unit={}){
    if(Build.VERSION.SDK_INT>=34 && p.b("connected")) runCatching{Health(this,++readId,ready).read()}.onFailure{healthText="Health Connect недоступен";ready()}
}
@android.annotation.TargetApi(34)
private class Health(val a:MainActivity,val token:Int,val ready:()->Unit){
    private val date=today()
    private val range=TimeInstantRangeFilter.Builder().setStartTime(LocalDate.parse(date).atStartOfDay(MSK).toInstant()).setEndTime(Instant.now()).build()
    private var left=7
    private val lines=Array(7){""}
    private var steps:Int?=null
    private fun finish(){
        if(--left!=0 || token!=a.readId || a.isDestroyed || a.store.date!=date || today()!=date)return
        a.healthText=lines.filter{it.isNotBlank()}.joinToString("\n").ifEmpty{"Нет данных за сегодня"}
        if(a.hasSteps())steps?.let{
            a.day.put("steps",it).put("source","health")
            a.store.save()
            a.healthSteps?.text="Шаги · $it / "+a.store.goals.getInt(1)
            a.updateUsage()
        }
        ready()
    }
    private fun <T:Any> ask(i:Int,type:AggregationType<T>,format:(T)->String){
        if(a.checkSelfPermission(healthPerms[i])!=0)return finish()
        try{
            val q=AggregateRecordsRequest.Builder<T>(range).addAggregationType(type).build()
            a.getSystemService(HealthConnectManager::class.java)!!.aggregate(q,a.mainExecutor,
                object:OutcomeReceiver<AggregateRecordsResponse<T>,HealthConnectException>{
                    override fun onResult(r:AggregateRecordsResponse<T>){r.get(type)?.let{lines[i]=format(it)};finish()}
                    override fun onError(e:HealthConnectException){lines[i]="Показатель недоступен";finish()}
                })
        }catch(e:Exception){finish()}
    }
    fun read(){
        ask(0,StepsRecord.STEPS_COUNT_TOTAL){steps=it.coerceIn(0,999999).toInt();"Шаги · $steps"}
        ask(1,DistanceRecord.DISTANCE_TOTAL){"Дистанция · ${it.inMeters.toInt()} м"}
        ask(2,ExerciseSessionRecord.EXERCISE_DURATION_TOTAL){"Занятия · ${it/60000} мин"}
        ask(3,ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL){"Активность · ${(it.inCalories/1000).toInt()} ккал"}
        ask(4,SleepSessionRecord.SLEEP_DURATION_TOTAL){"Сон · ${it/60000} мин"}
        ask(5,HeartRateRecord.BPM_AVG){"Пульс · $it уд/мин"}
        ask(6,WeightRecord.WEIGHT_AVG){"Вес · ${Math.round(it.inGrams/100)/10.0} кг"}
    }
}
private const val ID=603
val worker=Executors.newSingleThreadExecutor()
class ScreenTimeJob:JobService(){
    override fun onStartJob(params:JobParameters):Boolean{
        worker.execute{runCatching{sample(applicationContext)};jobFinished(params,false)}
        return true
    }
    override fun onStopJob(params:JobParameters)=false
}
fun Context.alerts():Boolean{
    val m=getSystemService(NotificationManager::class.java)!!
    return m.areNotificationsEnabled() && m.getNotificationChannel("focus")?.importance!=NotificationManager.IMPORTANCE_NONE
}
fun sample(c:Context):Int{
    if(Build.VERSION.SDK_INT<28)return -3
    val enabled=c.getSystemService(AppOpsManager::class.java)!!.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,android.os.Process.myUid(),c.packageName)==AppOpsManager.MODE_ALLOWED
    val jobs=c.getSystemService(JobScheduler::class.java)!!
    if(!enabled || !c.alerts()) jobs.cancel(ID)
    else if(jobs.getPendingJob(ID)==null)jobs.schedule(JobInfo.Builder(ID,ComponentName(c,ScreenTimeJob::class.java)).setPeriodic(900000L).setPersisted(true).build())
    if(!enabled)return -1
    val date=today()
    val now=System.currentTimeMillis()
    var cursor=LocalDate.parse(date).atStartOfDay(MSK).toInstant().toEpochMilli()
    val events=c.getSystemService(UsageStatsManager::class.java)!!.queryEvents(cursor-86400000L,now)?:return -2
    val e=UsageEvents.Event()
    var on=false
    var unlocked=false
    var seen=false
    var sum=0L
    fun advance(t:Long){
        if(on && unlocked && t>cursor) sum+=t-cursor
        cursor=maxOf(cursor,t)
    }
    while(events.getNextEvent(e)){
        advance(e.timeStamp)
        when(e.eventType){
            UsageEvents.Event.SCREEN_INTERACTIVE->on=true
            UsageEvents.Event.SCREEN_NON_INTERACTIVE->on=false
            UsageEvents.Event.KEYGUARD_SHOWN->unlocked=false
            UsageEvents.Event.KEYGUARD_HIDDEN->unlocked=true
            UsageEvents.Event.DEVICE_SHUTDOWN,UsageEvents.Event.DEVICE_STARTUP->{on=false;unlocked=false}
            else->continue
        }
        seen=true
    }
    if(!seen)return -2
    advance(now)
    val used=(sum/60000).toInt()
    val prefs=c.getSharedPreferences("focus",0)
    val limit=prefs.getInt("base",180)+if(date==prefs.getString("day",""))prefs.getInt("bonus",0) else 0
    val m=c.getSystemService(NotificationManager::class.java)!!
    if(used<limit)m.cancel(ID)
    else if(c.alerts() && prefs.getString("sent","")!="$date/$limit"){
        m.createNotificationChannel(NotificationChannel("focus","Экранное время",NotificationManager.IMPORTANCE_DEFAULT))
        val action=PendingIntent.getActivity(c,0,Intent(c,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
        m.notify(ID,Notification.Builder(c,"focus").setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle("Дневной лимит исчерпан")
            .setContentText("Время для перерыва. Ещё одна цель даст час.").setContentIntent(action).setAutoCancel(true).build())
        prefs.edit().putString("sent","$date/$limit").apply()
    }
    return used
}
fun MainActivity.refreshUsage(){
    handler.removeCallbacks(refresh);handler.postDelayed(refresh,60000)
    worker.execute{
        val value=runCatching{sample(applicationContext)}.getOrDefault(-2)
        handler.post{if(!isDestroyed){minutes=value;updateUsage()}}
    }
}
fun MainActivity.updateUsage(){
    val total=store.base+store.rewards().size*60
    val value=when(minutes){
        -3->"Нужен Android 9+"
        -2->"Статистика пока недоступна"
        -1->"Разреши доступ к статистике"
        else->"На экране ${duration(minutes)} · "+when{
            total>minutes->"осталось "+duration(total-minutes)
            total==minutes->"лимит исчерпан"
            else->"сверх лимита "+duration(minutes-total)
        }
    }
    usage?.text="Лимит ${duration(total)} · бонус +${store.rewards().size} ч\n$value"
}
fun MainActivity.focus(){
    title("Экранное время")
    box{
        usage=text("");updateUsage()
        button("Доступ к статистике Android"){startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))}
        button("Уведомления о лимите"){
            if(Build.VERSION.SDK_INT>=33 && !alerts() && !getPreferences(0).getBoolean("asked",false)){
                getPreferences(0).edit().putBoolean("asked",true).apply()
                requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"),50)
            }else startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,packageName))
        }
        hint("Учитывается разблокированный экран. В фоне проверка примерно каждые 15 минут. Телефон остаётся доступен.")
    }
    box{
        head("Бонусы за сегодня")
        store.rewards().forEach{text("✓ $it · +1 ч")}
        hint("По часу за цели чтения, шагов, тренировку и 60 минут каждого закреплённого навыка. Сброс в 00:00 МСК.")
    }
    box{
        head("Базовый лимит")
        val h=input("Часы",(store.base/60).toString())
        val m=input("Минуты",(store.base%60).toString())
        button("Сохранить лимит",true){
            val n=h.num(24)*60+m.num(59)
            require(n in 1..1440){"От 1 минуты до суток"}
            p.put("screen_base",n);changed();refreshUsage()
        }
    }
}
