package dev.liferpg.pilot;
import java.nio.file.*;
public class ReportCheck {
 public static void main(String[] args)throws Exception{
  Block b=new Block(Files.readString(Paths.get("app/src/main/assets/demo.lrtraining")));
  String date="2026-12-20";
  for(int today=0;today<=56;today++){
   BlockReport r=new BlockReport(b,date,today,i->0,i->false);
   int expected=0;
   for(int i=0;i<today;i++)if(!b.days[i].steps.isEmpty())expected++;
   assert r.missed==expected && r.rest==16 && r.full==0 && r.partial==0;
  }
  BlockReport end=new BlockReport(b,date,56,i->i==0?13:i<3?1:0,i->i==2);
  assert end.full==1 && end.partial==1 && end.cancelled==1 && end.missed==37;
  assert end.rows[0].contains("✓") && end.rows[1].contains("частично") && end.rows[2].contains("болезнь") && end.rows[3].contains("Отдых");
  assert end.period.equals("20.12.2026 — 13.02.2027");
  assert end.details.contains("Неделя 8 · Разгрузка") && !end.details.contains("сегодня");
  assert end.summary().contains("+30 XP · +50 золота");
  BlockReport all=new BlockReport(b,date,56,i->b.days[i].steps.size(),i->false);
  assert all.full==40 && all.summary().contains("+1200 XP · +2000 золота");
  System.out.println("Report checks passed");
 }
}
