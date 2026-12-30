package com.nicedevelopments.vomblatt

import com.nicedevelopments.vomblatt.data.Song
import com.nicedevelopments.vomblatt.data.Songbook
import com.nicedevelopments.vomblatt.harp.HarpPlan
import com.nicedevelopments.vomblatt.harp.HarpPrefs
import com.nicedevelopments.vomblatt.harp.Melody
import com.nicedevelopments.vomblatt.harp.Mode
import com.nicedevelopments.vomblatt.model.Accompaniment
import com.nicedevelopments.vomblatt.model.MusicXml
import com.nicedevelopments.vomblatt.model.Performance
import com.nicedevelopments.vomblatt.model.ScoreJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Jedes Lied des Liederbuchs muss sich lesen, tabben und abspielen lassen. */
class SongbookTest {
    private val dir = File("src/main/assets/songbook")
    private val json = File(dir, "index.json").readText()
    private val songs = Songbook.read(json, "de", emptySet(), 2027)
    private fun score(s: Song) = File(dir, "${s.id}.musicxml").inputStream().use { MusicXml.parse(it, s.title) }

    @Test
    fun listMatchesFiles() {
        assertTrue(songs.size >= 110)
        assertEquals(songs.map { it.id }.toSet(), dir.listFiles()!!.filter { it.extension == "musicxml" }.map { it.nameWithoutExtension }.toSet())
        assertEquals(songs.size, songs.map { it.id }.distinct().size)
        assertTrue(songs.all { it.area in Songbook.AREAS })
        assertEquals("Stille Nacht", songs.first { it.id == "silent-night" }.title)
    }

    @Test
    fun alphabetical() {
        fun titles(lang: String) = Songbook.read(json, lang, emptySet(), 2027).map { it.title }
        val de = titles("de"); val en = titles("en")
        fun at(l: List<String>, s: String) = l.indexOfFirst { it.startsWith(s) }.also { assertTrue(s, it >= 0) }
        val order = listOf("Alouette", "Amazing", "Carol of", "Carolina", "Für Elise", "Go Down", "Go Tell", "God Rest", "Greensleeves", "Kanon", "O Tannenbaum", "Ode", "Oh My", "Oh! Susanna", "Stille Nacht", "Yankee").map { at(de, it) }
        assertEquals(order.sorted(), order)
        assertTrue(at(en, "Canon") < at(en, "Silent Night"))
    }

    /** Die Melodie swingt so weit wie die Begleitung: das Achtel nach der punktierten Viertel kommt auf dem letzten Triolenachtel. */
    @Test
    fun charlestonSwings() {
        val sc = score(songs.first { it.id == "charleston" }); val melody = Melody.of(sc, Mode.MAJOR)
        val perf = HarpPlan(melody, HarpPlan.options(melody, true), null, HarpPrefs()).performance(Performance.build(sc))
        val q = com.nicedevelopments.vomblatt.model.TPQ
        assertEquals(listOf(0, q * 5 / 3, 2 * q), perf.notes.take(3).map { it.tick })
        assertTrue(perf.notes.none { it.tick % q == q / 2 })
    }

    @Test
    fun protectedSongsAreHidden() {
        val now = Songbook.read(json, "en", emptySet(), 2026).map { it.id }
        assertTrue("it-had-to-be-you" !in now && "ill-see-you-in-my-dreams" !in now)
        val spain = Songbook.read(json, "en", setOf("DE", "ES"), 2027).map { it.id }
        assertTrue("charleston" !in spain && "oh-susanna" in spain)
        assertEquals(songs.size - 15, spain.size)
        // Fristen laufen von selbst ab, und jedes Land hat seine eigene
        assertTrue("makin-whoopee" in Songbook.read(json, "en", setOf("ES"), 2028).map { it.id })
        val mexico = Songbook.read(json, "en", setOf("MX"), 2027).map { it.id }
        assertTrue("charleston" !in mexico && "makin-whoopee" in mexico)
        val france = Songbook.read(json, "en", setOf("FR"), 2027).map { it.id }
        assertTrue("colonel-bogey" !in france && "happy-birthday" !in france && "chicago" in france && "makin-whoopee" in france)
        assertEquals(songs.size, Songbook.read(json, "en", setOf("DE", "US", "GB"), 2027).size)
    }

    @Test
    fun everySongPlaysOnTheCHarmonica() {
        val problems = ArrayList<String>()
        for (s in songs) {
            val sc = score(s)
            for ((i, m) in sc.measures.withIndex()) {
                val end = m.chords.maxOfOrNull { it.end } ?: 0
                if (end != m.length) problems += "${s.id} Takt ${i + 1}: Noten bis $end, Takt ${m.length}"
            }
            val melody = Melody.of(sc, Mode.valueOf(s.mode))
            for (expressive in listOf(true, false)) {
                val plan = HarpPlan(melody, HarpPlan.options(melody, expressive), s.position, HarpPrefs(expressive = expressive), s.octave)
                if (plan.rating.missing > 0) problems += "${s.id}: ${plan.rating.missing} Töne fehlen (ausdrucksstark $expressive)"
                if (expressive) {
                    if (plan.harpKey != 0) problems += "${s.id}: Harmonika ${plan.harpKey}, Position ${plan.rating.position}"
                    if (plan.octaves != 0) problems += "${s.id}: klingt ${plan.octaves} Oktaven versetzt"
                    if (plan.rating.overs > 0.2 * melody.notes.size) problems += "${s.id}: ${plan.rating.overs} Overblows"
                    val full = Performance.build(sc)
                    val perf = plan.performance(full)
                    if (perf.notes.isEmpty() || perf.notes.any { it.midi !in 60..96 }) problems += "${s.id}: Wiedergabe außerhalb der Harmonika"
                    // Spielweise: gleiche Töne, keiner überlappt den nächsten, Nebentöne bleiben auf der Harmonika
                    if (plan.quiet(sc).isNotEmpty()) problems += "${s.id}: ${plan.quiet(sc).size} Töne bleiben stumm"
                    for (strong in listOf(false, true)) {
                        val alive = plan.performance(full, com.nicedevelopments.vomblatt.harp.Natural(bends = true, scoop = true, slide = true), strong).notes
                        if (alive.map { it.tick to it.midi } != perf.notes.map { it.tick to it.midi }) problems += "${s.id}: Spielweise ändert Töne"
                        if (alive.any { it.length <= 0 || it.expr!!.extras.any { e -> e.midi !in 60..96 } }) problems += "${s.id}: Spielweise außerhalb der Harmonika"
                        if (alive.filter { it.expr!!.glide }.any { g -> alive.none { it.tick < g.tick && it.tick + it.length == g.tick } }) problems += "${s.id}: Bending ohne Vorgänger"
                    }
                    if (sc.chordSymbols.isEmpty() || Accompaniment.build(sc, full, com.nicedevelopments.vomblatt.model.Instrument.PIANO, false, 0).isEmpty()) problems += "${s.id}: keine Begleitung"
                }
            }
            val again = ScoreJson.read(ScoreJson.write(sc))
            if (again.measures.size != sc.measures.size) problems += "${s.id}: Speichern verliert Takte"
        }
        assertEquals(problems.joinToString("\n"), 0, problems.size)
    }
}
