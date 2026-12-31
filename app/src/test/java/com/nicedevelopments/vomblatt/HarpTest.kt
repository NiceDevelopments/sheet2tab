package com.nicedevelopments.vomblatt

import com.nicedevelopments.vomblatt.harp.Harp
import com.nicedevelopments.vomblatt.harp.Grip
import com.nicedevelopments.vomblatt.harp.HarpPlan
import com.nicedevelopments.vomblatt.harp.HarpPrefs
import com.nicedevelopments.vomblatt.harp.Melody
import com.nicedevelopments.vomblatt.harp.Mode
import com.nicedevelopments.vomblatt.harp.Signs
import com.nicedevelopments.vomblatt.model.MusicXml
import com.nicedevelopments.vomblatt.model.Performance
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Harp-Rechner: bekannte Tabs und Abgleich mit dem PC-Prototyp (tools/make_harp_fixtures.py). */
class HarpTest {
    private val dir = File("src/test/resources/harp")
    private val songs = JSONArray(File(dir, "soll.json").readText()).let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
    private fun JSONArray.ints() = (0 until length()).map { getInt(it) }
    private fun JSONArray.strings() = (0 until length()).map { getString(it) }

    private fun tabs(steps: List<Int>, position: Int) =
        Harp.rate(steps.map { 60 + it to 1.0 }, 0, position, 1, false).path.map { it?.tab ?: "x" }

    @Test
    fun knownScales() {
        val major = listOf(0, 2, 4, 5, 7, 9, 11, 12)
        assertEquals(listOf("4", "-4", "5", "-5", "6", "-6", "-7", "7"), tabs(major, 1))
        assertEquals(listOf("-4", "5", "-5", "6", "-6", "-7", "7", "-8"), tabs(listOf(0, 2, 3, 5, 7, 9, 10, 12), 3))
        assertEquals("6o", tabs(listOf(0, 2, 3, 5, 7, 8, 10, 12), 3)[5])
        assertEquals(listOf("-6", "-7", "7", "-8", "8", "-9", "9", "-10"), tabs(listOf(0, 2, 3, 5, 7, 8, 10, 12), 4))
        assertEquals(setOf("-3''"), Harp.WAYS.getValue(69).map { it.tab }.toSet())
        assertEquals(setOf("3", "-2"), Harp.WAYS.getValue(67).map { it.tab }.toSet())
    }

    @Test
    fun suggestions() {
        val minor = listOf(0, 7, 7, 5, 3, 2, 0, 0, 2, 3, 5, 7, 8, 7, 5, 3, 2, 0).map { 60 + it to 1.0 }
        val major = listOf(0, 2, 4, 5, 7, 9, 11, 12).map { 60 + it to 1.0 }
        assertEquals(4, Harp.options(minor, 0, false, true)[0].position)
        assertEquals(3, Harp.options(minor, 0, true, true)[0].position)
        assertEquals(1, Harp.options(major, 0, false, false)[0].position)
        assertEquals(listOf(2, 12), Harp.options(major, 0, true, false).take(2).map { it.position })
    }

    @Test
    fun chordsAndTongueBlocking() {
        val w = Harp.WAYS.values.flatten().associateBy { it.tab }
        fun t(tab: String, chord: List<Int>, level: Int) = w.getValue(tab).let { Grip(it, Harp.grip(it, chord, level)).tab }
        assertEquals("4,5,6", t("6", listOf(72, 76, 79), 1))
        assertEquals("4", t("4", listOf(60, 72), 1))
        assertEquals("1_4", t("4", listOf(60, 72), 3))
        assertEquals("-4_8", t("-8", listOf(74, 86), 4))
        assertEquals("-8", t("-8", listOf(74, 86), 3))
        assertEquals("-3''", t("-3''", listOf(69, 62), 4))
    }

    @Test
    fun notation() {
        val w = Harp.WAYS.values.flatten().associateBy { it.tab }
        fun t(tab: String, s: Signs, vararg holes: Int) = w.getValue(tab).let { Grip(it, if (holes.isEmpty()) listOf(it.hole) else holes.toList()).text(s) }
        assertEquals(listOf("4", "-4", "-3''", "8'", "+6", "-7*"), listOf("4", "-4", "-3''", "8'", "6o", "-7o").map { t(it, Signs.MINUS) })
        assertEquals(listOf("+4", "4", "3''", "+8'", "+6*", "7*"), listOf("4", "-4", "-3''", "8'", "6o", "-7o").map { t(it, Signs.PLUS) })
        assertEquals("-45", t("-5", Signs.MINUS, 4, 5)); assertEquals("-9,10", t("-10", Signs.MINUS, 9, 10)); assertEquals(1..2, Grip.joined("-45")); assertEquals(null, Grip.joined("-10''")); assertEquals(2..2, Grip.joined("+1_4")); assertEquals("+1_4", t("4", Signs.PLUS, 1, 4))
    }

    /** „Memories“ (Entwickler-erstes Foto): Umfang a–g¹ lag in der 2. Position auf den Löchern 6–9 und war viel zu schrill. */
    @Test
    fun staysOutOfTheTopHoles() {
        val bar = listOf(67, 64, 60, 66, 62, 57); val notes = (bar + bar + listOf(67, 64, 59, 66, 62, 57, 67)).map { it to 1.0 }
        for (expressive in listOf(true, false)) {
            val r = Harp.options(notes, 7, expressive, false)[0]
            assertEquals(0, r.missing); assertTrue("${r.position}. bis Loch ${r.path.maxOf { it!!.hole }}", r.path.all { it!!.hole <= 7 })
        }
        // die 2. bleibt wählbar, ist hier aber nicht der Vorschlag; Moll bleibt immer in der 3.
        assertEquals(12, Harp.options(notes, 7, true, false)[0].position)
    }

    /** Oben sind die Bendings tot: untere Lage, wo sie vollständig und ohne Overblows geht (Old Joe Clark). */
    @Test
    fun prefersTheLowerRegister() {
        // Töne und Dauern (Viertel) des ganzen Lieds
        val a = "76 78 79 78 76 74 73:2 76 78 79 78 76:3 76 78 79 78 76 74 73:2 69:.5 71:.5 73:.5 69:.5 71 67 69:3"
        val b = "69 69:.5 71:.5 73 69 76 74 73:2 69 69:.5 71:.5 73 69 71:2 64:2 69 69:.5 71:.5 73 69 76 74 73:2 69:.5 71:.5 73:.5 69:.5 71 67 69:3"
        val notes = "$a $b".split(' ').map { it.substringBefore(':').toInt() to it.substringAfter(':', "1").toDouble() }
        for (expressive in listOf(true, false)) {
            val r = Harp.options(notes, 9, expressive, false).first { it.position == 2 }
            assertEquals(0, r.missing + r.overs); assertTrue("bis Loch ${r.path.maxOf { it!!.hole }}", r.path.all { it!!.hole <= 6 })
            assertEquals(if (expressive) 0 else 1, r.lowered)
        }
    }

    /** Eichwerte aus Harmonica Cheatsheet (PlayabilityTest): Einfachheit und Ausdruck der 1. bis 12. Position. */
    @Test
    fun positionsRatedAsInTheCheatsheet() {
        val want = mapOf(
            listOf(0, 2, 4, 5, 7, 9, 11) to "10.0 3.9, 7.5 8.1, 4.8 10.0, 2.2 9.2, 0.0 3.9, 0.0 2.9, 0.0 2.4, 0.0 1.7, 0.0 1.7, 0.0 3.6, 1.4 6.3, 7.8 5.1",
            listOf(0, 2, 3, 5, 7, 8, 10) to "1.9 2.6, 3.5 6.8, 8.4 9.0, 9.4 6.8, 7.5 5.4, 4.5 8.9, 0.8 7.5, 0.0 4.0, 0.0 2.4, 0.0 1.9, 0.0 1.4, 0.0 2.3",
            listOf(0, 2, 3, 5, 7, 9, 10) to "3.5 3.2, 8.4 6.8, 10.0 10.0, 6.9 6.8, 4.8 6.0, 2.5 8.3, 0.0 4.8, 0.0 2.3, 0.0 2.5, 0.0 0.9, 0.0 2.4, 1.3 3.0",
            listOf(0, 2, 4, 5, 7, 9, 10) to "8.4 3.2, 10.0 8.1, 7.5 10.0, 4.2 9.3, 2.8 6.1, 0.0 4.3, 0.0 2.3, 0.0 2.5, 0.0 1.0, 0.0 2.2, 0.0 5.3, 2.9 5.1",
        )
        for ((scale, line) in want) line.split(", ").forEachIndexed { i, t ->
            val (ease, expr) = t.split(" ").map { it.toDouble() }
            val got = Harp.ofPosition(i + 1, scale.map { (Harp.root(i + 1) + it) % 12 }.toSet())
            assertEquals("$scale ${i + 1}. einfach", ease, got.first, .101); assertEquals("$scale ${i + 1}. Ausdruck", expr, got.second, .101)
        }
    }

    /** Zum Improvisieren hängt der Vorschlag nur an der Tonart: Dur 2., dann 12.; zum Nachspielen zählt das Lied mit. */
    @Test
    fun songOrImprovising() {
        val bar = listOf(67, 64, 60, 66, 62, 57); val memories = (bar + bar + listOf(67, 64, 59, 66, 62, 57, 67)).map { it to 1.0 }
        val free = Harp.options(memories, 7, true, false, true)
        assertEquals(listOf(2, 12, 3), free.take(3).map { it.position })
        assertEquals(listOf(8.1, 5.1, 10.0), free.take(3).map { it.expr })
        assertTrue("nicht in die schrillen Löcher", free[0].path.all { it!!.hole <= 7 })
        assertEquals(12, Harp.options(memories, 7, true, false)[0].position)
    }

    @Test
    fun sameAsPrototype() {
        for (s in songs) {
            val notes = s.getJSONArray("notes").let { a -> (0 until a.length()).map { a.getJSONArray(it).getInt(0) to a.getJSONArray(it).getDouble(1) } }
            val chords = s.getJSONArray("chords").let { a -> (0 until a.length()).map { a.getJSONArray(it).ints() } }
            val minor = s.getString("modus") in setOf("Moll", "Dorisch")
            for (expressive in listOf(false, true)) {
                val want = s.getJSONObject("opt").getJSONArray(if (expressive) "ausdruck" else "einfach")
                val got = Harp.options(notes, s.getInt("tonic"), expressive, minor)
                val free = Harp.options(notes, s.getInt("tonic"), expressive, minor, true)
                assertEquals(s.getString("key"), s.getJSONObject("impro").getJSONArray(if (expressive) "ausdruck" else "einfach").let { l -> (0 until l.length()).map { i -> l.getJSONArray(i).let { x -> listOf(x.getInt(0), x.getInt(1), x.getDouble(2), x.getDouble(3)) } } },
                    free.map { listOf(it.position, it.shift, it.ease, it.expr) })
                for ((i, r) in got.withIndex()) {
                    val o: JSONObject = want.getJSONObject(i); val where = "${s.getString("key")} $expressive ${r.position}."
                    assertEquals(where, o.getInt("p"), r.position); assertEquals(where, o.getInt("shift"), r.shift)
                    assertEquals(where, o.getDouble("ease"), r.ease, 1e-9); assertEquals(where, o.getDouble("expr"), r.expr, 1e-9)
                    assertEquals(where, o.getInt("missing"), r.missing)
                    for (level in 0..4) assertEquals("$where Stufe $level", o.getJSONArray("tabs").getJSONArray(level).strings(), Harp.grips(notes, chords, r, expressive, level).map { it.tab })
                }
            }
        }
    }

    /** Dieselben Blätter durch die Notenlogik der App: Melodie und Tonart wie im Prototyp. */
    @Test
    fun sameMelodyFromTheApp() {
        val report = StringBuilder(); var right = 0; var all = 0
        for (s in songs) {
            val key = s.getString("key")
            val score = File(dir, "$key.musicxml").inputStream().use { MusicXml.parse(it) }
            val mel = Melody.of(score)
            val want = s.getJSONArray("notes").let { a -> (0 until a.length()).map { a.getJSONArray(it).getInt(0) } }
            val got = mel.notes.map { it.midi }
            val same = common(want, got); right += 2 * same; all += want.size + got.size
            val mode = mapOf("Dur" to Mode.MAJOR, "Moll" to Mode.MINOR, "Dorisch" to Mode.DORIAN, "Mixolydisch" to Mode.MIXOLYDIAN)[s.getString("modus")]
            val keyOk = mode == mel.mode && s.getInt("tonic") == mel.tonic
            if (want != got || !keyOk) report.append("$key: $same von ${want.size} (App ${got.size}), Tonart ${s.getInt("tonic")} ${s.getString("modus")} / ${mel.tonic} ${mel.mode}\n")
            // Ablauf: jeder gespielte Ton gehört zu einem Griff, Zeiten steigen
            val plan = HarpPlan(mel, Harp.options(mel.notes.map { it.midi to it.length }, mel.tonic, true, mel.mode.minorLike), null, HarpPrefs())
            val full = Performance.build(score); val perf = plan.performance(full)
            assertEquals(key, full.totalTicks, perf.totalTicks)
            assertTrue(key, perf.notes.all { plan.indexOf(it.chordId) >= 0 && it.midi in plan.tones(plan.indexOf(it.chordId)) })
        }
        File("build/harp-melodie.txt").writeText("${100.0 * right / all} %\n$report")
        assertTrue("${100.0 * right / all} %\n$report", right >= .99 * all)
    }

    @Test
    fun rowOfTabs() {
        val free = com.nicedevelopments.vomblatt.harp.RowPlacer.place(floatArrayOf(20f, 60f, 120f), floatArrayOf(10f, 20f, 10f), 2f, 0f, 200f)
        assertEquals(1f, free.scale); assertEquals(listOf(20f, 60f, 120f), free.x.toList())
        // eng: kleiner und nur so weit geschoben, dass nichts überlappt; nie über den Rand
        val want = floatArrayOf(10f, 20f, 30f, 40f, 95f); val w = FloatArray(5) { 16f }
        val r = com.nicedevelopments.vomblatt.harp.RowPlacer.place(want, w, 1f, 0f, 100f)
        for (i in 1..4) assertTrue(r.x[i] - r.x[i - 1] >= 16f * r.scale + 1f - 1e-3f)
        assertTrue(r.x[0] - 8f * r.scale >= -1e-3f && r.x[4] + 8f * r.scale <= 100f + 1e-3f)
    }

    private fun common(a: List<Int>, b: List<Int>): Int {
        var row = IntArray(b.size + 1)
        for (x in a) { val n = IntArray(b.size + 1); for (j in b.indices) n[j + 1] = if (x == b[j]) row[j] + 1 else maxOf(row[j + 1], n[j]); row = n }
        return row.last()
    }
}

class TopBendTest {
    /** Halbton-Bending auf Loch 10 kostet Punkte, aber weniger als ein Overdraw. */
    @Test
    fun halfStepOnHoleTenIsHardButNotTheWorst() {
        fun ease(top: Int) = com.nicedevelopments.vomblatt.harp.Harp.rate(listOf(84, 86, 88, 91, 88, 86, 84, 88, 91, 88, 86, top).map { it to 1.0 }, 0, 1, 0, true).let { it.ease to it.path.last()!!.tab }
        val (open, a) = ease(96); val (bend, b) = ease(95); val (over, c) = ease(97)
        assertEquals(listOf("10", "10'"), listOf(a, b)); org.junit.Assert.assertTrue(c, c.startsWith("-10") && c.endsWith("o"))
        org.junit.Assert.assertTrue("$open $bend $over", bend < open - 3 && over < bend)
    }
}
