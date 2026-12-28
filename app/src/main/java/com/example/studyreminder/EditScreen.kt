package com.example.studyreminder

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun EditScreen(id: Int, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Saved as JSON so it survives rotation and the app being killed while a picker is open.
    var json by rememberSaveable {
        mutableStateOf(
            Store.toJson(Store.get(context, id)?.takeIf { id > 0 }
                ?: Reminder(date = LocalDate.now().plusDays(1).toString()))
        )
    }
    val r = Store.fromJson(json)
    // Always apply changes to the latest value: pickers return later.
    fun update(change: (Reminder) -> Reminder) {
        json = Store.toJson(change(Store.fromJson(json)))
    }
    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val name = withContext(Dispatchers.IO) { Media.copy(context, uri) }
            if (name != null && Media.loadBitmap(context, name, 400) != null) update { it.copy(image = name) }
            else toast("Could not read that image")
        }
    }
    val pickAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val name = withContext(Dispatchers.IO) { Media.copy(context, uri) }
            if (name != null) update { it.copy(audioFile = name, soundName = Media.displayName(context, uri)) }
            else toast("Could not copy that file (limit 50 MB)")
        }
    }
    val pickRingtone = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        @Suppress("DEPRECATION")
        val uri = result.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        if (uri != null) {
            val name = runCatching { RingtoneManager.getRingtone(context, uri)?.getTitle(context) }.getOrNull()
            update { it.copy(ringtoneUri = uri.toString(), audioFile = "", soundName = name ?: "Phone ringtone") }
        }
    }

    fun pickTime(current: Int, onPick: (Int) -> Unit) {
        TimePickerDialog(
            context, { _, h, m -> onPick(h * 60 + m) },
            current / 60, current % 60, DateFormat.is24HourFormat(context)
        ).show()
    }

    fun problem(x: Reminder): String? = when {
        x.title.isBlank() -> "Enter a title"
        x.repeat != Repeat.ONCE && x.weekdays.isEmpty() -> "Choose at least one day"
        x.repeat == Repeat.HOURLY && x.startMinute == x.endMinute -> "Start and end time must differ"
        x.repeat == Repeat.ONCE &&
            Schedule.next(x, System.currentTimeMillis(), ZoneId.systemDefault()) == null ->
            "Choose a time in the future"
        else -> null
    }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(if (id > 0) "Edit reminder" else "New reminder", style = MaterialTheme.typography.titleLarge)

        OutlinedTextField(r.title, { v -> update { it.copy(title = v) } },
            label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(r.message, { v -> update { it.copy(message = v) } },
            label = { Text("Message") }, modifier = Modifier.fillMaxWidth())

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Repeat.ONCE to "Once", Repeat.DAILY to "Daily", Repeat.HOURLY to "Every N hours")
                .forEach { (value, label) ->
                    FilterChip(r.repeat == value, { update { it.copy(repeat = value) } }, { Text(label) })
                }
        }

        OutlinedButton(onClick = { pickTime(r.startMinute) { t -> update { it.copy(startMinute = t) } } }) {
            Text("Start time: ${clock(r.startMinute)}")
        }

        if (r.repeat == Repeat.ONCE) {
            OutlinedButton(onClick = {
                val d = runCatching { LocalDate.parse(r.date) }.getOrDefault(LocalDate.now())
                DatePickerDialog(context, { _, y, m, day ->
                    update { it.copy(date = LocalDate.of(y, m + 1, day).toString()) }
                }, d.year, d.monthValue - 1, d.dayOfMonth).show()
            }) { Text("Date: ${r.date}") }
        } else {
            if (r.repeat == Repeat.HOURLY) {
                OutlinedButton(onClick = { pickTime(r.endMinute) { t -> update { it.copy(endMinute = t) } } }) {
                    val nextDay = if (r.endMinute < r.startMinute) " (next day)" else ""
                    Text("End time: ${clock(r.endMinute)}$nextDay")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Every ${r.everyHours} hour(s)", Modifier.weight(1f))
                    TextButton(onClick = { update { it.copy(everyHours = (it.everyHours - 1).coerceAtLeast(1)) } }) {
                        Text("−")
                    }
                    TextButton(onClick = { update { it.copy(everyHours = (it.everyHours + 1).coerceAtMost(23)) } }) {
                        Text("+")
                    }
                }
                Text("Rings at: " + Schedule.minutesInWindow(r).joinToString { clock(it % 1440) },
                    style = MaterialTheme.typography.bodySmall)
            }
            // Two rows so all seven days fit on a narrow phone.
            listOf(1..4, 5..7).forEach { range ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    range.forEach { day ->
                        FilterChip(day in r.weekdays, {
                            update { it.copy(weekdays = if (day in it.weekdays) it.weekdays - day else it.weekdays + day) }
                        }, { Text(DAY_NAMES[day - 1]) })
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) { Text("Choose image") }
            if (r.image.isNotEmpty()) TextButton(onClick = { update { it.copy(image = "") } }) { Text("Remove") }
        }
        val preview = remember(r.image) { Media.loadBitmap(context, r.image, 1000) }
        if (preview != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!r.crop, { update { it.copy(crop = false) } }, { Text("Fit (whole image)") })
                FilterChip(r.crop, { update { it.copy(crop = true) } }, { Text("Crop (fill screen)") })
            }
            val screen = context.resources.displayMetrics
            Image(
                bitmap = preview,
                contentDescription = "Preview",
                contentScale = if (r.crop) ContentScale.Crop else ContentScale.Fit,
                modifier = Modifier
                    .height(320.dp)
                    .aspectRatio(screen.widthPixels.toFloat() / screen.heightPixels)
                    .background(Color.Black)
                    .align(Alignment.CenterHorizontally),
            )
        }

        Toggle("Vibration", r.vibrate) { v -> update { it.copy(vibrate = v) } }
        Toggle("Ringtone", r.sound) { v -> update { it.copy(sound = v) } }
        if (r.sound) {
            Text("Sound: ${r.soundName}")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE,
                            RingtoneManager.TYPE_ALARM or RingtoneManager.TYPE_RINGTONE)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                    runCatching { pickRingtone.launch(intent) }.onFailure { toast("No ringtone picker found") }
                }) { Text("Phone ringtone") }
                OutlinedButton(onClick = { pickAudio.launch(arrayOf("audio/*")) }) { Text("My audio file") }
            }
        }

        fun test(delaySeconds: Int) {
            val draft = r.copy(id = TEST_ID, title = r.title.ifBlank { "Test reminder" })
            Scheduler.cancelAll(context, TEST_ID)
            Store.put(context, draft)
            if (delaySeconds == 0) {
                AlarmService.ring(context, draft)
            } else if (Scheduler.set(context, Scheduler.TEST, TEST_ID,
                    System.currentTimeMillis() + delaySeconds * 1000L)) {
                toast("Lock the phone now. It rings in $delaySeconds seconds.")
            } else {
                toast("Allow exact alarms in Setup first")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { test(0) }) { Text("Test now") }
            OutlinedButton(onClick = { test(15) }) { Text("Test in 15 s") }
        }

        Button(modifier = Modifier.fillMaxWidth(), onClick = {
            val error = problem(r)
            if (error != null) {
                toast(error)
            } else {
                var saved = if (r.id > 0) r else r.copy(id = Store.newId(context))
                // A one-time reminder with a new future time is switched on again.
                if (saved.repeat == Repeat.ONCE) saved = saved.copy(enabled = true)
                Scheduler.cancelAll(context, saved.id)
                Store.put(context, saved)
                Scheduler.scheduleNext(context, saved)
                Media.cleanup(context)
                if (!Scheduler.canExact(context)) toast("Saved, but exact alarms are off. See Setup.")
                onClose()
            }
        }) { Text("Save") }
        TextButton(onClick = onClose) { Text("Cancel") }
        if (id > 0) {
            TextButton(onClick = { confirmDelete = true }) {
                Text("Delete reminder", color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this reminder?") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    Scheduler.cancelAll(context, id)
                    AlarmService.finishAlert(context, id, 0)
                    Store.delete(context, id)
                    Media.cleanup(context)
                    onClose()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Keep") } },
        )
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked, onChange)
    }
}
