package com.tobiso.tobisoappnative.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date

class FormatEventWhenTest {

    private fun at(year: Int, month: Int, day: Int, hour: Int = 0, minute: Int = 0): Date =
        Calendar.getInstance().apply { clear(); set(year, month - 1, day, hour, minute) }.time

    @Test
    fun `same-day timed event shows the date once and a time range`() {
        val (date, time) = formatEventWhen(at(2026, 12, 7, 8, 0), at(2026, 12, 7, 9, 30), allDay = false)
        assertTrue(date, date.endsWith("7. prosince 2026"))
        assertTrue(date, date.first().isUpperCase())
        assertEquals("8:00 – 9:30", time)
    }

    @Test
    fun `event with no duration shows a single time`() {
        val (_, time) = formatEventWhen(at(2026, 12, 7, 14, 5), at(2026, 12, 7, 14, 5), allDay = false)
        assertEquals("14:05", time)
    }

    @Test
    fun `single all-day event says Cely den`() {
        val (date, time) = formatEventWhen(at(2026, 12, 7), at(2026, 12, 7, 23, 59), allDay = true)
        assertTrue(date, date.endsWith("7. prosince 2026"))
        assertEquals("Celý den", time)
    }

    @Test
    fun `multi-day all-day event shows a date range without repeating the year`() {
        val (date, time) = formatEventWhen(at(2026, 12, 21), at(2026, 12, 23, 23, 59), allDay = true)
        assertEquals("21. prosince – 23. prosince 2026", date)
        assertEquals("Celodenní", time)
    }

    @Test
    fun `range across years keeps both years`() {
        val (date, _) = formatEventWhen(at(2026, 12, 30), at(2027, 1, 2), allDay = true)
        assertEquals("30. prosince 2026 – 2. ledna 2027", date)
    }

    @Test
    fun `multi-day timed event shows start and end times`() {
        val (date, time) = formatEventWhen(at(2026, 12, 7, 8, 0), at(2026, 12, 8, 12, 0), allDay = false)
        assertEquals("7. prosince – 8. prosince 2026", date)
        assertEquals("od 8:00 do 12:00", time)
    }
}
