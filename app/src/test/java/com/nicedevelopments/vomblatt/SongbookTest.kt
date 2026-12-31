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
        assertTrue(songs.size >= 120)
        assertEquals(songs.map { it.id }.toSet(), dir.listFiles()!!.filter { it.extension == "musicxml" }.map { it.nameWithoutExtension }.toSet())
        assertEquals(songs.size, songs.map { it.id }.distinct().size)
        assertTrue(songs.all { it.area in Songbook.AREAS })
        assertEquals("Stille Nacht", songs.first { it.id == "silent-night" }.title)
        for ((l, t) in mapOf("pt" to "Noite Feliz", "id" to "Malam Kudus", "ja" to "きよしこの夜", "en" to "Silent Night", "hi" to "Silent Night"))
            assertEquals(t, Songbook.read(json, l, emptySet(), 2027).first { it.id == "silent-night" }.title)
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
        assertEquals(songs.size - 18, spain.size)
        // Fristen laufen von selbst ab, und jedes Land hat seine eigene
        assertTrue("makin-whoopee" in Songbook.read(json, "en", setOf("ES"), 2028).map { it.id })
        val mexico = Songbook.read(json, "en", setOf("MX"), 2027).map { it.id }
        assertTrue("charleston" !in mexico && "makin-whoopee" in mexico)
        val france = Songbook.read(json, "en", setOf("FR"), 2027).map { it.id }
        assertTrue("colonel-bogey" !in france && "happy-birthday" !in france && "chicago" in france && "makin-whoopee" in france)
        assertEquals(songs.size, Songbook.read(json, "en", setOf("DE", "US", "GB"), 2027).size)
    }

    /** 25 Lieder ganz, überall und aus jedem Bereich; von allen anderen eine Hörprobe, die am Stück erklingt. */
    @Test
    fun freeSongsAndPreviews() {
        val free = songs.filter { it.hear == null }
        assertEquals(26, free.size); assertTrue(free.any { it.id == "bourree-e-minor" }); assertEquals(Songbook.AREAS.toSet(), free.map { it.area }.toSet())
        assertEquals(26, Songbook.read(json, "en", setOf("ES", "FR", "MX", "GT"), 2026).count { it.hear == null })
        for (s in songs) {
            val hear = s.hear ?: continue
            val sc = score(s); assertTrue(s.id, hear.last < sc.measures.size)
            val melody = Melody.of(sc, Mode.valueOf(s.mode))
            val whole = HarpPlan(melody, HarpPlan.options(melody, true), s.position, HarpPrefs(), s.octave).performance(Performance.build(sc)); val part = whole.excerpt(hear)
            assertEquals(s.id, hear.toList(), part.timeline.map { it.measureIndex }.distinct())
            assertEquals(s.id, hear.last, part.timeline.last().measureIndex)
            assertEquals(s.id, 0, part.timeline[0].tick)
            assertTrue(s.id, part.notes.size >= 5 && part.notes.all { it.tick >= 0 && it.tick + it.length <= part.totalTicks })
            assertTrue(s.id, part.totalTicks < .62 * whole.totalTicks)
            val seconds = part.totalTicks.toDouble() / com.nicedevelopments.vomblatt.model.TPQ * 60 / sc.tempo
            assertTrue("${s.id} $seconds", seconds in 4.5..18.0)
            assertTrue(s.id, Accompaniment.build(sc, part, com.nicedevelopments.vomblatt.model.Instrument.PIANO, false, 0).all { it.tick >= 0 && it.tick < part.totalTicks })
        }
    }

    /** Zwischen Zungenblock und Overblow bleibt genug Zeit, in jeder Position und auch über Wiederholungen hinweg. */
    @Test
    fun noTongueBlockNextToAnOverblow() {
        var before = 0; val places = ArrayList<String>(); val bad = ArrayList<String>()
        for (s in songs) {
            val sc = score(s); val melody = Melody.of(sc, Mode.valueOf(s.mode), harmony = true); val options = HarpPlan.options(melody, true)
            val order = Performance.build(sc).timeline
            for (position in listOf(s.position) + options.map { it.position }) {
                val plan = HarpPlan(melody, options, position, HarpPrefs(), if (position == s.position) s.octave else 0); val by = melody.notes.indices.groupBy { melody.notes[it].measure }
                val raw = com.nicedevelopments.vomblatt.harp.Harp.grips(melody.notes.map { it.midi to it.length }, melody.notes.map { if (it.stressed) it.chord else emptyList() }, plan.rating, true, 3, melody.harmonized)
                val lost = raw.indices.filter { raw[it].blocked > 0 && plan.grips[it].blocked == 0 && raw.indices.any { j -> kotlin.math.abs(j - it) < 8 && raw[j].way?.over == true } }
                if (position == s.position && lost.isNotEmpty()) { before += lost.size; places += "${s.title}: ${lost.size}" }
                // in gespielter Reihenfolge nachmessen
                var at = 0.0; val seq = ArrayList<Triple<Double, Double, Int>>()
                for (pm in order) { for (i in by[pm.measureIndex].orEmpty()) { val on = at + melody.notes[i].tick.toDouble() / com.nicedevelopments.vomblatt.model.TPQ; seq.add(Triple(on, on + melody.notes[i].length, i)) }; at += pm.notatedLength.toDouble() / com.nicedevelopments.vomblatt.model.TPQ }
                val overs = seq.filter { plan.grips[it.third].way?.over == true }
                for (b in seq) if (plan.grips[b.third].blocked > 0) for (o in overs) if (maxOf(o.first - b.second, b.first - o.second) * 60 / sc.tempo < HarpPlan.SWITCH - 1e-6) bad += "${s.id} P${plan.rating.position} Takt ${melody.notes[b.third].measure + 1}"
            }
        }
        println("Zungenblocks weniger: $before in ${places.size} Liedern: $places"); println("noch zu dicht: ${bad.distinct()}")
        assertTrue("$bad", bad.isEmpty())
    }

    @Test
    fun freeSongsComeFirst() {
        val l = Songbook.freeFirst(songs, true); val n = songs.count { it.hear == null }
        assertEquals(songs.filter { it.hear == null }, l.take(n)); assertEquals(songs.filter { it.hear != null }, l.drop(n))
        assertEquals(songs, Songbook.freeFirst(songs, false))
    }

    /** Hörprobe im Notenbild: ganze Zeilen, nie das ganze Lied, danach klingt es aus. */
    @Test
    fun previewsAreWholeLines() {
        val wide = ArrayList<String>()
        for (s in songs) {
            val hear = s.hear ?: continue
            val sc = score(s); val full = Performance.build(sc); val fade = com.nicedevelopments.vomblatt.model.TPQ * 4
            for (w in listOf(700f, 1600f)) {
                val l = com.nicedevelopments.vomblatt.engrave.Engraver(16f, { 20f }).layout(sc, w, marginX = 40f, topPad = 20f)
                val lines = l.measures.groupBy { it.system }.toSortedMap().values.map { m -> m.minOf { it.index }..m.maxOf { it.index } }
                val open = com.nicedevelopments.vomblatt.ui.wholeLines(lines, hear)
                assertTrue(s.id, lines.any { it.first == open.first } && lines.any { it.last == open.last })
                val share = (open.last + 1 - open.first).toFloat() / sc.measures.size
                if (share > .7f) wide += "${s.id} $w %.2f".format(share)
                val p = full.excerpt(maxOf(hear.first, open.first)..minOf(hear.last, open.last), open, fade)
                assertTrue(s.id, p.heard.first in open && p.heard.last in open && p.heard.last >= minOf(hear.last, open.last))
                assertEquals(s.id, 0, p.timeline[0].tick)
                val end = p.timeline.last { it.measureIndex == p.heard.last && it.tick < (p.fadeFrom ?: Int.MAX_VALUE) }.let { it.tick + it.length }
                assertEquals(s.id, p.fadeFrom ?: p.totalTicks, end)
                assertTrue(s.id, p.totalTicks - end <= fade)
                assertTrue(s.id, p.notes.all { it.tick + it.length <= p.totalTicks })
            }
        }
        assertTrue("fast ganz offen: $wide", wide.size <= 4)
    }

    @Test
    fun wholeLinesDropTheSmallerEdge() {
        fun f(l: List<IntRange>, h: IntRange) = com.nicedevelopments.vomblatt.ui.wholeLines(l, h)
        val four = listOf(0..3, 4..7, 8..11, 12..15)
        assertEquals(0..7, f(four, 0..4)); assertEquals(4..11, f(four, 7..8)); assertEquals(4..7, f(four, 4..7))
        assertEquals(0..7, f(listOf(0..7, 8..15), 5..8))
        assertEquals(8..15, f(listOf(0..7, 8..15), 7..10))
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

    /** „Einfach“ schlägt oft eine andere Position vor: Die C-Harmonika bleibt trotzdem, die Tonart wandert mit. */
    @Test
    fun easyStaysOnTheCHarmonica() {
        var moved = 0
        for (s in songs) {
            val sc = score(s); val melody = Melody.of(sc, Mode.valueOf(s.mode)); val options = HarpPlan.options(melody, false)
            fun plan(own: Int?) = HarpPlan(melody, options, s.position, HarpPrefs(expressive = false, own = own), s.octave)
            val plan = plan(Song.HARMONICA)
            assertEquals(s.id, 0, plan.harpKey)
            assertEquals(s.id, plan(null).grips.map { it.tab }, plan.grips.map { it.tab })
            assertTrue(s.id, plan.performance(Performance.build(sc)).notes.all { it.midi in 60..96 })
            if (plan(null).harpKey != 0) { moved++; assertTrue(s.id, plan.keyShift != 0) }
        }
        assertTrue("$moved", moved > 0)
    }
}
