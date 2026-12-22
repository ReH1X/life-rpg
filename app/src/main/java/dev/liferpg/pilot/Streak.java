package dev.liferpg.pilot;
import java.time.LocalDate;

/** Completed dates arrive newest first. Today's goal may still be open. */
final class Streak {
    static final int[] MILESTONES={30,90,180,365,1000,2000,3650};
    static int reached(long value,int... thresholds){
        int count=0;
        while(count<thresholds.length&&value>=thresholds[count])count++;
        return count;
    }
    int current,best;
    private int run;
    private final LocalDate today;
    private LocalDate last,expected;
    Streak(LocalDate today){this.today=today;expected=today.minusDays(1);}
    void add(LocalDate date,boolean hit){
        if(!hit)return;
        run=last!=null && date.plusDays(1).equals(last)?run+1:1;
        last=date;
        best=Math.max(best,run);
        if(date.equals(today)||date.equals(expected)){
            current++;
            expected=date.minusDays(1);
        }
    }
}
