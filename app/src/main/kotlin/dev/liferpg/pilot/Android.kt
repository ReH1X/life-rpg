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
    questBar("Health Connect"){go(true){questText("Данные и доступ",NOTICE)}}
    box{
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
            a.healthSteps?.text="Шаги · ${a.day.stepTotal()} / "+a.store.goals.getInt(1)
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
enum class Access(val label:String){
    CHECKING("Проверяю доступ…"),
    UNSUPPORTED("Для автоучёта нужен Android 9 или новее"),
    DENIED("Доступ к статистике не выдан"),
    UNKNOWN("Не удалось проверить доступ"),
    EMPTY("Доступ разрешён · Android пока не вернул данные"),
    READY("Доступ разрешён · автоучёт")
}
data class ScreenReading(val status:Access,val used:Int?=null)

private fun Context.canReadUsage():Boolean {
    val ops=getSystemService(AppOpsManager::class.java)?:return false
    val mode=ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,android.os.Process.myUid(),packageName)
    return mode==AppOpsManager.MODE_ALLOWED || (mode==AppOpsManager.MODE_DEFAULT &&
        checkSelfPermission(android.Manifest.permission.PACKAGE_USAGE_STATS)==android.content.pm.PackageManager.PERMISSION_GRANTED)
}

private fun Context.scheduleUsage(enabled:Boolean){
    val jobs=getSystemService(JobScheduler::class.java)?:return
    if(!enabled){
        jobs.cancel(ID)
        getSystemService(NotificationManager::class.java)?.cancel(ID)
    }else if(jobs.getPendingJob(ID)==null){
        jobs.schedule(JobInfo.Builder(ID,ComponentName(this,ScreenTimeJob::class.java))
            .setPeriodic(900000L).setPersisted(true).build())
    }
}
fun sample(c:Context):ScreenReading{
    if(Build.VERSION.SDK_INT<28)return ScreenReading(Access.UNSUPPORTED)
    val enabled=c.canReadUsage()
    // Notification or scheduler failures must not hide a successful reading.
    runCatching{c.scheduleUsage(enabled)}
    if(!enabled)return ScreenReading(Access.DENIED)
    val used=try{readMinutes(c)}catch(e:SecurityException){
        return ScreenReading(if(c.canReadUsage()) Access.EMPTY else Access.DENIED)
    }catch(e:RuntimeException){null} ?: return ScreenReading(Access.EMPTY)
    runCatching{notifyLimit(c,used)}
    return ScreenReading(Access.READY,used)
}
private fun readMinutes(c:Context):Int?{
    val now=System.currentTimeMillis()
    val date=Instant.ofEpochMilli(now).atZone(MSK).toLocalDate()
    val prefs=c.focusPrefs()
    val from=LocalDate.parse(prefs.getString("firstLog",date.toString()))
    val last=LocalDate.parse(prefs.getString("lastLog",date.toString()))
    val start=maxOf(from,minOf(last,date),date.minusDays(2))
    var cursor=start.ms()
    val events=c.getSystemService(UsageStatsManager::class.java)!!.queryEvents(cursor-86400000L,now)?:return null
    val e=UsageEvents.Event()
    var on=false
    var unlocked=false
    var seen=false
    val totals=mutableMapOf<LocalDate,Long>()
    val deductions=mutableMapOf<LocalDate,List<Span>>()
    fun advance(t:Long){
        if(!seen){cursor=maxOf(cursor,t);return}
        while(cursor<t){
            val day=Instant.ofEpochMilli(cursor).atZone(MSK).toLocalDate()
            val until=minOf(t,day.plusDays(1).ms())
            val exclusions=deductions.getOrPut(day){
                spans(prefs.getString("coach:$day","").orEmpty(),day.ms(),day.plusDays(1).ms())
            }
            val net=if(on && unlocked)until-cursor-exclusions.overlap(cursor,until) else 0L
            totals[day]=(totals[day]?:0L)+net
            cursor=until
        }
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
    if(!seen)return null
    advance(now)
    val edit=prefs.edit().putString("lastLog",date.toString())
    if(!prefs.contains("firstLog"))edit.putString("firstLog",date.toString())
    for((day,ms) in totals){
        val minutes=(ms/60000).toInt()
        edit.putInt("net:$day",minutes)
        if(!prefs.contains("limit:$day"))edit.putInt("limit:$day",prefs.getInt("base",180))
    }
    edit.apply()
    return ((totals[date]?:0L)/60000).toInt()
}
private fun notifyLimit(c:Context,used:Int){
    val date=today()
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
}

fun MainActivity.refreshUsage(){
    handler.removeCallbacks(refresh);handler.postDelayed(refresh,60000)
    markCoach(true)
    val requestId=++usageRequest
    val date=store.date
    worker.execute{
        val value=runCatching{sample(applicationContext)}.getOrDefault(ScreenReading(Access.UNKNOWN))
        handler.post{
            if(!isDestroyed && requestId==usageRequest && date==store.date){
                screenReading=value
                updateUsage()
            }
        }
    }
}

const val MANUAL="manual_screen_minutes"
fun usageSummary(total:Int,bonus:Int,reading:ScreenReading,manual:Int?):String{
    val used=reading.used?:manual
    val source=if(reading.used!=null)"На экране" else "Вручную"
    val amount=if(used==null)"" else "\n$source ${duration(used)} · "+when{
        total>used->"осталось "+duration(total-used)
        total==used->"лимит исчерпан"
        else->"сверх лимита "+duration(used-total)
    }
    return "Лимит ${duration(total)} · бонус +$bonus ч\n${reading.status.label}$amount"
}
fun MainActivity.updateUsage(){
    val bonus=store.rewards().size
    updateDashboard?.invoke()
    usage?.text=usageSummary(store.base+bonus*60,bonus,screenReading,manualMinutes())
}

private fun MainActivity.openSettings(vararg choices:Intent){
    for(intent in choices){
        try{startActivity(intent);return}
        catch(_:ActivityNotFoundException){}
        catch(_:SecurityException){}
    }
    msg("Открой настройки телефона и найди «Данные об использовании»")
}
private fun MainActivity.usageIntent()=Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
    .setData(android.net.Uri.fromParts("package",packageName,null))

private fun MainActivity.accessHelp(){
    title("Если переключатель серый")
    box{
        hint("Android может ограничивать доступ для APK. Подтверждай его только для сборки, которой доверяешь.")
        text("1. В сведениях о LIFE RPG Native открой ⋮. Если есть пункт «Разрешить доступ к настройкам» или «Разрешить ограниченные настройки», подтверди его.")
        button("Сведения о приложении",true){
            openSettings(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,usageIntent().data),
                Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS))
        }
        text("2. Вернись в список «Данные об использовании». Выбери LIFE RPG Native и включи доступ.")
        button("Открыть список приложений"){openSettings(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),usageIntent())}
        hint("При возврате доступ проверится сам. Если пункт отсутствует или заблокирован, введи итог за день вручную. Для остальных функций доступ не нужен.")
        button("Ввести время вручную"){go{manualUsage()}}
    }
}
private fun MainActivity.manualUsage(){
    title("Экранное время за сегодня")
    box{
        hint("Введи полный итог телефона за сегодня. Время с открытым тренером вычтется автоматически. Запись заменяет предыдущую. Данные Android имеют приоритет. Вручную время не растёт, фоновые предупреждения по нему не приходят.")
        val n=day.optInt(MANUAL,-1)
        val h=input("Часы",if(n<0)"" else (n/60).toString())
        val m=input("Минуты",if(n<0)"" else (n%60).toString())
        button("Сохранить время",true){
            require(h.text.isNotBlank() || m.text.isNotBlank()){"Введи часы или минуты"}
            val total=(if(h.text.isBlank())0 else h.num(24)*60)+(if(m.text.isBlank())0 else m.num(59))
            require(total<=1440){"В сутках 24 часа"}
            val from=LocalDate.parse(store.date).ms()
            val ignored=spans(focusPrefs().getString("coach:${store.date}","").orEmpty(),from,System.currentTimeMillis()).sumOf{it.end-it.start}
            day.put(MANUAL,total).put("manualCoach",(ignored/60000).toInt());store.save();back()
        }
        if(n>=0)button("Удалить ручную запись"){day.remove(MANUAL);store.save();back()}
        hint("Новый день начинается в 00:00 МСК.")
    }
}
fun MainActivity.focus(){
    questBar("Экранное время"){go(true){
        questBar("Как считается время")
        box{text("Учитывается разблокированный экран. Время активной тренировки на экране тренера исключается. Если свернуть приложение или выйти из занятия, учёт возобновится. Проверка в фоне примерно каждые 15 минут. Телефон остаётся доступен, данные хранятся на устройстве.")}
        box{text("По часу за цели чтения, шагов, тренировку и 60 минут каждого выбранного навыка. Сброс в 00:00 МСК.")}
    }}
    panel{usage=text("",15);updateUsage()}
    menuRow("Итоги времени","ui_chart",subtitle="Неделя · месяц · по дням"){go(true){timeReport()}}
    val groups=Sections(this)
    val rewards=store.rewards()
    groups.add("Бонусы за сегодня","ui_coin","+${rewards.size} ч"){
        panel{
            if(rewards.isEmpty())hint("Пока нет бонусов")
            rewards.forEach{pair(it,"+1 ч")}
        }
    }
    groups.add("Данные Android","ui_clock"){
        panel{
        if(Build.VERSION.SDK_INT>=28){
            button("Доступ к статистике Android",true){openSettings(usageIntent(),Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))}
            button("Если переключатель серый"){go{accessHelp()}}
            button("Проверить доступ"){
                screenReading=ScreenReading(Access.CHECKING);updateUsage();refreshUsage()
            }
        }
        }
    }
    menuRow("Ввести время вручную","ui_journal"){go{manualUsage()}}
    menuRow("Уведомления о лимите","ui_list"){
            if(Build.VERSION.SDK_INT>=33 && !alerts() && !getPreferences(0).getBoolean("asked",false)){
                getPreferences(0).edit().putBoolean("asked",true).apply()
                requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"),50)
            }else startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,packageName))
        }
    groups.add("Базовый лимит","ui_chart",briefTime(store.base)){
        panel{
        val h=input("Часы",(store.base/60).toString())
        val m=input("Минуты",(store.base%60).toString())
        button("Сохранить лимит",true){
            val n=h.num(24)*60+m.num(59)
            require(n in 1..1440){"От 1 минуты до суток"}
            p.put("screen_base",n);changed();refreshUsage()
        }
    }
}
}
