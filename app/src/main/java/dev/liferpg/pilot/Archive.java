package dev.liferpg.pilot;
import android.content.*;
import android.database.*;
import android.database.sqlite.*;
import org.json.*;
import java.util.*;
import android.util.Base64;
final class Archive {
    static final String[] TABLES={"daily","reading","day_status","step_base","entry","correction","skill_data"};
    static boolean include(String k,String prefix){
        return k.startsWith(prefix)&&!Arrays.asList("xiaomi","connected","pilotBuild").contains(k.substring(prefix.length()));
    }
    static String export(Context c,SharedPreferences p,String prefix)throws Exception{
        JSONObject root=new JSONObject().put("format","life-1"),prefs=new JSONObject();
        for(Map.Entry<String,?> entry:p.getAll().entrySet()){
            String k=entry.getKey();
            if(include(k,prefix)){
                Object value=entry.getValue();
                prefs.put(k.substring(prefix.length()),new JSONArray().put(value.getClass().getSimpleName()).put(value));
            }
        }
        root.put("prefs",prefs);
        try(Journal store=new Journal(c)){
            SQLiteDatabase db=store.getWritableDatabase();
            for(String table:TABLES){
                JSONArray rows=new JSONArray();
                try(Cursor cur=db.rawQuery("SELECT * FROM "+table+" WHERE player=? ORDER BY rowid",new String[]{prefix.substring(0,1)})){
                    while(cur.moveToNext()){
                        JSONArray row=new JSONArray();
                        for(int i=1;i<cur.getColumnCount();i++){
                            if(cur.isNull(i))row.put(JSONObject.NULL);
                            else if(cur.getType(i)==4)row.put(Base64.encodeToString(cur.getBlob(i),2));
                            else row.put(cur.getString(i));
                        }
                        rows.put(row);
                    }
                }
                root.put(table,rows);
            }
        }
        String result=root.toString();
        if(result.getBytes("UTF-8").length>24000000)throw new IllegalArgumentException();
        return result;
    }
    static void restore(Context c,SharedPreferences p,String prefix,String data)throws Exception{
        JSONObject root=new JSONObject(data),values=root.getJSONObject("prefs");
        if(!"life-1".equals(root.getString("format")))throw new IllegalArgumentException();
        SharedPreferences.Editor editor=p.edit();
        for(String key:p.getAll().keySet())if(key.startsWith(prefix))editor.remove(key);
        for(Iterator<String> it=values.keys();it.hasNext();){
            String key=it.next(),name=prefix+key;
            if(!include(name,prefix))throw new IllegalArgumentException();
            JSONArray pair=values.getJSONArray(key);
            Object old=p.getAll().get(name);
            if(old!=null&&!old.getClass().getSimpleName().equals(pair.getString(0)))throw new IllegalArgumentException();
            switch(pair.getString(0)){
                case "Integer":editor.putInt(name,pair.getInt(1));break;
                case "Boolean":editor.putBoolean(name,pair.getBoolean(1));break;
                case "Long":editor.putLong(name,pair.getLong(1));break;
                case "Float":editor.putFloat(name,(float)pair.getDouble(1));break;
                case "String":
                    String s=pair.getString(1);
                    if(key.equals("plan"))new Block(s);
                    if(key.equals("season"))new JSONObject(s);
                    if(key.equals("start"))java.time.LocalDate.parse(s);
                    if(key.startsWith("meals:"))new JSONArray(s);
                    editor.putString(name,s);break;
                default:throw new IllegalArgumentException();
            }
        }
        try(Journal store=new Journal(c)){
            SQLiteDatabase db=store.getWritableDatabase();
            db.beginTransaction();
            try{
                for(String table:TABLES){
                    String player=prefix.substring(0,1);
                    db.delete(table,"player=?",new String[]{player});
                    JSONArray rows=root.getJSONArray(table);
                    for(int i=0;i<rows.length();i++){
                        JSONArray row=rows.getJSONArray(i);
                        if(row.length()>20)throw new IllegalArgumentException();
                        Object[] args=new Object[row.length()+1];args[0]=player;
                        for(int j=0;j<row.length();j++)args[j+1]=row.isNull(j)?null:row.getString(j);
                        if(table.equals("skill_data")){
                            byte[] pack=Base64.decode(row.getString(2),2);
                            new SkillRun(new SkillPack(pack),row.getString(3));args[3]=pack;
                        }
                        db.execSQL("INSERT INTO "+table+" VALUES(?"+String.join("",Collections.nCopies(row.length(),",?"))+")",args);
                    }
                }
                if(!editor.commit())throw new IllegalStateException();
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
        }
    }
}
