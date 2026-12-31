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
        /** So lange klingt beim Gleiten jedes Loch dazwischen, so früh beginnt ein Bending-Übergang (Millisekunden). Gemessen an Entwickler-freiem Spiel (30.12.2026): 30–100 ms, meist um 45, jedes Mal anders; die Löcher überlappen sich, sind fast so laut wie das Ziel und werden zum Ziel hin lauter. */
        private const val PASS = 36
        private const val PASS_MORE = 34
        private const val PASS_OVER = 30
        private const val SURGE_FAR = 5f
        private const val EARLY = 55
        private const val EARLY_MORE = 35
        /** Gemessen an Entwickler-Aufnahme (Loch für Loch gerutscht, 30.12.2026): So lange klingen beide Nachbarlöcher zusammen, um so viel kräftiger setzt das neue ein. */
        private const val OVER_DRAW = 35
        private const val OVER_BLOW = 120
        private const val SURGE = 3.5f
        /** Anziehen und Absacken in Cent: gut halb so tief wie aufgenommen, sonst fällt jede Stelle auf. */
        private const val DEEP = 51
        private const val SCOOP = 39
        private const val SAG = 19
        /** Overblows und Overdraws auf Entwickler-Aufnahme (30.12.2026), hier rund ein Viertel so stark (nach dem Hören halbiert): so viele Cent zu tief je Loch, und so viel zu hoch springen sie an, bevor sie auf ihre Stelle fallen. */
        private val FLAT = mapOf(1 to 4, 4 to 6, 5 to 8, 6 to 13, 7 to 5, 9 to 6, 10 to 3)
        private const val POP = 9
        private const val POP_LOW = 18
        /** Mitklingendes Nachbarloch: so leise bis so laut (dB), bei kräftigem Spiel 4 dB mehr; mal mehr, mal weniger, danach um 60 % (8 dB) abgeschwächt. */
        // Er klingt nur beim Ansatz mit und blendet im Lauf des Tons aus (Entwickler: „sehr auffällig“)
        private const val LEAK_MIN = -29f
        private const val LEAK_MAX = -19f
        /** So viele dB leiser als die Melodie sind die mitgespielten Töne eines Mehrklangs. */
        private const val UNDER = 5.0
        /** Beimischung je Ton, im Schnitt 7 %; im Schnitt 30 % klangen nach Akkordeon. */
        private const val BLEND_MIN = .04
        private const val BLEND_MAX = .10

        /** Fester Würfel 0..1 je Stelle und Zweck. */
        private fun dice(at: Int, what: Int): Double {
            var h = at / 7 * 31 + what * 7919; h = h xor (h ushr 15); h *= -0x7a143595; h = h xor (h ushr 13); h *= 0x27d4eb2f; h = h xor (h ushr 16)
            return (h and 0xffffff) / 16777216.0
        }

        /** Unter so vielen Millisekunden bleibt ein Ton, wie er ist: kein Rutschen von ihm weg oder zu ihm hin; rein und gleich wieder raus erst ab [BOTH] („klappert“, Entwickler zu „A Hot Time“, 30.12.2026). */
        private const val ROOM = 330
        private const val BOTH = 750
        private const val BREATH = 1000

        /** [ms] = Millisekunden je Tick, [slid] = zu [a] ist man schon gerutscht. */
        private fun link(a: Step?, b: Step, n: Natural, strong: Boolean, ms: Double, slid: Boolean): Link? {
            val x = a?.grip?.way ?: return null; val y = b.grip.way ?: return null
            if (kotlin.math.abs(b.start - a.end) > TPQ / 48 || a.grip.holes.size > 1 || b.grip.holes.size > 1 || x.over || y.over || x.midi == y.midi) return null
            val far = y.hole - x.hole
            if (a.short) return null
            val held = (a.end - a.start) * ms; val room = n.slide && held >= (if (slid) BOTH else if (kotlin.math.abs(far) == 4) 2 * ROOM else ROOM) && (b.end - b.start) * ms >= ROOM
            // Sprung nach oben: unterwegs streift man die Löcher, auch wenn der Atem dabei wechselt (Entwickler-Aufnahme von „Happy Birthday“)
            if (x.draws != y.draws) return if (room && far in 2..3 && dice(b.start, 1) < .6) Link.SLIDE else null
            return when (kotlin.math.abs(far)) {
                0 -> if (n.bends) Link.BEND else null
                1 -> if (n.slide) Link.NEXT else null
                2, 3, 4 -> if (room && dice(b.start, 1) < (if (strong || far > 0) .85 else .35) * (if (b.stressed) 1.0 else .8)) Link.SLIDE else null
                else -> null
            }
        }

        /** Töne von [steps] (nach Zeit geordnet), um [shift] Halbtöne auf die gewählte Harmonika verschoben. [tempo]: Viertel je Minute – was ein Mensch zwischen den Noten schafft, hängt an der Zeit, nicht am Notenwert. */
        fun notes(steps: List<Step>, shift: Int, n: Natural, strong: Boolean, tempo: Double = 100.0): List<PlayNote> {
            val out = ArrayList<PlayNote>(); val ms = 60000.0 / tempo / TPQ
            val links = arrayOfNulls<Link>(steps.size + 1)
            for (i in 1 until steps.size) links[i] = link(steps[i - 1], steps[i], n, strong, ms, links[i - 1] == Link.SLIDE)
            for ((i, s) in steps.withIndex()) {
                val tones = s.grip.tones.map { it + shift }
                val w = s.grip.way
                if (w == null || tones.isEmpty()) continue
                val from = links[i]
                val next = steps.getOrNull(i + 1)
                val to = links[i + 1]
                val single = tones.size == 1
                // in Vierteln bei 100 je Minute, also in Wirklichkeit eine Dauer
                val lasts = (s.end - s.start) * ms; val beats = lasts / 600
                // vor dem nächsten Ton kurz absetzen, damit Tonwiederholungen zu hören sind
                val gap = if (n.alive) (HarpPlan.GAP * (.8 + .7 * dice(s.start, 2))).toInt() else HarpPlan.GAP
                // nach einem langen Ton holt man Luft
                val breathes = n.alive && to == null && lasts >= BREATH && s.end - s.start >= 2 * TPQ
                val length = if (to != null) next!!.start - s.start else maxOf(TPQ / 12, s.end - s.start - if (breathes) TPQ / 5 else if (s.short && n.alive) TPQ * 3 / 10 else gap)
                val velocity = (s.velocity / tones.size).coerceAtLeast(1)
                if (n == OFF) { for (t in tones) out.add(PlayNote(s.start, length, t, velocity, 0, s.chordId)); continue }

                val extras = ArrayList<Extra>(); var lead = 0
                val natural = (if (w.draws) Harp.DRAW else Harp.BLOW)
                if (from == Link.BEND) {
                    // je weiter der Weg, desto früher los; ein kurzer Ton davor behält seine Zeit
                    val before = steps[i - 1]
                    lead = if ((before.end - before.start) * ms < 300) EARLY else EARLY + EARLY_MORE * (kotlin.math.abs(w.midi - before.grip.way!!.midi) - 1).coerceIn(0, 2)
                }
                val overlap = if (from == Link.NEXT) (if (w.draws) OVER_DRAW else OVER_BLOW) else 0
                if (overlap > 0) lead = overlap
                if (from == Link.SLIDE) {
                    val h = steps[i - 1].grip.way!!.hole
                    val between = if (h < w.hole) (h + 1 until w.hole).toList() else (h - 1 downTo w.hole + 1).toList()
                    val before = steps[i - 1]
                    val pass = if ((before.end - before.start) * ms < 400) PASS else PASS + (PASS_MORE * dice(s.start, 17) * dice(s.start, 18) * 1.5).toInt()
                    lead = between.size * pass
                    between.forEachIndexed { k, hole -> extras.add(Extra(natural[hole - 1] + shift, (if (before.grip.way!!.draws != w.draws) -8f else -4f) + (if (strong) 1f else 0f) + 3f * (k + 1) / between.size, k * pass - lead, pass + PASS_OVER)) }
                }
                // Zungenschlag: drei tiefere Löcher, bevor die Zunge zumacht
                if (n.slap && strong && single && from == null && s.stressed && w.hole >= 4 && w.depth == 0 && !w.over && steps.getOrNull(i - 1)?.grip?.way?.over != true && steps.getOrNull(i + 1)?.grip?.way?.over != true && dice(s.start, 3) < .6) {
                    lead = 24
                    for (hole in w.hole - 3 until w.hole) extras.add(Extra(natural[hole - 1] + shift, -9f, -24, 30))
                }
                // Anziehen von unten: so tief, wie sich die Zunge biegen lässt
                var scoop = 0; var scoopMs = 0
                if (n.scoop && from == null && single && w.depth == 0 && !w.over) {
                    val room = 100 * (kotlin.math.abs(Harp.DRAW[w.hole - 1] - Harp.BLOW[w.hole - 1]) - 1)
                    val bendable = if (w.draws) w.hole in 1..6 else w.hole in 8..10
                    if (bendable && room > 0) {
                        if (strong) { if (beats >= .5 && dice(s.start, 4) < (if (s.stressed) .75 else .35)) { scoop = minOf(room, if (beats >= 1) DEEP else SCOOP); scoopMs = if (beats >= 1) 160 else 110 } }
                        // so spielt Entwickler es, nur flacher: tiefer ansetzen, gut 80 ms dort bleiben, dann loslassen
                        else if (w.draws && beats >= 1 && s.stressed && dice(s.start, 4) < .5) { scoop = SCOOP; scoopMs = 150 }
                    }
                }
                // ein gebogener Ton spricht etwas zu hoch an und sackt auf seine Stelle
                if (n.bends && from == null && single && w.depth > 0) { scoop = -SAG; scoopMs = 110 }
                // jeder frisch angesetzte Ton kommt eine Spur von unten, geblasen mehr als gezogen (gemessen: 41 und 23 Cent, nach 80 und 40 ms da)
                if (n.scoop && scoop == 0 && from == null && single && w.depth == 0 && !w.over) { scoop = ((if (w.draws) 12 else 20) + 16 * dice(s.start, 19)).toInt(); scoopMs = if (w.draws) 45 else 75 }
                val over = w.over && single && n.bends
                if (over) { scoop = if (w.hole <= 3) -POP_LOW else -POP; scoopMs = if (w.hole <= 3) 180 else 130 }
                // Nachbarloch, wo es nicht reibt: nie unter anderthalb Tönen Abstand
                if (n.leak && single && w.depth == 0 && !w.over && lead == 0 && dice(s.start, 5) < (if (strong) .6 else .45)) {
                    val near = listOf(w.hole - 1, w.hole + 1).filter { it in 1..10 }.map { natural[it - 1] }.filter { kotlin.math.abs(it - w.midi) >= 3 }
                    if (near.isNotEmpty()) extras.add(Extra(near[(dice(s.start, 6) * near.size).toInt()] + shift, LEAK_MIN + (LEAK_MAX - LEAK_MIN) * dice(s.start, 16).toFloat() + (if (strong) 4f else 0f), 0, 40, fade = .08f + .1f * dice(s.start, 7).toFloat()))
                }
                val accent = if (!n.alive) 0.0 else (if (s.ahead) 2.0 else if (s.stressed) 1.0 else -1.1) + 2 * (dice(s.start, 8) - .5) +
                    // Spitzentöne nach einem Sprung nach oben kommen am kräftigsten
                    if (from != Link.NEXT && from != Link.SLIDE && w.midi - (steps.getOrNull(i - 1)?.grip?.way?.midi ?: w.midi) >= 4) 1.5 else 0.0
                val late = if (n.alive && from == null && lead == 0) (dice(s.start, 9) * 9).toInt() else 0
                tones.forEachIndexed { k, t ->
                    // Mehrklang: Die Melodie (oben) bleibt fast so laut wie allein, die Töne darunter tragen nur
                    val part = if (single) 0.0 else 10 * kotlin.math.log10(tones.size.toDouble()) - (tones.size - 1) - if (k == tones.lastIndex) 0.0 else UNDER
                    out.add(PlayNote(s.start, length, t, velocity, 0, s.chordId, expr = Expr(
                        glide = from == Link.BEND, tied = from != null, leadMs = lead, scoop = scoop, scoopMs = scoopMs,
                        extras = if (k == 0) extras else emptyList(),
                        vibrato = if (!n.vibrato || s.grip.holes.size > 1) 0f else if (strong) 13f else if (beats >= 1.5) 4f else 0f,
                        cents = (if (n.alive) (8 * (dice(s.start, 10) - .5)).toFloat() else 0f) - if (over) FLAT[w.hole] ?: 0 else 0, db = (accent + part).toFloat(),
                        // Mehrklang: die Löcher sprechen nicht im selben Augenblick an
                        lateMs = late + if (n.alive) k * 5 else 0,
                        // vor einer Pause läuft der Atem aus
                        tail = if (n.alive && to == null && (next == null || next.start - s.end > TPQ / 4)) .05f else 0f,
                        swell = if (n.swell) ((2.0 + 3.2 * minOf(beats, 2.0) / 2) * (.7 + .6 * dice(s.start, 11))).toFloat() else 0f,
                        bent = if (n.bends && single && !w.over) w.depth else 0,
                        fade = if (n.swell && breathes) 9f else 0f,
                        // jeder Ton klingt ein wenig anders
                        hueA = if (n.alive) dice(s.start, 12).toFloat() else 0f, hueB = if (n.alive) dice(s.start, 13).toFloat() else 0f,
                        over = over, blend = if (n.alive && !over) (BLEND_MIN + (BLEND_MAX - BLEND_MIN) * dice(s.start, 14)).toFloat() else 0f, mate = if (dice(s.start, 15) < .5) 0 else 1,
                        overlapMs = overlap, // ein kurzer Ton hat keine Zeit, sich danach zu beruhigen: Er klänge wie abgerissen
                        surge = (if (from == Link.SLIDE) SURGE_FAR else if (from == Link.NEXT) SURGE else 0f) * ((lasts - 150) / 450).coerceIn(.2, 1.0).toFloat(),
                    )))
                }
            }
            return out
        }
    }
}
