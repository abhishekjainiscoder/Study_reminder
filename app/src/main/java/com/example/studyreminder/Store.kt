package com.example.studyreminder

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject

/**
 * Data lives in device-protected storage so alarms can be restored and can ring
 * after a reboot, before the first unlock.
 */
object Store {
    fun protectedContext(c: Context): Context = c.createDeviceProtectedStorageContext()

    private fun prefs(c: Context): SharedPreferences =
        protectedContext(c).getSharedPreferences("reminders", Context.MODE_PRIVATE)

    /** Saved reminders, without the test draft. */
    fun all(c: Context): List<Reminder> =
        allIncludingDraft(c).filter { it.id != TEST_ID }.sortedBy { it.startMinute }

    fun allIncludingDraft(c: Context): List<Reminder> =
        prefs(c).all.filterKeys { it.startsWith("r_") }.values
            .mapNotNull { runCatching { fromJson(it as String) }.getOrNull() }

    fun get(c: Context, id: Int): Reminder? =
        prefs(c).getString("r_$id", null)?.let { runCatching { fromJson(it) }.getOrNull() }

    fun put(c: Context, r: Reminder) {
        prefs(c).edit().putString("r_${r.id}", toJson(r)).commit()
    }

    fun delete(c: Context, id: Int) {
        prefs(c).edit().remove("r_$id").commit()
    }

    fun newId(c: Context): Int {
        val id = prefs(c).getInt("lastId", 0) + 1
        prefs(c).edit().putInt("lastId", id).commit()
        return id
    }

    /** When the alarm of this kind is due, or null. */
    fun time(c: Context, kind: String, id: Int): Long? =
        prefs(c).getLong("${kind}_$id", 0L).takeIf { it > 0 }

    fun setTime(c: Context, kind: String, id: Int, at: Long?) {
        val e = prefs(c).edit()
        if (at == null) e.remove("${kind}_$id") else e.putLong("${kind}_$id", at)
        e.commit()
    }

    fun toJson(r: Reminder): String = JSONObject()
        .put("id", r.id).put("title", r.title).put("message", r.message)
        .put("enabled", r.enabled).put("repeat", r.repeat.name).put("date", r.date)
        .put("start", r.startMinute).put("end", r.endMinute).put("every", r.everyHours)
        .put("days", r.weekdays.sorted().joinToString(","))
        .put("image", r.image).put("crop", r.crop)
        .put("vibrate", r.vibrate).put("sound", r.sound)
        .put("ringtone", r.ringtoneUri).put("audio", r.audioFile).put("soundName", r.soundName)
        .toString()

    fun fromJson(s: String): Reminder {
        val j = JSONObject(s)
        return Reminder(
            id = j.getInt("id"),
            title = j.getString("title"),
            message = j.getString("message"),
            enabled = j.getBoolean("enabled"),
            repeat = Repeat.valueOf(j.getString("repeat")),
            date = j.getString("date"),
            startMinute = j.getInt("start"),
            endMinute = j.getInt("end"),
            everyHours = j.getInt("every"),
            weekdays = j.getString("days").split(",").mapNotNull { it.toIntOrNull() }.toSet(),
            image = j.getString("image"),
            crop = j.getBoolean("crop"),
            vibrate = j.getBoolean("vibrate"),
            sound = j.getBoolean("sound"),
            ringtoneUri = j.getString("ringtone"),
            audioFile = j.getString("audio"),
            soundName = j.getString("soundName"),
        )
    }
}
