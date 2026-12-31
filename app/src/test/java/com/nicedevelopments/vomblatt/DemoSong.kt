package com.nicedevelopments.vomblatt

import com.nicedevelopments.vomblatt.harp.Grip
import com.nicedevelopments.vomblatt.harp.Harp
import com.nicedevelopments.vomblatt.harp.Natural
import com.nicedevelopments.vomblatt.model.PlayNote
import com.nicedevelopments.vomblatt.model.TPQ

/** Probelied für die Spielweise: eigene kleine Melodie durch alle zehn Löcher, mit Bendings und zwei Mehrklängen. */
object DemoSong {
    /** Griff:Viertel, „r“ = Pause; ein Komma verbindet Löcher zu einem Mehrklang. */
    private const val TABS =
        "1:.5 2:.5 -2:1 -3'':.5 -3:.5 4:1 " + "-3:.5 -3'':.5 -2:2 r:1 " +
        "-1:.5 -2'':.5 -3'':.5 4:.5 -4:1 -4':.5 -4:.5 " + "4:.5 -3:.5 4:2 r:1 " +
        "5:.5 6:.5 -6:1.5 6:.5 5:.5 -4:.5 " + "5:.5 -5:.5 5:.5 -4:.5 4:1.5 r:.5 " +
        "6:.5 -6:.5 -7:.5 7:.5 -8:.5 8:1.5 " + "9:.5 8:.5 -8:.5 7:.5 -9:.5 9:1 8:.5 " + "10:.5 9:.5 8:.5 -8:.5 7:1.5 r:.5 " +
        "-6:.5 -6':.5 6:.5 5:.5 -4:.5 -3'':.5 -2:.5 -3:.5 " + "3,4,5:1 -3,4,5:1 1,2,3,4:3"

    val steps: List<Natural.Step> = ArrayList<Natural.Step>().apply {
        var at = 0
        for ((i, t) in TABS.split(" ").withIndex()) {
            val (tab, beats) = t.split(":"); val length = Math.round(beats.toDouble() * TPQ).toInt()
            grip(tab)?.let { add(Natural.Step(at, at + length, it, 80, i.toLong(), at % (2 * TPQ) == 0 || length >= 1.5 * TPQ)) }
            at += length
        }
    }

    private fun grip(tab: String): Grip? {
        if (tab == "r") return null
        val holes = tab.trim('-', '\'').split(",").map { it.toInt() }; val top = (if (tab[0] == '-') "-" else "") + holes.last() + "'".repeat(tab.count { it == '\'' })
        return Grip(Harp.WAYS.values.flatten().first { it.tab == top }, holes)
    }

    fun notes(n: Natural, strong: Boolean): List<PlayNote> = Natural.notes(steps, 0, n, strong)
}
