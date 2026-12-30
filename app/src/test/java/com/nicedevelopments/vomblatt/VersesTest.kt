package com.nicedevelopments.vomblatt

import com.nicedevelopments.vomblatt.engrave.*
import com.nicedevelopments.vomblatt.model.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class VersesTest {
    private fun l(m: Int, v: Int, t: String) = Lyric(m, 0, v, t)

    @Test fun nurEinmalGedrucktesGehoertZuJederStrophe() {
        // zwei Strophen, in der zweiten ein Ton weniger, danach ein Refrain
        val text = (0..5).map { l(it, 1, "a$it") } + (0..5).filter { it != 2 }.map { l(it, 2, "b$it") } + (6..9).map { l(it, 1, "r$it") }
        assertEquals("a0 a1 a2 a3 a4 a5 r6 r7 r8 r9", Verses.pick(text, 1).joinToString(" ") { it.text })
        assertEquals("b0 b1 b3 b4 b5 r6 r7 r8 r9", Verses.pick(text, 2).joinToString(" ") { it.text })
    }

    @Test fun durchgangZaehltDieWiederholung() {
        fun pm(m: Int, t: Int) = PlayedMeasure(m, t, 10)
        val p = Performance(emptyList(), listOf(pm(0, 0), pm(1, 10), pm(0, 20), pm(1, 30), pm(2, 40)))
        assertEquals(listOf(0, 0, 1, 1, 0), (0..4).map { Verses.pass(p, it) })
        assertEquals(2, Verses.perRound(p, listOf(l(0, 1, "a"))))
    }

    /** Zeilen rücken zusammen, ohne dass sich etwas berührt; Noten und Text stehen für jede Strophe an derselben Stelle. */
    @Test fun zeilenDichtOhneBeruehrung() {
        val sp = 10f
        for (f in listOf("lyrics/de", "lyrics/en", "voice/lied", "keys/fuer_elise", "notation/artik", "notation/druck", "harp/oh_susanna")) {
            val s = File("src/test/resources/$f.musicxml").inputStream().use { MusicXml.parse(it) }
            val m = com.nicedevelopments.vomblatt.harp.Melody.of(s)
            val tabs = TabRow(m.staff, 21f, m.notes.associate { it.chordId to "-4" })
            val wide = Engraver(sp, { 12f }).layout(s, 900f, 30f, 20f, tabs = tabs, oneVerse = true)
            val out = wide.tightened(15f, 6f, { -15f to 10f })
            assertTrue(f, out.height < wide.height)
            assertEquals(f, wide.ops.size, out.ops.size)
            assertEquals(f, Verses.of(s.lyrics).toSet(), out.verses.keys)
            for ((a, b) in out.systems.zipWithNext()) {
                assertEquals(f, a.bottom, b.top, 0.01f)
                assertTrue("$f: Notenlinien ${a.staffTops.max() + 40} – ${b.staffTops.min()}", b.staffTops.filter { it > 0 }.min() - a.staffTops.max() - 4 * sp >= 15f)
            }
            for ((i, sys) in out.systems.withIndex()) {
                val row = out.ops.filterIsInstance<Op.Label>().filter { it.style == TextStyle.TAB && it.y in sys.top..sys.bottom }
                if (row.isNotEmpty()) assertTrue("$f Zeile $i", row.all { it.y + it.size * .2f < sys.bottom && it.y - it.size * .8f > sys.top })
                for ((v, ops) in out.verses) for (t in ops.filterIsInstance<Op.Label>().filter { it.y in sys.top..sys.bottom })
                    assertTrue("$f Strophe $v: Text unter den Tabs", m.staff != s.sungStaff || row.all { t.y - t.size * .8f > it.y - 0.5f })
            }
        }
    }
}
