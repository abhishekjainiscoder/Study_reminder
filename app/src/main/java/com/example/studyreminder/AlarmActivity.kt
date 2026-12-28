package com.example.studyreminder

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

class AlarmActivity : ComponentActivity() {
    private var shownId by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        shownId = intent.getIntExtra("id", 0)
        setContent { MaterialTheme(colorScheme = darkColorScheme()) { AlertScreen() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        shownId = intent.getIntExtra("id", 0)
    }

    @Composable
    private fun AlertScreen() {
        val active by AlarmService.active.collectAsState()
        LaunchedEffect(active) { active?.let { shownId = it } }
        val ringing = active == shownId

        LaunchedEffect(ringing) {
            if (ringing) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        val reminder = remember(shownId) { Store.get(this, shownId) }
        if (reminder == null) {
            LaunchedEffect(shownId) { finish() }
            return
        }
        val image = remember(reminder.image) { Media.loadBitmap(this, reminder.image, 2400) }

        fun close(minutes: Int) {
            val more = AlarmService.waiting.any { it != reminder.id }
            AlarmService.finishAlert(this, reminder.id, minutes)
            if (!more) finish()
        }

        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = reminder.title,
                    contentScale = if (reminder.crop) ContentScale.Crop else ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.7f))
                    .safeDrawingPadding()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    reminder.title.ifBlank { "Reminder" },
                    color = Color.White,
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                )
                if (reminder.message.isNotBlank()) {
                    Text(reminder.message, color = Color.White, textAlign = TextAlign.Center)
                }
                if (!ringing) Text("Sound has stopped", color = Color.LightGray)
                Button(onClick = { close(0) }, modifier = Modifier.fillMaxWidth()) { Text("Done") }
                Text("Snooze for", color = Color.LightGray)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 15).forEach { m ->
                        OutlinedButton(onClick = { close(m) }, modifier = Modifier.weight(1f)) {
                            Text("$m min")
                        }
                    }
                }
            }
        }
    }
}
