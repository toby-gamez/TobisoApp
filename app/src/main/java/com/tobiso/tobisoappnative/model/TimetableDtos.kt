package com.tobiso.tobisoappnative.model

import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * `GET timetable?classId=&week=actual|next`: one week of a class's public Bakaláři timetable, as the web
 * calendar's "Rozvrh" view shows it (Tobiso.Web.Api/Services/TimetableService).
 */
@Serializable
data class TimetableWeekData(
    val classCode: String = "",
    val hours: List<TimetableHour> = emptyList(),
    val days: List<TimetableDay> = emptyList(),
    /** The permanent ("stálý") timetable: days carry only the weekday, dates are nominal; no changes. */
    val isPermanent: Boolean = false
) {
    val lessons: List<TimetableLesson> get() = days.flatMap { it.lessons }
}

/** A numbered lesson slot of the school day; [begin]/[end] are "HH:mm:ss". */
@Serializable
data class TimetableHour(val caption: String = "", val begin: String = "", val end: String = "") {
    val beginTime: LocalTime? get() = parseTime(begin)
    val endTime: LocalTime? get() = parseTime(end)
}

@Serializable
data class TimetableDay(
    /** ISO date-time of the day's midnight. */
    val date: String = "",
    val dayOff: Boolean = false,
    val dayOffName: String? = null,
    val lessons: List<TimetableLesson> = emptyList(),
    /** School events from Bakaláři ("sportovní akce"); empty from an older server. */
    val events: List<TimetableDayEvent> = emptyList()
) {
    val localDate: LocalDate? get() = runCatching { LocalDate.parse(date.take(10)) }.getOrNull()
}

/** A school event the class attends instead of (or besides) lessons. */
@Serializable
data class TimetableDayEvent(val name: String = "", val shortName: String = "", val start: String = "", val end: String = "") {
    val startTime: LocalDateTime? get() = parseDateTime(start)
    val endTime: LocalDateTime? get() = parseDateTime(end)

    fun overlaps(slot: TimetableGroups.Slot): Boolean {
        val s = startTime?.toLocalTime() ?: return false
        val e = endTime?.toLocalTime() ?: return false
        return s < slot.end && e > slot.begin
    }
}

/** How a lesson differs from the permanent timetable. */
enum class TimetableChange(val label: String) {
    None(""), Substitution("Suplování"), Added("Přesun"), Changed("Změna"), Removed("Odpadá"), Cancelled("Neprobíhá");

    val isGone: Boolean get() = this == Removed || this == Cancelled

    companion object {
        fun parse(raw: String?): TimetableChange =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
                ?: raw?.toIntOrNull()?.let { entries.getOrNull(it) }
                ?: None
    }
}

@Serializable
data class TimetableLesson(
    val start: String = "",
    val end: String = "",
    val subjectAbbrev: String = "",
    val subjectName: String = "",
    val teacher: String? = null,
    val room: String? = null,
    /** Group codes, comma separated ("1", "D2"); null when the whole class attends. */
    val group: String? = null,
    val theme: String? = null,
    @Serializable(with = LenientStringSerializer::class) val change: String = "None",
    val changeInfo: String? = null,
    val hourCaption: String? = null,
    val groupFullName: String? = null,
    /** "L" / "S" for permanent-timetable lessons that alternate by week (comma separated when several). */
    val cycle: String? = null
) {
    val cycleName: String? get() = when (cycle) { null -> null; "L" -> "lichý týden"; "S" -> "sudý týden"; else -> cycle }
    val changeKind: TimetableChange get() = TimetableChange.parse(change)
    val startTime: LocalDateTime? get() = parseDateTime(start)
    val endTime: LocalDateTime? get() = parseDateTime(end)
    val groupCodes: List<String> get() = group?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
    val title: String get() = subjectAbbrev.ifEmpty { "Hodina" }
}

private fun parseTime(s: String): LocalTime? = runCatching { LocalTime.parse(s.take(8)) }.getOrNull()
private fun parseDateTime(s: String): LocalDateTime? = runCatching { LocalDateTime.parse(s.take(19)) }.getOrNull()

enum class TimetableWeekKind(val apiValue: String, val label: String) {
    Actual("actual", "Tento týden"), Next("next", "Příští"), Permanent("permanent", "Stálý")
}

/**
 * The web calendar's group handling, ported from Calendar.razor: Bakaláři split a class several independent
 * ways at once (languages "1"/"2", practice "D1"/"D2"/"D3"). Groups that ever share a lesson slot are
 * alternatives of one family; the student picks at most one per family and lessons of the other groups hide.
 */
object TimetableGroups {
    data class Option(val code: String, val name: String)
    data class Family(val label: String, val groups: List<Option>)

    fun families(data: TimetableWeekData): List<Family> {
        val lessons = data.lessons
        val codes = lessons.flatMap { it.groupCodes }.distinct()
        val parent = codes.associateWith { it }.toMutableMap()
        fun find(c: String): String {
            var x = c
            while (parent[x] != x) x = parent[x]!!
            parent[c] = x
            return x
        }
        lessons.groupBy { it.start }.values.forEach { slot ->
            val inSlot = slot.flatMap { it.groupCodes }.distinct()
            inSlot.drop(1).forEach { parent[find(it)] = find(inSlot[0]) }
        }

        val names = mutableMapOf<String, String>()
        lessons.filter { it.groupFullName != null }.forEach { l ->
            l.groupCodes.zip(l.groupFullName!!.split(',').map { it.trim() }).forEach { (c, n) -> names.putIfAbsent(c, n) }
        }
        // "D1 - 1. skupina PRA" -> "1. skupina PRA"
        fun nameOf(c: String): String {
            val n = names[c] ?: return c
            val i = n.indexOf(" - ")
            return if (i >= 0) n.substring(i + 3) else n
        }

        val suffixRegex = Regex("""skupin[ay]?\s+(\S.*)$""", RegexOption.IGNORE_CASE)
        return codes.groupBy { find(it) }.values
            .filter { it.size > 1 }
            .map { g ->
                val groups = g.sortedWith(compareBy<String> { it.length }.thenBy { it }).map { Option(it, nameOf(it)) }
                val suffix = groups.firstNotNullOfOrNull { suffixRegex.find(it.name)?.groupValues?.get(1) }
                Family(if (suffix != null) "Skupina $suffix" else "Skupina", groups)
            }
            .sortedBy { it.label.length }
    }

    /** "1" ~ "Skupina 1" ~ "1. skupina"; "D2" ~ "2. skupina PRA". */
    fun sameGroup(tobisoName: String, option: Option): Boolean {
        fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }
        val n = norm(tobisoName)
        return n == norm(option.code) || n == norm(option.name) || n.replace("skupina", "") == norm(option.code)
    }

    /** First guess of the student's groups from their Tobiso class groups (one per family). */
    fun guess(families: List<Family>, tobisoGroups: List<String>): Set<String> {
        val picked = mutableSetOf<String>()
        tobisoGroups.forEach { g ->
            val match = families.flatMap { it.groups }.firstOrNull { sameGroup(g, it) } ?: return@forEach
            val family = families.first { f -> f.groups.any { it.code == match.code } }
            if (family.groups.none { it.code in picked }) picked += match.code
        }
        return picked
    }

    /** Toggles [code] in its [family]: picking it drops the family's other group, picking it again clears it. */
    fun pick(mine: Set<String>, family: Family, code: String): Set<String> {
        val was = code in mine
        val rest = mine.filterNot { c -> family.groups.any { it.code == c } }.toSet()
        return if (was) rest else rest + code
    }

    /** A lesson of another group of a family where the student picked theirs is hidden. */
    fun visible(lesson: TimetableLesson, mine: Set<String>, families: List<Family>): Boolean =
        lesson.groupCodes.all { c -> visibleCode(c, mine, families) }

    /** The family [code] belongs to, if the timetable splits the class that way. */
    fun familyOf(code: String, families: List<Family>): Family? =
        families.firstOrNull { f -> f.groups.any { it.code == code } }

    /** Group [code] is shown unless the student picked another group of its family. */
    fun visibleCode(code: String, mine: Set<String>, families: List<Family>): Boolean =
        code in mine || familyOf(code, families)?.groups?.none { it.code in mine } ?: true

    /** Group label on a card only where it still tells something. */
    fun label(lesson: TimetableLesson, mine: Set<String>): String? {
        val shown = lesson.groupCodes.filter { it !in mine }
        return if (shown.isEmpty()) null else "sk. " + shown.joinToString(", ")
    }

    /** Parses a saved choice ("1,D2"); "" means "chose no group" (not null, so nothing is guessed). */
    fun parseCodes(raw: String?): Set<String>? = raw?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet()

    /** Cancelled/moved lessons of a slot are shown on the lesson that took their place ("místo X"). */
    fun replacedBy(lesson: TimetableLesson, sameSlot: List<TimetableLesson>): List<TimetableLesson> =
        if (lesson.changeKind.isGone) emptyList()
        else sameSlot.filter { it.changeKind.isGone }.takeIf { sameSlot.lastOrNull { l -> !l.changeKind.isGone } === lesson }.orEmpty()

    /** "Změny v rozvrhu": every visible changed lesson of the week, in time order. */
    fun changes(data: TimetableWeekData, mine: Set<String>, families: List<Family>): List<TimetableLesson> =
        if (data.isPermanent) emptyList()
        else data.lessons.filter { it.changeKind != TimetableChange.None && visible(it, mine, families) }.sortedBy { it.start }

    /** A lesson period: one column of the timetable grid. */
    data class Slot(val caption: String, val begin: LocalTime, val end: LocalTime)

    /**
     * The lesson periods of the week (web Calendar.razor `Slots`): from the first to the last one used by
     * [lessons] or a school event, free periods in between included; lessons off the bell schedule still get a column.
     */
    fun slots(data: TimetableWeekData, lessons: List<TimetableLesson>): List<Slot> {
        val events = data.days.flatMap { it.events }
        val eventStarts = data.hours.mapNotNull { h ->
            val b = h.beginTime ?: return@mapNotNull null
            val e = h.endTime ?: return@mapNotNull null
            b.takeIf { events.any { it.overlaps(Slot(h.caption, b, e)) } }
        }
        val starts = lessons.mapNotNull { it.startTime?.toLocalTime() }.toSet() + eventStarts
        if (starts.isEmpty()) return emptyList()
        val min = starts.min()
        val max = starts.max()
        val slots = data.hours.mapNotNull { h ->
            val b = h.beginTime ?: return@mapNotNull null
            val e = h.endTime ?: return@mapNotNull null
            if (b < min || b > max) null else Slot(h.caption, b, e)
        }.toMutableList()
        lessons.filter { l -> val b = l.startTime?.toLocalTime(); b != null && slots.none { it.begin == b } }
            .distinctBy { it.startTime!!.toLocalTime() }
            .forEach { l -> slots += Slot(l.hourCaption.orEmpty(), l.startTime!!.toLocalTime(), l.endTime?.toLocalTime() ?: l.startTime!!.toLocalTime()) }
        return slots.sortedBy { it.begin }
    }

    /** Days shown: weekdays, plus a weekend day only when it has lessons. */
    fun shownDays(data: TimetableWeekData): List<TimetableDay> = data.days.filter { d ->
        val dow = d.localDate?.dayOfWeek
        (dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY) || d.lessons.isNotEmpty()
    }
}

/**
 * Calendar events inside the timetable (web Calendar.razor "Události v hodinách"): an event with a time
 * (e.g. a test the admin picked from the timetable) goes into the lessons it overlaps; all-day ones stay
 * in the day's header.
 */
object TimetableEvents {
    private fun Event.start(zone: java.time.ZoneId): LocalDateTime =
        LocalDateTime.ofInstant(getStartDateSafe().toInstant(), zone)

    private fun Event.end(zone: java.time.ZoneId): LocalDateTime {
        val s = start(zone)
        val e = endDate?.let { LocalDateTime.ofInstant(it.toInstant(), zone) }
        return if (e != null && e.isAfter(s)) e else s.plusMinutes(1)
    }

    private fun Event.isDayOff() = type.equals("DayOff", ignoreCase = true)

    fun isTimed(e: Event, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): Boolean =
        !e.isAllDaySafe() && e.start(zone).toLocalTime() != LocalTime.MIDNIGHT

    /** Timed events overlapping [start]..[end]. */
    fun during(events: List<Event>, start: LocalDateTime, end: LocalDateTime, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): List<Event> =
        events.filter { !it.isDayOff() && isTimed(it, zone) && it.start(zone) < end && it.end(zone) > start }
            .sortedBy { it.start(zone) }

    /**
     * One event drawn across neighbouring periods [first]..[first]+[count]-1; [lane] stacks overlapping ones.
     * Holds either a calendar [event] or a [school] event from Bakaláři.
     */
    data class Span(val event: Event?, val first: Int, val count: Int, val lane: Int, val school: TimetableDayEvent? = null)

    /**
     * Timed events of [day] that cover two or more [slots] (e.g. a test over a double lesson): drawn once across
     * them instead of once per lesson (web Calendar.razor `EventSpans`). [school] events take the first lanes and
     * are drawn even over a single period.
     */
    fun spans(
        events: List<Event>,
        day: LocalDate,
        slots: List<TimetableGroups.Slot>,
        zone: java.time.ZoneId = java.time.ZoneId.systemDefault(),
        school: List<TimetableDayEvent> = emptyList()
    ): List<Span> {
        val spans = mutableListOf<Span>()
        val laneEnds = mutableListOf<Int>()
        fun add(event: Event?, schoolEvent: TimetableDayEvent?, first: Int, last: Int) {
            var lane = laneEnds.indexOfFirst { it < first }
            if (lane < 0) { lane = laneEnds.size; laneEnds += last } else laneEnds[lane] = last
            spans += Span(event, first, last - first + 1, lane, schoolEvent)
        }
        school.forEach { s ->
            val hit = slots.indices.filter { s.overlaps(slots[it]) }
            if (hit.isNotEmpty()) add(null, s, hit.first(), hit.last())
        }
        events.filter { !it.isDayOff() && isTimed(it, zone) }.sortedBy { it.start(zone) }.forEach { e ->
            val hit = slots.indices.filter { i -> during(listOf(e), day.atTime(slots[i].begin), day.atTime(slots[i].end), zone).isNotEmpty() }
            if (hit.size >= 2) add(e, null, hit.first(), hit.last())
        }
        return spans
    }

    /** A cancelled or moved lesson under a school event is not shown; the event stands there instead. */
    fun hidden(day: TimetableDay, lesson: TimetableLesson): Boolean {
        val s = lesson.startTime ?: return false
        val e = lesson.endTime ?: return false
        return lesson.changeKind.isGone && day.events.any { ev ->
            val from = ev.startTime
            val to = ev.endTime
            from != null && to != null && from < e && to > s
        }
    }

    /**
     * The school event spans drawn like a holiday: no lesson of [shown], calendar event or other span is left
     * in their periods.
     */
    fun blocks(
        spans: List<Span>,
        shown: List<TimetableLesson>,
        events: List<Event>,
        day: LocalDate,
        slots: List<TimetableGroups.Slot>,
        zone: java.time.ZoneId = java.time.ZoneId.systemDefault()
    ): List<Span> = spans.filter { sp ->
        val periods = slots.subList(sp.first, sp.first + sp.count)
        sp.school != null &&
            shown.none { l -> !l.changeKind.isGone && periods.any { it.begin == l.startTime?.toLocalTime() } } &&
            during(events, day.atTime(periods.first().begin), day.atTime(periods.last().end), zone).isEmpty() &&
            spans.none { it !== sp && it.first < sp.first + sp.count && sp.first < it.first + it.count }
    }

    /**
     * The timetable group a group event is for ("Skupina 1" -> "1"); null for events of the whole class (or
     * anyone) and for groups the timetable doesn't know.
     */
    fun groupCode(e: Event, families: List<TimetableGroups.Family>): String? {
        val name = e.groupName?.takeIf { it.isNotBlank() } ?: return null
        return families.flatMap { it.groups }.firstOrNull { TimetableGroups.sameGroup(name, it) }?.code
    }

    /** Drops events of another group of a family where the student picked theirs (group 2 doesn't see group 1's test). */
    fun forMyGroups(events: List<Event>, mine: Set<String>, families: List<TimetableGroups.Family>): List<Event> =
        events.filter { e -> groupCode(e, families)?.let { TimetableGroups.visibleCode(it, mine, families) } ?: true }

    /** A group event belongs in lessons of its group or of the whole class, not in a lesson of another group of its family. */
    fun belongsTo(e: Event, lesson: TimetableLesson, families: List<TimetableGroups.Family>): Boolean {
        val c = groupCode(e, families) ?: return true
        if (c in lesson.groupCodes) return true
        val family = TimetableGroups.familyOf(c, families) ?: return true
        return lesson.groupCodes.none { code -> family.groups.any { it.code == code } }
    }

    /**
     * Splits a period's events among its lesson cards: a group event goes onto its group's lesson (so with no
     * group picked, group 1's test sits on group 1's card, not group 2's); the rest onto the last card.
     */
    fun assign(events: List<Event>, lessons: List<TimetableLesson>, families: List<TimetableGroups.Family>): List<List<Event>> {
        val out = lessons.map { mutableListOf<Event>() }
        if (lessons.isEmpty()) return out
        events.forEach { e ->
            val c = groupCode(e, families)
            val i = if (c == null) -1 else lessons.indexOfFirst { c in it.groupCodes }
            out[if (i >= 0) i else lessons.lastIndex] += e
        }
        return out
    }

    /** The day's events for its header: everything but timed events that fall into one of the [lessons]. */
    fun forHeader(events: List<Event>, lessons: List<TimetableLesson>, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): List<Event> =
        events.filter { e ->
            !e.isDayOff() && !(isTimed(e, zone) && lessons.any { l ->
                val s = l.startTime; val en = l.endTime
                s != null && en != null && during(listOf(e), s, en, zone).isNotEmpty()
            })
        }
}
