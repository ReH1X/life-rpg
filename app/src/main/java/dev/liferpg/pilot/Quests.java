package dev.liferpg.pilot;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;

final class Quests {
    final SQLiteDatabase db;
    final int player;
    final String date;
    Daily today=new Daily();
    int xp,gold,month,year,readDays,walkDays,bothDays;
    long totalPages,totalSteps;
    final Streak fullRun;
    int estimate;
    boolean manual;
    final Map<String,Boolean> history=new LinkedHashMap<>();
    final Map<String,Integer> books=new LinkedHashMap<>();
    static void create(SQLiteDatabase db){
        db.execSQL("CREATE TABLE daily(player INTEGER,day TEXT,steps INTEGER,stepGoal INTEGER,pageGoal INTEGER,task TEXT,done INTEGER,PRIMARY KEY(player,day))");
        db.execSQL("CREATE TABLE reading(player INTEGER,day TEXT,book TEXT,pages INTEGER,PRIMARY KEY(player,day,book))");
    }
    Quests(SQLiteDatabase db,int player,String date,String volumeFrom){
        fullRun=new Streak(java.time.LocalDate.parse(date));
        this.db=db;this.player=player;this.date=date;
        String[] who={""+player,date};
        db.execSQL("CREATE TABLE IF NOT EXISTS step_base(player INTEGER,day TEXT,initial INTEGER,PRIMARY KEY(player,day))");
        db.execSQL("CREATE TABLE IF NOT EXISTS day_status(player INTEGER,day TEXT,estimate INTEGER,manual INTEGER,complete INTEGER,PRIMARY KEY(player,day))");
        try(Cursor c=db.rawQuery("SELECT day,estimate,manual,complete FROM day_status WHERE player=? AND day<=? ORDER BY day DESC",who)){
            while(c.moveToNext()){
                if(date.equals(c.getString(0))){estimate=c.getInt(1);manual=c.getInt(2)!=0;}
                else history.put(c.getString(0),c.getInt(3)!=0);
            }
        }
        try(Cursor c=db.rawQuery("SELECT d.day,d.steps,d.stepGoal,d.pageGoal,d.task,d.done,COALESCE((SELECT SUM(r.pages) FROM reading r WHERE r.player=d.player AND r.day=d.day),0),COALESCE((SELECT initial FROM step_base b WHERE b.player=d.player AND b.day=d.day),0) FROM daily d WHERE d.player=? AND d.day<=? ORDER BY d.day DESC",who)){
            boolean first=true;
            while(c.moveToNext()){
                String day=c.getString(0);
                Daily s=new Daily();
                s.steps=c.getInt(1);s.stepGoal=c.getInt(2);s.pageGoal=c.getInt(3);
                s.task=c.getString(4);s.done=c.getInt(5)!=0;s.pages=c.getInt(6);s.baseline=c.getInt(7);
                s.legacy=day.compareTo(volumeFrom)<0;
                if(!day.equals(date)){if(s.pages>=s.pageGoal)readDays++;if(s.steps>=s.stepGoal&&s.baseline<s.stepGoal){walkDays++;if(s.pages>=s.pageGoal)bothDays++;}}
                totalPages+=s.pages;totalSteps+=s.steps;
                if(first){
                    today.pageGoal=s.pageGoal;today.stepGoal=s.stepGoal;
                    first=false;
                }
                if(day.equals(date))today=s;
                if(day.startsWith(date.substring(0,7)))month+=s.pages;
                if(day.startsWith(date.substring(0,4)))year+=s.pages;
                xp+=s.xp();gold+=s.gold();
            }
        }
        try(Cursor c=db.rawQuery("SELECT book,pages FROM reading WHERE player=? AND day=? ORDER BY rowid",who)){
            while(c.moveToNext())books.put(c.getString(0),c.getInt(1));
        }
    }
    void sync(int calculated,boolean workoutReady,boolean practiceReady){
        boolean changed=calculated!=estimate;
        if(changed&&!manual){
            int before=today.steps,prior=today.earnedSteps();
            today.steps=Daily.mergeSteps(before,estimate,calculated,manual);
            totalSteps+=today.steps-before;
            xp+=Daily.xpFor(today.earnedSteps(),false)-Daily.xpFor(prior,false);
            gold+=Daily.goldFor(today.earnedSteps(),false)-Daily.goldFor(prior,false);
        }
        if(changed)manual=false;
        estimate=calculated;
        boolean hit=today.complete(workoutReady,practiceReady);
        fullRun.add(java.time.LocalDate.parse(date),hit);
        for(Map.Entry<String,Boolean> e:history.entrySet())if(e.getValue())fullRun.add(java.time.LocalDate.parse(e.getKey()),true);
        db.beginTransaction();
        try{
            if(changed)save();
            status(hit);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    private void status(boolean complete){
        db.execSQL("INSERT OR REPLACE INTO day_status VALUES(?,?,?,?,?)",new Object[]{player,date,estimate,manual?1:0,complete?1:0});
    }
    void pedometer(int total){
        db.beginTransaction();
        try{
            today.steps=total;manual=estimate>0;save();
            status(false);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    void save(){
        db.execSQL("INSERT OR REPLACE INTO daily VALUES(?,?,?,?,?,?,?)",new Object[]{player,date,today.steps,today.stepGoal,today.pageGoal,today.task,today.done?1:0});
    }
    void book(String title,int pages){
        db.beginTransaction();
        try{
            save();
            if(pages==0)db.execSQL("DELETE FROM reading WHERE player=? AND day=? AND book=?",new Object[]{player,date,title});
            else db.execSQL("INSERT OR REPLACE INTO reading VALUES(?,?,?,?)",new Object[]{player,date,title,pages});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
}
