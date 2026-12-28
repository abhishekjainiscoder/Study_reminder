package com.example.studyreminder

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.flow.MutableStateFlow

class AlarmService : Service() {
    companion object {
        const val RING = "ring"
        const val STOP = "stop"
        const val SNOOZE = "snooze"
        private const val TIMEOUT = 60_000L

        /** The reminder ringing now, or null. */
        val active = MutableStateFlow<Int?>(null)

        /** Reminders that fired while another one was ringing. */
        val waiting = ArrayDeque<Int>()

        fun ring(c: Context, r: Reminder) {
            val i = Intent(c, AlarmService::class.java).setAction(RING).putExtra("id", r.id)
            try {
                c.startForegroundService(i)
            } catch (e: Exception) {
                // Android refused the background start. Do not lose the reminder.
                Notifications.missed(c, r, System.currentTimeMillis())
            }
        }

        /** Done (minutes = 0) or snooze, called from the full-screen page. */
        fun finishAlert(c: Context, id: Int, minutes: Int) {
            if (minutes > 0) Scheduler.snooze(c, id, minutes)
            Notifications.cancel(c, id)
            if (active.value == id || id in waiting) {
                c.startService(Intent(c, AlarmService::class.java).setAction(STOP).putExtra("id", id))
            }
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var focus: AudioFocusRequest? = null

    private val timeout = Runnable {
        active.value?.let { id ->
            Store.get(this, id)?.let { Notifications.missed(this, it, System.currentTimeMillis()) }
        }
        advance()
    }

    private val alarmAudio: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = intent?.getIntExtra("id", 0) ?: 0
        when (intent?.action) {
            RING -> when (active.value) {
                null -> ring(id)
                id -> ring(id) // same reminder again: restart its 60 seconds
                else -> {
                    if (id !in waiting) waiting.addLast(id)
                    // Every startForegroundService call must be answered.
                    active.value?.let { current -> Store.get(this, current)?.let { show(it) } }
                }
            }
            STOP, SNOOZE -> {
                if (intent.action == SNOOZE) Scheduler.snooze(this, id, intent.getIntExtra("minutes", 10))
                if (active.value == id) advance() else waiting.remove(id)
                if (active.value == null) stopSelf()
            }
            else -> if (active.value == null) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun ring(id: Int) {
        stopEffects()
        val stored = Store.get(this, id)
        val r = stored ?: Reminder(id = id)
        val previous = active.value
        active.value = id
        show(r)
        if (previous != null && previous != id) {
            getSystemService(NotificationManager::class.java).cancel(Notifications.alarmId(previous))
        }
        if (stored == null) { // deleted in the meantime
            advance()
            return
        }
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "StudyReminder:alarm")
            .apply { acquire(TIMEOUT + 10_000) }
        if (r.sound) startSound(r)
        if (r.vibrate) startVibration()
        handler.postDelayed(timeout, TIMEOUT)
    }

    private fun show(r: Reminder) {
        val type = when {
            Build.VERSION.SDK_INT >= 34 && Scheduler.canExact(this) ->
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED
            Build.VERSION.SDK_INT >= 29 -> ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            else -> 0
        }
        ServiceCompat.startForeground(this, Notifications.alarmId(r.id), Notifications.ringing(this, r), type)
    }

    /** Stops the current alert and rings the next waiting one, if any. */
    private fun advance() {
        stopEffects()
        val next = waiting.removeFirstOrNull()
        if (next != null) {
            ring(next)
        } else {
            active.value = null
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun startSound(r: Reminder) {
        val audio = getSystemService(AudioManager::class.java)
        focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(alarmAudio).build()
            .also { audio.requestAudioFocus(it) }

        val chosen: Uri? = when {
            r.audioFile.isNotEmpty() -> Uri.fromFile(Media.file(this, r.audioFile))
            r.ringtoneUri.isNotEmpty() -> Uri.parse(r.ringtoneUri)
            else -> null
        }
        // If the chosen sound cannot be played, fall back to the phone's defaults.
        val candidates = listOfNotNull(
            chosen,
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
        )
        for (uri in candidates) {
            val p = MediaPlayer()
            try {
                p.setAudioAttributes(alarmAudio)
                p.setDataSource(this, uri)
                p.isLooping = true
                p.prepare()
                p.start()
                player = p
                return
            } catch (e: Exception) {
                p.release()
            }
        }
    }

    private fun startVibration() {
        val v = if (Build.VERSION.SDK_INT >= 31) {
            getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        val effect = VibrationEffect.createWaveform(longArrayOf(0, 800, 600), 0)
        if (Build.VERSION.SDK_INT >= 33) {
            v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(effect, alarmAudio)
        }
        vibrator = v
    }

    private fun stopEffects() {
        handler.removeCallbacks(timeout)
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
        vibrator?.cancel()
        vibrator = null
        focus?.let { getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it) }
        focus = null
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    override fun onDestroy() {
        stopEffects()
        active.value = null
        waiting.clear()
        super.onDestroy()
    }
}
