package dev.liferpg.pilot;
import java.time.Instant;
public class MiStepsCheck {
    public static void main(String[] args){
        MiSteps x=new MiSteps(Instant.parse("2026-12-22T21:15:00Z"));
        long a=Instant.parse("2026-12-22T21:00:00Z").toEpochMilli();
        assert x.start==a && x.result()==null;
        x.add(a+1000,a+2000,0);
        assert x.result()==0;
        x.add(a,a+1000,8);
        x.add(a+3000,x.end,30);
        assert x.result()==38;
        for(long[] v:new long[][]{{0,1000,8},{1500,2500,2},{2000,3001,8},{-10,0,2},
                {2000,3000,-1},{2000,3000,999999},{3000,3000,3},{900000,900001,1}}){
            try{x.add(a+v[0],a+v[1],(int)v[2]);throw new AssertionError();}
            catch(IllegalArgumentException expected){}
        }
        assert x.result()==38;
        System.out.println("Xiaomi step intervals, Moscow day and duplicate rejection OK");
    }
}
