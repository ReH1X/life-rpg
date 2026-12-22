import dev.liferpg.pilot.Workout;
import dev.liferpg.pilot.DayLog;
public class Check {
    public static void main(String[] args) {
        Workout w = new Workout("8 + 7");
        assert w.best==8 && w.total==15;
        assert Workout.next(10,Math.max(10,w.best))==15;
        assert Workout.next(10,15)==20;
        assert Workout.next(10,20)==0;
        assert Workout.next(7,12)==17;
        assert new Workout("10 12 9").best==12;
        for(String bad:new String[]{"","0","-1","3.5","2,5","1000","2 +"}) {
            try {new Workout(bad);throw new AssertionError(bad);}
            catch(IllegalArgumentException expected){}
        }
        DayLog d=new DayLog("today");
        assert d.best==-1;
        for(int n:new int[]{10,8,9,7}) d.add("today",false,""+n,n,n);
        assert d.today==34 && d.best==10 && d.attempts==4 && d.rewards==1;
        assert Math.max(12,d.best)==12;
        d.add("tomorrow",false,"8 + 7",8,15);
        assert d.today==34 && d.volume==49 && d.rewards==2;
        DayLog old=new DayLog("today");
        old.add("today",true,"8 + 7",8,15);old.add("today",true,"12",12,12);old.add("today",false,"9",9,9);
        assert old.rewards==2 && old.attempts==4 && old.today==36;
        System.out.println("Checks passed");
    }
}
