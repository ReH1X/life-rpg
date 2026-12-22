package dev.liferpg.pilot;

import java.util.TreeMap;
import java.time.*;

// A partial total or two overlapping collectors must not replace the game day's total.
public final class MiSteps {
    public final long start,end;
    private final TreeMap<Long,Long> windows=new TreeMap<>();
    private int total;
    MiSteps(Instant now){
        start=GameDay.at(now).atStartOfDay(ZoneId.of("Europe/Moscow")).toInstant().toEpochMilli();
        end=now.toEpochMilli();
    }
    public void add(long from,long to,int steps){
        Long before=windows.floorKey(from),after=windows.ceilingKey(from);
        if(from<start||to>end||from>=to||steps<0||steps>999999-total||
                (before!=null&&windows.get(before)>from)||(after!=null&&after<to))
            throw new IllegalArgumentException("Invalid or overlapping step samples");
        windows.put(from,to);
        total+=steps;
    }
    public Integer result(){return windows.isEmpty()?null:total;}
}
