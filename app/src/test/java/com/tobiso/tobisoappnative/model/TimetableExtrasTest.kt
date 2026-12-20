package com.tobiso.tobisoappnative.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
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

    private val families = listOf(
        TimetableGroups.Family("Skupina", listOf(TimetableGroups.Option("1", "1"), TimetableGroups.Option("2", "2"))),
        TimetableGroups.Family("Skupina PRA", listOf(TimetableGroups.Option("D1", "1. skupina PRA"), TimetableGroups.Option("D2", "2. skupina PRA")))
    )
    private val g1Test = Event(10, "Písemka sk. 1", startDate = at(8, 10), endDate = at(8, 40), scope = "Group", groupId = 7, groupName = "Skupina 1")
    private val g2Test = Event(11, "Písemka sk. 2", startDate = at(8, 10), endDate = at(8, 40), scope = "Group", groupId = 8, groupName = "Skupina 2")
    private val classTest = Event(12, "Písemka třídy", startDate = at(8, 10), endDate = at(8, 40), scope = "Class")
    private val unknownGroup = Event(13, "Kroužek", startDate = at(8, 10), scope = "Group", groupName = "Robotika")

    @Test
    fun `group events map onto timetable groups`() {
        assertEquals("1", TimetableEvents.groupCode(g1Test, families))
        assertEquals("2", TimetableEvents.groupCode(g2Test, families))
        assertNull(TimetableEvents.groupCode(classTest, families))
        assertNull(TimetableEvents.groupCode(unknownGroup, families))
    }

    @Test
    fun `another group's events are hidden once the student picked a group`() {
        val all = listOf(g1Test, g2Test, classTest, unknownGroup)
        assertEquals(listOf(g2Test, classTest, unknownGroup), TimetableEvents.forMyGroups(all, setOf("2"), families))
        assertEquals(listOf(g1Test, classTest, unknownGroup), TimetableEvents.forMyGroups(all, setOf("1", "D2"), families))
        // No group picked in that family: everything stays.
        assertEquals(all, TimetableEvents.forMyGroups(all, emptySet(), families))
        assertEquals(all, TimetableEvents.forMyGroups(all, setOf("D1"), families))
    }

    @Test
    fun `a group event sits on its group's lesson, not on the other group's`() {
        val l1 = lesson("08:00", "AJ", group = "1")
        val l2 = lesson("08:00", "NJ", group = "2")
        val whole = lesson("08:00", "M")
        val practice = lesson("08:00", "PRA", group = "D1")
        assertTrue(TimetableEvents.belongsTo(g1Test, l1, families))
        assertTrue(!TimetableEvents.belongsTo(g1Test, l2, families))
        assertTrue(TimetableEvents.belongsTo(g1Test, whole, families))
        assertTrue(TimetableEvents.belongsTo(g1Test, practice, families))
        assertTrue(TimetableEvents.belongsTo(classTest, l2, families))

        val cards = TimetableEvents.assign(listOf(g1Test, g2Test, classTest), listOf(l1, l2), families)
        assertEquals(listOf(listOf(g1Test), listOf(g2Test, classTest)), cards)
        assertEquals(listOf(listOf(g1Test, classTest)), TimetableEvents.assign(listOf(g1Test, classTest), listOf(whole), families))
    }

    @Test
    fun `school events get their periods and the first lane, even over a single one`() {
        val hours = listOf(TimetableHour("1", "08:00:00", "08:45:00"), TimetableHour("2", "08:50:00", "09:35:00"))
        val one = TimetableDayEvent("kultura", "kult", "2026-12-22T08:50:00", "2026-12-22T09:35:00")
        val data = TimetableWeekData(hours = hours, days = listOf(TimetableDay("2026-12-22T00:00:00", events = listOf(one))))

        val periods = TimetableGroups.slots(data, emptyList())

        assertEquals(listOf("2"), periods.map { it.caption })
        assertEquals(
            listOf(TimetableEvents.Span(null, 0, 1, 0, one)),
            TimetableEvents.spans(emptyList(), LocalDate.of(2026, 12, 22), periods, school = listOf(one))
        )
    }

    @Test
    fun `cancelled lessons under a school event give way to a holiday-like block`() {
        val event = TimetableDayEvent("kultura", "kult", "2026-12-22T08:00:00", "2026-12-22T09:35:00")
        val day = TimetableDay("2026-12-22T00:00:00", events = listOf(event))
        val gone = TimetableLesson("2026-12-22T08:00:00", "2026-12-22T08:45:00", change = "Removed")
        val held = TimetableLesson("2026-12-22T08:50:00", "2026-12-22T09:35:00")
        val periods = listOf(
            TimetableGroups.Slot("1", LocalTime.of(8, 0), LocalTime.of(8, 45)),
            TimetableGroups.Slot("2", LocalTime.of(8, 50), LocalTime.of(9, 35))
        )
        val date = LocalDate.of(2026, 12, 22)
        val spans = TimetableEvents.spans(emptyList(), date, periods, school = day.events)

        assertTrue(TimetableEvents.hidden(day, gone))
        assertTrue(!TimetableEvents.hidden(day, held))
        assertEquals(spans, TimetableEvents.blocks(spans, emptyList(), emptyList(), date, periods))
        assertTrue(TimetableEvents.blocks(spans, listOf(held), emptyList(), date, periods).isEmpty())
    }
}
