package com.nicedevelopments.vomblatt.engrave

import android.graphics.RectF
import kotlin.math.max
import kotlin.math.min

private fun Op.anchorY(): Float = when (this) {
    is Op.Glyph -> y; is Op.Label -> y; is Op.Shape -> y
    is Op.Line -> (y1 + y2) / 2; is Op.Curve -> (y1 + y2) / 2; is Op.Poly -> pts[1]
}

private fun Op.movedBy(d: Float): Op = when (this) {
    is Op.Glyph -> copy(y = y + d); is Op.Label -> copy(y = y + d); is Op.Line -> copy(y1 = y1 + d, y2 = y2 + d); is Op.Curve -> copy(y1 = y1 + d, y2 = y2 + d)
    is Op.Poly -> copy(pts = FloatArray(pts.size) { if (it % 2 == 1) pts[it] + d else pts[it] })
    is Op.Shape -> copy(parts = parts.map { p -> FloatArray(p.size) { if (it % 2 == 1) p[it] + d else p[it] } }, y = y + d)
}

/** Oberste und unterste Tinte. */
private fun Op.ink(sp: Float, glyph: (Op.Glyph) -> Pair<Float, Float>): Pair<Float, Float> = when (this) {
    is Op.Glyph -> glyph(this).let { (a, b) -> y + a to y + b }
    is Op.Label -> y - size * 0.8f to y + size * 0.22f
    is Op.Line -> min(y1, y2) to max(y1, y2)
    // Scheitel des Bogens wie in OpPainter: drei Viertel der Griffhöhe
    is Op.Curve -> (min(sp * 1.3f, (x2 - x1) * 0.16f + sp * 0.35f) * 0.75f).let { h -> if (up) min(y1, y2) - h to max(y1, y2) else min(y1, y2) to max(y1, y2) + h }
    is Op.Poly -> pts.filterIndexed { i, _ -> i % 2 == 1 }.let { it.min() to it.max() }
    is Op.Shape -> parts.flatMap { p -> p.filterIndexed { i, _ -> i % 2 == 1 } }.let { it.min() to it.max() }
}

/**
 * Rückt die Zeilen zusammen: Zwischen der untersten Tinte einer Zeile und der obersten der nächsten bleibt genau [gap]. Der Notensatz selbst
 * hält für alles Mögliche Platz frei; am Handy kostet das eine ganze Zeile. [glyph]: Ausdehnung eines Zeichens über und unter seiner
 * Grundlinie. [free]: So viel braucht eine Zeile zusätzlich über der obersten und unter der untersten Notenlinie (Notizen aus dem Foto).
 */
fun Layout.tightened(gap: Float, topPad: Float, glyph: (Op.Glyph) -> Pair<Float, Float>, free: (Int) -> Pair<Float, Float> = { 0f to 0f }): Layout {
    if (systems.isEmpty() || systems.any { it.rows != null }) return this
    fun lineOf(y: Float) = systems.indexOfLast { y >= it.top }.coerceAtLeast(0)
    val opLine = IntArray(ops.size) { lineOf(ops[it].anchorY()) }
    val top = FloatArray(systems.size) { i -> systems[i].staffTops.let { t -> usedTops(i, t).min() } }
    val bottom = FloatArray(systems.size) { i -> usedTops(i, systems[i].staffTops).max() + 4 * sp }
    for (i in systems.indices) { val (a, b) = free(i); top[i] -= a; bottom[i] += b }
    fun see(op: Op, i: Int) { val (a, b) = op.ink(sp, glyph); top[i] = min(top[i], a); bottom[i] = max(bottom[i], b) }
    ops.forEachIndexed { k, op -> see(op, opLine[k]) }
    for (v in verses.values) for (op in v) see(op, lineOf(op.anchorY()))
    val d = FloatArray(systems.size); var y = topPad
    val boxes = systems.mapIndexed { i, s ->
        d[i] = y + gap / 2 - top[i]
        val end = bottom[i] + d[i] + gap / 2
        s.copy(top = y, bottom = end, staffTops = FloatArray(s.staffTops.size) { s.staffTops[it] + d[i] }, mid = s.mid + d[i], tabY = s.tabY + d[i])
            .also { it.textTop = s.textTop + d[i]; y = end }
    }
    val out = Layout(
        width, y + topPad, ops.mapIndexed { k, op -> op.movedBy(d[opLine[k]]) },
        heads.map { h -> val m = d[lineOf(h.y)]; h.copy(rect = RectF(h.rect.left, h.rect.top + m, h.rect.right, h.rect.bottom + m), y = h.y + m) },
        // die Tippflächen benachbarter Zeilen dürfen sich nicht überdecken
        measures.map { b -> val s = boxes[b.system]; b.copy(rect = RectF(b.rect.left, max(b.rect.top + d[b.system], s.top), b.rect.right, min(b.rect.bottom + d[b.system], s.bottom))) },
        boxes, slotX, sp,
    )
    out.verses = verses.mapValues { (_, l) -> l.map { it.movedBy(d[lineOf(it.anchorY())]) } }
    out.photoFrame = photoFrame
    return out
}

/** Nicht belegte Systeme stehen auf 0. */
private fun Layout.usedTops(i: Int, tops: FloatArray): List<Float> = tops.filter { it >= systems[i].top }.ifEmpty { listOf(systems[i].top) }
