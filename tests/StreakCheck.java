package dev.liferpg.pilot;
import java.time.LocalDate;
public class StreakCheck {
 public static void main(String[] args){
  LocalDate now=LocalDate.of(2027,1,1);
  Streak s=new Streak(now);
  s.add(now,false);
  for(int i=1;i<=5;i++)s.add(now.minusDays(i),true);
  for(int i=7;i<=36;i++)s.add(now.minusDays(i),true);
  assert s.current==5 && s.best==30;
  Streak h=new Streak(now);
  h.add(now,true);h.add(now.minusDays(1),false);h.add(now.minusDays(2),true);
  assert h.current==1 && h.best==1;
  Streak empty=new Streak(now);empty.add(now.minusDays(2),true);assert empty.current==0;
  for(int i=0;i<Streak.MILESTONES.length;i++){
   int goal=Streak.MILESTONES[i];
   assert Streak.reached(goal-1,Streak.MILESTONES)==i;
   assert Streak.reached(goal,Streak.MILESTONES)==i+1;
  }
  assert Streak.reached(s.best,Streak.MILESTONES)==1;
  assert Streak.reached(Long.MAX_VALUE,100000)==1;
  System.out.println("Streak OK");
 }
}
