package dev.liferpg.pilot;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.widget.RemoteViews;
import org.json.JSONObject;
public class SeasonWidget extends AppWidgetProvider {
    static PendingIntent launch(Context c){
        return PendingIntent.getActivity(c,0,new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE);
    }
    static void refresh(Context c){
        AppWidgetManager manager=AppWidgetManager.getInstance(c);
        ComponentName name=new ComponentName(c,SeasonWidget.class);
        if(manager.getAppWidgetIds(name).length==0)return;
        SharedPreferences p=c.getSharedPreferences("profiles",0);
        String msg="First Steps";
        try{
            JSONObject day=new JSONObject(p.getString(p.getInt("current",1)+"_seasonDay:"+GameDay.today(),"{}"));
            msg+="\n"+day.optInt("steps")+" шагов   ·   "+day.optInt("read")+" мин чтения";
        }catch(Exception ignored){}
        RemoteViews v=new RemoteViews(c.getPackageName(),c.getResources().getIdentifier("season_widget","layout",c.getPackageName()));
        int id=c.getResources().getIdentifier("today","id",c.getPackageName());
        v.setTextViewText(id,msg);v.setOnClickPendingIntent(id,launch(c));manager.updateAppWidget(name,v);
    }
    public void onUpdate(Context c,AppWidgetManager m,int[] ids){refresh(c);}
    public void onReceive(Context c,Intent i){
        if(!"life.remind".equals(i.getAction())){super.onReceive(c,i);return;}
        NotificationManager n=c.getSystemService(NotificationManager.class);
        n.createNotificationChannel(new NotificationChannel("daily","Ежедневные задания",3));
        if(android.os.Build.VERSION.SDK_INT<33||c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")==0)
            n.notify(31,new Notification.Builder(c,"daily").setSmallIcon(android.R.drawable.ic_popup_reminder).setContentTitle("First Steps").setContentText("Проверь задания на сегодня").setAutoCancel(true).setContentIntent(launch(c)).build());
    }
}
