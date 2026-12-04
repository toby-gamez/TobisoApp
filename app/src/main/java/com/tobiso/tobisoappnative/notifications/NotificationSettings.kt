package com.tobiso.tobisoappnative.notifications

import android.content.Context

/** The automatic notifications the user can switch off or move to another time. */
enum class NotificationKind(
    val title: String,
    val description: String,
    val defaultHour: Int,
    val defaultMinute: Int,
    /** False for notifications that are not tied to a time of day (the pet is checked every few hours). */
    val hasTime: Boolean = true
) {
    TODAY_EVENTS("Ranní přehled dne", "Volno, testy a úkoly na dnešek", 6, 30),
    TOMORROW_EVENTS("Večerní přehled zítřka", "Co tě čeká zítra ve škole", 18, 0),
    STUDY("Připomínka učení", "Když ses ten den ještě neučil/a", 17, 0),
    STUDY_CRITICAL("Naléhavá připomínka učení", "Poslední výzva, aby ti neutekla řada", 20, 0),
    PET("Péče o zvířátko", "Když má tvé zvířátko hlad nebo žízeň", 0, 0, hasTime = false)
}

data class NotificationSetting(val enabled: Boolean, val hour: Int, val minute: Int)

/** Everything the notification settings screen edits. */
data class NotificationSettings(
    val items: Map<NotificationKind, NotificationSetting>,
    /** Whether the daily digests also announce plain school days ("Dnes jdeš do školy"). */
    val schoolDayDigest: Boolean
) {
    operator fun get(kind: NotificationKind): NotificationSetting = items.getValue(kind)
}

/** Persists [NotificationSettings] in SharedPreferences; defaults match the times used before settings existed. */
object NotificationPrefs {
    private const val PREFS = "notification_prefs"
    private const val KEY_SCHOOL_DAY = "school_day_digest"

    fun load(context: Context): NotificationSettings {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val items = NotificationKind.entries.associateWith { kind ->
            NotificationSetting(
                enabled = p.getBoolean("${kind.name}_enabled", true),
                hour = p.getInt("${kind.name}_hour", kind.defaultHour),
                minute = p.getInt("${kind.name}_minute", kind.defaultMinute)
            )
        }
        return NotificationSettings(items, p.getBoolean(KEY_SCHOOL_DAY, true))
    }

    fun save(context: Context, settings: NotificationSettings) {
        val editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        settings.items.forEach { (kind, s) ->
            editor.putBoolean("${kind.name}_enabled", s.enabled)
            editor.putInt("${kind.name}_hour", s.hour)
            editor.putInt("${kind.name}_minute", s.minute)
        }
        editor.putBoolean(KEY_SCHOOL_DAY, settings.schoolDayDigest)
        editor.apply()
    }

    fun isEnabled(context: Context, kind: NotificationKind): Boolean = load(context)[kind].enabled
}
