package dev.liferpg.pilot;

import java.time.LocalDate;
import java.util.ArrayList;
import org.json.*;

final class Block {
    static final class Step {
        final String name;
        final int number,sets,reps,seconds,rest;
        Step(JSONObject item,int number) throws JSONException {
            this.number=number;
            name=title(item,"name");
            sets=num(item,"sets",1,30);
            rest=num(item,"rest",0,1800);
            if(item.has("seconds")==item.has("reps"))throw new IllegalArgumentException();
            reps=item.has("reps")?num(item,"reps",1,999):0;
            seconds=item.has("seconds")?num(item,"seconds",1,3600):0;
        }
        int cadence(){
            String n=name.toLowerCase(java.util.Locale.ROOT).replace('ё','е').replaceAll("без (спринта|бега|ходьбы)","");
            if(n.contains("спринт")||n.contains("sprint"))return 180;
            if(n.matches(".*(?<![а-яa-z])(бег|беж|пробеж|джогг|run|jog).*"))return 160;
            if(n.contains("ходьб")||n.contains("марш на месте")||n.contains("шагаем")||n.contains("walk")||n.contains("шаг на месте")){
                if(n.contains("бодр")||n.contains("быстр"))return 120;
                if(n.contains("спокойн")||n.contains("замедл"))return 80;
                return 100;
            }
            return 0;
        }
        String goal(){return seconds>0?(seconds%60==0?seconds/60+" мин.":seconds+" сек."):reps+" повт.";}
    }
    static final class Session {
        String title;
        final ArrayList<Step> steps=new ArrayList<>();
        boolean complete(int done){return !steps.isEmpty() && done==steps.size();}
        int estimate(int done){
            if(!complete(done))return 0;
            long sum=0;
            for(Step step:steps)if(step.seconds>0)sum+=(long)step.seconds*step.cadence();
            return (int)((sum+30)/60);
        }
        int restAfter(int done){return done<=0 || done>=steps.size()?0:steps.get(done-1).rest;}
    }
    static int num(JSONObject obj,String key,int low,int high)throws JSONException{
        Object n=obj.get(key);
        if(!(n instanceof Integer)||(Integer)n<low||(Integer)n>high)throw new IllegalArgumentException();
        return (Integer)n;
    }
    static String title(JSONObject obj,String key)throws JSONException{
        Object raw=obj.get(key);
        if(!(raw instanceof String))throw new IllegalArgumentException();
        String value=((String)raw).trim();
        if(value.isEmpty()||value.length()>90)throw new IllegalArgumentException();
        return value;
    }
    final Session[] days=new Session[56];
    final String title;
    int total;
    Block(String json)throws JSONException{
        JSONObject plan=new JSONObject(json);
        title=title(plan,"title");
        num(plan,"version",1,1);
        JSONArray array=plan.getJSONArray("days");
        if(array.length()!=56)throw new IllegalArgumentException();
        for(int i=0;i<56;i++){
            JSONObject row=array.getJSONObject(i);
            Session s=days[i]=new Session();
            s.title=title(row,"title");
            JSONArray items=row.getJSONArray("items");
            if(items.length()>40)throw new IllegalArgumentException();
            for(int j=0;j<items.length();j++){
                JSONObject item=items.getJSONObject(j);
                int count=num(item,"sets",1,30);
                if(s.steps.size()+count>150)throw new IllegalArgumentException();
                for(int k=1;k<=count;k++)s.steps.add(new Step(item,k));
            }
            if(!s.steps.isEmpty())total++;
        }
        if(total==0)throw new IllegalArgumentException();
    }
    static int offset(String start,String date){
        return (int)(LocalDate.parse(date).toEpochDay()-LocalDate.parse(start).toEpochDay());
    }
    static long left(long end,long now){return Math.max(0,(end-now+999)/1000);}
}
