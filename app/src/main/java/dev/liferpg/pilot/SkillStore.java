package dev.liferpg.pilot;
import android.database.*;
import android.database.sqlite.*;
import java.util.*;

final class SkillStore {
    final SQLiteDatabase db;
    final int player;
    final Map<String,SkillRun> list=new LinkedHashMap<>();
    SkillStore(SQLiteDatabase db,int player)throws Exception{
        this.db=db;this.player=player;
        db.execSQL("CREATE TABLE IF NOT EXISTS skill_data(player INTEGER,id TEXT,version TEXT,body BLOB,state TEXT,current INTEGER,PRIMARY KEY(player,id,version))");
        try(Cursor c=db.rawQuery("SELECT body,state FROM skill_data WHERE player=? AND current=1 ORDER BY rowid",new String[]{""+player})){
            while(c.moveToNext()){
                SkillPack p=new SkillPack(c.getBlob(0));
                list.put(p.id,new SkillRun(p,c.getString(1)));
            }
        }
    }
    SkillRun install(SkillPack p,byte[] body)throws Exception{
        SkillRun old=list.get(p.id);
        SkillPack.check(old==null||p.compare(old.p.version)>0,"Эта или более новая версия уже установлена");
        SkillRun r=new SkillRun(p,old==null?"{}":old.s.toString());
        db.beginTransaction();
        try{
            db.execSQL("UPDATE skill_data SET current=0 WHERE player=? AND id=?",new Object[]{player,p.id});
            db.execSQL("INSERT INTO skill_data VALUES(?,?,?,?,?,1)",new Object[]{player,p.id,p.version,body,r.s.toString()});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        list.put(p.id,r);return r;
    }
    void save(SkillRun r)throws Exception{
        SkillRun old=list.get(r.p.id);
        android.content.ContentValues values=new android.content.ContentValues();
        values.put("state",r.s.toString());
        int n=db.update("skill_data",values,"player=? AND id=? AND version=? AND current=1 AND state=?",new String[]{""+player,r.p.id,r.p.version,old.s.toString()});
        SkillPack.check(n==1,"Запись изменилась. Открой приложение заново");
        list.put(r.p.id,r);
    }
}
