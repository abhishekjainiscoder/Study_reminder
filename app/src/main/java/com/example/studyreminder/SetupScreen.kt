package com.example.studyreminder

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

object Permissions {
    fun notifications(c: Context): Boolean {
        val nm = c.getSystemService(NotificationManager::class.java)
        val channel = nm.getNotificationChannel(Notifications.ALARM_CHANNEL)
        return nm.areNotificationsEnabled() &&
            (channel == null || channel.importance >= NotificationManager.IMPORTANCE_HIGH)
    }

    fun fullScreen(c: Context): Boolean =
        Build.VERSION.SDK_INT < 34 ||
            c.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    fun battery(c: Context): Boolean =
        c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName)

    fun anyMissing(c: Context) = !notifications(c) || !Scheduler.canExact(c) || !fullScreen(c)
}

@SuppressLint("BatteryLife", "InlinedApi")
@Composable
fun SetupScreen(resumes: Int, onBack: () -> Unit) {
    val context = LocalContext.current
    var answered by remember { mutableStateOf(0) }
    val app = Uri.parse("package:${context.packageName}")

    fun open(intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app))
            }.onFailure { Toast.makeText(context, "Open the phone's Settings", Toast.LENGTH_LONG).show() }
        }
    }
    val notificationSettings = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        answered++
        if (!granted) open(notificationSettings)
    }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onBack) { Text("‹ Back") }
        Text("Setup", style = MaterialTheme.typography.titleLarge)

        key(resumes, answered) {
            Item("Notifications", Permissions.notifications(context), "Needed to show any alert.") {
                if (Build.VERSION.SDK_INT >= 33 &&
                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
                ) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                else open(notificationSettings)
            }
            Item("Exact alarms", Scheduler.canExact(context), "Needed to ring on time.") {
                open(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, app))
            }
            Item("Full-screen alerts", Permissions.fullScreen(context),
                "Needed to show your image over the lock screen.") {
                open(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, app))
            }
            Item("No battery restriction (recommended)", Permissions.battery(context),
                "Stops the phone from limiting the app.") {
                open(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, app))
            }
            val audio = context.getSystemService(AudioManager::class.java)
            Item("Alarm volume", audio.getStreamVolume(AudioManager.STREAM_ALARM) > 0,
                "Reminders use the alarm volume, not the ring volume.") {
                open(Intent(Settings.ACTION_SOUND_SETTINGS))
            }
        }

        Text(
            "Xiaomi, Oppo, Vivo, Realme, OnePlus, Huawei and Samsung phones have extra limits. " +
                "Allow Autostart and set battery use to Unrestricted. On Xiaomi also allow " +
                "\"Show on lock screen\". The app cannot check these."
        )
        OutlinedButton(onClick = { open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app)) }) {
            Text("Open app settings")
        }
        Text("Do Not Disturb: alarms must be allowed in your DND settings. \"Total silence\" blocks them.")
        Text("Force stopping the app cancels every reminder until you open it again.")
    }
}

@Composable
private fun Item(title: String, ok: Boolean, why: String, onFix: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text((if (ok) "✓ " else "✗ ") + title, style = MaterialTheme.typography.titleMedium)
            Text(why)
            OutlinedButton(onClick = onFix) { Text(if (ok) "Review" else "Allow") }
        }
    }
}
