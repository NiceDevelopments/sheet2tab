package com.nicedevelopments.vomblatt

import com.nicedevelopments.vomblatt.harp.Climb
import com.nicedevelopments.vomblatt.harp.HarpPlan
import com.nicedevelopments.vomblatt.harp.HarpPrefs
import com.nicedevelopments.vomblatt.harp.Melody
import com.nicedevelopments.vomblatt.harp.TabSheet
import com.nicedevelopments.vomblatt.harp.TabSheet.Bar
import com.nicedevelopments.vomblatt.harp.TabSheet.Cell
import com.nicedevelopments.vomblatt.model.MusicXml
import com.nicedevelopments.vomblatt.ui.HarpGrid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TabSheetTest {
    private fun cells(vararg t: Pair<String, String>) = t.map { (a, b) -> Cell(a, 1.0, if (b.isEmpty()) emptyList() else listOf(b)) }

    @Test fun `Silben stehen unter ihrem Griff`() {
        val s = TabSheet("Lied", listOf(
            Bar(1, cells("6" to "A-", "-6" to "maz-"), true, false, 0, 0),
            Bar(2, cells("7" to "ing", "-7" to ""), false, true, 0, 0),
        )).text(listOf("G-Dur"))
        assertEquals("Lied\nG-Dur\n\n|: 6  -6   | 7   -7 :|\n   A- maz-   ing\n", s)
    }

    @Test fun `nur ein Strich zwischen zwei Takten`() {
        val c = cells("4" to "")
        val s = TabSheet("x", listOf(Bar(1, c, false, true, 1, 0), Bar(2, c, false, false, 2, 0), Bar(3, c, true, true, 0, 3))).text(emptyList())
        assertEquals("x\n\n| 1. 4 :| 2. 4 |: 4 :| 3x\n", s)
    }

    @Test fun `Zeilen brechen nur zwischen Takten`() {
        val bar = { n: Int -> Bar(n, cells("-4" to "", "5" to "", "-5" to "", "6" to ""), false, false, 0, 0) }
        val text = TabSheet("x", (1..12).map(bar)).text(emptyList(), 40)
        val lines = text.lines().filter { it.startsWith("|") }
        assertTrue(text, lines.size > 1 && lines.all { it.length <= 40 && it.endsWith("|") })
        assertEquals(12 * 4, Regex("\\d").findAll(lines.joinToString("")).count())
    }

    /** Jeder Griff der Melodie steht genau einmal auf dem Blatt, in der richtigen Reihenfolge. */
    @Test fun `alle Griffe der Pruefstuecke`() {
        for (f in File("src/test/resources/harp").listFiles()!!.filter { it.extension == "musicxml" }) {
            val score = f.inputStream().use { MusicXml.parse(it) }
            val mel = Melody.of(score)
            val plan = HarpPlan(mel, HarpPlan.options(mel, true), null, HarpPrefs())
            assertEquals(f.name, mel.notes.indices.map { plan.text(it) }, TabSheet.of(score, plan).bars.flatMap { b -> b.cells.map { it.tab } })
        }
    }

    @Test fun `Uebungsschleife`() {
        Climb.of(80, 80).let { assertEquals(listOf(48, 80, 80, 4), listOf(it.from, it.goal, it.before, it.step)) }
        // schon langsamer gestellt: von dort bis zum Tempo des Blatts
        Climb.of(50, 80).let { assertEquals(listOf(50, 80, 50), listOf(it.from, it.goal, it.before)) }
        Climb.of(20, 20).let { assertEquals(20, it.from); assertTrue(it.step >= 1) }
    }

    @Test fun `Lochnummern in der Mitte oder oben`() {
        assertEquals(listOf(-2, -1, 1, 0, 2, 3, 4, 5), HarpGrid.order(-2..5, true)); assertEquals((-2..5).toList(), HarpGrid.order(-2..5, false))
        assertEquals(listOf(1, 3), HarpGrid.order(-2..5, true).filter { HarpGrid.gapBefore(it, -2..5, true) })
        assertEquals(listOf(0, 1, 3), HarpGrid.order(-2..5, false).filter { HarpGrid.gapBefore(it, -2..5, false) })
        assertFalse(HarpGrid.gapBefore(1, 0..2, true)); assertFalse(HarpGrid.gapBefore(0, 0..2, false))
    }
}
