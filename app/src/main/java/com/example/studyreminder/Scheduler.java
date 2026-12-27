package com.example.studyreminder;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import java.util.Calendar;

final class Scheduler {
    static final long HOUR = 60 * 60 * 1000L;
    static final int HOURLY = 1, SNOOZE = 2, TEST = 3;

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("study", Context.MODE_PRIVATE);
    }

    private static PendingIntent pending(Context c, int type) {
        Intent i = new Intent(c, AlarmReceiver.class).putExtra("type", type);
        return PendingIntent.getBroadcast(c, type, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void setAt(Context c, int type, long time) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent show = PendingIntent.getActivity(c, 0,
                new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        try {
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(time, show), pending(c, type));
        } catch (SecurityException e) { // exact alarms switched off: fire approximately
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pending(c, type));
        }
    }

    /** Schedules the hourly reminder at the given time, moved into study hours. */
    static void schedule(Context c, long time) {
        SharedPreferences p = prefs(c);
        int start = p.getInt("start", 8), end = p.getInt("end", 22);
        Calendar t = Calendar.getInstance();
        t.setTimeInMillis(time);
        int h = t.get(Calendar.HOUR_OF_DAY);
        boolean inside = start == end
                || (start < end ? h >= start && h < end : h >= start || h < end);
        if (!inside) {
            t.set(Calendar.HOUR_OF_DAY, start);
            t.set(Calendar.MINUTE, 0);
            t.set(Calendar.SECOND, 0);
            t.set(Calendar.MILLISECOND, 0);
            if (t.getTimeInMillis() < time) t.add(Calendar.DAY_OF_MONTH, 1);
        }
        p.edit().putLong("next", t.getTimeInMillis()).apply();
        setAt(c, HOURLY, t.getTimeInMillis());
    }

    static void stop(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        am.cancel(pending(c, HOURLY));
        am.cancel(pending(c, SNOOZE));
        prefs(c).edit().remove("next").apply();
    }
}
