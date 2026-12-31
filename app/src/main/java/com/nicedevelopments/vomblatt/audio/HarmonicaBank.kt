package com.nicedevelopments.vomblatt.audio

import android.content.Context
import com.nicedevelopments.vomblatt.audio.SampleBank.Sample
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.nio.ByteOrder

/**
 * Klang der Mundharmonika: die abgenommene Aufnahme (Hohner Special 20 in C, CC0), der einzige der App. Acht einzeln
 * gespielte Töne, dazwischen wird umgestimmt; lange Töne laufen im gehaltenen Teil in einer Schleife weiter. Ganz leise beigemischt werden
 * zwei verwandte Aufnahmen ([MATES], assets/harmonica/<name>, tools/build_harmonica_sets.py, CC0), ihre Schleifen in sets.txt.
 */
class HarmonicaBank(private val context: Context) {

    /** Eine Aufnahme: [cents] Verstimmung, [skip] Sekunden Anblasgeräusch. */
    class Tone(val sample: Sample, val cents: Double, val skip: Double)
    class Set(val name: String, val tones: Map<Int, Tone>) {
        fun near(midi: Int): Tone = tones.getValue(tones.keys.minBy { kotlin.math.abs(it - midi) })
        /** Zwei verwandte Klänge zum leisen Beimischen; kommen nach dem Klang selbst. */
        @Volatile var mates: List<Set> = emptyList()
    }

    /** Gebogene Töne kommen erst nach dem Klang selbst, damit das Abspielen nicht auf sie wartet. */
    @Volatile private var bends: Map<Int, Tone>? = null
    /** Gezogener (heruntergebogener) Ton: von Entwickler auf Harmonikas in G, C und F# eingespielt, zusammen fast jeder Halbton von 56 bis 94 (tools/build_bent.py). */
    fun nearBent(midi: Int): Tone? = bends?.let { b -> b.getValue(b.keys.minBy { kotlin.math.abs(it - midi) }) }
    /** Overblow oder Overdraw, der [midi] am nächsten liegt. */
    fun nearOver(midi: Int): Tone? = overs?.let { o -> o.getValue(o.keys.minBy { kotlin.math.abs(it - midi) }) }
    @Volatile private var overs: Map<Int, Tone>? = null
    private val bendsStarted = java.util.concurrent.atomic.AtomicBoolean()
    private fun loadBends() {
        if (bendsStarted.compareAndSet(false, true)) kotlin.concurrent.thread(name = "bends") {
            runCatching { overs = tones("over") }.onFailure { android.util.Log.e("VomBlatt", "Overblows", it) }
            runCatching { bends = tones("bent") }.onFailure { android.util.Log.e("VomBlatt", "Bendings", it) }
        }
    }

    private class Row(val set: String, val midi: Int, val cents: Double, val from: Int, val to: Int)
    private val rows: List<Row> by lazy {
        context.assets.open("harmonica/sets.txt").bufferedReader().useLines { all -> all.filter { it.isNotBlank() }.map { l -> l.split(' ').let { Row(it[0], it[1].toInt(), it[2].toDouble(), it[3].toInt(), it[4].toInt()) } }.toList() }
    }

    /** Der Klang, sobald er geladen ist. */
    @Volatile var current: Set? = null
        private set

    /** Laden (blockierend, im Hintergrund aufrufen); Bendings und Beimischung folgen von selbst. */
    @Synchronized fun load() {
        if (current != null) return
        val s = Set(STANDARD, TUNE.mapValues { (m, c) -> Tone(looped(decode("harmonica/$m.flac", m)), c, .12) })
        current = s
        loadBends()
        kotlin.concurrent.thread(name = "mates") {
            s.mates = MATES.mapNotNull { m -> runCatching { Set(m, tones(m)) }.onFailure { android.util.Log.e("VomBlatt", "Mundharmonika $m", it) }.getOrNull() }
        }
    }

    private fun tones(name: String): Map<Int, Tone> = rows.filter { it.set == name }.ifEmpty { error("unbekannt") }.associate { r ->
            val s = decode("harmonica/$name/${r.midi}.ogg", r.midi)
            val l = loopIn(r.from, r.to, s.frames)
            r.midi to Tone(Sample(s.data, s.frames, r.midi, loopStart = l.first, loopEnd = l.last), r.cents, .06)
        }

    /** Schleifenende in den Schleifenanfang überblenden: der Rücksprung ist dann nicht zu hören. */
    private fun looped(s: Sample): Sample {
        val start = (LOOP_FROM * 44100).toInt(); val end = (LOOP_TO * 44100).toInt(); val fade = (LOOP_FADE * 44100).toInt()
        if (s.frames <= end + 1) return s
        for (i in 0 until fade) {
            // gleichbleibende Leistung – die beiden Stellen schwingen nicht im Gleichtakt
            val u = Math.PI / 2 * i / fade; val out = kotlin.math.cos(u); val into = kotlin.math.sin(u)
            for (ch in 0..1) {
                val j = 2 * (end - fade + i) + ch
                s.data[j] = (s.data[j] * out + s.data[2 * (start - fade + i) + ch] * into).toInt().coerceIn(-32768, 32767).toShort()
            }
        }
        for (ch in 0..3) s.data[2 * end + ch] = s.data[2 * start + ch]
        return Sample(s.data, s.frames, s.rootMidi, loopStart = start, loopEnd = end)
    }

    companion object {
        const val STANDARD = "standard"
        /** Die im Obertonaufbau ähnlichsten Aufnahmen ohne eigenes Vibrato (gemessen, capture/umbau/klangnah.py). */
        val MATES = listOf("leeoskar", "old")
        /** Aufgenommene Töne (C-Harp, Löcher 1, 2, 3, 4, 5, 6, 7, 8 geblasen) und ihre Verstimmung in Cent. */
        val TUNE = sortedMapOf(60 to -4.0, 64 to -3.0, 67 to -8.0, 72 to 6.0, 76 to -3.0, 79 to 8.0, 84 to 6.0, 88 to 23.0)
        /** Beim Packen fehlen manchen Aufnahmen am Ende ein paar Frames: Die ganze Schleife rückt dann so weit vor, dass sie hineinpasst (sonst läuft ein lang gezogener Ton über das Ende hinaus und die App stürzt ab). */
        fun loopIn(from: Int, to: Int, frames: Int): IntRange { val d = (to + 2 - frames).coerceAtLeast(0); return from - d..to - d }
        /** Aufnahme, die einem MIDI-Ton am nächsten liegt. */
        fun rootFor(midi: Int): Int = TUNE.keys.minBy { kotlin.math.abs(it - midi) }
        private const val LOOP_FROM = 1.2; private const val LOOP_TO = 3.0; private const val LOOP_FADE = 0.12
    }

    private fun decode(asset: String, root: Int): Sample {
        val afd = context.assets.openFd(asset)
        val ex = MediaExtractor()
        ex.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
        afd.close()
        ex.selectTrack(0)
        val fmt = ex.getTrackFormat(0)
        val codec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!)
        codec.configure(fmt, null, null, 0)
        codec.start()
        var out = ShortArray(44100 * 2 * 8)
        var n = 0
        var channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        while (!outputDone) {
            if (!inputDone) {
                val ii = codec.dequeueInputBuffer(2000)
                if (ii >= 0) {
                    val buf = codec.getInputBuffer(ii)!!
                    val size = ex.readSampleData(buf, 0)
                    if (size < 0) {
                        codec.queueInputBuffer(ii, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        codec.queueInputBuffer(ii, 0, size, ex.sampleTime, 0)
                        ex.advance()
                    }
                }
            }
            val oi = codec.dequeueOutputBuffer(info, if (inputDone) 2000 else 0)
            if (oi >= 0) {
                val buf = codec.getOutputBuffer(oi)!!
                buf.position(info.offset); buf.limit(info.offset + info.size)
                val sb = buf.order(ByteOrder.nativeOrder()).asShortBuffer()
                val count = sb.remaining()
                if (channels == 1) {
                    while (n + count * 2 > out.size) out = out.copyOf(out.size * 2)
                    for (i in 0 until count) { val v = sb.get(); out[n++] = v; out[n++] = v }
                } else {
                    while (n + count > out.size) out = out.copyOf(out.size * 2)
                    sb.get(out, n, count); n += count
                }
                codec.releaseOutputBuffer(oi, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
            } else if (oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                channels = codec.outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            }
        }
        codec.stop(); codec.release(); ex.release()
        return Sample(out.copyOf(n), n / 2, root)
    }
}
