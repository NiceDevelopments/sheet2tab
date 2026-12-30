package com.nicedevelopments.vomblatt.engrave

import com.nicedevelopments.vomblatt.model.Lyric
import com.nicedevelopments.vomblatt.model.Performance

/** Liedtext am Bildschirm: Es steht nur die Strophe da, die gerade dran ist. */
object Verses {
    fun of(lyrics: List<Lyric>): List<Int> = lyrics.map { it.verse }.distinct().sorted()

    /**
     * Text beim Singen der Strophe [verse]. Was nur einmal gedruckt ist (Refrain, Schluss, Klammer 1), gehört zu jeder Strophe;
     * fehlen mittendrin bloß ein paar Silben, wird dort auf einem Ton weitergesungen und die Stelle bleibt leer.
     */
    fun pick(lyrics: List<Lyric>, verse: Int): List<Lyric> {
        val at = lyrics.groupBy { it.measure to it.tick }.toSortedMap(compareBy({ it.first }, { it.second })).values.toList()
        val own = at.map { s -> s.firstOrNull { it.verse == verse } }
        val out = ArrayList<Lyric>()
        var i = 0
        while (i < at.size) {
            own[i]?.let { out.add(it); i++; continue }
            var j = i
            while (j < at.size && own[j] == null) j++
            if (j - i >= SHARED || i == 0 || j == at.size) for (k in i until j) out.add(at[k].minBy { it.verse })
            i = j
        }
        return out
    }

    /** Durchgänge je Vorspielen: so oft erklingt der am häufigsten wiederholte Takt mit Text. */
    fun perRound(perf: Performance, lyrics: List<Lyric>): Int {
        val sung = lyrics.map { it.measure }.toSet()
        return perf.timeline.filter { it.measureIndex in sung }.groupingBy { it.measureIndex }.eachCount().values.maxOrNull() ?: 1
    }

    /** Der wievielte Durchgang dieses Takts läuft im Abschnitt [played] (ab 0)? */
    fun pass(perf: Performance, played: Int): Int {
        val m = perf.timeline.getOrNull(played)?.measureIndex ?: return 0
        return (0 until played).count { perf.timeline[it].measureIndex == m }
    }

    private const val SHARED = 4
}
