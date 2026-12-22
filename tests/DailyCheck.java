package dev.liferpg.pilot;
public class DailyCheck {
 public static void main(String[] args){
  Daily d=new Daily();
  assert d.pageGoal==30;d.steps=12000;d.baseline=12000;assert d.xp()==0&&d.gold()==0;
  d.steps+=250;assert d.xp()==1;d.steps=0;assert d.xp()==0;d.baseline=0;
  assert d.xp()==0 && d.gold()==0;
  d.pages=15;d.pageGoal=20;
  assert d.xp()==15 && d.count()==0 && d.gold()==30;
  d.pageGoal=50;assert d.xp()==15;
  d.pages=20;assert d.xp()==20 && d.gold()==40;
  d.pages=50;assert d.xp()==50 && d.gold()==100 && d.count()==1;
  d.pages=0;d.steps=10000;
  assert d.xp()==40 && d.gold()==80;
  d.steps=15000;assert d.xp()==60 && d.gold()==120;
  d.steps=15000;d.stepGoal=18000;assert d.xp()==60 && d.count()==0;
  d.steps=249;assert d.xp()==0 && d.gold()==1;
  d.steps=250;assert d.xp()==1 && d.gold()==2;
  d.legacy=true;assert d.xp()==0;
  d.steps=18000;d.pages=50;d.task="a";d.done=true;
  assert d.count()==2 && d.xp()==90 && d.gold()==150;
  assert Daily.level(165110)[0]==17 && Daily.level(165109)[0]==16;
  assert Daily.level(310097722)[0]==110;
  assert d.complete(true,true);
  assert !d.complete(true,false)&&!d.complete(false,true);
  d.steps--;assert !d.complete(true,true);d.steps++;
  d.pages--;assert !d.complete(true,true);
  int sum=Daily.mergeSteps(9250,0,2800,false);
  assert sum==12050 && Daily.mergeSteps(sum,2800,2800,false)==sum;
  assert Daily.mergeSteps(11000,2800,2800,true)==11000;
  assert Daily.mergeSteps(sum,2800,0,false)==9250;
  System.out.println("Daily checks passed");
 }
}
