package dev.liferpg.pilot;

import android.app.*;
import org.json.*;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
    private int INK,GRAY,PAPER,SURFACE,ACCENT,TINT,ON;
    private int tab;
    private final String[] themes={"Песок","Хвойный лес","Полночь","Аметист","Фарфор","Классика"};
    private final String[] palettes={"FFFCF6 302821 F6F1E8 6B5C4E 984718","172927 ECFFF8 0D1918 ADCBC2 65E4B4",
        "171E30 F1F4FF 0D111F B2BBD3 8CB8FF","251937 FFF6FF 170F24 CEBDD9 CB9DFF",
        "FFFFFF 162339 F0F4FA 52617A 214FBD","FFFFFF 173D35 F3F4ED 52675F 17624E"};
    private int color(String c){return android.graphics.Color.parseColor("#"+c);}
    private void theme(){
        String[] c=palettes[prefs.getInt(key("palette"),0)].split(" ");
        SURFACE=color(c[0]);INK=color(c[1]);PAPER=color(c[2]);GRAY=color(c[3]);ACCENT=color(c[4]);
        ON=android.graphics.Color.luminance(ACCENT)>.4?0xff111722:0xffffffff;
        TINT=android.graphics.Color.rgb(((SURFACE>>16&255)*7+(ACCENT>>16&255))/8,((SURFACE>>8&255)*7+(ACCENT>>8&255))/8,((SURFACE&255)*7+(ACCENT&255))/8);
        getWindow().setStatusBarColor(ON==0xffffffff?ACCENT:PAPER);
        getWindow().setNavigationBarColor(ON==0xffffffff?ACCENT:PAPER);
    }
    private Journal journal;
    private SharedPreferences prefs;
    private int player;
    private LinearLayout root;
    private String key(String s){return player+"_"+s;}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int color){
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(18));
        return bg;
    }
    private void add(LinearLayout box,View v,int gap){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=dp(gap);
        box.addView(v,lp);
    }
    private LinearLayout card(){
        LinearLayout box=new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18),dp(10),dp(18),dp(18));
        box.setBackground(shape(SURFACE));
        add(root,box,14);
        return box;
    }
    private TextView text(LinearLayout box,String s,int size,int color){
        TextView t=new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if(size>=20)t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        add(box,t,8);
        return t;
    }
    private void button(LinearLayout box,String s,View.OnClickListener listener){
        Button b=new Button(this);
        b.setText(s); b.setAllCaps(false); b.setTextSize(16);
        b.setBackground(shape(ACCENT)); b.setTextColor(ON);
        b.setOnClickListener(listener);
        add(box,b,14);
    }
    private EditText input(LinearLayout box,String hint,String value){
        EditText e=new EditText(this);
        e.setHint(hint);e.setText(value);e.setTextColor(INK);e.setHintTextColor(GRAY);
        e.setBackground(shape(TINT));e.setPadding(dp(14),dp(12),dp(14),dp(12));
        e.setSingleLine(true);e.setSaveEnabled(false);
        add(box,e,8);
        return e;
    }
    public void onCreate(Bundle b){
        super.onCreate(b);
        journal=new Journal(this);
        prefs=getSharedPreferences("profiles",MODE_PRIVATE);
        // dev6 saved the selected local slot. Never expose a selector or accept a slot via intents.
        player=prefs.getInt("current",1)==2?2:1;
        // Profile data survives updates.
        theme();
        show();
    }
    protected void onDestroy(){ticks.removeCallbacksAndMessages(null);if(popup!=null)popup.dismiss();journal.close();super.onDestroy();}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private boolean sport;
    private String dateShown="";
    private final android.os.Handler ticks=new android.os.Handler(android.os.Looper.getMainLooper());
    private Dialog popup;
    private String day(){return GameDay.today();}
    private final Runnable rollover=()->{
        if(!dateShown.equals(day()))show();else watchDay();
    };
    private void watchDay(){
        ticks.removeCallbacks(rollover);
        ticks.postDelayed(rollover,GameDay.untilReset(java.time.Instant.now()));
    }
    private Block block;
    private int owner=-1;
    private int index;
    private boolean sick(int i){return prefs.getBoolean(key("sick"+i),false);}
    private boolean demo(){return prefs.getBoolean(key("demo"),false);}
    private BlockReport report(){
        return new BlockReport(block,prefs.getString(key("start"),dateShown),index,this::done,this::sick);
    }
    private void clearDays(SharedPreferences.Editor e){
        for(int i=0;i<56;i++)for(String k:new String[]{"begun","done","timer","rest","sick"})e.remove(key(k+i));
    }
    private void archive(SharedPreferences.Editor e){
        BlockReport r=report();
        int id=prefs.getInt(key("archives"),0)+1;
        e.putInt(key("archives"),id)
            .putInt(key("earnedStrength"),strengthCount())
            .putInt(key("earnedSessions"),prefs.getInt(key("earnedSessions"),0)+r.full)
            .putString(key("label"+id),r.period+" · "+block.title)
            .putString(key("report"+id),r.summary()+"\n"+r.details);
        clearDays(e);
    }
    private void history(){
        int count=prefs.getInt(key("archives"),0);
        LinearLayout list=new LinearLayout(this);
        Dialog dialog=sheet("Прошлые блоки",list);
        for(int i=count;i>0;i--){
            int id=i;
            String name=prefs.getString(key("label"+i),"");
            link(list,name+"  ›",v->{
                dialog.dismiss();
                LinearLayout report=new LinearLayout(this);
                Dialog view=sheet(name,report);
                link(report,"‹  Прошлые блоки",a->{view.dismiss();history();});
                text(report,prefs.getString(key("report"+id),""),16,INK);
                view.setOnCancelListener(a->history());
                present(view);
            });
        }
        button(list,"Закрыть",v->dialog.dismiss());
        present(dialog);
    }
    private int done(int i){return prefs.getInt(key("done"+i),0);}
    private String timer(int i){return key("timer"+i);}
    private int finished(){
        int n=0;
        for(int i=0;i<56;i++)if(block.days[i].complete(done(i)))n++;
        return n;
    }
    private void loadBlock(){
        if(owner!=player){
            owner=player;
            block=null;
            String raw=prefs.getString(key("plan"),null);
            if(raw!=null)try{block=new Block(raw);}catch(Exception ex){toast("Ошибка чтения плана");}
        }
        index=block==null?-1:Block.offset(prefs.getString(key("start"),dateShown),dateShown);
    }
    private String file(java.io.InputStream input)throws java.io.IOException{
        try(java.io.InputStream in=input;java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){
            byte[] b=new byte[4096];int n;
            while((n=in.read(b))!=-1){
                if(out.size()+n>512000)throw new java.io.IOException();
                out.write(b,0,n);
            }
            return out.toString("UTF-8");
        }
    }
    private void preview(Block plan,String date,Runnable back){
        boolean active=plan==block;
        BlockReport r=active?report():null;
        java.time.LocalDate start=java.time.LocalDate.parse(date);
        LinearLayout list=new LinearLayout(this);
        Dialog schedule=sheet(active?"Расписание и прогресс":"Состав программы",list);
        if(active)text(list,r.summary(),15,INK);

        for(int w=0;w<8;w++){
            int first=w*7;
            LinearLayout week=new LinearLayout(this);
            week.setOrientation(LinearLayout.VERTICAL);
            String heading="Неделя "+(w+1)+(w==7?" · Разгрузка":"")+"   "+start.plusDays(first).format(BlockReport.DATE);
            boolean opened=active?index/7==w:w==0;
            Button toggle=new Button(this);
            toggle.setAllCaps(false);
            toggle.setText((opened?"−  ":"+  ")+heading);
            toggle.setTextColor(PAPER);toggle.setBackground(shape(INK));toggle.setTextSize(15);
            toggle.setPadding(dp(8),dp(12),dp(8),dp(12));
            toggle.setOnClickListener(v->{
                boolean open=week.getVisibility()!=View.VISIBLE;
                week.setVisibility(open?View.VISIBLE:View.GONE);
                toggle.setText((open?"−  ":"+  ")+heading);
            });
            add(list,toggle,8);
            week.setVisibility(opened?View.VISIBLE:View.GONE);
            add(list,week,0);
            for(int i=first;i<first+7;i++){
                Block.Session s=plan.days[i];
                String label=active?r.rows[i]:start.plusDays(i).format(BlockReport.DATE)+"   "+(s.steps.isEmpty()?"Отдых":s.title);
                TextView row=text(week,label+(s.steps.isEmpty()?"":"   ▾"),16,active&&i==index?INK:GRAY);
                if(active&&i==index){
                    row.setBackground(shape(TINT));row.setPadding(dp(10),dp(10),dp(10),dp(10));
                }
                row.setMinHeight(dp(48));row.setGravity(Gravity.CENTER_VERTICAL);
                if(s.steps.isEmpty())continue;
                int completed=active?done(i):0;
                StringBuilder details=new StringBuilder();
                for(int j=0;j<s.steps.size();j++){
                    Block.Step step=s.steps.get(j);
                    if(step.number!=1)continue;
                    if(details.length()>0)details.append("\n\n");
                    details.append(step.name).append(" · ").append(step.sets).append(" × ").append(step.goal());
                    if(active)details.append("\nГотово ").append(Math.min(step.sets,Math.max(0,completed-j))).append(" из ").append(step.sets);
                    if(s.restAfter(j+1)>0)details.append(" · Отдых ").append(step.rest).append(" сек.");
                }
                TextView body=text(week,details.toString(),15,INK);
                body.setPadding(dp(12),dp(10),dp(12),dp(10));body.setBackground(shape(PAPER));
                body.setVisibility(View.GONE);
                row.setOnClickListener(v->{
                    boolean open=body.getVisibility()!=View.VISIBLE;
                    row.setText(label+(open?"   ▴":"   ▾"));
                    body.setVisibility(open?View.VISIBLE:View.GONE);
                });
            }
        }
        button(list,active?"Закрыть":"Назад",v->{schedule.dismiss();back.run();});
        schedule.setOnCancelListener(d->back.run());
        present(schedule);
    }
    private void plans(boolean previewOnly){
        LinearLayout list=new LinearLayout(this);
        Dialog dialog=sheet("Программы на 8 недель",list);
        if(previewOnly)text(list,"Сейчас доступен просмотр. Выбрать другой план можно после текущего блока.",15,GRAY);
        for(String asset:new String[]{"demo","home","runwalk"}){
            try{
                String raw=file(getAssets().open(asset+".lrtraining"));
                Block plan=new Block(raw);
                String note=asset.equals("home")?"Устойчивый стул без колёс и коврик. Силовые упражнения, ходьба и гибкость.":
                    asset.equals("runwalk")?"1 мин бега и 90 сек ходьбы. Трижды в неделю, 5–8 интервалов. При усталости переходи на шаг.":
                    "Турник, резинка, стул и устойчивые упоры. Три силовых дня и два дня ходьбы в неделю.";
                button(list,plan.title+" · "+plan.total+" занятий",v->{
                    dialog.dismiss();
                    if(previewOnly)preview(plan,day(),()->plans(true));
                    else offer(raw,note);
                });
                text(list,note,15,GRAY);
            }catch(Exception e){text(list,"Не удалось открыть план "+asset,15,GRAY);}
        }
        link(list,"Закрыть",v->dialog.dismiss());
        present(dialog);
    }
    private void offer(String raw,String note){
        try{
            Block plan=new Block(raw);
            LinearLayout body=new LinearLayout(this);
            Dialog dialog=sheet(plan.title,body);
            text(body,"8 недель · "+plan.total+" занятий. День 1 — сегодня. Выбор на 56 дней.\n\n"+
                    (note==null?"":note+"\nРаботай с запасом сил. При боли остановись.\n\n")+
                    (demo()?"Старое демо уйдёт в архив. Подтверждённые тренировки и награды сохранятся.":""),16,INK);
            link(body,"Состав программы  ›",v->{dialog.dismiss();preview(plan,day(),()->offer(raw,note));});
            button(body,"Начать блок",v->{
                    dialog.dismiss();
                    SharedPreferences.Editor e=prefs.edit();
                    if(block!=null){
                        if(!demo() && Block.offset(prefs.getString(key("start"),day()),day())<56)return;
                        archive(e);
                    }
                    e.putBoolean(key("demo"),false).putString(key("plan"),raw).putString(key("start"),day()).apply();
                    owner=-1;show();
                });
            link(body,"Отмена",v->dialog.dismiss());
            present(dialog);
        }catch(Exception ex){toast("Нужен файл .lrtraining версии 1 на 56 дней");}
    }
    protected void onActivityResult(int request,int result,android.content.Intent data){
        super.onActivityResult(request,result,data);
        if(request==88){owner=-1;library=null;show();return;}
        if(request==MI_AUTH){
            if(result==RESULT_OK)readMi(true);
            else toast("Доступ Xiaomi не подтверждён. Источник сохранён.");
            return;
        }
        if(request==45){
            if(result!=RESULT_OK)return;
            android.net.Uri uri=data==null?null:data.getData();
            if(uri==null&&data!=null&&data.getClipData()!=null&&data.getClipData().getItemCount()==1)
                uri=data.getClipData().getItemAt(0).getUri();
            if(!inSkills)openSkill(null);
            if(uri==null||!"content".equals(uri.getScheme())){
                toast("Нет доступа к файлу. Попробуй другой проводник");return;
            }
            readSkill(uri);
            return;
        }
        if(request!=44||result!=RESULT_OK||data==null||data.getData()==null)return;
        try{offer(file(getContentResolver().openInputStream(data.getData())),null);}
        catch(Exception ex){toast("Не удалось открыть файл программы");}
    }
    private void trainingCard(){
        link(root,"Конструктор и рекорды   ›",v->season("sport"));
        link(root,"Маршрут и датчики   ›",v->season("map"));
        if(prefs.getInt(key("archives"),0)>0)link(root,"Прошлые блоки",v->history());
        LinearLayout b=card();
        if(block==null){
            text(b,"План на 8 недель",21,INK);
            button(b,"Выбрать программу",v->plans(false));
            link(b,"Загрузить свой файл",v->startActivityForResult(new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).addCategory(android.content.Intent.CATEGORY_OPENABLE).setType("*/*"),44));
            return;
        }
        if(demo())button(b,"Заменить демо",v->plans(false));
        else if(index<56)link(b,"Каталог программ",v->plans(true));
        boolean in=index>=0 && index<56;
        if(index>=56)text(b,block.title,20,INK);
        if(index>=56){
            text(b,report().summary(),16,INK);
            if(!demo()){
                button(b,"Повторить программу",v->offer(prefs.getString(key("plan"),""),null));
                link(b,"Выбрать встроенную программу",v->plans(false));
                button(b,"Начать другую программу",v->startActivityForResult(new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).addCategory(android.content.Intent.CATEGORY_OPENABLE).setType("*/*"),44));
            }
        }else if(index<0)text(b,"Начало блока · "+prefs.getString(key("start"),""),16,INK);
        if(in){
            Block.Session s=block.days[index];
            int d=done(index);
            if(s.steps.isEmpty())text(b,"Сегодня отдых",19,INK);
            else if(sick(index)){
                text(b,"Занятие отменено по болезни",17,INK);
                link(b,"Вернуть занятие на сегодня",v->{
                    if(dateShown.equals(day()))prefs.edit().remove(key("sick"+index)).apply();
                    show();
                });
            }
            else if(s.complete(d))text(b,"✓  Тренировка на сегодня выполнена",19,INK);
            else{
                button(b,prefs.getBoolean(key("begun"+index),false)?"Продолжить тренировку":"Начать тренировку",v->{
                    if(!dateShown.equals(day())){show();return;}
                    prefs.edit().putBoolean(key("begun"+index),true).apply();
                    sport=true;show();
                });
                link(b,"Отменить по болезни",v->panel("Отменить тренировку?","Тренировка не нужна для зачёта дня. Таймер остановится. До конца дня занятие можно вернуть.","Отменить тренировку",()->{
                        if(dateShown.equals(day()))prefs.edit().putBoolean(key("sick"+index),true).remove(timer(index)).apply();
                        show();
                    }));
            }
        }
        link(b,"Расписание и прогресс",v->preview(block,prefs.getString(key("start"),dateShown),()->{}));
        if(prefs.getBoolean(key("demo"),false))link(b,"Убрать демо",v->
            panel("Убрать демо?","Демо и его награды будут удалены. Остальные задания сохранятся.","Убрать",()->{
                android.content.SharedPreferences.Editor e=prefs.edit();
                for(String k:new String[]{"demo","plan","start"})e.remove(key(k));
                clearDays(e);
                e.apply();owner=-1;show();
            }));
    }
    private void ring(){
        try{
            android.media.ToneGenerator sound=new android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC,85);
            sound.startTone(android.media.ToneGenerator.TONE_PROP_ACK,650);
            new android.os.Handler(getMainLooper()).postDelayed(sound::release,900);
        }catch(RuntimeException ignored){}
        try{((android.os.Vibrator)getSystemService(VIBRATOR_SERVICE)).vibrate(android.os.VibrationEffect.createOneShot(350,-1));}catch(RuntimeException ignored){}
    }
    private void clock(TextView face,long until){
        ticks.post(new Runnable(){
            public void run(){
                if(!dateShown.equals(day())){sport=false;show();return;}
                long left=Block.left(until,System.currentTimeMillis());
                face.setText(String.format(Locale.ROOT,"%02d:%02d",left/60,left%60));
                if(left>0)ticks.postDelayed(this,200);
                else{
                    prefs.edit().putLong(timer(index),prefs.getBoolean(key("rest"+index),false)?0:-1).apply();
                    ring();show();
                }
            }
        });
    }
    private void session(){
        Block.Session s=block.days[index];
        int d=done(index);
        Block.Step step=s.steps.get(d);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        text(root,"Неделя "+(index/7+1)+"   ·   День "+(index+1)+" / 56",14,GRAY);
        bar(root,d,s.steps.size());
        text(root,"Готово  "+d+" из "+s.steps.size()+" подходов",15,GRAY);
        long deadline=prefs.getLong(timer(index),0);
        boolean rest=deadline>0 && prefs.getBoolean(key("rest"+index),false);
        LinearLayout b=card();
        b.setBackground(shape(INK));
        String[] parts=step.name.split("·",2);
        text(b,rest?"Отдых":parts[0].trim(),24,PAPER);
        if(!rest&&parts.length==2)text(b,parts[1].trim(),17,PAPER);
        text(b,(rest?"Далее · "+step.name+"\n":"")+"Подход "+step.number+" из "+step.sets+"    ·    "+step.goal(),17,PAPER);
        if(deadline>0){
            TextView face=text(b,"",44,PAPER);
            clock(face,deadline);
            text(b,"Оставь экран открытым. Звук зависит от громкости медиа.",14,PAPER);
            if(rest)button(root,"Закончить отдых",v->{prefs.edit().putLong(timer(index),0).apply();show();});
            else link(root,"Сбросить таймер подхода",v->{prefs.edit().putLong(timer(index),0).apply();show();});
        }else if(step.seconds>0 && deadline==0){
            button(root,"Запустить таймер подхода",v->{
                prefs.edit().putBoolean(key("rest"+index),false).putLong(timer(index),System.currentTimeMillis()+1000L*step.seconds).apply();show();
            });
        }else{
            if(step.seconds>0)text(b,"Время вышло. Подтверди выполнение.",15,PAPER);
            int pause=s.restAfter(d+1);
            text(root,d+1==s.steps.size()?"Последний подход":pause>0?"После подхода — отдых "+pause+" сек.":"Далее без паузы",15,GRAY);
            button(root,d+1==s.steps.size()?"Подход выполнен · Завершить":"Подход выполнен",v->{
                if(!dateShown.equals(day())){sport=false;show();return;}
                if(done(index)!=d)return;
                prefs.edit().putInt(key("done"+index),d+1).putBoolean(key("rest"+index),pause>0)
                    .putLong(timer(index),pause==0?0:System.currentTimeMillis()+pause*1000L).apply();
                if(s.complete(d+1)){sport=false;toast("✓ Тренировка выполнена");}
                show();
            });
        }
        link(root,"Выйти и продолжить позже",v->{sport=false;show();});
        LinearLayout list=card();
        text(list,"Сегодня по плану",20,INK);
        for(int i=0;i<s.steps.size();i++){
            Block.Step item=s.steps.get(i);
            if(item.number==1){
                int complete=Math.min(item.sets,Math.max(0,d-i));
                text(list,(complete==item.sets?"✓  ":"")+item.name+"   "+complete+"/"+item.sets+"  ·  "+item.goal(),16,INK);
            }
        }
    }
    @Override public void onBackPressed(){
        if(achievements){closeAchievements();return;}
        if(inSkills){skillBack();return;}
        if(sport){sport=false;show();}else if(tab!=0){go(0);}else super.onBackPressed();
    }
    @Override protected void onStop(){endDrag(false);ticks.removeCallbacksAndMessages(null);super.onStop();}
    @Override protected void onResume(){
        super.onResume();
        if(!dateShown.equals(day())){sport=false;show();}else if(sport)show();else watchDay();
        if(!sport&&tab==0&&!inSkills&&stepState!=linked())show();
        if(!sport)syncHealth(false);
    }
    private boolean current(Quests q){
        if(q.date.equals(day()) && player==q.player)return true;
        toast("Начался другой день. Проверь данные заново.");show();return false;
    }
    private void bar(LinearLayout box,int value,int max){
        ProgressBar b=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        b.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));b.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(TINT));b.setMax(max);b.setProgress(Math.min(value,max));add(box,b,7);
    }
    private void link(LinearLayout box,String label,View.OnClickListener action){
        TextView t=text(box,label,16,INK);
        t.setMinHeight(dp(46));t.setGravity(Gravity.CENTER_VERTICAL);
        t.setOnClickListener(action);
    }
    private void meter(LinearLayout box,String title,int n,int goal,String unit){
        text(box,(n>=goal?"✓  ":"")+title,21,INK);
        text(box,n+" / "+goal+" "+unit,17,INK);
        bar(box,n,goal);
    }
    private void editQuest(Quests q,String kind,String book){
        Daily t=q.today;
        boolean reading=kind.equals("book"),goals=kind.equals("goals");
        LinearLayout form=new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(20),0,dp(20),dp(8));

        String title=reading?"Чтение за сегодня":goals?"Дневные цели":"Шаги за сегодня";
        EditText label=input(form,"Название книги",book);
        if(!reading)label.setVisibility(View.GONE);
        if(reading&&!book.isEmpty())label.setEnabled(false);
        text(form,reading?"Сколько минут читал эту книгу сегодня?":goals?"Шагов за день":"Итог дня с учётом тренировки заменит расчёт.",15,GRAY);
        EditText n=input(form,reading?"Минут за день":"Шагов за день",reading?(book.isEmpty()?"":""+q.books.get(book)):goals?""+t.stepGoal:t.steps==0?"":""+t.steps);
        n.setInputType(2);
        if(goals)text(form,"Минут чтения в день",15,GRAY);
        EditText pages=input(form,"Минут",""+t.pageGoal);pages.setInputType(2);
        if(!goals)pages.setVisibility(View.GONE);
        if(reading&&!book.isEmpty())text(form,"Введи 0, чтобы убрать запись за сегодня.",14,GRAY);
        Dialog dialog=sheet(title,form);
        button(form,"Сохранить",v->{
            if(!current(q)){dialog.dismiss();return;}
            String name=label.getText().toString().trim();
            if(reading&&(name.isEmpty()||name.length()>100)){label.setError("Введи от 1 до 100 символов");return;}
            String raw=n.getText().toString();
            if(!raw.matches("[0-9]{1,6}")){n.setError("Укажи целое число до 999999");return;}
            int value=Integer.parseInt(raw);
            if(goals){
                String pg=pages.getText().toString();
                if(value==0){n.setError("Цель должна быть больше нуля");return;}
                if(!pg.matches("[0-9]{1,4}")||Integer.parseInt(pg)==0||Integer.parseInt(pg)>1440){pages.setError("От 1 до 1440");return;}
                t.pageGoal=Integer.parseInt(pg);t.stepGoal=value;
            }else if(reading){
                if(book.isEmpty()){
                    if(value==0){n.setError("Добавь хотя бы одну минуту");return;}
                    for(String old:q.books.keySet())if(name.equalsIgnoreCase(old)){
                        label.setError("Книга уже есть. Нажми на неё в карточке чтения.");return;
                    }
                }
                if(t.pages-q.books.getOrDefault(book,0)+value>1440){n.setError("Суммарно не больше 1440 минут в день");return;}
                q.book(name,value);
            }else {if(linked()){dialog.dismiss();show();return;}if(miPending){ticket++;miPending=false;}prefs.edit().putString(key("manualDate"),dateShown).apply();q.pedometer(value);}
            if(goals)q.save();
            dialog.dismiss();show();
        });
        link(form,"Отмена",v->dialog.dismiss());
        present(dialog);
    }
    private boolean profile,achievements;
    private void closeAchievements(){achievements=false;show();}
    private String appVersion(){
        try{
            return getPackageManager().getPackageInfo(getPackageName(),0).versionName;
        }catch(android.content.pm.PackageManager.NameNotFoundException e){
            return "";
        }
    }
    private void profileScreen(Quests q){
        if(achievements){achievementScreen(q);return;}

        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);add(root,top,0);
        TextView name=text(top,prefs.getString(key("name"),""),28,INK);
        name.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        View swatch=new View(this);GradientDrawable square=shape(ACCENT);square.setCornerRadius(dp(12));
        square.setStroke(dp(2),SURFACE);swatch.setBackground(square);swatch.setContentDescription("Выбрать тему");
        swatch.setOnClickListener(this::chooseTheme);top.addView(swatch,new LinearLayout.LayoutParams(dp(48),dp(48)));
        int workouts=prefs.getInt(key("earnedSessions"),0)+(block==null?0:finished());
        int xp=q.xp+workouts*30;
        int[] level=Daily.level(xp);
        LinearLayout stats=card();
        stats.setBackground(shape(INK));
        text(stats,"Уровень "+level[0],23,PAPER);
        if(level[2]>0){
            bar(stats,level[1],level[2]);
            ((ProgressBar)stats.getChildAt(stats.getChildCount()-1)).setProgressTintList(android.content.res.ColorStateList.valueOf(PAPER));
            text(stats,level[1]+" / "+level[2]+" XP",15,PAPER);
        }
        try{
            JSONObject seasonData=new JSONObject(prefs.getString(key("season"),"{}"));
            String title=seasonData.optString("title","");
            if(!title.isEmpty())text(stats,title,17,PAPER);
            JSONArray pins=seasonData.optJSONArray("pins");
            if(pins!=null){
                String[] groups={"Шаги","Чтение","Занятия","Квесты","Серия","Практика","Подходы","Путь","Вода","Цели","Замеры","Задания"};
                for(int i=0;i<Math.min(3,pins.length());i++){
                    int id=pins.optInt(i,-1);
                    if(id>=0&&id<120)text(stats,"★ "+groups[id/10]+" · ступень "+(id%10+1),14,PAPER);
                }
            }
        }catch(JSONException ignored){}
        button(root,"First Steps   ·   Сезон и хроники",v->season("home"));
        LinearLayout character=card();
        text(character,"Персонаж",21,INK);
        link(character,"Характеристики   ›",v->traits(q,workouts));
        button(root,"Достижения",v->{achievements=true;show();});
        LinearLayout runs=card();
        LinearLayout row=new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        add(runs,row,0);
        TextView heading=text(row,"Дни подряд",21,INK);
        heading.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        FrameLayout help=new FrameLayout(this);
        TextView icon=new TextView(this);
        icon.setText("?");icon.setTextColor(INK);icon.setTextSize(16);icon.setGravity(Gravity.CENTER);
        icon.setBackground(shape(TINT));
        help.addView(icon,new FrameLayout.LayoutParams(dp(26),dp(26),Gravity.CENTER));
        help.setContentDescription("Как считаются дни подряд");
        help.setOnClickListener(v->info("Дни подряд","Закрой чтение, шаги и тренировку по плану. Отдых и отмена по болезни не требуют тренировки. Для каждого закреплённого умения нужен час.\n\nДень заканчивается в 00:00 МСК."));
        row.addView(help,new LinearLayout.LayoutParams(dp(48),dp(48)));
        text(runs,"Сейчас  "+q.fullRun.current+"  ·  Рекорд  "+q.fullRun.best,17,INK);
        text(root,"LIFE RPG · "+appVersion(),13,GRAY).setGravity(Gravity.CENTER);
    }
    private void achievementScreen(Quests q){
        link(root,"‹  Профиль",v->closeAchievements());
        text(root,"Достижения",29,INK);
        link(root,"Коллекция сезона   ›",v->season("badges"));
        int workouts=prefs.getInt(key("earnedSessions"),0)+(block==null?0:finished());
        badge("Первая сотня",q.totalPages,"мин чтения",100,300,600,1500,3000,6000);
        badge("Дальний путь",q.totalSteps,"шагов",100000,250000,500000,1000000,2500000,5000000);
        badge("Первый финиш",workouts,"занятий",1,3,5);
        badge("В ритме",workouts,"занятий",10,20,40,80,120,200);
        badge("Без пропусков",q.fullRun.best,"дней подряд",Streak.MILESTONES);
        int completed=0;
        try{
            for(SkillRun r:skills().list.values())completed+=r.count();
            badge("Ученик",completed,"квестов в текущих навыках",1,5,10,25,50,100,200);
        }catch(Exception ex){text(root,"Не удалось загрузить прогресс навыков",15,GRAY);}
    }
    private void badge(String title,long value,String unit,int... goals){
        LinearLayout box=card();
        int reached=Streak.reached(value,goals);
        boolean complete=reached==goals.length;
        String label=(complete?"✓  ":"")+title+"   "+reached+" / "+goals.length;
        TextView heading=text(box,label+"  ▾",20,INK);
        LinearLayout dots=new LinearLayout(this);
        dots.setContentDescription("Открыто ступеней "+reached+" из "+goals.length);
        add(box,dots,12);
        for(int i=0;i<goals.length;i++){
            View dot=new View(this);
            GradientDrawable circle=shape(i<reached?INK:SURFACE);
            circle.setShape(GradientDrawable.OVAL);
            circle.setStroke(dp(2),i<=reached?INK:GRAY);
            dot.setBackground(circle);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(13),dp(13));
            lp.rightMargin=dp(8);dots.addView(dot,lp);
        }
        text(box,unit+" · "+value+(complete?"":" / "+goals[reached]),15,GRAY);
        LinearLayout details=new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        add(box,details,4);
        for(int i=0;i<goals.length;i++){
            String state=i<reached?"✓  Открыто":i==reached?"Осталось "+(goals[i]-value):"Впереди";
            text(details,(i+1)+".   "+goals[i]+"   ·   "+state,16,i<=reached?INK:GRAY);
        }
        details.setVisibility(View.GONE);
        box.setOnClickListener(v->{
            boolean expand=details.getVisibility()==View.GONE;
            details.setVisibility(expand?View.VISIBLE:View.GONE);
            heading.setText(label+(expand?"  ▴":"  ▾"));
        });
    }
    private void todayScreen(Quests q){
        Daily t=q.today;
        LinearLayout read=card();
        meter(read,"Чтение",t.pages,t.pageGoal,"мин.");
        for(String b:q.books.keySet())link(read,b+"  ·  "+q.books.get(b)+" мин.   ✎",v->editQuest(q,"book",b));
        button(read,q.books.isEmpty()?"Записать минуты":"Добавить другую книгу",v->editQuest(q,"book",""));
        LinearLayout steps=card();
        boolean connected=linked();stepState=connected;
        LinearLayout title=new LinearLayout(this);add(steps,title,4);title.setGravity(Gravity.CENTER_VERTICAL);
        TextView name=text(title,(t.steps>=t.stepGoal?"✓  ":"")+"Шаги",21,INK);
        name.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
        View dot=new View(this);dot.setBackground(shape(connected?0xff26aa58:0xffdb4444));
        LinearLayout.LayoutParams dotLp=new LinearLayout.LayoutParams(dp(11),dp(11));dotLp.leftMargin=dp(9);title.addView(dot,dotLp);
        TextView access=text(title,(miSelected()?"Xiaomi HealthKit":connected?"Health Connect":"Источники")+"  ›",14,ACCENT);
        access.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);access.setMinHeight(dp(48));
        access.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        title.setContentDescription("Шаги, выбрать источник");
        title.setOnClickListener(v->health());
        text(steps,t.steps+" / "+t.stepGoal+" шагов",17,INK);bar(steps,t.steps,t.stepGoal);
        if(!connected&&q.estimate>0&&!q.manual)text(steps,"Тренировка · ≈ "+q.estimate+" шагов",14,GRAY);
        button(steps,connected?(miSelected()?"Шаги из Xiaomi HealthKit":"Шаги из Health Connect"):"Ввести итог с шагомера",v->{if(!linked())editQuest(q,"steps","");});
        Button manual=(Button)steps.getChildAt(steps.getChildCount()-1);
        if(connected){manual.setEnabled(false);manual.setTextColor(0xff414449);manual.setBackground(shape(0xffd5d7da));}
        skillToday();
        TextView plus=text(root,"＋",29,ACCENT);
        plus.setContentDescription("Добавить умение");plus.setGravity(Gravity.CENTER);plus.setMinHeight(dp(78));
        GradientDrawable border=shape(SURFACE);border.setStroke(dp(1),GRAY,dp(6),dp(5));plus.setBackground(border);
        plus.setOnClickListener(v->chooseSkill());
        link(root,"Изменить дневные цели",v->editQuest(q,"goals",""));
    }
    private void show(){
        endDrag(false);
        ticks.removeCallbacksAndMessages(null);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        String now=day();
        if(!dateShown.equals(now)){
            snapshot="Обновление…";if(!dateShown.isEmpty())syncHealth(false);
            sport=false;draftMinutes="";minuteField=null;
            if(popup!=null)popup.dismiss();
        }
        dateShown=now;
        watchDay();
        loadBlock();
        ScrollView scroll=new ScrollView(this);
        scroll.setBackgroundColor(PAPER);
        root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20),dp(18),dp(20),dp(36));
        root.setFocusableInTouchMode(true);
        scroll.addView(root);
        LinearLayout frame=new LinearLayout(this);frame.setOrientation(LinearLayout.VERTICAL);
        frame.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(frame);
        root.requestFocus();

        if(sport && block!=null && index>=0 && index<56 && done(index)<block.days[index].steps.size()){
            session();return;
        }
        sport=false;
        String name=prefs.getString(key("name"),"");
        if(name.isEmpty()){
            text(root,"Начало пути",30,INK);
            LinearLayout box=card();
            text(box,"Как тебя называть?",21,INK);
            EditText who=input(box,"Имя игрока","");
            button(box,"Открыть задания на сегодня",v->{
                String user=who.getText().toString().trim();
                if(user.isEmpty()||user.length()>32){who.setError("Введи имя до 32 символов");return;}
                prefs.edit().putString(key("name"),user).apply();show();
            });
            text(root,"Один профиль на этом устройстве. Данные сохраняются локально.",14,GRAY);
            return;
        }
        String since=prefs.getString(key("volumeFrom"),null);
        if(since==null){
            since=dateShown;
            prefs.edit().putString(key("volumeFrom"),since).apply();
        }
        Quests q=new Quests(journal.getWritableDatabase(),player,dateShown,since);
        Block.Session session=block!=null&&index>=0&&index<56?block.days[index]:null;
        boolean required=session!=null&&!session.steps.isEmpty()&&!sick(index);
        boolean ready=!required||session.complete(done(index));
        int calculated=required?session.estimate(done(index)):0;
        boolean practiced=false;
        try{
            practiced=true;
            for(SkillRun r:dailySkills())if(!r.dailyMet(dateShown))practiced=false;
        }catch(Exception e){toast("Не удалось проверить курс");}
        q.sync(linked()?0:StepSource.estimate(calculated,dateShown,prefs.getString(key("healthDate"),""),prefs.getString(key("manualDate"),"")),ready,practiced);
        try{
            int all=0,chess=0,books=0;
            for(SkillRun r:skills().list.values()){
                int n=r.count();all+=n;
                if(r.p.id.equals("life.skills.chess"))chess=n;
                if(r.p.id.equals("life.crafts.bookcraft"))books=n;
            }
            int sessions=prefs.getInt(key("earnedSessions"),0)+(block==null?0:finished());
            boolean read=q.today.pages>=q.today.pageGoal,walk=q.today.steps>=q.today.stepGoal&&q.today.baseline<q.today.stepGoal;
            int[] scores=Growth.scores(sessions,strengthCount(),q.readDays+(read?1:0),q.walkDays+(walk?1:0),q.bothDays+(read&&walk?1:0),all,chess,books);
            JSONObject snap=new JSONObject().put("steps",q.today.steps).put("read",q.today.pages).put("xp",q.xp+sessions*30)
                .put("gold",q.gold+sessions*50).put("train",sessions).put("quests",all).put("streak",q.fullRun.best)
                .put("total",q.totalSteps).put("minutes",q.totalPages).put("stats",new JSONArray(scores))
                .put("names",new JSONArray(Growth.names)).put("full",q.fullRun.current>0&&q.today.complete(ready,practiced));
            String k=key("seasonDay:"+dateShown);
            if(!snap.toString().equals(prefs.getString(k,""))){
                prefs.edit().putString(k,snap.toString()).apply();
                SeasonWidget.refresh(this);
            }
        }catch(Exception e){android.util.Log.w("LIFE","Season snapshot unavailable");}
        nav(frame);
        if(inSkills)skillsScreen();else if(profile)profileScreen(q);else if(tab==1)trainingCard();else if(tab==2)food();else todayScreen(q);
    }

    private SkillStore library;
    private enum Section { HOME, QUESTS, MATERIALS }
    private Section section=Section.HOME;
    private EditText minuteField;
    private String draftMinutes="";
    private void browse(Section target){
        draftMinutes=minuteField==null?"":minuteField.getText().toString();
        minuteField=null;
        section=target;
        show();
    }
    private boolean inSkills;
    private String selected;
    private SkillStore skills()throws Exception{
        if(library==null)library=new SkillStore(journal.getWritableDatabase(),player);
        return library;
    }
    private void skillBack(){
        if(section!=Section.HOME){section=Section.HOME;show();return;}
        draftMinutes="";minuteField=null;
        if(selected==null){go(0);return;}
        selected=null;show();
    }
    private void openSkill(String id){draftMinutes="";minuteField=null;section=Section.HOME;selected=id;profile=false;tab=4;inSkills=true;show();}
    private void pickSkill(boolean alternate){
        Intent i=new Intent(alternate?Intent.ACTION_GET_CONTENT:Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        try{startActivityForResult(alternate?Intent.createChooser(i,"Выбери проводник"):i,45);}
        catch(android.content.ActivityNotFoundException e){
            if(!alternate)pickSkill(true);else toast("Не найден проводник");
        }
    }
    private void readSkill(android.net.Uri uri){readSkill(uri,"bookcraft.lrskill");}
    private void readSkill(android.net.Uri uri,String asset){
        new Thread(()->{
            try(java.io.InputStream stream=uri==null?getAssets().open(asset):getContentResolver().openInputStream(uri)){
                byte[] data=SkillPack.read(stream,524288);
                SkillPack p=new SkillPack(data);
                runOnUiThread(()->{
                    if(isDestroyed()||isFinishing()||!inSkills)return;
                    try{preview(p,data);}catch(Exception e){toast("Не удалось открыть каталог");}
                });
            }catch(Exception e){
                String msg=e instanceof IllegalArgumentException?e.getMessage():"Не удалось прочитать пакет .lrskill";
                runOnUiThread(()->{if(!isDestroyed())toast(msg);});
            }
        }).start();
    }
    private void preview(SkillPack p,byte[] data)throws Exception{
        SkillRun old=skills().list.get(p.id);
        String diff="";
        if(old!=null){
            int c=p.compare(old.p.version);
            if(c<=0){toast(c==0?"Уже добавлено. Прогресс сохранён":"Установлена более новая версия");openSkill(p.id);return;}
            int same=0,changed=0;
            for(String k:p.quests.keySet())if(old.p.quests.containsKey(k)){
                same++;if(!p.quests.get(k).toString().equals(old.p.quests.get(k).toString()))changed++;
            }
            diff="Обновление с "+old.p.version+"\nНовых занятий "+(p.quests.size()-same)+", изменено "+changed+", убрано "+(old.p.quests.size()-same)+".\nПрогресс сохранится по ID.\n\n";
        }
        panel(p.title+" · "+p.version,diff+p.description+"\n\nКвесты · "+p.quests.size()+" · "+p.goal+" мин в день\n"+p.author,
            old==null?"Добавить":"Обновить",()->{
                try{
                    skills().install(p,data);
                    openSkill(p.id);
                    Toast.makeText(this,old==null?"Навык добавлен":"Навык обновлён",Toast.LENGTH_LONG).show();
                }catch(Exception e){toast("Изменения не сохранены");}
            });
    }
    private List<String> pins(){
        String ids=prefs.getString(key("pins"),"");
        return ids.isEmpty()?new ArrayList<>():new ArrayList<>(Arrays.asList(ids.split(",")));
    }
    private void savePins(List<String> ids){prefs.edit().putString(key("pins"),TextUtils.join(",",ids)).apply();}
    private boolean pinned(SkillRun r){return pins().contains(r.p.id);}
    private List<SkillRun> dailySkills()throws Exception{
        List<SkillRun> list=new ArrayList<>();
        for(String id:pins()){
            SkillRun r=skills().list.get(id);
            if(r!=null&&r.s.optBoolean("active")&&r.next()!=null)list.add(r);
        }
        return list;
    }
    private void unpin(String id){List<String> ids=pins();ids.remove(id);savePins(ids);}
    private void pin(SkillRun r){
        if(minuteField!=null)draftMinutes=minuteField.getText().toString();
        List<String> ids=pins();if(!ids.remove(r.p.id))ids.add(r.p.id);
        savePins(ids);show();
    }
    private int goal(SkillRun r){return pinned(r)?60:r.p.goal;}
    private String minutes(SkillRun r){
        int n=r.s.optInt("day:"+dateShown);
        return (n>=goal(r)?"✓  ":"")+n+" / "+goal(r)+" мин сегодня";
    }
    private void skillToday(){
        try{
            List<LinearLayout> cards=new ArrayList<>();
            for(SkillRun r:dailySkills()){
            LinearLayout b=card();
            LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);add(b,row,8);
            TextView label=text(row,r.p.title,21,INK);label.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
            TextView badge=text(row,"Умение",13,ON);badge.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
            badge.setBackground(shape(ACCENT));badge.setPadding(dp(10),dp(5),dp(10),dp(5));
            text(b,minutes(r),17,INK);
            bar(b,r.s.optInt("day:"+dateShown),60);
            button(b,r.next().optString("title")+"   ›",v->openSkill(r.p.id));
            cards.add(b);b.setTag(r.p.id);
            View.OnLongClickListener hold=v->dragSkill(b,cards);
            b.setOnLongClickListener(hold);b.getChildAt(b.getChildCount()-1).setOnLongClickListener(hold);
            }
        }catch(Exception e){text(root,"Не удалось загрузить навыки",15,GRAY);}
    }
    private interface Change {void apply(SkillRun run)throws Exception;}
    private void change(SkillRun r,Change action){
        if(!dateShown.equals(day())){show();toast("Наступил новый день. Проверь запись");return;}
        try{
            SkillPack.check(library.list.get(selected)==r,"Занятие уже изменилось");
            SkillRun copy=new SkillRun(r.p,r.s.toString());
            action.apply(copy);
            library.save(copy);
            if(pinned(copy)&&(!copy.s.optBoolean("active")||copy.next()==null))unpin(copy.p.id);
            draftMinutes="";minuteField=null;show();
        }catch(IllegalArgumentException e){toast(e.getMessage());}
        catch(Exception e){toast("Не удалось сохранить изменения");}
    }
    private void plannedSkills(){
        text(root,"В разработке",24,INK);
        text(root,"Примерное время на освоение основ",15,GRAY);
        for(PracticeTier tier:PracticeTier.values()){
            TextView heading=text(root,tier.label+"  ·  "+tier.range(),18,INK);
            heading.setPadding(0,dp(14),0,0);
            for(PlannedSkill skill:PlannedSkill.ALL){
                if(skill.tier()!=tier)continue;
                LinearLayout tile=card();
                tile.setBackground(shape(tier.fill));
                text(tile,skill.title,20,0xffffffff);
                text(tile,"≈ "+skill.hours+" ч",15,0xffffffff);
            }
        }
    }
    private void skillsScreen(){
        link(root,section!=Section.HOME?"‹  К навыку":selected==null?"‹  Назад":"‹  Все навыки",v->skillBack());
        try{
            if(selected==null){
                text(root,"Навыки",30,INK);
                link(root,"Мои ветки и таймер   ›",v->season("skills"));
                if(!skills().list.containsKey("life.crafts.bookcraft")){
                    LinearLayout built=card();
                    text(built,"Книжное ремесло",21,INK);
                    text(built,"30 занятий  ·  60 мин в день",15,GRAY);
                    button(built,"Добавить без файла",v->readSkill(null));
                }
                if(!skills().list.containsKey("life.skills.chess")){
                    LinearLayout built=card();
                    text(built,"Шахматы",21,INK);
                    text(built,"200 квестов  ·  10 глав  ·  доска без интернета",15,GRAY);
                    button(built,"Добавить без файла",v->readSkill(null,"chess.lrskill"));
                }
                button(root,"Добавить навык из файла",v->pickSkill(false));
                for(SkillRun r:skills().list.values()){
                    LinearLayout b=card();
                    if(r.next()==null){b.setBackground(shape(0xffdcecdf));mastered(b,r.p.title);}else text(b,r.p.title,22,INK);
                    bar(b,r.count(),r.p.quests.size());
                    if(r.next()!=null)link(b,"Квесты  "+r.count()+" / "+r.p.quests.size()+"   ›",v->openSkill(r.p.id));
                    b.setOnClickListener(v->openSkill(r.p.id));
                }
                plannedSkills();
                return;
            }
            SkillRun r=skills().list.get(selected);SkillPack p=r.p;
            if(section==Section.QUESTS){course(r);return;}
            if(section==Section.MATERIALS){tree(r);return;}
            text(root,p.title,27,INK);
            text(root,p.description,16,GRAY);
            boolean active=r.s.optBoolean("active");
            JSONObject q=r.next();
            if(q==null)mastered(root,"Умение освоено");
            else if(!active){
                button(root,(r.s.has("active")||r.count()>0?"Продолжить":"Начать")+"  ·  "+p.goal+" мин в день",v->startCourse(r));
            }else{
                link(root,pinned(r)?"✓  В ежедневных · Убрать":"+ В ежедневные · 60 мин",v->pin(r));
                LinearLayout b=card();
                text(b,minutes(r),16,GRAY);bar(b,r.s.optInt("day:"+dateShown),goal(r));
                String id=q.getString("id");
                text(b,"Квест "+q.getInt("day")+"  ·  "+q.getString("title"),21,INK);
                bookArt(b,p,q);
                text(b,q.getString("action"),17,INK);
                if(q.has("chess"))button(b,"Открыть доску",v->board(p,q));
                text(b,q.getString("doneWhen"),16,INK);

                EditText min=input(b,pinned(r)?"Минуты практики":"Минуты (по желанию)",draftMinutes);
                minuteField=min;
                min.setInputType(InputType.TYPE_CLASS_NUMBER);
                button(b,"Завершить квест",v->recordQuest(r,id,min,true));
                link(b,"Записать минуты без завершения",v->recordQuest(r,id,min,false));
            }
            link(root,"Все квесты  ·  "+r.count()+" / "+p.quests.size(),v->browse(Section.QUESTS));
            link(root,"Материалы",v->browse(Section.MATERIALS));
            if(active&&q!=null)link(root,"Приостановить навык",v->change(r,x->x.s.put("active",false)));
        }catch(Exception e){text(root,"Не удалось открыть навык",16,GRAY);}
    }
    private void recordQuest(SkillRun r,String id,EditText min,boolean done){
        String a=min.getText().toString().trim();
        if(!a.isEmpty()&&!a.matches("[0-9]{1,4}")){min.setError("Укажи минуты");return;}
        change(r,x->x.log(dateShown,id,a.isEmpty()?0:Integer.parseInt(a),done));
    }
    private Dialog sheet(String title,LinearLayout content){
        Dialog d=new Dialog(this);
        popup=d;d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        ScrollView scroll=new ScrollView(this);
        scroll.setBackground(shape(SURFACE));
        LinearLayout box=new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18),dp(10),dp(18),dp(18));
        scroll.addView(box);
        text(box,title,22,INK);
        content.setOrientation(LinearLayout.VERTICAL);content.setPadding(0,0,0,0);
        add(box,content,6);
        d.setContentView(scroll);
        d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        return d;
    }
    private void present(Dialog d){
        d.show();
        d.getWindow().setLayout(Math.min(dp(440),getResources().getDisplayMetrics().widthPixels-dp(32)),-2);
    }
    private void info(String title,String message){panel(title,message,"Закрыть",null);}
    private void panel(String title,String message,String action,Runnable accept){
        LinearLayout box=new LinearLayout(this);
        Dialog d=sheet(title,box);
        text(box,message,16,GRAY);
        button(box,action,v->{d.dismiss();if(accept!=null)accept.run();});
        if(accept!=null)link(box,"Отмена",v->d.dismiss());
        present(d);
    }
    private void expandable(String title,String body,boolean current){expandable(title,body,current,null,null);}
    private void expandable(String title,String body,boolean current,SkillPack pack,JSONObject q){
        LinearLayout box=card();
        if(current)box.setBackground(shape(TINT));
        TextView label=text(box,title+"   ＋",17,INK);
        ImageView art=pack==null?null:bookArt(box,pack,q);
        if(art!=null)art.setVisibility(View.GONE);
        TextView detail=text(box,body,16,GRAY);
        detail.setVisibility(View.GONE);
        box.setOnClickListener(v->{
            boolean expand=detail.getVisibility()!=View.VISIBLE;
            if(art!=null)art.setVisibility(expand?View.VISIBLE:View.GONE);
            detail.setVisibility(expand?View.VISIBLE:View.GONE);
            label.setText(title+(expand?"   −":"   ＋"));
            if(expand)detail.post(()->detail.requestRectangleOnScreen(
                new android.graphics.Rect(0,0,detail.getWidth(),Math.min(detail.getHeight(),dp(110)))));
        });
    }
    private void tree(SkillRun r){
        text(root,"Материалы",28,INK);
        JSONArray items=r.p.skill.optJSONArray("materials");
        if(items!=null&&items.length()>0){
            LinearLayout supplies=card();
            text(supplies,"Что понадобится",20,INK);
            for(int i=0;i<items.length();i++)text(supplies,"•  "+items.optString(i),16,INK);
        }
        text(root,"Направления",21,INK);
        for(JSONObject n:r.p.nodes.values()){
            StringBuilder details=new StringBuilder();
            JSONArray a=n.optJSONArray("requires");
            for(int i=0;i<a.length();i++)details.append("Сначала — ").append(r.p.nodes.get(a.optString(i)).optString("title")).append("\n");
            expandable(n.optString("title"),details.append(n.optString("lesson")).toString(),false);
        }
    }
    private void board(SkillPack pack,JSONObject q){
        try(java.io.InputStream in=getAssets().open("board.html")){
            JSONObject data=new JSONObject().put("app",true)
                .put("quests",new JSONArray().put(q))
                .put("nodes",new JSONArray().put(pack.nodes.get(q.getString("node"))));
            String html=new String(SkillPack.read(in,262144),"UTF-8").replace("__DATA__",
                android.util.Base64.encodeToString(data.toString().getBytes("UTF-8"),android.util.Base64.NO_WRAP));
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
    private void course(SkillRun r){
        text(root,"Квесты",28,INK);
        text(root,r.p.title+"  ·  "+r.count()+" / "+r.p.quests.size(),16,GRAY);
        bar(root,r.count(),r.p.quests.size());
        JSONObject next=r.next();
        if("life.skills.chess".equals(r.p.id)){
            for(JSONObject chapter:r.p.nodes.values()){
                String node=chapter.optString("id");
                link(root,chapter.optString("title")+"  ›",v->{
                    LinearLayout list=new LinearLayout(this);
                    Dialog d=sheet(chapter.optString("title"),list);
                    text(list,chapter.optString("lesson"),16,INK);
                    for(JSONObject item:r.p.quests.values())if(node.equals(item.optString("node"))){
                        String mark=r.s.optBoolean("done:"+item.optString("id"))?"✓ ":item==next?"▶ ":"";
                        button(list,mark+item.optInt("day")+". "+item.optString("title"),a->board(r.p,item));
                    }
                    present(d);
                });
            }
            return;
        }
        for(JSONObject q:r.p.quests.values()){
            String id=q.optString("id");
            String prefix=r.s.optBoolean("done:"+id)?"✓  ":q==next?"▶  ":"";
            int minutes=r.s.optInt("time:"+id);
            expandable(prefix+q.optInt("day")+". "+q.optString("title"),
                q.optString("action")+"\n\n"+q.optString("doneWhen")+(minutes>0?"\n\n"+minutes+" мин":""),q==next,r.p,q);
        }
    }
    private void go(int target){
        tab=target;profile=tab==3;inSkills=tab==4;selected=null;achievements=false;
        section=Section.HOME;draftMinutes="";minuteField=null;show();
    }
    private void glyph(TextView t,int id,int color,boolean above){
        int res=getResources().getIdentifier("glyph"+id,"drawable",getPackageName());
        android.graphics.drawable.Drawable icon=getDrawable(res).mutate();
        icon.setTint(color);t.setCompoundDrawablePadding(dp(above?3:12));
        t.setCompoundDrawablesWithIntrinsicBounds(above?null:icon,above?icon:null,null,null);
    }
    private void nav(LinearLayout frame){
        String[] names={"Задания","Спорт","Питание","Профиль","Навыки"};
        LinearLayout row=new LinearLayout(this);row.setBackgroundColor(SURFACE);
        row.setPadding(dp(4),dp(6),dp(4),dp(6));
        for(int i:new int[]{0,1,4,2,3}){
            boolean on=i==(inSkills?4:tab);
            TextView t=new TextView(this);t.setText(names[i]);t.setTextSize(12);t.setGravity(Gravity.CENTER);
            t.setSelected(on);t.setTextColor(on?ACCENT:GRAY);
            if(on)t.setBackground(shape(TINT));
            glyph(t,i==3?4:i==4?11:i,on?ACCENT:GRAY,true);
            t.setMinHeight(dp(58));t.setOnClickListener(v->go(i));
            row.addView(t,new LinearLayout.LayoutParams(0,-2,1));
        }
        frame.addView(row,new LinearLayout.LayoutParams(-1,-2));
    }
    private void chooseTheme(View anchor){
        int[] point=new int[2];anchor.getLocationOnScreen(point);
        Dialog dialog=new Dialog(this);
        popup=dialog;dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window window=dialog.getWindow();window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);window.setDimAmount(.32f);
        FrameLayout screen=new FrameLayout(this);screen.setOnClickListener(v->dialog.dismiss());
        ScrollView menu=new ScrollView(this);menu.setBackground(shape(SURFACE));menu.setElevation(dp(6));
        LinearLayout items=new LinearLayout(this);items.setOrientation(LinearLayout.VERTICAL);
        items.setPadding(dp(12),dp(4),dp(12),dp(14));menu.addView(items);
        for(int i=0;i<themes.length;i++){
            int index=i;String[] c=palettes[i].split(" ");
            TextView item=text(items,themes[i]+(i==prefs.getInt(key("palette"),0)?"   ✓":""),17,color(c[4]));
            GradientDrawable bg=shape(color(c[2]));bg.setStroke(dp(1),color(c[4]));item.setBackground(bg);
            item.setPadding(dp(16),dp(14),dp(16),dp(14));
            item.setOnClickListener(v->{prefs.edit().putInt(key("palette"),index).apply();dialog.dismiss();theme();show();});
        }
        menu.setAlpha(0f);screen.addView(menu);dialog.setContentView(screen);
        dialog.show();window.setLayout(-1,-1);
        screen.post(()->{
            if(!dialog.isShowing())return;
            int[] origin=new int[2];screen.getLocationOnScreen(origin);
            int right=point[0]+anchor.getWidth()-origin[0],top=point[1]+anchor.getHeight()-origin[1]+dp(8);
            int w=Math.min(dp(280),screen.getWidth()-dp(28));
            FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(w,Math.min(menu.getMeasuredHeight(),Math.max(dp(60),screen.getHeight()-top-dp(14))));
            lp.leftMargin=Math.max(dp(10),right-w);lp.topMargin=top;
            menu.setLayoutParams(lp);menu.setPivotX(w);menu.setPivotY(0);
            menu.setScaleX(.13f);menu.setScaleY(.13f);menu.setTranslationY(-dp(32));menu.setTranslationX(dp(8));
            menu.animate().translationX(0).translationY(0).scaleX(1).scaleY(1).alpha(1)
                .setDuration(245).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        });
    }
    private float downX,downY,dragX,dragY;
    private LinearLayout moving;
    private List<LinearLayout> group;
    private TextView removeZone;
    private ScrollView host;
    private int startScroll;
    private boolean dragged;
    private final Runnable edgeScroll=new Runnable(){
        public void run(){
            if(moving==null)return;
            int[] pos=new int[2];host.getLocationOnScreen(pos);
            float y=dragY-pos[1];
            int delta=y<dp(64)?-dp(6):y>host.getHeight()-dp(64)?dp(6):0;
            if(delta!=0){host.scrollBy(0,delta);positionCard();}
            host.postOnAnimation(this);
        }
    };
    private boolean dragSkill(LinearLayout b,List<LinearLayout> cards){
        if(moving!=null||!b.isAttachedToWindow())return false;
        group=cards;moving=b;dragged=false;dragX=downX;dragY=downY;
        host=(ScrollView)root.getParent();startScroll=host.getScrollY();
        b.getParent().requestDisallowInterceptTouchEvent(true);
        b.setTranslationZ(dp(9));b.setAlpha(.85f);
        android.view.animation.RotateAnimation tilt=new android.view.animation.RotateAnimation(-1.25f,1.25f,
            android.view.animation.Animation.RELATIVE_TO_SELF,.5f,android.view.animation.Animation.RELATIVE_TO_SELF,.5f);
        tilt.setDuration(115);tilt.setRepeatMode(2);tilt.setRepeatCount(-1);b.startAnimation(tilt);
        removeZone=new TextView(this);removeZone.setText("×\nУбрать");removeZone.setTextSize(15);
        removeZone.setTextColor(0xffffffff);removeZone.setGravity(Gravity.CENTER);
        removeZone.setBackground(shape(0xffb22634));removeZone.setElevation(dp(16));removeZone.setAlpha(.85f);
        FrameLayout overlay=findViewById(android.R.id.content);
        overlay.addView(removeZone,new FrameLayout.LayoutParams(dp(84),-1,Gravity.RIGHT));
        host.postOnAnimation(edgeScroll);return true;
    }
    private boolean deleting(){
        int[] pos=new int[2];removeZone.getLocationOnScreen(pos);
        return dragX>=pos[0]&&dragX-downX>dp(22);
    }
    private int landing(){
        int target=0;
        float center=moving.getTop()+moving.getHeight()/2f+moving.getTranslationY();
        for(View item:group)if(item!=moving&&center>item.getTop()+item.getHeight()/2f)target++;
        return target;
    }
    private void positionCard(){
        moving.setTranslationX(dragX-downX);
        moving.setTranslationY(dragY-downY+host.getScrollY()-startScroll);
        removeZone.setAlpha(deleting()?1:.78f);
        removeZone.setText(deleting()?"Отпусти":"×\nУбрать");
        int from=group.indexOf(moving),to=landing();
        for(int i=0;i<group.size();i++)if(i!=from){
            int dir=i>from&&i<=to?-1:i<from&&i>=to?1:0;
            group.get(i).setTranslationY(dir*(moving.getHeight()+dp(14)));
        }
    }
    private void endDrag(boolean commit){
        if(moving==null)return;
        String id=(String)moving.getTag();boolean remove=deleting();int to=landing();
        boolean valid=commit&&moving.isAttachedToWindow()&&day().equals(dateShown);
        host.removeCallbacks(edgeScroll);moving.clearAnimation();moving.setTranslationZ(0);moving.setAlpha(1);
        moving.setTranslationX(0);for(View item:group)item.setTranslationY(0);
        ((ViewGroup)removeZone.getParent()).removeView(removeZone);
        int scroll=host.getScrollY();
        moving=null;removeZone=null;host=null;group=null;
        if(!valid)return;
        if(!dragged){
            panel("Убрать из ежедневных?","Прогресс сохранится. Для сортировки удерживай карточку и двигай её вверх или вниз.","Убрать",()->{unpin(id);show();});
            return;
        }
        List<String> order=pins();order.remove(id);
        if(!remove)order.add(Math.min(to,order.size()),id);
        savePins(order);show();
        ScrollView next=(ScrollView)root.getParent();next.post(()->next.scrollTo(0,scroll));
        if(remove)toast("Убрано из ежедневных. Прогресс сохранён");
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        int action=e.getActionMasked();
        if(moving==null){
            if(action==MotionEvent.ACTION_DOWN){downX=e.getRawX();downY=e.getRawY();}
            return super.dispatchTouchEvent(e);
        }
        if(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP){
            dragX=e.getRawX();dragY=e.getRawY();
            dragged|=Math.hypot(dragX-downX,dragY-downY)>dp(10);positionCard();
        }
        if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
            MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(cancel);cancel.recycle();endDrag(action==MotionEvent.ACTION_UP);
        }
        return true;
    }
    private void mastered(LinearLayout b,String title){
        TextView t=text(b,"✓  "+title,18,0xff496551);t.setBackground(shape(0xffdcecdf));
        t.setPadding(dp(10),dp(10),dp(10),dp(10));
    }
    private void startCourse(SkillRun r){
        try{
            change(r,x->x.s.put("active",true));
            SkillRun fresh=library.list.get(r.p.id);
            if(fresh.s.optBoolean("active")&&!pinned(fresh))pin(fresh);
        }catch(Exception e){toast("Не удалось открыть курс");}
    }
    private void chooseSkill(){
        try{
            LinearLayout b=new LinearLayout(this);Dialog d=sheet("Выбери умение",b);
            Map<String,SkillRun> items=new LinkedHashMap<>(skills().list);
            items.putIfAbsent("life.crafts.bookcraft",null);
            items.putIfAbsent("life.skills.chess",null);
            LinearLayout row=null;int i=0;
            for(String key:items.keySet()){
                SkillRun r=items.get(key);
                boolean chess=key.equals("life.skills.chess");
                if(i++%2==0){row=new LinearLayout(this);row.setWeightSum(2);add(b,row,8);}
                boolean done=r!=null&&r.next()==null;
                TextView tile=new TextView(this);tile.setText((done?"✓  ":"")+(r==null?(chess?"Шахматы":"Книжное ремесло"):r.p.title));
                tile.setGravity(Gravity.CENTER);tile.setTextSize(16);tile.setPadding(dp(8),dp(12),dp(8),dp(12));
                tile.setMinHeight(dp(68));tile.setTextColor(done?0xff496551:INK);tile.setBackground(shape(done?0xffdcecdf:TINT));
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);lp.setMargins(dp(3),0,dp(3),0);row.addView(tile,lp);
                tile.setOnClickListener(v->{
                    d.dismiss();
                    if(r==null){go(4);readSkill(null,chess?"chess.lrskill":"bookcraft.lrskill");return;}
                    panel(r.p.title,r.p.description+"\n\nКвесты  "+r.count()+" / "+r.p.quests.size(),
                        done?"Посмотреть":pinned(r)?"Открыть":"В ежедневные",()->{
                            openSkill(r.p.id);if(!done&&!pinned(r))startCourse(r);
                        });
                });
            }
            link(b,"Импортировать из файла",v->{d.dismiss();go(4);pickSkill(false);});
            present(d);
        }catch(Exception e){toast("Не удалось открыть навыки");}
    }
    private JSONArray asset(String file)throws Exception{
        try(java.io.InputStream stream=getAssets().open(file+".json")){
            return new JSONArray(new String(SkillPack.read(stream,524288),"UTF-8"));
        }
    }
    private JSONArray entries(String field){
        try{return new JSONArray(prefs.getString(key(field),"[]"));}catch(Exception e){return new JSONArray();}
    }
    private void saveEntries(String field,JSONArray a){prefs.edit().putString(key(field),a.toString()).apply();}
    private int strengthCount(){
        int n=prefs.getInt(key("earnedStrength"),0);
        if(block!=null)for(int i=0;i<block.days.length;i++){
            Block.Session session=block.days[i];
            if(session.complete(done(i)))for(Block.Step step:session.steps)if(step.reps>0){n++;break;}
        }
        return n;
    }
    private void season(String page){
        ticket++;reportHealth=false;miPending=false;
        startActivityForResult(new Intent(this,Season.class).putExtra("page",page).putExtra("player",player),88);
    }
    private void traits(Quests q,int workouts){
        try{
            int all=0,chess=0,books=0;
            for(SkillRun r:skills().list.values()){
                int n=r.count();all+=n;
                if(r.p.id.equals("life.skills.chess"))chess=n;
                if(r.p.id.equals("life.crafts.bookcraft"))books=n;
            }
            Daily t=q.today;
            boolean read=t.pages>=t.pageGoal,walk=t.steps>=t.stepGoal&&t.baseline<t.stepGoal;
            int[] values=Growth.scores(workouts,strengthCount(),q.readDays+(read?1:0),q.walkDays+(walk?1:0),
                q.bothDays+(read&&walk?1:0),all,chess,books);
            LinearLayout b=new LinearLayout(this);Dialog d=sheet("Характеристики",b);
            LinearLayout row=null;
            for(int i=0;i<values.length;i++){
                if(i%2==0){row=new LinearLayout(this);add(b,row,8);}
                LinearLayout cell=new LinearLayout(this);cell.setOrientation(LinearLayout.VERTICAL);
                cell.setPadding(dp(7),dp(3),dp(7),dp(8));cell.setBackground(shape(PAPER));
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(2),0,dp(2),0);row.addView(cell,lp);
                LinearLayout line=new LinearLayout(this);line.setGravity(Gravity.CENTER_VERTICAL);add(cell,line,0);
                TextView symbol=new TextView(this);glyph(symbol,Growth.icons[i],ACCENT,false);
                line.addView(symbol,new LinearLayout.LayoutParams(0,-2,1));
                TextView help=new TextView(this);help.setText("?");help.setTextColor(ACCENT);help.setGravity(Gravity.CENTER);help.setTextSize(17);
                line.addView(help,new LinearLayout.LayoutParams(dp(40),dp(38)));
                String name=Growth.names[i],hint=values[i]+" / 100\n\n"+Growth.hints[i]+"\n\nИгровая шкала практики. Повторный просмотр и запись минут без завершения квеста очков не дают.";
                cell.setContentDescription(name+" "+values[i]+" из 100. Как повысить");
                cell.setOnClickListener(v->info(name,hint));
                TextView label=new TextView(this);label.setText(name);label.setTextColor(INK);label.setTextSize(14);
                label.setAutoSizeTextTypeUniformWithConfiguration(11,14,1,android.util.TypedValue.COMPLEX_UNIT_SP);
                label.setMaxLines(2);cell.addView(label,new LinearLayout.LayoutParams(-1,dp(36)));
                bar(cell,values[i],100);
            }
            present(d);
        }catch(Exception e){toast("Не удалось рассчитать характеристики");}
    }
    private ImageView artwork(String key,String alt){
        ImageView image=new ImageView(this);
        try(java.io.InputStream stream=getAssets().open(key+".webp")){
            image.setImageBitmap(android.graphics.BitmapFactory.decodeStream(stream));
        }catch(java.io.IOException e){image.setVisibility(View.GONE);}
        image.setContentDescription(alt);image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setBackground(shape(TINT));image.setClipToOutline(true);
        return image;
    }
    private ImageView bookArt(LinearLayout box,SkillPack pack,JSONObject q){
        if(!"life.crafts.bookcraft".equals(pack.id)||!("1.0.0".equals(pack.version)||"1.0.1".equals(pack.version)))return null;
        int[] images={0,0,1,2,3,2,4,5,6,6,-1,2,3,8,7,7,-1,-1,7,2,7,8,7,3,4,8,5,6,6,8};
        int day=q.optInt("day");
        if(day<1||day>images.length||images[day-1]<0)return null;
        String[] alts={"Крышка, форзацы и блок","Инструменты переплётчика","Сложенные тетради","Шов по сгибу. Число отверстий смотри в задании","Проклейка корешка","Две сторонки и корешок на ткани","Форзац в раскрытой книге","Поля и разворот","Пример готовой книги"};
        int n=images[day-1];ImageView picture=artwork("book"+n,alts[n]);
        box.addView(picture,new LinearLayout.LayoutParams(-1,dp(200)));
        return picture;
    }
    private final String[] permissions={"STEPS","DISTANCE","EXERCISE","ACTIVE_CALORIES_BURNED","SLEEP","HEART_RATE","WEIGHT"};
    private String perm(int i){return "android.permission.health.READ_"+permissions[i];}
    boolean allowed(int i){return checkSelfPermission(perm(i))==0;}
    private int ticket;
    private boolean stepState;
    private boolean linked(){return miSelected()?miReady&&MiSource.service(this):prefs.getBoolean(key("connected"),false)&&available()&&allowed(0);}
    private boolean available(){return android.os.Build.VERSION.SDK_INT>=34&&Tracker.supported(this);}
    private static final int MI_AUTH=73;
    private final MiSource mi=MiSource.load();
    private boolean miReady,miPending;
    private String miStatus="Нет свежих данных";
    private boolean miSelected(){return prefs.getBoolean(key("xiaomi"),false);}
    private void health(){
        LinearLayout list=new LinearLayout(this);
        Dialog dialog=sheet("Источник шагов",list);
        boolean service=MiSource.service(this);
        text(list,"Xiaomi HealthKit",20,INK);
        text(list,service?"Системная служба обнаружена":"Системная служба не обнаружена или отключена",15,GRAY);
        if(!service)text(list,"Нужен Xiaomi с HyperOS 4.0 или новее. Поддерживаемый регион — материковый Китай.",15,GRAY);
        else if(mi==null)text(list,"В этой сборке нет SDK и регистрации Xiaomi. Чтение шагов недоступно.",15,GRAY);
        else{
            text(list,"Только шаги с полуночи по Москве. После успешного чтения итог заменит прежнее значение за сегодня.",15,GRAY);
            if(miSelected())text(list,miStatus,16,INK);
            button(list,miSelected()?"Обновить шаги":"Разрешить чтение шагов",v->{
                dialog.dismiss();
                if(miSelected())readMi(true);
                else try{startActivityForResult(mi.authorize(this),MI_AUTH);}
                catch(RuntimeException|LinkageError ex){toast("Не удалось открыть авторизацию Xiaomi");}
            });
        }
        if(miSelected())link(list,"Отключить Xiaomi",v->{
            ticket++;miReady=miPending=false;miStatus="Нет свежих данных";
            prefs.edit().remove(key("xiaomi")).apply();dialog.dismiss();show();
        });
        text(list,"Другие источники",20,INK);
        if(miPending)text(list,"Идёт чтение шагов…",15,GRAY);
        else if(!miSelected())link(list,"Health Connect  ›",v->{dialog.dismiss();googleHealth();});
        else text(list,"Для смены источника отключи Xiaomi.",15,GRAY);
        text(list,linked()?"После отключения синхронизации станет доступен ручной ввод.":"Шаги можно внести вручную на вкладке заданий.",15,GRAY);
        link(list,"Закрыть",v->dialog.dismiss());
        present(dialog);
    }
    private void readMi(boolean explicit){
        if(miPending)return;
        if(mi==null||!MiSource.service(this)){
            miReady=false;
            if(explicit)toast("Служба Xiaomi недоступна");
            return;
        }
        miPending=true;
        int token=++ticket;
        reportHealth=false;
        java.time.Instant now=java.time.Instant.now();
        String date=GameDay.at(now).toString();
        MiSource.Callback callback=(steps,error)->runOnUiThread(()->{
            if(token!=ticket||!miPending||isFinishing()||isDestroyed())return;
            miPending=false;
            if(!day().equals(date)){miReady=false;show();return;}
            if(error!=null||steps==null){
                miReady=false;
                miStatus=error!=null?error:"За сегодня нет данных. Прежний итог сохранён.";
                if(explicit)toast(miStatus);
            }else{
                miReady=true;
                miStatus="Шаги за сегодня · "+steps;
                prefs.edit().putBoolean(key("xiaomi"),true).remove(key("connected")).apply();
                received(token,date,steps,miStatus);
                if(explicit)toast(miStatus);
            }
            if(!sport&&moving==null&&(popup==null||!popup.isShowing())&&tab==0&&!inSkills&&stepState!=linked())show();
        });
        getWindow().getDecorView().postDelayed(()->callback.finish(null,"Xiaomi не ответила. Повтори попытку."),15000);
        try{mi.read(this,new MiSteps(now),callback);}
        catch(RuntimeException|LinkageError e){callback.finish(null,"Ошибка SDK Xiaomi");}
    }
    private void googleHealth(){
        LinearLayout b=new LinearLayout(this);Dialog d=sheet("Health Connect",b);
        if(!available()){
            text(b,"Нужен Android 14 или новее с системным Health Connect. Пока можно внести шаги вручную.",16,INK);
            present(d);return;
        }
        text(b,"В приложении часов включи передачу данных в Health Connect. Затем разреши LIFE RPG читать нужные показатели.",16,INK);
        boolean enabled=prefs.getBoolean(key("connected"),false);
        if(enabled)text(b,snapshot,16,INK);
        if(enabled&&!allowed(0))text(b,"Для синхронизации разреши чтение шагов.",15,GRAY);
        button(b,enabled?"Обновить сейчас":"Подключить",v->{
            d.dismiss();
            if(linked()){syncHealth(true);return;}
            String[] all=new String[permissions.length];
            for(int i=0;i<all.length;i++)all[i]=perm(i);
            try{requestPermissions(all,49);}catch(Exception e){toast("Открой разрешения Health Connect");}
        });
        link(b,"Настроить разрешения",v->{
            try{startActivity(new Intent("android.health.connect.action.MANAGE_HEALTH_PERMISSIONS").putExtra(Intent.EXTRA_PACKAGE_NAME,getPackageName()));}
            catch(Exception e){toast("Открой Health Connect в настройках Android");}
        });
        if(enabled)link(b,"Отключить синхронизацию",v->{
            ticket++;snapshot="";prefs.edit().remove(key("connected")).apply();d.dismiss();show();
        });
        text(b,Disclosure.NOTICE,14,GRAY);present(d);
    }
    private boolean anyPermission(){for(int i=0;i<permissions.length;i++)if(allowed(i))return true;return false;}
    @Override public void onRequestPermissionsResult(int code,String[] p,int[] grants){
        super.onRequestPermissionsResult(code,p,grants);
        if(code==49&&!miSelected()&&!miPending){
            prefs.edit().putBoolean(key("connected"),anyPermission()).apply();
            show();if(anyPermission())syncHealth(true);else toast("Доступ не выдан. Проверь разрешения Health Connect");
        }
    }
    private String snapshot="Обновление…";
    private boolean reportHealth;
    private void syncHealth(boolean explicit){
        if(miPending)return;
        if(miSelected()){readMi(explicit);return;}
        if(!prefs.getBoolean(key("connected"),false)||!available())return;
        if(!anyPermission()){snapshot="Разрешения отозваны";return;}
        reportHealth|=explicit;
        try{new Tracker(this,++ticket).read();}
        catch(Exception e){snapshot="Health Connect недоступен";if(explicit)toast(snapshot);reportHealth=false;}
    }
    void received(int token,String date,Integer steps,String summary){
        if(token!=ticket||isFinishing()||isDestroyed()||!day().equals(date))return;
        snapshot=summary;
        if(steps!=null&&linked()){
            Quests q=new Quests(journal.getWritableDatabase(),player,date,prefs.getString(key("volumeFrom"),date));
            prefs.edit().remove(key("manualDate")).putString(key("healthDate"),date).apply();
            if(q.today.steps!=steps||q.estimate!=0){
                q.pedometer(steps);
                if(moving==null&&!sport&&!inSkills&&tab!=2&&(popup==null||!popup.isShowing()))show();
            }
        }
        if(reportHealth){reportHealth=false;googleHealth();}
    }
    private final String[] nutrients={"Ккал","Белки","Жиры","Углеводы"};
    private final int[] defaults={3000,170,92,373};
    private String nutrition(JSONArray a,double factor){
        return String.format(Locale.getDefault(),"%.0f ккал · Б %.1f · Ж %.1f · У %.1f",a.optDouble(3)*factor,a.optDouble(4)*factor,a.optDouble(5)*factor,a.optDouble(6)*factor);
    }
    private void food(){
        link(root,"Вода, продукты и замеры   ›",v->season("food"));
        String field="meals:"+dateShown;
        JSONArray list=entries(field);double[] total=new double[4];
        for(int i=0;i<list.length();i++){
            JSONArray row=list.optJSONArray(i);
            for(int j=0;j<4;j++)total[j]+=row.optDouble(3+j);
        }
        LinearLayout budget=card();
        text(budget,"Питание за сегодня",22,INK);
        boolean planned=block!=null&&index>=0&&index<56&&!block.days[index].steps.isEmpty()&&!sick(index);
        boolean alternate=planned&&prefs.getBoolean(key("splitFood"),false);
        if(alternate)text(budget,"Цели тренировочного дня",15,GRAY);
        for(int j=0;j<4;j++){
            int target=prefs.getInt(key((alternate?"trainingFood":"goalFood")+j),defaults[j]);
            text(budget,nutrients[j]+"    "+Math.round(total[j])+" / "+target+(j==0?"":" г"),16,INK);
            bar(budget,(int)Math.round(total[j]),target);
        }
        link(budget,"Обычные цели",v->foodForm(true));
        link(budget,"Цели в дни тренировок",v->foodForm(true,true));
        if(prefs.getBoolean(key("splitFood"),false))link(budget,"Отключить смену целей",v->{prefs.edit().remove(key("splitFood")).apply();show();});
        button(budget,"Записать своё блюдо",v->foodForm(false));
        for(int i=0;i<list.length();i++){
            int pos=i;JSONArray row=list.optJSONArray(i);
            link(budget,row.optString(1)+"\n"+nutrition(row,1),v->panel("Убрать запись?",row.optString(1),"Убрать",()->{
                list.remove(pos);saveEntries(field,list);show();
            }));
        }
        try{
            JSONArray menu=asset("menu");String group="";LinearLayout box=null;
            for(int i=0;i<menu.length();i++){
                JSONArray dish=menu.getJSONArray(i);
                if(!group.equals(dish.getString(0))){
                    group=dish.getString(0);box=card();text(box,group,21,INK);
                }
                LinearLayout tile=new LinearLayout(this);tile.setOrientation(LinearLayout.VERTICAL);
                tile.setBackground(shape(TINT));tile.setPadding(dp(14),dp(5),dp(14),dp(14));add(box,tile,12);
                String photo="food"+i;
                LinearLayout head=new LinearLayout(this);head.setGravity(Gravity.CENTER_VERTICAL);add(tile,head,8);
                ImageView thumb=artwork(photo,dish.getString(1));thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
                LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(dp(76),dp(76));size.rightMargin=dp(12);head.addView(thumb,size);
                text(head,dish.getString(1),17,INK).setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                text(tile,nutrition(dish,1),14,GRAY);
                text(tile,"Открыть рецепт   ›",15,ACCENT).setGravity(Gravity.END);
                tile.setOnClickListener(v->recipe(dish,photo));
            }
            text(root,"КБЖУ на порцию приблизительные. Сверяй состав с упаковкой продуктов.",14,GRAY);
        }catch(Exception e){text(root,"Не удалось открыть рецепты",15,GRAY);}
    }
    private void recipe(JSONArray dish,String photo){
        LinearLayout b=new LinearLayout(this);Dialog d=sheet(dish.optString(1),b);
        b.addView(artwork(photo,dish.optString(1)),new LinearLayout.LayoutParams(-1,dp(184)));
        text(b,nutrition(dish,1),16,ACCENT);text(b,dish.optString(2),16,INK);
        EditText amount=input(b,"Число порций","1");
        amount.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        button(b,"Добавить в дневник",v->{
            String value=amount.getText().toString().trim().replace(',','.');
            if(!value.matches("[0-9]{1,2}([.][0-9]{1,2})?")||Double.parseDouble(value)<=0){amount.setError("Например, 0,5");return;}
            double factor=Double.parseDouble(value);
            JSONArray row=new JSONArray().put("").put(dish.optString(1)+" × "+value).put("");
            for(int i=3;i<7;i++)row.put(Double.valueOf(dish.optDouble(i)*factor));
            d.dismiss();addMeal(row);
        });
        present(d);
    }
    private void addMeal(JSONArray row){
        if(!day().equals(dateShown)){show();toast("Новый день. Повтори запись");return;}
        String field="meals:"+dateShown;
        saveEntries(field,entries(field).put(row));show();
    }
    private void foodForm(boolean targets){foodForm(targets,false);}
    private void foodForm(boolean targets,boolean planDay){
        String goalKey=planDay?"trainingFood":"goalFood";
        LinearLayout b=new LinearLayout(this);Dialog d=sheet(planDay?"Дни тренировок":targets?"Цели на день":"Своё блюдо",b);
        EditText name=targets?null:input(b,"Название","");
        EditText[] fields=new EditText[4];
        for(int i=0;i<4;i++){
            text(b,nutrients[i]+(i==0?"":" · г"),15,GRAY);
            fields[i]=input(b,"0",targets?""+prefs.getInt(key(goalKey+i),prefs.getInt(key("goalFood"+i),defaults[i])):"");
            fields[i].setInputType(InputType.TYPE_CLASS_NUMBER);
        }
        button(b,"Сохранить",v->{
            String label=targets?"":name.getText().toString().trim();
            if(!targets&&(label.length()==0||label.length()>90)){name.setError("Укажи название до 90 символов");return;}
            SharedPreferences.Editor editor=prefs.edit();JSONArray row=new JSONArray().put("").put(label).put("");
            for(int i=0;i<4;i++){
                String s=fields[i].getText().toString().trim();
                if(!s.matches("[0-9]{1,5}")||(targets||i==0)&&Integer.parseInt(s)==0){fields[i].setError("Проверь значение");return;}
                int n=Integer.parseInt(s);
                if(targets)editor.putInt(key(goalKey+i),n);else row.put(n);
            }
            d.dismiss();if(targets){if(planDay)editor.putBoolean(key("splitFood"),true);editor.apply();show();}else addMeal(row);
        });
        present(d);
    }
}
