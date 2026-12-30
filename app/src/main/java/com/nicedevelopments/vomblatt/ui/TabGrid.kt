package com.nicedevelopments.vomblatt.ui

import com.nicedevelopments.vomblatt.harp.HarpPlan
import com.nicedevelopments.vomblatt.model.Performance
import com.nicedevelopments.vomblatt.model.Score
import com.nicedevelopments.vomblatt.model.TPQ

/**
 * Raster der Tabs-Ansicht: jeder Takt gleich breit, Taktstriche untereinander, jeder Griff so breit, wie er
 * dauert. Nur was sonst nicht lesbar wäre, bekommt etwas mehr Platz – auf Kosten der langen Töne im selben Takt.
 */
internal object TabGrid {
    /** Abschnitt eines Takts, [from] und [length] als Anteil am ganzen Takt. [note] −1 = Pause; [held]: klingt aus dem Takt davor weiter. */
    class Part(val note: Int, val from: Double, val length: Double, val held: Boolean = false)
    /** Vor dem Auftakt: keine Pause, da ist noch nichts. */
    const val BEFORE = -2
    /** Ein Feld des Rasters: Takt [first] – oder mehrere Pausentakte bis [last] zusammengefasst. */
    class Bar(val first: Int, val last: Int, val parts: List<Part>)

    /** Ab so vielen leeren Takten hintereinander steht nur ihre Zahl da. */
    private const val REST_BARS = 3

    fun of(s: Score, plan: HarpPlan, perf: Performance): List<Bar> {
        val notes = plan.melody.notes
        val starts = notes.indices.groupBy { notes[it].measure }
        val times = perf.timeline.associateBy { it.measureIndex }
        val out = ArrayList<Bar>()
        var tail = 0.0; var ringing = -1 // Rest eines übergebundenen Tons, in Vierteln
        for ((mi, m) in s.measures.withIndex()) {
            // falsch erkannte Takte: ein Ton kann erst nach dem Taktende stehen, der Takt wird dann so lang wie nötig
            val length = maxOf(m.length.toDouble() / TPQ, starts[mi].orEmpty().filter { notes[it].tick >= m.length }.maxOfOrNull { notes[it].tick.toDouble() / TPQ + notes[it].length } ?: 0.0)
            if (length <= 0) continue
            val t = times[mi]
            // Auftakt: rechtsbündig, damit die Eins des nächsten Takts am Taktstrich steht
            val lead = (t?.lead ?: 0).toDouble() / TPQ
            val whole = maxOf(length + lead, (t?.fullLength ?: 0).toDouble() / TPQ)
            val parts = ArrayList<Part>()
            var at = 0.0
            fun add(note: Int, to: Double, held: Boolean = false) { if (to - at > 1e-3) parts.add(Part(note, (lead + at) / whole, (to - at) / whole, held)); at = maxOf(at, to) }
            val here = starts[mi].orEmpty().sortedBy { notes[it].tick }
            if (lead > 0) parts.add(Part(BEFORE, 0.0, lead / whole))
            if (tail > 1e-3) { add(ringing, minOf(tail, length, here.firstOrNull()?.let { notes[it].tick.toDouble() / TPQ } ?: length), held = true); tail -= length }
            for ((k, i) in here.withIndex()) {
                val on = notes[i].tick.toDouble() / TPQ
                add(-1, on)
                val end = on + notes[i].length
                add(i, minOf(end, length, here.getOrNull(k + 1)?.let { notes[it].tick.toDouble() / TPQ } ?: length))
                tail = if (k == here.lastIndex) end - length else 0.0; ringing = i
            }
            if (whole - lead - at > 1e-3) parts.add(Part(-1, (lead + at) / whole, (whole - lead - at) / whole))
            out.add(Bar(mi, mi, parts))
        }
        return fold(out, s)
    }

    private fun fold(bars: List<Bar>, s: Score): List<Bar> {
        // an Wiederholungszeichen und Klammern nie zusammenfassen
        fun quiet(b: Bar) = b.parts.all { it.note < 0 } && s.measures[b.first].let { !it.repeatStart && !it.repeatEnd && it.volta == 0 }
        val out = ArrayList<Bar>(); var i = 0
        while (i < bars.size) {
            var j = i
            while (j < bars.size && quiet(bars[j])) j++
            if (j - i >= REST_BARS) { out.add(Bar(bars[i].first, bars[j - 1].last, emptyList())); i = j } else { out.add(bars[i]); i++ }
        }
        return out
    }

    /** Breiten mit Summe [total] im Verhältnis [share], keine unter [least]; geht auch das nicht auf, werden alle gleichmäßig schmaler. */
    fun widths(share: List<Double>, least: List<Float>, total: Float): List<Float> {
        val need = least.sum()
        if (need >= total) return least.map { it * total / need }
        val fixed = BooleanArray(share.size)
        while (true) {
            val room = total - share.indices.filter { fixed[it] }.sumOf { least[it].toDouble() }
            val sum = share.indices.filter { !fixed[it] }.sumOf { share[it] }
            if (sum <= 0) return least
            val tight = share.indices.filter { !fixed[it] && share[it] / sum * room < least[it] - 1e-3 }
            if (tight.isEmpty()) return share.indices.map { if (fixed[it]) least[it] else (share[it] / sum * room).toFloat() }
            tight.forEach { fixed[it] = true }
        }
    }

    /**
     * Takte je Zeile (höchstens [most]) und Schriftgröße als Anteil: so viele Takte, wie in noch gut lesbarer Schrift hineinpassen.
     * [need]: Platzbedarf je Takt in voller Schrift, [room]: Platz für die Griffe eines Takts bei n Takten je Zeile.
     */
    fun layout(need: List<Float>, most: Int, room: (Int) -> Float): Pair<Int, Float> {
        val widest = need.maxOrNull()?.coerceAtLeast(1f) ?: return most to 1f
        for (n in most downTo 1) { val k = room(n) / widest; if (k >= READABLE || n == 1) return n to k.coerceIn(.45f, 1f) }
        return 1 to 1f
    }
    private const val READABLE = .72f
}
