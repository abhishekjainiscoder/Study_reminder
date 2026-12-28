package com.example.studyreminder

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Pure Kotlin (no Android imports) so it can be unit tested. */
enum class Repeat { ONCE, DAILY, HOURLY }

/** The id used for the unsaved copy that "Test now" rings. */
const val TEST_ID = -1

data class Reminder(
    val id: Int = 0,
    val title: String = "",
    val message: String = "",
    val enabled: Boolean = true,
    val repeat: Repeat = Repeat.DAILY,
    /** Used by ONCE only, as yyyy-MM-dd. */
    val date: String = "",
    /** Minutes after midnight. */
    val startMinute: Int = 18 * 60,
    val endMinute: Int = 21 * 60,
    val everyHours: Int = 1,
    /** 1 = Monday ... 7 = Sunday. Used by DAILY and HOURLY. */
    val weekdays: Set<Int> = (1..7).toSet(),
    val image: String = "",
    val crop: Boolean = false,
    val vibrate: Boolean = true,
    val sound: Boolean = true,
    /** Phone ringtone URI. Empty means the default alarm sound. */
    val ringtoneUri: String = "",
    /** Copied audio file name. If set, it is used instead of ringtoneUri. */
    val audioFile: String = "",
    val soundName: String = "Default alarm sound",
)

object Schedule {
    /** First trigger strictly after [afterMillis], or null if there is none. */
    fun next(r: Reminder, afterMillis: Long, zone: ZoneId): Long? {
        if (r.repeat == Repeat.ONCE) {
            val date = runCatching { LocalDate.parse(r.date) }.getOrNull() ?: return null
            return millis(date, r.startMinute, zone).takeIf { it > afterMillis }
        }
        val today = Instant.ofEpochMilli(afterMillis).atZone(zone).toLocalDate()
        // Start at yesterday: an hourly window may cross midnight.
        for (offset in -1L..8L) {
            val day = today.plusDays(offset)
            if (day.dayOfWeek.value !in r.weekdays) continue
            val found = minutesInWindow(r)
                .map { millis(day, it, zone) }
                .filter { it > afterMillis }
                .minOrNull()
            if (found != null) return found
        }
        return null
    }

    /** Minutes after the window's first midnight. Values >= 1440 are on the next day. */
    fun minutesInWindow(r: Reminder): List<Int> {
        if (r.repeat != Repeat.HOURLY) return listOf(r.startMinute)
        val end = if (r.endMinute > r.startMinute) r.endMinute else r.endMinute + 1440
        return (r.startMinute..end step r.everyHours.coerceIn(1, 23) * 60).toList()
    }

    private fun millis(day: LocalDate, minute: Int, zone: ZoneId): Long =
        day.plusDays((minute / 1440).toLong())
            .atTime(minute % 1440 / 60, minute % 60)
            .atZone(zone) // a time skipped by daylight saving moves forward
            .toInstant()
            .toEpochMilli()
}
