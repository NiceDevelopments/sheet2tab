package com.nicedevelopments.vomblatt

import androidx.compose.ui.geometry.Rect
import com.nicedevelopments.vomblatt.ui.Lens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Weichzeichner der Hörprobe. */
class LensTest {
    @Test
    fun blursOnlyOutsideTheOpenPart() {
        val w = 120; val h = 80; val white = 0xffffffff.toInt(); val black = 0xff000000.toInt()
        val px = IntArray(w * h) { white }; px[40 * w + 90] = black
        val out = Lens.defocus(px, w, h, listOf(Rect(0f, 0f, 50f, 80f)))
        // scharfe Stelle: durchsichtig, weit weg: deckend
        assertEquals(0, out[40 * w + 20] ushr 24); assertEquals(255, out[40 * w + 90] ushr 24)
        fun grey(x: Int, y: Int) = out[y * w + x] and 0xff
        // ein Punkt wird zur gleichmäßigen Scheibe
        assertTrue(grey(90, 40) in 240..253); assertEquals(grey(90, 40), grey(90 + Lens.RADIUS, 40)); assertEquals(255, grey(90 + Lens.RADIUS + 1, 40))
        // am Rand setzt sich das Papier fort
        assertEquals(255, grey(w - 1, 0)); assertEquals(255, grey(w - 1, h - 1))
    }

    @Test
    fun edgeIsSoft() {
        val open = listOf(Rect(0f, 0f, 50f, 80f)); val a = (0..Lens.EDGE.toInt()).map { Lens.cover(open, 50f + it, 10f) }
        assertEquals(0, a.first()); assertEquals(255, a.last()); assertEquals(a.sorted(), a)
    }
}
