package com.nicedevelopments.vomblatt.ui

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.gestures.draggable
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.outlined.KeyboardDoubleArrowDown
import androidx.compose.material.icons.outlined.KeyboardDoubleArrowUp
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.MusicOff
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.draw.alpha
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.BackHand
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.PanTool
import androidx.compose.material.icons.outlined.FrontHand
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import com.nicedevelopments.vomblatt.audio.PianoEngine
import com.nicedevelopments.vomblatt.data.Library
import com.nicedevelopments.vomblatt.data.PieceInfo
import com.nicedevelopments.vomblatt.model.Chord
import com.nicedevelopments.vomblatt.model.NoteType
import com.nicedevelopments.vomblatt.model.Performance
import com.nicedevelopments.vomblatt.model.Score
import com.nicedevelopments.vomblatt.model.ScoreEdit
import com.nicedevelopments.vomblatt.model.TPQ
import com.nicedevelopments.vomblatt.ui.theme.LocalInk
import com.nicedevelopments.vomblatt.ui.theme.Type
import com.nicedevelopments.vomblatt.ui.theme.capped
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import com.nicedevelopments.vomblatt.R

@Composable
fun PieceScreen(
    initial: PieceInfo,
    library: Library,
    engine: PianoEngine,
    /** Lied aus dem Liederbuch, null = eigenes Stück. */
    song: com.nicedevelopments.vomblatt.data.Song?,
    dark: Boolean,
    onDark: (Boolean) -> Unit,
    onBack: () -> Unit,
    onDeleted: () -> Unit,
) {
    val ink = LocalInk.current
    val pro = com.nicedevelopments.vomblatt.pro.rememberPro()
    val isPro = pro.isPro.value
    /** Begleitung, mit der ein Lied aus dem Liederbuch von sich aus klingt; null = eigenes Stück, keine. */
    val band = song?.band
    /** Hörprobe: ohne Premium gibt es von diesem Lied nur diese Takte. */
    val hear = song?.hear.takeIf { !isPro }
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf(initial) }
    var score by remember { mutableStateOf<Score?>(null) }
    var play by remember { mutableStateOf(com.nicedevelopments.vomblatt.data.PlayState(null)) }
    var broken by remember { mutableStateOf(false) }
    LaunchedEffect(initial.id) {
        val loaded = withContext(Dispatchers.IO) { runCatching { library.loadScore(initial) to library.playState(initial, band) } }
            .onFailure { android.util.Log.e("VomBlatt", "Stück öffnen", it); broken = true }.getOrNull()
        if (loaded != null) { play = loaded.second; score = loaded.first }
    }
    if (broken) AlertDialog(
        onDismissRequest = onBack,
        title = { Text(initial.title, style = Type.item) },
        text = { Text(stringResource(R.string.err_import), style = Type.body) },
        confirmButton = { TextButton(onBack) { Text(stringResource(R.string.back)) } },
    )
    val s = score ?: run {
        // Titel und Zurück stehen sofort da, der Rest folgt, sobald die Noten geladen sind
        Row(Modifier.fillMaxSize().background(ink.bg).statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.Top) {
            IconAction(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), onBack)
            Text(initial.title, style = Type.item, color = ink.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 4.dp))
        }
        return
    }

    // Aus den Noten: Melodie → Positionen → Griffe; gespielt wird nur, was die Harp spielt
    val harpContext = androidx.compose.ui.platform.LocalContext.current
    val tryCount = stringResource(R.string.try_count)
    val store = remember { HarpStore(harpContext) }
    var harpPrefs by remember { mutableStateOf(store.load()) }
    var position by remember(initial.id) { mutableStateOf(store.position(initial.id)) }
    var own by remember(initial.id) { mutableStateOf(store.own(initial.id)) }
    var diagram by remember { mutableStateOf(store.diagram) }
    var harpSheet by remember { mutableStateOf(false) }
    val melody = remember(s) { com.nicedevelopments.vomblatt.harp.Melody.of(s, info.mode, harmony = true) }
    val options = remember(melody, harpPrefs.expressive, harpPrefs.improvise) { com.nicedevelopments.vomblatt.harp.HarpPlan.options(melody, harpPrefs.expressive, harpPrefs.improvise) }
    var octave by remember(initial.id) { mutableIntStateOf(store.octave(initial.id, (options.firstOrNull { it.position == position } ?: options.firstOrNull())?.lowered ?: 0)) }
    fun shift(o: Int) { octave = o; store.setOctave(initial.id, o) }
    val plan = remember(options, position, harpPrefs, own, octave) { com.nicedevelopments.vomblatt.harp.HarpPlan(melody, options, position, harpPrefs.copy(own = own), octave) }
    val quiet = remember(s, melody) { plan.quiet(s) }
    val full = remember(s) { Performance.build(s) }
    // eine Mundharmonika, Spielweise fest mit allem an; kräftig nur im Blues
    val natural = remember { com.nicedevelopments.vomblatt.harp.Natural() }
    val strong = song?.style == com.nicedevelopments.vomblatt.data.Song.BLUES
    /** Die Zeilen der Hörprobe auf diesem Bildschirm: Nur ganze Zeilen sind scharf und zu hören. */
    var lines by remember(hear) { mutableStateOf<IntRange?>(null) }
    val perf = remember(full, plan, strong, hear, lines) { plan.performance(full, natural, strong, s.tempo.toDouble()).let { p -> hear?.let { h -> val o = lines ?: h; p.excerpt(maxOf(h.first, o.first)..minOf(h.last, o.last), o, (FADE_S * s.tempo / 60 * TPQ).toInt()) } ?: p } }
    var ready by remember { mutableStateOf(false) }
    var pos by remember { mutableDoubleStateOf(0.0) }
    val shownPerf = remember { arrayOfNulls<Performance>(1) }
    // Instrument der Melodie und Begleitung (Premium), je Stück gemerkt
    var chosenSounds by remember(initial.id) { mutableStateOf(play.sounds) }
    // im Liederbuch gehört die Begleitung dazu, auch ohne Premium; dort schaltet der Knopf sie nur an und aus
    val usual = com.nicedevelopments.vomblatt.model.Sounds.HARMONICA.copy(band = band)
    // … bei den ersten eigenen Stücken auch: den Platz bekommt ein Stück, wenn man sie dort einschaltet
    val hasChords = remember(s) { s.chordSymbols.isNotEmpty() || s.foundChords.isNotEmpty() }
    val freeBand = !isPro && (band != null || hasChords && pro.bandFree(initial.id))
    val trialBand = com.nicedevelopments.vomblatt.model.Sounds.HARMONICA.copy(band = band ?: com.nicedevelopments.vomblatt.model.Instrument.PIANO)
    val sounds = if (isPro) chosenSounds else if (chosenSounds.band != null && (band != null || initial.id in pro.bands.value)) trialBand else com.nicedevelopments.vomblatt.model.Sounds.HARMONICA
    fun toggleBand() {
        val on = sounds.band == null
        if (on && band == null && initial.id !in pro.bands.value) {
            pro.takeBand(initial.id)
            android.widget.Toast.makeText(harpContext, tryCount.format(java.util.Locale.ROOT, pro.bands.value.size, com.nicedevelopments.vomblatt.pro.ProBilling.BANDS), android.widget.Toast.LENGTH_LONG).show()
        }
        chosenSounds = chosenSounds.copy(band = if (on) trialBand.band else null)
    }
    /** Töne laden und an die Wiedergabe geben: erst die der ersten Takte, dann ist das Stück spielbereit; der Rest lädt weiter. */
    suspend fun applySounds(perf: Performance, snd: com.nicedevelopments.vomblatt.model.Sounds) = withContext(Dispatchers.IO) {
        engine.bank.harmonica.load()
        val band = snd.band?.let { com.nicedevelopments.vomblatt.model.Accompaniment.build(s, perf, it, snd.bandFull, plan.keyShift) }.orEmpty()
        val voicing = snd.voicing(perf.notes)
        val soon = (perf.timeline.getOrNull(minOf(4, perf.timeline.size - 1))?.tick ?: 0) + 1
        val tones = perf.notes.indices.filter { voicing[it] >= 0 }.map { perf.notes[it].tick to (snd.of(perf.notes[it]) to voicing[it]) } +
            band.map { it.tick to (snd.of(it.staff) to it.midi) }
        engine.bank.preload(tones.filter { it.first < soon }.map { it.second }.toSet())
        // inzwischen schon ein anderer Klang gewählt: dieser gilt nicht mehr
        kotlin.coroutines.coroutineContext.ensureActive()
        engine.setSounds(snd, perf, band, snd.bandMix(perf.notes.filterIndexed { i, _ -> voicing[i] >= 0 }, band, s.tempo))
        ready = true
        engine.bank.preload(tones.map { it.second }.toSet())
        kotlin.coroutines.coroutineContext.ensureActive()
        engine.bank.keep(tones.map { it.second.first }.toSet())
    }
    LaunchedEffect(perf) {
        // Nach einer Korrektur an derselben notierten Stelle bleiben (auch wenn sich davor Längen geändert haben)
        val old = shownPerf[0]
        shownPerf[0] = perf
        if (old == null) engine.setPerformance(perf)
        else {
            // andere Zeilen in der Hörprobe: Die Zeit zählt ab ihrem Anfang, also auch beim Spielen umrechnen
            val moved = old.timeline.firstOrNull()?.measureIndex != perf.timeline.firstOrNull()?.measureIndex
            val at = if (moved && pos < 1) 0 else if (engine.playing.value && !moved) null else old.locate(pos.toInt())?.let { (mi, t) -> perf.tickAt(mi, t, pos.toInt()) }
            engine.setPerformance(perf, keep = true, at = at)
            if (at != null) pos = at.toDouble()
        }
    }
    LaunchedEffect(perf, sounds) { applySounds(perf, sounds) }
    val playing by engine.playing.collectAsState()
    // Beim Mitlesen soll das Display nicht ausgehen
    KeepAwake(playing)
    PlaybackGuard(engine, playing)
    // Flüssige Anzeige: pro Bild mit Tempo-Geschwindigkeit fortschreiben, sanft an die Audio-Position
    // angleichen. Der Audio-Thread meldet seine Position nur schubweise – direkt angezeigt ruckelt es.
    LaunchedEffect(playing) {
        var last = 0L
        var least = 9.0; var most = 0.0; var worstGap = 0.0; var frames = 0 // nur Testfassung: läuft die Zeit gleichmäßig?
        while (true) {
            val now = withFrameNanos { it }
            val before = pos
            val target = engine.heardAt(now)
            if (playing && last != 0L) {
                pos = com.nicedevelopments.vomblatt.audio.shownNext(pos, target, (now - last) / 1e9 * engine.bpm * TPQ / 60.0, engine.waiting)
            } else pos = target
            if (com.nicedevelopments.vomblatt.BuildConfig.DEBUG && playing && last != 0L) {
                val v = (pos - before) / ((now - last) / 1e9 * engine.bpm * TPQ / 60.0)
                if (frames > 60) { least = minOf(least, v); most = maxOf(most, v); worstGap = maxOf(worstGap, (now - last) / 1e6) }
                if (++frames % 600 == 0) { android.util.Log.d("VomBlatt", "Zeitlauf: Tempo %.2f–%.2f, größter Bildabstand %.0f ms".format(least, most, worstGap)); least = 9.0; most = 0.0; worstGap = 0.0 }
            }
            last = now
            if (!playing) break
        }
    }

    var tempo by remember(initial.id) { mutableIntStateOf(play.tempo ?: s.tempo) }
    LaunchedEffect(tempo) { engine.bpm = tempo.toDouble() }
    // Stumme Hände und eigenes Tempo gehören zu Pro und werden je Stück gemerkt
    // Die Harp spielt nur die Melodie: keine Schalter für einzelne Hände oder den Gesang; die Melodie lässt sich im Klang-Fenster stummschalten
    var right by remember(initial.id) { mutableStateOf(play.right) }
    val melodyOn = right || !isPro
    var left by remember { mutableStateOf(true) }
    var voice by remember { mutableStateOf(true) }
    // Übungsschleife: das Tempo steigt mit jeder Runde; gemerkt wird das Tempo von vorher
    var climb by remember { mutableStateOf<com.nicedevelopments.vomblatt.harp.Climb?>(null) }
    LaunchedEffect(climb) {
        val c = climb
        engine.climbTo = c?.goal ?: 0; engine.climbBy = c?.step ?: 0
        if (c != null) engine.rounds.collect { if (it > 0 && engine.bpm > tempo) tempo = Math.round(engine.bpm).toInt() }
    }
    LaunchedEffect(tempo, climb, right, left, voice, chosenSounds) {
        val st = com.nicedevelopments.vomblatt.data.PlayState((climb?.before ?: tempo).takeIf { it != s.tempo }, right, left, voice, chosenSounds)
        if (st == play) return@LaunchedEffect
        kotlinx.coroutines.delay(400)
        play = st; library.savePlayState(info, st)
    }
    var metro by remember { mutableStateOf(false) }
    LaunchedEffect(melodyOn, left, voice, metro) { engine.playRight = melodyOn; engine.playLeft = left; engine.playVoice = voice; engine.metronome = metro }
    var loop by remember { mutableStateOf<IntRange?>(null) }
    var loopPick by remember { mutableStateOf<Int?>(null) } // -1: Anfang wählen, sonst gewählter Anfang
    LaunchedEffect(loop, perf) {
        engine.loop = loop?.let { r -> perf.tickOfMeasure(r.first)..perf.endOfMeasure(r.last) }?.takeIf { it.last > it.first }
    }
    // Liedtext: immer nur die Strophe, die gerade dran ist – mit jedem Durchgang (Wiederholung, Schleife, noch einmal von vorn) die nächste
    val verses = remember(s) { com.nicedevelopments.vomblatt.engrave.Verses.of(s.lyrics) }
    val perRound = remember(s, perf) { com.nicedevelopments.vomblatt.engrave.Verses.perRound(perf, s.lyrics) }
    var sungBefore by androidx.compose.runtime.saveable.rememberSaveable(initial.id) { mutableIntStateOf(0) }
    val playedNow = perf.playedIndexAt(pos.toInt())
    val verse = remember(verses, perf, sungBefore, playedNow) { if (verses.isEmpty()) 1 else verses[(sungBefore + com.nicedevelopments.vomblatt.engrave.Verses.pass(perf, playedNow)) % verses.size] }
    LaunchedEffect(engine) { var last = engine.rounds.value; engine.rounds.collect { if (it != last) { last = it; sungBefore++ } } }
    /** Vom Ende zurück an den Anfang: nächster Durchgang. */
    fun again() { if (!playing && perf.totalTicks > 0 && pos >= perf.totalTicks - 1) sungBefore += perRound }
    fun playOrPause() { if (playing) engine.pause() else { again(); engine.play() } }
    fun jumpTo(t: Int) { engine.seek(t); pos = t.toDouble() }
    // das ganze Stück in Schleife: nichts zu markieren
    val all = remember(perf, hear) { if (hear != null) perf.heard else s.measures.indices }
    val loopShown = loop?.takeIf { it != all }
    fun toStart() = again().also { jumpTo(loop?.let { perf.tickOfMeasure(it.first) } ?: 0) }
    // ohne Premium dreimal zu testen; gezählt wird erst, wenn man wirklich damit spielt
    val climbFree = isPro || pro.climbs.intValue < com.nicedevelopments.vomblatt.pro.ProBilling.CLIMBS
    var climbCounted by remember { mutableStateOf(false) }
    LaunchedEffect(playing, climb != null) { if (playing && climb != null && !isPro && !climbCounted) { climbCounted = true; pro.countClimb() } }
    fun toggleClimb() {
        val c = climb
        fun start() { if (loop == null) { loop = all; loopPick = null }; climbCounted = false; climb = com.nicedevelopments.vomblatt.harp.Climb.of(tempo, s.tempo).also { tempo = it.from } }
        if (c == null) { if (climbFree) start() else pro.require { start() } }
        else { climb = null; if (c.before >= c.goal) tempo = c.before; if (loop == all) loop = null }
    }
    fun toggleLoop() { if (loop != null || loopPick != null) { loop = null; loopPick = null; if (climb != null) toggleClimb() } else loopPick = -1 }
    // gekauft, während die Hörprobe offen ist: Schleifen darin gelten nicht mehr
    LaunchedEffect(hear) { if (climb != null) toggleClimb(); loop = null; loopPick = null }
    // andere Ansicht, andere Zeilen: eine Schleife, die nicht mehr hineinpasst, geht über das, was da ist
    LaunchedEffect(all) { if (hear != null) loop?.let { if (it.first !in all || it.last !in all) loop = if (climb != null) all else null } }

    var view by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(VIEW_SCORE) }
    // Bleistift-Notizen vom Foto: einmal laden, Ein/Aus wird gemerkt
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("vomblatt", android.content.Context.MODE_PRIVATE) }
    var changed by remember { mutableIntStateOf(0) } // Einstellungen geändert
    LaunchedEffect(changed) { engine.withCountIn = ctx.getSharedPreferences("app", android.content.Context.MODE_PRIVATE).getBoolean("countIn", true) }
    var showNotes by remember { mutableStateOf(prefs.getBoolean("notes", true)) }
    var showClean by remember { mutableStateOf(prefs.getBoolean("cleanPhoto", true)) }
    // Zähler der Nachträge (Fingersätze, Notizen, aufgehelltes Foto), die nach dem Öffnen dazukommen
    var added by remember(info.id) { mutableIntStateOf(0) }
    // Erst wenn Zeilen und Notizen des Fotos da sind, wird gesetzt – sonst rechnete der Notensatz beim Öffnen zweimal
    var linesRead by remember(info.id) { mutableStateOf(false) }
    var marksRead by remember(info.id) { mutableStateOf(false) }
    val notesLayer by produceState<Pair<android.graphics.Bitmap, List<com.nicedevelopments.vomblatt.model.SystemGeom>>?>(null, info.id, added) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                if (!info.notes.exists() || !info.layout.exists()) return@runCatching null
                val b = android.graphics.BitmapFactory.decodeFile(info.notes.absolutePath) ?: return@runCatching null
                b to com.nicedevelopments.vomblatt.recognize.Overlay.parse(info.layout.readText()).systems()
            }.getOrNull()
        }
        marksRead = true
    }
    // Notenzeilen des Fotos (auch ohne Notiz-Ebene): Notenbild im Original-Layout
    val photoSystems by produceState<List<com.nicedevelopments.vomblatt.model.SystemGeom>?>(null, info.id) {
        value = withContext(Dispatchers.IO) {
            runCatching { if (info.layout.exists()) com.nicedevelopments.vomblatt.recognize.Overlay.parse(info.layout.readText()).systems() else null }.getOrNull()
        }
        linesRead = true
    }
    var selected by remember { mutableStateOf<Pair<Long, Int>?>(null) }
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var export by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var choosingSound by remember { mutableStateOf(false) }
    var transposing by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    fun reload() { harpPrefs = store.load(); changed++ }
    var explained by remember { mutableStateOf(false) }
    // Zurück schließt zuerst die Korrektur bzw. die Schleifenwahl
    androidx.activity.compose.BackHandler(selected != null || loopPick != null) { selected = null; loopPick = null }

    // Was klingt gerade?
    val sounding = remember(pos, perf) {
        val t = pos.toInt()
        perf.notes.filter { it.tick <= t && t < it.tick + it.length }
    }
    val activeChords = remember(sounding) { sounding.map { it.chordId }.toSet() }
    // Laufender Melodieton: bleibt über die winzige Pause bis zum nächsten stehen
    val current = remember(pos.toInt(), perf) {
        val t = pos.toInt()
        perf.notes.lastOrNull { it.tick <= t && t <= it.tick + it.length + TPQ / 12 }?.let { plan.indexOf(it.chordId) } ?: -1
    }
    val located = perf.locate(pos.toInt())
    // Wiederholung, Klammer, D.C., D.S., Coda, Schleife: weicher, sehr kurzer Übergang (nur beim Abspielen und wenn das
    // Handy Bewegungen nicht abgeschaltet hat)
    val jump = if (!playing || !android.animation.ValueAnimator.areAnimatorsEnabled()) null
        else Jump.next(perf, pos, loop?.let { perf.tickOfMeasure(it.first)..perf.endOfMeasure(it.last) }, tempo * TPQ / 60000.0)
    val suspicious = remember(s) { s.measures.indices.filter { s.measures[it].suspicious() }.toSet() }

    // Korrektur: Verlauf zum Rückgängigmachen; beim Ziehen mit gedrücktem Finger die Ausgangsfassung
    val history = remember { mutableStateListOf<Score>() }
    val future = remember { mutableStateListOf<Score>() } // zum Wiederholen nach Rückgängig
    var holdBase by remember { mutableStateOf<Score?>(null) }
    var holdChanged by remember { mutableStateOf(false) }
    var holdNote by remember { mutableStateOf<Pair<Long, Int>?>(null) }
    // Notenwert für neu gesetzte Noten: zuletzt gewählter, sonst Viertel
    var insertTicks by remember { mutableStateOf(com.nicedevelopments.vomblatt.model.TPQ) }
    fun pushHistory(old: Score) { history.add(old); if (history.size > 80) history.removeAt(0); future.clear() }
    fun save(ns: Score) { library.saveLater(info, ns) { info = it } }
    // Nachtrag der Erkennung in den offenen Stand und den Verlauf übernehmen; nicht mitten in einer Ziehbewegung
    LaunchedEffect(initial.id) {
        library.completed.collect { c ->
            if (c == null || c.info.id != initial.id) return@collect
            snapshotFlow { holdBase }.first { it == null }
            fun with(x: Score) = com.nicedevelopments.vomblatt.model.LateMarks.merge(c.early, c.full, x)
            val now = score ?: return@collect
            val ns = with(now)
            history.indices.forEach { history[it] = with(history[it]) }
            future.indices.forEach { future[it] = with(future[it]) }
            info = c.info; added++
            if (ns !== now) { score = ns; save(ns) }
            library.completed.compareAndSet(c, null)
        }
    }
    // Jede Änderung setzt auf dem neuesten Stand auf (nicht auf dem beim Zeichnen gemerkten – sonst gingen
    // Korrekturen verloren, Fable-Prüfung 19.11.)
    fun edit(f: (Score) -> Score) {
        val cur = score ?: return
        val ns = com.nicedevelopments.vomblatt.model.SameBars.sync(cur, f(cur))
        if (ns == cur) return
        pushHistory(cur)
        score = ns
        save(ns)
    }
    fun preview(chordId: Long, noteIndex: Int, sc: Score = s) {
        sc.chordById(chordId)?.second?.notes?.getOrNull(noteIndex)?.let { engine.preview(it.key) }
    }
    /** Änderung, nach der die Auswahl dem Ton folgen soll (Tonhöhe, Oktave, andere Hand …). */
    fun editFollow(f: (Score) -> Pair<Score, Pair<Long, Int>?>) {
        val cur = score ?: return
        val (made, sel) = f(cur)
        val ns = com.nicedevelopments.vomblatt.model.SameBars.sync(cur, made)
        if (sel == null || ns == cur) return
        pushHistory(cur); score = ns; save(ns)
        selected = sel; preview(sel.first, sel.second, ns)
    }
    fun followSelection(sc: Score) {
        val sel = selected ?: return
        val c = sc.chordById(sel.first)?.second
        selected = when {
            c == null -> null
            sel.second >= c.notes.size -> sel.first to (c.notes.size - 1)
            else -> sel
        }
    }
    // Nach Rückgängig/Wiederholen die geänderte Stelle wählen – das Notenbild rollt dorthin (Fable-Prüfung 2:
    // „Rückgängig ist blind“, wenn die Änderung außerhalb des Bildes lag)
    fun showChange(from: Score, to: Score) {
        val id = ScoreEdit.changedChord(from, to) ?: ScoreEdit.changedChord(to, from)?.takeIf { to.chordById(it) != null }
        // Die gewählte Note selbst geändert (Notenwert, Tonhöhe …)? Dann bleibt sie gewählt.
        selected?.let { sel ->
            val c = to.chordById(sel.first)?.second
            if (c != null && from.chordById(sel.first)?.second != c) { selected = sel.first to sel.second.coerceAtMost(c.notes.size - 1).coerceAtLeast(0); return }
        }
        if (id == null) { followSelection(to); return }
        val c = to.chordById(id)?.second ?: run { followSelection(to); return }
        val keep = selected?.takeIf { it.first == id }?.second
        selected = id to (keep?.coerceAtMost(c.notes.size - 1) ?: 0).coerceAtLeast(0)
    }
    fun redo() {
        val cur = score ?: return
        val next = future.removeLastOrNull() ?: return
        history.add(cur); score = next; save(next); showChange(cur, next)
    }
    fun undo() {
        val cur = score ?: return
        val prev = history.removeLastOrNull() ?: return
        future.add(cur)
        score = prev; save(prev); showChange(cur, prev)
    }


    fun tapMeasure(mi: Int, tick: Int) {
        if (hear != null && mi !in (lines ?: hear)) { pro.open(); return }
        if (hear != null && mi !in all) return // steht in der Zeile, kommt in der Hörprobe aber nicht vor (Klammer)
        val lp = loopPick
        when {
            lp == -1 -> loopPick = mi
            lp != null -> { loop = minOf(lp, mi)..maxOf(lp, mi); loopPick = null; jumpTo(perf.tickOfMeasure(minOf(lp, mi))) }
            // Tippen: Abspielmarker genau an die getippte Stelle (bei Wiederholungen der nächstgelegene Durchgang)
            else -> {
                selected = null; jumpTo(perf.tickAt(mi, tick, pos.toInt()))
                // einmal je Besuch erklären, was der rote Punkt bedeutet
                if (mi in suspicious && view == VIEW_SCORE && !playing && !explained) {
                    explained = true
                    android.widget.Toast.makeText(ctx, R.string.suspicious_hint, android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val editPanel: @Composable (Pair<Long, Int>) -> Unit = { sel ->
            // so, wie es im Notenbild steht (transponierende Stimmen)
            val chord = s.written.chordById(sel.first)?.second
            if (chord != null) EditPanel(
                score = s,
                chord, sel.second,
                onClose = { selected = null },
                canUndo = history.isNotEmpty(), onUndo = { undo() },
                canRedo = future.isNotEmpty(), onRedo = { redo() },
                balance = ScoreEdit.balance(s.measures[s.chordById(sel.first)?.first ?: 0]),
                // Tonhöhe: die Auswahl folgt dem Ton (im Akkord ändert sich sonst die Reihenfolge)
                onStep = { d ->
                    editFollow { st ->
                        val (mi, c) = st.chordById(sel.first) ?: return@editFollow st to null
                        val p = c.notes.getOrNull(sel.second)?.pitch?.shiftDiatonic(d) ?: return@editFollow st to null
                        val to = p.copy(alter = com.nicedevelopments.vomblatt.model.keyAlter(st.measures[mi].fifths, p.step))
                        val ns = ScoreEdit.step(st, sel.first, sel.second, d)
                        ns to (sel.first to ScoreEdit.indexOf(ns, sel.first, to.midi))
                    }
                },
                onOctave = { d ->
                    editFollow { st ->
                        val to = st.chordById(sel.first)?.second?.notes?.getOrNull(sel.second)?.pitch?.shiftDiatonic(7 * d)
                            ?: return@editFollow st to null
                        val ns = ScoreEdit.octave(st, sel.first, sel.second, d)
                        ns to (sel.first to ScoreEdit.indexOf(ns, sel.first, to.midi))
                    }
                },
                onAlter = { a -> edit { ScoreEdit.setAlter(it, sel.first, sel.second, a) }; preview(sel.first, sel.second, score!!) },
                onDuration = { t, d ->
                    insertTicks = com.nicedevelopments.vomblatt.model.dotted(t.ticks, d)
                    edit { ScoreEdit.setDuration(it, sel.first, t, d) }
                },
                onMove = { dir -> edit { ScoreEdit.swapWithNeighbor(it, sel.first, dir) } },
                onOtherHand = { editFollow { ScoreEdit.moveToStaff(it, sel.first, sel.second) } },
                onDelete = {
                    edit { ScoreEdit.deleteNote(it, sel.first, sel.second) }
                    // Panel bleibt offen (auch wenn eine Pause daraus wird) – sonst wäre Rückgängig weg
                    // (entfällt eine überzählige Note ganz, geht die Auswahl zur letzten des Takts)
                    val now = score!!
                    selected = if (now.chordById(sel.first) != null) sel.first to 0
                        else s.chordById(sel.first)?.let { (mi, c) -> now.measures[mi].chords.filter { it.staff == c.staff }.maxByOrNull { it.start } }?.let { it.id to 0 }
                },
                onAdd = {
                    edit { ScoreEdit.addNote(it, sel.first) }
                    val c2 = score!!.chordById(sel.first)?.second
                    if (c2 != null) { val ni = c2.notes.indices.maxBy { c2.notes[it].pitch.diatonic }; selected = sel.first to ni; preview(sel.first, ni, score!!) }
                },
                onAccent = { edit { ScoreEdit.toggleAccent(it, sel.first) } },
                onTie = { edit { ScoreEdit.toggleTie(it, sel.first, sel.second) } },
            )
    }
    // Die gewählte Note gibt es nicht mehr (z. B. nach Rückgängig): Korrektur schließen
    LaunchedEffect(s, selected) { selected?.let { if (s.chordById(it.first) == null) selected = null } }

    // Querformat: Noten bekommen die Höhe, Bedienung in einer kompakten Zeile, ohne Klaviatur
    val cfg = androidx.compose.ui.platform.LocalConfiguration.current
    val landscape = cfg.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE && cfg.screenHeightDp < 600
    // Breiter Bildschirm: die Korrektur steht neben den Noten statt darunter
    val narrow = cfg.screenWidthDp < 420
    val sidePanel = landscape || cfg.screenWidthDp >= 840
    Column(Modifier.fillMaxSize().background(ink.bg)) {
        // Kopf
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconAction(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), { engine.pause(); onBack() })
            Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                // Schmales Handy: lange Titel zweizeilig und etwas kleiner statt nach wenigen Buchstaben abgeschnitten
                val long = narrow && s.title.length > 12
                Text(
                    s.title, style = if (long) Type.item.copy(fontSize = 14.sp, lineHeight = 17.sp) else Type.item, color = ink.ink,
                    maxLines = if (long) 2 else 1, overflow = TextOverflow.Ellipsis,
                )
                Text(modeLabel(melody.mode, melody.fifths) + " · " + barCount(s).let { pluralStringResource(R.plurals.measures, it, it) }, style = Type.small, color = ink.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (landscape) { ViewTabs(info.hasPhoto, view, tight = true) { view = it }; Spacer(Modifier.width(8.dp)); HarpChip(plan, { harpSheet = true }) }
            Box {
                IconAction(Icons.Outlined.MoreVert, stringResource(R.string.more_actions), { menu = true })
                DropdownMenu(menu, { menu = false }) {
                    if (!info.fromSongbook) DropdownMenuItem(text = { Text(stringResource(R.string.rename), style = Type.body) }, onClick = { menu = false; renaming = true })
                    if (hear == null) DropdownMenuItem(text = { Text(stringResource(R.string.transpose), style = Type.body) }, onClick = { menu = false; transposing = true })
                    DropdownMenuItem(text = { Text(stringResource(R.string.export), style = Type.body) }, trailingIcon = if (isPro) null else ({ Icon(Icons.Outlined.Lock, null, tint = ink.ink3, modifier = Modifier.size(16.dp)) }), onClick = { menu = false; pro.require { export = true } })
                    if (remember(info.id, added) { info.clean.exists() } && view == VIEW_PHOTO) DropdownMenuItem(
                        text = { Text(if (showClean) stringResource(R.string.show_original_photo) else stringResource(R.string.brighten_photo), style = Type.body) },
                        onClick = { menu = false; showClean = !showClean; prefs.edit().putBoolean("cleanPhoto", showClean).apply() },
                    )
                    // PDF-Seiten haben keine Handschrift, nur unverstandenen Druck; der bleibt immer stehen
                    if (notesLayer != null && info.clean.exists() && view == VIEW_SCORE) DropdownMenuItem(
                        text = { Text(if (showNotes) stringResource(R.string.hide_annotations) else stringResource(R.string.show_annotations), style = Type.body) },
                        onClick = { menu = false; showNotes = !showNotes; prefs.edit().putBoolean("notes", showNotes).apply() },
                    )
                    if (hear == null) DropdownMenuItem(text = { Text(stringResource(R.string.discard_edits), style = Type.body) }, onClick = { menu = false; confirmDiscard = true })
                    DropdownMenuItem(text = { Text(stringResource(R.string.settings), style = Type.body) }, onClick = { menu = false; settings = true })
                    if (!info.fromSongbook) DropdownMenuItem(text = { Text(stringResource(R.string.delete_piece), style = Type.body, color = ink.warn) }, onClick = { menu = false; confirmDelete = true })
                }
            }
        }

        if (!landscape) Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            ViewTabs(info.hasPhoto, view, tight = narrow) { view = it }
            Spacer(Modifier.width(8.dp))
            HarpChip(plan, { harpSheet = true }, Modifier.weight(1f, fill = false))
        }

        // Inhalt
        Row(Modifier.weight(1f).fillMaxWidth()) {
        val hintSpace = if (hear == null) 0 else with(LocalDensity.current) { 70.dp.roundToPx() }
        Box(Modifier.weight(1f)) {
            if (view == VIEW_TABS) TabsArea(s, plan, current, playing, loopShown, perf, perf.playedIndexAt(pos.toInt()), hear, { lines = it }, hintSpace) { mi, tick -> tapMeasure(mi, tick) }
            else if (!(linesRead && marksRead) && (view == VIEW_SCORE || !info.hasPhoto)) Unit
            else if (view == VIEW_SCORE || !info.hasPhoto) androidx.compose.runtime.key(remember(changed) { harpContext.getSharedPreferences("app", android.content.Context.MODE_PRIVATE).getInt("lineMode", 0) }) { ScoreArea(s, activeChords, selected?.first, located, loopShown, suspicious, frac = perf.beyond(pos),
                notes = notesLayer?.let { (b, g) -> Triple(b, info.notesScale, g) }, showNotes = showNotes,
                tabs = melody.staff to plan.tabs, quiet = quiet, photoSystems = photoSystems, playing = playing, pos = pos, jump = jump, perf = perf, selectedNote = selected?.second ?: -1, added = added, found = if (sounds.band != null && !com.nicedevelopments.vomblatt.model.Accompaniment.printed(s)) s.foundChords else null, verse = verse, hear = hear, onLines = { lines = it }, covered = hintSpace,
                // Gedrückt halten: auf einer Note auswählen, an leerer Stelle eine neue Note setzen;
                // weiter nach oben/unten ziehen ändert die Tonhöhe (gespeichert beim Loslassen)
                onHold = { h ->
                    if (loopPick != null || hear != null) return@ScoreArea
                    when (h) {
                        is Hold.Head -> {
                            selected = h.chordId to h.noteIndex
                            holdBase = score; holdNote = h.chordId to h.noteIndex; holdChanged = false
                            if (h.noteIndex >= 0) preview(h.chordId, h.noteIndex)
                        }
                        is Hold.Spot -> {
                            // neue Noten nur, wenn korrigiert wird (Panel offen) – sonst entstand beim zögerlichen
                            // Scrollen versehentlich eine Note (Fable-Prüfung 19.11.)
                            val sel0 = selected ?: return@ScoreArea
                            val cur = score ?: return@ScoreArea
                            val m = cur.measures.getOrNull(h.measure) ?: return@ScoreArea
                            val bottomLine = m.clefAt(h.staff, h.tick).bottom
                            // Notenwert wie die gerade bearbeitete Note (dort lässt er sich vorher wählen)
                            val want = cur.chordById(sel0.first)?.second?.let { if (it.tuplet != 0) com.nicedevelopments.vomblatt.model.dotted(it.type.ticks, it.dots) else it.duration } ?: insertTicks
                            val (made, sel) = ScoreEdit.insertAt(cur, h.measure, h.staff, h.tick, h.pos + bottomLine, want)
                            if (sel == null) return@ScoreArea
                            val ns = com.nicedevelopments.vomblatt.model.SameBars.sync(cur, made)
                            pushHistory(cur); score = ns
                            selected = sel; holdBase = ns; holdNote = sel; holdChanged = true
                            preview(sel.first, sel.second, ns)
                        }
                    }
                },
                onHoldMove = { steps ->
                    val base = holdBase ?: return@ScoreArea
                    val (id, ni) = holdNote ?: return@ScoreArea
                    if (ni < 0) return@ScoreArea
                    val (mi, c) = base.chordById(id) ?: return@ScoreArea
                    val from = c.notes.getOrNull(ni)?.pitch ?: return@ScoreArea
                    val to = from.shiftDiatonic(steps).let { p ->
                        if (steps == 0) from else p.copy(alter = com.nicedevelopments.vomblatt.model.keyAlter(base.measures[mi].fifths, p.step))
                    }
                    if (!holdChanged && steps != 0) { pushHistory(base); holdChanged = true }
                    val ns = if (steps == 0) base else com.nicedevelopments.vomblatt.model.SameBars.sync(base, ScoreEdit.step(base, id, ni, steps))
                    score = ns
                    val idx = ScoreEdit.indexOf(ns, id, to.midi)
                    if (idx >= 0) { selected = id to idx; preview(id, idx, ns) }
                },
                onHoldEnd = {
                    // hin- und wieder zurückgezogen: nichts geändert, kein leerer Schritt zum Rückgängigmachen
                    if (holdChanged && history.lastOrNull() == score) history.removeAt(history.lastIndex)
                    else if (holdChanged) score?.let { save(it) }
                    holdBase = null; holdNote = null; holdChanged = false
                },
                onTapMeasure = { mi, tick -> tapMeasure(mi, tick) }) }
            else PhotoArea(info, s, plan, current, activeChords, located, clean = remember(showClean, info.id, added) { showClean && info.clean.exists() }, playing = playing, pos = pos, jump = jump, frac = perf.beyond(pos))
            // bleibt auch beim Abspielen stehen; das Mitscrollen lässt den Platz darunter frei
            androidx.compose.animation.AnimatedVisibility(hear != null, Modifier.align(Alignment.BottomCenter), enter = fadeIn(tween(200)), exit = fadeOut(tween(120))) { PreviewHint { pro.open() } }
        }
            val side = selected
            if (sidePanel && side != null) Column(
                Modifier.width(356.dp).fillMaxHeight().background(ink.surface).verticalScroll(rememberScrollState())
                    .navigationBarsPadding().padding(horizontal = 14.dp, vertical = 12.dp),
            ) { editPanel(side) }
        }

        // Steuerung bzw. Korrektur
        if (!(landscape && selected != null)) Column(
            Modifier
                .fillMaxWidth()
                .sheetShadow(26.dp)
                .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                .background(ink.surface)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = if (landscape) 4.dp else if (selected == null || sidePanel) 0.dp else 14.dp, bottom = if (landscape) 4.dp else 14.dp)
        ) {
            val sel = selected.takeIf { !sidePanel }
            AnimatedContent(sel != null, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) }, label = "panel") { editing ->
                if (editing && sel != null) {
                    editPanel(sel)
                } else if (landscape) {
                    Column {
                        if (loopPick != null) Text(
                            if (loopPick == -1) stringResource(R.string.loop_pick_first) else stringResource(R.string.loop_pick_last),
                            style = Type.label.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Content), color = ink.accentText,
                        )
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            IconAction(Icons.Outlined.SkipPrevious, stringResource(R.string.to_start), { toStart() }, size = 40.dp)
                            Timeline(pos, perf.totalTicks, Modifier.weight(1f)) { t -> jumpTo(t) }
                            TempoStepper(tempo, sheetTempo = s.tempo, allowed = { it() }) { t -> tempo = t }
                            ToggleTile(Icons.Outlined.Repeat, stringResource(R.string.loop), loop != null || loopPick != null, { toggleLoop() })
                            ToggleTile(Icons.AutoMirrored.Outlined.TrendingUp, stringResource(R.string.climb), climb != null, { toggleClimb() }, locked = !climbFree)
                            PlayButton(playing, ready) { playOrPause() }
                            ToggleTile(Icons.Outlined.MusicNote, stringResource(if (freeBand) R.string.band_short else R.string.sound_short), if (freeBand) sounds.band != null else !melodyOn || sounds != usual, { if (freeBand) toggleBand() else pro.require { choosingSound = true } }, locked = !isPro && !freeBand)
                            ToggleTile(Icons.Outlined.Timer, stringResource(R.string.metronome), metro, { metro = !metro })
                        }
                    }
                } else {
                    Column {
                        // Die oberste Zeile des Diagramms hat nur ein Feld ganz rechts: der Griff steht daneben statt darüber
                        Box(Modifier.align(Alignment.CenterHorizontally)) {
                            val compact = cfg.screenHeightDp < 720
                            val beside = remember(plan, compact) { HarpGrid.rows(plan, compact).first == -2 }
                            androidx.compose.animation.AnimatedVisibility(diagram, Modifier.align(Alignment.TopCenter)) {
                                HarpDiagram(
                                    plan, current, rowHeight = (cfg.screenHeightDp * .0225f).coerceIn(16f, 26f).dp, compact = compact, middle = remember(changed) { !store.holesOnTop },
                                    Modifier.widthIn(max = 560.dp).padding(top = if (beside) 9.dp else 22.dp, bottom = 10.dp),
                                )
                            }
                            Handle(diagram, Modifier.align(Alignment.TopCenter)) { diagram = it; store.diagram = it }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconAction(Icons.Outlined.SkipPrevious, stringResource(R.string.to_start), { toStart() }, size = 40.dp)
                            Timeline(pos, perf.totalTicks, Modifier.weight(1f)) { t -> jumpTo(t) }
                            TempoStepper(tempo, sheetTempo = s.tempo, allowed = { it() }) { t -> tempo = t }
                        }
                        Spacer(Modifier.height(6.dp))
                        if (loopPick != null) {
                            Text(
                                if (loopPick == -1) stringResource(R.string.loop_pick_first) else stringResource(R.string.loop_pick_last),
                                style = Type.label.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Content), color = ink.accentText, modifier = Modifier.padding(bottom = 6.dp),
                            )
                        }
                        climb?.let { Text(stringResource(R.string.climb_hint, it.goal) + if (isPro) "" else " · " + tryCount.format(java.util.Locale.ROOT, (pro.climbs.intValue + if (climbCounted) 0 else 1).coerceAtMost(com.nicedevelopments.vomblatt.pro.ProBilling.CLIMBS), com.nicedevelopments.vomblatt.pro.ProBilling.CLIMBS), style = Type.label.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Content), color = ink.accentText, modifier = Modifier.padding(bottom = 6.dp)) }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            // fünf gleich breite Plätze, in jedem steht der Knopf mittig
                            @Composable fun place(tile: @Composable () -> Unit) = Box(Modifier.weight(1f).heightIn(min = 64.dp), contentAlignment = Alignment.TopCenter) { tile() } // Symbole auf einer Höhe, auch wenn ein Name zwei Zeilen braucht
                            place { ToggleTile(Icons.Outlined.Repeat, stringResource(R.string.loop), loop != null || loopPick != null, { toggleLoop() }) }
                            place { ToggleTile(Icons.AutoMirrored.Outlined.TrendingUp, stringResource(R.string.climb), climb != null, { toggleClimb() }, locked = !climbFree) }
                            place { PlayButton(playing, ready) { playOrPause() } }
                            place { ToggleTile(Icons.Outlined.MusicNote, stringResource(if (freeBand) R.string.band_short else R.string.sound_short), if (freeBand) sounds.band != null else !melodyOn || sounds != usual, { if (freeBand) toggleBand() else pro.require { choosingSound = true } }, locked = !isPro && !freeBand) }
                            place { ToggleTile(Icons.Outlined.Timer, stringResource(R.string.metronome), metro, { metro = !metro }) }
                        }
                    }
                }
            }
        }
    }

    if (choosingSound) SoundDialog(sounds, melodyOn, hasChords, { chosenSounds = it }, { right = it }) { choosingSound = false }
    if (settings) SettingsDialog(dark, onDark, pro, onChanged = { reload() }) { settings = false }
    if (renaming) {
        var text by remember { mutableStateOf(s.title) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text(stringResource(R.string.rename_title), style = Type.item) },
            text = { OutlinedTextField(text, { text = it }, singleLine = true, textStyle = Type.body) },
            confirmButton = { TextButton({ renaming = false; edit { it.copy(title = text.trim().ifEmpty { it.title }) } }) { Text(stringResource(R.string.save)) } },
            dismissButton = { TextButton({ renaming = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(stringResource(R.string.discard_edits) + "?", style = Type.item) },
            text = { Text(stringResource(R.string.discard_body), style = Type.body) },
            confirmButton = { TextButton({
                confirmDiscard = false; selected = null; history.clear(); future.clear()
                library.resetLater(info) { sc, i -> score = sc; info = i }
            }) { Text(stringResource(R.string.discard), color = ink.warn) } },
            dismissButton = { TextButton({ confirmDiscard = false }) { Text(stringResource(R.string.keep)) } },
        )
    }
    if (export) ExportDialog(
        s, full, climb?.before ?: tempo, plan, melody.staff to plan.tabs,
        stringResource(R.string.harp_chip, harpName(plan.harpKey), plan.rating.position), modeLabel(melody.mode, melody.fifths),
    ) { export = false }
    if (harpSheet) HarpSheet(
        plan,
        onLevel = { harpPrefs = harpPrefs.copy(level = it); store.save(harpPrefs) },
        // die Lage bleibt: Die Balken aller Positionen gelten schon für sie
        onPosition = { position = it; store.setPosition(info.id, it) },
        onOctave = { shift(octave + it) },
        onOwn = { own = it; store.setOwn(info.id, it) },
        onClose = { harpSheet = false },
    )
    if (transposing) TransposeDialog(s, plan, onClose = { transposing = false }, onOctave = { shift(octave + it) }) { n ->
        transposing = false
        if (n != 0) edit { com.nicedevelopments.vomblatt.model.Transpose.apply(it, n) }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_title, s.title), style = Type.item) },
            text = { Text(stringResource(R.string.delete_body), style = Type.body) },
            confirmButton = { TextButton({ confirmDelete = false; engine.pause(); onDeleted() }) { Text(stringResource(R.string.delete), color = ink.warn) } },
            dismissButton = { TextButton({ confirmDelete = false }) { Text(stringResource(R.string.keep)) } },
        )
    }
}

/** Unter der Hörprobe: dass es weitergeht, und der Weg dorthin. */
@Composable
private fun PreviewHint(onClick: () -> Unit) {
    val ink = LocalInk.current
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 14.dp).lifted(RoundedCornerShape(24.dp), 6.dp).clip(RoundedCornerShape(24.dp)).background(ink.accent)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Lock, null, tint = ink.onAccent, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(9.dp))
        Text(stringResource(R.string.preview_more), style = Type.label.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Content), color = ink.onAccent)
    }
}

/** So lange klingt die Hörprobe nach ihrer letzten Zeile noch aus (Sekunden). */
private const val FADE_S = 3.0

private const val VIEW_SCORE = 0
private const val VIEW_PHOTO = 1
private const val VIEW_TABS = 2

/** Griff wie an jedem Blatt von unten: tippen oder ziehen blendet das Harp-Diagramm aus und ein. */
@Composable
private fun Handle(open: Boolean, modifier: Modifier, onOpen: (Boolean) -> Unit) {
    val ink = LocalInk.current
    val text = stringResource(if (open) R.string.harp_diagram_hide else R.string.harp_diagram_show)
    val drag = androidx.compose.foundation.gestures.rememberDraggableState { d -> if (d > 3) onOpen(false) else if (d < -3) onOpen(true) }
    Box(
        modifier.width(120.dp).height(22.dp)
            .draggable(drag, androidx.compose.foundation.gestures.Orientation.Vertical)
            .clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null, onClickLabel = text) { onOpen(!open) }
            .semantics { contentDescription = text },
        contentAlignment = Alignment.Center,
    ) { Box(Modifier.width(32.dp).height(4.dp).clip(CircleShape).background(ink.line)) }
}

/** Foto · Noten + Tabs · nur Tabs. */
@Composable
private fun ViewTabs(photo: Boolean, view: Int, tight: Boolean, onView: (Int) -> Unit) {
    val order = if (photo) listOf(VIEW_PHOTO, VIEW_SCORE, VIEW_TABS) else listOf(VIEW_SCORE, VIEW_TABS)
    val names = order.map { stringResource(when (it) { VIEW_PHOTO -> R.string.view_photo; VIEW_SCORE -> R.string.view_score; else -> R.string.view_tabs }) }
    Segmented(names, order.indexOf(view).coerceAtLeast(0), { onView(order[it]) }, tight = tight)
}

@Composable
private fun PlayButton(playing: Boolean, ready: Boolean, onClick: () -> Unit) {
    val ink = LocalInk.current
    Box(
        Modifier.size(64.dp).then(if (ready) Modifier.lifted(CircleShape, 2.dp) else Modifier).clip(CircleShape).background(if (ready) ink.accent else ink.raised).clickable(enabled = ready, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // die Töne werden noch geladen
        if (!ready) androidx.compose.material3.CircularProgressIndicator(Modifier.size(30.dp), color = ink.ink2, strokeWidth = 2.5.dp)
        else Icon(
            if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
            if (playing) stringResource(R.string.pause) else stringResource(R.string.play),
            tint = if (ready) ink.onAccent else ink.ink3, modifier = Modifier.size(34.dp),
        )
    }
}

/** Name einer Stimme im mehrstimmigen Satz: der gedruckte, sonst „Stimme 2“. */
@Composable
private fun voiceName(e: com.nicedevelopments.vomblatt.model.Ensemble, staff: Int): String =
    e.line(staff)?.name?.ifEmpty { null } ?: stringResource(R.string.voice_n, e.voices.indexOfFirst { it.staff == staff } + 1)

/** Zahl der Takte, wie sie im Notenbild gezählt werden (ein Auftakt zählt nicht). */
private fun barCount(s: Score): Int = s.numbers.lastOrNull()?.takeIf { it > 0 } ?: s.measures.size

/** Transponieren: Halbtöne ändern die Tonart (und damit die Harp), Oktaven nur die Lage auf der Harp. */
@Composable
private fun TransposeDialog(s: Score, plan: com.nicedevelopments.vomblatt.harp.HarpPlan, onClose: () -> Unit, onOctave: (Int) -> Unit, onApply: (Int) -> Unit) {
    val ink = LocalInk.current
    val range = remember(s) { com.nicedevelopments.vomblatt.model.Transpose.range(s).let { maxOf(it.first, -11)..minOf(it.last, 11) } }
    var n by remember { mutableIntStateOf(0) }
    var o by remember { mutableIntStateOf(0) }
    val from = s.measures.firstOrNull()?.fifths ?: 0
    fun signed(v: Int) = (if (v > 0) "+" else if (v < 0) "−" else "") + kotlin.math.abs(v)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.transpose), style = Type.item) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                StepperRow(stringResource(R.string.semitones), signed(n), n > range.first, n < range.last) { n += it }
                StepperRow(stringResource(R.string.octaves), signed(o), o > 0 || o == 0 && plan.canLower, o < 0 || o == 0 && plan.canRaise) { o += it }
                Spacer(Modifier.height(12.dp))
                Text(
                    modeLabel(plan.melody.mode, from) + if (n != 0) "  →  " + modeLabel(plan.melody.mode, com.nicedevelopments.vomblatt.model.Transpose.key(from, n)) else "",
                    style = Type.item, color = ink.ink, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton({ if (o != 0) onOctave(o); onApply(n) }, enabled = n != 0 || o != 0) { Text(stringResource(R.string.apply)) } },
        dismissButton = { TextButton(onClose) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Zeitleiste: zeigt, wo man im Stück ist; Ziehen springt an die Stelle. */
@Composable
private fun Timeline(pos: Double, total: Int, modifier: Modifier = Modifier, onSeek: (Int) -> Unit) {
    val ink = LocalInk.current
    var dragging by remember { mutableStateOf<Float?>(null) }
    val value = dragging ?: if (total > 0) (pos / total).toFloat().coerceIn(0f, 1f) else 0f
    Slider(
        value = value,
        onValueChange = { dragging = it },
        onValueChangeFinished = { dragging?.let { onSeek((it * total).toInt()) }; dragging = null },
        modifier = modifier,
        colors = SliderDefaults.colors(thumbColor = ink.ink, activeTrackColor = ink.ink, inactiveTrackColor = ink.line),
    )
}

/** Tempo als Zahl: − / +, gedrückt halten läuft durch, Tippen auf die Zahl = Eingabe über die Zahlentastatur. */
@Composable
private fun TempoStepper(tempo: Int, sheetTempo: Int, allowed: (() -> Unit) -> Unit, onChange: (Int) -> Unit) {
    val ink = LocalInk.current
    var typing by remember { mutableStateOf(false) }
    val now by androidx.compose.runtime.rememberUpdatedState(tempo)
    fun set(v: Int) = onChange(v.coerceIn(TEMPO_RANGE))
    if (typing) TempoDialog(tempo, sheetTempo, onClose = { typing = false }) { typing = false; set(it) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(ink.raised)
                .holdable(stringResource(R.string.slower)) { set(now - it) },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Outlined.Remove, stringResource(R.string.slower), tint = ink.ink, modifier = Modifier.size(18.dp)) }
        Column(
            Modifier.width(58.dp).clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = stringResource(R.string.tempo)) { allowed { typing = true } },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("$tempo", style = Type.number, color = if (tempo == sheetTempo) ink.ink else ink.accent)
            Text("♩ / min", style = Type.small.capped(), color = ink.ink3, maxLines = 1, softWrap = false)
        }
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(ink.raised)
                .holdable(stringResource(R.string.faster)) { set(now + it) },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Outlined.Add, stringResource(R.string.faster), tint = ink.ink, modifier = Modifier.size(18.dp)) }
    }
}

private val TEMPO_RANGE = 20..240

/** Tippen = ein Schritt; gedrückt halten läuft durch, nach einer Weile schneller. [step] bekommt die Schrittweite. */
@Composable
private fun Modifier.holdable(label: String, step: (Int) -> Unit): Modifier {
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val act by androidx.compose.runtime.rememberUpdatedState(step)
    val pressed by source.collectIsPressedAsState()
    // nach dem Durchlaufen zählt das Loslassen nicht noch einmal
    val ran = remember { booleanArrayOf(false) }
    LaunchedEffect(pressed) {
        if (!pressed) return@LaunchedEffect
        ran[0] = false; kotlinx.coroutines.delay(400); var n = 0
        while (true) { ran[0] = true; act(1); n++; kotlinx.coroutines.delay(if (n < 15) 70 else 30) }
    }
    return clickable(source, androidx.compose.foundation.LocalIndication.current, onClickLabel = label) { if (ran[0]) ran[0] = false else act(1) }
}

/** Tempo eintippen: öffnet gleich die Zahlentastatur, die alte Zahl ist markiert und wird beim Tippen ersetzt. */
@Composable
private fun TempoDialog(tempo: Int, sheetTempo: Int, onClose: () -> Unit, onApply: (Int) -> Unit) {
    val ink = LocalInk.current
    var field by remember { mutableStateOf(TextFieldValue("$tempo", TextRange(0, "$tempo".length))) }
    val value = field.text.toIntOrNull()?.takeIf { it in TEMPO_RANGE }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { withFrameNanos { }; focus.requestFocus(); keyboard?.show() }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.tempo), style = Type.item) },
        text = {
            Column {
                OutlinedTextField(
                    field,
                    { v -> if (v.text.length <= 3 && v.text.all { it.isDigit() }) field = v },
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    singleLine = true, textStyle = Type.number,
                    suffix = { Text("♩ / min", style = Type.label, color = ink.ink3) },
                    supportingText = { Text("${TEMPO_RANGE.first} – ${TEMPO_RANGE.last}", style = Type.small) },
                    isError = field.text.isNotEmpty() && value == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { value?.let(onApply) }),
                )
                if (tempo != sheetTempo) TextButton({ onApply(sheetTempo) }) { Text(stringResource(R.string.tempo_from_sheet) + ": $sheetTempo") }
            }
        },
        confirmButton = { TextButton({ value?.let(onApply) }, enabled = value != null) { Text(stringResource(R.string.apply)) } },
        dismissButton = { TextButton(onClose) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun ScoreArea(
    s: Score, active: Set<Long>, selected: Long?, located: Pair<Int, Int>?, loop: IntRange?, suspicious: Set<Int>,
    /** Bruchteil des laufenden Ticks: der Zeitbalken läuft stufenlos statt in Tick-Schritten. */
    frac: Float = 0f,
    onHold: (Hold) -> Unit, onTapMeasure: (Int, Int) -> Unit,
    onHoldMove: (Int) -> Unit = {}, onHoldEnd: () -> Unit = {},
    selectedNote: Int = -1,
    notes: Triple<android.graphics.Bitmap, Float, List<com.nicedevelopments.vomblatt.model.SystemGeom>>? = null,
    showNotes: Boolean = true,
    /** Notenzeilen des Fotos: Notenbild im Original-Layout. */
    photoSystems: List<com.nicedevelopments.vomblatt.model.SystemGeom>? = null,
    playing: Boolean = false,
    pos: Double = 0.0,
    jump: Jump? = null,
    perf: Performance? = null,
    tabs: Pair<Int, Map<Long, String>>? = null,
    quiet: Set<Long> = emptySet(),
    /** Zähler der Nachträge (Fingersätze, Notizen), die beim offenen Stück dazukommen. */
    added: Int = 0,
    verse: Int = 1,
    /** Von der App gefundene Akkorde über den Noten, solange die Begleitung sie spielt. */
    found: List<com.nicedevelopments.vomblatt.model.ChordSymbol>? = null,
    /** Hörprobe: Zeilen mit diesen Takten sind scharf, [onLines] meldet sie. */
    hear: IntRange? = null,
    onLines: (IntRange?) -> Unit = {},
    /** So hoch deckt der Freischalt-Knopf den unteren Rand zu. */
    covered: Int = 0,
) {
    val font = rememberMusicFont()
    val density = LocalDensity.current.density
    val scroll = rememberScrollState()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat()
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val uiFont = remember { androidx.core.content.res.ResourcesCompat.getFont(ctx, com.nicedevelopments.vomblatt.R.font.instrument_sans) }
        // Notizen als Ganzes; der Notensatz bricht nie mitten durch eine Notiz um (auch wenn sie ausgeblendet ist –
        // sonst springen die Zeilen beim Ein-/Ausblenden)
        val marks = remember(notes, s) {
            notes?.let { (b, sc, g) -> runCatching { noteMarks(b, sc, g, s) }.onFailure { android.util.Log.w("VomBlatt", "Notizen", it) }.getOrDefault(emptyList()) } ?: emptyList()
        }
        val keep = remember(marks) { keepTogether(marks) }
        val room = remember(marks) { pictureRoom(marks, photoSystems, s) }
        val markRoom = remember(marks) { markRoom(marks, photoSystems) }
        val dynamicLines = remember { ctx.getSharedPreferences("app", android.content.Context.MODE_PRIVATE).getInt("lineMode", 0) == 1 }
        val layout = remember(s, w, constraints.maxHeight, keep, room, photoSystems, tabs, markRoom, found) { engrave(if (found == null) s else s.copy(chordSymbols = found), w, density, font, uiFont, keep, room, photoSystems, dynamicLines, constraints.maxHeight.toFloat(), tabs, markRoom) }
        val cursor = located?.let { (mi, t) -> playCursor(layout, mi, t + frac, jump) }
        val open = remember(layout, hear) { hear?.let { h -> wholeLines(layout.measures.groupBy { it.system }.toSortedMap().values.map { l -> l.minOf { it.index }..l.maxOf { it.index } }, h) } }
        LaunchedEffect(open) { onLines(open) }
        // was hinter der Hörprobe ausklingt, steht im Unscharfen: Das Bild bleibt, wo es ist
        val sysIndex = cursor?.takeIf { open == null || it.measure in open }?.let { c -> layout.measures.firstOrNull { it.index == c.measure }?.system }
        // Mitscrollen beim Abspielen, gleichmäßig nach der Zeit (ReadingView); bei Sprüngen gleitet der Ausschnitt weich mit
        val vp = constraints.maxHeight - covered
        // unter der letzten scharfen Zeile käme nur noch Unscharfes: So weit scrollt es von selbst höchstens
        val most = remember(layout, open, vp, scroll.maxValue) {
            if (open == null) scroll.maxValue else layout.measures.filter { it.index in open }.map { layout.systems[it.system] }.let { l ->
                maxOf(l.maxOf { it.bottom } + 8 * density - vp, l.minOf { it.top } - vp * .12f, 0f).toInt().coerceAtMost(scroll.maxValue)
            }
        }
        val reading = remember(layout, s, vp, most) { ReadingView(layout, s, vp.toFloat(), most.toFloat()) }
        // Wiederholung ganz im Bild: bis zum Rücksprung wird nicht gescrollt
        val still = remember(reading, perf) { perf?.let { ReadingPlan(reading, layout, it, vp.toFloat(), most.toFloat()) } }
        // passt die ganze Schleife ins Bild, bleibt der Ausschnitt ruhig stehen
        val loopTop = remember(reading, loop) { loop?.let { reading.whole(it) } }
        val viewTop = located?.takeIf { playing && (open == null || it.first in open) }?.let { (mi, t) -> loopTop?.takeIf { mi in loop!! } ?: if (loop == null) still?.top(pos, jump) else reading.top(mi, t + frac, pos, jump) }
        // Hat man selbst gescrollt, hält sich die App zurück, bis der Finger weg und der Schwung ausgelaufen ist
        var held by remember { mutableStateOf(false) }
        LaunchedEffect(scroll) {
            scroll.interactionSource.interactions.collectLatest { i ->
                if (i is DragInteraction.Start) held = true
                else if (i is DragInteraction.Stop || i is DragInteraction.Cancel) {
                    repeat(2) { withFrameNanos { } } // der Schwung beginnt erst nach dem Loslassen
                    snapshotFlow { scroll.isScrollInProgress }.first { !it }
                    held = false
                }
            }
        }
        val follow = remember { FollowView() }
        LaunchedEffect(playing) { if (playing) follow.start(scroll.value, FollowView.START_MS, System.nanoTime()) }
        LaunchedEffect(viewTop, pos, held) {
            if (viewTop == null) return@LaunchedEffect
            val gliding = loopTop == null && jump != null && located.first == jump.from && jump.view(pos) > 0f
            // Beim Vorzählen rührt sich [pos] nicht: trotzdem jetzt schon hingleiten, nicht erst mit dem ersten Ton
            while (true) {
                follow.step(viewTop, scroll.value, vp.toFloat(), gliding, held, System.nanoTime())?.let { scroll.scrollTo(it.coerceIn(0, scroll.maxValue)) }
                if (held || follow.settled) break
                withFrameNanos { }
            }
        }
        // Korrektur: die gewählte Note muss über dem Panel zu sehen sein
        LaunchedEffect(selected, selectedNote, layout, vp) {
            if (playing || selected == null) return@LaunchedEffect
            val h = layout.heads.firstOrNull { it.chordId == selected && (selectedNote < 0 || it.noteIndex == selectedNote) } ?: return@LaunchedEffect
            val top = scroll.value; val margin = vp * 0.12f
            if (h.y < top + margin || h.y > top + vp - margin)
                scroll.animateScrollTo((h.y - vp * 0.4f).toInt().coerceIn(0, scroll.maxValue))
        }
        // angehalten: nur nachziehen, wenn der Balken aus dem Bild geraten ist (z. B. nach Spulen)
        LaunchedEffect(sysIndex, playing) {
            if (playing || sysIndex == null) return@LaunchedEffect
            val sb = layout.systems[sysIndex]
            if (sb.top < scroll.value || sb.bottom > scroll.value + vp * 0.85f)
                scroll.animateScrollTo((sb.top - vp * 0.12f).toInt().coerceAtMost(most).coerceAtLeast(0))
        }
        // Nachtrag (Fingersätze, Notizen brauchen Platz über und unter den Zeilen): Das Notenbild gleitet an seine neue Stelle,
        // statt zu springen; weiter unten im Stück bleibt die gelesene Zeile einfach stehen
        val shift = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
        val appear = remember { androidx.compose.animation.core.Animatable(0f) }
        LaunchedEffect(Unit) { withFrameNanos { }; appear.animateTo(1f, tween(180)) }
        val shown = remember { arrayOfNulls<com.nicedevelopments.vomblatt.engrave.Layout>(1) }
        val addedAt = remember(added) { if (added > 0) System.nanoTime() else 0L }
        remember(layout) {
            val old = shown[0]; shown[0] = layout
            if (old != null && added > 0 && System.nanoTime() - addedAt < 2_000_000_000L) shift.floatValue -= movedBy(old, layout, scroll.value.toFloat())
        }
        LaunchedEffect(layout) {
            if (shift.floatValue == 0f) return@LaunchedEffect
            if (!playing && scroll.value > 0) {
                val from = scroll.value
                scroll.scrollTo((from - shift.floatValue).toInt().coerceIn(0, scroll.maxValue)); shift.floatValue += scroll.value - from
            }
            if (!android.animation.ValueAnimator.areAnimatorsEnabled()) shift.floatValue = 0f
            else androidx.compose.animation.core.animate(shift.floatValue, 0f, animationSpec = tween(380)) { v, _ -> shift.floatValue = v }
        }
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            val pieces = remember(layout, marks, showNotes) {
                notes?.let { (_, _, g) -> runCatching { notesPieces(if (showNotes) marks else marks.filter { it.print }, g, s, layout).clearOfTabs(layout) }.onFailure { android.util.Log.w("VomBlatt", "Notizen", it) }.getOrDefault(emptyList()) } ?: emptyList()
            }
            val sharp = remember(layout, open) { open?.let { sharpParts(layout, it) } }
            ScoreCanvas(layout, font, active, selected, cursor, loop, suspicious, onHold, onTapMeasure, Modifier.graphicsLayer { translationY = shift.floatValue; alpha = appear.value }.defocused(sharp, listOf(s, tabs, found, w, layout.height)), notes = pieces, onHoldMove = onHoldMove, onHoldEnd = onHoldEnd, selectedNote = selectedNote, quiet = quiet, verse = verse)
            Spacer(Modifier.height(24.dp + with(LocalDensity.current) { covered.toDp() })) // die letzte Zeile muss über den Freischalt-Knopf rücken können
        }
    }
}

/** Wo die Takte [open] im Notenbild stehen: je Zeile ein Streifen bis zur Mitte des Zwischenraums, am Zeilenanfang samt Schlüssel, oben samt Titel. */
internal fun sharpParts(layout: com.nicedevelopments.vomblatt.engrave.Layout, open: IntRange): List<androidx.compose.ui.geometry.Rect> =
    layout.measures.filter { it.index in open }.groupBy { it.system }.map { (i, l) ->
        val all = layout.measures.filter { it.system == i }; val sys = layout.systems[i]
        androidx.compose.ui.geometry.Rect(
            if (all.none { it.index < l.first().index }) 0f else l.minOf { it.rect.left },
            layout.systems.getOrNull(i - 1)?.let { (it.bottom + sys.top) / 2 } ?: 0f,
            if (all.none { it.index > l.last().index }) layout.width else l.maxOf { it.rect.right },
            layout.systems.getOrNull(i + 1)?.let { (it.top + sys.bottom) / 2 } ?: layout.height,
        )
    }

@Composable
private fun PhotoArea(
    info: PieceInfo, s: Score, plan: com.nicedevelopments.vomblatt.harp.HarpPlan, current: Int, active: Set<Long>, located: Pair<Int, Int>?, clean: Boolean = false,
    playing: Boolean = false, pos: Double = 0.0, jump: Jump? = null, frac: Float = 0f,
) {
    val ink = LocalInk.current
    val bmp by produceState<ImageBitmap?>(null, info.id, clean) {
        value = withContext(Dispatchers.IO) { runCatching { Library.decodePhoto(if (clean) info.clean else info.photo, 2400).asImageBitmap() }.getOrNull() }
    }
    val path = remember(info.id, s) {
        PhotoPath(s, runCatching { com.nicedevelopments.vomblatt.recognize.Overlay.parse(info.layout.readText()).systems() }.getOrDefault(emptyList()), info.sourceW)
    }
    // Tab-Reihen: Lage einmal am Bild bestimmen, die Texte wechseln mit der Position
    val rows by produceState<com.nicedevelopments.vomblatt.harp.PhotoTabs?>(null, info.id, plan.melody, bmp) {
        val b = bmp ?: return@produceState
        value = withContext(Dispatchers.Default) {
            runCatching {
                val systems = runCatching { com.nicedevelopments.vomblatt.recognize.Overlay.parse(info.layout.readText()).systems() }.getOrDefault(emptyList())
                com.nicedevelopments.vomblatt.harp.PhotoTabs.of(plan.melody, systems, info.sourceW, inkOf(b.asAndroidBitmap(), if (info.sourceW > 0) b.width.toFloat() / info.sourceW else 1f))
            }.onFailure { android.util.Log.w("VomBlatt", "Tab-Reihen", it) }.getOrNull()
        }
    }
    val tabCtx = androidx.compose.ui.platform.LocalContext.current
    val tabPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            val ui = androidx.core.content.res.ResourcesCompat.getFont(tabCtx, R.font.instrument_sans)
            typeface = android.graphics.Typeface.create(ui, android.graphics.Typeface.BOLD); textAlign = android.graphics.Paint.Align.CENTER
        }
    }
    val points = remember(s) {
        s.measures.flatMap { m -> m.chords.flatMap { c -> c.notes.mapNotNull { n -> if (n.imgX != null && n.imgY != null) Triple(c.id, n.imgX, n.imgY) else null } } }
    }
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 12.dp).clip(RoundedCornerShape(16.dp))) {
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        val b = bmp ?: run {
            androidx.compose.material3.CircularProgressIndicator(Modifier.align(Alignment.Center).size(34.dp), color = ink.ink2, strokeWidth = 2.5.dp)
            return@BoxWithConstraints
        }
        // Ganze Seite, wenn sie dabei lesbar bleibt; mehrere Seiten untereinander und Querformat: auf die Breite
        val fit = minOf(w / b.width, h / b.height)
        val base = if (fit < 0.7f * w / b.width) w / b.width else fit
        var zoom by remember(base) { mutableFloatStateOf(1f) }
        var offset by remember(base) { mutableStateOf(Offset.Zero) }
        // nie aus dem Bild schieben; was kleiner als die Fläche ist, steht mittig
        fun hold(o: Offset, z: Float): Offset {
            val cw = b.width * base * z; val ch = b.height * base * z
            return Offset(
                if (cw <= w) (w - cw) / 2 else o.x.coerceIn(w - cw, 0f),
                if (ch <= h) (h - ch) / 2 else o.y.coerceIn(h - ch, 0f),
            )
        }
        val k = if (info.sourceW > 0) b.width.toFloat() / info.sourceW else 1f
        val here = located?.let { (mi, t) -> path.at(mi, t + frac, onward = jump?.from != mi) }
        val there = if (jump != null && located?.first == jump.from) path.at(jump.to, 0f) else null
        // Beim Abspielen mitgehen: verlässt die laufende Zeile das Bild, rückt sie sanft nach oben
        val aim = if (there != null && jump!!.view(pos) > 0f) there else here
        // … aber nie gegen den Finger: erst nach dem Loslassen, und eine Berührung hält die Bewegung an
        val zoomScope = androidx.compose.runtime.rememberCoroutineScope()
        var touching by remember { mutableStateOf(false) }
        LaunchedEffect(playing, aim?.top, zoom, base) {
            val c = aim ?: return@LaunchedEffect
            if (!playing) return@LaunchedEffect
            snapshotFlow { touching }.first { !it }
            val z = base * zoom * k
            val o = hold(offset, zoom)
            val top = o.y + c.top * z; val bottom = o.y + c.bottom * z
            if (top >= h * 0.04f && bottom <= h * 0.8f) return@LaunchedEffect
            val goal = hold(Offset(o.x, h * 0.12f - c.top * z), zoom).y
            val glide = launch {
                androidx.compose.animation.core.animate(o.y, goal, animationSpec = tween(if (there != null) Jump.VIEW_MS.toInt() else 420, easing = { Jump.ease(it.toDouble()) })) { v, _ -> offset = Offset(offset.x, v) }
            }
            val stop = launch { snapshotFlow { touching }.first { it }; glide.cancel() }
            glide.join(); stop.cancel()
        }
        val label = stringResource(R.string.original_photo)
        Canvas(
            Modifier.fillMaxSize().semantics { contentDescription = label }.pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    touching = true
                    try { do { val e = awaitPointerEvent() } while (e.changes.any { it.pressed }) } finally { touching = false }
                }
            }.pointerInput(base, b) {
                // Doppeltipp: Zeile groß heranholen, noch einmal: ganze Seite
                detectTapGestures(onDoubleTap = { tap ->
                    val from = zoom; val to = if (zoom > 1.2f) 1f else maxOf(1.9f * (w / b.width) / base, 1.9f)
                    zoomScope.launch {
                        androidx.compose.animation.core.animate(from, to, animationSpec = tween(240)) { v, _ ->
                            val o = hold(offset, zoom)
                            offset = hold(tap - (tap - o) * (v / zoom), v); zoom = v
                        }
                    }
                })
            }.pointerInput(base, b) {
                detectTransformGestures { centroid, pan, z, _ ->
                    val nz = (zoom * z).coerceIn(1f, 5f)
                    val o = hold(offset, zoom)
                    offset = hold(centroid + pan - (centroid - o) * (nz / zoom), nz); zoom = nz
                }
            },
        ) {
            val o = hold(offset, zoom); val scale = base * zoom
            drawImage(
                b, dstOffset = androidx.compose.ui.unit.IntOffset(o.x.toInt(), o.y.toInt()),
                dstSize = androidx.compose.ui.unit.IntSize((b.width * scale).toInt(), (b.height * scale).toInt()),
                filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium,
            )
            fun at(x: Float, y: Float) = Offset(o.x + x * k * scale, o.y + y * k * scale)
            here?.let { c ->
                drawLine(ink.accent.copy(alpha = 0.18f), at(c.x, c.top), at(c.x, c.bottom), 10.dp.toPx())
                drawLine(ink.accent, at(c.x, c.top), at(c.x, c.bottom), 2.5.dp.toPx())
            }
            // klingende Töne: so groß wie der Notenkopf, damit sie die Tab-Reihe darunter nicht verdecken
            val dot = (rows?.rows?.firstOrNull()?.let { it.ls * 0.7f * k * scale } ?: 6.dp.toPx()).coerceIn(3.dp.toPx(), 9.dp.toPx())
            for ((id, x, y) in points) if (id in active) {
                drawCircle(ink.accent.copy(alpha = 0.28f), dot * 2.2f, at(x, y))
                drawCircle(ink.accent, dot, at(x, y))
            }
            val onAccent = ink.onAccent.toArgb()
            // Tabs in einer Reihe unter den Noten, auf weißem Schild
            val placer = com.nicedevelopments.vomblatt.harp.RowPlacer
            val lines = rows?.rows.orEmpty()
            val unit = k * scale // Fotopixel → Bildschirm
            // eine Schriftgröße für die ganze Seite
            val size = maxOf((lines.map { it.ls }.sorted().getOrNull(lines.size / 2) ?: 0f) * com.nicedevelopments.vomblatt.harp.PhotoTabs.TEXT * unit, 8.5.dp.toPx())
            tabPaint.textSize = size
            val wants = lines.map { row -> FloatArray(row.x.size) { row.x[it] * unit } }
            val widths = lines.map { row -> FloatArray(row.notes.size) { tabPaint.measureText(plan.text(row.notes[it])) + size * 0.35f } }
            val fit = lines.indices.minOfOrNull { placer.fit(wants[it], widths[it], 1.dp.toPx()) } ?: 1f
            lines.forEachIndexed { r, row ->
                val texts = row.notes.map { plan.text(it) }
                val spot = placer.place(wants[r], widths[r], 1.dp.toPx(), 0f, b.width * scale, fit)
                tabPaint.textSize = size * spot.scale
                // Schilder knapp um die Ziffern; ist die Schrift größer als der eingeplante Platz, wächst sie nach unten
                val half = size * spot.scale * 0.5f
                val lower = (half - com.nicedevelopments.vomblatt.harp.PhotoTabs.HALF * row.ls * unit).coerceAtLeast(0f)
                texts.forEachIndexed { i, t ->
                    val x = o.x + spot.x[i]; val y = o.y + row.yAt(row.x[i]) * unit + lower
                    val w2 = tabPaint.measureText(t) / 2 + size * 0.17f
                    val on = row.notes[i] == current
                    drawRoundRect(
                        if (on) ink.accent else androidx.compose.ui.graphics.Color.White.copy(alpha = 0.92f), Offset(x - w2, y - half),
                        androidx.compose.ui.geometry.Size(2 * w2, 2 * half), androidx.compose.ui.geometry.CornerRadius(size * 0.25f),
                    )
                    tabPaint.color = if (on) onAccent else 0xFF16181D.toInt()
                    drawContext.canvas.nativeCanvas.drawText(t, x, y + size * spot.scale * 0.33f, tabPaint)
                    joinLine(drawContext.canvas.nativeCanvas, t, x - tabPaint.measureText(t) / 2, y + size * spot.scale * 0.3f, tabPaint)
                }
            }
        }
    }
}

/** Anteil Druckfarbe in einem Feld des Fotos (Fotokoordinaten); „dunkel“ gilt gegenüber dem Papier ringsum. */
private fun inkOf(bitmap: android.graphics.Bitmap, k: Float): (Float, Float, Float, Float) -> Float {
    val w = bitmap.width; val h = bitmap.height
    val px = IntArray(w * h).also { bitmap.getPixels(it, 0, w, 0, 0, w, h) }
    fun light(x: Int, y: Int): Int { val p = px[y * w + x]; return ((p shr 16 and 255) * 3 + (p shr 8 and 255) * 6 + (p and 255)) / 10 }
    return field@{ cx, cy, hw, hh ->
        val x0 = ((cx - hw) * k).toInt(); val x1 = ((cx + hw) * k).toInt(); val y0 = ((cy - hh) * k).toInt(); val y1 = ((cy + hh) * k).toInt()
        if (x0 < 0 || y0 < 0 || x1 >= w || y1 >= h) return@field 1f
        var paper = 0
        for (y in y0..y1 step 3) for (x in x0..x1 step 3) paper = maxOf(paper, light(x, y))
        var dark = 0; var all = 0
        for (y in y0..y1 step 2) for (x in x0..x1 step 2) { all++; if (light(x, y) < paper * 0.62f) dark++ }
        dark.toFloat() / all.coerceAtLeast(1)
    }
}

@Composable
private fun staffLabel(staff: Int, score: Score): String = score.ensemble?.takeIf { e -> e.voices.any { it.staff == staff } }?.let { voiceName(it, staff) } ?: stringResource(when (staff) {
    0 -> R.string.right_hand_lower
    1 -> R.string.left_hand_lower
    score.below?.staff -> if (score.below.pedal) R.string.organ_pedal else R.string.bass_voice
    else -> if (score.lyrics.isNotEmpty()) R.string.voice else R.string.melody
})

@Composable
private fun EditPanel(
    score: Score, chord: Chord, noteIndex: Int,
    onClose: () -> Unit, onStep: (Int) -> Unit, onAlter: (Int) -> Unit, onDuration: (NoteType, Int) -> Unit,
    onDelete: () -> Unit, onAdd: () -> Unit, onAccent: () -> Unit, onTie: () -> Unit,
    canUndo: Boolean = false, onUndo: () -> Unit = {},
    canRedo: Boolean = false, onRedo: () -> Unit = {},
    /** Was im Takt nicht aufgeht: (System, Ticks), positiv = fehlt. */
    balance: List<Pair<Int, Int>> = emptyList(),
    onOctave: (Int) -> Unit = {}, onMove: (Int) -> Unit = {}, onOtherHand: () -> Unit = {},
) {
    val ink = LocalInk.current
    val note = chord.notes.getOrNull(noteIndex)
    // Panel wächst, schrumpft aber nicht: sonst springen Rückgängig & Co. auf dem Bildschirm, sobald Bilanzzeile oder
    // Umbruch wechseln, und der zweite Tipp trifft einen anderen Knopf (Fable-Prüfung 3)
    var tallest by remember { mutableStateOf(0) }
    val density = LocalDensity.current
    Column(
        Modifier
            .heightIn(min = with(density) { tallest.toDp() })
            .onSizeChanged { if (it.height > tallest) tallest = it.height },
    ) {
        // Knöpfe oben fest – bricht der Text um, wandert Rückgängig nicht mit
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (note == null) stringResource(R.string.rest) else pitchLabel(note.pitch),
                    style = Type.title, color = ink.ink,
                )
                Text(
                    noteTypeLabel(chord.type, chord.dots > 0) +
                        (if (chord.notes.size > 1) " · " + pluralStringResource(R.plurals.chord_notes, chord.notes.size, chord.notes.size) else "") +
                        (if (score.staves.size > 1) " · " + staffLabel(chord.staff, score) else ""),
                    style = Type.label, color = ink.ink2,
                )
            }
            IconAction(
                Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.undo), { if (canUndo) onUndo() },
                Modifier.alpha(if (canUndo) 1f else 0.35f),
            )
            IconAction(
                Icons.AutoMirrored.Outlined.Redo, stringResource(R.string.redo), { if (canRedo) onRedo() },
                Modifier.alpha(if (canRedo) 1f else 0.35f),
            )
            IconAction(Icons.Outlined.Close, stringResource(R.string.done), onClose, filled = true)
        }
        Spacer(Modifier.height(10.dp))
        // Tonhöhe: Stammtonschritt, Oktave, Vorzeichen (auch durch Ziehen mit gedrücktem Finger im Notenbild)
        if (note != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                IconAction(Icons.Outlined.KeyboardArrowUp, stringResource(R.string.step_up), { onStep(1) }, size = 42.dp, filled = true)
                IconAction(Icons.Outlined.KeyboardArrowDown, stringResource(R.string.step_down), { onStep(-1) }, size = 42.dp, filled = true)
                IconAction(Icons.Outlined.KeyboardDoubleArrowUp, stringResource(R.string.octave_up), { onOctave(1) }, size = 42.dp, filled = true)
                IconAction(Icons.Outlined.KeyboardDoubleArrowDown, stringResource(R.string.octave_down), { onOctave(-1) }, size = 42.dp, filled = true)
                Spacer(Modifier.weight(1f))
                SymbolPill("", stringResource(R.string.acc_flat), note.pitch.alter == -1, { onAlter(-1) }, Modifier.width(42.dp))
                SymbolPill("", stringResource(R.string.acc_natural), note.pitch.alter == 0, { onAlter(0) }, Modifier.width(42.dp))
                SymbolPill("", stringResource(R.string.acc_sharp), note.pitch.alter == 1, { onAlter(1) }, Modifier.width(42.dp))
            }
            Spacer(Modifier.height(8.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(NoteType.WHOLE to "", NoteType.HALF to "", NoteType.QUARTER to "", NoteType.EIGHTH to "", NoteType.SIXTEENTH to "").forEach { (t, sym) ->
                SymbolPill(sym, noteTypeLabel(t, false), chord.type == t, { onDuration(t, chord.dots) }, Modifier.weight(1f))
            }
            SymbolPill("", stringResource(R.string.dotted), chord.dots > 0, { onDuration(chord.type, if (chord.dots > 0) 0 else 1) }, Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        // Zeit und Hand: mit der Nachbarnote tauschen, ins andere System
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            IconAction(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, stringResource(R.string.move_earlier), { onMove(-1) }, size = 44.dp, filled = true)
            IconAction(Icons.AutoMirrored.Outlined.KeyboardArrowRight, stringResource(R.string.move_later), { onMove(1) }, size = 44.dp, filled = true)
            if (note != null && chord.staff < 2 && 1 in score.staves) SecondaryButton(stringResource(R.string.other_hand), Icons.Outlined.SwapVert, onOtherHand, Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        // Gegenstücke nebeneinander: Ton dazu / Ton weg
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            SecondaryButton(if (note == null) stringResource(R.string.insert_note) else stringResource(R.string.add_note), Icons.Outlined.Add, onAdd, Modifier.weight(1f))
            if (note != null) SecondaryButton(
                if (chord.notes.size > 1) stringResource(R.string.remove_note) else stringResource(R.string.make_rest), Icons.Outlined.Remove, onDelete, Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))
        // Zeichen an dieser Stelle – bricht um, damit nichts abgeschnitten ist
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (note != null) {
                Pill(stringResource(R.string.accent), chord.accent, onAccent)
                Pill(stringResource(R.string.tie), note.tieStart, onTie)
            }
        }
        // Warum der rote Punkt? Was im Takt fehlt bzw. zu viel ist, je Hand
        for ((staff, ticks) in balance) {
            val hand = staffLabel(staff, score)
            val amount = ScoreEdit.pieces(kotlin.math.abs(ticks)).map { (t, d) -> noteTypeLabel(t, d > 0) }.joinToString(" + ")
            Spacer(Modifier.height(6.dp))
            Text(
                if (ticks > 0) stringResource(R.string.measure_missing, hand, amount) else stringResource(R.string.measure_extra, hand, amount),
                style = Type.label, color = ink.warn,
            )
        }
        // Der Hinweis steht nur die ersten Male da
        val hints = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("app", android.content.Context.MODE_PRIVATE)
        val hint = remember { (hints.getInt("editHint", 0) < 4).also { if (it) hints.edit().putInt("editHint", hints.getInt("editHint", 0) + 1).apply() } }
        if (hint) {
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.edit_hint), style = Type.small, color = ink.ink3)
        }
    }
}
