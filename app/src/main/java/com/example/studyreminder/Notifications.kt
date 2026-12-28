package com.example.studyreminder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import java.text.DateFormat
import java.util.Date

object Notifications {
    const val ALARM_CHANNEL = "alarm"
    private const val MISSED_CHANNEL = "missed"

    fun alarmId(id: Int) = 10_000 + id
    private fun missedId(id: Int) = 1_000_000 + id

    private fun manager(c: Context) = c.getSystemService(NotificationManager::class.java)

    fun createChannels(c: Context) {
        val alarm = NotificationChannel(ALARM_CHANNEL, "Reminder alerts", NotificationManager.IMPORTANCE_HIGH)
        // The service plays sound and vibration, so the channel itself is silent.
        alarm.setSound(null, null)
        alarm.enableVibration(false)
        alarm.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        val missed = NotificationChannel(MISSED_CHANNEL, "Missed reminders", NotificationManager.IMPORTANCE_DEFAULT)
        manager(c).createNotificationChannels(listOf(alarm, missed))
    }

    private fun open(c: Context, id: Int): PendingIntent {
        val i = Intent(c, AlarmActivity::class.java)
            .setData(Uri.parse("studyreminder://open/$id"))
            .putExtra("id", id)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(
            c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun serviceAction(c: Context, action: String, id: Int, minutes: Int = 0): PendingIntent {
        val i = Intent(c, AlarmService::class.java)
            .setAction(action)
            .setData(Uri.parse("studyreminder://$action/$id"))
            .putExtra("id", id).putExtra("minutes", minutes)
        return PendingIntent.getService(
            c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun ringing(c: Context, r: Reminder): Notification {
        createChannels(c)
        return NotificationCompat.Builder(c, ALARM_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_bell)
            .setContentTitle(r.title.ifBlank { "Reminder" })
            .setContentText(r.message.ifBlank { "Tap to open" })
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(open(c, r.id))
            .setFullScreenIntent(open(c, r.id), true)
            .setDeleteIntent(serviceAction(c, AlarmService.STOP, r.id))
            .addAction(0, "Done", serviceAction(c, AlarmService.STOP, r.id))
            .addAction(0, "Snooze 10 min", serviceAction(c, AlarmService.SNOOZE, r.id, 10))
            .build()
    }

    fun missed(c: Context, r: Reminder, at: Long) {
        createChannels(c)
        val time = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(at))
        val n = NotificationCompat.Builder(c, MISSED_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_bell)
            .setContentTitle("Missed: " + r.title.ifBlank { "Reminder" })
            .setContentText("$time. Tap to open")
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(open(c, r.id))
            .build()
        // Without notification permission Android drops this silently.
        manager(c).notify(missedId(r.id), n)
    }

    fun cancel(c: Context, id: Int) {
        manager(c).cancel(missedId(id))
    }
}
