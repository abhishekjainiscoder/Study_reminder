package com.example.studyreminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import java.time.ZoneId

object Scheduler {
    const val REGULAR = "regular"
    const val SNOOZE = "snooze"
    const val TEST = "test"

    private const val GRACE = 60_000L

    fun canExact(c: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    private fun fireIntent(c: Context, kind: String, id: Int, at: Long): PendingIntent {
        val i = Intent(c, AlarmReceiver::class.java)
            .setData(Uri.parse("studyreminder://alarm/$kind/$id")) // makes each alarm unique
            .putExtra("kind", kind).putExtra("id", id).putExtra("at", at)
        return PendingIntent.getBroadcast(
            c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /**
     * Records the due time and registers it with Android. Returns false if the
     * exact alarm permission is missing (the time is still recorded).
     */
    fun set(c: Context, kind: String, id: Int, at: Long): Boolean {
        Store.setTime(c, kind, id, at)
        if (!canExact(c)) return false
        val show = PendingIntent.getActivity(
            c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        return try {
            c.getSystemService(AlarmManager::class.java)
                .setAlarmClock(AlarmManager.AlarmClockInfo(at, show), fireIntent(c, kind, id, at))
            true
        } catch (e: SecurityException) {
            false
        }
    }

    fun cancel(c: Context, kind: String, id: Int) {
        c.getSystemService(AlarmManager::class.java).cancel(fireIntent(c, kind, id, 0))
        Store.setTime(c, kind, id, null)
    }

    fun cancelAll(c: Context, id: Int) {
        listOf(REGULAR, SNOOZE, TEST).forEach { cancel(c, it, id) }
    }

    fun scheduleNext(c: Context, r: Reminder, after: Long = System.currentTimeMillis()) {
        cancel(c, REGULAR, r.id)
        if (!r.enabled || r.id == TEST_ID) return
        Schedule.next(r, after, ZoneId.systemDefault())?.let { set(c, REGULAR, r.id, it) }
    }

    fun snooze(c: Context, id: Int, minutes: Int) {
        set(c, SNOOZE, id, System.currentTimeMillis() + minutes * 60_000L)
    }

    /** Re-registers everything. Safe to call at any time. */
    fun restore(c: Context) {
        val now = System.currentTimeMillis()
        for (r in Store.allIncludingDraft(c)) {
            val snooze = Store.time(c, SNOOZE, r.id)
            if (snooze != null) {
                if (snooze < now - GRACE) {
                    cancel(c, SNOOZE, r.id)
                    Notifications.missed(c, r, snooze)
                } else {
                    set(c, SNOOZE, r.id, snooze)
                }
            }
            if (r.id == TEST_ID) continue

            val due = Store.time(c, REGULAR, r.id)
            when {
                !r.enabled -> cancel(c, REGULAR, r.id)
                due != null && due < now - GRACE -> {
                    Notifications.missed(c, r, due)
                    if (r.repeat == Repeat.ONCE) {
                        Store.put(c, r.copy(enabled = false))
                        cancel(c, REGULAR, r.id)
                    } else {
                        scheduleNext(c, r, now)
                    }
                }
                // Due this very minute: set it again instead of skipping to the next one.
                due != null && due <= now -> set(c, REGULAR, r.id, due)
                // A timezone change can move a one-time reminder into the past: ring it now.
                r.repeat == Repeat.ONCE && due != null &&
                    Schedule.next(r, now, ZoneId.systemDefault()) == null -> set(c, REGULAR, r.id, now)
                else -> scheduleNext(c, r, now)
            }
        }
    }
}
