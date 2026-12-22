package dev.liferpg.pilot;

import android.health.connect.*;
import android.health.connect.datatypes.*;
import android.os.OutcomeReceiver;
import java.time.*;
import java.util.function.*;

@android.annotation.TargetApi(34)
final class Tracker {
    static boolean supported(MainActivity a){try{return a.getSystemService(HealthConnectManager.class)!=null;}catch(RuntimeException e){return false;}}
    private final MainActivity owner;
    private final HealthConnectManager manager;
    private final TimeRangeFilter range;
    private final int ticket;
    private final String date;
    private int waiting,errors;
    final String[] results=new String[7];
    Integer steps;
    Tracker(MainActivity a,int token){
        owner=a;ticket=token;manager=a.getSystemService(HealthConnectManager.class);
        Instant end=Instant.now();date=GameDay.at(end).toString();
        range=new TimeInstantRangeFilter.Builder().setStartTime(LocalDate.parse(date).atStartOfDay(ZoneId.of("Europe/Moscow")).toInstant()).setEndTime(end).build();
    }
    void read(){
        waiting=7;
        ask(0,StepsRecord.STEPS_COUNT_TOTAL,n->{steps=(int)Math.min(999999,Math.max(0,n));return "Шаги   "+steps;});
        ask(1,DistanceRecord.DISTANCE_TOTAL,n->"Дистанция   "+Math.round(n.getInMeters())+" м");
        ask(2,ExerciseSessionRecord.EXERCISE_DURATION_TOTAL,n->"Занятия   "+n/60000+" мин");
        ask(3,ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL,n->"Активность   "+Math.round(n.getInCalories()/1000)+" ккал");
        ask(4,SleepSessionRecord.SLEEP_DURATION_TOTAL,n->"Сон с полуночи   "+n/60000+" мин");
        ask(5,HeartRateRecord.BPM_AVG,n->"Средний пульс   "+n+" уд/мин");
        ask(6,WeightRecord.WEIGHT_AVG,n->"Средний вес   "+Math.round(n.getInGrams()/100)/10.0+" кг");
    }
    private void finish(){
        if(--waiting!=0)return;
        StringBuilder text=new StringBuilder();
        for(String s:results)if(s!=null)text.append(s).append("\n");
        if(text.length()==0)text.append("За сегодня нет доступных данных. Проверь синхронизацию трекера.\n");
        if(errors>0)text.append("Часть показателей недоступна. Проверь разрешения.");
        owner.received(ticket,date,steps,text.toString().trim());
    }
    private <T> void ask(int i,AggregationType<T> type,Function<T,String> format){
        if(!owner.allowed(i)){finish();return;}
        try{
            AggregateRecordsRequest<T> query=new AggregateRecordsRequest.Builder<T>(range).addAggregationType(type).build();
            manager.aggregate(query,owner.getMainExecutor(),new OutcomeReceiver<AggregateRecordsResponse<T>,HealthConnectException>(){
                public void onResult(AggregateRecordsResponse<T> response){
                    T value=response.get(type);
                    if(value!=null)results[i]=format.apply(value);
                    finish();
                }
                public void onError(HealthConnectException e){errors++;finish();}
            });
        }catch(RuntimeException e){errors++;finish();}
    }
}
