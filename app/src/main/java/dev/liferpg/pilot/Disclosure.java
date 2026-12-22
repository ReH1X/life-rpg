package dev.liferpg.pilot;
public final class Disclosure extends android.app.Activity {
    static final String NOTICE="LIFE RPG читает разрешённые сводки Health Connect за сегодня по Москве при открытии приложения. Шаги заменяют дневной итог. Остальные показатели доступны для просмотра. При выборе Xiaomi HealthKit приложение запрашивает только шаги за текущий день по Москве. Данные LIFE RPG хранятся на устройстве. Серверу они не передаются. Можно отключить обновления через карточку «Шаги» и отозвать разрешения в Health Connect. Уже учтённые шаги останутся в истории.";
    public void onCreate(android.os.Bundle state){
        super.onCreate(state);
        android.widget.TextView t=new android.widget.TextView(this);t.setTextSize(18);t.setPadding(44,56,44,40);
        t.setText("LIFE RPG · Данные здоровья\n\n"+NOTICE);
        android.widget.ScrollView s=new android.widget.ScrollView(this);s.addView(t);setContentView(s);
    }
}
