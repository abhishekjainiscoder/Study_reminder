package com.example.studyreminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val kind = intent.getStringExtra("kind") ?: return
        val id = intent.getIntExtra("id", 0)
        val at = intent.getLongExtra("at", 0)

        // Ignore an alarm that was cancelled, replaced or already handled.
        if (Store.time(context, kind, id) != at) return
        Store.setTime(context, kind, id, null)
        val r = Store.get(context, id) ?: return
        val now = System.currentTimeMillis()

        if (kind == Scheduler.REGULAR) {
            if (!r.enabled) return
            if (r.repeat == Repeat.ONCE) {
                Store.put(context, r.copy(enabled = false))
            } else {
                Scheduler.scheduleNext(context, r, maxOf(now, at))
            }
        }

        if (now - at > 10 * 60_000L) Notifications.missed(context, r, at)
        else AlarmService.ring(context, r)
    }
}

/** Boot, app update, clock change, timezone change, exact alarm permission granted. */
class RestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Scheduler.restore(context)
    }
}
