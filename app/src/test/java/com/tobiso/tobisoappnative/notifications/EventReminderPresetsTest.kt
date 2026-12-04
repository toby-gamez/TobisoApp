package com.tobiso.tobisoappnative.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class EventReminderPresetsTest {

    private fun at(y: Int, m: Int, d: Int, h: Int = 0, min: Int = 0): Long =
        Calendar.getInstance().apply { clear(); set(y, m - 1, d, h, min) }.timeInMillis

    @Test
    fun `timed event far ahead offers every preset`() {
        val start = at(2026, 12, 18, 8, 0)
        val presets = reminderPresets(start, allDay = false, now = at(2026, 12, 3, 12))
        assertEquals(listOf("week", "two_days", "day_before", "morning", "hour"), presets.map { it.key })
        assertEquals(at(2026, 12, 17, 18), presets.first { it.key == "day_before" }.triggerAt)
        assertEquals(at(2026, 12, 18, 7), presets.first { it.key == "morning" }.triggerAt)
        assertEquals(at(2026, 12, 18, 7), presets.first { it.key == "hour" }.triggerAt)
    }

    @Test
    fun `past presets are dropped`() {
        val start = at(2026, 12, 4, 10)
        val presets = reminderPresets(start, allDay = false, now = at(2026, 12, 3, 20))
        assertEquals(listOf("morning", "hour"), presets.map { it.key })
    }

    @Test
    fun `all-day event has no hour-before preset`() {
        val presets = reminderPresets(at(2026, 12, 20), allDay = true, now = at(2026, 12, 3))
        assertTrue(presets.none { it.key == "hour" })
        assertTrue(presets.any { it.key == "morning" })
    }

    @Test
    fun `event starting before 7 has no morning preset`() {
        val presets = reminderPresets(at(2026, 12, 20, 6, 30), allDay = false, now = at(2026, 12, 3))
        assertTrue(presets.none { it.key == "morning" })
    }

    @Test
    fun `describes event time relative to now`() {
        val now = at(2026, 12, 3, 18)
        assertEquals("Zítra v 8:00", describeEventTime(at(2026, 12, 4, 8), allDay = false, now = now))
        assertEquals("Dnes (celý den)", describeEventTime(at(2026, 12, 3), allDay = true, now = now))
        assertTrue(describeEventTime(at(2026, 12, 6), allDay = true, now = now).startsWith("Za 3 dny, "))
        assertEquals("Už proběhlo", describeEventTime(at(2026, 12, 1), allDay = true, now = now))
    }
}
