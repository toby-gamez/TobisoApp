package com.tobiso.tobisoappnative.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Date

class TimetableExtrasTest {

    private val utc: ZoneId = ZoneOffset.UTC
    private fun at(h: Int, m: Int = 0) = Date.from(LocalDateTime.of(2026, 12, 7, h, m).toInstant(ZoneOffset.UTC))
    private fun lesson(start: String, abbrev: String, change: String = "None", group: String? = null) =
        TimetableLesson("2026-12-07T$start:00", "2026-12-07T" + start.take(2).toInt().plus(0).let { "%02d:45".format(it) } + ":00",
            subjectAbbrev = abbrev, change = change, group = group)

    @Test
    fun `permanent week and cycles deserialize`() {
        val d = Json { ignoreUnknownKeys = true }.decodeFromString(
            TimetableWeekData.serializer(),
            """{"classCode":"3B","isPermanent":true,"days":[{"date":"2026-12-07T00:00:00","lessons":[
               {"start":"2026-12-07T08:00:00","end":"2026-12-07T08:45:00","subjectAbbrev":"FYZ","change":"None","cycle":"L","cycleName":"lichý týden"}]}]}"""
        )
        assertTrue(d.isPermanent)
        assertEquals("L", d.lessons[0].cycle)
        assertEquals("lichý týden", d.lessons[0].cycleName)
        assertEquals("sudý týden", TimetableLesson(cycle = "S").cycleName)
        assertEquals("permanent", TimetableWeekKind.Permanent.apiValue)
    }

    @Test
    fun `saved codes keep an empty choice apart from never chosen`() {
        assertNull(TimetableGroups.parseCodes(null))
        assertEquals(emptySet<String>(), TimetableGroups.parseCodes(""))
        assertEquals(setOf("1", "D2"), TimetableGroups.parseCodes("1, D2"))
    }

    @Test
    fun `cancelled lessons hang on the last active lesson of the slot`() {
        val gone = lesson("08:00", "CHE", "Removed")
        val subst = lesson("08:00", "MAT", "Added")
        val slot = listOf(subst, gone)
        assertEquals(listOf(gone), TimetableGroups.replacedBy(subst, slot))
        assertEquals(emptyList<TimetableLesson>(), TimetableGroups.replacedBy(gone, slot))
    }

    @Test
    fun `changes list is sorted, filtered by group and empty for the permanent timetable`() {
        val data = TimetableWeekData(days = listOf(TimetableDay("2026-12-07T00:00:00", lessons = listOf(
            lesson("10:00", "ANJ", "Substitution"),
            lesson("08:00", "CHE", "Removed"),
            lesson("09:00", "NEJ", "Cancelled", group = "2"),
            lesson("09:00", "ANJ", group = "1"),
            lesson("11:00", "MAT")
        ))))
        val families = TimetableGroups.families(data)
        assertEquals(listOf("CHE", "NEJ", "ANJ"), TimetableGroups.changes(data, emptySet(), families).map { it.subjectAbbrev })
        assertEquals(listOf("CHE", "ANJ"), TimetableGroups.changes(data, setOf("1"), families).map { it.subjectAbbrev })
        assertTrue(TimetableGroups.changes(data.copy(isPermanent = true), emptySet(), families).isEmpty())
    }

    @Test
    fun `timed events go into overlapping lessons, the rest into the day header`() {
        val test = Event(1, "Písemka", startDate = at(8, 10), endDate = at(8, 40))
        val allDay = Event(2, "Výlet", startDate = at(0), isAllDay = true)
        val midnight = Event(3, "Bez času", startDate = at(0))
        val afternoon = Event(4, "Kroužek", startDate = at(15), endDate = at(16))
        val dayOff = Event(5, "Volno", startDate = at(9), type = "DayOff")
        val all = listOf(test, allDay, midnight, afternoon, dayOff)
        val math = lesson("08:00", "MAT")

        assertEquals(listOf(test), TimetableEvents.during(all, math.startTime!!, math.endTime!!, utc))
        assertEquals(listOf(allDay, midnight, afternoon), TimetableEvents.forHeader(all, listOf(math), utc))
    }

    private val bell = listOf(
        TimetableHour("1", "08:00:00", "08:45:00"),
        TimetableHour("2", "08:55:00", "09:40:00"),
        TimetableHour("3", "10:00:00", "10:45:00"),
        TimetableHour("4", "10:55:00", "11:40:00")
    )

    @Test
    fun `grid columns run from the first to the last used period, gaps and off-schedule lessons included`() {
        val lessons = listOf(lesson("08:00", "MAT"), lesson("10:00", "CHE"), lesson("14:00", "TV").copy(hourCaption = "8"))
        val slots = TimetableGroups.slots(TimetableWeekData(hours = bell), lessons)
        assertEquals(listOf("1", "2", "3", "4", "8"), slots.map { it.caption })
        assertTrue(TimetableGroups.slots(TimetableWeekData(hours = bell), emptyList()).isEmpty())
        // Only periods inside the used range.
        assertEquals(listOf("2", "3"), TimetableGroups.slots(TimetableWeekData(hours = bell), listOf(lesson("08:55", "A"), lesson("10:00", "B"))).map { it.caption })
    }

    @Test
    fun `an event over neighbouring periods becomes one span, overlapping ones stack in lanes`() {
        val slots = TimetableGroups.slots(TimetableWeekData(hours = bell), listOf(lesson("08:00", "A"), lesson("10:55", "B")))
        val day = java.time.LocalDate.of(2026, 12, 7)
        val double = Event(1, "Test", startDate = at(8, 0), endDate = at(9, 40))
        val overlap = Event(2, "Exkurze", startDate = at(8, 55), endDate = at(11, 40))
        val single = Event(3, "Písemka", startDate = at(10, 0), endDate = at(10, 30))
        val spans = TimetableEvents.spans(listOf(double, overlap, single), day, slots, utc)
        assertEquals(2, spans.size)
        assertEquals(TimetableEvents.Span(double, 0, 2, 0), spans[0])
        assertEquals(TimetableEvents.Span(overlap, 1, 3, 1), spans[1])
    }
}
