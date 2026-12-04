package com.tobiso.tobisoappnative.notifications

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.tobiso.tobisoappnative.model.Event
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

/** A reminder the user set on a calendar event. Kept on the device only. */
@Serializable
data class EventReminder(
    val id: String,
    val eventId: Int,
    val eventTitle: String,
    val eventType: String? = null,
    val eventStart: Long,
    val eventAllDay: Boolean,
    val triggerAt: Long
)

/** A ready-made reminder time offered in the event detail. */
data class ReminderPreset(val key: String, val label: String, val triggerAt: Long)

private fun atTime(base: Long, daysBefore: Int, hour: Int, minute: Int = 0): Long =
    Calendar.getInstance().apply {
        timeInMillis = base
        add(Calendar.DAY_OF_MONTH, -daysBefore)
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

/** Reminder presets for an event starting at [eventStart]; only those still in the future are returned. */
fun reminderPresets(eventStart: Long, allDay: Boolean, now: Long): List<ReminderPreset> {
    val presets = buildList {
        add(ReminderPreset("week", "Týden předem (18:00)", atTime(eventStart, 7, 18)))
        add(ReminderPreset("two_days", "2 dny předem (18:00)", atTime(eventStart, 2, 18)))
        add(ReminderPreset("day_before", "Den předem (18:00)", atTime(eventStart, 1, 18)))
        val morning = atTime(eventStart, 0, 7)
        if (allDay || morning < eventStart) add(ReminderPreset("morning", "V den události (7:00)", morning))
        if (!allDay) add(ReminderPreset("hour", "Hodinu předem", eventStart - TimeUnit.HOURS.toMillis(1)))
    }
    return presets.filter { it.triggerAt > now }
}

private fun startOfDay(t: Long): Long = atTime(t, 0, 0)

/** "Dnes v 8:00", "Zítra (celý den)", "Za 3 dny, pátek 5. 12. v 8:00" … relative to [now]. */
fun describeEventTime(eventStart: Long, allDay: Boolean, now: Long): String {
    // Rounded, so a DST day of 23 or 25 hours still counts as one day.
    val days = Math.round((startOfDay(eventStart) - startOfDay(now)) / TimeUnit.DAYS.toMillis(1).toDouble()).toInt()
    val time = if (allDay) " (celý den)" else " v " + SimpleDateFormat("H:mm", Locale.getDefault()).format(eventStart)
    return when {
        days < 0 -> "Už proběhlo"
        days == 0 -> if (!allDay && eventStart <= now) "Právě probíhá" else "Dnes$time"
        days == 1 -> "Zítra$time"
        else -> {
            val date = SimpleDateFormat("EEEE d. M.", Locale.forLanguageTag("cs")).format(eventStart)
            "Za $days ${plural(days, "den", "dny", "dní")}, $date$time"
        }
    }
}

/** Single source of the user's reminders: persisted as JSON in SharedPreferences, delivered by [EventReminderWorker]. */
object EventReminderManager {
    private const val PREFS = "event_reminders"
    private const val KEY = "reminders"
    private const val TAG = "event_reminder"
    /** Keep a missed reminder this long so a late WorkManager run can still show it. */
    private val STALE_AFTER = TimeUnit.HOURS.toMillis(12)

    private val json = Json { ignoreUnknownKeys = true }
    private val _reminders = MutableStateFlow<List<EventReminder>>(emptyList())
    val reminders: StateFlow<List<EventReminder>> = _reminders.asStateFlow()
    @Volatile private var loaded = false

    fun initialize(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            val list = raw?.let { runCatching { json.decodeFromString<List<EventReminder>>(it) }.getOrNull() }.orEmpty()
            val now = System.currentTimeMillis()
            _reminders.value = list.filter { it.triggerAt > now - STALE_AFTER }.sortedBy { it.triggerAt }
            loaded = true
            if (_reminders.value.size != list.size) persist(context)
        }
    }

    fun forEvent(eventId: Int): List<EventReminder> = _reminders.value.filter { it.eventId == eventId }

    fun get(context: Context, id: String): EventReminder? {
        initialize(context)
        return _reminders.value.firstOrNull { it.id == id }
    }

    fun add(context: Context, event: Event, triggerAt: Long): EventReminder? {
        initialize(context)
        if (triggerAt <= System.currentTimeMillis()) return null
        if (_reminders.value.any { it.eventId == event.id && it.triggerAt == triggerAt }) return null
        val reminder = EventReminder(
            id = UUID.randomUUID().toString(),
            eventId = event.id,
            eventTitle = event.getTitleSafe(),
            eventType = event.type,
            eventStart = event.getStartDateSafe().time,
            eventAllDay = event.isAllDaySafe(),
            triggerAt = triggerAt
        )
        _reminders.value = (_reminders.value + reminder).sortedBy { it.triggerAt }
        persist(context)
        schedule(context, reminder)
        return reminder
    }

    fun remove(context: Context, id: String) {
        initialize(context)
        _reminders.value = _reminders.value.filterNot { it.id == id }
        persist(context)
        WorkManager.getInstance(context).cancelUniqueWork(workName(id))
    }

    /** Called by the worker after it showed the reminder. */
    internal fun markDelivered(context: Context, id: String) {
        _reminders.value = _reminders.value.filterNot { it.id == id }
        persist(context)
    }

    private fun schedule(context: Context, reminder: EventReminder) {
        val delay = (reminder.triggerAt - System.currentTimeMillis()).coerceAtLeast(0)
        val request = OneTimeWorkRequestBuilder<EventReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(Data.Builder().putString(EventReminderWorker.KEY_ID, reminder.id).build())
            .addTag(TAG)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(workName(reminder.id), ExistingWorkPolicy.REPLACE, request)
        Timber.d("Event reminder ${reminder.id} for event ${reminder.eventId} in ${delay / 60000} min")
    }

    private fun workName(id: String) = "event_reminder_$id"

    private fun persist(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, json.encodeToString(_reminders.value))
            .apply()
    }
}
