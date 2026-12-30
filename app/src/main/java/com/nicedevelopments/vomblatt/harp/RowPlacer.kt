package com.nicedevelopments.vomblatt.harp

/** Verteilt die Tabs einer Zeile nebeneinander: jeder möglichst genau unter seiner Note, keine zwei übereinander. */
object RowPlacer {
    /** [x] = Mitten, [scale] = Verkleinerung der Schrift. */
    class Row(val x: FloatArray, val scale: Float)

    /** Wie klein diese Zeile werden müsste (1 bis 0,7). Alle Zeilen eines Stücks bekommen den kleinsten Wert, damit sie gleich groß sind. */
    fun fit(want: FloatArray, widths: FloatArray, gap: Float): Float {
        val tight = (1 until want.size).map { (want[it] - want[it - 1] - gap) / ((widths[it] + widths[it - 1]) / 2) }.sorted()
        return (tight.getOrNull((tight.size * .15f).toInt()) ?: 1f).coerceIn(.7f, 1f)
    }

    /**
     * [want] = gewünschte Mitten (aufsteigend), [widths] = Textbreiten. Wird es eng, erst kleiner schreiben, dann nur so
     * weit wie nötig schieben (kleinste Quadrate) – innerhalb von [from]..[to], soweit die Reihe hineinpasst.
     */
    fun place(want: FloatArray, widths: FloatArray, gap: Float, from: Float, to: Float, scale: Float = fit(want, widths, gap)): Row {
        val n = want.size
        if (n == 0) return Row(want, 1f)
        val offset = FloatArray(n)
        for (i in 1 until n) offset[i] = offset[i - 1] + (widths[i - 1] + widths[i]) / 2 * scale + gap
        // Blöcke, die sich berühren, bekommen den mittleren Versatz
        val sum = ArrayList<Float>(); val count = ArrayList<Int>()
        for (i in 0 until n) {
            sum.add(want[i] - offset[i]); count.add(1)
            while (sum.size > 1 && sum[sum.size - 2] / count[count.size - 2] > sum.last() / count.last()) {
                val s = sum.removeAt(sum.size - 1); val c = count.removeAt(count.size - 1)
                sum[sum.size - 1] += s; count[count.size - 1] += c
            }
        }
        val lo = from + widths[0] * scale / 2
        val hi = maxOf(lo, to - widths[n - 1] * scale / 2 - offset[n - 1])
        val out = FloatArray(n); var i = 0
        for (b in sum.indices) { val at = (sum[b] / count[b]).coerceIn(lo, hi); repeat(count[b]) { out[i] = at + offset[i]; i++ } }
        return Row(out, scale)
    }
}
