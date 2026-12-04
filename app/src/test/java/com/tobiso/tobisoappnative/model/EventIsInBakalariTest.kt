package com.tobiso.tobisoappnative.model

import com.tobiso.tobisoappnative.components.buildStudentEventRequest
import com.tobiso.tobisoappnative.db.entity.toDomain
import com.tobiso.tobisoappnative.db.entity.toEntity
import com.tobiso.tobisoappnative.screens.eventMetaLine
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class EventIsInBakalariTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `flag parses and defaults to false for older servers`() {
        assertTrue(json.decodeFromString<Event>("""{"id":1,"isInBakalari":true}""").isInBakalari)
        assertFalse(json.decodeFromString<Event>("""{"id":1}""").isInBakalari)
    }

    @Test
    fun `flag survives the offline cache`() {
        assertTrue(Event(id = 1, isInBakalari = true).toEntity().toDomain().isInBakalari)
    }

    @Test
    fun `student request sends the flag`() {
        val r = buildStudentEventRequest("Test", "", Date(), Date(), EventType.Test, EventScope.Personal, null, isInBakalari = true)
        assertTrue(r.isInBakalari)
        assertTrue(json.encodeToString(r).contains("\"isInBakalari\":true"))
    }

    @Test
    fun `meta line tags it, even on a plain global event`() {
        assertEquals("Test · V Bakalářích · Osobní", eventMetaLine(Event(id = 1, type = "Test", scope = "Personal", isInBakalari = true)))
        assertEquals("Volno · V Bakalářích", eventMetaLine(Event(id = 1, type = "DayOff", scope = "Global", isInBakalari = true)))
        assertNull(eventMetaLine(Event(id = 1, type = "DayOff", scope = "Global")))
    }
}
