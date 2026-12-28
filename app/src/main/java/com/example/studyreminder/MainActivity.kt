package com.example.studyreminder

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date

private const val LIST = -2
private const val SETUP = -3
private const val NEW = 0

class MainActivity : ComponentActivity() {
    /** Bumped on every resume so the screens re-read permissions and data. */
    private var resumes by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Notifications.createChannels(this)
        val start = if (savedInstanceState == null && Permissions.anyMissing(this)) SETUP else LIST
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface(Modifier.fillMaxSize()) { App(start) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        Scheduler.restore(this)
        resumes++
    }

    @Composable
    private fun App(start: Int) {
        var screen by rememberSaveable { mutableIntStateOf(start) }
        BackHandler(screen != LIST) { screen = LIST }
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            when (screen) {
                LIST -> ReminderList(resumes, onOpen = { screen = it })
                SETUP -> SetupScreen(resumes, onBack = { screen = LIST })
                else -> EditScreen(screen, onClose = { screen = LIST })
            }
        }
    }
}

@Composable
private fun ReminderList(resumes: Int, onOpen: (Int) -> Unit) {
    val context = LocalContext.current
    val active by AlarmService.active.collectAsState()
    var changes by remember { mutableStateOf(0) }
    val reminders = remember(resumes, changes, active) { Store.all(context) }

    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Study Reminder", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        TextButton(onClick = { onOpen(SETUP) }) { Text("Setup") }
    }
    if (Permissions.anyMissing(context)) {
        TextButton(onClick = { onOpen(SETUP) }) {
            Text("Some permissions are off. Reminders may not work. Tap to fix.",
                color = MaterialTheme.colorScheme.error)
        }
    }
    Button(onClick = { onOpen(NEW) }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text("Add reminder")
    }
    Spacer(Modifier.height(8.dp))
    if (reminders.isEmpty()) Text("No reminders yet.", Modifier.padding(16.dp))

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(reminders, key = { it.id }) { r ->
            Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clickable { onOpen(r.id) }) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(r.title.ifBlank { "Reminder" }, style = MaterialTheme.typography.titleMedium)
                        Text(summary(r))
                        val next = listOfNotNull(
                            Store.time(context, Scheduler.REGULAR, r.id),
                            Store.time(context, Scheduler.SNOOZE, r.id),
                        ).minOrNull()
                        if (next != null) {
                            val label = DateFormat
                                .getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                                .format(Date(next))
                            Text(if (Scheduler.canExact(context)) "Next: $label" else "Not scheduled: permission off",
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Switch(
                        checked = r.enabled,
                        onCheckedChange = { on ->
                            val updated = r.copy(enabled = on)
                            if (on && Schedule.next(updated, System.currentTimeMillis(),
                                    java.time.ZoneId.systemDefault()) == null) {
                                Toast.makeText(context, "That time has passed. Edit it first.",
                                    Toast.LENGTH_LONG).show()
                            } else {
                                if (!on) Scheduler.cancelAll(context, r.id)
                                Store.put(context, updated)
                                Scheduler.scheduleNext(context, updated)
                                changes++
                            }
                        },
                    )
                }
            }
        }
    }
}

fun clock(minute: Int): String = "%02d:%02d".format(minute / 60, minute % 60)

val DAY_NAMES = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

private fun summary(r: Reminder): String {
    val days = if (r.weekdays.size == 7) "every day" else r.weekdays.sorted().joinToString { DAY_NAMES[it - 1] }
    return when (r.repeat) {
        Repeat.ONCE -> "Once, ${r.date} at ${clock(r.startMinute)}"
        Repeat.DAILY -> "${clock(r.startMinute)}, $days"
        Repeat.HOURLY -> "Every ${r.everyHours} h, ${clock(r.startMinute)} to ${clock(r.endMinute)}, $days"
    }
}
