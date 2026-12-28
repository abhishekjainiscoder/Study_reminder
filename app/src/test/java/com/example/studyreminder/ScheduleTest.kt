package com.example.studyreminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class ScheduleTest {
    private val india = ZoneId.of("Asia/Kolkata")

    private fun ms(text: String, zone: ZoneId = india) =
        LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    private fun next(r: Reminder, after: String, zone: ZoneId = india) =
        Schedule.next(r, ms(after, zone), zone)

    // 2026-12-28 is a Monday.
    private val hourly = Reminder(repeat = Repeat.HOURLY, startMinute = 9 * 60, endMinute = 17 * 60, everyHours = 2)

    @Test fun onceInFutureAndPast() {
        val r = Reminder(repeat = Repeat.ONCE, date = "2026-12-28", startMinute = 600)
        assertEquals(ms("2026-12-28T10:00"), next(r, "2026-12-28T09:59"))
        assertNull(next(r, "2026-12-28T10:00"))
    }

    @Test fun dailyOnlyOnChosenDays() {
        val r = Reminder(startMinute = 600, weekdays = setOf(1, 3))
        assertEquals(ms("2026-12-30T10:00"), next(r, "2026-12-28T10:00"))
        assertEquals(ms("2027-01-04T10:00"), next(r, "2026-12-30T10:00"))
    }

    @Test fun singleWeekdayWrapsAWeek() {
        val r = Reminder(startMinute = 600, weekdays = setOf(1))
        assertEquals(ms("2027-01-04T10:00"), next(r, "2026-12-28T10:00"))
    }

    @Test fun hourlyInsideAndAfterWindow() {
        assertEquals(ms("2026-12-28T09:00"), next(hourly, "2026-12-28T06:00"))
        assertEquals(ms("2026-12-28T13:00"), next(hourly, "2026-12-28T11:00"))
        assertEquals(ms("2026-12-28T17:00"), next(hourly, "2026-12-28T15:00"))
        assertEquals(ms("2026-12-29T09:00"), next(hourly, "2026-12-28T17:00"))
    }

    @Test fun hourlyStopsBeforeUnevenEnd() {
        val r = hourly.copy(endMinute = 16 * 60)
        assertEquals(ms("2026-12-29T09:00"), next(r, "2026-12-28T15:00"))
    }

    @Test fun hourlyAcrossMidnightBelongsToStartDay() {
        val r = hourly.copy(startMinute = 22 * 60, endMinute = 2 * 60, weekdays = setOf(1))
        assertEquals(ms("2026-12-29T00:00"), next(r, "2026-12-28T22:00"))
        assertEquals(ms("2026-12-29T02:00"), next(r, "2026-12-29T00:00"))
        assertEquals(ms("2027-01-04T22:00"), next(r, "2026-12-29T02:00"))
    }

    @Test fun keepsWallClockTimeInAnotherZone() {
        val ny = ZoneId.of("America/New_York")
        val r = Reminder(startMinute = 600)
        assertEquals(ms("2026-12-28T10:00", ny), next(r, "2026-12-28T01:00", ny))
    }

    @Test fun timeSkippedByDaylightSavingMovesForward() {
        val ny = ZoneId.of("America/New_York")
        val r = Reminder(startMinute = 150) // 02:30 does not exist on 2027-03-14
        assertEquals(ms("2027-03-14T03:30", ny), next(r, "2027-03-14T00:00", ny))
    }
}
