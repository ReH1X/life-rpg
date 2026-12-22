package dev.liferpg.pilot;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;

// The optional provider is packaged only in registered XMS builds.
public interface MiSource {
    Intent authorize(Activity activity);
    void read(Activity activity,MiSteps range,Callback callback);
    interface Callback { void finish(Integer steps,String error); }

    static boolean service(Activity activity){
        try{
            ApplicationInfo info=activity.getPackageManager().getApplicationInfo("com.xiaomi.healthkit",0);
            return info.enabled&&(info.flags&(ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))!=0;
        }catch(PackageManager.NameNotFoundException|SecurityException e){return false;}
    }
    static MiSource load(){
        try{
            return (MiSource)Class.forName("dev.liferpg.pilot.RegisteredMiSource").getDeclaredConstructor().newInstance();
        }catch(ReflectiveOperationException|LinkageError|RuntimeException e){return null;}
    }
}
