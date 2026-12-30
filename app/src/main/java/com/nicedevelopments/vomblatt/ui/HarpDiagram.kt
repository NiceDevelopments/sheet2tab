package com.nicedevelopments.vomblatt.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nicedevelopments.vomblatt.R
import com.nicedevelopments.vomblatt.harp.Harp
import com.nicedevelopments.vomblatt.harp.HarpPlan
import com.nicedevelopments.vomblatt.harp.Kind
import com.nicedevelopments.vomblatt.harp.Way
import com.nicedevelopments.vomblatt.ui.theme.LocalInk
import com.nicedevelopments.vomblatt.ui.theme.Type

/**
 * Die Harp als Tabelle, aufgebaut wie die Tonarten-Ansicht im Harmonica Cheatsheet: Zeile 0 sind die Lochnummern, 1 blasen,
 * 2 ziehen, 3–5 Ziehbendings und Overdraws, −1 und −2 Blasbendings und Overblows.
 */
internal object HarpGrid {
    class Cell(val hole: Int, val row: Int, val midi: Int, val over: Boolean)

    fun row(w: Way): Int = when (w.kind) {
        Kind.BLOW -> 1; Kind.DRAW -> 2; Kind.BEND -> 2 + w.depth; Kind.OVERDRAW -> 3; Kind.BLOW_BEND -> -w.depth; Kind.OVERBLOW -> -1
    }

    val CELLS: List<Cell> = Harp.WAYS.values.flatten().map { Cell(it.hole, row(it), it.midi, it.over) }
    private val AT = CELLS.associateBy { it.hole to it.row }
    fun at(hole: Int, row: Int): Cell? = AT[hole to row]

    /** Gezeigte Zeilen; [compact]: nur die Bending-Zeilen, die das Lied braucht. */
    fun rows(plan: HarpPlan, compact: Boolean): IntRange {
        if (!compact) return -2..5
        val used = plan.grips.mapNotNull { g -> g.way?.let { row(it) } }
        return minOf(0, used.minOrNull() ?: 0)..maxOf(2, used.maxOrNull() ?: 2)
    }

    /** Zeilen von oben nach unten; die Lochnummern stehen zwischen Blasen und Ziehen ([middle]) oder über dem Blasen. */
    fun order(rows: IntRange, middle: Boolean): List<Int> = if (middle) rows.filter { it < 0 } + listOf(1, 0) + rows.filter { it > 1 } else rows.toList()
    /** Vor dieser Zeile steht eine schmale Lücke. */
    fun gapBefore(row: Int, rows: IntRange, middle: Boolean): Boolean = row != order(rows, middle).first() && (row == 3 || row == (if (middle) 1 else 0) || (row == 1 && !middle))

    /**
     * Runde Ecken einer Zelle (oben links, oben rechts, unten rechts, unten links): nur außen und nur, wo die Tabelle dort nicht
     * nach oben oder unten weitergeht. Zeile 0 sind die Lochnummern, ausgeblendete Zeilen zählen nicht.
     */
    fun corners(hole: Int, row: Int, rows: IntRange, middle: Boolean): List<Boolean> {
        fun there(h: Int, r: Int) = h in 1..10 && r in rows && (r == 0 || at(h, r) != null)
        val order = order(rows, middle); val i = order.indexOf(row)
        val up = i == 0 || !there(hole, order[i - 1]); val down = i == order.lastIndex || !there(hole, order[i + 1])
        val left = !there(hole - 1, row); val right = !there(hole + 1, row)
        return listOf(up && left, up && right, down && right, down && left)
    }

    /** Stammton und Vorzeichen eines Tons, passend zur Tonart mit [fifths] Quinten (C-Dur: As Es B F C … H Fis Cis). */
    fun spell(midi: Int, fifths: Int): Pair<Int, Int> {
        val from = (fifths - 4).coerceIn(-7, -1)
        val q = from + Math.floorMod(7 * midi - from, 12)
        return Math.floorMod(4 * q, 7) to Math.floorDiv(q + 1, 7)
    }
}

/**
 * Zeigt, wo der Ton [current] auf der Harp liegt (gefüllt) – nur den, nie den nächsten. Alle anderen Felder sehen gleich aus
 *. [compact]: nur die Bending-Zeilen, die das Lied braucht (kleine Bildschirme).
 */
@Composable
fun HarpDiagram(plan: HarpPlan, current: Int, rowHeight: Dp, compact: Boolean, middle: Boolean, modifier: Modifier = Modifier) {
    val ink = LocalInk.current
    val lang = stringResource(R.string.lang)
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val grip = plan.grips.getOrNull(current)
    val label = if (grip != null) gripLabel(plan, current) else ""
    val rows = remember(plan, compact) { HarpGrid.rows(plan, compact) }
    val fifths = plan.soundingFifths
    // auch bei großer Schrift bleibt der Name in seiner Zelle
    val size = with(density) { minOf((rowHeight * .62f).toSp().value, 14f / fontScale).sp }
    val texts = remember(plan, size, lang, ink) {
        val style = TextStyle(fontFamily = Type.label.fontFamily, fontWeight = FontWeight(500), fontSize = size)
        HarpGrid.CELLS.associateWith { c -> measurer.measure(MusicNames.note(HarpGrid.spell(c.midi + plan.harpShift, fifths), lang), style, maxLines = 1, softWrap = false) } to
            (1..10).map { measurer.measure("$it", style, maxLines = 1) }
    }
    // Derselbe Ton noch einmal: kurz heller werden, sonst sähe man die Wiederholung nicht
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(current) { if (current >= 0) { pulse.snapTo(.45f); pulse.animateTo(1f, tween(160)) } }

    val gap = 4.dp
    // Zeile → (Zeilen darüber, Lücken darüber)
    val places = remember(rows, middle) {
        var gapsAbove = 0
        HarpGrid.order(rows, middle).mapIndexed { i, r -> if (HarpGrid.gapBefore(r, rows, middle)) gapsAbove++; r to (i to gapsAbove) }.toMap()
    }
    val gaps = gap * places.values.maxOf { it.second }
    fun top(row: Int, h: Float, g: Float): Float = places.getValue(row).let { (above, gapsAbove) -> above * h + gapsAbove * g }
    Canvas(
        modifier.fillMaxWidth().height(rowHeight * (rows.last - rows.first + 1) + gaps + 2.dp).semantics { contentDescription = label },
    ) {
        val edge = 1.dp.toPx()
        val w = (this.size.width - edge) / 10
        val h = rowHeight.toPx()
        fun rect(hole: Int, row: Int) = Rect(Offset(edge / 2 + (hole - 1) * w, edge / 2 + top(row, h, gap.toPx())), androidx.compose.ui.geometry.Size(w, h))
        val r = 5.dp.toPx()
        val line = Stroke(edge)
        val rowOn = grip?.way?.let { HarpGrid.row(it) }
        val inMouth = grip?.holes.orEmpty()

        for (hole in 1..10) {
            val on = hole in inMouth && rowOn != null
            val box = shape(rect(hole, 0), HarpGrid.corners(hole, 0, rows, middle), r)
            drawPath(box, if (on) ink.accentSoft else ink.raised)
            drawPath(box, ink.line, style = line)
            label(texts.second[hole - 1], rect(hole, 0), if (on) ink.accentText else ink.ink)
        }
        for (c in HarpGrid.CELLS) {
            if (c.row !in rows) continue
            val box = shape(rect(c.hole, c.row), HarpGrid.corners(c.hole, c.row, rows, middle), r)
            val on = c.row == rowOn && c.hole in inMouth
            // mit der Zunge abgedeckt
            val covered = !on && c.row == rowOn && grip!!.blocked > 0 && c.hole > inMouth.first() && c.hole < inMouth.last()
            val plain = if (c.over) lerp(ink.surface, ink.warn, .10f) else if (c.row in 1..2) ink.surface else ink.bg
            drawPath(box, if (on) lerp(plain, ink.accent, pulse.value) else if (covered) ink.accentSoft else plain)
            // Linien bleiben zart, nur die Namen sind schwarz
            drawPath(box, lerp(ink.line, ink.ink3, .35f), style = line)
            label(texts.first.getValue(c), rect(c.hole, c.row), if (on) ink.onAccent else ink.ink)
            if (covered) { val b = rect(c.hole, c.row); drawLine(ink.accent, Offset(b.left + w * .2f, b.center.y), Offset(b.right - w * .2f, b.center.y), 2.dp.toPx()) }
        }
    }
}

private fun DrawScope.label(t: androidx.compose.ui.text.TextLayoutResult, box: Rect, color: Color) =
    drawText(t, color, Offset(box.center.x - t.size.width / 2f, box.center.y - t.size.height / 2f))

private fun shape(b: Rect, round: List<Boolean>, r: Float) = Path().apply {
    val (tl, tr, br, bl) = round.map { CornerRadius(if (it) r else 0f) }
    addRoundRect(RoundRect(b, tl, tr, br, bl))
}
