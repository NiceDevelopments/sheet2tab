package com.nicedevelopments.vomblatt.harp

import com.nicedevelopments.vomblatt.model.Score

/** Die Tabs eines Stücks ohne Noten, taktweise – zum Verschicken als Text und als reines Tab-Blatt. */
class TabSheet(val title: String, val bars: List<Bar>) {
    /** Ein Griff mit seiner Dauer in Vierteln und den Silben darunter (je Strophe eine, leer = keine). */
    class Cell(val tab: String, val length: Double, val words: List<String>)
    class Bar(val number: Int, val cells: List<Cell>, val repeatStart: Boolean, val repeatEnd: Boolean, val volta: Int, val times: Int)

    val verses: Int = bars.maxOfOrNull { b -> b.cells.maxOfOrNull { it.words.size } ?: 0 } ?: 0

    /** Für Schrift mit fester Breite: Silben genau unter ihrem Griff, Zeilen bis [width] Zeichen, nie mitten im Takt umbrochen. */
    fun text(head: List<String>, width: Int = 60): String {
        val out = StringBuilder()
        for (h in listOf(title) + head) if (h.isNotBlank()) out.append(h).append('\n')
        var tabs = StringBuilder(); var words = List(verses) { StringBuilder() }
        fun flush() {
            if (tabs.isEmpty()) return
            out.append('\n').append(tabs.trimEnd()).append('\n')
            for (w in words) if (w.isNotBlank()) out.append(w.trimEnd()).append('\n')
            tabs = StringBuilder(); words = List(verses) { StringBuilder() }
        }
        for (b in bars) {
            val wide = b.cells.map { c -> maxOf(c.tab.length, c.words.maxOfOrNull { it.length } ?: 0) + 1 }
            val open = (if (b.repeatStart) "|: " else "| ") + (if (b.volta > 0) "${b.volta}. " else "")
            val close = if (b.repeatEnd) ":|" + (if (b.times > 2) " ${b.times}x" else "") else "|"
            if (tabs.isNotEmpty() && tabs.length + open.length + wide.sum() + close.length > width) flush()
            // ein Strich genügt zwischen zwei Takten
            tabs.append(if (tabs.endsWith("|")) open.drop(1) else open)
            b.cells.forEachIndexed { i, c ->
                words.forEachIndexed { v, w -> c.words.getOrNull(v)?.takeIf { it.isNotEmpty() }?.let { w.append(" ".repeat(tabs.length - w.length)).append(it) } }
                tabs.append(c.tab.padEnd(wide[i]))
            }
            tabs.append(close)
        }
        flush()
        return out.toString()
    }

    companion object {
        fun of(score: Score, plan: HarpPlan): TabSheet {
            val sung = score.lyrics.groupBy { it.measure to it.tick }
            val verses = score.lyrics.map { it.verse }.distinct().sorted()
            val notes = plan.melody.notes.indices.groupBy { plan.melody.notes[it].measure }
            // Pausentakte am Anfang und Ende braucht niemand; dazwischen bleiben sie stehen
            val first = notes.keys.minOrNull() ?: return TabSheet(score.title, emptyList())
            return TabSheet(score.title, (first..notes.keys.max()).map { mi ->
                val m = score.measures[mi]
                Bar(mi + 1, notes[mi].orEmpty().map { i ->
                    val n = plan.melody.notes[i]
                    val here = sung[mi to n.tick].orEmpty()
                    Cell(plan.text(i), n.length, if (here.isEmpty()) emptyList() else verses.map { v -> here.firstOrNull { it.verse == v }?.let { it.text + (if (it.hyphen) "-" else "") }.orEmpty() })
                }, m.repeatStart, m.repeatEnd, if (m.volta > 0 && score.measures.getOrNull(mi - 1)?.volta != m.volta) m.volta else 0, m.times)
            })
        }
    }
}

/** Übungsschleife: beginnt langsam und wird mit jeder Runde schneller. */
class Climb(val from: Int, val goal: Int, /** Tempo vor dem Einschalten. */ val before: Int) {
    val step: Int get() = maxOf(1, Math.round(goal * .05f))

    companion object {
        /** Schon langsamer gestellt: von dort bis zum Tempo des Blatts. Sonst mit 60 % des eingestellten Tempos beginnen. */
        fun of(tempo: Int, sheet: Int, least: Int = 20): Climb =
            if (tempo < sheet) Climb(tempo, sheet, tempo) else Climb(Math.round(tempo * .6f).coerceIn(least, maxOf(least, tempo)), tempo, tempo)
    }
}
