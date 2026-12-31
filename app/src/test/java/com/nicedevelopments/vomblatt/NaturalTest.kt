package com.nicedevelopments.vomblatt

import com.nicedevelopments.vomblatt.harp.Natural
import com.nicedevelopments.vomblatt.model.TPQ
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Spielweise und Klang-Auswahl der Mundharmonika. */
class NaturalTest {
    private val steps = DemoSong.steps
    /** So ist es ab Werk. */
    private val all = Natural()
    private val plain = Natural(bends = false, scoop = false, slide = false)
    private fun notes(n: Natural, strong: Boolean = false) = DemoSong.notes(n, strong)

    @Test
    fun switchedOffPlaysEveryNoteSeparately() {
        val all = notes(Natural.OFF)
        assertTrue(all.all { it.expr == null })
        for (s in steps) assertTrue(all.filter { it.tick == s.start }.all { it.tick + it.length < s.end })
    }

    @Test
    fun bendReleaseGlidesWithoutGap() {
        // -3'' → -3 ganz am Anfang
        val i = steps.indexOfFirst { it.grip.tab == "-3''" }
        val all = notes(Natural.OFF.copy(bends = true))
        val from = all.first { it.tick == steps[i].start }; val to = all.first { it.tick == steps[i + 1].start }
        assertEquals(to.tick, from.tick + from.length)
        assertTrue(to.expr!!.glide && to.expr!!.leadMs > 0)
        assertEquals(2, to.midi - from.midi)
        // gleitet nur im selben Loch
        for ((k, s) in steps.withIndex()) if (all.first { it.tick == s.start }.expr!!.glide) assertEquals(steps[k - 1].grip.way!!.hole, s.grip.way!!.hole)
    }

    /** Rutschen über mehrere Löcher: jedes klingt kurz, überlappt das nächste und wird zum Ziel hin lauter; nicht immer gleich schnell. */
    @Test
    fun wideSlidesPassEveryHole() {
        val ways = com.nicedevelopments.vomblatt.harp.Harp.WAYS.values.flatten()
        fun step(at: Int, tab: String) = Natural.Step(at * TPQ, (at + 1) * TPQ, com.nicedevelopments.vomblatt.harp.Grip(ways.first { it.tab == tab }, listOf(1)), 80, 0, true)
        val hits = (0 until 40).map { Natural.notes(listOf(step(it * 2, "-1"), step(it * 2 + 1, "-4")), 0, all, false)[1].expr!! }.filter { e -> e.extras.any { it.at < 0 } }
        assertTrue("${hits.size}", hits.size > 25)
        for (e in hits) { val (a, b) = e.extras; assertEquals(listOf(67, 71), listOf(a.midi, b.midi)); assertTrue(a.db < b.db && a.at + a.ms > b.at && b.at + b.ms > 0 && a.at == -e.leadMs) }
        assertTrue(hits.map { it.leadMs }.toSet().size > 5 && hits.all { it.leadMs in 72..174 })
    }

    /** „A Hot Time in the Old Town“, Takt 13: Im schnellen Lied wird nicht in einen kurzen Ton hinein- und gleich wieder herausgerutscht, und eine halbe Sekunde ist kein Grund zum Luftholen. */
    @Test
    fun fastSongsStaySmooth() {
        val ways = com.nicedevelopments.vomblatt.harp.Harp.WAYS.values.flatten(); var at = 0
        fun play(tempo: Double): List<com.nicedevelopments.vomblatt.model.PlayNote> { at = 0; return Natural.notes((0 until 10).flatMap { listOf("-3" to 1, "-3''" to 2, "-1" to 1) }.map { (tab, len) -> Natural.Step(at, at + len * TPQ, com.nicedevelopments.vomblatt.harp.Grip(ways.first { it.tab == tab }, listOf(1)), 80, 0, true).also { at += len * TPQ } }, 0, all, false, tempo) }
        val fast = play(208.0); val slow = play(60.0)
        assertTrue(fast.none { n -> n.expr!!.extras.any { it.at < 0 } || n.expr!!.surge > 2f }); assertTrue(slow.any { n -> n.expr!!.extras.any { it.at < 0 } })
        for ((a, b) in fast.zipWithNext()) assertTrue(b.tick - a.tick - a.length <= TPQ / 10)
    }

    /** Mehrklänge kommen auch bei einstimmigen Liedern vor, aus den Akkorden; Melodieweg und Züge im selben Loch bleiben, wie sie sind. */
    @Test
    fun songsHaveChords() {
        val dir = File("src/main/assets/songbook"); val songs = com.nicedevelopments.vomblatt.data.Songbook.read(File(dir, "index.json").readText(), "de", emptySet(), 2027); var with = 0
        for (s in songs) {
            val sc = File(dir, "${s.id}.musicxml").inputStream().use { com.nicedevelopments.vomblatt.model.MusicXml.parse(it, s.title) }
            val m = com.nicedevelopments.vomblatt.harp.Melody.of(sc, com.nicedevelopments.vomblatt.harp.Mode.valueOf(s.mode), harmony = true); val o = com.nicedevelopments.vomblatt.harp.HarpPlan.options(m, true)
            fun grips(level: Int) = com.nicedevelopments.vomblatt.harp.HarpPlan(m, o, s.position, com.nicedevelopments.vomblatt.harp.HarpPrefs(level = level, own = 0), s.octave).grips
            val many = grips(3); val one = grips(0); assertEquals(s.id, one.map { it.way }, many.map { it.way })
            for ((i, g) in many.withIndex()) if (g.holes.size > 1) {
                assertEquals(0, g.way!!.depth); assertEquals(g.way!!.hole, g.holes.last())
                for (n in listOfNotNull(many.getOrNull(i - 1)?.way, many.getOrNull(i + 1)?.way)) assertFalse(s.id, n.hole == g.way!!.hole && n.draws == g.way!!.draws && n.midi != g.way!!.midi)
            }
            if (many.any { it.holes.size > 1 }) with++
        }
        assertTrue("$with", with > 100)
    }

    /** Overblows klingen eigen: dumpfere Aufnahme, zu hoch angesprungen, etwas zu tief – und nur sie. */
    @Test
    fun overblowsHaveTheirOwnVoice() {
        val ways = com.nicedevelopments.vomblatt.harp.Harp.WAYS.values.flatten()
        fun play(tab: String, n: Natural = all) = Natural.notes(listOf(Natural.Step(0, TPQ, com.nicedevelopments.vomblatt.harp.Grip(ways.first { it.tab == tab }, listOf(5)), 80, 0, true)), 0, n, false).single().expr!!
        for (w in ways.filter { it.over }) { val e = play(w.tab); assertTrue(w.tab, e.over && e.scoop in -18..-9 && e.cents in -17f..1f && e.blend == 0f) }
        assertTrue(!play("5").over && !play("5o", plain).over)
    }

    /** Das Nachbarloch klingt mal mehr, mal weniger mit, aber nie laut. */
    @Test
    fun neighbourLeakVaries() {
        val db = (0 until 200).map { Natural.Step(it * TPQ, it * TPQ + TPQ / 2, steps[0].grip, 80, 0, false) }.let { Natural.notes(it, 0, all, false) }.flatMap { it.expr!!.extras }.onEach { assertTrue(it.ms in 1..60 && it.fade in .05f..0.2f) }.map { it.db }
        assertTrue("${db.size}", db.size in 60..120); assertTrue(db.all { it in -29f..-19f } && db.max() - db.min() > 8)
    }

    /** „He hauled aft the“: -3'' → -3 → -3'' ist ein einziger Ton, der hinauf- und wieder hinuntergezogen wird. */
    @Test
    fun upAndDownInOneHoleIsPulled() {
        val bent = steps.first { it.grip.tab == "-3''" }.grip; val open = steps.first { it.grip.tab == "-3" }.grip
        fun step(at: Double, len: Double, g: com.nicedevelopments.vomblatt.harp.Grip) = Natural.Step((at * TPQ).toInt(), ((at + len) * TPQ).toInt(), g, 80, 0, false)
        val n = Natural.notes(listOf(step(0.0, 1.5, bent), step(1.5, .5, open), step(2.0, 1.0, bent)), 0, all, false)
        assertEquals(listOf(false, true, true), n.map { it.expr!!.glide })
        assertEquals(n[1].tick, n[0].tick + n[0].length); assertEquals(n[2].tick, n[1].tick + n[1].length)
        assertTrue(n.drop(1).all { it.expr!!.leadMs >= 80 })
    }

    @Test
    fun folkIsGentleBluesIsStrong() {
        val soft = notes(all); val strong = notes(all, strong = true)
        assertEquals(39, soft.maxOf { it.expr!!.scoop }); assertEquals(51, strong.maxOf { it.expr!!.scoop })
        assertTrue(soft.count { it.expr!!.scoop > 38 } < strong.count { it.expr!!.scoop > 38 })
        assertTrue(soft.none { n -> n.expr!!.extras.any { it.at < 0 && it.ms == 30 } })
        assertEquals(soft, notes(all))
        assertTrue(soft.all { it.velocity > 0 && it.length > 0 && Math.abs(it.expr!!.db) <= (if (it.velocity < 80) 9f else 4f) && Math.abs(it.expr!!.cents) <= 4 })
    }

    /** Kein Ton hat genau die Klangfarbe des vorigen. */
    @Test
    fun everyNoteHasItsOwnHue() {
        val a = notes(all).map { it.expr!!.hueA }; val b = notes(all).map { it.expr!!.hueB }
        for (h in listOf(a, b)) { assertTrue(h.all { it in 0f..1f }); assertTrue(h.min() < .2f && h.max() > .8f) }
        assertTrue(a.zip(b).count { (x, y) -> Math.abs(x - y) > .1f } > a.size / 2)
    }

    /** Nur leise beigemischt, im Schnitt 7 %. */
    @Test
    fun blendStaysSubtle() {
        val e = notes(all).map { it.expr!! }
        assertTrue(e.all { it.blend in .04f..0.1001f } && Math.abs(e.map { it.blend }.average() - .07) < .01)
        assertEquals(setOf(0, 1), e.map { it.mate }.toSet())
        assertEquals(2, com.nicedevelopments.vomblatt.audio.HarmonicaBank.MATES.toSet().size)
    }

    /** Die Schleife bleibt immer in der Aufnahme und gleich lang. */
    @Test
    fun loopsStayInsideTheRecording() {
        val bank = com.nicedevelopments.vomblatt.audio.HarmonicaBank
        assertEquals(100..900, bank.loopIn(100, 900, 1000))
        val l = bank.loopIn(20000, 32721, 32657); assertEquals(12721, l.last - l.first); assertTrue(l.last + 1 < 32657)
    }

    /** Ins Nachbarloch rutschen: beide klingen kurz zusammen (geblasen länger als gezogen), der neue Ton setzt kräftiger ein. */
    @Test
    fun neighbourHolesOverlap() {
        val all = notes(Natural.OFF.copy(slide = true)); var seen = 0
        for ((i, s) in steps.withIndex()) { val e = all.first { it.tick == s.start }.expr!!
            if (e.overlapMs == 0) continue
            val a = steps[i - 1].grip.way!!; val b = s.grip.way!!; seen++
            assertEquals(1, Math.abs(a.hole - b.hole)); assertEquals(a.draws, b.draws)
            assertEquals(e.overlapMs, e.leadMs); assertTrue(e.surge > 0 && if (b.draws) e.overlapMs < 60 else e.overlapMs >= 100)
        }
        assertTrue("$seen", seen > 0)
        assertTrue(notes(plain).all { it.expr!!.overlapMs == 0 && it.expr!!.surge == 0f })
    }

    @Test
    fun bendsScoopAndSlideAreOnByDefault() {
        val n = Natural()
        assertTrue(n.bends && n.scoop && n.slide)
    }

    /** Gebogene Töne wissen, wie tief sie gezogen sind – daran hängt ihr Klang. */
    @Test
    fun bentNotesCarryTheirDepth() {
        val all = notes(all)
        for (s in steps.filter { it.grip.holes.size == 1 }) assertEquals(s.grip.tab, s.grip.way!!.depth, all.first { it.tick == s.start }.expr!!.bent)
        assertTrue(all.any { it.expr!!.bent >= 2 } && notes(plain).all { it.expr!!.let { e -> e.bent == 0 && !e.glide && e.scoop == 0 && e.leadMs == 0 } })
    }

    @Test
    fun demoUsesAllHoles() {
        assertEquals((1..10).toSet(), steps.flatMap { it.grip.holes }.toSet())
        assertTrue(steps.last().end / TPQ in 40..70)
    }

    /** Jeder Klang liegt vollständig vor. */
    @Test
    fun soundSetsAreComplete() {
        val dir = File("src/main/assets/harmonica")
        val rows = File(dir, "sets.txt").readLines().filter { it.isNotBlank() }.map { it.split(' ') }
        assertEquals(com.nicedevelopments.vomblatt.audio.HarmonicaBank.MATES.toSet() + "bent" + "over", rows.map { it[0] }.toSet())
        for ((set, midi, cents, from, to) in rows) {
            assertTrue("$set $midi", File(dir, "$set/$midi.ogg").length() > 5000)
            assertTrue("$set $midi", Math.abs(cents.toInt()) <= 50 && to.toInt() - from.toInt() > if (set == "over") 13000 else 20000)
        }
        for ((set, r) in rows.groupBy { it[0] }) if (set != "bent" && set != "over") assertTrue(set, (60..96).all { m -> r.any { Math.abs(it[1].toInt() - m) <= 6 } })
    }
}
