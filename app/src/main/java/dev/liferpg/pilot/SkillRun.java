package dev.liferpg.pilot;
import org.json.*;
import static dev.liferpg.pilot.SkillPack.*;

final class SkillRun {
    final SkillPack p;
    final JSONObject s;
    SkillRun(SkillPack pack,String data)throws Exception{p=pack;s=new JSONObject(data);}
    boolean dailyMet(String date){return s.optInt("day:"+date)>=60;}
    int count(){int n=0;for(String k:p.quests.keySet())if(s.optBoolean("done:"+k))n++;return n;}
    JSONObject next(){
        outer:for(JSONObject q:p.quests.values()){
            if(s.optBoolean("done:"+q.optString("id")))continue;
            JSONArray a=q.optJSONArray("after");
            for(int i=0;i<a.length();i++)if(!s.optBoolean("done:"+a.optString(i)))continue outer;
            return q;
        }
        return null;
    }
    void log(String date,String id,int minutes,boolean done)throws Exception{
        JSONObject q=next();
        check(s.optBoolean("active")&&q!=null&&id.equals(q.getString("id")),"Занятие уже изменилось");
        int day=s.optInt("day:"+date),time=s.optInt("time:"+id);
        check(minutes>=0&&minutes<=1440-day&&(minutes>0||done),"Укажи минуты активной работы в пределах суток");
        s.put("day:"+date,day+minutes).put("time:"+id,time+minutes);
        if(done)s.put("done:"+id,true);
    }
}
