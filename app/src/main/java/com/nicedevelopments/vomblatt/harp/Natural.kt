package com.nicedevelopments.vomblatt.harp

import com.nicedevelopments.vomblatt.model.Expr
import com.nicedevelopments.vomblatt.model.Extra
import com.nicedevelopments.vomblatt.model.PlayNote
import com.nicedevelopments.vomblatt.model.TPQ

/**
 * Spielweise der Mundharmonika: was ein Mensch zwischen den Noten macht. Seit Bendings, Anziehen und Gleiten
 * nach echten Aufnahmen klingen, sind sie von sich aus an.
 * Zurückhaltend für Volkslieder, kräftig nur im Blues.
 * Alles hängt an der Stelle im Stück, nicht am Zufall: Zweimal gespielt klingt es gleich.
 */
data class Natural(
    /** Im selben Loch gleitet der Ton (3'' → 3), statt neu angesetzt zu werden. */
    val bends: Boolean = true,
    /** Töne auf biegbaren Zungen von etwas weiter unten anziehen. */
    val scoop: Boolean = true,
    /** Auf demselben Atem ohne Absetzen ins nächste Loch, bei Sprüngen streift man die Löcher dazwischen. */
    val slide: Boolean = true,
    /** Ein Nachbarloch klingt manchmal ganz leise mit. */
    val leak: Boolean = true,
    val vibrato: Boolean = true,
    /** Der Atem trägt den Ton: kräftig ansetzen, nachgeben, wieder anschwellen, auf langen Tönen auslaufen. */
    val swell: Boolean = true,
    /** Zungenschlag: tiefe Löcher schnalzen kurz vor dem Ton (nur bei kräftigem Spiel). */
    val slap: Boolean = true,
    /** Kleine Unterschiede in Lautstärke, Zeitpunkt und Stimmung; betonte Töne etwas lauter. */
    val alive: Boolean = true,
) {
    /** Ein Griff in der Zeit (Ticks ab Stückbeginn). [ahead]: vorgezogen im Swing, [short]: kurzes Viertel im Swing. */
    class Step(val start: Int, val end: Int, val grip: Grip, val velocity: Int, val chordId: Long, val stressed: Boolean, val ahead: Boolean = false, val short: Boolean = false)

    companion object {
        val OFF = Natural(false, false, false, false, false, false, false, false)

        private enum class Link { BEND, NEXT, SLIDE }
        /** So lange klingt beim Gleiten jedes Loch dazwischen, so früh beginnt ein Bending-Übergang (Millisekunden). */
        private const val PASS = 38
        private const val EARLY = 45
        /** Gemessen an Entwickler-Aufnahme (Loch für Loch gerutscht, 30.12.2026): So lange klingen beide Nachbarlöcher zusammen, um so viel kräftiger setzt das neue ein. */
        private const val OVER_DRAW = 35
        private const val OVER_BLOW = 120
        private const val SURGE = 3.5f

        /** Fester Würfel 0..1 je Stelle und Zweck. */
        private fun dice(at: Int, what: Int): Double {
            var h = at / 7 * 31 + what * 7919; h = h xor (h ushr 15); h *= -0x7a143595; h = h xor (h ushr 13); h *= 0x27d4eb2f; h = h xor (h ushr 16)
            return (h and 0xffffff) / 16777216.0
        }

        private fun link(a: Step?, b: Step, n: Natural, strong: Boolean): Link? {
            val x = a?.grip?.way ?: return null; val y = b.grip.way ?: return null
            if (kotlin.math.abs(b.start - a.end) > TPQ / 48 || a.grip.holes.size > 1 || b.grip.holes.size > 1 || x.over || y.over || x.midi == y.midi) return null
            val far = y.hole - x.hole
            if (a.short) return null
            // Sprung nach oben: unterwegs streift man die Löcher, auch wenn der Atem dabei wechselt (Entwickler-Aufnahme von „Happy Birthday“)
            if (x.draws != y.draws) return if (n.slide && far in 2..3 && a.end - a.start >= TPQ / 4 && dice(b.start, 1) < .6) Link.SLIDE else null
            return when (kotlin.math.abs(far)) {
                0 -> if (n.bends) Link.BEND else null
                1 -> if (n.slide) Link.NEXT else null
                2, 3 -> if (n.slide && a.end - a.start >= TPQ / 4 && dice(b.start, 1) < (if (strong || far > 0) .85 else .35) * (if (b.stressed) 1.0 else .8)) Link.SLIDE else null
                else -> null
            }
        }

        /** Töne von [steps] (nach Zeit geordnet), um [shift] Halbtöne auf die gewählte Harmonika verschoben. */
        fun notes(steps: List<Step>, shift: Int, n: Natural, strong: Boolean): List<PlayNote> {
            val out = ArrayList<PlayNote>()
            for ((i, s) in steps.withIndex()) {
                val tones = s.grip.tones.map { it + shift }
                val w = s.grip.way
                if (w == null || tones.isEmpty()) continue
                val from = link(steps.getOrNull(i - 1), s, n, strong)
                val next = steps.getOrNull(i + 1)
                val to = next?.let { link(s, it, n, strong) }
                val single = tones.size == 1
                val beats = (s.end - s.start) / TPQ.toDouble()
                // vor dem nächsten Ton kurz absetzen, damit Tonwiederholungen zu hören sind
                val gap = if (n.alive) (HarpPlan.GAP * (.8 + .7 * dice(s.start, 2))).toInt() else HarpPlan.GAP
                // nach einem langen Ton holt man Luft
                val breathes = n.alive && to == null && beats >= 2
                val length = if (to != null) next.start - s.start else maxOf(TPQ / 12, s.end - s.start - if (breathes) TPQ / 5 else if (s.short && n.alive) TPQ * 3 / 10 else gap)
                val velocity = (s.velocity / tones.size).coerceAtLeast(1)
                if (n == OFF) { for (t in tones) out.add(PlayNote(s.start, length, t, velocity, 0, s.chordId)); continue }

                val extras = ArrayList<Extra>(); var lead = 0
                val natural = (if (w.draws) Harp.DRAW else Harp.BLOW)
                if (from == Link.BEND) lead = EARLY
                val over = if (from == Link.NEXT) (if (w.draws) OVER_DRAW else OVER_BLOW) else 0
                if (over > 0) lead = over
                if (from == Link.SLIDE) {
                    val h = steps[i - 1].grip.way!!.hole
                    val between = if (h < w.hole) (h + 1 until w.hole).toList() else (h - 1 downTo w.hole + 1).toList()
                    lead = between.size * PASS
                    between.forEachIndexed { k, hole -> extras.add(Extra(natural[hole - 1] + shift, if (strong) -4f else if (steps[i - 1].grip.way!!.draws != w.draws) -9f else -5f, k * PASS - lead, PASS + (if (natural === Harp.DRAW) 15 else 25))) }
                }
                // Zungenschlag: drei tiefere Löcher, bevor die Zunge zumacht
                if (n.slap && strong && single && from == null && s.stressed && w.hole >= 4 && w.depth == 0 && !w.over && dice(s.start, 3) < .6) {
                    lead = 24
                    for (hole in w.hole - 3 until w.hole) extras.add(Extra(natural[hole - 1] + shift, -9f, -24, 30))
                }
                // Anziehen von unten: so tief, wie sich die Zunge biegen lässt
                var scoop = 0; var scoopMs = 0
                if (n.scoop && from == null && single && w.depth == 0 && !w.over) {
                    val room = 100 * (kotlin.math.abs(Harp.DRAW[w.hole - 1] - Harp.BLOW[w.hole - 1]) - 1)
                    val bendable = if (w.draws) w.hole in 1..6 else w.hole in 8..10
                    if (bendable && room > 0) {
                        if (strong) { if (beats >= .5 && dice(s.start, 4) < (if (s.stressed) .75 else .35)) { scoop = minOf(room, if (beats >= 1) 130 else 100); scoopMs = if (beats >= 1) 160 else 110 } }
                        // so spielt Entwickler es: einen Halbton tiefer ansetzen, gut 80 ms dort bleiben, dann loslassen
                        else if (w.draws && beats >= 1 && s.stressed && dice(s.start, 4) < .5) { scoop = 100; scoopMs = 150 }
                    }
                }
                // ein gebogener Ton spricht etwas zu hoch an und sackt auf seine Stelle
                if (n.bends && from == null && single && w.depth > 0) { scoop = -50; scoopMs = 110 }
                // Nachbarloch, wo es nicht reibt: nie unter anderthalb Tönen Abstand
                if (n.leak && single && w.depth == 0 && !w.over && lead == 0 && dice(s.start, 5) < (if (strong) .5 else .3)) {
                    val near = listOf(w.hole - 1, w.hole + 1).filter { it in 1..10 }.map { natural[it - 1] }.filter { kotlin.math.abs(it - w.midi) >= 3 }
                    if (near.isNotEmpty()) extras.add(Extra(near[(dice(s.start, 6) * near.size).toInt()] + shift, if (strong) -17f else -21f, 0, if (beats >= 1 && dice(s.start, 7) < .5) 0 else 110))
                }
                val accent = if (!n.alive) 0.0 else (if (s.ahead) 2.0 else if (s.stressed) 1.0 else -1.1) + 2 * (dice(s.start, 8) - .5) +
                    // Spitzentöne nach einem Sprung nach oben kommen am kräftigsten
                    if (w.midi - (steps.getOrNull(i - 1)?.grip?.way?.midi ?: w.midi) >= 4) 1.5 else 0.0
                val late = if (n.alive && from == null && lead == 0) (dice(s.start, 9) * 9).toInt() else 0
                tones.forEachIndexed { k, t ->
                    out.add(PlayNote(s.start, length, t, velocity, 0, s.chordId, expr = Expr(
                        glide = from == Link.BEND, tied = from != null, leadMs = lead, scoop = scoop, scoopMs = scoopMs,
                        extras = if (k == 0) extras else emptyList(),
                        vibrato = if (!n.vibrato || s.grip.holes.size > 1) 0f else if (strong) 13f else if (beats >= 1.5) 6f else 0f,
                        cents = if (n.alive) (8 * (dice(s.start, 10) - .5)).toFloat() else 0f, db = accent.toFloat(),
                        // Mehrklang: die Löcher sprechen nicht im selben Augenblick an
                        lateMs = late + if (n.alive) k * 5 else 0,
                        // vor einer Pause läuft der Atem aus
                        tail = if (n.alive && to == null && (next == null || next.start - s.end > TPQ / 4)) .05f else 0f,
                        swell = if (n.swell) ((1.6 + 2.4 * minOf(beats, 2.0) / 2) * (.7 + .6 * dice(s.start, 11))).toFloat() else 0f,
                        bent = if (n.bends && single && !w.over) w.depth else 0,
                        fade = if (n.swell && breathes) 9f else 0f,
                        overlapMs = over, surge = if (from == Link.NEXT || from == Link.SLIDE) SURGE else 0f,
                    )))
                }
            }
            return out
        }
    }
}
