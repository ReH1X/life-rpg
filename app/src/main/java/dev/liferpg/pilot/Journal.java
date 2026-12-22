package dev.liferpg.pilot;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.*;
import java.time.*;

final class Journal extends SQLiteOpenHelper {
    Journal(Context c){super(c,"life.db",null,4);}
    public void onCreate(SQLiteDatabase db){
        db.execSQL("CREATE TABLE entry(player INTEGER, token TEXT, stamp INTEGER, sets TEXT, best INTEGER, total INTEGER, day TEXT, PRIMARY KEY(player,token))");
        upgradeEntries(db);
        Quests.create(db);
    }
    public void onUpgrade(SQLiteDatabase db,int from,int to){
        if(from==1) db.execSQL("ALTER TABLE entry ADD COLUMN day TEXT");
        if(from<3) upgradeEntries(db);
        if(from<4) Quests.create(db);
    }
    private void upgradeEntries(SQLiteDatabase db){
        db.execSQL("ALTER TABLE entry ADD COLUMN exercise INTEGER NOT NULL DEFAULT 0");
        db.execSQL("CREATE INDEX byexercise ON entry(player,exercise,stamp)");
        db.execSQL("CREATE TABLE correction(player INTEGER, token TEXT, previous TEXT, changed INTEGER)");
    }
    void correct(int player,int exercise,String id,Workout w){
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try{
            db.execSQL("INSERT INTO correction SELECT player,token,sets,? FROM entry WHERE player=? AND exercise=? AND token=?",
                new Object[]{System.currentTimeMillis(),player,exercise,id});
            db.execSQL("UPDATE entry SET sets=?,best=?,total=? WHERE player=? AND exercise=? AND token=?",
                new Object[]{w.sets,w.best,w.total,player,exercise,id});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    DayLog read(int player,int exercise){
        DayLog s=new DayLog(GameDay.today());
        try(Cursor c=getReadableDatabase().rawQuery(
            "SELECT sets,best,total,day,stamp FROM entry WHERE player=? AND (CAST(? AS INTEGER)=-1 OR exercise=?) ORDER BY rowid",
            new String[]{""+player,""+exercise,""+exercise})){
            while(c.moveToNext()){
                boolean legacy=c.isNull(3);
                String day=legacy?Instant.ofEpochMilli(c.getLong(4)).atZone(ZoneId.systemDefault()).toLocalDate().toString():c.getString(3);
                s.add(day,legacy,c.getString(0),c.getInt(1),c.getInt(2));
            }
        }
        return s;
    }
    void save(int player,int exercise,String token,Workout w){
        long now=System.currentTimeMillis();
        String day=Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate().toString();
        getWritableDatabase().execSQL("INSERT OR IGNORE INTO entry(player,token,stamp,sets,best,total,day,exercise) VALUES(?,?,?,?,?,?,?,?)",
            new Object[]{player,token,now,w.sets,w.best,w.total,day,exercise});
    }
}
