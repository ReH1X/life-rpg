package dev.liferpg.pilot;

import java.util.HashSet;

public final class DayLog {
    private final String date;
    private final HashSet<String> days=new HashSet<>(), oldDays=new HashSet<>();
    public int first=-1, best=-1, volume, count, today, attempts, rewards;
    public boolean rewardedToday;

    public DayLog(String date){this.date=date;}

    // Preserve each dev1 reward. A dev2 entry on a previously rewarded day earns no extra bonus.
    public void add(String day,boolean legacy,String sets,int max,int total){
        count++;
        String[] parts=sets.split(" +[+] +");
        if(first<0)first=Integer.parseInt(parts[0]);
        best=Math.max(best,max);
        volume+=total;
        if(legacy){
            if(days.remove(day))rewards--;
            oldDays.add(day);
            rewards++;
        }else if(!oldDays.contains(day) && days.add(day))rewards++;
        if(day.equals(date)){
            today+=total;
            attempts+=parts.length;
            rewardedToday=true;
        }
    }
}
