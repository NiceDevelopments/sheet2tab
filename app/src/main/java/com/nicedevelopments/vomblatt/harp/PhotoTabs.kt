package com.nicedevelopments.vomblatt.harp

import com.nicedevelopments.vomblatt.model.SystemGeom
import kotlin.math.abs

/**
 * Tab-Reihen im Foto: je Notenzeile eine gerade Reihe unter den Noten der Melodie, dort, wo am wenigsten gedruckt ist.
 * Alle Lagen in Pixeln des Fotos.
 */
class PhotoTabs(val rows: List<Row>) {
    /** [notes] = Nummern der Melodietöne, [x] ihre Köpfe; die Reihe folgt der Neigung der Notenlinien. */
    class Row(val notes: IntArray, val x: FloatArray, private val y: Float, private val geom: SystemGeom?, val ls: Float) {
        fun yAt(at: Float): Float = y + (geom?.shiftAt(at) ?: 0f)
        val left: Float get() = geom?.left?.takeIf { it > 0 } ?: (x.first() - 4 * ls)
    }

    companion object {
        /** Schriftgröße in Linienabständen des Fotos und halbe Höhe des Schilds dazu. */
        const val TEXT = 2.1f
        const val HALF = 1.05f

        /** [dark](x, y, halbe Breite, halbe Höhe) = Anteil Druckfarbe in diesem Feld des Fotos. */
        fun of(melody: Melody, systems: List<SystemGeom>, width: Int, dark: (Float, Float, Float, Float) -> Float): PhotoTabs {
            val seen = melody.notes.withIndex().filter { it.value.x != null && it.value.y != null }
            // neue Zeile: anderes System – oder, ohne Seitengeometrie, wenn x zurückspringt
            val lines = ArrayList<Pair<SystemGeom?, ArrayList<IndexedValue<MelodyNote>>>>()
            for (n in seen) {
                val x = n.value.x!!; val y = n.value.y!!
                val g = systems.minByOrNull { g -> val s = g.shiftAt(x); if (y in g.top0 + s..g.bot0 + s) 0f else minOf(abs(y - g.top0 - s), abs(y - g.bot0 - s)) }
                val last = lines.lastOrNull()
                val fresh = last == null || (if (g != null) g !== last.first else x < last.second.last().value.x!! - .15f * width)
                if (fresh) lines.add(g to ArrayList())
                lines.last().second.add(n)
            }
            val rows = lines.map { (g, ns) ->
                val ls = g?.ls ?: (width * .0075f)
                val xs = ns.map { it.value.x!! }; val ys = ns.map { it.value.y!! }
                val shift = xs.map { g?.shiftAt(it) ?: 0f }
                val lowest = ys.indices.maxOf { ys[it] - shift[it] }
                // Gesang hat (und Stimmen im mehrstimmigen Satz haben manchmal) in der Seitengeometrie keine eigene Zeile: dann zählen nur seine Noten
                val middle = ys.indices.map { ys[it] - shift[it] }.sorted()[ys.size / 2]
                val base = if (g != null && melody.staff == 0 && middle in g.top0 - 8 * ls..g.bot0 + 8 * ls) maxOf(g.bot0, lowest) else lowest + ls
                val from = base + (.4f + HALF) * ls
                var best = from; var least = Float.MAX_VALUE
                for (k in 0..24) {
                    val y = from + k * ls / 4
                    val ink = xs.indices.map { dark(xs[it], y + shift[it], ls * 1.3f, ls * HALF) }.average().toFloat() + .0025f * k
                    if (ink < least) { least = ink; best = y }
                }
                Row(IntArray(ns.size) { ns[it].index }, xs.toFloatArray(), best, g, ls)
            }
            return PhotoTabs(rows)
        }
    }
}
