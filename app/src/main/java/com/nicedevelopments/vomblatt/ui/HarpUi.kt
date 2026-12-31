package com.nicedevelopments.vomblatt.ui

import android.content.Context
import android.content.SharedPreferences
import com.nicedevelopments.vomblatt.data.Song
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nicedevelopments.vomblatt.R
import com.nicedevelopments.vomblatt.harp.HarpPlan
import com.nicedevelopments.vomblatt.harp.HarpPrefs
import com.nicedevelopments.vomblatt.harp.Kind
import com.nicedevelopments.vomblatt.harp.Melody
import com.nicedevelopments.vomblatt.harp.Mode
import com.nicedevelopments.vomblatt.harp.Grip
import com.nicedevelopments.vomblatt.harp.Harp
import com.nicedevelopments.vomblatt.harp.Signs
import com.nicedevelopments.vomblatt.model.KeyMode
import com.nicedevelopments.vomblatt.model.Performance
import com.nicedevelopments.vomblatt.model.Score
import com.nicedevelopments.vomblatt.ui.theme.LocalInk
import com.nicedevelopments.vomblatt.ui.theme.Type
import com.nicedevelopments.vomblatt.ui.theme.capped

/** Vorlieben für alle Stücke; je Stück Position, Oktave und Harp. */
class HarpStore(context: Context) {
    private val p: SharedPreferences = context.getSharedPreferences("harp", Context.MODE_PRIVATE)
    fun load() = HarpPrefs(p.getBoolean("expressive", true), p.getBoolean("improvise", false), p.getInt("level", 3), p.getBoolean("everywhere", false), null,
        if (p.getBoolean("plus", false)) Signs.PLUS else Signs.MINUS)
    fun save(h: HarpPrefs) = p.edit().putBoolean("expressive", h.expressive).putBoolean("improvise", h.improvise).putInt("level", h.level).putBoolean("everywhere", h.everywhere)
        .putBoolean("plus", h.signs == Signs.PLUS).apply()
    /** Diagramm unter den Noten zu sehen? */
    var diagram: Boolean
        get() = p.getBoolean("diagram", true)
        set(v) = p.edit().putBoolean("diagram", v).apply()
    /** Lochnummern über dem Blasen statt zwischen Blasen und Ziehen. */
    var holesOnTop: Boolean
        get() = p.getBoolean("holesOnTop", false)
        set(v) = p.edit().putBoolean("holesOnTop", v).apply()
    fun position(id: String): Int? = p.getInt("pos_$id", 0).takeIf { it > 0 }
    fun setPosition(id: String, v: Int?) = p.edit().putInt("pos_$id", v ?: 0).apply()
    fun octave(id: String): Int = p.getInt("oct_$id", 0)
    /** Vor 0.0.33 zählte die Lage von der leichtesten Oktave aus; [lowered]: so viel tiefer liegt sie inzwischen von sich aus. Was man eingestellt hat, bleibt, wo es war. */
    fun octave(id: String, lowered: Int): Int = octave(id).let { o -> if (o == 0 || p.contains("low_$id")) o else (o + lowered).also { setOctave(id, it) } }
    fun setOctave(id: String, v: Int) = p.edit().putInt("oct_$id", v).putInt("low_$id", 1).apply()
    /** Harp dieses Stücks, null = Originaltonart. Lieder aus dem Liederbuch bleiben von sich aus auf der C-Harmonika. Bis 0.0.4 galt eine Wahl („own“) für alle Stücke. */
    fun own(id: String): Int? = p.getInt("own_$id", if (id.startsWith(Song.PREFIX)) Song.HARMONICA else p.getInt("own", -1)).takeIf { it >= 0 }
    fun setOwn(id: String, v: Int?) = p.edit().putInt("own_$id", v ?: -1).apply()

    /** Weicht ein Lied aus dem Liederbuch von [position], [octave] und der C-Harmonika ab, die es mitbringt? */
    fun changed(id: String, position: Int?, octave: Int) = position(id) != position || octave(id) != octave || own(id) != Song.HARMONICA

    /** Position, Lage und Harp eines Stücks als Text für die Sicherung („pos_=3 oct_=-1“); null = nichts eingestellt. */
    fun dump(id: String): String? = PER_PIECE.filter { p.contains(it + id) }.joinToString(" ") { "$it=${p.getInt(it + id, 0)}" }.ifEmpty { null }
    fun load(id: String, text: String) = p.edit().apply {
        remove("low_$id") // steht in neueren Sicherungen mit drin
        for (w in text.trim().split(" ")) { val (k, v) = w.split("=").takeIf { it.size == 2 } ?: continue; if (k in PER_PIECE) v.toIntOrNull()?.let { putInt(k + id, it) } }
    }.apply()
    fun forget(id: String) = p.edit().apply { PER_PIECE.forEach { remove(it + id) } }.apply()
    private companion object { val PER_PIECE = listOf("pos_", "oct_", "own_", "low_") }
}

/** So steht es auf den Instrumenten – auch in Deutschland Bb statt B. */
private val HARPS = arrayOf("C", "Db", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B")

@Composable
fun harpName(key: Int): String =
    if (key == 11 && stringResource(R.string.lang) in MusicNames.GERMANIC) "B (H)" else HARPS[key]

/** Tonart mit [tonic] als Grundton („a-Moll“, „D dorisch“). */
@Composable
fun modeLabel(mode: Mode, fifths: Int): String {
    val lang = stringResource(R.string.lang)
    return when (mode) {
        Mode.MAJOR -> keyLabel(fifths, false)
        Mode.MINOR -> keyLabel(fifths, true)
        Mode.DORIAN -> stringResource(R.string.mode_dorian, MusicNames.note(KeyMode.majorTonic(fifths + 2), lang))
        Mode.MIXOLYDIAN -> stringResource(R.string.mode_mixolydian, MusicNames.note(KeyMode.majorTonic(fifths + 1), lang))
    }
}

/** Tonart aus der Bibliothek („a-Moll“, „DORIAN:0“) in der Sprache der App. */
@Composable
fun storedKeyLabel(key: String): String {
    MusicNames.keyOfStored(key)?.let { (f, minor) -> return keyLabel(f, minor) }
    val (mode, fifths) = key.split(":").takeIf { it.size == 2 } ?: return key
    return modeLabel(Mode.entries.firstOrNull { it.name == mode } ?: return key, fifths.toIntOrNull() ?: return key)
}

/** „C-Harp = G-Dur“: Tonart des Lieds, wenn man es in dieser Position auf dieser Harp spielt. */
@Composable
private fun harpEquals(plan: HarpPlan, key: Int): String {
    val lang = stringResource(R.string.lang)
    // wo man Do, Re, Mi sagt, beides: „C (Dó) = Sol maior“ – auf dem Instrument steht der Buchstabe
    val name = harpName(key) + if (lang in MusicNames.SOLFEGE) " (" + MusicNames.note(HARP_NOTES[key], lang) + ")" else ""
    // „B (H)“: die Klammer gehört hinter das Wort
    return stringResource(R.string.harp_equals, name.substringBefore(" ("), if (" (" in name) " (" + name.substringAfter(" (") else "", modeLabel(plan.melody.mode, plan.fifthsOn(key)))
}

/** [HARPS] als (Stammton, Vorzeichen). */
private val HARP_NOTES = arrayOf(0 to 0, 1 to -1, 1 to 0, 2 to -1, 2 to 0, 3 to 0, 3 to 1, 4 to 0, 5 to -1, 5 to 0, 6 to -1, 6 to 0)

/** Knopf mit Harp und Position, öffnet die Einstellungen dazu. */
@Composable
fun HarpChip(plan: HarpPlan, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val ink = LocalInk.current
    // schmales Handy oder große Schrift: Kurzform statt „D-Har…“
    val tight = androidx.compose.ui.platform.LocalConfiguration.current.let { it.screenWidthDp / it.fontScale } < 320
    Row(
        modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp)).background(ink.accentSoft).clickable(role = Role.Button, onClick = onClick).padding(start = 14.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(if (tight) R.string.harp_chip_short else R.string.harp_chip, harpName(plan.harpKey), plan.rating.position), style = if (tight) Type.label.capped() else Type.label, color = ink.accentText,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
        )
        Icon(Icons.Outlined.ExpandMore, null, tint = ink.accentText, modifier = Modifier.size(20.dp))
    }
}

@Composable
internal fun gripLabel(plan: HarpPlan, i: Int): String {
    val g = plan.grips[i]
    val w = g.way ?: return stringResource(R.string.grip_none)
    val holes = pluralStringResource(R.plurals.grip_holes, g.holes.size, g.holes.joinToString(" + "))
    val air = when (w.kind) {
        Kind.OVERBLOW -> stringResource(R.string.overblow); Kind.OVERDRAW -> stringResource(R.string.overdraw)
        else -> stringResource(if (w.draws) R.string.grip_draw else R.string.grip_blow)
    }
    val bend = when (w.depth) { 0 -> ""; 1 -> ", " + stringResource(R.string.grip_bend_1); 2 -> ", " + stringResource(R.string.grip_bend_2); else -> ", " + stringResource(R.string.grip_bend_3) }
    val block = if (g.blocked > 0) ", " + pluralStringResource(R.plurals.grip_covered, g.blocked, g.blocked) else ""
    return "$holes $air$bend$block"
}

/** So viele Positionen stehen da, bevor man aufklappt. */
private const val SHOWN_POSITIONS = 3

/** Was nur dieses Lied betrifft: Position, Lage, Harp, Mehrklänge. Änderungen sind sofort dahinter zu sehen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HarpSheet(plan: HarpPlan, onLevel: (Int) -> Unit, onPosition: (Int?) -> Unit, onOctave: (Int) -> Unit, onOwn: (Int?) -> Unit, onClose: () -> Unit) {
    val ink = LocalInk.current
    val prefs = plan.prefs
    var all by remember { mutableStateOf(false) }
    // Nach oben wischen klappt auf wie der Knopf „Weitere Positionen“ – nur zugesehen, nicht weggenommen: Rollen und Schließen gehen weiter
    val up = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val id = awaitFirstDown(false, PointerEventPass.Initial); var y = 0f
            while (true) {
                val c = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == id.id } ?: break
                y += c.position.y - c.previousPosition.y
                if (y < -24.dp.toPx()) all = true
                if (!c.pressed) break
            }
        }
    }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = ink.surface,
        dragHandle = { Box(up.fillMaxWidth(), contentAlignment = Alignment.Center) { androidx.compose.material3.BottomSheetDefaults.DragHandle() } }) {
        Column(up.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 6.dp)) {
                Spacer(Modifier.weight(1f))
                for (t in listOf(R.string.harp_easy, R.string.harp_expression)) Text(stringResource(t), style = Type.small.capped(), color = ink.ink2, maxLines = 1, modifier = Modifier.padding(start = METER_GAP).width(METER))
            }
            plan.ratings.forEachIndexed { i, r ->
                val on = r.position == plan.rating.position
                if (all || i < SHOWN_POSITIONS || on) PositionRow(r, i == 0 && plan.octave == 0, on) { if (!on) onPosition(if (i == 0) null else r.position) }
            }
            if (!all) Text(
                stringResource(R.string.harp_more), style = Type.label, color = ink.accentText,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { all = true }.padding(horizontal = 12.dp, vertical = 14.dp),
            )
            Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).height(1.dp).background(ink.line))

            Column(Modifier.padding(horizontal = 12.dp)) {
                StepperRow(
                    stringResource(R.string.harp_register), plan.holes?.let { stringResource(R.string.harp_holes, it.first, it.last) } ?: "–",
                    plan.canLower, plan.canRaise, onOctave,
                )
                val original = Math.floorMod(plan.melody.tonic - com.nicedevelopments.vomblatt.harp.Harp.root(plan.rating.position), 12)
                // von G (tief) bis Fis (hoch), wie Harps sortiert sind
                val keys = listOf(null) + (7..18).map { it % 12 }
                PickRow(
                    stringResource(R.string.harp), harpEquals(plan, plan.harpKey),
                    keys.map { if (it == null) stringResource(R.string.harp_original, harpEquals(plan, original)) else harpEquals(plan, it) }, keys.indexOf(prefs.own),
                    // andere Harp, andere Tonart: sagen, dass das Lied nicht mehr in seiner eigenen klingt
                    sub = stringResource(R.string.harp_position, plan.rating.position) + if (plan.harpKey == original) "" else " · " + stringResource(R.string.harp_instead, modeLabel(plan.melody.mode, plan.melody.fifths)),
                ) { onOwn(keys[it]) }
                if (plan.melody.hasChords) {
                    LevelRow(prefs.level, onLevel)
                }
            }
        }
    }
}

/** Mehrklänge: nur Einzeltöne … Zungenblock mit drei Löchern. */
@Composable
private fun LevelRow(level: Int, onLevel: (Int) -> Unit) {
    val levels = listOf(R.string.harp_level_0, R.string.harp_level_1, R.string.harp_level_2, R.string.harp_level_3, R.string.harp_level_4).map { stringResource(it) }
    PickRow(stringResource(R.string.harp_chords), levels[level.coerceIn(0, 4)], levels, level, wrap = true, onPick = onLevel)
}

private val METER = 76.dp
private val METER_GAP = 14.dp

/** Eine Position: links der Name, rechts zwei Balken – je länger, desto einfacher bzw. ausdrucksstärker (wie im Harmonica Cheatsheet). */
@Composable
private fun PositionRow(r: com.nicedevelopments.vomblatt.harp.Rating, best: Boolean, on: Boolean, onClick: () -> Unit) {
    val ink = LocalInk.current
    val ease = stringResource(R.string.harp_easy); val expr = stringResource(R.string.harp_expression)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (on) ink.accentSoft else ink.surface)
            .selectable(on, role = Role.RadioButton, onClick = onClick).heightIn(min = 52.dp).padding(horizontal = 12.dp, vertical = 6.dp)
            .semantics { stateDescription = "$ease ${Math.round(r.ease)}/10, $expr ${Math.round(r.expr)}/10" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.harp_position, r.position), style = Type.item, color = ink.ink, maxLines = 1)
            if (r.missing > 0) Text(pluralStringResource(R.plurals.harp_missing, r.missing, r.missing), style = Type.small, color = ink.warn, maxLines = 1)
            else if (best) Text(stringResource(R.string.harp_best), style = Type.small, color = ink.accentText, maxLines = 1)
        }
        Meter(r.ease); Meter(r.expr)
    }
}

@Composable
private fun Meter(value: Double) {
    val ink = LocalInk.current
    val part by androidx.compose.animation.core.animateFloatAsState((value / 10).toFloat().coerceIn(.03f, 1f), label = "Balken")
    Box(Modifier.padding(start = METER_GAP).width(METER).height(8.dp).clip(RoundedCornerShape(4.dp)).background(ink.line)) {
        Box(Modifier.fillMaxWidth(part).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(ink.accent))
    }
}

/** Zeile mit − Wert +. */
@Composable
internal fun StepperRow(label: String, value: String, canLower: Boolean, canRaise: Boolean, onStep: (Int) -> Unit) {
    val ink = LocalInk.current
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = Type.body, color = ink.ink, modifier = Modifier.weight(1f), maxLines = 1)
        IconAction(Icons.Outlined.Remove, stringResource(R.string.lower), { if (canLower) onStep(-1) }, Modifier.alpha(if (canLower) 1f else .35f), size = 44.dp, filled = true)
        Text(value, style = Type.item, color = ink.ink, textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.widthIn(min = 64.dp).padding(horizontal = 10.dp))
        IconAction(Icons.Outlined.Add, stringResource(R.string.higher), { if (canRaise) onStep(1) }, Modifier.alpha(if (canRaise) 1f else .35f), size = 44.dp, filled = true)
    }
}

/** Zeile mit dem gewählten Wert; Tippen klappt die Auswahl auf. */
@Composable
internal fun PickRow(label: String, value: String, options: List<String>, selected: Int, sub: String = "", wrap: Boolean = false, onPick: (Int) -> Unit) {
    val ink = LocalInk.current
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.DropdownList) { open = true }.heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = Type.body, color = ink.ink, maxLines = 1)
        Column(Modifier.weight(1f).padding(start = 16.dp), horizontalAlignment = Alignment.End) {
            Text(value, style = Type.item, color = ink.ink, textAlign = TextAlign.End, maxLines = if (sub.isEmpty() && !wrap) 1 else 2, overflow = TextOverflow.Ellipsis)
            if (sub.isNotEmpty()) Text(sub, style = Type.small, color = ink.ink2, textAlign = TextAlign.End, maxLines = 2)
        }
        Box {
            Icon(Icons.Outlined.ExpandMore, null, tint = ink.ink2, modifier = Modifier.padding(start = 4.dp).size(22.dp))
            DropdownMenu(open, { open = false }) {
                options.forEachIndexed { i, t ->
                    DropdownMenuItem(text = { Text(t, style = Type.body, color = if (i == selected) ink.accentText else ink.ink) }, onClick = { open = false; onPick(i) })
                }
            }
        }
    }
}

/** Nur die Tabs: groß, im Zeitraster ([TabGrid]) – so breit, wie der Ton dauert. */
@Composable
fun TabsArea(s: Score, plan: HarpPlan, current: Int, playing: Boolean, loop: IntRange?, perf: Performance, played: Int, /** Hörprobe: Zeilen mit diesen Takten sind scharf, [onLines] meldet sie. */ hear: IntRange? = null, onLines: (IntRange?) -> Unit = {}, /** So hoch deckt der Freischalt-Knopf den unteren Rand zu (Bildpunkte). */ covered: Int = 0, onTap: (measure: Int, tick: Int) -> Unit) {
    val ink = LocalInk.current
    val scroll = rememberScrollState()
    val places = remember(plan) { HashMap<Int, IntRange>() }
    val height = remember { intArrayOf(0) }
    val lines = remember { arrayOf(IntRange.EMPTY) }
    val bars = remember(s, plan, perf) { TabGrid.of(s, plan, perf) }
    val bar = plan.melody.notes.getOrNull(current)?.measure
    LaunchedEffect(bar, played, playing) {
        val p = bar?.let { places[it] } ?: return@LaunchedEffect
        val ahead = if (playing) untilBack(perf, played, loop).mapNotNull { places[it] } else emptyList()
        val whole = if (ahead.isEmpty()) null else ahead.minOf { it.first }..ahead.maxOf { it.last }
        if (hear != null && bar !in lines[0]) return@LaunchedEffect
        // unter der Hörprobe käme nur noch Unscharfes: dorthin nie von selbst
        val most = places[lines[0].last]?.let { l -> maxOf(l.last + covered - height[0], (places[lines[0].first]?.first ?: 0) - height[0] / 10, 0) } ?: Int.MAX_VALUE
        tabScroll(p, whole, scroll.value, height[0] - covered, playing)?.let { scroll.animateScrollTo(if (hear == null) it else minOf(it, most)) }
    }
    if (plan.melody.notes.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(stringResource(R.string.no_melody), style = Type.body, color = ink.ink2) }
        return
    }
    val measurer = androidx.compose.ui.text.rememberTextMeasurer(cacheSize = 0)
    val density = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().onSizeChanged { height[0] = it.height }) {
        val wide = maxWidth.value - 2 * SIDE
        val texts = remember(plan, density) { plan.melody.notes.indices.map { with(density) { measurer.measure(plan.text(it), TabText, maxLines = 1, softWrap = false).size.width.toDp().value } } }
        fun least(p: TabGrid.Part, k: Float) = if (p.note < 0) 0f else if (p.held) 6f else texts[p.note] * k + CELL_PAD
        // Platz, den Wiederholungszeichen und Taktstrich im Feld brauchen
        fun signs(b: TabGrid.Bar): Pair<Float, Float> = (if (s.measures[b.first].repeatStart) 24f else 0f) to (if (s.measures[b.last].repeatEnd) 24f else 8f)
        val (perRow, k) = remember(bars, texts, wide) {
            val lost = if (bars.any { signs(it).first + signs(it).second > 8f }) 24f else 8f
            TabGrid.layout(bars.map { b -> b.parts.map { least(it, 1f) }.sum() }, (wide / 165f).toInt().coerceIn(1, 4)) { n -> wide / n - lost }
        }
        val field = wide / perRow
        val style = TabText.copy(fontSize = TabText.fontSize * k)
        val open = remember(hear, bars, perRow) { hear?.let { wholeLines(bars.chunked(perRow).map { r -> r.first().first..r.last().last }, it) } }
        remember(open) { lines[0] = open ?: IntRange.EMPTY }
        LaunchedEffect(open) { onLines(open) }
        val sharp = remember(open, bars, perRow, field, density) {
            open?.let { o -> bars.withIndex().filter { (_, b) -> b.first in o }.map { (i, _) -> with(density) {
                val x = (i % perRow * field).dp.toPx(); val y = (i / perRow * (CELL + ROW_GAP)).dp.toPx()
                androidx.compose.ui.geometry.Rect(x, y - 8.dp.toPx(), x + field.dp.toPx(), y + (CELL + 2).dp.toPx())
            } } }
        }
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = SIDE.dp, vertical = 14.dp).defocused(sharp, plan), verticalArrangement = Arrangement.spacedBy(ROW_GAP.dp)) {
            for (row in bars.chunked(perRow)) Row(
                Modifier.onPlaced { c -> val y = c.positionInParent().y.toInt(); for (b in row) for (mi in b.first..b.last) places[mi] = y..y + c.size.height },
            ) {
                for (b in row) {
                    val m = s.measures[b.first]
                    val (left, right) = signs(b)
                    val room = field - left - right
                    Box(Modifier.width(field.dp).height(CELL.dp).background(if (loop != null && b.first in loop) ink.accentSoft else ink.bg)) {
                        if (m.volta > 0 && s.measures.getOrNull(b.first - 1)?.volta != m.volta)
                            Text("${m.volta}.", style = Type.small.capped(), color = ink.ink2, modifier = Modifier.offset(x = (left + 2).dp, y = (-15).dp).wrapContentHeight(unbounded = true))
                        if (m.repeatStart) RepeatBar(true)
                        if (b.parts.isEmpty()) Box(
                            Modifier.padding(start = left.dp).width(room.dp).fillMaxHeight().clickable { onTap(b.first, 0) }, contentAlignment = Alignment.Center,
                        ) { Text(pluralStringResource(R.plurals.measures, b.last - b.first + 1, b.last - b.first + 1), style = Type.label.capped(), color = ink.ink3, maxLines = 1) }
                        val widths = remember(b, room, k) { TabGrid.widths(b.parts.map { it.length }, b.parts.map { least(it, k) }, room) }
                        var x = left
                        b.parts.forEachIndexed { i, p ->
                            val at = Modifier.offset(x = x.dp).width(widths[i].dp).fillMaxHeight()
                            x += widths[i]
                            if (p.note >= 0) {
                                val n = plan.melody.notes[p.note]
                                // ein übergebundener Ton läuft als ein Feld über den Taktstrich
                                val open = !p.held && i == b.parts.lastIndex && n.tick + n.length * com.nicedevelopments.vomblatt.model.TPQ > m.length + 1
                                TabCell(if (p.held) "" else plan.text(p.note), style, p.note == current, at, p.held, open) { onTap(n.measure, n.tick) }
                            } else if (widths[i] >= 14f && p.note != TabGrid.BEFORE) Box(at, contentAlignment = Alignment.Center) { Text("·", style = Type.item, color = ink.ink3) }
                        }
                        Box(Modifier.align(Alignment.CenterEnd)) { if (s.measures[b.last].repeatEnd) RepeatBar(false) else Box(Modifier.padding(end = 3.dp).width(2.dp).fillMaxHeight().background(ink.ink2)) }
                    }
                }
            }
            Spacer(Modifier.height(16.dp + with(density) { covered.toDp() }))
        }
    }
}

/** Rand links und rechts, Höhe eines Felds, Luft neben der Schrift samt Abstand zum nächsten Feld (dp). */
private const val SIDE = 14f
private const val CELL = 46f
private const val ROW_GAP = 16f
private const val CELL_PAD = 9f

/**
 * Hörprobe: alle Takte der Zeilen [lines], in denen etwas aus [hear] steht – unscharf wird es nie mitten in der Zeile.
 * Wäre damit fast das ganze Lied offen (Querformat, Tablet: wenige lange Zeilen), fallen Randzeilen mit dem kleineren Anteil weg.
 */
internal fun wholeLines(lines: List<IntRange>, hear: IntRange): IntRange {
    fun part(l: IntRange) = minOf(l.last, hear.last) - maxOf(l.first, hear.first) + 1
    val on = ArrayDeque(lines.filter { part(it) > 0 })
    if (on.isEmpty()) return hear
    val all = lines.maxOf { it.last } + 1 - lines.minOf { it.first }
    while (on.size > 1 && on.last().last + 1 - on.first().first > .7f * all) if (part(on.first()) < part(on.last())) on.removeFirst() else on.removeLast()
    return on.first().first..on.last().last
}

/** Alle Takte, die bis zum nächsten Rücksprung (Wiederholung, D.C. …) und ab seinem Ziel zu lesen sind; leer, wenn keiner mehr kommt. */
internal fun untilBack(perf: Performance, played: Int, loop: IntRange?): List<Int> {
    val t = perf.timeline
    val now = t.getOrNull(played)?.measureIndex ?: return emptyList()
    if (loop != null && now in loop) return loop.toList()
    val j = (played until t.size - 1).firstOrNull { t[it + 1].measureIndex <= t[it].measureIndex } ?: return emptyList()
    return (played..j).map { t[it].measureIndex } + (t[j + 1].measureIndex..t[j].measureIndex)
}

/**
 * Neue Scrollstelle der Tabs-Ansicht oder null (Bild bleibt stehen). [bar]: laufender Takt, [whole]: alles bis zum Rücksprung und ab
 * seinem Ziel – passt es auf den Bildschirm ([h]), rückt das Bild höchstens einmal dorthin und steht dann. Sonst: Steht der laufende
 * Takt zu tief oder ist er oben hinaus, rückt er ins obere Drittel.
 */
internal fun tabScroll(bar: IntRange, whole: IntRange?, now: Int, h: Int, playing: Boolean): Int? {
    if (whole != null && whole.last - whole.first <= h) {
        if (whole.first >= now && whole.last <= now + h) return null
        return now.coerceIn(maxOf(0, whole.last - h), whole.first)
    }
    if (bar.first >= now && bar.last <= now + h * (if (playing) .62f else .95f)) return null
    return (bar.first - h * .1f).toInt().coerceAtLeast(0)
}

/** Wiederholungszeichen wie im Notenbild: dicker und dünner Strich, zwei Punkte zur wiederholten Seite. */
@Composable
private fun RepeatBar(start: Boolean) {
    val color = LocalInk.current.ink
    androidx.compose.foundation.Canvas(Modifier.padding(horizontal = 3.dp).width(16.dp).height(CELL.dp)) {
        fun x(dp: Float) = if (start) dp.dp.toPx() else size.width - dp.dp.toPx()
        fun bar(at: Float, wide: Float) = drawLine(color, androidx.compose.ui.geometry.Offset(x(at), 0f), androidx.compose.ui.geometry.Offset(x(at), size.height), wide.dp.toPx())
        bar(2f, 4f); bar(7f, 1.5f)
        for (d in listOf(-6f, 6f)) drawCircle(color, 2.dp.toPx(), androidx.compose.ui.geometry.Offset(x(13f), center.y + d.dp.toPx()))
    }
}

private val TabText = Type.title.copy(fontSize = 25.sp, lineHeight = 30.sp, fontWeight = FontWeight(600), fontFeatureSettings = "tnum")

@Composable
private fun TabCell(tab: String, style: androidx.compose.ui.text.TextStyle, on: Boolean, modifier: Modifier, held: Boolean, open: Boolean, onClick: () -> Unit) {
    val ink = LocalInk.current
    val l = if (held) 0.dp else 8.dp; val r = if (open) 0.dp else 8.dp
    Box(
        // jeder Griff auf eigenem Feld: Mehrklänge wie -456 fließen sonst mit dem Nachbarn zusammen
        modifier.padding(start = if (held) 0.dp else 1.5.dp, end = if (open) 0.dp else 1.5.dp).clip(RoundedCornerShape(topStart = l, bottomStart = l, topEnd = r, bottomEnd = r))
            .background(if (on) ink.accent else ink.raised).clickable(onClick = onClick).padding(start = 3.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        val tint = if (on) ink.onAccent else ink.ink
        var laid by remember { mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
        Text(tab, style = style, color = tint, maxLines = 1, softWrap = false, onTextLayout = { laid = it }, modifier = Modifier.drawBehind {
            // Linie unter den Löchern, die zusammen klingen
            val l = laid?.takeIf { it.layoutInput.text.text == tab } ?: return@drawBehind
            val r = Grip.joined(tab) ?: return@drawBehind
            val from = l.getBoundingBox(r.first).left; val to = l.getBoundingBox(r.last).right; val s = style.fontSize.toPx()
            val b = Grip.line(tab)
            drawRect(tint, androidx.compose.ui.geometry.Offset(from - s * b.wider, l.firstBaseline + s * b.at), androidx.compose.ui.geometry.Size(to - from + 2 * s * b.wider, s * b.thick))
        })
    }
}
