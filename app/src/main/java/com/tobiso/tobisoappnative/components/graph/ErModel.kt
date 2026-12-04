package com.tobiso.tobisoappnative.components.graph

import com.tobiso.tobisoappnative.components.graph.DiagramSupport.lineRegex
import com.tobiso.tobisoappnative.components.graph.DiagramSupport.normalize
import kotlin.math.max
import kotlin.math.min

/**
 * Port of the web's `[erN]…[/erN]` ER diagram blocks (Tobiso.Web.Shared/Graphs/ErRenderer), crow's-foot notation:
 * ```
 * [er1]
 * title: Školní databáze
 * entity(id: zak): Žák
 * - id_zaka: INT PK
 * - id_tridy: INT FK
 * entity(id: trida): Třída
 * - id_tridy: INT PK
 * zak 0..N -- 1 trida (patří do)
 * [/er1]
 * ```
 * Parsing and the layered layout follow the web; line routing is a simpler orthogonal version
 * (no hover-linking of keys, which needs a pointer). Pure Kotlin; drawing lives in `ErView.kt`.
 */

/** [min]: 0, 1 or null (not stated); [many]: false = at most one. */
data class ErCard(val min: Int?, val many: Boolean)

class ErAttr(val name: String, val type: String?, val pk: Boolean, val fk: Boolean, val uq: Boolean) {
    val keys: String get() = listOfNotNull("PK".takeIf { pk }, "FK".takeIf { fk }, "UQ".takeIf { uq }).joinToString(" ")
}

class ErEntity(val id: String, val name: String, val color: String?) {
    val attrs = mutableListOf<ErAttr>()
    var w = 0.0; var h = 0.0; var keyColW = 0.0
    var m = 0.0; var c = 0.0      // size along the main (layer) / cross axis
    var cm = 0.0; var cc = 0.0    // centre along main / cross axis
    var layer = 0
    /** Screen centre, filled in by [ErLayouter.layout]. */
    var x = 0.0; var y = 0.0
}

class ErRel(val from: Int, val to: Int, val fromCard: ErCard?, val toCard: ErCard?, val label: String?, val dashed: Boolean) {
    var back = false
}

class ErDiagram {
    var title: String? = null
    var down = false
    var showTypes = true
    val entities = mutableListOf<ErEntity>()
    val rels = mutableListOf<ErRel>()
    val notes = mutableListOf<String>()
    val warnings = mutableListOf<String>()
}

class ErLayout(
    val minX: Double, val minY: Double, val width: Double, val height: Double,
    /** One orthogonal polyline per [ErDiagram.rels] entry, from the `from` entity to the `to` entity, in screen space. */
    val routes: List<List<FcPoint>>,
)

object ErParser {
    /** `[er1] … [/er1]` (or `[er-name]`) on their own lines; the closing tag must repeat the name. */
    val blockRegex = Regex(
        """^[ \t]*\[(er(?:\d+|-[\w-]+)?)][ \t]*\r?\n(.*?)^[ \t]*\[/\1][ \t]*\r?$""",
        setOf(RegexOption.MULTILINE, RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )

    private const val ID = """[\p{L}\p{N}_]+"""
    private const val CARD = """[|}{oO0-9NnMm.*]+"""
    private val relRegex = Regex(
        """^($ID)(?:\s+($CARD))?\s*(--|\.\.)\s*(?:($CARD)\s+)?($ID)(?:\s*\(([^)]*)\)|\s*:\s*(.*))?\s*$"""
    )
    private val numericCardRegex = Regex("""^(?:(\d+)\.\.)?(\d+|N|M|\*)$""")
    private val fkRefRegex = Regex("""^FK\(([\p{L}\p{N}_]+)(?:\.([\p{L}\p{N}_]+))?\)$""", RegexOption.IGNORE_CASE)
    private val entityKeys = setOf("entity", "entita", "tabulka", "table")
    private val keyMarkers = setOf("PK", "FK", "UQ", "UK")

    fun parseCard(token: String?, d: ErDiagram): ErCard? {
        if (token.isNullOrBlank()) return null
        val t = token.trim()
        if (t.all { it in "|oO{}" }) {
            val zero = t.contains('o') || t.contains('O')
            if (t.contains('{') || t.contains('}')) return ErCard(if (zero) 0 else if (t.contains('|')) 1 else null, true)
            return ErCard(if (zero) 0 else 1, false)
        }
        val m = numericCardRegex.matchEntire(t.uppercase())
        if (m != null) {
            val maxNum = m.groupValues[2].toIntOrNull()
            val many = !(maxNum != null && maxNum <= 1)
            val min = when {
                m.groupValues[1].isNotEmpty() -> if (m.groupValues[1].toInt() == 0) 0 else 1
                !many -> if (maxNum == 0) 0 else 1
                else -> null
            }
            return ErCard(min, many)
        }
        d.warnings += "Neznámá kardinalita „$t“ (použij 1, 0..1, 1..N nebo 0..N)."
        return null
    }

    private fun parseAttr(text: String): ErAttr? {
        val tokens = text.trim().split(' ', '\t', ',').filter { it.isNotEmpty() }.toMutableList()
        var pk = false; var fk = false; var uq = false
        while (tokens.isNotEmpty()) {
            val last = tokens.last()
            if (fkRefRegex.matches(last)) { fk = true; tokens.removeAt(tokens.size - 1); continue }
            when (last.uppercase()) {
                !in keyMarkers -> break
                "PK" -> pk = true
                "FK" -> fk = true
                else -> uq = true
            }
            tokens.removeAt(tokens.size - 1)
        }
        val rest = tokens.joinToString(" ")
        val colon = rest.indexOf(':')
        val name = (if (colon < 0) rest else rest.substring(0, colon)).trim()
        val type = if (colon >= 0) rest.substring(colon + 1).trim().ifEmpty { null } else null
        return if (name.isEmpty()) null else ErAttr(name, type, pk, fk, uq)
    }

    fun parse(body: String): ErDiagram {
        val d = ErDiagram()
        val ids = HashMap<String, Int>()
        data class Pending(val from: String, val to: String, val fc: ErCard?, val tc: ErCard?, val label: String?, val dashed: Boolean)
        val pending = ArrayList<Pending>()
        var current: ErEntity? = null

        fun addEntity(id: String, name: String, color: String?): Int {
            ids[normalize(id)] = d.entities.size
            d.entities += ErEntity(id, name, color)
            return d.entities.size - 1
        }

        for (rawLine in body.split('\n')) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("//")) continue

            if ((line[0] == '-' || line[0] == '•') && !line.startsWith("--")) {
                val cur = current
                if (cur == null) {
                    d.warnings += "Atribut „${line.substring(1).trim()}“ nepatří k žádné entitě (napiš ho pod řádek entity)."
                    continue
                }
                parseAttr(line.substring(1))?.let { cur.attrs += it }
                continue
            }

            val rm = relRegex.matchEntire(line)
            if (rm != null) {
                // 1 from, 2 its cardinality, 3 separator, 4 to's cardinality, 5 to, 6 "(label)", 7 ": label"
                val g = rm.groups
                val label = (g[6]?.value ?: g[7]?.value ?: "").trim().trim('"').trim()
                pending += Pending(
                    g[1]!!.value, g[5]!!.value,
                    parseCard(g[2]?.value, d), parseCard(g[4]?.value, d),
                    label.ifEmpty { null }, g[3]!!.value == ".."
                )
                continue
            }

            val lm = lineRegex.matchEntire(line)
            if (lm == null) {
                if (line.contains("--")) d.warnings += "Vztahu „$line“ nerozumím (tvar: a 1 -- 0..N b (popisek))."
                continue
            }
            val key = normalize(lm.groupValues[1])
            val value = lm.groupValues[3].trim()
            val args = DiagramSupport.parseArgs(lm.groups[2]?.value)

            when {
                key == "title" || key == "nazev" || key == "nadpis" -> if (value.isNotEmpty()) d.title = value
                key == "note" || key == "poznamka" -> if (value.isNotEmpty()) d.notes += value
                key == "types" || key == "typy" || key == "typ" ->
                    d.showTypes = normalize(value) !in setOf("off", "ne", "no", "false", "0", "skryt")
                key == "direction" || key == "smer" ->
                    d.down = normalize(value) in setOf("down", "dolu", "svisle", "vertical", "tb", "td")
                key in entityKeys -> {
                    if (value.isEmpty()) {
                        d.warnings += "Entita bez názvu je ignorována."
                        current = null
                        continue
                    }
                    val id = args["id"] ?: args[""] ?: value.replace(Regex("""\s+"""), "_")
                    if (ids.containsKey(normalize(id))) {
                        d.warnings += "Id „$id“ je použité vícekrát, druhá entita je ignorována."
                        current = null
                        continue
                    }
                    var color: String? = null
                    (args["color"] ?: args["barva"])?.let { token ->
                        val c = DiagramSupport.color(token)
                        if (!c.known) d.warnings += "Neznámá barva „$token“." else color = c.hex
                    }
                    current = d.entities[addEntity(id, value, color)]
                }
            }
        }

        // Entities only named in a relationship are created bare (Mermaid style: A ||--o{ B).
        for (p in pending) {
            val fi = ids[normalize(p.from)] ?: addEntity(p.from, p.from.replace('_', ' '), null)
            val ti = ids[normalize(p.to)] ?: addEntity(p.to, p.to.replace('_', ' '), null)
            d.rels += ErRel(fi, ti, p.fc, p.tc, p.label, p.dashed)
        }
        return d
    }
}

object ErLayouter {
    const val CHAR_W = 7.4; const val NAME_CHAR_W = 8.4; const val TYPE_CHAR_W = 6.7; const val KEY_CHAR_W = 7.2
    const val HEADER_H = 34.0; const val ROW_H = 22.0; const val PAD_X = 12.0; const val BODY_PAD = 5.0
    private const val INK_PAD = 16.0
    const val END_CLEAR = 34.0

    fun labelW(label: String) = label.length * 6.8 + 12

    private fun measure(e: ErEntity, down: Boolean, showTypes: Boolean) {
        val keyLen = e.attrs.maxOfOrNull { it.keys.length } ?: 0
        e.keyColW = if (keyLen > 0) keyLen * KEY_CHAR_W + 8 else 0.0
        val rowW = e.attrs.maxOfOrNull {
            PAD_X * 2 + e.keyColW + it.name.length * CHAR_W + (if (showTypes && it.type != null) 18 + it.type.length * TYPE_CHAR_W else 0.0)
        } ?: 0.0
        e.w = max(max(e.name.length * NAME_CHAR_W + PAD_X * 2 + 8, rowW), 120.0)
        e.h = if (e.attrs.isNotEmpty()) HEADER_H + e.attrs.size * ROW_H + BODY_PAD * 2 else 40.0
        e.m = if (down) e.h else e.w
        e.c = if (down) e.w else e.h
    }

    fun layout(d: ErDiagram): ErLayout {
        val n = d.entities.size
        d.entities.forEach { measure(it, d.down, d.showTypes) }

        val outs = List(n) { mutableListOf<Int>() }
        val ins = List(n) { mutableListOf<Int>() }
        d.rels.forEachIndexed { ri, r ->
            if (r.from == r.to) { r.back = true; return@forEachIndexed }
            outs[r.from] += ri
            ins[r.to] += ri
        }

        // Relationships that would close a cycle are left out of the layering.
        val state = IntArray(n)
        fun dfs(u: Int) {
            state[u] = 1
            for (ri in outs[u]) {
                val r = d.rels[ri]
                if (state[r.to] == 1) r.back = true else if (state[r.to] == 0) dfs(r.to)
            }
            state[u] = 2
        }
        for (i in 0 until n) if (ins[i].isEmpty() && state[i] == 0) dfs(i)
        for (i in 0 until n) if (state[i] == 0) dfs(i)

        for (pass in 0..n) {
            var changed = false
            for (r in d.rels) if (!r.back && d.entities[r.to].layer < d.entities[r.from].layer + 1) {
                d.entities[r.to].layer = d.entities[r.from].layer + 1
                changed = true
            }
            if (!changed) break
        }
        // Pull sources forward next to what they connect to.
        for (i in 0 until n) {
            if (ins[i].any { !d.rels[it].back }) continue
            val targets = outs[i].filter { !d.rels[it].back }.map { d.entities[d.rels[it].to].layer }
            if (targets.isNotEmpty()) d.entities[i].layer = targets.min() - 1
        }

        val layerCount = d.entities.maxOf { it.layer } + 1
        val layers = MutableList(layerCount) { mutableListOf<Int>() }
        for (i in 0 until n) layers[d.entities[i].layer] += i

        fun neighbours(node: Int, parents: Boolean): List<Int> =
            (if (parents) ins[node] else outs[node]).map { d.rels[it] }.filter { !it.back }.map { if (parents) it.from else it.to }

        val pos = DoubleArray(n)
        fun reindex() = layers.forEach { layer -> layer.forEachIndexed { k, i -> pos[i] = k.toDouble() } }
        reindex()
        for (sweep in 0 until 4) {
            val fwd = sweep % 2 == 0
            for (step in 1 until layerCount) {
                val l = if (fwd) step else layerCount - 1 - step
                val key = layers[l].associateWith { i -> neighbours(i, fwd).takeIf { it.isNotEmpty() }?.map { pos[it] }?.average() ?: pos[i] }
                layers[l] = layers[l].sortedBy { key[it] }.toMutableList()
                reindex()
            }
        }

        val crossGap = if (d.down) 48.0 else 40.0
        for (layer in layers) {
            val total = layer.sumOf { d.entities[it].c } + crossGap * (layer.size - 1)
            var cursor = -total / 2
            for (i in layer) {
                d.entities[i].cc = cursor + d.entities[i].c / 2
                cursor += d.entities[i].c + crossGap
            }
        }

        fun relax(l: Int, useParents: Boolean) {
            val list = layers[l]
            val desired = list.map { i -> neighbours(i, useParents).takeIf { it.isNotEmpty() }?.map { d.entities[it].cc }?.average() ?: d.entities[i].cc }
            val actual = DoubleArray(list.size)
            var prevEnd = Double.NEGATIVE_INFINITY
            list.forEachIndexed { k, i ->
                val node = d.entities[i]
                actual[k] = max(desired[k], prevEnd + crossGap + node.c / 2)
                prevEnd = actual[k] + node.c / 2
            }
            val shift = list.indices.map { desired[it] - actual[it] }.average()
            list.forEachIndexed { k, i -> d.entities[i].cc = actual[k] + shift }
        }
        repeat(3) {
            for (l in 1 until layerCount) relax(l, true)
            for (l in layerCount - 2 downTo 0) relax(l, false)
        }
        for (l in 1 until layerCount) relax(l, true)

        var m = 0.0
        for (l in 0 until layerCount) {
            val size = layers[l].maxOf { d.entities[it].m }
            layers[l].forEach { d.entities[it].cm = m + size / 2 }
            val crossing = d.rels.filter { !it.back && it.label != null && min(d.entities[it.from].layer, d.entities[it.to].layer) == l }
            var gap = if (d.down) 96.0 else 130.0
            if (!d.down && crossing.isNotEmpty()) gap = max(gap, crossing.maxOf { labelW(it.label!!) } + END_CLEAR * 2 + 8)
            m += size + gap
        }

        // Layout space (main, cross) -> screen (x, y).
        fun p(main: Double, cross: Double) = if (d.down) FcPoint(cross, main) else FcPoint(main, cross)
        d.entities.forEach { e -> p(e.cm, e.cc).let { e.x = it.x; e.y = it.y } }

        val routes = route(d, ::p)

        var minX = d.entities.minOf { it.x - it.w / 2 }; var maxX = d.entities.maxOf { it.x + it.w / 2 }
        var minY = d.entities.minOf { it.y - it.h / 2 }; var maxY = d.entities.maxOf { it.y + it.h / 2 }
        for (r in routes) for (pt in r) {
            minX = min(minX, pt.x - 10); maxX = max(maxX, pt.x + 10)
            minY = min(minY, pt.y - 10); maxY = max(maxY, pt.y + 10)
        }
        d.rels.forEachIndexed { i, r ->
            val label = r.label ?: return@forEachIndexed
            val (lx, ly) = labelAnchor(routes[i]) ?: return@forEachIndexed
            minX = min(minX, lx - labelW(label) / 2); maxX = max(maxX, lx + labelW(label) / 2)
            minY = min(minY, ly - 12); maxY = max(maxY, ly + 12)
        }
        return ErLayout(minX - INK_PAD, minY - INK_PAD, maxX - minX + INK_PAD * 2, maxY - minY + INK_PAD * 2, routes)
    }

    /** Centre of the longest segment: where a relationship's label chip sits. */
    fun labelAnchor(pts: List<FcPoint>): Pair<Double, Double>? {
        if (pts.size < 2) return null
        val i = (0 until pts.size - 1).maxBy { dist(pts[it], pts[it + 1]) }
        return (pts[i].x + pts[i + 1].x) / 2 to (pts[i].y + pts[i + 1].y) / 2
    }

    fun dist(a: FcPoint, b: FcPoint) = kotlin.math.hypot(a.x - b.x, a.y - b.y)

    /**
     * Orthogonal routes. Neighbouring layers: out of the facing sides, a bend in the middle of the gap.
     * Everything else (skipping layers, same layer, cycles) runs in a channel along the outside of the diagram;
     * a self-relationship is a small loop on the outer side. Ports are spread along each side.
     */
    private fun route(d: ErDiagram, p: (Double, Double) -> FcPoint): List<List<FcPoint>> {
        val crossMax = d.entities.maxOf { it.cc + it.c / 2 }
        val routes = MutableList(d.rels.size) { emptyList<FcPoint>() }

        // Ports: (entity, side) -> rel indices with the key (other end's cross position) they are sorted by.
        // side 0 = main start, 1 = main end, 2 = cross positive (outer channel side).
        data class PortReq(val rel: Int, val atFrom: Boolean, val key: Double)
        val ports = HashMap<Pair<Int, Int>, MutableList<PortReq>>()
        fun add(entity: Int, side: Int, req: PortReq) { ports.getOrPut(entity to side) { mutableListOf() } += req }

        val adjacent = BooleanArray(d.rels.size)
        d.rels.forEachIndexed { ri, r ->
            val u = d.entities[r.from]; val v = d.entities[r.to]
            when {
                r.from == r.to -> Unit
                kotlin.math.abs(u.layer - v.layer) == 1 -> {
                    adjacent[ri] = true
                    val (a, b) = if (u.layer < v.layer) r.from to r.to else r.to to r.from
                    add(a, 1, PortReq(ri, a == r.from, d.entities[b].cc))
                    add(b, 0, PortReq(ri, b == r.from, d.entities[a].cc))
                }
                else -> {
                    add(r.from, 2, PortReq(ri, true, v.cm))
                    add(r.to, 2, PortReq(ri, false, u.cm))
                }
            }
        }
        // Offset of each port along its side, from the side's centre.
        val offset = HashMap<Pair<Int, Boolean>, Double>()
        for ((key, list) in ports) {
            val e = d.entities[key.first]
            val along = if (key.second == 2) e.m else e.c
            val spacing = min(22.0, along / (list.size + 1))
            list.sortedBy { it.key }.forEachIndexed { k, req -> offset[req.rel to req.atFrom] = (k - (list.size - 1) / 2.0) * spacing }
        }

        var channel = 0
        d.rels.forEachIndexed { ri, r ->
            val u = d.entities[r.from]; val v = d.entities[r.to]
            routes[ri] = when {
                r.from == r.to -> {
                    val edge = u.cc + u.c / 2
                    listOf(p(u.cm - 14, edge), p(u.cm - 14, edge + 28), p(u.cm + 14, edge + 28), p(u.cm + 14, edge))
                }
                adjacent[ri] -> {
                    val (a, b) = if (u.layer < v.layer) u to v else v to u
                    val aOff = offset[ri to (a === u)] ?: 0.0
                    val bOff = offset[ri to (b === u)] ?: 0.0
                    val start = a.cm + a.m / 2
                    val end = b.cm - b.m / 2
                    val mid = (start + end) / 2
                    val pts = listOf(p(start, a.cc + aOff), p(mid, a.cc + aOff), p(mid, b.cc + bOff), p(end, b.cc + bOff))
                    if (a === u) pts else pts.reversed()
                }
                else -> {
                    val ch = crossMax + 26 + 14 * channel++
                    val uOff = offset[ri to true] ?: 0.0
                    val vOff = offset[ri to false] ?: 0.0
                    listOf(
                        p(u.cm + uOff, u.cc + u.c / 2), p(u.cm + uOff, ch),
                        p(v.cm + vOff, ch), p(v.cm + vOff, v.cc + v.c / 2)
                    )
                }
            }.dedupe()
        }
        return routes
    }

    /** Drops repeated points (a straight run produces two identical bend points). */
    private fun List<FcPoint>.dedupe(): List<FcPoint> {
        val out = ArrayList<FcPoint>()
        for (pt in this) if (out.isEmpty() || dist(out.last(), pt) > 0.01) out += pt
        // Collinear middle points are harmless for drawing but would split the label segment.
        return out.filterIndexed { i, pt ->
            i == 0 || i == out.size - 1 ||
                !((out[i - 1].x == pt.x && pt.x == out[i + 1].x) || (out[i - 1].y == pt.y && pt.y == out[i + 1].y))
        }
    }
}
