package dev.liferpg.pilot;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.function.IntPredicate;
import java.util.function.IntUnaryOperator;

final class BlockReport {
    static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("dd.MM.yyyy");
    final String period,details;
    final String[] rows=new String[56];
    int full,partial,missed,rest,cancelled;
    BlockReport(Block block,String date,int today,IntUnaryOperator counts,IntPredicate sick){
        LocalDate start=LocalDate.parse(date);
        period=start.format(DATE)+" — "+start.plusDays(55).format(DATE);
        StringBuilder body=new StringBuilder();
        for(int i=0;i<56;i++){
            if(i%7==0)body.append("\nНеделя ").append(i/7+1).append(i==49?" · Разгрузка":"").append("\n");
            Block.Session s=block.days[i];
            int n=counts.applyAsInt(i);
            String label;
            if(s.steps.isEmpty()){label="Отдых";rest++;}
            else if(sick.test(i)){label=s.title+" · болезнь";cancelled++;}
            else if(s.complete(n)){label="✓ "+s.title;full++;}
            else {
                label=s.title+" "+n+"/"+s.steps.size();
                if(i<today){
                    if(n==0){missed++;label+=" · пропуск";}
                    else {partial++;label+=" · частично";}
                }
            }
            rows[i]=start.plusDays(i).format(DATE)+(i==today?" • сегодня  ":"   ")+label;
            body.append(rows[i]).append("\n");
        }
        details=body.toString();
    }
    String summary(){
        return "Выполнено "+full+" · Частично "+partial+"\nПропущено "+missed+" · По болезни "+cancelled+"\nДней отдыха по плану "+rest+"\nЗа занятия  +"+full*30+" XP · +"+full*50+" золота";
    }
}
