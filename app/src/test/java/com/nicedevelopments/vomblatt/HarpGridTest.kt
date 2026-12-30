package com.nicedevelopments.vomblatt

import com.nicedevelopments.vomblatt.harp.Harp
import com.nicedevelopments.vomblatt.ui.HarpGrid
import com.nicedevelopments.vomblatt.ui.MusicNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Das Harp-Diagramm muss Feld für Feld der Tonarten-Tabelle im Harmonica Cheatsheet entsprechen. */
class HarpGridTest {
    private fun row(row: Int, shift: Int, fifths: Int, lang: String = "en") =
        (1..10).map { h -> HarpGrid.at(h, row)?.let { MusicNames.note(HarpGrid.spell(it.midi + shift, fifths), lang) } ?: "" }

    @Test fun `C-Harp wie im Cheatsheet`() {
        assertEquals(listOf("C", "E", "G", "C", "E", "G", "C", "E", "G", "C"), row(1, 0, 0))
        assertEquals(listOf("D", "G", "B", "D", "F", "A", "B", "D", "F", "A"), row(2, 0, 0))
        assertEquals(listOf("C♯", "F♯", "B♭", "C♯", "", "A♭", "C♯", "", "A♭", "C♯"), row(3, 0, 0))
        assertEquals(listOf("", "F", "A", "", "", "", "", "", "", ""), row(4, 0, 0))
        assertEquals(listOf("", "", "A♭", "", "", "", "", "", "", ""), row(5, 0, 0))
        assertEquals(listOf("E♭", "", "", "E♭", "F♯", "B♭", "", "E♭", "F♯", "B"), row(-1, 0, 0))
        assertEquals(listOf("", "", "", "", "", "", "", "", "", "B♭"), row(-2, 0, 0))
    }

    @Test fun `kein Feld doppelt und jeder Weg hat genau eins`() {
        assertEquals(HarpGrid.CELLS.size, HarpGrid.CELLS.map { it.hole to it.row }.toSet().size)
        for (w in Harp.WAYS.values.flatten()) assertEquals(w.midi, HarpGrid.at(w.hole, HarpGrid.row(w))!!.midi)
        assertNull(HarpGrid.at(5, 3)); assertNotNull(HarpGrid.at(5, -1))
    }

    @Test fun `Namen passen zu Ton und Tonart, nie Doppelvorzeichen`() {
        val natural = intArrayOf(0, 2, 4, 5, 7, 9, 11)
        for (f in -7..7) for (m in 55..100) {
            val (step, alter) = HarpGrid.spell(m, f)
            assertEquals(Math.floorMod(m, 12), Math.floorMod(natural[step] + alter, 12))
            assert(alter in -1..1) { "$m bei $f Quinten: $alter" }
        }
        // G-Dur-Lied: Fis, nicht Ges; Es-Dur-Lied: As, nicht Gis
        assertEquals("F#", MusicNames.note(HarpGrid.spell(66, 1), "de"))
        assertEquals("Ab", MusicNames.note(HarpGrid.spell(68, -3), "de"))
    }

    /** Eckig, wo die Tabelle nach oben oder unten weitergeht, rund an den Enden. */
    @Test
    fun cornersAreSquareWhereTheTableGoesOn() {
        val none = List(4) { false }
        for (hole in listOf(1, 10)) for (row in 1..2) assertEquals("$hole/$row", none, HarpGrid.corners(hole, row, -2..5, true))
        // ohne die Bending-Zeilen endet die Tabelle dort: wieder rund
        assertEquals(listOf(true, false, false, false), HarpGrid.corners(1, 1, 0..2, true))
        assertEquals(listOf(false, false, true, false), HarpGrid.corners(10, 2, 0..2, true))
        // Lochnummern oben: die Kopfzeile schließt ab, Blasen geht darunter weiter
        assertEquals(listOf(true, false, false, false), HarpGrid.corners(1, 0, 0..2, false))
        assertEquals(none, HarpGrid.corners(1, 1, 0..2, false))
        // das Ende einer Treppe bleibt rund
        assertEquals(listOf(true, true, false, false), HarpGrid.corners(10, -2, -2..5, true))
    }
}
