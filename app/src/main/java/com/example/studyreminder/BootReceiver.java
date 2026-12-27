package com.example.studyreminder;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        long next = Scheduler.prefs(c).getLong("next", 0);
        if (next == 0) return; // reminders are off
        long now = System.currentTimeMillis();
        if (next <= now || next - now > 24 * Scheduler.HOUR) next = now + Scheduler.HOUR;
        Scheduler.schedule(c, next);
    }
}
