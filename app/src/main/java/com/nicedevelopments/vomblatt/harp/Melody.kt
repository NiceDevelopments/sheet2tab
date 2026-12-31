package com.nicedevelopments.vomblatt.harp

import com.nicedevelopments.vomblatt.model.Accompaniment
import com.nicedevelopments.vomblatt.model.Head
import com.nicedevelopments.vomblatt.model.Score
import com.nicedevelopments.vomblatt.model.TPQ
import kotlin.math.abs
import kotlin.math.sqrt

/** Ein Ton der Melodie. Zeiten [on] und [length] in Vierteln ab Stückbeginn, [tick] im Takt [measure]. */
class MelodyNote(
    val midi: Int, val on: Double, var length: Double, val measure: Int, val tick: Int, val voice: Int,
    val chordId: Long, val noteIndex: Int, val x: Float?, val y: Float?,
) {
    /** Alle Töne, die mit ihm einsetzen (aufsteigend). */
    var chord: List<Int> = emptyList()
    /** Steht auf einer schweren Zeit oder ist lang. */
    var stressed = false
}

enum class Mode(val interval: Int) { MAJOR(0), MINOR(9), DORIAN(2), MIXOLYDIAN(7);
    /** Wird bei der Positionswahl wie Moll behandelt. */
    val minorLike: Boolean get() = this == MINOR || this == DORIAN
}

/**
 * Welche Töne spielt die Harp? Einstimmige Noten: jeder Ton. Gesangszeile über dem Klavier: die Gesangszeile.
 * Klaviersatz: die wahrscheinlichste Melodielinie der rechten Hand. Übertragen aus prototyp/melodie.py (dort an
 * Sätzen mit bekannter Melodie geeicht); die Takte hat hier schon die Notenerkennung in Ordnung gebracht.
 */
class Melody(
    val notes: List<MelodyNote>, val staff: Int, val tonic: Int, val mode: Mode, val fifths: Int,
    /** Akkorde, in denen ein Melodieton nur per Haltebogen weiterklingt. */
    val held: Set<Long> = emptySet(),
    /** Töne in gespielter Reihenfolge mit Wiederholungen: Nummer, Beginn und Ende in Sekunden im notierten Tempo. Ob ein Griffwechsel zu schaffen ist, hängt daran. */
    val played: List<Triple<Int, Double, Double>> = emptyList(),
) {
    /** Gibt es Stellen mit mehreren Tönen zugleich? */
    val hasChords: Boolean get() = notes.any { it.chord.size > 1 }
    /** Die Mehrklänge stammen aus den Akkorden, nicht aus den Noten: Die Melodie bleibt dann auf ihren Löchern. */
    var harmonized = false; private set

    companion object {
        private const val SKIP = .592; private const val SKIP_LONG = .979; private const val SKIP_BEAT = .35
        private const val LOWER = 1.593; private const val LOWER_STEP = .12; private const val LEAP = .29; private const val REGISTER = .178
        private const val VOICE2 = 2.0; private const val CHORD = 1.835; private const val ALONE = 1.5

        /** Kürzere Töne (Sekunden) bleiben einzeln, wenn der Mehrklang aus den Akkorden kommt. */
        private const val TOO_SHORT = .35

        /**
         * Einstimmige Lieder: Unter den Melodieton kommen die Töne des Akkords, der dort gilt (gedruckt oder gefunden, wie bei der Begleitung) –
         * nur wenn er selbst dazugehört. Sonst gab es Mehrklänge fast nirgends (0 von 110 Liedern).
         */
        private fun harmonize(score: Score, line: List<MelodyNote>): Boolean {
            if (line.any { it.chord.size > 1 }) return false
            val german = score.chordSymbols.any { it.text.startsWith("H") || "/H" in it.text }
            val chords = (if (Accompaniment.printed(score)) score.chordSymbols else score.foundChords).map { Triple(it.measure, it.tick, Accompaniment.parse(it.text, german)) }.sortedWith(compareBy({ it.first }, { it.second }))
            for (n in line) {
                if (n.length * 60 / score.tempo.coerceAtLeast(1) < TOO_SHORT) continue
                val h = chords.lastOrNull { it.first < n.measure || it.first == n.measure && it.second <= n.tick }?.third ?: continue
                val classes = h.tones.map { (h.root + it) % 12 }.toSet()
                if (Math.floorMod(n.midi, 12) in classes) n.chord = (n.midi - 12..n.midi).filter { Math.floorMod(it, 12) in classes }
            }
            return true
        }

        private fun played(score: Score, line: List<MelodyNote>): List<Triple<Int, Double, Double>> {
            val by = line.indices.groupBy { line[it].measure }; val beat = 60.0 / score.tempo.coerceAtLeast(1); var at = 0.0
            return com.nicedevelopments.vomblatt.model.Performance.order(score).flatMap { m ->
                val start = at; at += score.measures[m].length.toDouble() / TPQ
                by[m].orEmpty().map { i -> val on = start + line[i].tick.toDouble() / TPQ; Triple(i, on * beat, (on + line[i].length) * beat) }
            }
        }

        /** [known]: bekanntes Tongeschlecht (Liederbuch); sonst entscheidet der Schlusston. [harmony]: Mehrklänge aus den Akkorden des Lieds. */
        fun of(full: Score, known: Mode? = null, harmony: Boolean = false): Melody {
            val score = full.pitched // Trommeln haben keine Tonhöhe
            // Takte, deren Notenwerte nicht aufgehen, dürfen den nächsten Takt nicht überlappen – sonst gerät die Folge durcheinander
            val starts = IntArray(score.measures.size + 1)
            for ((i, m) in score.measures.withIndex()) starts[i + 1] = starts[i] + maxOf(m.length, m.chords.filter { !it.wholeMeasureRest }.maxOfOrNull { it.end } ?: 0)
            fun events(staff: (Int) -> Boolean): List<Pair<MelodyNote, Boolean>> = score.measures.flatMapIndexed { mi, m ->
                m.chords.filter { staff(it.staff) }.flatMap { c ->
                    // gesprochene Töne (Kreuzkopf) und reine Rhythmusstriche spielt die Harp nicht
                    c.notes.withIndex().filter { it.value.head != Head.CROSS && it.value.head != Head.SLASH }.map { (ni, n) ->
                        MelodyNote(n.pitch.midi, (starts[mi] + c.start) / TPQ.toDouble(), c.duration / TPQ.toDouble(), mi, c.start, c.voice, c.id, ni, n.imgX, n.imgY) to n.tieStop
                    }
                }
            }
            fun plays(st: Int) = !full.drumStaff(st) && score.measures.any { m -> m.chords.any { it.staff == st && it.notes.isNotEmpty() } }
            // mehrstimmiger Satz: die oberste Stimme; über dem Klavier eine einstimmige Gesangszeile (nicht das Orgelpedal darunter)
            val voice = if (full.ensemble != null) full.rows.firstOrNull { plays(it) } else score.staves.filter { it >= 2 && it != full.below?.staff && plays(it) }.firstOrNull { st ->
                val cs = score.measures.flatMapIndexed { mi, m -> m.chords.filter { it.staff == st && it.notes.isNotEmpty() }.map { mi to it } }
                cs.isNotEmpty() && cs.all { it.second.notes.size == 1 } && cs.distinctBy { it.first to it.second.start }.size == cs.size
            }
            val staff = voice ?: if (plays(0)) 0 else full.rows.firstOrNull { plays(it) } ?: 0
            // Haltebogen: die Fortsetzung verlängert den gehaltenen Ton
            val free = ArrayList<MelodyNote>()
            val goesOn = HashMap<MelodyNote, MutableList<Long>>()
            for ((x, stop) in events { it == staff }.sortedBy { it.first.on }) {
                val held = if (stop) free.firstOrNull { it.midi == x.midi && abs(it.on + it.length - x.on) < .01 } else null
                if (held != null) { held.length += x.length; goesOn.getOrPut(held) { ArrayList() }.add(x.chordId) } else free.add(x)
            }
            // das Liederbuch enthält nur Melodien: Dort gehört jeder Ton dazu (vorher blieben Töne nach großen Sprüngen blass und stumm)
            val line = if (free.isEmpty()) emptyList() else if (known != null && free.distinctBy { it.on }.size == free.size) free.sortedBy { it.on } else line(free)
            val lengths = line.mapIndexed { i, n -> line.getOrNull(i + 1)?.let { minOf(n.length, it.on - n.on) } ?: n.length }
            for ((i, n) in line.withIndex()) {
                n.length = lengths[i]
                n.chord = free.filter { it.on == n.on }.map { it.midi }.distinct().sorted()
                n.stressed = stressed(score, n)
            }
            val added = harmony && harmonize(full, line)
            val fifths = score.measures.firstOrNull()?.fifths ?: 0
            val major = Math.floorMod(fifths * 7, 12)
            // Schlusston = Grundton, wenn er zu einem üblichen Modus passt und das Blatt nicht mittendrin aufhört
            val last = line.lastOrNull()
            val ended = last != null && (last.length >= 1 || starts.last() / TPQ.toDouble() - last.on - last.length >= .45)
            val mode = known ?: Mode.entries.firstOrNull { ended && it.interval == Math.floorMod(last!!.midi - major, 12) }
                ?: majorOrMinor(events { true }.map { it.first }, major)
            return Melody(line, staff, (major + mode.interval) % 12, mode, fifths, line.flatMap { goesOn[it].orEmpty() }.toSet(), played(score, line)).also { it.harmonized = added }
        }

        private fun median(v: List<Double>): Double { val s = v.sorted(); return if (s.size % 2 == 1) s[s.size / 2] else (s[s.size / 2 - 1] + s[s.size / 2]) / 2 }

        /**
         * Welche Töne bilden die Melodie? Dynamische Suche über alle Notenanfänge: je Anfang einen Ton wählen oder ihn als
         * Begleitung auslassen. Für Melodie spricht: oben liegen, lang sein, auf dem Schlag stehen, in der Lage der Umgebung
         * bleiben, kleine Schritte. Dagegen: neben einem gehaltenen höheren Ton einsetzen, nachgeschlagene Akkorde.
         */
        private fun line(ev: List<MelodyNote>): List<MelodyNote> {
            val at = ev.groupBy { it.on }.toSortedMap()
            val ons = at.keys.toList()
            val tops = ons.map { o -> at.getValue(o).maxBy { it.midi } }
            val pairs = tops.zipWithNext()
            val figure = accompanied(tops)
            val single = at.values.all { it.size == 1 } && pairs.all { (a, b) -> a.on + a.length <= b.on + .01 }
            if (single && pairs.all { (a, b) -> abs(a.midi - b.midi) <= 12 } && !figure) return tops
            // fast nur Einzeltöne, kaum Akkorde: jeder Ton gehört dazu – außer Fülltöne über langen Tönen
            val solo = ons.count { at.getValue(it).size == 1 } >= .9 * ons.size
            val calm = pairs.count { (a, b) -> abs(a.midi - b.midi) <= 12 } >= .95 * (tops.size - 1)
            val apart = pairs.count { (a, b) -> a.on + a.length > b.on + .01 } <= .05 * tops.size
            val fills = pairs.count { (a, b) -> a.length >= 1 && b.length <= .5 && b.midi - a.midi >= 5 }
            if (solo && calm && apart && fills < 3 && !figure) return tops

            fun register(i: Int): Int {
                val near = tops.filter { abs(it.on - ons[i]) <= 4 }.sortedBy { it.midi }
                val half = near.sumOf { it.length } / 2
                var s = 0.0
                for (t in near) { s += t.length; if (s >= half) return t.midi }
                return near.last().midi
            }
            val usual = median(ons.map { at.getValue(it).size.toDouble() })
            class State(val cost: Double, val note: MelodyNote?, val before: State?)
            var states = LinkedHashMap<Int?, State>().apply { put(null, State(0.0, null, null)) } // letzter Melodieton → günstigste Folge
            for ((i, o) in ons.withIndex()) {
                val c = at.getValue(o).sortedBy { -it.midi }
                val top = c[0]; val reg = register(i)
                val next = LinkedHashMap<Int?, State>()
                fun put(k: Int?, s: State) { val old = next[k]; if (old == null || s.cost < old.cost) next[k] = s }
                val sounding = ev.filter { it.on < o - .01 && it.on + it.length > o + .01 }
                for ((key, st) in states) {
                    val p = st.note
                    val covered = p != null && p in sounding && p.midi > top.midi
                    var skip = if (covered) 0.0 else SKIP + SKIP_LONG * minOf(top.length, 2.0) + (if (abs(o - Math.rint(o)) < .01) SKIP_BEAT else 0.0)
                    if (c.size > maxOf(1.0, usual) && top.midi < reg - 2) skip -= CHORD
                    if (c.size == 1 && sounding.isEmpty() && top.midi <= reg + 4) skip += ALONE // einzelner Ton in der Stille = Melodie
                    put(key, State(st.cost + skip, p, st.before))
                    for ((j, n) in c.take(4).withIndex()) {
                        var k = if (j == 0) 0.0 else LOWER + LOWER_STEP * (top.midi - n.midi)
                        if (p != null) k += LEAP * maxOf(0, abs(n.midi - p.midi) - 4)
                        k += REGISTER * maxOf(0, abs(n.midi - reg) - 5)
                        if (covered) k += 1.5 else if (sounding.any { it.midi > n.midi }) k += .8
                        if (n.voice != 1 && (sounding.any { it.voice == 1 } || c.any { it.voice == 1 })) k += VOICE2
                        put(n.midi, State(st.cost + k, n, st))
                    }
                }
                states = next
            }
            val out = ArrayList<MelodyNote>()
            var s: State? = states.values.minBy { it.cost }
            while (s != null) { s.note?.let { out.add(it) }; s = s.before }
            return out.reversed()
        }

        /** Einstimmig notiert, aber Melodieton + gebrochene Begleitung: viele kurze Töne weit unter den langen. */
        private fun accompanied(tops: List<MelodyNote>): Boolean {
            val long = tops.filter { it.length >= 1 }.map { it.midi.toDouble() }; val short = tops.filter { it.length <= .5 }.map { it.midi.toDouble() }
            return long.size >= 4 && short.size > tops.size * .45 && median(long) - median(short) >= 5
        }

        /** Schwer sind die Eins, im 4er-Takt auch die Mitte, in 6/8 und 12/8 jede punktierte Viertel. Auftakt zählt vom Taktende her. */
        private fun stressed(score: Score, n: MelodyNote): Boolean {
            val m = score.measures[n.measure]
            val full = m.full / TPQ.toDouble(); val length = m.length / TPQ.toDouble()
            val heavy = if (m.beatType == 8 && m.beats % 3 == 0 && m.beats > 3) 1.5 else if (m.beats == 4) full / 2 else full
            var p = n.tick / TPQ.toDouble()
            if (n.measure == 0 && length < full - .01) p += full - length
            val r = p % heavy
            return minOf(r, heavy - r) < .01 || n.length >= 2
        }

        // Krumhansl: Gewicht der Stufen
        private val MAJOR_P = doubleArrayOf(6.35, 2.23, 3.48, 2.33, 4.38, 4.09, 2.52, 5.19, 2.39, 3.66, 2.29, 2.88)
        private val MINOR_P = doubleArrayOf(6.33, 2.68, 3.52, 5.38, 2.6, 3.53, 2.54, 4.75, 3.98, 2.69, 3.34, 3.17)

        /** Dur oder paralleles Moll: welches Tonprofil passt besser zu allen Tönen (beide Hände)? */
        private fun majorOrMinor(all: List<MelodyNote>, major: Int): Mode {
            val h = DoubleArray(12)
            for (x in all) h[Math.floorMod(x.midi - major, 12)] += x.length
            if (h.toSet().size < 2) return Mode.MAJOR
            fun fit(p: DoubleArray, iv: Int): Double {
                val v = DoubleArray(12) { h[(it + iv) % 12] }
                val mv = v.average(); val mp = p.average()
                return (0 until 12).sumOf { (v[it] - mv) * (p[it] - mp) } / sqrt(v.sumOf { (it - mv) * (it - mv) } * p.sumOf { (it - mp) * (it - mp) })
            }
            return if (fit(MINOR_P, 9) > fit(MAJOR_P, 0)) Mode.MINOR else Mode.MAJOR
        }
    }
}
