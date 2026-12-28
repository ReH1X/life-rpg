package dev.liferpg.pilot;

import android.app.*;
import android.content.Intent;
import android.os.*;
import android.view.View;
import android.webkit.*;
import android.widget.Toast;
import com.chaquo.python.*;
import com.chaquo.python.android.AndroidPlatform;
import java.io.*;
import java.util.Base64;
import org.json.JSONObject;

/** Android host. All screen composition, validation, progression and storage live in Python. */
public class MainActivity extends Activity {
    private static final String START="file:///android_asset/index.html";
    private WebView web;
    private PyObject app;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private boolean home;
    private volatile int generation;
    private volatile String currentScreen = "";

    // WebView invokes these two methods on its bridge thread. Python runs on the UI thread.
    public final class LocalScreen {
        @JavascriptInterface public String read() { return currentScreen; }
        @JavascriptInterface public void submit(String message) {
            if (message == null || message.length() >= 16384) return;
            int token = generation;
            handler.post(() -> {
                if (token == generation && app != null) send("event", message, "");
            });
        }
    }
    private final Runnable midnight=()->{send("day","","");watch();};

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if(!Python.isStarted()) Python.start(new AndroidPlatform(getApplication()));
        app=Python.getInstance().getModule("screens").callAttr("App",
            getFilesDir().getAbsolutePath()+"/python.db",this);
        web=new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.getSettings().setBlockNetworkLoads(true);
        web.getSettings().setAllowFileAccessFromFileURLs(false);
        web.getSettings().setAllowUniversalAccessFromFileURLs(false);
        web.addJavascriptInterface(new LocalScreen(), "Life");
        web.setWebViewClient(new WebViewClient(){
            @Override public void onPageFinished(WebView w,String url){showUsage();}
            @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){
                return !START.equals(r.getUrl().toString());
            }
        });
        setContentView(web);
        send("open","","");
    }

    private String encoded(InputStream source,int limit) throws IOException {
        try(InputStream in=source; ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];
            int n;
            while((n=in.read(buf))!=-1){
                if(n>limit-out.size())throw new IOException();
                out.write(buf,0,n);
            }
            return Base64.getEncoder().encodeToString(out.toByteArray());
        }
    }
    public String asset(String name)throws IOException{return encoded(getAssets().open(name),1048576);}
    private void send(String kind,String a,String b){
        if(app==null||isFinishing())return;
        try{
            JSONObject response=new JSONObject(app.callAttr("dispatch",kind,a,b).toString());
            String message=response.optString("toast");
            if(!message.isEmpty())toast(message);
            if(response.has("html")){
                generation++;
                home=response.getBoolean("home");
                web.setKeepScreenOn(response.getBoolean("awake"));
                int color=android.graphics.Color.parseColor(response.getString("color"));
                getWindow().setStatusBarColor(color);
                getWindow().setNavigationBarColor(color);
                currentScreen = response.getString("html");
                web.loadUrl(START);
            }
            switch(response.optString("action")){
                case "usage":
                    if (Build.VERSION.SDK_INT < 28) toast("Нужен Android 9 или новее");
                    else startActivity(new Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS));
                    break;
                case "notify":
                    if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0
                            && !getPreferences(0).getBoolean("asked",false)) {
                        getPreferences(0).edit().putBoolean("asked",true).apply();
                        requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},50);
                    } else startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()));
                    break;
                case "ring": ring(); break;
                case "board": board(response.getString("data"));break;
                case "skill": case "plan":
                    startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),response.getString("action").equals("skill")?45:44);
                    break;
                case "connect":
                    if(!available()){toast("Нужен Android 14 с Health Connect");break;}
                    String[] all=new String[permissions.length];
                    for(int i=0;i<all.length;i++)all[i]=perm(i);
                    requestPermissions(all,49);break;
                case "settings":
                    startActivity(new Intent("android.health.connect.action.MANAGE_HEALTH_PERMISSIONS")
                        .putExtra(Intent.EXTRA_PACKAGE_NAME,getPackageName()));break;
                case "sync": sync();break;
            }
        }catch(Exception e){
            android.util.Log.e("LifeRPG","Android host error",e);
            toast("Не удалось выполнить действие");
        }
    }

    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(result!=RESULT_OK || (request!=44 && request!=45))return;
        try{
            android.net.Uri uri=data.getData();
            if(uri==null && data.getClipData()!=null)uri=data.getClipData().getItemAt(0).getUri();
            if(uri==null||!"content".equals(uri.getScheme()))throw new IOException();
            send("import",request==45?"skill":"plan",encoded(getContentResolver().openInputStream(uri),524288));
        }catch(Exception e){toast("Проверь доступ к файлу и размер до 512 КиБ");}
    }
    @Override public void onBackPressed(){if(home)super.onBackPressed();else send("back","","");}
    @Override protected void onResume(){
        super.onResume();
        refreshUsage();
        send("resume","","");
        watch();
        if(app.callAttr("linked").toBoolean())sync();
    }
    private long minutes = -4;
    private boolean enabled;
    private final Runnable tick = this::refreshUsage;
    public void setBudget(String date, int base, int bonus) {
        android.content.SharedPreferences p = ScreenTimeJob.prefs(this);
        if (date.equals(p.getString("day","")) && base==p.getInt("base",-1)
                && bonus==p.getInt("bonus",-1)) return;
        p.edit().putString("day",date).putInt("base",base).putInt("bonus",bonus).apply();
        if (hasWindowFocus()) refreshUsage();
    }
    private void refreshUsage() {
        handler.removeCallbacks(tick);
        handler.postDelayed(tick,60000);
        ScreenTimeJob.worker.execute(() -> {
            long result = -2;
            boolean alerts = false;
            try {
                result = ScreenTimeJob.sample(getApplicationContext());
                alerts = ScreenTimeJob.alerts(this);
                ScreenTimeJob.schedule(this);
            } catch (RuntimeException e) { android.util.Log.w("LifeRPG","Screen time",e); }
            final long value = result;
            final boolean active = alerts;
            handler.post(() -> {
                minutes = value;
                enabled = active;
                showUsage();
            });
        });
    }
    private void showUsage() {
        if (app!=null && web!=null) web.evaluateJavascript(
            "window.showUsage && window.showUsage("+minutes+","+enabled+")",null);
    }
    @Override protected void onPause() {
        handler.removeCallbacks(tick);
        handler.removeCallbacks(midnight);
        super.onPause();
    }
    private void watch(){
        handler.removeCallbacks(midnight);
        handler.postDelayed(midnight,GameDay.untilReset(java.time.Instant.now())+100);
    }
    @Override protected void onDestroy(){
        ticket++;
        handler.removeCallbacksAndMessages(null);
        web.removeJavascriptInterface("Life");
        currentScreen = "";
        web.destroy();
        app.callAttr("close");
        app=null;
        super.onDestroy();
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private void ring(){
        try{
            android.media.ToneGenerator sound=new android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC,85);
            sound.startTone(android.media.ToneGenerator.TONE_PROP_ACK,650);
            new android.os.Handler(getMainLooper()).postDelayed(sound::release,900);
        }catch(RuntimeException ignored){}
        try{((android.os.Vibrator)getSystemService(VIBRATOR_SERVICE)).vibrate(android.os.VibrationEffect.createOneShot(350,-1));}catch(RuntimeException ignored){}
    }
    private final String[] permissions={"STEPS","DISTANCE","EXERCISE","ACTIVE_CALORIES_BURNED","SLEEP","HEART_RATE","WEIGHT"};
    private String perm(int i){return "android.permission.health.READ_"+permissions[i];}
    boolean allowed(int i){return checkSelfPermission(perm(i))==0;}
    private int ticket;
    private boolean available(){return android.os.Build.VERSION.SDK_INT>=34&&Tracker.supported(this);}
    public boolean hasSteps(){return available() && allowed(0);}
    @Override public void onRequestPermissionsResult(int code,String[] p,int[] grants){
        super.onRequestPermissionsResult(code,p,grants);
        if(code==50){ refreshUsage(); return; }
        if(code!=49)return;
        boolean any=false;
        for(int i=0;i<permissions.length;i++)any|=allowed(i);
        send("permission",any?"yes":"no","");
        if(any)sync();
    }
    private void sync(){
        if(!available())return;
        try{new Tracker(this,++ticket).read();}
        catch(Exception e){toast("Health Connect недоступен");}
    }
    void received(int token,String date,Integer steps,String summary){
        if(token==ticket && GameDay.today().equals(date) && app!=null && app.callAttr("linked").toBoolean())
            send("health",steps!=null&&hasSteps()?steps.toString():"",summary);
    }
    private void board(String payload){
        try(java.io.InputStream in=getAssets().open("board.html")){
            String html=new String(Base64.getDecoder().decode(encoded(in,262144)),"UTF-8").replace("__DATA__",payload);
            Dialog d=new Dialog(this,android.R.style.Theme_Material_Light_NoActionBar);
            android.webkit.WebView w=new android.webkit.WebView(this);
            android.webkit.WebSettings settings=w.getSettings();
            settings.setAllowFileAccess(false);
            settings.setAllowContentAccess(false);
            settings.setBlockNetworkLoads(true);
            settings.setJavaScriptEnabled(true);
            w.setWebChromeClient(new android.webkit.WebChromeClient(){
                @Override public void onReceivedTitle(android.webkit.WebView view,String title){
                    if("solved".equals(title)||"exit".equals(title))view.post(()->{if(d.isShowing())d.dismiss();});
                }
            });
            d.setContentView(w);
            d.setOnDismissListener(x->{w.stopLoading();d.setContentView(new View(this));w.destroy();});
            d.show();
            w.loadData(android.util.Base64.encodeToString(html.getBytes("UTF-8"),android.util.Base64.NO_WRAP),"text/html","base64");
        }catch(Exception ex){toast("Не удалось открыть доску. Проверь Android System WebView.");}
    }
}
