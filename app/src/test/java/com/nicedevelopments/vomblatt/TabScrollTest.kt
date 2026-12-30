package com.nicedevelopments.vomblatt

import com.nicedevelopments.vomblatt.model.MusicXml
import com.nicedevelopments.vomblatt.model.Performance
import com.nicedevelopments.vomblatt.ui.tabScroll
import com.nicedevelopments.vomblatt.ui.untilBack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mitlaufen der Tabs-Ansicht: ruhiges Bild, solange alles bis zum Rücksprung zu sehen ist. */
class TabScrollTest {
    private val raw = MusicXml.parse(javaClass.getResourceAsStream("/lyrics/en.musicxml")!!)
    /** Wiederholung der Takte [bars] (ab 0). */
    private fun perf(bars: IntRange) = Performance.build(raw.copy(measures = raw.measures.mapIndexed { i, m ->
        m.copy(repeatStart = i == bars.first && i > 0, repeatEnd = i == bars.last)
    }))

    /** Ein ganzes Stück abspielen: je Zeile zwei Takte, 100 hoch. Liefert alle Scrollstellen. */
    private fun play(p: Performance, h: Int, loop: IntRange? = null): List<Int> {
        fun line(m: Int) = (m / 2 * 100).let { it..it + 90 }
        var y = 0
        return p.timeline.indices.map { k ->
            val now = line(p.timeline[k].measureIndex)
            val ahead = untilBack(p, k, loop).map { line(it) }
            tabScroll(now, if (ahead.isEmpty()) null else ahead.minOf { it.first }..ahead.maxOf { it.last }, y, h, true)?.let { y = it }
            assertTrue("Takt ${p.timeline[k].measureIndex + 1} zu sehen", now.first >= y && now.last <= y + h)
            y
        }
    }

    @Test fun wiederholungImBildStehtStill() {
        val y = play(perf(0..3), 250)
        assertTrue("bis zum Rücksprung: $y", y.take(5).all { it == 0 })
        assertTrue("danach geht es weiter: $y", y.last() > 0)
    }

    @Test fun ruecktHoechstensEinmalZurWiederholung() {
        val y = play(perf(4..7), 210)
        assertEquals("$y", 1, y.subList(4, 9).distinct().size)
    }

    @Test fun zuLangeWiederholungLaeuftMit() {
        val y = play(perf(0..7), 210)
        assertTrue("$y", y.take(8).max() > 0)
        assertEquals("zurück am Anfang: $y", 0, y[8])
    }

    @Test fun schleifeImBildStehtStill() {
        val y = play(perf(0..7), 210, loop = 2..5)
        assertEquals("$y", 1, y.subList(2, 6).distinct().size)
    }

    @Test fun ohneWiederholungWieBisher() {
        assertNull(tabScroll(0..90, null, 0, 300, true))
        assertEquals(170, tabScroll(200..290, null, 0, 300, true))
        assertNull(tabScroll(190..280, null, 0, 300, false))
    }
}
