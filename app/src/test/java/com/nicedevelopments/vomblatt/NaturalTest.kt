package com.nicedevelopments.vomblatt

import com.nicedevelopments.vomblatt.harp.DemoSong
import com.nicedevelopments.vomblatt.harp.Natural
import com.nicedevelopments.vomblatt.harp.PlayStyle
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

    @Test
    fun folkIsGentleBluesIsStrong() {
        val soft = notes(all); val strong = notes(all, strong = true)
        assertTrue(soft.maxOf { it.expr!!.scoop } == 100); assertTrue(strong.maxOf { it.expr!!.scoop } >= 100)
        assertTrue(soft.count { it.expr!!.scoop > 0 } < strong.count { it.expr!!.scoop > 0 })
        assertTrue(soft.none { n -> n.expr!!.extras.any { it.at < 0 && it.ms == 30 } })
        assertEquals(soft, notes(all))
        assertTrue(soft.all { it.velocity > 0 && it.length > 0 && Math.abs(it.expr!!.db) <= 4 && Math.abs(it.expr!!.cents) <= 4 })
    }

    @Test
    fun strongOnlyInBlues() {
        val style = PlayStyle()
        assertEquals("bluesharp", style.sound)
        assertFalse(style.strongFor("")); assertTrue(style.strongFor(PlayStyle.BLUES))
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
        val n = PlayStyle().natural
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

    /** Jeder Klang der Auswahl liegt vollständig vor. */
    @Test
    fun soundSetsAreComplete() {
        val dir = File("src/main/assets/harmonica")
        val rows = File(dir, "sets.txt").readLines().filter { it.isNotBlank() }.map { it.split(' ') }
        assertEquals(com.nicedevelopments.vomblatt.audio.HarmonicaBank.NAMES.toSet() - "standard" + "bent", rows.map { it[0] }.toSet())
        for ((set, midi, cents, from, to) in rows) {
            assertTrue("$set $midi", File(dir, "$set/$midi.ogg").length() > 5000)
            assertTrue("$set $midi", Math.abs(cents.toInt()) <= 50 && to.toInt() - from.toInt() > 20000)
        }
        for ((set, r) in rows.groupBy { it[0] }) if (!set.startsWith("bent")) assertTrue(set, (60..96).all { m -> r.any { Math.abs(it[1].toInt() - m) <= 6 } })
    }
}
