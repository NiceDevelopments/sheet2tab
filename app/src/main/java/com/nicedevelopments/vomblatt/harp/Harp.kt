package com.nicedevelopments.vomblatt.harp

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

/** Wie ein Ton auf der 10-Loch-Harp (Richter, C-Harp) entsteht. */
enum class Kind { BLOW, DRAW, BEND, BLOW_BEND, OVERBLOW, OVERDRAW }

data class Way(val midi: Int, val hole: Int, val kind: Kind, val depth: Int, val cost: Double) {
    val draws: Boolean get() = kind == Kind.DRAW || kind == Kind.BEND || kind == Kind.OVERDRAW
    val over: Boolean get() = kind == Kind.OVERBLOW || kind == Kind.OVERDRAW
    /** Halbton-Bending auf Loch 10. */
    val topBend: Boolean get() = kind == Kind.BLOW_BEND && hole == 10 && depth == 1
    /** Kurzname für Rechner und Tests (o = Overblow/Overdraw); angezeigt wird [Grip.text]. */
    val tab: String get() = (if (draws) "-" else "") + hole + "'".repeat(depth) + (if (over) "o" else "")
}

/**
 * Schreibweise der Tabs in der Anzeige. Entwickler-System (Standard): 4 blasen, -4 ziehen, +6 Overblow, -7* Overdraw.
 * Das andere verbreitete: +4 blasen, 4 ziehen; dort ist das Plus schon vergeben, deshalb +6* und 7*.
 */
enum class Signs { MINUS, PLUS;
    fun of(w: Way): Pair<String, String> = if (this == MINUS) when {
        w.kind == Kind.OVERBLOW -> "+" to ""
        w.kind == Kind.OVERDRAW -> "-" to "*"
        else -> (if (w.draws) "-" else "") to ""
    } else (if (w.draws) "" else "+") to (if (w.over) "*" else "")
}

/** Ein Melodieton als Griff: [holes] aufsteigend, Melodie oben. [way] = null: den Ton gibt es in dieser Position nicht. */
class Grip(val way: Way?, val holes: List<Int>) {
    /** Töne auf der C-Harp. */
    val tones: List<Int> get() {
        val w = way ?: return emptyList()
        return if (holes.size < 2) listOf(w.midi) else holes.map { (if (w.draws) Harp.DRAW else Harp.BLOW)[it - 1] }
    }
    /** So viele Löcher deckt die Zunge ab. */
    val blocked: Int get() = if (holes.size < 2) 0 else holes.last() - holes.first() + 1 - holes.size
    /** -4,5,6 = Nachbarlöcher zusammen, -1_4 = Löcher dazwischen mit der Zunge abdecken. */
    val tab: String get() {
        val w = way ?: return "×"
        return if (holes.size < 2) w.tab else (if (w.draws) "-" else "") + holes.joinToString(if (blocked > 0) "_" else ",")
    }
    /** Was in der App steht: Mehrklänge ohne Komma (-345), nur mit Loch 10 bleibt es (8,9,10). */
    fun text(signs: Signs): String {
        val w = way ?: return "×"
        val (before, after) = signs.of(w)
        return before + (if (holes.size < 2) "${w.hole}" + "'".repeat(w.depth) else holes.joinToString(if (blocked > 0) "_" else if (10 in holes) "," else "")) + after
    }

    companion object {
        private val DIGITS = Regex("[0-9,]+")
        /** Wo in [text] ein kräftiger Strich darunter gehört: die Ziffern eines Mehrklangs (-345) oder die Lücke im Zungenblock (1_4). Einzeltöne: null. */
        fun joined(text: String): IntRange? = text.indexOf('_').takeIf { it >= 0 }?.let { it..it } ?: DIGITS.find(text)?.takeIf { it.value.length > 1 && it.value != "10" }?.range
        /** Der Strich unter [text]: links/rechts etwas mehr oder weniger, Oberkante unter der Grundlinie, Dicke – Anteile an der Schriftgröße. In der Lücke deckt er den dünnen Unterstrich der Schrift ganz zu. */
        class Line(val wider: Float, val at: Float, val thick: Float)
        fun line(text: String) = if ('_' in text) Line(.03f, .03f, .18f) else Line(-.03f, .08f, .13f)
    }
}

/** Bewertung einer Position für ein bestimmtes Lied, bezogen auf eine C-Harp. */
class Rating(
    val position: Int, val octave: Int, val shift: Int, val ease: Double, val expr: Double,
    val missing: Int, val bends: Int, val overs: Int, val path: List<Way?>,
    /** Anteil der Spielzeit ab Loch 8 – dort wird es schrill und fummelig. */
    val high: Double,
    /** Wie leicht sich dieses Lied spielt; [ease] gilt beim Improvisieren für die Position selbst. */
    val songEase: Double = ease,
    /** So viele Oktaven unter der leichtesten Lage der Position ([Harp.options]). */
    val lowered: Int = 0,
)

/**
 * Tab-Rechner: bewertet die echten Töne eines Lieds je Position. Kosten, Vertrautheit und Ausdrucksregeln stammen aus
 * Harmonica Cheatsheet (music/Playability.kt); dort gelten sie für Tonleitern, hier für Melodien.
 * Übertragen aus prototyp/harp.py, Zahl für Zahl abgeglichen in HarpTest.
 */
object Harp {
    val BLOW = intArrayOf(60, 64, 67, 72, 76, 79, 84, 88, 91, 96)
    val DRAW = intArrayOf(62, 67, 71, 74, 77, 81, 83, 86, 89, 93)
    private val OVERBLOW = mapOf(1 to 10.0, 4 to 5.0, 5 to 4.0, 6 to 1.0)
    private val OVERDRAW = mapOf(7 to 10.0, 9 to 5.0, 10 to 6.0)
    private val FAMILIAR = mapOf(1 to 1.0, 2 to 1.0, 3 to .8, 4 to .5, 5 to .5, 12 to .5, 6 to .3, 11 to .2, 10 to .1)
    private const val MIN_EASE = 5.0
    /** Ab diesem Loch wird es schrill und fummelig; so viel der Spielzeit darf dort liegen. */
    private const val HIGH_HOLE = 8
    private const val MAX_HIGH = .25
    /** Ab hier lassen sich die Ziehtöne nicht mehr biegen; liegt mehr als [MAX_UPPER] der Spielzeit dort, lohnt der Blick eine Oktave tiefer ([lower]). */
    private const val UPPER_HOLE = 7
    private const val MAX_UPPER = .15
    private const val LOWER_EASE = 6.5
    /** Derselbe Ton noch einmal, aber in einem anderen Loch (-2 und 3): spielt niemand so. */
    private const val SAME_TONE = .5
    private val BENDABLE = setOf(1, 2, 3, 4, 6)
    /** So viel erreicht ein Lied, dessen tragende Töne fast alle auf biegbaren Zungen liegen (Moll in der 3.). */
    private const val FULL = 6.5

    /** Alle Wege zu jedem Ton. */
    val WAYS: Map<Int, List<Way>> = LinkedHashMap<Int, MutableList<Way>>().apply {
        fun add(m: Int, h: Int, k: Kind, depth: Int, cost: Double) { getOrPut(m) { ArrayList() }.add(Way(m, h, k, depth, cost)) }
        for (i in 0 until 10) {
            val b = BLOW[i]; val d = DRAW[i]; val h = i + 1
            add(b, h, Kind.BLOW, 0, 0.0); add(d, h, Kind.DRAW, 0, 0.0)
            for (k in 1 until d - b) add(d - k, h, Kind.BEND, k, when (k) { 1 -> if (h == 4 || h == 6) 0.5 else 1.5; 2 -> 2.0; else -> 2.5 })
            for (k in 1 until b - d) add(b - k, h, Kind.BLOW_BEND, k, if (k == 1) (if (h == 10) 2.0 else 1.5) else 2.5)
            OVERBLOW[h]?.let { add(d + 1, h, Kind.OVERBLOW, 0, it) }
            OVERDRAW[h]?.let { add(b + 1, h, Kind.OVERDRAW, 0, it) }
        }
    }

    /** Grundton der Position auf der C-Harp als Tonklasse. */
    fun root(position: Int): Int = 7 * (position - 1) % 12

    private fun role(iv: Int) = when (iv) { 0 -> 3.0; 7, 3, 4 -> 2.0; 10, 11 -> 1.0; else -> .5 }

    /** Wie viel sich mit dem Ton machen lässt: biegbare Ziehzunge 1, leichtes Ziehbending 0,7, Sackgasse ein Viertel davon. */
    private fun expression(w: Way, scale: Set<Int>): Double {
        val place = if (w.hole <= 3) .6 else 1.0 // Unterlage zählt weniger: die Mitte trägt
        if (w.kind == Kind.DRAW && w.hole in BENDABLE) return place
        if (w.kind == Kind.BEND && w.cost <= 2) return place * (if (DRAW[w.hole - 1] % 12 in scale) .7 else .175)
        return 0.0
    }

    private val MINOR = listOf(listOf(0, 2, 3, 5, 7, 8, 10), listOf(0, 2, 3, 5, 7, 9, 10))
    private val MAJOR = listOf(listOf(0, 2, 4, 5, 7, 9, 11), listOf(0, 2, 4, 5, 7, 9, 10))

    /** Leiter der Tonart, in der sich das Lied bewegt: die, die mehr davon abdeckt. */
    private fun key(root: Int, share: Map<Int, Double>, minor: Boolean): Set<Int> = (if (minor) MINOR else MAJOR)
        .map { l -> l.map { (root + it) % 12 }.toSortedSet() }
        .maxByOrNull { l -> Math.rint(share.entries.sumOf { if (it.key in l) it.value else 0.0 } * 1e6) }!!

    private val PLACES = listOf(1..3, 4..7, 8..10).map { r -> WAYS.values.flatten().filter { it.hole in r }.groupBy { it.midi % 12 } }

    private val byKey = java.util.concurrent.ConcurrentHashMap<Pair<Int, Set<Int>>, Pair<Double, Double>>()

    /**
     * (Einfachheit, Ausdruck) der Position für die siebenstufige Leiter [key] (Tonklassen auf der C-Harp), unabhängig vom Lied.
     * 1:1 die Wertung aus Harmonica Cheatsheet (music/Playability.kt) – Regeln nur dort ändern und hierher übertragen.
     */
    fun ofPosition(position: Int, key: Set<Int>): Pair<Double, Double> = byKey.getOrPut(position to key) {
        val root = root(position)
        val tones = (0..11).map { (root + it) % 12 }.filter { it in key }
        var penalty = 0.0
        PLACES.forEachIndexed { i, ways ->
            val weight = doubleArrayOf(.5, 1.0, .25)[i]
            val costs = tones.map { t -> ways[t]?.minOf { it.cost } ?: 99.0 }
            penalty += weight * costs.sum()
            if (costs[0] > 0) penalty += 3 * weight // Grundton nur gebogen
            if (i == 1) penalty += 4 * costs.indices.count { costs[it] >= 3 && costs[(it + 1) % costs.size] >= 3 }
        }
        // falsche Töne in der Mitte, schlimmer zwischen zwei richtigen
        fun open(hole: Int) = BLOW[hole - 1] % 12 in key || DRAW[hole - 1] % 12 in key
        for (h in 4..7) for (m in listOf(BLOW[h - 1], DRAW[h - 1])) if (m % 12 !in key) penalty += if (open(h - 1) && open(h + 1)) 2 else 1
        var raw = 0.0
        for (t in tones) for (ways in PLACES.take(2)) raw += role(Math.floorMod(t - root, 12)) * (ways[t]?.maxOf { expression(it, key) } ?: 0.0)
        round1((10 - .4 * (penalty - 2.5)).coerceIn(0.0, 10.0)) to round1(minOf(10.0, raw / 9.08 * 10))
    }

    /**
     * Mehrklang unter dem Melodieton. Stufe 0 = Einzelton, 1 = Nachbarlöcher, 2/3/4 = dazu Zungenblock mit höchstens
     * 1/2/3 abgedeckten Löchern. Nur ungebogene Töne, gleiche Atemrichtung; die Unterstimme darf in einer anderen
     * Oktave liegen als notiert, muss aber zum Akkord gehören.
     */
    fun grip(w: Way?, chord: List<Int>, level: Int): List<Int> {
        if (w == null) return emptyList()
        val h = w.hole
        if (level == 0 || (w.kind != Kind.BLOW && w.kind != Kind.DRAW) || chord.size < 2) return listOf(h)
        val reed = if (w.draws) DRAW else BLOW
        val classes = chord.map { Math.floorMod(it, 12) }.toSet()
        fun value(ls: List<Int>) = ls.size + .2 * ls.count { reed[it - 1] in chord }
        val candidates = ArrayList<Pair<Double, List<Int>>>()
        candidates.add(0.0 to listOf(h))
        val block = ArrayList<Int>().apply { add(h) }
        while (block.size < 3 && block[0] > 1 && reed[block[0] - 2] % 12 in classes) block.add(0, block[0] - 1)
        if (block.size > 1) candidates.add(value(block) + .1 to block)
        for (covered in 1 until level) {
            val l = h - covered - 1
            if (l >= 1 && reed[l - 1] % 12 in classes) candidates.add(value(listOf(l, h)) - .05 * abs(covered - 2) to listOf(l, h))
        }
        return candidates.maxWith { a, b -> a.first.compareTo(b.first).takeIf { it != 0 } ?: a.second[0].compareTo(b.second[0]) }.second
    }

    private class Step(val cost: Double, val way: Way?, val before: Step?)

    /** Leichtester Weg durch die Melodie (Viterbi): Technik + Sprünge + Atemwechsel. */
    private fun path(midis: List<Int>, expressive: Boolean, scale: Set<Int>, chords: List<List<Int>>? = null, level: Int = 0): List<Way?> {
        var best: List<Step> = listOf(Step(0.0, null, null))
        for ((i, m) in midis.withIndex()) {
            val ways = WAYS[m]
            best = if (ways == null) { val s = best.minBy { it.cost }; listOf(Step(s.cost, null, s)) }
            else ways.map { w ->
                var bonus = if (expressive) .3 * expression(w, scale) else 0.0
                if (level > 0) bonus += .35 * (grip(w, chords!![i], level).size - 1)
                var from = best[0]; var least = Double.MAX_VALUE
                for (s in best) {
                    val p = s.way
                    val move = if (p == null) 0.0 else .15 * maxOf(0, abs(w.hole - p.hole) - 1) + (if (w.draws != p.draws) .05 else 0.0) +
                        (if (w.midi == p.midi && w != p) SAME_TONE else 0.0)
                    val c = s.cost + w.cost + move - bonus
                    if (c < least) { least = c; from = s }
                }
                Step(least, w, from)
            }
        }
        val out = arrayOfNulls<Way>(midis.size)
        var s: Step = best.minBy { it.cost }
        for (i in midis.indices.reversed()) { out[i] = s.way; s = s.before!! }
        return out.toList()
    }

    private fun round1(v: Double) = BigDecimal(v).setScale(1, RoundingMode.HALF_EVEN).toDouble()

    /** Hürde im Lied: 6 geht leicht, 5 in Ordnung, 4 schwierig, 1 praktisch unmöglich, Overdraws absolut schwierig. */
    private class Hurdle(val once: Double, val slow: Double, val quick: Double)
    private val WORST = Hurdle(5.0, 80.0, 80.0)
    /** Halbton-Bending auf Loch 10: schwer zu erzielen, aber nicht ganz so schlimm wie ein Overdraw. */
    private val TOP_BEND = Hurdle(3.5, 40.0, 50.0)
    private val HURDLE = mapOf(6 to Hurdle(1.0, .0, .0), 5 to Hurdle(1.0, .0, 10.0), 4 to Hurdle(2.5, 15.0, 30.0))

    /** Abzug: die schwerste Hürde einmal, dazu jede Stelle; kurze (bis zur Achtel) mehr, denn außer der 6 brauchen sie Zeit. */
    private fun overbends(path: List<Way?>, notes: List<Pair<Int, Double>>): Double {
        var most = 0.0; var sum = 0.0
        for ((i, w) in path.withIndex()) if (w != null && (w.over || w.topBend)) {
            val h = if (w.topBend) TOP_BEND else if (w.kind == Kind.OVERBLOW) HURDLE[w.hole] ?: WORST else WORST
            most = maxOf(most, h.once); sum += if (notes[i].second <= .5) h.quick else h.slow
        }
        return most + sum / path.size.coerceAtLeast(1)
    }

    fun rate(notes: List<Pair<Int, Double>>, tonic: Int, position: Int, octave: Int, expressive: Boolean, minor: Boolean = false, improvise: Boolean = false, lowered: Int = 0): Rating {
        val root = root(position)
        val shift = Math.floorMod(root - tonic, 12) + 12 * octave
        val midis = notes.map { it.first + shift }
        val total = notes.sumOf { it.second }.takeIf { it > 0 } ?: 1.0
        val share = HashMap<Int, Double>()
        for ((i, m) in midis.withIndex()) share.merge(Math.floorMod(m, 12), notes[i].second, Double::plus)
        val key = key(root, share, minor)
        val scale = share.filter { it.value / total >= .02 }.keys + key
        val path = path(midis, expressive, scale)
        val played = path.filterNotNull()
        val missing = path.size - played.size
        val n = path.size.coerceAtLeast(1)
        // Einfachheit: mittlere Kosten je Ton; einzelne schwere Techniken wiegen zusätzlich, der gebogene Grundton auch
        val tech = played.sumOf { it.cost } / n
        val hardest = played.maxOfOrNull { it.cost } ?: 0.0
        val leaps = path.zipWithNext().sumOf { (a, b) -> if (a != null && b != null) maxOf(0, abs(a.hole - b.hole) - 1) else 0 }.toDouble() / n
        val lowHigh = played.count { it.hole <= 1 || it.hole >= 9 }.toDouble() / n
        val roots = played.filter { Math.floorMod(it.midi - root, 12) == 0 }
        val badRoot = if (roots.isEmpty()) 0.0 else roots.count { it.cost > 0 }.toDouble() / roots.size
        var ease = 10 - 4 * tech - .3 * maxOf(0.0, hardest - 1) - 1.0 * leaps - 1.5 * lowHigh - 2 * badRoot - 12.0 * missing / n
        ease -= overbends(path, notes)
        if (missing > 0) ease = minOf(ease, 4.0)
        var raw = 0.0; var weight = 0.0
        for ((i, w) in path.withIndex()) if (w != null) {
            val r = role(Math.floorMod(w.midi - root, 12)) * notes[i].second
            raw += r * expression(w, scale); weight += r
        }
        // Nachspielen: zur Hälfte die Töne des Lieds, zur Hälfte die Position selbst. Improvisieren: nur die Position.
        val (easy, strong) = ofPosition(position, key)
        val songEase = round1(ease.coerceIn(0.0, 10.0))
        val expr = if (improvise) strong else if (weight > 0) round1((minOf(10.0, 100 * raw / weight / FULL) + strong) / 2) else 0.0
        return Rating(
            position, octave, shift, if (improvise) easy else songEase, expr, missing,
            played.count { it.kind == Kind.BEND || it.kind == Kind.BLOW_BEND }, played.count { it.over }, path,
            path.indices.sumOf { i -> if ((path[i]?.hole ?: 0) >= HIGH_HOLE) notes[i].second else 0.0 } / total, songEase, lowered,
        )
    }

    /** Griffe für eine bewertete Position in der gewünschten Mehrklang-Stufe. */
    fun grips(notes: List<Pair<Int, Double>>, chords: List<List<Int>>, r: Rating, expressive: Boolean, level: Int, keep: Boolean = false): List<Grip> {
        val onHarp = chords.map { c -> c.map { it + r.shift } }
        val midis = notes.map { it.first + r.shift }
        val path = if (level > 0 && !keep) path(midis, expressive, midis.map { Math.floorMod(it, 12) }.toSet(), onHarp, level) else r.path
        return path.mapIndexed { i, w -> Grip(w, grip(w, onHarp[i], level)) }
    }

    /**
     * Untere Lage vor der oberen: eine Oktave tiefer, wenn dort alle Töne
     * ohne Overbends da sind, es gut zu spielen bleibt und mindestens so viel Ausdruck hergibt.
     */
    private fun lower(notes: List<Pair<Int, Double>>, tonic: Int, rating: Rating, expressive: Boolean, minor: Boolean, improvise: Boolean): Rating {
        val total = notes.sumOf { it.second }.takeIf { it > 0 } ?: 1.0
        var r = rating
        while (r.path.indices.sumOf { i -> if ((r.path[i]?.hole ?: 0) >= UPPER_HOLE) notes[i].second else 0.0 } / total > MAX_UPPER) {
            val down = rate(notes, tonic, r.position, r.octave - 1, expressive, minor)
            val now = if (improvise) rate(notes, tonic, r.position, r.octave, expressive, minor) else r
            if (down.missing > 0 || down.overs > 0 || down.ease < LOWER_EASE || down.expr < now.expr) break
            r = rate(notes, tonic, r.position, r.octave - 1, expressive, minor, improvise, r.lowered + 1)
        }
        return r
    }

    /**
     * Je Position die beste Lage; Reihenfolge = Vorschlag (Wertung + 3 × Vertrautheit). Ausdrucksstark ist gesetzt
     *: Moll immer die 3., Dur die 2. und danach die 12. (Entsprechung der 3.) – in Dur aber nur,
     * wenn das Lied dort bequem liegt: alle Töne da, nicht zu schwer, nicht überwiegend ab Loch 8.
     */
    fun options(notes: List<Pair<Int, Double>>, tonic: Int, expressive: Boolean, minor: Boolean, improvise: Boolean = false): List<Rating> {
        val front = if (!expressive) emptyList() else if (minor) listOf(3) else listOf(2, 12)
        fun fam(r: Rating) = 3 * (FAMILIAR[r.position] ?: 0.0)
        fun whole(r: Rating) = if (r.missing == 0) 1.0 else 0.0
        // beim Improvisieren zählt die Höhe des Lieds nicht
        fun high(r: Rating) = if (improvise) 0.0 else r.high
        fun good(r: Rating) = r.missing == 0 && Math.rint(r.ease) >= MIN_EASE && high(r) <= MAX_HIGH
        fun by(key: (Rating) -> DoubleArray) = Comparator<Rating> { a, b ->
            val x = key(a); val y = key(b)
            x.indices.firstNotNullOfOrNull { i -> x[i].compareTo(y[i]).takeIf { it != 0 } } ?: 0
        }
        val rank = if (expressive) by { doubleArrayOf(whole(it), if (good(it)) 1.0 else 0.0, it.expr + fam(it) - 3 * high(it), it.ease) }
            else by { doubleArrayOf(whole(it), it.ease + fam(it), it.expr) }
        // Lage innerhalb einer Position: Höhe kostet Punkte; zwischen den Positionen zählt bei „einfach“ nur die Leichtigkeit
        val register = if (expressive && !improvise) rank
            else by { doubleArrayOf(whole(it), if (!improvise || it.high <= MAX_HIGH) 1.0 else 0.0, it.songEase - 3 * it.high, it.expr) }
        val best = (1..12).map { p -> (-3..3).map { rate(notes, tonic, p, it, expressive, minor, improvise) }.maxWith(register) }
        fun lead(r: Rating) = front.indexOf(r.position).let { if (it >= 0 && (minor || good(r))) 9 - it else 0 }
        return best.sortedWith { a, b -> (lead(b) - lead(a)).takeIf { it != 0 } ?: rank.compare(b, a) }
            .map { lower(notes, tonic, it, expressive, minor, improvise) } // die Reihenfolge der Positionen bleibt
    }
}
