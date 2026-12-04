package com.tobiso.tobisoappnative.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class TimetableTest {

    private val json = Json { ignoreUnknownKeys = true }

    /** Shape of `GET api/timetable` (System.Text.Json, camelCase, enums as strings, computed props included). */
    private val sample = """
        {"classCode":"3B","hours":[{"caption":"1","begin":"08:00:00","end":"08:45:00"}],
         "days":[
          {"date":"2026-12-07T00:00:00","dayOff":false,"dayOffName":null,"lessons":[
            {"start":"2026-12-07T08:00:00","end":"2026-12-07T08:45:00","subjectAbbrev":"ANJ","subjectName":"Angličtina",
             "teacher":"Nováková","room":"12","group":"1","theme":null,"change":"Substitution","changeInfo":"Suplování",
             "hourCaption":"1","groupFullName":"1 - 1. skupina","groupCodes":["1"]},
            {"start":"2026-12-07T08:00:00","end":"2026-12-07T08:45:00","subjectAbbrev":"NEJ","subjectName":"Němčina",
             "teacher":"Svoboda","room":"14","group":"2","theme":null,"change":"None","changeInfo":null,
             "hourCaption":"1","groupFullName":"2 - 2. skupina","groupCodes":["2"]},
            {"start":"2026-12-07T09:00:00","end":"2026-12-07T09:45:00","subjectAbbrev":"PRA","subjectName":"Praxe",
             "teacher":null,"room":null,"group":"D1","theme":null,"change":"Cancelled","changeInfo":"Neprobíhá",
             "hourCaption":"2","groupFullName":"D1 - 1. skupina PRA","groupCodes":["D1"]},
            {"start":"2026-12-07T09:00:00","end":"2026-12-07T09:45:00","subjectAbbrev":"PRA","subjectName":"Praxe",
             "teacher":null,"room":null,"group":"D2","theme":null,"change":"None","changeInfo":null,
             "hourCaption":"2","groupFullName":"D2 - 2. skupina PRA","groupCodes":["D2"]},
            {"start":"2026-12-07T10:00:00","end":"2026-12-07T10:45:00","subjectAbbrev":"MAT","subjectName":"Matematika",
             "teacher":"Dvořák","room":"3","group":null,"theme":"Zlomky","change":"None","changeInfo":null,
             "hourCaption":"3","groupFullName":null,"groupCodes":[]}]},
          {"date":"2026-12-08T00:00:00","dayOff":true,"dayOffName":"Ředitelské volno","lessons":[]},
          {"date":"2026-12-12T00:00:00","dayOff":false,"dayOffName":null,"lessons":[]}],
         "lessons":[]}
    """.trimIndent()

    private fun data() = json.decodeFromString(TimetableWeekData.serializer(), sample)

    @Test
    fun `server json deserializes`() {
        val d = data()
        assertEquals("3B", d.classCode)
        assertEquals(LocalTime.of(8, 0), d.hours[0].beginTime)
        assertEquals(LocalDate.of(2026, 12, 7), d.days[0].localDate)
        val first = d.days[0].lessons[0]
        assertEquals(TimetableChange.Substitution, first.changeKind)
        assertEquals(listOf("1"), first.groupCodes)
        assertEquals(TimetableChange.Cancelled, d.days[0].lessons[2].changeKind)
        assertTrue(d.days[0].lessons[2].changeKind.isGone)
        assertTrue(d.days[1].dayOff)
        assertEquals(TimetableChange.None, TimetableChange.parse("nonsense"))
    }

    @Test
    fun `groups sharing a slot form families with readable names`() {
        val families = TimetableGroups.families(data())
        assertEquals(2, families.size)
        assertEquals("Skupina", families[0].label)
        assertEquals(listOf("1", "2"), families[0].groups.map { it.code })
        assertEquals("Skupina PRA", families[1].label)
        assertEquals(listOf("1. skupina PRA", "2. skupina PRA"), families[1].groups.map { it.name })
    }

    @Test
    fun `picking a group hides the other groups of its family only`() {
        val d = data()
        val families = TimetableGroups.families(d)
        val mine = TimetableGroups.pick(emptySet(), families[0], "2")
        val shown = d.days[0].lessons.filter { TimetableGroups.visible(it, mine, families) }.map { it.subjectAbbrev }
        assertEquals(listOf("NEJ", "PRA", "PRA", "MAT"), shown)
        // Picking another group of the same family replaces it; picking it again clears it.
        assertEquals(setOf("1"), TimetableGroups.pick(mine, families[0], "1"))
        assertEquals(emptySet<String>(), TimetableGroups.pick(mine, families[0], "2"))
        assertNull(TimetableGroups.label(d.days[0].lessons[1], mine))
        assertEquals("sk. D1", TimetableGroups.label(d.days[0].lessons[2], mine))
    }

    @Test
    fun `tobiso group names are matched to bakalari groups`() {
        val families = TimetableGroups.families(data())
        assertEquals(setOf("1", "D2"), TimetableGroups.guess(families, listOf("Skupina 1", "2. skupina PRA")))
    }

    @Test
    fun `weekend days without lessons are not shown`() {
        val days = TimetableGroups.shownDays(data())
        assertEquals(2, days.size)
        assertFalse(days.any { it.localDate == LocalDate.of(2026, 12, 12) })
    }

    @Test
    fun `duty week swapped flag deserializes and defaults to false`() {
        val w = json.decodeFromString(DutyWeek.serializer(), """{"id":1,"weekStart":"2026-12-07","kind":"Regular","pair":null,"swapped":true}""")
        assertTrue(w.swapped)
        assertFalse(json.decodeFromString(DutyWeek.serializer(), """{"id":2,"weekStart":"2026-12-14"}""").swapped)
    }
}
