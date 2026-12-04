package com.tobiso.tobisoappnative.notifications

import com.tobiso.tobisoappnative.model.Event
import com.tobiso.tobisoappnative.model.EventType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Which day a daily calendar digest is about. */
enum class DigestDay { TODAY, TOMORROW }

/** Title and body of one calendar digest notification. */
data class EventDigest(val title: String, val content: String)

/**
 * Builds the text of the daily calendar notification from the events of one day.
 *
 * Only events of type [EventType.DayOff] make the day free; a test, homework or any other
 * event is announced as what it is (a test day is not a day off). Returns null when the day
 * has no events and [includeSchoolDay] is false, so the caller can stay silent.
 */
fun buildEventDigest(
    events: List<Event>,
    day: DigestDay,
    includeSchoolDay: Boolean = true,
    formatTime: (Date) -> String = { SimpleDateFormat("HH:mm", Locale.getDefault()).format(it) }
): EventDigest? {
    val dayWord = if (day == DigestDay.TODAY) "Dnes" else "Zítra"

    if (events.isEmpty()) {
        if (!includeSchoolDay) return null
        return if (day == DigestDay.TODAY) {
            EventDigest("Dnes jdeš do školy 📚", "Hodně štěstí a užij si den ve škole!")
        } else {
            EventDigest("Zítra jdeš do školy 📚", "Připrav si věci a nezapomeň na úkoly!")
        }
    }

    val dayOff = events.filter { it.eventType == EventType.DayOff }
    val others = events.filter { it.eventType != EventType.DayOff }

    if (dayOff.isNotEmpty()) {
        val title = "$dayWord máš volno! 🎉"
        val reason = dayOff.joinToString(", ") { it.getTitleSafe() }
        val content = if (others.isEmpty()) reason else reason + "\nNavíc:\n" + eventLines(others, formatTime)
        return EventDigest(title, content)
    }

    val tests = others.filter { it.eventType == EventType.Test }
    val homework = others.filter { it.eventType == EventType.Homework }

    val title = when {
        tests.size == 1 -> "$dayWord píšeš test 📝"
        tests.size > 1 -> "$dayWord píšeš ${tests.size} ${plural(tests.size, "test", "testy", "testů")} 📝"
        homework.size == 1 -> "$dayWord odevzdáváš úkol 📚"
        homework.size > 1 -> "$dayWord odevzdáváš ${homework.size} ${plural(homework.size, "úkol", "úkoly", "úkolů")} 📚"
        others.size == 1 -> "$dayWord: ${others.first().getTitleSafe()} 📅"
        else -> "$dayWord tě čekají ${others.size} ${plural(others.size, "událost", "události", "událostí")} 📅"
    }

    val hint = when {
        tests.isNotEmpty() && day == DigestDay.TOMORROW -> "Nezapomeň se připravit!"
        tests.isNotEmpty() -> "Hodně štěstí!"
        homework.isNotEmpty() && day == DigestDay.TOMORROW -> "Máš úkol hotový?"
        homework.isNotEmpty() -> "Nezapomeň ho odevzdat!"
        else -> null
    }

    val content = eventLines(others, formatTime) + (hint?.let { "\n$it" } ?: "")
    return EventDigest(title, content)
}

private const val MAX_LINES = 3

private fun eventLines(events: List<Event>, formatTime: (Date) -> String): String {
    val shown = if (events.size > MAX_LINES) events.take(MAX_LINES - 1) else events
    val lines = shown.map { event ->
        val time = if (event.isAllDaySafe() || event.startDate == null) "" else " (${formatTime(event.getStartDateSafe())})"
        "${typeEmoji(event.eventType)} ${event.getTitleSafe()}$time"
    }
    val rest = events.size - shown.size
    return if (rest > 0) {
        (lines + "a ${plural(rest, "další událost", "další $rest události", "dalších $rest událostí")}").joinToString("\n")
    } else {
        lines.joinToString("\n")
    }
}

internal fun typeEmoji(type: EventType?): String = when (type) {
    EventType.Test -> "📝"
    EventType.Homework -> "📚"
    EventType.DayOff -> "🎉"
    else -> "📅"
}

/** Czech plural: 1 → [one], 2–4 → [few], otherwise [many]. */
internal fun plural(n: Int, one: String, few: String, many: String): String = when (n) {
    1 -> one
    in 2..4 -> few
    else -> many
}
