package com.tobiso.tobisoappnative.components.graph

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.tobiso.tobisoappnative.components.cozyEntrance
import com.tobiso.tobisoappnative.ui.theme.Figtree
import kotlin.math.max
import kotlin.math.min

/** Below this scale the diagram stops shrinking and scrolls sideways instead, so the text stays readable. */
private const val MIN_SCALE = 0.62f

/**
 * An `[erN]` block: entity boxes (header + attribute rows with PK/FK/UQ) and relationship lines with crow's-foot
 * ends, in the web's colours. Fits the width like the other diagrams; a very wide one scrolls horizontally.
 */
@Composable
fun ErView(source: String, modifier: Modifier = Modifier) {
    val diagram = remember(source) { ErParser.parse(source) }
    if (diagram.entities.isEmpty()) {
        val reason = diagram.warnings.joinToString(" ").ifEmpty { "Chybí entity (entity(id: zak): Žák)." }
        DiagramError("ER diagram se nepodařilo vykreslit – $reason", modifier)
        return
    }
    val layout = remember(diagram) { ErLayouter.layout(diagram) }
    val measurer = rememberTextMeasurer()
    val pal = rememberWebPalette()

    DiagramFrame(diagram.title, diagram.warnings, diagram.notes, pal, modifier.cozyEntrance(key = source)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val naturalW = layout.width.toFloat()
            val scale = max(min(1f, maxWidth.value / naturalW), MIN_SCALE)
            val width = naturalW * scale
            val height = (layout.height * scale).toFloat()
            val scrollModifier = if (width > maxWidth.value) Modifier.horizontalScroll(rememberScrollState()) else Modifier
            Canvas(scrollModifier.size(width.dp, height.dp)) {
                val k = size.width / naturalW
                fun px(x: Double) = ((x - layout.minX) * k).toFloat()
                fun py(y: Double) = ((y - layout.minY) * k).toFloat()
                fun font(sz: Double, color: Color, weight: FontWeight? = null, deco: TextDecoration? = null) =
                    TextStyle(color = color, fontSize = (sz * k).toFloat().toSp(), fontFamily = Figtree, fontWeight = weight, textDecoration = deco)
                fun text(str: String, style: TextStyle, x: Float, centreY: Float, centred: Boolean = false) {
                    val r = measurer.measure(str, style)
                    drawText(r, topLeft = Offset(if (centred) x - r.size.width / 2f else x, centreY - r.size.height / 2f))
                }
                val strokeW = 2f * k
                val line = pal.neutral700

                // Relationship lines first, entities on top.
                diagram.rels.forEachIndexed { i, r ->
                    val pts = layout.routes[i]
                    if (pts.size < 2) return@forEachIndexed
                    val path = Path().apply {
                        moveTo(px(pts[0].x), py(pts[0].y))
                        pts.drop(1).forEach { lineTo(px(it.x), py(it.y)) }
                    }
                    val effect = if (r.dashed) PathEffect.dashPathEffect(floatArrayOf(7f * k, 5f * k)) else null
                    drawPath(path, line, style = Stroke(strokeW, pathEffect = effect))
                    crowsFoot(r.fromCard, pts[1], pts[0], line, pal.bg, k, ::px, ::py)
                    crowsFoot(r.toCard, pts[pts.size - 2], pts.last(), line, pal.bg, k, ::px, ::py)
                }

                diagram.entities.forEach { e ->
                    val x = px(e.x - e.w / 2); val y = py(e.y - e.h / 2)
                    val w = (e.w * k).toFloat(); val h = (e.h * k).toFloat()
                    val accent = parseDiagramColor(e.color, pal.accent600)
                    val radius = CornerRadius(8f * k)
                    drawRoundRect(pal.surface, Offset(x, y), Size(w, h), radius)
                    val headerH = (if (e.attrs.isEmpty()) e.h else ErLayouter.HEADER_H).toFloat() * k
                    clipRect(x, y, x + w, y + headerH) {
                        drawRoundRect(if (e.color != null) accent.copy(alpha = 0.25f) else pal.accent100, Offset(x, y), Size(w, h), radius)
                    }
                    if (e.attrs.isNotEmpty()) drawLine(accent, Offset(x, y + headerH), Offset(x + w, y + headerH), strokeW / 2)
                    drawRoundRect(accent, Offset(x, y), Size(w, h), radius, style = Stroke(strokeW))
                    text(e.name, font(15.0, pal.text, FontWeight.Bold), px(e.x), y + headerH / 2, centred = true)

                    e.attrs.forEachIndexed { ai, a ->
                        val rowCy = py(e.y - e.h / 2 + ErLayouter.HEADER_H + ErLayouter.BODY_PAD + ErLayouter.ROW_H * (ai + 0.5))
                        val left = e.x - e.w / 2 + ErLayouter.PAD_X
                        if (a.keys.isNotEmpty()) text(a.keys, font(11.0, accent, FontWeight.Bold), px(left), rowCy)
                        val nameX = left + e.keyColW
                        text(
                            a.name,
                            font(13.0, pal.text, if (a.pk) FontWeight.SemiBold else null, if (a.pk) TextDecoration.Underline else null),
                            px(nameX), rowCy
                        )
                        if (diagram.showTypes && a.type != null) {
                            val typeStyle = font(11.5, pal.neutral600)
                            val r = measurer.measure(a.type, typeStyle)
                            val right = px(e.x + e.w / 2 - ErLayouter.PAD_X)
                            drawText(r, topLeft = Offset(right - r.size.width, rowCy - r.size.height / 2f))
                        }
                    }
                }

                diagram.rels.forEachIndexed { i, r ->
                    val label = r.label ?: return@forEachIndexed
                    val (lx, ly) = ErLayouter.labelAnchor(layout.routes[i]) ?: return@forEachIndexed
                    val lw = ErLayouter.labelW(label)
                    drawRoundRect(pal.bg, Offset(px(lx - lw / 2), py(ly - 10)), Size((lw * k).toFloat(), 20f * k), CornerRadius(5f * k))
                    text(label, font(12.5, pal.text, FontWeight.SemiBold), px(lx), py(ly), centred = true)
                }
            }
        }
    }
}

/**
 * Crow's-foot mark where a line meets an entity at [end] (coming from [from]): the outer symbol is the maximum
 * (bar = one, foot = many), the inner one the minimum (bar = one, circle = zero).
 */
private fun DrawScope.crowsFoot(
    card: ErCard?, from: FcPoint, end: FcPoint, color: Color, bg: Color, k: Float,
    px: (Double) -> Float, py: (Double) -> Float
) {
    card ?: return
    val e = Offset(px(end.x), py(end.y))
    val dir = Offset(px(from.x), py(from.y)) - e
    val len = dir.getDistance()
    if (len < 0.01f) return
    val d = dir / len                  // from the entity outwards along the line
    val n = Offset(-d.y, d.x)
    val sw = 2f * k
    fun bar(at: Float) {
        val c = e + d * (at * k)
        drawLine(color, c + n * (7f * k), c - n * (7f * k), sw)
    }
    if (card.many) {
        val apex = e + d * (14f * k)
        drawLine(color, apex, e + n * (8f * k), sw)
        drawLine(color, apex, e - n * (8f * k), sw)
        drawLine(color, apex, e, sw)
    } else {
        bar(8f)
    }
    when (card.min) {
        1 -> bar(20f)
        0 -> {
            val c = e + d * (24f * k)
            drawCircle(bg, 5f * k, c)
            drawCircle(color, 5f * k, c, style = Stroke(sw))
        }
    }
}
