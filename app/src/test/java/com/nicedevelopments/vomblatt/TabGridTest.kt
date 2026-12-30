package com.nicedevelopments.vomblatt

import com.nicedevelopments.vomblatt.harp.*
import com.nicedevelopments.vomblatt.model.*
import com.nicedevelopments.vomblatt.ui.TabGrid
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class TabGridTest {
    @Test fun jederGriffEinmalUndJederTaktVoll() {
        val files = File("src/test/resources").walk().filter { it.extension == "musicxml" && "notescan" !in it.path }.toList()
        for (f in files) {
            val s = f.inputStream().use { MusicXml.parse(it) }
            val m = Melody.of(s); if (m.notes.isEmpty()) continue
            val plan = HarpPlan(m, HarpPlan.options(m, true), null, HarpPrefs())
            val bars = TabGrid.of(s, plan, Performance.build(s))
            val shown = bars.flatMap { it.parts }.filter { it.note >= 0 }.map { it.note }.toSet()
            for (i in m.notes.indices) if (i !in shown) fail("${f.name}: Griff $i fehlt, Takt ${m.notes[i].measure + 1} Tick ${m.notes[i].tick} von ${s.measures[m.notes[i].measure].length}, Länge ${m.notes[i].length}, davor/danach ${m.notes.getOrNull(i - 1)?.let { it.measure to it.tick }} ${m.notes.getOrNull(i + 1)?.let { it.measure to it.tick }}")
            assertEquals(f.name, m.notes.indices.toList(), bars.flatMap { it.parts }.filter { it.note >= 0 && !it.held }.map { it.note }.sorted())
            assertEquals(f.name, s.measures.indices.filter { s.measures[it].length > 0 }, bars.flatMap { (it.first..it.last).toList() })
            for (b in bars) if (b.parts.isNotEmpty()) {
                assertEquals("${f.name} Takt ${b.first + 1}", 1.0, b.parts.sumOf { it.length }, 0.01)
                var at = 0.0
                for (p in b.parts) { assertEquals("${f.name} Takt ${b.first + 1}", at, p.from, 0.01); at += p.length }
            }
        }
    }

    @Test fun breitenNachDauerAberLesbar() {
        assertEquals(listOf(60f, 20f, 40f), TabGrid.widths(listOf(.5, 1.0 / 6, 1.0 / 3), listOf(10f, 10f, 10f), 120f))
        val w = TabGrid.widths(listOf(.75, .125, .125), listOf(10f, 30f, 30f), 120f)
        assertEquals(listOf(60f, 30f, 30f), w)
        assertEquals(60f, TabGrid.widths(listOf(.5, .5), listOf(40f, 80f), 60f).sum(), 0.01f)
        assertEquals(2 to 1f, TabGrid.layout(listOf(100f, 120f), 2) { 170f })
        assertEquals(1, TabGrid.layout(listOf(300f), 2) { n -> 350f / n }.first)
    }
}
