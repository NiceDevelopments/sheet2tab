package com.nicedevelopments.vomblatt.harp

import com.nicedevelopments.vomblatt.model.Performance
import com.nicedevelopments.vomblatt.model.Score
import com.nicedevelopments.vomblatt.model.TPQ

/** Vorlieben, für alle Stücke gemeinsam – nur [own] gehört zum Stück. */
data class HarpPrefs(
    val expressive: Boolean = true,
    /** Positionen danach bewerten, was sie in der Tonart hergeben, statt danach, wie dieses Lied darauf liegt. */
    val improvise: Boolean = false,
    /** Mehrklänge: 0 = nur Einzeltöne … 4 = Zungenblock mit bis zu drei abgedeckten Löchern. */
    val level: Int = 3,
    /** Mehrklänge überall statt nur auf betonten und langen Tönen. */
    val everywhere: Boolean = false,
    /** Tonklasse der eigenen Harp (0 = C); null = das Lied bleibt in seiner Tonart, die App nennt die passende Harp. */
    val own: Int? = null,
    val signs: Signs = Signs.MINUS,
)

/** Alles, was die Anzeige und der Klang für ein Stück in einer Position brauchen. */
class HarpPlan(
    val melody: Melody, val options: List<Rating>, position: Int?, val prefs: HarpPrefs,
    /** So viele Oktaven tiefer (−) oder höher (+) als die bequemste Lage der Position. */
    val octave: Int = 0,
) {
    private val notes = melody.notes.map { it.midi to it.length }
    private val comfortable: Rating = options.firstOrNull { it.position == position } ?: options.first()
    private fun at(octave: Int, of: Rating = comfortable) = if (octave == 0) of else Harp.rate(notes, melody.tonic, of.position, of.octave + octave, prefs.expressive, melody.mode.minorLike, prefs.improvise)
    val rating: Rating = at(octave)
    /** Alle Positionen in der gewählten Lage, Reihenfolge wie [options] – so stehen sie in der Auswahl und so bekommt man sie beim Antippen. */
    val ratings: List<Rating> by lazy { options.map { if (it === comfortable) rating else at(octave, it) } }
    /** Liegt eine Oktave tiefer bzw. höher noch mindestens die Hälfte der Töne auf der Harp? */
    val canLower: Boolean by lazy { octave > 0 || reaches(octave - 1) } // zurück zur bequemsten Lage geht immer
    val canRaise: Boolean by lazy { octave < 0 || reaches(octave + 1) }
    private fun reaches(octave: Int) = notes.isNotEmpty() && at(octave).missing * 2 <= notes.size
    val grips: List<Grip> = Harp.grips(
        notes, melody.notes.map { if (prefs.everywhere || it.stressed) it.chord else emptyList() }, rating, prefs.expressive,
        if (melody.hasChords) prefs.level else 0, melody.harmonized,
    ).let { all ->
        // im selben Loch gezogen (-3'' → -3): Der Zug braucht den einzelnen Ton
        fun pulls(a: Int, b: Int): Boolean { val x = all.getOrNull(a)?.way ?: return false; val y = all.getOrNull(b)?.way ?: return false; return x.hole == y.hole && x.draws == y.draws && x.midi != y.midi }
        // Zungenblock dicht an einem Overblow oder Overdraw: so schnell stellt niemand den Mund um – dann nur der Melodieton
        val overs = melody.played.filter { all[it.first].way?.over == true }
        val hurried = if (overs.isEmpty()) emptySet() else melody.played.filter { (i, on, off) -> all[i].blocked > 0 && overs.any { o -> maxOf(o.second - off, on - o.third) < SWITCH } }.map { it.first }.toSet()
        all.mapIndexed { i, g -> if (g.holes.size > 1 && (pulls(i - 1, i) || pulls(i, i + 1) || i in hurried)) Grip(g.way, listOf(g.way!!.hole)) else g }
    }
    /** Tonart der Harp als Tonklasse (0 = C). */
    val harpKey: Int = prefs.own ?: Math.floorMod(melody.tonic - Harp.root(rating.position), 12)
    /** Grundton, in dem das Lied auf dieser Harp klingt. */
    val soundingTonic: Int = Math.floorMod(harpKey + Harp.root(rating.position), 12)
    /** So viele Halbtöne liegt die klingende Tonart über der notierten (0–11). */
    val keyShift: Int = Math.floorMod(soundingTonic - melody.tonic, 12)
    /** Harps liegen von G (tief) bis Fis (hoch). */
    val harpShift: Int = if (harpKey > 6) harpKey - 12 else harpKey
    /** So viele Oktaven klingt es höher (+) oder tiefer (−) als notiert; nur in der Originaltonart sinnvoll. */
    val octaves: Int = Math.floorDiv(rating.shift + harpShift + 6, 12)

    /** Vorzeichen, mit denen das Lied auf dieser Harp klingt: sieben Quinten je Halbton, auf höchstens sechs gebracht. */
    val soundingFifths: Int = fifthsOn(harpKey)
    /** Dasselbe für eine beliebige Harp ([key] als Tonklasse) in dieser Position. */
    fun fifthsOn(key: Int): Int = Math.floorMod(key + Harp.root(rating.position) - melody.tonic, 12).let { up ->
        if (up == 0) melody.fifths else Math.floorMod(melody.fifths + 7 * up + 6, 12) - 6
    }

    /** Tiefstes und höchstes Loch der Melodie. */
    val holes: IntRange? = grips.mapNotNull { it.way?.hole }.let { h -> if (h.isEmpty()) null else h.min()..h.max() }

    private val byChord: Map<Long, Int> = melody.notes.withIndex().associate { (i, n) -> n.chordId to i }
    /** Nummer des Melodietons in diesem Akkord, −1 = gehört nicht zur Melodie. */
    fun indexOf(chordId: Long): Int = byChord[chordId] ?: -1
    fun text(i: Int): String = grips[i].text(prefs.signs)
    /** Text je Akkord für die Tab-Reihe. */
    val tabs: Map<Long, String> = melody.notes.withIndex().associate { (i, n) -> n.chordId to text(i) }

    /** Alles, was die Harp nicht spielt (Begleitung, linke Hand). */
    fun quiet(score: Score): Set<Long> = score.measures.flatMap { m ->
        m.chords.filter { c -> if (c.isRest) c.staff != melody.staff else c.id !in byChord && c.id !in melody.held }.map { it.id }
    }.toSet()

    companion object {
        /** Kurze Pause vor jedem neuen Ton. */
        const val GAP = TPQ / 24
        /** So viele Sekunden braucht der Mund zwischen Zungenblock und Overblow mindestens. */
        const val SWITCH = 1.0

        fun options(melody: Melody, expressive: Boolean, improvise: Boolean = false): List<Rating> =
            Harp.options(melody.notes.map { it.midi to it.length }, melody.tonic, expressive, melody.mode.minorLike, improvise)
    }

    fun tones(i: Int): List<Int> = grips[i].tones.map { it + harpShift }

    /**
     * Was die Harp spielt: gleicher Ablauf wie [full] (Wiederholungen, Tempo), aber nur die Griffe der Melodie.
     * [natural]: Spielweise, [strong] kräftig wie im Blues.
     */
    fun performance(full: Performance, natural: Natural = Natural.OFF, strong: Boolean = false, tempo: Double = 100.0): Performance {
        val byMeasure = melody.notes.indices.groupBy { melody.notes[it].measure }
        val loud = full.notes.groupBy { it.chordId }
        val steps = ArrayList<Natural.Step>()
        for (pm in full.timeline) for (i in byMeasure[pm.measureIndex].orEmpty()) {
            val n = melody.notes[i]
            fun at(t: Int) = pm.toPlayed(full.swing?.at(pm.measureIndex, t, pm.lead) ?: t)
            val start = pm.tick + at(n.tick)
            val end = n.tick + Math.round(n.length * TPQ).toInt()
            val stop = if (end <= pm.notatedLength) pm.tick + at(end) else pm.tick + pm.length + end - pm.notatedLength
            val velocity = loud[n.chordId]?.minByOrNull { kotlin.math.abs(it.tick - start) }?.velocity ?: 72
            // Swing lebt vom vorgezogenen Ton auf der „Und“ und von kurzen Vierteln
            val swings = full.swing?.any == true; val beat = Math.floorMod(n.tick + pm.lead, TPQ)
            val ahead = swings && beat == TPQ / 2 && n.length >= 1
            steps.add(Natural.Step(start, stop, grips[i], velocity, n.chordId, n.stressed || ahead, ahead, swings && beat == 0 && n.length == 1.0))
        }
        return Performance(Natural.notes(steps.sortedBy { it.start }, harpShift, natural, strong, tempo), full.timeline, swing = full.swing)
    }
}
