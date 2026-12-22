package dev.liferpg.pilot;

import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import org.json.JSONObject;

/** Version boundary is independent of the Moscow calendar day. */
final class PilotReset {
    static void apply(MainActivity a,Journal store,SharedPreferences prefs,int player,String today){
        String prefix=player+"_",marker=prefix+"pilotBuild";
        android.content.pm.PackageInfo pkg;
        try{pkg=a.getPackageManager().getPackageInfo(a.getPackageName(),0);}
        catch(android.content.pm.PackageManager.NameNotFoundException e){return;}
        if(!pkg.versionName.startsWith("0.")||prefs.getInt(marker,-1)==pkg.versionCode)return;
        SQLiteDatabase db=store.getWritableDatabase();
        String[] user={String.valueOf(player)};
        db.beginTransaction();
        try{
            db.execSQL("CREATE TABLE IF NOT EXISTS step_base(player INTEGER,day TEXT,initial INTEGER,PRIMARY KEY(player,day))");
            db.execSQL("DELETE FROM step_base WHERE player=?",user);
            db.execSQL("INSERT INTO step_base SELECT player,day,steps FROM daily WHERE player=?",user);
            db.execSQL("DELETE FROM reading WHERE player=?",user);
            db.execSQL("UPDATE daily SET pageGoal=30, task='',done=0 WHERE player=?",user);
            for(String table:new String[]{"entry","correction","day_status"}){
                if(exists(db,table))db.delete(table,"player=?",user);
            }
            if(exists(db,"skill_data")){
                try(Cursor c=db.rawQuery("SELECT rowid,state FROM skill_data WHERE player=?",user)){
                    while(c.moveToNext()){
                        boolean active=false;
                        try{active=new JSONObject(c.getString(1)).optBoolean("active");}
                        catch(org.json.JSONException ignored){}
                        db.execSQL("UPDATE skill_data SET state=? WHERE rowid=?",new Object[]{active?"{\"active\":true}":"{}",c.getLong(0)});
                    }
                }
            }
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        SharedPreferences.Editor e=prefs.edit();
        for(String k:prefs.getAll().keySet()){
            if(!k.startsWith(prefix))continue;
            String field=k.substring(prefix.length());
            if(field.matches("(begun|done|timer|rest|sick|report|label|trait)[0-9]+|archives|earnedStrength|earnedSessions|meals:.*|manualDate"))e.remove(k);
        }
        if(prefs.contains(prefix+"plan"))e.putString(prefix+"start",today);
        String old=prefs.getString(prefix+"focus","");
        if(!old.isEmpty()&&!prefs.contains(prefix+"pins"))e.putString(prefix+"pins",old);
        e.remove(prefix+"focus").putString(prefix+"volumeFrom","").putInt(marker,pkg.versionCode).commit();
    }
    private static boolean exists(SQLiteDatabase db,String table){
        try(Cursor c=db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name=?",new String[]{table})){return c.moveToFirst();}
    }
}
