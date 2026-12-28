package dev.liferpg.pilot;

import android.app.*;
import android.app.job.*;
import android.app.usage.*;
import android.content.*;
import android.os.Build;
import java.time.*;
import java.util.concurrent.*;

public final class ScreenTimeJob extends JobService {
    static final ExecutorService worker = Executors.newSingleThreadExecutor();
    private static final String CHANNEL = "focus";
    private static final int ID = 603;

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(CHANNEL, MODE_PRIVATE);
    }

    static boolean alerts(Context c) {
        NotificationManager m = c.getSystemService(NotificationManager.class);
        NotificationChannel channel = m.getNotificationChannel(CHANNEL);
        return m.areNotificationsEnabled() && (channel == null ||
                channel.getImportance() != NotificationManager.IMPORTANCE_NONE);
    }

    static boolean access(Context c) {
        return Build.VERSION.SDK_INT >= 28 && c.getSystemService(AppOpsManager.class)
                .checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(), c.getPackageName()) == AppOpsManager.MODE_ALLOWED;
    }

    static void schedule(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        if (!access(c) || !alerts(c)) {
            js.cancel(ID);
        } else if (js.getPendingJob(ID) == null) {
            js.schedule(new JobInfo.Builder(ID, new ComponentName(c, ScreenTimeJob.class))
                    .setPeriodic(900000L).setPersisted(true).build());
        }
    }

    static long sample(Context c) {
        if (Build.VERSION.SDK_INT < 28) return -3;
        if (!access(c)) return -1;
        Instant now = Instant.now();
        LocalDate day = GameDay.at(now);
        long start = day.atStartOfDay(ZoneId.of("Europe/Moscow")).toInstant().toEpochMilli();
        long end = now.toEpochMilli();
        UsageEvents events = c.getSystemService(UsageStatsManager.class)
                .queryEvents(start - 86400000L, end);
        if (events == null) return -2;
        ScreenIntervals intervals = new ScreenIntervals(start);
        UsageEvents.Event e = new UsageEvents.Event();
        boolean seen = false;
        while (events.getNextEvent(e)) {
            long t = e.getTimeStamp();
            switch (e.getEventType()) {
                case UsageEvents.Event.SCREEN_INTERACTIVE: intervals.display(t,true); break;
                case UsageEvents.Event.SCREEN_NON_INTERACTIVE: intervals.display(t,false); break;
                case UsageEvents.Event.KEYGUARD_SHOWN: intervals.lock(t,true); break;
                case UsageEvents.Event.KEYGUARD_HIDDEN: intervals.lock(t,false); break;
                case UsageEvents.Event.DEVICE_SHUTDOWN:
                case UsageEvents.Event.DEVICE_STARTUP: intervals.reset(t); continue;
                default: continue;
            }
            seen = true;
        }
        if (!seen) return -2;
        long used = intervals.advance(end) / 60000L;
        SharedPreferences p = prefs(c);
        String date = day.toString();
        int limit = p.getInt("base",180) +
                (date.equals(p.getString("day","")) ? p.getInt("bonus",0) : 0);
        String key = date + "/" + limit;
        if (alerts(c)) {
            NotificationManager m = c.getSystemService(NotificationManager.class);
            if (used < limit) {
                m.cancel(ID);
            } else if (!key.equals(p.getString("sent",""))) {
                m.createNotificationChannel(new NotificationChannel(CHANNEL,
                        "Экранное время", NotificationManager.IMPORTANCE_DEFAULT));
                PendingIntent open = PendingIntent.getActivity(c, 0,
                        new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
                        PendingIntent.FLAG_IMMUTABLE);
                m.notify(ID, new Notification.Builder(c, CHANNEL)
                        .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                        .setContentTitle("Дневной лимит исчерпан")
                        .setContentText("Время для перерыва. Ещё одна цель даст час.")
                        .setContentIntent(open).setAutoCancel(true).build());
                p.edit().putString("sent",key).apply();
            }
        }
        return used;
    }

    @Override public boolean onStartJob(JobParameters params) {
        worker.execute(() -> {
            try { sample(getApplicationContext()); }
            catch (RuntimeException e) { android.util.Log.w("LifeRPG","Usage unavailable",e); }
            finally { jobFinished(params,false); }
        });
        return true;
    }
    @Override public boolean onStopJob(JobParameters params) { return false; }
}
