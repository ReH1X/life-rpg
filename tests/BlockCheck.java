package dev.liferpg.pilot;
import java.nio.file.*;
public class BlockCheck {
 public static void main(String[] args)throws Exception{
  String raw=Files.readString(Paths.get("app/src/main/assets/demo.lrtraining"));
  Block b=new Block(raw);
  Block.Session s=b.days[0];
  assert b.total==40 && s.steps.size()==13 && b.days[49].steps.size()==13;
  assert !b.days[3].complete(0) && s.restAfter(1)==0 && s.restAfter(3)==120 && s.restAfter(13)==0;
  for(int i=0;i<=14;i++)assert s.complete(i)==(i==13);
  for(int i:new int[]{0,6,7,48,49,55,56})assert Block.offset("2026-12-20",java.time.LocalDate.parse("2026-12-20").plusDays(i).toString())==i;
  assert Block.left(60000,0)==60 && Block.left(60000,59999)==1 && Block.left(60000,60001)==0;
  for(String bad:new String[]{raw.substring(0,100),raw.replace("\"rest\": 60","\"rest\": -1"),raw.replace("\"sets\": 2","\"sets\": 0")}) {
   try {new Block(bad);throw new AssertionError();}catch(Exception expected){}
  }
  for(int week=0;week<8;week++){
   for(int day=0;day<7;day++){
    Block.Session dayPlan=b.days[week*7+day];
    assert dayPlan.steps.isEmpty()==(day==3||day==6);
    if(dayPlan.steps.isEmpty())continue;
    int last=dayPlan.steps.size()-1;
    assert dayPlan.steps.get(0).seconds==300 && dayPlan.steps.get(last).seconds==300;
    assert dayPlan.restAfter(last+1)==0;
    for(int i=1;i<=last;i++)assert !dayPlan.complete(i);
   }
  }
  assert b.days[0].steps.get(4).reps==12 && b.days[42].steps.get(5).reps==18;
  assert b.days[49].steps.size()<b.days[42].steps.size();
  assert b.days[1].estimate(2)==0 && b.days[1].estimate(3)==2800;
  assert b.days[0].estimate(b.days[0].steps.size())==800;
  assert b.days[5].steps.get(1).cadence()==120;
  Block.Session mix=new Block.Session();
  for(String name:new String[]{"Бег","Спринт","Планка","Ходьба"}){
   org.json.JSONObject item=new org.json.JSONObject().put("name",name).put("seconds",30).put("sets",1).put("rest",60);
   mix.steps.add(new Block.Step(item,1));
  }
  assert mix.estimate(3)==0 && mix.estimate(4)==220;
  for(String asset:new String[]{"home","runwalk"}){
   boolean run=asset.equals("runwalk");
   Block plan=new Block(Files.readString(Paths.get("app/src/main/assets/"+asset+".lrtraining")));
   assert plan.total==(run?24:40);
   for(int i=0;i<56;i++){
    int d=i%7;
    Block.Session day=plan.days[i];
    boolean rest=run?(d!=0 && d!=2 && d!=5):(d==3 || d==6);
    assert day.steps.isEmpty()==rest;
    if(rest)continue;
    int size=day.steps.size();
    assert day.steps.get(0).seconds==300 && day.complete(size) && !day.complete(size-1);
    assert day.estimate(size-1)==0;
    if(run){
     int rounds=new int[]{5,6,6,7,7,8,8,5}[i/7];
     assert size==rounds*2+2 && day.estimate(size)==800+rounds*280;
     for(int k=1;k<size-1;k++)assert day.steps.get(k).seconds==(k%2==1?60:90);
    }else assert day.estimate(size)==(d==1||d==5?800+200*new int[]{6,7,8,8,9,10,10,6}[i/7]:800);
   }
   BlockReport report=new BlockReport(plan,"2026-12-22",56,i->plan.days[i].steps.size(),i->false);
   assert report.full==plan.total && report.rest==56-plan.total && report.missed==0;
  }
  System.out.println("All three training blocks OK");
 }
}
