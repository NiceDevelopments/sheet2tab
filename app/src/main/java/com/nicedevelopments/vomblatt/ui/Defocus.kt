package com.nicedevelopments.vomblatt.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import com.nicedevelopments.vomblatt.ui.theme.LocalInk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

/**
 * Hörprobe: Scharf bleibt nur, was in [open] liegt (Bildpunkte), alles andere sieht aus wie außerhalb der Schärfe einer Kameralinse
 *. null = alles scharf. Einmal klein gezeichnet (ein Bildpunkt je dp), dort mit einer Kreisblende weichgezeichnet und
 * vergrößert darübergelegt – läuft damit auf jedem Android gleich, auch ohne RenderEffect (erst ab 12). [key]: neu rechnen, wenn er sich ändert.
 */
@Composable
internal fun Modifier.defocused(open: List<Rect>?, key: Any?): Modifier {
    if (open == null) return this
    val bg = LocalInk.current.bg
    val density = LocalDensity.current.density
    val layer = rememberGraphicsLayer()
    // der erste gezeichnete Durchgang liefert die Vorlage
    val drawn = remember(open, key, bg) { CompletableDeferred<Unit>() }
    var image by remember(open, key, bg) { mutableStateOf<ImageBitmap?>(null) }
    val fade = remember(open, key, bg) { Animatable(0f) }
    LaunchedEffect(drawn) {
        drawn.await()
        image = runCatching {
            val small = layer.toImageBitmap().asAndroidBitmap()
            withContext(Dispatchers.Default) { Lens.defocus(small, open.map { Rect(it.left / density, it.top / density, it.right / density, it.bottom / density) }).asImageBitmap() }
        }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; android.util.Log.w("VomBlatt", "Unschärfe", it) }.getOrNull()
        fade.animateTo(1f, tween(260))
    }
    val sharp = remember(open) { Path().apply { for (r in open) addRect(r.inflate(Lens.EDGE * density)) } }
    return drawWithContent {
        if (!drawn.isCompleted && size.width >= density && size.height >= density) {
            layer.record(IntSize((size.width / density).toInt(), (size.height / density).toInt())) {
                drawRect(bg)
                scale(1 / density, 1 / density, Offset.Zero) { this@drawWithContent.drawContent() }
            }
            drawn.complete(Unit)
        }
        // was gesperrt ist, wird nie scharf gezeichnet, auch nicht während gerechnet wird
        clipPath(sharp) { this@drawWithContent.drawContent() }
        image?.let { drawImage(it, dstSize = IntSize(size.width.toInt(), size.height.toInt()), alpha = fade.value, filterQuality = FilterQuality.Medium) }
    }
}

/** Unschärfe wie bei einer offenen Blende: Jeder Punkt wird zu einer gleichmäßig hellen Scheibe, nicht zu einem Nebel. */
internal object Lens {
    /** Radius der Zerstreuungskreise und Übergang am Rand der scharfen Stelle (dp): schmal, er liegt im Zwischenraum zweier Zeilen. */
    const val RADIUS = 7
    const val EDGE = 4f

    fun defocus(source: Bitmap, open: List<Rect>): Bitmap {
        val b = if (source.config == Bitmap.Config.ARGB_8888) source else source.copy(Bitmap.Config.ARGB_8888, false)
        val w = b.width; val h = b.height
        val px = IntArray(w * h); b.getPixels(px, 0, w, 0, 0, w, h)
        return Bitmap.createBitmap(defocus(px, w, h, open), w, h, Bitmap.Config.ARGB_8888)
    }

    fun defocus(px: IntArray, w: Int, h: Int, open: List<Rect>): IntArray {
        val out = IntArray(w * h) { i -> cover(open, i % w + .5f, i / w + .5f) shl 24 }
        // halbe Breite der Scheibe je Zeile
        val half = IntArray(2 * RADIUS + 1) { val dy = it - RADIUS; sqrt((RADIUS + .5) * (RADIUS + .5) - dy * dy).toInt() }
        val area = half.sumOf { 2 * it + 1 }
        // Summen je Zeile, der Rand setzt sich nach außen fort
        val sums = IntArray((w + 1) * h)
        for (shift in intArrayOf(16, 8, 0)) {
            for (y in 0 until h) { var s = 0; val o = y * (w + 1); for (x in 0 until w) { s += px[y * w + x] shr shift and 0xff; sums[o + x + 1] = s } }
            for (y in 0 until h) for (x in 0 until w) {
                val i = y * w + x
                if (out[i] ushr 24 == 0) continue
                var s = 0
                for (k in half.indices) {
                    val yy = (y + k - RADIUS).coerceIn(0, h - 1); val o = yy * (w + 1)
                    val from = x - half[k]; val to = x + half[k] + 1
                    s += sums[o + minOf(to, w)] - sums[o + maxOf(from, 0)]
                    if (from < 0) s -= from * (px[yy * w] shr shift and 0xff)
                    if (to > w) s += (to - w) * (px[yy * w + w - 1] shr shift and 0xff)
                }
                out[i] = out[i] or ((s / area) shl shift)
            }
        }
        return out
    }

    /** Deckkraft der Unschärfe an einer Stelle: 0 in der scharfen Stelle, 255 ab [EDGE] davon entfernt. */
    fun cover(open: List<Rect>, x: Float, y: Float): Int {
        var least = Float.MAX_VALUE
        for (r in open) {
            val dx = maxOf(r.left - x, 0f, x - r.right); val dy = maxOf(r.top - y, 0f, y - r.bottom)
            least = minOf(least, dx * dx + dy * dy)
            if (least == 0f) return 0
        }
        val t = (sqrt(least) / EDGE).coerceAtMost(1f)
        return Math.round(255 * t * t * (3 - 2 * t))
    }
}
