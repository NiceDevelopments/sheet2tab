package com.nicedevelopments.vomblatt.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.nicedevelopments.vomblatt.model.Instrument
import com.nicedevelopments.vomblatt.model.Performance
import com.nicedevelopments.vomblatt.model.PlayNote
import com.nicedevelopments.vomblatt.model.Sounds
import com.nicedevelopments.vomblatt.model.TPQ
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/**
 * Eigener Sampler mit Sequenzer im Audio-Thread: Töne starten blockgenau (1,5 ms), dazu leiser Raumhall.
 * Aus NoteScan übernommen (Name geblieben). Die Melodie spielt die Mundharmonika oder ein anderes Instrument ([Sounds.right]),
 * die Begleitung aus den Akkorden läuft als zweite Tonliste mit.
 */
class PianoEngine(context: Context) {

    val bank = SampleBank(context.applicationContext)

    private val sr = 44100
    private val chunk = 64
    private val maxVoices = 64

    private val track: AudioTrack
    private val latencyFrames: Int

    // --- Zustand, nur im Audio-Thread verändert ---
    private val voices = Array(maxVoices) { Voice() }
    private var perf: Performance? = null
    private var tick = 0.0
    private var nextIdx = 0
    @Volatile private var sounds = Sounds.HARMONICA
    /** Klingende Tonhöhe je Ton von [perf] mit den Klängen [sounds]. */
    private var voicing = IntArray(0)
    private var band: List<PlayNote> = emptyList()
    /** Lautstärke der Begleitung: Akkorde, Bass ([Sounds.bandMix]). */
    private var bandMix = 0.35f to 0.6f
    private var nextBand = 0
    private var nextPedal = 0
    private var pedalDown = false
    private var nextBeat = 0.0
    private var beatCount = 0
    private val reverb = Reverb()
    private var silentChunks = 0

    // --- Steuerung von außen ---
    private val commands = ConcurrentLinkedQueue<() -> Unit>()
    private val lock = ReentrantLock()
    private val wake = lock.newCondition()

    @Volatile var bpm: Double = 100.0
    @Volatile var playRight = true
    @Volatile var playLeft = true
    /** Weitere Stimmen über dem Klavier (Gesang …). */
    @Volatile var playVoice = true
    @Volatile var metronome = false
    /** Vor dem Start einen Takt vorzählen. */
    @Volatile var withCountIn = false
    @Volatile var loop: IntRange? = null
    /** Übungsschleife: nach jeder Runde um [climbBy] schneller, bis [climbTo] erreicht ist (0 = aus). */
    @Volatile var climbTo = 0
    @Volatile var climbBy = 0
    private val _rounds = MutableStateFlow(0)
    /** Zählt die Rücksprünge der Schleife; danach steht in [bpm] das neue Tempo. */
    val rounds: StateFlow<Int> = _rounds
    @Volatile private var playingFlag = false

    private val _playing = MutableStateFlow(false)
    val playing: StateFlow<Boolean> = _playing

    /** Aktuelle Hörposition in Ticks (um die Ausgabelatenz zurückgerechnet). */
    @Volatile var positionTick: Double = 0.0
        private set

    /** Zeitpunkt der letzten Positionsmeldung und Ticks je Nanosekunde – der Audio-Thread meldet nur schubweise. */
    private class Heard(val tick: Double, val nano: Long, val rate: Double, val limit: Double)
    @Volatile private var heard = Heard(0.0, 0L, 0.0, 0.0)

    /** Es läuft, aber das Stück steht noch: Vorzählen oder die Zeit, bis der erste Ton aus dem Lautsprecher kommt. */
    val waiting: Boolean get() = playingFlag && heard.rate <= 0.0

    /** Hörposition genau zum Bild [nano]: seit der letzten Meldung im selben Tempo weitergerechnet, nie über das Erzeugte hinaus. */
    fun heardAt(nano: Long): Double {
        val h = heard
        val p = positionTick
        if (!playingFlag || h.rate <= 0.0 || h.tick != p) return p
        return (p + (nano - h.nano).coerceIn(0L, 150_000_000L) * h.rate).coerceAtMost(maxOf(p, h.limit))
    }

    /** Nur Testfassung: liegt files/tap im App-Speicher, landet alles Gespielte in files/tap.f32 (44,1 kHz, Stereo, Float). */
    private val tap = if (com.nicedevelopments.vomblatt.BuildConfig.DEBUG && java.io.File(context.filesDir, "tap").exists())
        java.io.File(context.filesDir, "tap.f32").outputStream().buffered(1 shl 16) else null
    private val clickHi = click(2300.0)
    private val clickLo = click(1600.0)

    init {
        val minBuf = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_FLOAT)
        track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sr)
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minBuf, chunk * 8 * 8))
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        latencyFrames = track.bufferSizeInFrames
        Thread(::run, "piano-audio").apply { priority = Thread.MAX_PRIORITY; isDaemon = true; start() }
    }

    // ------------------------------------------------------------------ API

    /** Neues Stück: von vorn. [keep]: dasselbe Stück nach einer Korrektur – Stelle und Wiedergabe laufen weiter. */
    fun setPerformance(p: Performance, keep: Boolean = false, at: Int? = null) = post {
        countIn = 0; overFor = null
        voicing = sounds.voicing(p.notes); band = emptyList()
        if (keep && perf != null) {
            val was = playingFlag
            // Vorhörtöne (staff −1) der Korrektur klingen aus, nur die alte Fassung verstummt
            for (v in voices) if (v.active && v.staff >= 0) v.release(0.08)
            val here = at?.toDouble() ?: tick
            perf = p
            seekInternal(here)
            playingFlag = was
        } else {
            stopAll(fast = true)
            perf = p
            seekInternal(0.0)
            playingFlag = false; _playing.value = false
        }
    }

    /** Klänge und Begleitung für das Stück [p]; gilt ab dem nächsten Ton, die Wiedergabe läuft weiter. */
    fun setSounds(s: Sounds, p: Performance, accompaniment: List<PlayNote>, mix: Pair<Float, Float>) {
        val v = s.voicing(p.notes)
        post {
            if (perf !== p) return@post
            for (o in voices) if (o.active && (o.staff >= Sounds.BAND_CHORDS || o.staff >= 0 && s.of(o.staff) != sounds.of(o.staff))) o.release(0.08)
            sounds = s; voicing = v; band = accompaniment; bandMix = mix; overFor = null
            nextBand = firstFrom(band, tick)
        }
    }

    fun play() = post {
        val p = perf ?: return@post
        val lp = loop
        if (tick >= overAt(p) - 1) seekInternal(lp?.first?.toDouble() ?: 0.0)
        // außerhalb der Schleife angehalten oder gespult: am Schleifenanfang beginnen
        if (lp != null && (tick < lp.first || tick >= lp.last)) seekInternal(lp.first.toDouble())
        if (withCountIn) startCountIn(p)
        playingFlag = true; _playing.value = true
    }

    /** Ende des Stücks: kurz nach dem letzten Ton, mit Begleitung am Ende dieses Takts. Danach stehen höchstens noch Takte, in denen die Harp schweigt. */
    private fun overAt(p: Performance): Int {
        if (p.fadeFrom != null) return p.totalTicks
        if (p === overFor) return over
        val last = p.notes.maxOfOrNull { it.tick + it.length } ?: p.totalTicks
        val bar = if (band.isEmpty()) null else p.playedAt((last - 1).coerceAtLeast(0))?.let { it.tick + it.length }
        over = maxOf(last + TPQ / 4, bar ?: 0).coerceAtMost(p.totalTicks); overFor = p
        return over
    }
    private var overFor: Performance? = null
    private var over = 0

    fun pause() = post { pauseNow() }

    private fun pauseNow() {
        // an der zuletzt gehörten Stelle stehen bleiben (nicht an der schon erzeugten, noch nicht hörbaren) – sonst
        // springt der Balken beim Anhalten vor, und beim Weiterspielen fehlt ein Stück
        val heard = if (countIn > 0) tick else positionTick
        playingFlag = false; countIn = 0
        stopAll(fast = false)
        if (heard in 0.0..tick) seekInternal(heard)
        _playing.value = false // erst jetzt: die Anzeige liest danach schon die gehörte Stelle
    }

    fun seek(t: Int) = post {
        val p = perf; val start = listOf(0, loop?.first ?: 0).firstOrNull { atStart(t, it) }
        if (p != null && start != null && playingFlag && withCountIn) {
            // Zurück an den Anfang: neu vorzählen. Der Finger auf der Zeitleiste meldet dieselbe Stelle mehrfach – nur einmal beginnen
            if (countIn > 0 && tick == start.toDouble()) return@post
            stopAll(fast = true); seekInternal(start.toDouble()); startCountIn(p)
        } else { countIn = 0; stopAll(fast = true); seekInternal(t.toDouble()) }
    }

    /** Einzelnen Ton sofort anspielen, z. B. beim Antippen einer Note. */
    fun preview(midi: Int, velocity: Int = 80, seconds: Double = 0.9) = post {
        val inst = sounds.of(0)
        startNote(inst, Sounds.fit(midi, inst), velocity, endTick = Double.NaN, staff = -1, releaseAfterFrames = (seconds * sr).toInt())
    }

    private fun post(cmd: () -> Unit) {
        commands.add(cmd)
        lock.withLock { wake.signal() }
    }

    // ------------------------------------------------------------------ Audio-Thread

    private fun run() {
        val out = FloatArray(chunk * 2)
        var started = false
        while (true) {
            while (true) { val c = commands.poll() ?: break; c() }

            val idle = !playingFlag && voices.none { it.active } && silentChunks > sr / chunk * 3
            if (idle) {
                // nach dem Anhalten: alten Zeitstempel verwerfen – sonst rechnet der Neustart kurz mit falscher Hörposition
                if (started) { track.pause(); track.flush(); started = false; framesWritten = 0L; histN = 0; tsFrame = -1L; tsCount = 0 }
                lock.withLock { if (commands.isEmpty()) wake.await() }
                silentChunks = 0
                continue
            }
            if (!started) { track.play(); started = true }

            val chunkTick = tick
            val chunkTpf = if (countIn > 0) 0.0 else ticksPerFrame()
            sequence()
            render(out)
            tap?.let { t -> val b = java.nio.ByteBuffer.allocate(out.size * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN); b.asFloatBuffer().put(out); t.write(b.array()) }
            // merken, welcher Takt-Tick zu welchem ausgegebenen Sample gehört
            val slot = histN % HIST
            histFrame[slot] = framesWritten; histTick[slot] = chunkTick; histTpf[slot] = chunkTpf
            histPlaying[slot] = playingFlag
            histN++
            track.write(out, 0, out.size, AudioTrack.WRITE_BLOCKING)
            framesWritten += chunk
            updatePosition()
        }
    }

    // Zuordnung ausgegebener Samples → Ticks (Ringpuffer), für die genaue Hörposition
    private val HIST = 2048
    private val histFrame = LongArray(HIST)
    private val histTick = DoubleArray(HIST)
    private val histTpf = DoubleArray(HIST)
    private val histPlaying = BooleanArray(HIST)
    private var histN = 0
    private var framesWritten = 0L
    private val ts = android.media.AudioTimestamp()
    private var tsFrame = -1L
    private var tsNano = 0L
    private var tsCount = 0

    /**
     * Hörposition: das Sample, das gerade wirklich aus dem Lautsprecher kommt (Zeitstempel des Audiosystems,
     * schließt Mixer- und Treiberverzögerung ein), zurück in Ticks übersetzt.
     */
    private fun updatePosition() {
        if (tsCount++ % 16 == 0 && track.getTimestamp(ts)) { tsFrame = ts.framePosition; tsNano = ts.nanoTime }
        val presented = if (tsFrame >= 0) tsFrame + ((System.nanoTime() - tsNano) * sr / 1e9).toLong()
        else framesWritten - latencyFrames
        if (!playingFlag) { stand(tick); return }
        if (com.nicedevelopments.vomblatt.BuildConfig.DEBUG && tsCount % 700 == 1) android.util.Log.d("VomBlatt",
            "Hörposition: erzeugt %.1f, hörbar %.1f Ticks, Verzug %.0f ms (Zeitstempel %s)".format(
                tick, positionTick, (tick - positionTick) / ticksPerFrame() / sr * 1000, if (tsFrame >= 0) "ja" else "nein"))
        // passenden Eintrag suchen (rückwärts, die jüngsten zuerst)
        val n = minOf(histN, HIST)
        for (k in 1..n) {
            val i = (histN - k) % HIST
            if (histFrame[i] <= presented) {
                if (!histPlaying[i]) { stand(histTick[i]); return }
                positionTick = (histTick[i] + (presented - histFrame[i]) * histTpf[i]).coerceAtMost(tick)
                heard = Heard(positionTick, System.nanoTime(), histTpf[i] * sr / 1e9, tick)
                return
            }
        }
        stand(histTick[(histN - n) % HIST].coerceAtLeast(0.0))
    }

    /** Die Hörposition steht bei [t]; ein Tempo von vorher gilt nicht mehr, sonst liefe die Anzeige beim Vorzählen los. */
    private fun stand(t: Double) { positionTick = t; heard = Heard(t, System.nanoTime(), 0.0, t) }

    // Vorzähler (nur Audio-Thread): Länge, Position, nächster Schlag und Taktlänge in Ticks
    private var countIn = 0
    private var countPos = 0.0
    private var countNext = 0
    private var countBeat = TPQ
    private var countBar = TPQ * 4

    /** Ein Takt Klicks vor dem Einsatz ([countInTicks]). */
    private fun startCountIn(p: Performance) {
        val pm = p.playedAt(tick.toInt()) ?: return
        val inBar = pm.lead + pm.toNotated((tick - pm.tick).toInt())
        countBeat = pm.beatTicks; countBar = pm.fullLength
        // ganze Schläge zählen: steht der Einsatz zwischen zwei Schlägen, endet das Zählen entsprechend mittendrin
        countIn = countInTicks(countBar, inBar)
        countPos = 0.0; countNext = 0
    }

    private fun ticksPerFrame() = bpm * TPQ / 60.0 / sr

    /** So viele Ticks vor dem Ton beginnt, was zu ihm hinführt. */
    private fun lead(n: PlayNote, tpf: Double) = (n.expr?.leadMs ?: 0) * sr / 1000 * tpf

    private fun sequence() {
        val p = perf ?: return
        val tpf = ticksPerFrame()
        if (playingFlag && countIn > 0) {
            // Vorzähler: Klicks, die Musik steht noch; das Stück beginnt genau auf den Block nach dem letzten Schlag
            countPos += chunk * tpf
            if (countPos >= countNext) {
                if (countNext < countIn) startClick(if (countNext % countBar == 0) clickHi else clickLo, if (countNext % countBar == 0) 0.55f else 0.42f)
                countNext += countBeat
            }
            if (countPos >= countIn) countIn = 0
            return
        }
        if (playingFlag) {
            val end = tick + chunk * tpf
            val lp = loop
            val edge = soundingEnd(end, lp?.last?.toDouble())
            val notes = p.notes
            while (nextPedal < p.pedals.size && p.pedals[nextPedal].tick < edge) {
                when (p.pedals[nextPedal++].type) {
                    com.nicedevelopments.vomblatt.model.PedalType.DOWN -> pedalDown = true
                    com.nicedevelopments.vomblatt.model.PedalType.CHANGE -> { releaseSustained(); pedalDown = true }
                    com.nicedevelopments.vomblatt.model.PedalType.UP -> { pedalDown = false; releaseSustained() }
                }
            }
            while (nextIdx < notes.size) {
                val i = nextIdx
                val n = notes[i]
                // Hinführendes nur, wenn der Ton selbst noch drankommt (Schleifenende) und die Mundharmonika spielt
                val early = if (n.expr != null && sounds.of(n) == Instrument.HARMONICA && (lp == null || n.tick < lp.last)) lead(n, tpf) else 0.0
                if (n.tick - early >= edge) break
                nextIdx++
                if ((n.staff == 0 && !playRight) || (n.staff == 1 && !playLeft) || (n.staff >= 2 && !playVoice)) continue
                val midi = voicing[i]
                if (midi != Sounds.SILENT) startNote(sounds.of(n), midi, n.velocity, (n.tick + n.length).toDouble(), n.staff, 0,
                    expr = n.expr, at = if (n.expr == null) 0 else ((n.tick - tick) / tpf).toInt().coerceAtLeast(0), frames = (n.length / tpf).toInt())
            }
            while (nextBand < band.size && band[nextBand].tick < edge) {
                val n = band[nextBand++]
                startNote(sounds.of(n.staff), n.midi, n.velocity, (n.tick + n.length).toDouble(), n.staff, 0,
                    if (n.staff == Sounds.BAND_BASS) bandMix.second else bandMix.first, n.delayMs * sr / 1000)
            }
            if (metronome) {
                while (nextBeat < edge) {
                    val pm = p.playedAt(nextBeat.toInt())
                    val beatTicks = pm?.beatTicks ?: TPQ
                    val first = pm != null && pm.lead == 0 && nextBeat.toInt() == pm.tick
                    startClick(if (first) clickHi else clickLo, if (first) 0.55f else 0.38f)
                    nextBeat = nextBeatAfter(p, nextBeat + 0.5)
                }
            } else nextBeat = nextBeatAfter(p, end)
            for (v in voices) if (v.active && !v.releasing && !v.endTick.isNaN() && v.endTick < end) {
                // Taste losgelassen: mit getretenem Pedal klingt der Ton weiter, bis das Pedal hochgeht
                if (pedalDown && v.staff in 0 until Sounds.BAND_CHORDS && v.inst.pedal) { v.sustained = true; v.endTick = Double.NaN }
                else v.release(v.tail)
            }
            tick = end
            if (lp != null && tick >= lp.last) {
                stopAll(fast = false)
                seekInternal(lp.first.toDouble())
                if (climbBy > 0 && bpm < climbTo) bpm = minOf(climbTo.toDouble(), bpm + climbBy)
                _rounds.value++
            } else if (tick >= (if (lp == null) overAt(p) else p.totalTicks)) {
                // gehaltene Klänge hören mit dem Stück auf, angeschlagene klingen aus
                for (v in voices) if (p.fadeFrom != null && lp == null) v.active = false // schon ausgeblendet
                    else if (v.active && !v.releasing && v.staff >= 0) v.release(if (v.inst.held) v.inst.damp else 0.6)
                playingFlag = false
                // erst die Stelle, dann die Meldung: die Anzeige liest sie danach nur noch einmal
                tick = p.totalTicks.toDouble(); positionTick = tick
                _playing.value = false
            }
        }
    }

    private fun seekInternal(t: Double) {
        val p = perf ?: return
        tick = t.coerceIn(0.0, p.totalTicks.toDouble())
        nextIdx = firstFrom(p.notes, tick)
        nextBand = firstFrom(band, tick)
        var pl = 0
        while (pl < p.pedals.size && p.pedals[pl].tick < tick) pl++
        nextPedal = pl
        pedalDown = pl > 0 && p.pedals[pl - 1].type != com.nicedevelopments.vomblatt.model.PedalType.UP
        nextBeat = nextBeatAfter(p, tick)
        stand(tick)
    }

    private fun firstFrom(notes: List<PlayNote>, t: Double): Int {
        var lo = 0; var hi = notes.size
        while (lo < hi) { val mid = (lo + hi) / 2; if (notes[mid].tick < t) lo = mid + 1 else hi = mid }
        return lo
    }

    private fun releaseSustained() {
        for (v in voices) if (v.active && v.sustained && !v.releasing) v.release(damperTau(v.inst, v.midi))
    }

    private fun stopAll(fast: Boolean) {
        // was noch wartet (Nebentöne, spätere Saiten), kommt nicht mehr
        for (v in voices) if (v.active) { if (v.wait > 0) v.active = false else v.release(if (fast) 0.03 else 0.12) }
    }

    /** Ausklingen nach dem Loslassen. Bei der Mundharmonika verstummt die Stimmzunge fast sofort ([Instrument.damp]). */
    private fun damperTau(inst: Instrument, midi: Int): Double = when {
        inst != Instrument.PIANO -> inst.damp
        midi >= 89 -> 0.9      // oberste Saiten haben keinen Dämpfer
        midi >= 72 -> 0.11
        else -> 0.16
    }

    private fun startNote(inst: Instrument, midi: Int, velocity: Int, endTick: Double, staff: Int, releaseAfterFrames: Int, level: Float = 1f, delay: Int = 0, expr: com.nicedevelopments.vomblatt.model.Expr? = null, at: Int = 0, frames: Int = 0) {
        if (inst == Instrument.HARMONICA) { startHarmonica(midi, velocity, endTick, staff, releaseAfterFrames, level, expr, at, frames); return }
        val root = inst.rootFor(midi)
        // Anschlagstufen überblenden: leise ↔ mittel ↔ kräftig
        val v = velocity.coerceIn(1, 127)
        val (la, lb, mix) = when {
            inst.layers == 1 -> Triple(SampleBank.Layer.M, SampleBank.Layer.M, 0f)
            v <= 45 -> Triple(SampleBank.Layer.P, SampleBank.Layer.P, 0f)
            v <= 80 -> Triple(SampleBank.Layer.P, SampleBank.Layer.M, (v - 45) / 35f)
            v <= 112 -> Triple(SampleBank.Layer.M, SampleBank.Layer.F, (v - 80) / 32f)
            else -> Triple(SampleBank.Layer.F, SampleBank.Layer.F, 0f)
        }
        // Nie im Audio-Thread dekodieren: fehlt eine Aufnahme noch, wird sie nachgeladen und der Ton ausgelassen.
        val a = bank.get(inst, root, la) ?: run { bank.requestAsync(inst, root, la); return }
        val b = if (lb == la) null else (bank.get(inst, root, lb) ?: run { bank.requestAsync(inst, root, lb); null })
        // Gleicher Ton erneut angespielt: alte Stimme schnell abdämpfen
        for (o in voices) if (o.active && o.midi == midi && o.inst == inst && !o.releasing && (o.staff >= Sounds.BAND_CHORDS) == (staff >= Sounds.BAND_CHORDS)) o.release(0.05)
        val voice = freeVoice()
        // Alle Aufnahmen sind auf einen Pegel gebracht; die Lautstärke kommt gleich aus der Anschlagstärke.
        val gain = 10.0.pow((v - 70) * Sounds.DYNAMIC_DB / 20) * Sounds.MASTER
        voice.start(
            a, b, if (b == null) 0f else mix,
            step = 2.0.pow((midi - root) / 12.0),
            gain = gain.toFloat() * level,
            midi = midi, endTick = endTick, staff = staff, autoRelease = releaseAfterFrames,
            releaseTau = damperTau(inst, midi), inst = inst, delay = delay,
        )
    }

    private fun freeVoice() = voices.firstOrNull { !it.active } ?: voices.minByOrNull { it.env * (if (it.releasing) 0.1f else 1f) }!!

    /** Ton der Mundharmonika mit seiner Spielweise [x]; sein Schlag liegt [at] Frames nach jetzt, was zu ihm hinführt, beginnt davor. */
    private fun startHarmonica(midi: Int, velocity: Int, endTick: Double, staff: Int, releaseAfterFrames: Int, level: Float, x: com.nicedevelopments.vomblatt.model.Expr?, at: Int, length: Int) {
        val set = bank.harmonica.current ?: run { bank.requestAsync(Instrument.HARMONICA, midi, SampleBank.Layer.M); return }
        val damp = Instrument.HARMONICA.damp
        // Mehrklänge kommen mit geteilter Anschlagstärke an, Wurzel = gleichbleibende Gesamtlautstärke
        val gain = (Sounds.HARMONICA_GAIN * kotlin.math.sqrt(velocity.coerceIn(1, 127) / 100.0) * 10.0.pow((x?.db ?: 0f) / 20.0)).toFloat() * level
        val vibrato = x?.vibrato ?: 0f
        val tail = x?.tail?.toDouble()?.takeIf { it > 0 } ?: damp
        val before = if (x?.glide == true || (x?.leadMs ?: 0) > 0) voices.filter { it.active && !it.releasing && it.staff == staff && it.inst == Instrument.HARMONICA && !it.side } else emptyList()
        if (x?.glide == true) before.singleOrNull { it.wait == 0 }?.let { v ->
            if (x.bent > 0) bank.harmonica.nearBent(midi)?.let { v.bendable(it, v.midi) }
            v.glideTo(midi, minOf(((if (midi > v.midi) RELEASE_S else BEND_S) * (1 + DEEPER * (abs(midi - v.midi) - 1).coerceIn(0, 2)) * sr).toInt(), length * 6 / 10), gain, x.cents, x.bent)
            v.endTick = endTick; v.vibrato = vibrato; v.tail = tail; v.shape(x.swell, length, x.fade, struck = false)
            return
        }
        // beim Gleiten über andere Löcher verstummt der vorige Ton, sobald die Zwischenlöcher drankommen
        // beim Rutschen ins Nachbarloch klingt er weiter, schwillt an und bricht erst auf dem Schlag weg
        val old = if (x != null && x.overlapMs > 0) before.maxByOrNull { it.age } else null
        val over = if (old == null) 0 else minOf(x!!.overlapMs * sr / 1000, at, old.span() / 3, length / 3)
        for (v in before) if (v === old) v.leave(x!!.surge, over, at) else v.release(0.012)
        for (o in voices) if (o.active && o.midi == midi && o.staff == staff && o.inst == Instrument.HARMONICA && !o.releasing) o.release(0.015)
        fun voice(m: Int, g: Float, wait: Int, auto: Int, fade: Double, end: Double, t: HarmonicaBank.Tone = set.near(m), tau: Double = damp): Voice {
            return freeVoice().also {
                it.start(t.sample, null, 0f, 2.0.pow((m - t.sample.rootMidi - t.cents / 100) / 12.0), g, m, end, staff, auto, tau, Instrument.HARMONICA, wait)
                // Anblasgeräusch überspringen, weich einsetzen
                it.pos = t.skip * sr; it.fadeIn = (fade * sr).toInt(); it.mellow()
            }
        }
        fun frames(ms: Int) = ms * sr / 1000
        for (e in x?.extras.orEmpty()) {
            val wait = (at + frames(e.at)).coerceAtLeast(0)
            voice(e.midi, gain * 10.0.pow(e.db / 20.0).toFloat(), wait, if (e.ms > 0) wait + frames(e.ms) else 0, 0.012, if (e.ms > 0) Double.NaN else endTick, tau = if (e.fade > 0) (e.fade * length / sr).toDouble().coerceIn(.03, .3) else damp).side = true
        }
        val main = voice(midi, gain, if (x == null) 0 else at - over + frames(x.lateMs), releaseAfterFrames, if (over > 0) maxOf(0.012, over.toDouble() / sr) else if (x?.tied == true) 0.012 else 0.03, endTick, (if (x?.over == true) bank.harmonica.nearOver(midi) else null) ?: set.near(midi))
        main.tail = tail; main.vibrato = vibrato
        if (x != null) {
            if (x.bent > 0 || x.scoop > ONSET) (midi - if (x.bent > 0) 0 else 1).let { m -> bank.harmonica.nearBent(m)?.let { main.bendable(it, midi) } }
            main.scoop(x.scoop.toFloat(), frames(x.scoopMs)); main.bentBy = x.bent; main.cents = x.cents; main.shape(x.swell, length, x.fade, struck = x.tied.not()); main.surge(x.surge)
            if (x.hueA > 0f || x.hueB > 0f) main.tint(midi, x.hueA, x.hueB)
            if (x.blend > 0f) set.mates.getOrNull(x.mate)?.let { main.blend(it.near(midi), midi, x.blend) }
        }
    }

    private fun startClick(s: SampleBank.Sample, gain: Float) {
        val voice = voices.firstOrNull { !it.active } ?: return
        voice.start(s, null, 0f, 1.0, gain, -1, Double.NaN, -1, 0, 0.05, Instrument.PIANO, 0)
    }

    /** Ende der Hörprobe: alles wird bis zum Schluss gleichmäßig leiser. Vor dem Hall, damit der Raum mit ausklingt. */
    private var fade = 1f
    private fun fadeOut(out: FloatArray) {
        val p = perf; val from = p?.fadeFrom
        val to = when {
            // angehalten: so leise lassen, bis alles verklungen ist, danach wieder voll (Töne beim Antippen)
            !playingFlag -> if (voices.any { it.active }) fade else 1f
            from == null || loop != null || tick <= from -> 1f
            else -> ((p.totalTicks - tick) / (p.totalTicks - from)).toFloat().coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
        }
        if (fade != 1f || to != 1f) for (i in 0 until chunk) { val g = fade + (to - fade) * i / chunk; out[2 * i] *= g; out[2 * i + 1] *= g }
        fade = to
    }

    private fun render(out: FloatArray) {
        java.util.Arrays.fill(out, 0f)
        for (v in voices) if (v.active) v.mix(out, chunk)
        fadeOut(out)
        reverb.process(out, chunk)
        var peak = 0f
        for (i in out.indices) {
            val x = out[i]
            // Weiche Begrenzung statt hartem Clipping
            val y = if (abs(x) < 0.7f) x else (if (x > 0) 1f else -1f) * (0.7f + 0.3f * kotlin.math.tanh((abs(x) - 0.7f) / 0.3f))
            out[i] = y
            if (abs(y) > peak) peak = abs(y)
        }
        silentChunks = if (peak < 1e-4f) silentChunks + 1 else 0
    }

    private fun click(freq: Double): SampleBank.Sample {
        val n = (sr * 0.035).toInt()
        val d = ShortArray(n * 2)
        for (i in 0 until n) {
            val t = i.toDouble() / sr
            val s = (sin(2 * PI * freq * t) * exp(-t * 140) * 0.9 * Short.MAX_VALUE).toInt().toShort()
            d[2 * i] = s; d[2 * i + 1] = s
        }
        return SampleBank.Sample(d, n, 0)
    }

    // ------------------------------------------------------------------ Stimme

    private companion object {
        /** „System“ des Probelieds. */
        /** Bending loslassen bzw. ziehen (gemessen an Entwickler-Aufnahmen: hinauf springt die Zunge, hinunter zieht man sie). */
        /** Spielraum der Klangfarbe von Ton zu Ton in dB (mittlere, hohe Obertöne). Andere Aufnahmen dazuzumischen klang nach Akkordeon. */
        private const val TINT_MID = 3f
        private const val TINT_HIGH = 5f
        /** Bis zu so vielen Cent von unten ist es nur der gewöhnliche Ansatz, kein Anziehen mit gebogenem Klang. */
        const val ONSET = 38
        const val RELEASE_S = 0.145
        const val BEND_S = 0.16
        /** Je weiterem Halbton dauert der Übergang um diesen Anteil länger, sonst springt der Ton, statt hörbar zu ziehen. */
        const val DEEPER = 0.3
        const val VIBRATO_AFTER = 0.38
        const val VIBRATO_HZ = 5.2
    }

    private inner class Voice {
        var active = false
        var a: SampleBank.Sample? = null
        var b: SampleBank.Sample? = null
        var mixB = 0f
        var pos = 0.0
        var step = 1.0
        var gain = 0f
        var env = 1f
        var releasing = false
        var releaseMul = 1f
        var releaseTau = 0.15
        var midi = 0
        var staff = 0
        var endTick = Double.NaN
        var sustained = false
        var autoRelease = 0
        var age = 0
        /** Einschwingen in Samples, 0 = sofort. */
        var fadeIn = 0
        private var played = 0
        var inst = Instrument.PIANO
        /** Frames bis zum Anschlag. */
        var wait = 0
        /** Ausklingen am Ende des Tons (Sekunden). */
        var tail = 0.13
        /** Nebenton ([com.nicedevelopments.vomblatt.model.Extra]). */
        var side = false

        // Tonhöhe und Lautstärke im Verlauf (nur Mundharmonika), in Cent bzw. als Faktor
        var cents = 0f
        var glideFrom = 0f
        var glideLen = 0
        private var glidePos = 0
        /** Erst so lange unten bleiben. */
        private var glideWait = 0
        /** Einbruch der Lautstärke, während der Ton von einer Zunge auf die andere übergeht (dB). */
        private var dip = 0f
        private var pulled = false
        /** Halbtöne unter dem offenen Ton des Lochs. */
        var bentBy = 0
        /** Hohe Töne milder: Tiefpass je Stimme, 1 = offen. */
        private var soft = 1f
        private var lowL = 0f
        private var lowR = 0f
        /** Obere Oktave: ab c'' mit jedem Halbton etwas dunkler und leiser, sonst gellt sie. */
        fun mellow() {
            val u = ((midi - 72) / 16f).coerceIn(0f, 1f); if (u == 0f) return
            soft = 1 - exp(-2 * PI * (9000.0 * (2600.0 / 9000).pow(u.toDouble())) / sr).toFloat()
            val g = 10f.pow(-3.5f * u / 20); gain *= g; gainTo = gain
        }
        private var posB = 0.0
        private var stepB = 1.0
        private var gainTo = 0f
        var vibrato = 0f
        /** Frames, seit der Ton auf seiner Höhe steht; danach richtet sich das Vibrato. */
        private var held = 0
        private var shake = 0f
        private var bent = 1.0
        private var swell = 1f

        private var swellDb = 0f
        private var swellLen = 0
        private var level = 0f

        /** An- und Abschwellen um [db] über [frames]. */
        fun shape(db: Float, frames: Int, fade: Float, struck: Boolean) { swellDb = db; swellLen = frames; fadeDb = fade; this.struck = struck }
        fun span() = swellLen
        private var surgeDb = 0f
        private var leaveDb = 0f
        private var leaveAt = 0
        private var leaveLen = 1
        /** Nach dem Rutschen drückt der Atem noch: [db] lauter, nach gut 0,15 s wieder ruhig. */
        fun surge(db: Float) { surgeDb = db }
        /** Bevor der Ton in [at] Frames ins Nachbarloch rutscht, schwillt er um [db] an; dann bricht er weg. */
        fun leave(db: Float, over: Int, at: Int) { leaveDb = db; leaveLen = maxOf(over, sr / 25); leaveAt = held + at - leaveLen; tail = 0.012 }
        /** Druck rund ums Rutschen, gemessen an Entwickler-Aufnahme. */
        private fun press(): Float = (if (surgeDb > 0f) surgeDb * (1 - smooth(((held - fadeIn).toFloat() / sr - .02f) / .15f)) else 0f) +
            if (leaveDb > 0f) leaveDb * smooth((held - leaveAt).toFloat() / leaveLen) else 0f
        private var fadeDb = 0f
        private var struck = true

        /** Klangfarbe dieses Tons: mittlere und hohe Obertöne etwas stärker oder schwächer, der Grundton bleibt. */
        private var tintMid = 0f
        private var tintHigh = 0f
        private var cutA = 1f
        private var cutB = 1f
        private val low = FloatArray(4)

        /** [a], [b] in 0..1; in der Mitte klingt die Aufnahme unverändert. Trennung beim anderthalbfachen und vierfachen Grundton. */
        fun tint(m: Int, a: Float, b: Float) {
            tintMid = 10f.pow((a - .5f) * TINT_MID / 20) - 1; tintHigh = 10f.pow((b - .5f) * TINT_HIGH / 20) - 1
            val f = 440 * 2.0.pow((m - 69) / 12.0)
            cutA = 1 - exp(-2 * PI * f * 1.6 / sr).toFloat(); cutB = 1 - exp(-2 * PI * minOf(f * 4, 9000.0) / sr).toFloat()
        }

        /** Leise beigemischter verwandter Klang. */
        private var mate: SampleBank.Sample? = null
        private var share = 0f
        private var posM = 0.0
        private var stepM = 1.0

        /** [t] mit Anteil [part] beimischen, um den Bruchteil einer Schwingung verschoben, bei dem er am besten zum eigenen Klang passt. */
        fun blend(t: HarmonicaBank.Tone, m: Int, part: Float) {
            val main = a ?: return
            if (t.sample.loopEnd == 0 || abs(m - t.sample.rootMidi) > 4) return
            val by = 2.0.pow((m - t.sample.rootMidi - t.cents / 100) / 12.0); val from = t.skip * sr
            val period = sr / (440 * 2.0.pow((m - 69) / 12.0)); val own = heard(main, pos, step, 0.0)
            var best = Float.NEGATIVE_INFINITY; var at = 0.0
            for (k in 0 until 32) {
                val d = period * k / 32; val y = heard(t.sample, from, by, d); var s = 0f
                for (j in own.indices) s += own[j] * y[j]
                if (s > best) { best = s; at = d }
            }
            posM = from + at * by; stepM = by; share = part; mate = t.sample
        }

        /** Ein kurzes Stück des Tons gut eine Zehntelsekunde nach dem Ansatz, um [shift] Frames versetzt. */
        private fun heard(s: SampleBank.Sample, from: Double, by: Double, shift: Double): FloatArray {
            val x = FloatArray(512)
            for (k in x.indices) { val j = (from + (5000 + k * 2 + shift) * by).toInt(); if (j >= s.frames) break; x[k] = s.data[j * s.channels].toFloat() }
            return x
        }

        /** Beim Ziehen kommt der gebogene Klang [t] dazu. */
        fun bendable(t: HarmonicaBank.Tone, m: Int) { if (b != null) return; b = t.sample; posB = 0.0; stepB = 2.0.pow((m - t.sample.rootMidi - t.cents / 100) / 12.0) }

        /** [cents] tiefer ansetzen, kurz bleiben, in insgesamt [frames] hinauf; negativ: zu hoch ansetzen und gleich absinken. */
        fun scoop(cents: Float, frames: Int) { pulled = false; glideFrom = -cents; glideWait = if (cents > 0) frames * 6 / 10 else 0; glideLen = frames - glideWait; dip = if (cents > ONSET) 1.2f else 0f }

        private fun smooth(x: Float): Float { val u = x.coerceIn(0f, 1f); return u * u * (3 - 2 * u) }
        private fun way() = if (glideLen > 0) smooth((glidePos - glideWait).toFloat() / glideLen) else 1f

        /** Verlauf des Atems in dB, nach Entwickler-Aufnahme: kräftiger Ansatz, gleich danach leiser, langsam wieder anschwellen, am Ende nachlassen. */
        private fun breath(): Float {
            if (swellDb <= 0f || swellLen <= 0) return 0f
            val t = held.toFloat() / sr; val whole = swellLen.toFloat() / sr
            if (whole < .28f) return -.5f * swellDb * smooth(t / whole)
            if (t < .2f) return -.9f * swellDb * if (struck) smooth((t - .06f) / .14f) else 1f
            val u = ((t - .2f) / (whole - .2f)).coerceIn(0f, 1f)
            if (fadeDb > 0) return -.9f * swellDb - fadeDb * ((u - .35f) / .65f).coerceAtLeast(0f)
            return swellDb * (-.9f + .65f * smooth(u / .7f) - .45f * smooth((u - .7f) / .3f))
        }

        /** Angesetzt springt der Ton los und schleicht das letzte Stück; im selben Loch gezogen wandert er gleichmäßig. */
        private fun offset(): Float { val r = 1 - way(); return glideFrom * if (pulled) r else r * r }

        /** Beim Übergang bricht der Ton kurz ein; unten angesetzt sorgt schon der Ansatz selbst für den Druck. */
        private fun turn(): Float { val w = way(); return -dip * 4 * w * (1 - w) + if (glideWait > 0) -.5f * (1 - w) else 0f }

        /** Dieselbe Stimme zieht in [frames] auf den Ton [m]. */
        fun glideTo(m: Int, frames: Int, g: Float, c: Float, bend: Int) {
            glideFrom = offset() + (midi - m) * 100; pulled = true; glideLen = frames; glidePos = 0; glideWait = 0; bentBy = bend; dip = if (abs(m - midi) >= 2) 1.2f else .6f
            stepB *= 2.0.pow((m - midi) / 12.0); stepM *= 2.0.pow((m - midi) / 12.0)
            step *= 2.0.pow((m - midi) / 12.0); midi = m; gainTo = g; cents = c; held = 0
        }

        fun start(
            a: SampleBank.Sample, b: SampleBank.Sample?, mix: Float, step: Double, gain: Float,
            midi: Int, endTick: Double, staff: Int, autoRelease: Int, releaseTau: Double, inst: Instrument, delay: Int,
        ) {
            this.a = a; this.b = b; this.mixB = mix; this.step = step; this.gain = gain
            this.midi = midi; this.endTick = endTick; this.staff = staff; this.autoRelease = autoRelease
            this.releaseTau = releaseTau; this.inst = inst; wait = delay; tail = releaseTau; side = false
            tintMid = 0f; tintHigh = 0f; low.fill(0f); mate = null
            cents = 0f; glideFrom = 0f; glideLen = 0; glidePos = 0; glideWait = 0; dip = 0f; bentBy = 0; posB = 0.0; stepB = 1.0; soft = 1f; lowL = 0f; lowR = 0f; fadeDb = 0f; surgeDb = 0f; leaveDb = 0f; swellLen = 0; struck = true; gainTo = gain; vibrato = 0f; held = 0; shake = 0f; bent = 0.0; swell = 0f; swellDb = 0f; level = 0f
            pos = 0.0; env = 1f; releasing = false; releaseMul = 1f; age = 0; active = true; sustained = false; fadeIn = 0; played = 0
        }

        fun release(tau: Double) {
            if (!active) return
            releasing = true
            val m = exp(-1.0 / (tau * sr)).toFloat()
            releaseMul = if (releaseMul == 1f) m else minOf(releaseMul, m)
        }

        fun mix(out: FloatArray, frames: Int) {
            val sa = a ?: run { active = false; return }
            val sb = b
            val two = inst == Instrument.HARMONICA && sb != null; val mixFrom = mixB
            val da = sa.data
            val db = sb?.data
            val lastA = sa.frames - 1
            val lastB = (sb?.frames ?: Int.MAX_VALUE) - 1
            val loopEnd = sa.loopEnd
            // beide Stufen eines Klangs haben gleich viele Kanäle; bei einem Kanal steht rechts dasselbe wie links
            val ch = sa.channels; val o = ch - 1
            val from = minOf(wait, frames); wait -= from
            var bend = 1.0; var bendBy = 0.0; var loud = 1f; var loudBy = 0f
            if (inst == Instrument.HARMONICA && from < frames) {
                // je Block neu gerechnet, dazwischen geradlinig: nichts knackt
                val n = frames - from
                glidePos += n; held += n
                val want = if (vibrato > 0f && held - glideLen - glideWait > VIBRATO_AFTER * sr) vibrato else 0f
                shake += (want - shake) * (n / (0.25f * sr))
                val wave = sin(2 * PI * VIBRATO_HZ * held / sr).toFloat()
                val off = offset()
                val to = 2.0.pow((cents + off + shake * wave) / 1200.0)
                // heruntergezogen klingt der Ton dunkler: Ab gut einem Viertelton löst die gebogene Aufnahme die offene ab
                if (two) mixB = smooth((bentBy * 100 - off - 20f) / 70f)
                bend = if (bent > 0) bent else to; bendBy = (to - bend) / n; bent = to
                gain += (gainTo - gain) * (n / (0.03f * sr)).coerceAtMost(1f)
                // die Lautstärke schwankt mehr als die Tonhöhe (Kehle und Hand)
                // an einem Bending-Übergang geht der Atem ohne Stufe weiter
                val air = breath() + press()
                level = if (swell == 0f) air else level + (air - level) * (n / (0.03f * sr)).coerceAtMost(1f)
                val s = (1f + shake * 0.011f * wave) * 10f.pow((level + turn()) / 20f)
                if (swell == 0f) swell = s
                loud = swell; loudBy = (s - swell) / n; swell = s
            }
            // zwei Aufnahmen desselben Tons laufen nicht im Gleichtakt: nach Leistung überblenden, sonst fehlt dazwischen Lautstärke
            var wa = kotlin.math.sqrt(1f - mixFrom) * gain * sa.gain
            var wb = kotlin.math.sqrt(mixFrom) * gain * (sb?.gain ?: 1f)
            val waBy = if (two) (kotlin.math.sqrt(1f - mixB) * gain * sa.gain - wa) / (frames - from).coerceAtLeast(1) else 0f
            val wbBy = if (two) (kotlin.math.sqrt(mixB) * gain * sb!!.gain - wb) / (frames - from).coerceAtLeast(1) else 0f
            val sm = mate
            val tinted = tintMid != 0f || tintHigh != 0f
            for (f in from until frames) {
                if (loopEnd > 0 && pos >= loopEnd) pos -= loopEnd - sa.loopStart
                val i = pos.toInt()
                if (i >= lastA || (db != null && !two && i >= lastB)) { active = false; return }
                val fr = (pos - i).toFloat()
                val j = i * ch
                var l = (da[j] + (da[j + ch] - da[j]) * fr) * wa
                var r = (da[j + o] + (da[j + ch + o] - da[j + o]) * fr) * wa
                if (sm != null) {
                    if (posM >= sm.loopEnd) posM -= (sm.loopEnd - sm.loopStart).toDouble()
                    val k = posM.toInt(); val q = (posM - k).toFloat(); val c = sm.channels
                    val x = (sm.data[k * c] + (sm.data[k * c + c] - sm.data[k * c]) * q) * wa * share
                    l = l * (1 - share) + x; r = r * (1 - share) + x; posM += stepM * bend
                }
                if (two) {
                    if (wb > 0f || wbBy > 0f) {
                        if (posB >= sb!!.loopEnd) posB -= sb.loopEnd - sb.loopStart
                        val k = posB.toInt(); val q = (posB - k).toFloat(); val h = k * ch
                        l += (db!![h] + (db[h + ch] - db[h]) * q) * wb
                        r += (db[h + o] + (db[h + ch + o] - db[h + o]) * q) * wb
                        posB += stepB * bend
                    }
                    wa += waBy; wb += wbBy
                } else if (db != null && wb > 0f) {
                    l += (db[j] + (db[j + ch] - db[j]) * fr) * wb
                    r += (db[j + o] + (db[j + ch + o] - db[j + o]) * fr) * wb
                }
                if (tinted) {
                    low[0] += (l - low[0]) * cutA; low[1] += (r - low[1]) * cutA; low[2] += (l - low[2]) * cutB; low[3] += (r - low[3]) * cutB
                    l += (low[2] - low[0]) * tintMid + (l - low[2]) * tintHigh; r += (low[3] - low[1]) * tintMid + (r - low[3]) * tintHigh
                }
                val e = env * (1f / 32768f) * (if (played < fadeIn) played.toFloat() / fadeIn else 1f) * loud
                played++
                if (soft < 1f) { lowL += (l - lowL) * soft; lowR += (r - lowR) * soft; l = lowL; r = lowR }
                out[2 * f] += l * e
                out[2 * f + 1] += r * e
                pos += step * bend
                bend += bendBy; loud += loudBy
                if (releasing) {
                    env *= releaseMul
                    if (env < 1e-4f) { active = false; return }
                }
            }
            age += frames
            if (autoRelease > 0 && age >= autoRelease && !releasing) release(releaseTau)
        }
    }

    // ------------------------------------------------------------------ Hall (Freeverb, sparsam eingesetzt)

    private class Reverb {
        private val combL = intArrayOf(1116, 1188, 1277, 1356, 1422, 1491, 1557, 1617).map { Comb(it) }
        private val combR = intArrayOf(1116, 1188, 1277, 1356, 1422, 1491, 1557, 1617).map { Comb(it + 23) }
        private val apL = intArrayOf(556, 441, 341, 225).map { AllPass(it) }
        private val apR = intArrayOf(556, 441, 341, 225).map { AllPass(it + 23) }
        private val wet = 0.22f
        private val dry = 1f

        fun process(buf: FloatArray, frames: Int) {
            for (f in 0 until frames) {
                val l = buf[2 * f]; val r = buf[2 * f + 1]
                val input = (l + r) * 0.015f
                var ol = 0f; var or = 0f
                for (c in combL) ol += c.process(input)
                for (c in combR) or += c.process(input)
                for (a in apL) ol = a.process(ol)
                for (a in apR) or = a.process(or)
                buf[2 * f] = l * dry + ol * wet
                buf[2 * f + 1] = r * dry + or * wet
            }
        }

        private class Comb(size: Int) {
            private val b = FloatArray(size); private var i = 0; private var store = 0f
            private val feedback = 0.84f; private val damp = 0.25f
            fun process(x: Float): Float {
                val o = b[i]
                store = o * (1 - damp) + store * damp
                b[i] = x + store * feedback
                if (++i >= b.size) i = 0
                return o
            }
        }

        private class AllPass(size: Int) {
            private val b = FloatArray(size); private var i = 0
            fun process(x: Float): Float {
                val bo = b[i]
                val o = -x + bo
                b[i] = x + bo * 0.5f
                if (++i >= b.size) i = 0
                return o
            }
        }
    }
}
