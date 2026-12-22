package dev.liferpg.pilot;
import android.app.*;
import android.content.*;
import android.os.*;
import android.webkit.*;
import android.widget.*;
import android.location.*;
import android.hardware.*;
import android.bluetooth.*;
import org.json.*;
import java.util.*;
import java.io.*;

public class Season extends Activity implements SensorEventListener,LocationListener {
    WebView web;
    SharedPreferences p;
    String prefix;
    LocationManager gps;
    SensorManager motion;
    BluetoothGatt gatt;
    float base=-1;
    boolean tracking;
    public void onCreate(Bundle b){
        super.onCreate(b);
        p=getSharedPreferences("profiles",0);
        prefix=getIntent().getIntExtra("player",1)+"_";
        gps=getSystemService(LocationManager.class);
        motion=getSystemService(SensorManager.class);
        web=new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.getSettings().setBlockNetworkLoads(true);
        web.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}
        });
        web.addJavascriptInterface(this,"Life");
        setContentView(web);
        try(InputStream in=getAssets().open("season.html")){
            String html=new Scanner(in,"UTF-8").useDelimiter("\\A").next();
            web.loadDataWithBaseURL("https://season.invalid/",html,"text/html","UTF-8",null);
        }catch(Exception e){finish();}
    }
    public void onBackPressed(){web.evaluateJavascript("back()",null);}
    @JavascriptInterface public String today(){return GameDay.today();}
    @JavascriptInterface public String load(){
        try{
            JSONObject days=new JSONObject();
            for(String key:p.getAll().keySet())if(key.startsWith(prefix+"seasonDay:"))days.put(key.substring(prefix.length()+10),new JSONObject(p.getString(key,"{}")));
            JSONArray skills=new JSONArray();
            for(PlannedSkill s:PlannedSkill.ALL)skills.put(new JSONArray().put(s.title).put(s.hours));
            return new JSONObject().put("page",getIntent().getStringExtra("page")).put("days",days).put("skills",skills)
                .put("state",new JSONObject(p.getString(prefix+"season","{}"))).toString();
        }catch(Exception e){return "{}";}
    }
    @JavascriptInterface public boolean save(String json){
        if(json.length()>5000000)return false;
        try{new JSONObject(json);p.edit().putString(prefix+"season",json).apply();return true;}catch(Exception e){return false;}
    }
    void event(String name,Object value){runOnUiThread(()->{
        if(!isDestroyed())web.evaluateJavascript("receive("+JSONObject.quote(name)+","+JSONObject.quote(String.valueOf(value))+")",null);
    });}
    void message(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    @JavascriptInterface public void action(String op,String arg){runOnUiThread(()->{
        try{
            switch(op){
                case "close":finish();break;
                case "meal":
                    JSONArray row=new JSONArray(arg);
                    if(row.length()!=7||row.getString(1).length()>100)throw new IOException();
                    for(int i=3;i<7;i++)if(!(row.get(i) instanceof Number)||row.getDouble(i)<0||row.getDouble(i)>100000)throw new IOException();
                    String k=prefix+"meals:"+today();
                    p.edit().putString(k,new JSONArray(p.getString(k,"[]")).put(row).toString()).apply();
                    message("Добавлено в питание");break;
                case "geo":startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),5);break;
                case "photo": startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),4);break;
                case "export": startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").putExtra(Intent.EXTRA_TITLE,"LifeRPG-"+today()+".json"),1);break;
                case "import": startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/json"),2);break;
                case "scan":startActivityForResult(new Intent("com.google.zxing.client.android.SCAN").putExtra("SCAN_MODE","PRODUCT_MODE"),3);break;
                case "gps":if(tracking){stopGps();break;}
                    if(checkSelfPermission("android.permission.ACCESS_FINE_LOCATION")!=0){requestPermissions(new String[]{"android.permission.ACCESS_FINE_LOCATION","android.permission.ACCESS_COARSE_LOCATION"},11);break;}
                    if(!gps.isProviderEnabled("gps")){message("Включи GPS");break;}
                    gps.requestLocationUpdates("gps",4000,5,this);tracking=true;event("gps","1");break;
                case "sensor":
                    if(Build.VERSION.SDK_INT>=29&&checkSelfPermission("android.permission.ACTIVITY_RECOGNITION")!=0){requestPermissions(new String[]{"android.permission.ACTIVITY_RECOGNITION"},12);break;}
                    Sensor counter=motion.getDefaultSensor(Sensor.TYPE_STEP_COUNTER);
                    if(counter==null||!motion.registerListener(this,counter,SensorManager.SENSOR_DELAY_NORMAL))message("Шагомер недоступен");
                    else event("sensor","0");break;
                case "pulse":pulse();break;
                case "alarm":
                    if(!arg.isEmpty()&&Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0){requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},13);break;}
                    AlarmManager a=getSystemService(AlarmManager.class);
                    PendingIntent pi=PendingIntent.getBroadcast(this,31,new Intent(this,SeasonWidget.class).setAction("life.remind"),PendingIntent.FLAG_IMMUTABLE);
                    a.cancel(pi);
                    if(!arg.isEmpty()){
                        Calendar t=Calendar.getInstance();t.set(Calendar.HOUR_OF_DAY,Integer.parseInt(arg.substring(0,2)));t.set(Calendar.MINUTE,Integer.parseInt(arg.substring(3,5)));t.set(Calendar.SECOND,0);
                        if(t.getTimeInMillis()<=System.currentTimeMillis())t.add(Calendar.DATE,1);
                        a.setInexactRepeating(AlarmManager.RTC_WAKEUP,t.getTimeInMillis(),86400000L,pi);
                    }
                    message(arg.isEmpty()?"Напоминание отключено":"Напоминание около "+arg+" по времени телефона");break;
            }
        }catch(ActivityNotFoundException ex){message("Нет совместимого приложения для этого действия");}
        catch(Exception ex){message("Действие недоступно. Проверь разрешения");}
    });}
    public void onRequestPermissionsResult(int code,String[] names,int[] grants){
        super.onRequestPermissionsResult(code,names,grants);
        message(grants.length>0&&grants[0]==0?"Доступ выдан. Нажми ещё раз":"Нет разрешения");
    }
    protected void onActivityResult(int request,int result,Intent i){
        super.onActivityResult(request,result,i);
        if(result!=RESULT_OK||i==null)return;
        try{
            if(request==3){String code=i.getStringExtra("SCAN_RESULT");if(code!=null&&code.matches("[0-9]{6,14}"))event("code",code);return;}
            if(i.getData()==null||!"content".equals(i.getData().getScheme()))return;
            if(request==5){
                try(InputStream in=getContentResolver().openInputStream(i.getData())){
                    ByteArrayOutputStream data=new ByteArrayOutputStream();byte[] part=new byte[8192];int n;
                    while((n=in.read(part))!=-1){if(data.size()+n>1500000)throw new IOException();data.write(part,0,n);}
                    event("geo",data.toString("UTF-8"));return;
                }
            }
            if(request==4){
                android.graphics.BitmapFactory.Options opt=new android.graphics.BitmapFactory.Options();
                opt.inJustDecodeBounds=true;
                try(InputStream in=getContentResolver().openInputStream(i.getData())){android.graphics.BitmapFactory.decodeStream(in,null,opt);}
                opt.inJustDecodeBounds=false;opt.inSampleSize=Math.max(1,Math.max(opt.outWidth,opt.outHeight)/400);
                try(InputStream in=getContentResolver().openInputStream(i.getData())){
                    ByteArrayOutputStream buf=new ByteArrayOutputStream();
                    android.graphics.BitmapFactory.decodeStream(in,null,opt).compress(android.graphics.Bitmap.CompressFormat.JPEG,72,buf);
                    event("photo",android.util.Base64.encodeToString(buf.toByteArray(),2));
                }
            }else if(request==1){
                try(OutputStream out=getContentResolver().openOutputStream(i.getData(),"wt")){out.write(Archive.export(this,p,prefix).getBytes("UTF-8"));}
                message("Копия сохранена");
            }else if(request==2){
                String json;
                try(InputStream in=getContentResolver().openInputStream(i.getData())){
                    ByteArrayOutputStream data=new ByteArrayOutputStream();byte[] part=new byte[8192];int n;
                    while((n=in.read(part))!=-1){if(data.size()+n>24000000)throw new IOException();data.write(part,0,n);}
                    json=data.toString("UTF-8");
                }
                new AlertDialog.Builder(this).setTitle("Заменить текущий профиль?").setMessage("Используй только свою копию LIFE RPG. Текущий прогресс будет заменён.").setNegativeButton("Отмена",null).setPositiveButton("Восстановить",(d,w)->{
                    try{Archive.restore(this,p,prefix,json);message("Профиль восстановлен");finish();}
                    catch(Exception ex){message("Копия не подходит");}
                }).show();
            }
        }catch(Exception ex){message("Не удалось обработать файл");}
    }
    void stopGps(){if(tracking)gps.removeUpdates(this);tracking=false;event("gps","0");}
    public void onLocationChanged(Location l){if(tracking&&l.hasAccuracy()&&l.getAccuracy()<=35)event("point",l.getLatitude()+","+l.getLongitude());}
    public void onStatusChanged(String s,int n,Bundle b){}
    public void onProviderEnabled(String s){}
    public void onProviderDisabled(String s){stopGps();}
    public void onAccuracyChanged(Sensor s,int i){}
    public void onSensorChanged(SensorEvent e){if(base<0||base>e.values[0])base=e.values[0];event("sensor",(int)(e.values[0]-base));}
    static UUID uuid(String key){return UUID.fromString("0000"+key+"-0000-1000-8000-00805f9b34fb");}
    void pulse(){
        if(Build.VERSION.SDK_INT<31){message("Нужен Android 12+");return;}
        if(checkSelfPermission("android.permission.BLUETOOTH_CONNECT")!=0){requestPermissions(new String[]{"android.permission.BLUETOOTH_CONNECT"},14);return;}
        BluetoothAdapter adapter=getSystemService(BluetoothManager.class).getAdapter();
        List<BluetoothDevice> devices=new ArrayList<>(adapter.getBondedDevices());
        if(devices.isEmpty()){message("Сначала выполни сопряжение в настройках Bluetooth");return;}
        String[] names=new String[devices.size()];
        for(int i=0;i<names.length;i++)names[i]=String.valueOf(devices.get(i).getName());
        new AlertDialog.Builder(this).setTitle("Датчик пульса BLE").setItems(names,(d,i)->{
            try{
                if(gatt!=null)gatt.close();
                gatt=devices.get(i).connectGatt(this,false,new BluetoothGattCallback(){
                    public void onConnectionStateChange(BluetoothGatt g,int status,int state){
                        if(state==2)g.discoverServices();else if(state==0)event("pulse","нет соединения");
                    }
                    public void onServicesDiscovered(BluetoothGatt g,int status){
                        try{
                            BluetoothGattCharacteristic h=g.getService(uuid("180d")).getCharacteristic(uuid("2a37"));
                            g.setCharacteristicNotification(h,true);
                            BluetoothGattDescriptor desc=h.getDescriptor(uuid("2902"));desc.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
                            if(!g.writeDescriptor(desc))event("pulse","нет подписки");
                        }catch(Exception e){event("pulse","нет стандартного пульсометра");}
                    }
                    public void onCharacteristicChanged(BluetoothGatt g,BluetoothGattCharacteristic h){
                        byte[] b=h.getValue();if(b!=null&&b.length>=2)event("pulse",h.getIntValue((b[0]&1)==0?17:18,1));
                    }
                },BluetoothDevice.TRANSPORT_LE);
            }catch(Exception e){message("Нет подключения");}
        }).show();
    }
    protected void onStop(){
        stopGps();motion.unregisterListener(this);base=-1;
        if(gatt!=null){try{gatt.close();}catch(Exception ignored){}gatt=null;}
        super.onStop();
    }
    protected void onDestroy(){web.destroy();super.onDestroy();}
}
