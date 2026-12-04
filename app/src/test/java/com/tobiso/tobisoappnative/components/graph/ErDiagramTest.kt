package com.tobiso.tobisoappnative.components.graph

import com.tobiso.tobisoappnative.components.ContentElement
import com.tobiso.tobisoappnative.components.parseContentToElements
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ErDiagramTest {

    private val school = """
        title: Školní databáze
        entity(id: zak): Žák
        - id_zaka: INT PK
        - jmeno: VARCHAR(50)
        - id_tridy: INT FK
        entity(id: trida): Třída
        - id_tridy: INT PK
        - nazev
        zak 0..N -- 1 trida (patří do)
    """.trimIndent()

    @Test
    fun `parses entities, attributes with keys and a labelled relationship`() {
        val d = ErParser.parse(school)
        assertEquals("Školní databáze", d.title)
        assertEquals(listOf("Žák", "Třída"), d.entities.map { it.name })
        val zak = d.entities[0]
        assertEquals(3, zak.attrs.size)
        assertTrue(zak.attrs[0].pk)
        assertEquals("INT", zak.attrs[0].type)
        assertEquals("VARCHAR(50)", zak.attrs[1].type)
        assertTrue(zak.attrs[2].fk)
        assertNull(d.entities[1].attrs[1].type)
        val r = d.rels.single()
        assertEquals(0, r.from); assertEquals(1, r.to)
        assertEquals(ErCard(0, true), r.fromCard)
        assertEquals(ErCard(1, false), r.toCard)
        assertEquals("patří do", r.label)
        assertFalse(r.dashed)
        assertTrue(d.warnings.isEmpty())
    }

    @Test
    fun `mermaid style creates bare entities with crow's-foot cardinalities`() {
        val d = ErParser.parse("CUSTOMER ||--o{ ORDER : places\nORDER |o..|{ LINE_ITEM")
        assertEquals(listOf("CUSTOMER", "ORDER", "LINE ITEM"), d.entities.map { it.name })
        assertEquals(ErCard(1, false), d.rels[0].fromCard)
        assertEquals(ErCard(0, true), d.rels[0].toCard)
        assertEquals("places", d.rels[0].label)
        assertEquals(ErCard(0, false), d.rels[1].fromCard)
        assertEquals(ErCard(1, true), d.rels[1].toCard)
        assertTrue(d.rels[1].dashed)
    }

    @Test
    fun `numeric cardinalities`() {
        val d = ErDiagram()
        assertEquals(ErCard(1, false), ErParser.parseCard("1", d))
        assertEquals(ErCard(0, false), ErParser.parseCard("0..1", d))
        assertEquals(ErCard(1, true), ErParser.parseCard("1..N", d))
        assertEquals(ErCard(null, true), ErParser.parseCard("N", d))
        assertEquals(ErCard(null, true), ErParser.parseCard("*", d))
        assertNull(ErParser.parseCard("abc", d).also { assertEquals(1, d.warnings.size) })
    }

    @Test
    fun `stray attribute and duplicate id warn`() {
        val d = ErParser.parse("- osiřelý\nentity(id: a): A\nentity(id: a): B")
        assertEquals(1, d.entities.size)
        assertEquals(2, d.warnings.size)
    }

    @Test
    fun `layout puts related entities in neighbouring layers and routes between their facing sides`() {
        val d = ErParser.parse(school)
        val layout = ErLayouter.layout(d)
        val (zak, trida) = d.entities
        assertEquals(0, zak.layer); assertEquals(1, trida.layer)
        val route = layout.routes.single()
        assertTrue(abs(route.first().x - (zak.x + zak.w / 2)) < 0.01)
        assertTrue(abs(route.last().x - (trida.x - trida.w / 2)) < 0.01)
        assertTrue(layout.width > zak.w + trida.w)
    }

    @Test
    fun `self relationship and cycles still get routes`() {
        val d = ErParser.parse("a 1 -- N b\nb 1 -- N c\nc 1 -- N a\nzam 0..1 -- N zam (vede)")
        val layout = ErLayouter.layout(d)
        assertTrue(layout.routes.all { it.size >= 2 })
        assertTrue(d.rels.last().back)
    }

    @Test
    fun `er block in an article becomes its own element`() {
        val text = "Úvod\n\n[er1]\n$school\n[/er1]\n\nKonec"
        val er = parseContentToElements(text, isOffline = false, posts = emptyList()).filterIsInstance<ContentElement.Er>()
        assertEquals(1, er.size)
        assertTrue(er[0].source.contains("entity(id: zak): Žák"))
    }
}
