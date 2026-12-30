package com.nicedevelopments.vomblatt.harp

import com.nicedevelopments.vomblatt.audio.HarmonicaBank

/** Klang und Spielweise der Mundharmonika, für alle Stücke gemeinsam. */
data class PlayStyle(
    /** Aufnahme ([HarmonicaBank.NAMES]). */
    val sound: String = HarmonicaBank.DEFAULT,
    val natural: Natural = Natural(),
) {
    /** [song]: Stil des Lieds aus dem Liederbuch, leer = kein Blues. */
    /** Kräftig (tiefer angezogen, Zungenschlag, mehr Vibrato) nur im Blues. */
    fun strongFor(song: String) = song == BLUES

    companion object {
        const val BLUES = "blues"
    }
}
