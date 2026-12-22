package dev.liferpg.pilot;

/** One current snapshot per player and local day. Rewards are derived, never incremented by tapping. */
public final class Daily {
    int baseline;
    int earnedSteps(){return Math.max(0,steps-baseline);}
    int pages,steps,pageGoal=30,stepGoal=12000;
    String task="";
    boolean done;
    int count(){return (steps>=stepGoal?1:0)+(pages>=pageGoal?1:0);}
    int available(){return 2;}
    static int mergeSteps(int steps,int previous,int calculated,boolean manual){
        if(manual||calculated==previous)return steps;
        return Math.max(0,steps-previous)+calculated;
    }
    boolean complete(boolean workoutReady,boolean practiceReady){
        return count()==available() && workoutReady && practiceReady;
    }
    boolean legacy;
    static int xpFor(int value,boolean reading){return reading?value:value/250;}
    static int goldFor(int value,boolean reading){return reading?value*2:value/125;}
    private int oldTask(){return done&&!task.isEmpty()?1:0;}
    int xp(){return oldTask()*30+(legacy?count()*30:xpFor(pages,true)+xpFor(earnedSteps(),false));}
    int gold(){return oldTask()*50+(legacy?count()*50:goldFor(pages,true)+goldFor(earnedSteps(),false));}
    static int cost(int l){
        if(l<=20)return (int)Math.round(7500*Math.pow(8,(l-10)/10.0));
        if(l<=100)return (int)Math.round(60000*Math.pow(10000000.0/60000,(l-20)/80.0));
        return (int)Math.round(10000000*Math.pow(2,(l-100)/10.0));
    }
    static int[] level(int xp){
        int l=1;
        while(l<110 && xp>=cost(l+1))xp-=cost(++l);
        return new int[]{l,xp,l==110?0:cost(l+1)};
    }
}
