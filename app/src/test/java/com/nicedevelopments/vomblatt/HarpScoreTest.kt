package com.nicedevelopments.vomblatt

import com.nicedevelopments.vomblatt.engrave.Engraver
import com.nicedevelopments.vomblatt.engrave.Op
import com.nicedevelopments.vomblatt.engrave.TabRow
import com.nicedevelopments.vomblatt.engrave.TextStyle
import com.nicedevelopments.vomblatt.harp.HarpPlan
import com.nicedevelopments.vomblatt.harp.HarpPrefs
import com.nicedevelopments.vomblatt.harp.Melody
import com.nicedevelopments.vomblatt.model.MusicXml
import com.nicedevelopments.vomblatt.model.Performance
import com.nicedevelopments.vomblatt.model.Score
import com.nicedevelopments.vomblatt.model.ScoreJson
import com.nicedevelopments.vomblatt.model.TPQ
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** Harp auf dem Notenmodell der Erkennung: Zeitraster, mehrere Stimmen, Tab-Reihe im Notenbild, alte Stücke. */
class HarpScoreTest {
    private fun plan(s: Score) = Melody.of(s).let { HarpPlan(it, HarpPlan.options(it, true), null, HarpPrefs()) }

    private fun note(p: String, len: Int = 1, head: String = "") =
        "<note>${if (p == "x") "<unpitched><display-step>C</display-step><display-octave>5</display-octave></unpitched>" else "<pitch><step>${p[0]}</step><octave>${p.last()}</octave></pitch>"}" +
            "<duration>$len</duration><voice>1</voice><type>${if (len == 4) "whole" else "quarter"}</type>${if (head.isEmpty()) "" else "<notehead>$head</notehead>"}</note>"

    /** Je Stimme die Töne eines Takts, [bars]-mal. */
    private fun parts(vararg voices: String, bars: Int = 4, clefs: List<String> = voices.map { "<sign>G</sign><line>2</line>" }): Score = MusicXml.parse(buildString {
        append("<score-partwise><part-list>"); voices.indices.forEach { append("<score-part id=\"P$it\"><part-name>Voice</part-name></score-part>") }; append("</part-list>")
        voices.forEachIndexed { i, v ->
            append("<part id=\"P$i\">")
            repeat(bars) { b ->
                append("<measure number=\"${b + 1}\">")
                if (b == 0) append("<attributes><divisions>1</divisions><key><fifths>0</fifths></key><time><beats>4</beats><beat-type>4</beat-type></time><clef>${clefs[i]}</clef></attributes>")
                append(v).append("</measure>")
            }
            append("</part>")
        }
        append("</score-partwise>")
    }.byteInputStream())

    @Test fun gleicheToeneWerdenAbgesetzt() {
        val s = parts("G4 G4 G4 G4".split(" ").joinToString("") { note(it) })
        val n = plan(s).performance(Performance.build(s)).notes
        assertEquals(16, n.size)
        for ((a, b) in n.zipWithNext()) {
            val gap = b.tick - a.tick - a.length
            // hörbar, aber kurz: 1/24 Viertel
            assertEquals(TPQ / 24, gap)
        }
    }

    @Test fun oberste_stimme_im_mehrstimmigen_satz() {
        val s = parts(note("D5", 4), note("B4", 4), note("G4", 4))
        assertTrue(s.ensemble != null)
        assertEquals(listOf(74, 74, 74, 74), Melody.of(s).notes.map { it.midi })
        assertEquals(s.rows.first(), Melody.of(s).staff)
    }

    @Test fun gesprocheneToeneSpieltDieHarpNicht() {
        val s = parts(note("G4") + note("A4", head = "x") + note("G4") + note("E4"))
        assertEquals(listOf(67, 67, 64), Melody.of(s).notes.take(3).map { it.midi })
    }

    /** Entwickler 30.12.: Beim Ändern der Lage bewegten sich nur die Balken der gewählten Position. */
    @Test fun dieLageGiltFuerAllePositionen() {
        val s = File("src/test/resources/harp/oh_susanna.musicxml").inputStream().use { MusicXml.parse(it) }
        val m = Melody.of(s); val options = HarpPlan.options(m, true)
        for (o in -2..2) {
            val plan = HarpPlan(m, options, 2, HarpPrefs(), o)
            assertEquals(options.map { it.position }, plan.ratings.map { it.position })
            for ((r, best) in plan.ratings.zip(options)) {
                assertEquals(best.shift + 12 * o, r.shift)
                // Was die Liste verspricht, bekommt man beim Antippen
                val picked = HarpPlan(m, options, r.position, HarpPrefs(), o).rating
                assertEquals(listOf(r.ease, r.expr, r.missing.toDouble()), listOf(picked.ease, picked.expr, picked.missing.toDouble()))
            }
            if (o < 0) assertTrue(plan.canRaise)
            if (o > 0) assertTrue(plan.canLower)
        }
        val low = HarpPlan(m, options, 2, HarpPrefs(), -1).ratings
        assertTrue("nur eine Position bewegt sich", low.zip(options).count { (a, b) -> a.ease != b.ease } > 6)
    }

    /** Entwickler 29.12.: „Ich kann zwar eine Oktave nach unten schieben, aber die Lochnummern sind immer noch die gleichen.“ */
    @Test fun eineOktaveTieferNimmtTiefereLoecher() {
        val s = File("src/test/resources/harp/oh_susanna.musicxml").inputStream().use { MusicXml.parse(it) }
        val m = Melody.of(s); val options = HarpPlan.options(m, false)
        val plain = HarpPlan(m, options, 2, HarpPrefs()); val low = HarpPlan(m, options, 2, HarpPrefs(), -1)
        assertTrue("${plain.holes} -> ${low.holes}", low.holes!!.first < plain.holes!!.first && low.holes!!.last < plain.holes!!.last)
        assertTrue(low.tabs.values.toList() != plain.tabs.values.toList())
        assertEquals(plain.harpKey, low.harpKey); assertEquals(plain.octaves - 1, low.octaves)
        // Klang: genau eine Oktave tiefer
        val full = Performance.build(s)
        assertEquals(plain.performance(full).notes.maxOf { it.midi } - 12, low.performance(full).notes.maxOf { it.midi })
        // gedrucktes 8vb im Blatt steht mit Tab-Reihe über dem System
        checkRow("eine Oktave tiefer", s.copy(measures = s.measures.map { m -> m.copy(chords = m.chords.map { c -> if (c.isRest) c else c.copy(ottava = -1, notes = c.notes.map { it.copy(pitch = it.pitch.copy(octave = it.pitch.octave - 1)) }) }) }))
    }

    /** Die Reihe liegt unter allen Noten ihrer Zeile, über dem nächsten System und innerhalb der Zeile. */
    private fun checkRow(name: String, s: Score) {
        val p = plan(s); val sp = 10f; val size = 21f
        assertTrue(name, p.tabs.isNotEmpty())
        val engraver = Engraver(sp, { 12f })
        for (width in listOf(900f, 1800f)) {
            val out = engraver.layout(s, width, 30f, 20f, tabs = TabRow(p.melody.staff, size, p.tabs))
            val labels = out.ops.filterIsInstance<Op.Label>().filter { it.style == TextStyle.TAB }
            assertEquals(name, p.tabs.size, labels.size)
            assertEquals("$name: Tabs überall gleich groß", 1, labels.map { it.size }.distinct().size)
            sizes.add(Triple(labels[0].size / size, width, name))
            val staffOf = s.measures.flatMap { it.chords }.associate { it.id to it.staff }
            for ((si, sys) in out.systems.withIndex()) {
                val where = "$name, Breite $width, Zeile ${si + 1}"
                val tops = s.rows.map { sys.staffTops[it] }
                assertTrue("$where Reihenfolge der Systeme $tops", tops.zipWithNext().all { (a, b) -> b >= a + 4 * sp })
                val bars = out.measures.filter { it.system == si }.map { it.index }.toSet()
                val row = labels.filter { l -> s.measures.withIndex().any { (mi, m) -> mi in bars && m.chords.any { it.id == l.chordId } } }
                if (row.isEmpty()) continue
                assertEquals("$where gerade Reihe", 1, row.map { it.y }.distinct().size)
                val top = sys.tabY - size * .5f; val low = sys.tabY + size * .5f
                val mine = out.heads.filter { it.measure in bars && staffOf[it.chordId] == p.melody.staff }
                assertTrue("$where unter den Noten", top >= sys.staffTops[p.melody.staff] + 4 * sp && mine.all { it.y + sp / 2 <= top })
                val below = s.rows.getOrNull(s.rows.indexOf(p.melody.staff) + 1)
                if (below != null) assertTrue("$where über dem nächsten System", low <= sys.staffTops[below] && out.heads.filter { it.measure in bars && staffOf[it.chordId] == below }.all { it.y - sp / 2 >= low })
                assertTrue("$where in der Zeile", low <= sys.bottom)
            }
            for (d in out.ops.filterIsInstance<Op.Glyph>().filter { it.text[0] in '\uE880'..'\uE889' && it.chordId >= 0 }) for (t in labels) assertTrue("$name: Triolenziffer auf dem Tab", kotlin.math.abs(t.x + 6 - d.x) > sp || d.y !in t.y - t.size * .72f..t.y + sp * 1.1f)
            for ((a, b) in out.systems.zipWithNext()) assertTrue("$name: Zeilen überlappen", b.staffTops.min() > a.bottom - sp)
        }
    }

    private val sizes = ArrayList<Triple<Float, Float, String>>()

    @Test fun tabReiheStehtFrei() {
        val dir = File("src/test/resources")
        for (f in listOf("lyrics/de", "lyrics/en", "voice/lied", "keys/fuer_elise", "notation/artik", "notation/druck", "harp/klavier_silent_night", "harp/oh_susanna"))
            checkRow(f, File(dir, "$f.musicxml").inputStream().use { MusicXml.parse(it) })
        for (f in File("src/main/assets/songbook").listFiles()!!.filter { it.extension == "musicxml" }) checkRow(f.name, f.inputStream().use { MusicXml.parse(it) })
        checkRow("Trio", parts(note("A3") + note("D6") + note("C4") + note("G4"), note("C6", 4), note("G4", 4)))
        File("build/tabgroessen.txt").writeText(sizes.sortedBy { it.first }.joinToString("\n"))
    }

    /** Entwickler-erstes Stück (Ablageformat 4, 24 Ticks je Viertel): liegt nur auf diesem Rechner. */
    @Test fun altesStueckBleibtGleich() {
        val dir = File("../capture/pixel-1/files/pieces/pmy4wxzns"); assumeTrue(dir.exists())
        val s = ScoreJson.read(File(dir, "score.json").readText())
        val p = plan(s); val perf = p.performance(Performance.build(s))
        File("build/altes-stueck.txt").writeText(s.measures.mapIndexed { i, m -> "${i + 1}: " + p.melody.notes.withIndex().filter { it.value.measure == i }.joinToString(" ") { (k, n) -> "${p.text(k)}(${n.length})" } + "  Takt ${m.length / TPQ.toDouble()}" }.joinToString("\n"))
        assertTrue(p.melody.notes.size > 50)
        assertTrue(p.melody.notes.all { it.length in .1..8.0 })
        assertTrue(perf.notes.all { it.length >= TPQ / 12 })
        checkRow("Altes Stück", s)
    }

    /** Klingt das Lied auf der gewählten Harp in einer anderen Tonart, geht die Begleitung mit. */
    @Test fun begleitungFolgtDerHarp() {
        val s = File("src/test/resources/harp/oh_susanna.musicxml").inputStream().use { MusicXml.parse(it) }
        val m = Melody.of(s); val options = HarpPlan.options(m, true); val full = Performance.build(s)
        val own = com.nicedevelopments.vomblatt.model.Accompaniment.build(s, HarpPlan(m, options, 2, HarpPrefs()).performance(full))
        assertTrue(own.isNotEmpty())
        for (key in 0..11) {
            val plan = HarpPlan(m, options, 2, HarpPrefs(own = key))
            val perf = plan.performance(full)
            // die Melodie klingt genau um diese Halbtöne versetzt (Oktaven zählen nicht)
            if (plan.grips.all { it.way != null }) assertEquals(Math.floorMod(m.notes.first().midi + plan.keyShift, 12), Math.floorMod(plan.tones(0).last(), 12))
            val band = com.nicedevelopments.vomblatt.model.Accompaniment.build(s, perf, shift = plan.keyShift)
            fun roots(l: List<com.nicedevelopments.vomblatt.model.PlayNote>) = l.filter { it.staff == com.nicedevelopments.vomblatt.model.Sounds.BAND_BASS }.map { it.tick to it.midi }
            assertEquals(roots(own).map { (t, n) -> t to Math.floorMod(n + plan.keyShift, 12) }, roots(band).map { (t, n) -> t to Math.floorMod(n, 12) })
        }
    }

    /** Die Mundharmonika spielt jeden Griff in seiner Tonhöhe; andere Instrumente rücken höchstens um ganze Oktaven. */
    @Test fun instrumenteBleibenInDerTonart() {
        val s = File("src/test/resources/harp/oh_susanna.musicxml").inputStream().use { MusicXml.parse(it) }
        val notes = plan(s).performance(Performance.build(s)).notes
        assertEquals(notes.map { it.midi }, com.nicedevelopments.vomblatt.model.Sounds.HARMONICA.voicing(notes).toList())
        for (i in com.nicedevelopments.vomblatt.model.Instrument.entries.filter { it != com.nicedevelopments.vomblatt.model.Instrument.DRUMS }) {
            val v = com.nicedevelopments.vomblatt.model.Sounds(right = i).voicing(notes)
            for ((k, n) in notes.withIndex()) if (v[k] >= 0) { assertEquals(0, Math.floorMod(v[k] - n.midi, 12)); assertTrue("$i ${v[k]}", v[k] in i.low..i.high) }
        }
    }
}
