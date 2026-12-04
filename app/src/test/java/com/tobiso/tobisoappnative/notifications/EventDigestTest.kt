package com.tobiso.tobisoappnative.notifications

import com.tobiso.tobisoappnative.model.Event
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class EventDigestTest {

    private fun event(title: String, type: String?, allDay: Boolean = true) =
        Event(id = title.hashCode(), title = title, type = type, isAllDay = allDay, startDate = Date(0), endDate = Date(0))

    private val fixedTime: (Date) -> String = { "8:00" }

    @Test
    fun `a test is not announced as a day off`() {
        val d = buildEventDigest(listOf(event("Test z MAT", "Test")), DigestDay.TODAY, formatTime = fixedTime)!!
        assertEquals("Dnes píšeš test 📝", d.title)
        assertFalse(d.title.contains("volno"))
        assertTrue(d.content.contains("Test z MAT"))
        assertFalse(d.content.contains("volno"))
    }

    @Test
    fun `day off is announced as volno`() {
        val d = buildEventDigest(listOf(event("Podzimní prázdniny", "DayOff")), DigestDay.TOMORROW, formatTime = fixedTime)!!
        assertEquals("Zítra máš volno! 🎉", d.title)
        assertEquals("Podzimní prázdniny", d.content)
    }

    @Test
    fun `numeric DayOff type counts as volno`() {
        val d = buildEventDigest(listOf(event("Ředitelské volno", "0")), DigestDay.TODAY, formatTime = fixedTime)!!
        assertEquals("Dnes máš volno! 🎉", d.title)
    }

    @Test
    fun `day off with other events lists them separately`() {
        val d = buildEventDigest(
            listOf(event("Prázdniny", "DayOff"), event("Narozeniny", "Other")),
            DigestDay.TODAY, formatTime = fixedTime
        )!!
        assertEquals("Dnes máš volno! 🎉", d.title)
        assertEquals("Prázdniny\nNavíc:\n📅 Narozeniny", d.content)
    }

    @Test
    fun `tests take priority over homework in the title, all are listed`() {
        val d = buildEventDigest(
            listOf(event("Úkol z ČJ", "Homework"), event("Test z MAT", "Test", allDay = false), event("Test z FY", "Test")),
            DigestDay.TOMORROW, formatTime = fixedTime
        )!!
        assertEquals("Zítra píšeš 2 testy 📝", d.title)
        assertEquals("📚 Úkol z ČJ\n📝 Test z MAT (8:00)\n📝 Test z FY\nNezapomeň se připravit!", d.content)
    }

    @Test
    fun `homework only`() {
        val d = buildEventDigest(listOf(event("Sloh", "Homework")), DigestDay.TODAY, formatTime = fixedTime)!!
        assertEquals("Dnes odevzdáváš úkol 📚", d.title)
        assertEquals("📚 Sloh\nNezapomeň ho odevzdat!", d.content)
    }

    @Test
    fun `single other event uses its title`() {
        val d = buildEventDigest(listOf(event("Výlet do ZOO", null)), DigestDay.TODAY, formatTime = fixedTime)!!
        assertEquals("Dnes: Výlet do ZOO 📅", d.title)
    }

    @Test
    fun `many events are shortened`() {
        val events = (1..5).map { event("Akce $it", "Other") }
        val d = buildEventDigest(events, DigestDay.TODAY, formatTime = fixedTime)!!
        assertEquals("Dnes tě čekají 5 událostí 📅", d.title)
        assertEquals("📅 Akce 1\n📅 Akce 2\na další 3 události", d.content)
    }

    @Test
    fun `no events gives school day text or nothing when disabled`() {
        assertEquals("Dnes jdeš do školy 📚", buildEventDigest(emptyList(), DigestDay.TODAY)!!.title)
        assertNull(buildEventDigest(emptyList(), DigestDay.TOMORROW, includeSchoolDay = false))
    }
}
