package com.nicedevelopments.vomblatt.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nicedevelopments.vomblatt.R
import com.nicedevelopments.vomblatt.model.Instrument
import com.nicedevelopments.vomblatt.model.Sounds
import com.nicedevelopments.vomblatt.ui.theme.LocalInk
import com.nicedevelopments.vomblatt.ui.theme.Type

private val Instrument.label: Int get() = when (this) {
    Instrument.PIANO -> R.string.sound_piano
    Instrument.EPIANO -> R.string.sound_epiano
    Instrument.HARPSICHORD -> R.string.sound_harpsichord
    Instrument.ORGAN -> R.string.sound_organ
    Instrument.STEEL -> R.string.sound_steel
    Instrument.ELECTRIC -> R.string.sound_electric
    Instrument.LEADGUITAR -> R.string.sound_leadguitar
    Instrument.HARP -> R.string.sound_harp
    Instrument.BASS -> R.string.sound_bass
    Instrument.DOUBLEBASS -> R.string.sound_doublebass
    Instrument.VIOLIN -> R.string.sound_violin
    Instrument.CELLO -> R.string.sound_cello
    Instrument.STRINGS -> R.string.sound_strings
    Instrument.FLUTE -> R.string.sound_flute
    Instrument.RECORDER -> R.string.sound_recorder
    Instrument.CLARINET -> R.string.sound_clarinet
    Instrument.OBOE -> R.string.sound_oboe
    Instrument.ALTOSAX -> R.string.sound_altosax
    Instrument.TRUMPET -> R.string.sound_trumpet
    Instrument.HORN -> R.string.sound_horn
    Instrument.VIBRAPHONE -> R.string.sound_vibraphone
    Instrument.MARIMBA -> R.string.sound_marimba
    Instrument.GLOCKENSPIEL -> R.string.sound_glockenspiel
    Instrument.ACCORDION -> R.string.sound_accordion
    Instrument.HARMONICA -> R.string.sound_harmonica
    Instrument.CHOIR -> R.string.sound_choir
    Instrument.DRUMS -> R.string.sound   // steht nirgends zur Wahl
}

private val GROUPS = listOf(
    // die Mundharmonika steht vorn: Sie ist hier das Hauptinstrument
    R.string.sound_harmonica to listOf(Instrument.HARMONICA),
    R.string.sound_g_keys to listOf(Instrument.PIANO, Instrument.EPIANO, Instrument.HARPSICHORD, Instrument.ORGAN),
    R.string.sound_g_strings to listOf(
        Instrument.STEEL, Instrument.ELECTRIC, Instrument.LEADGUITAR, Instrument.BASS, Instrument.DOUBLEBASS, Instrument.HARP,
        Instrument.VIOLIN, Instrument.CELLO, Instrument.STRINGS,
    ),
    R.string.sound_g_winds to listOf(
        Instrument.FLUTE, Instrument.RECORDER, Instrument.CLARINET, Instrument.OBOE, Instrument.ALTOSAX, Instrument.TRUMPET, Instrument.HORN,
    ),
    R.string.sound_g_mallets to listOf(Instrument.VIBRAPHONE, Instrument.MARIMBA, Instrument.GLOCKENSPIEL),
    R.string.sound_g_other to listOf(Instrument.ACCORDION, Instrument.CHOIR),
)

/**
 * Klang (Premium): wer die Melodie spielt, dazu auf Wunsch eine Begleitung aus den Akkorden des Lieds – jedes Instrument, das Akkorde trägt.
 * [melody] = false: Melodie stumm, man spielt selbst zur Begleitung. Wirkt sofort, auch beim Abspielen.
 */
@Composable
fun SoundDialog(sounds: Sounds, melody: Boolean, hasChords: Boolean, onChange: (Sounds) -> Unit, onMelody: (Boolean) -> Unit, onHarmonica: () -> Unit, onClose: () -> Unit) {
    val ink = LocalInk.current
    // offen: null = Übersicht, false = Instrument der Melodie, true = Begleitung
    var open by remember { mutableStateOf<Boolean?>(null) }
    val band = open
    val harmonica = stringResource(harmonicaName(HarpStore(androidx.compose.ui.platform.LocalContext.current).style.sound))
    AlertDialog(
        onDismissRequest = { if (open != null) open = null else onClose() },
        title = {
            if (band == null) Text(stringResource(R.string.sound), style = Type.item)
            else Row(verticalAlignment = Alignment.CenterVertically) {
                IconAction(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), { open = null }, Modifier.offset(x = (-12).dp))
                Text(stringResource(if (band) R.string.accompaniment else R.string.melody), style = Type.item)
            }
        },
        text = {
            // je Ansicht ein eigener Rollstand: die Liste beginnt oben
            if (band != null) Column(Modifier.verticalScroll(remember(band) { androidx.compose.foundation.ScrollState(0) })) {
                if (band) Chips(listOf(null), sounds.band, stringResource(R.string.accompaniment_off)) { onChange(sounds.copy(band = null)) }
                else { val off = stringResource(R.string.accompaniment_off); Chips(listOf(false), melody, { off }) { onMelody(false) } }
                Spacer(Modifier.height(24.dp))
                for ((title, group) in GROUPS) {
                    val all = group.filter { !band || it in Sounds.FOR_BAND }
                    if (all.isEmpty()) continue
                    Text(stringResource(title), style = Type.title.copy(fontSize = 21.sp, lineHeight = 25.sp, letterSpacing = 0.sp), color = ink.ink, modifier = Modifier.semantics { heading() })
                    Spacer(Modifier.height(8.dp))
                    Chips(all, if (band) sounds.band else sounds.right.takeIf { melody }, "") { i ->
                        if (!band) onMelody(true)
                        onChange(if (!band) sounds.copy(right = i!!)
                        // gehaltene Klänge begleiten zuerst mit liegenden Akkorden, alles andere zerlegt
                        else sounds.copy(band = i, bandFull = if (sounds.band != null && sounds.band.held == i!!.held) sounds.bandFull else i!!.held))
                    }
                    Spacer(Modifier.height(24.dp))
                }
            } else Column(Modifier.verticalScroll(rememberScrollState())) {
                Choice(stringResource(R.string.melody), stringResource(if (melody) sounds.right.label else R.string.accompaniment_off)) { open = false }
                if (melody && sounds.right == Instrument.HARMONICA) Choice(stringResource(R.string.play_style), harmonica) { onHarmonica() }
                if (hasChords) Choice(stringResource(R.string.accompaniment), sounds.band?.let { stringResource(it.label) } ?: stringResource(R.string.accompaniment_off)) { open = true }
                if (hasChords && sounds.band != null) {
                    val broken = stringResource(R.string.accompaniment_broken); val full = stringResource(R.string.accompaniment_full)
                    Spacer(Modifier.height(6.dp))
                    Chips(listOf(false, true), sounds.bandFull, { if (it) full else broken }) { onChange(sounds.copy(bandFull = it)) }
                }
            }
        },
        confirmButton = { TextButton(onClose) { Text(stringResource(R.string.done)) } },
    )
}

/** Zeile, die zur Auswahl führt: [title] klein darüber, darunter die jetzige Wahl. */
@Composable
private fun Choice(title: String?, value: String, onClick: () -> Unit) {
    val ink = LocalInk.current
    Row(
        Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, ink.line, RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick).heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            title?.let { Text(it, style = Type.small, color = ink.ink2) }
            Text(value, style = Type.item, color = ink.ink)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = ink.ink2)
    }
}

/** Umbrechende Knöpfe, einer davon gewählt – auch in Sprachen mit langen Namen alles auf einen Blick. [off]: Text für null. */
@Composable
private fun Chips(options: List<Instrument?>, now: Instrument?, off: String, pick: (Instrument?) -> Unit) {
    val names = options.associateWith { if (it == null) off else stringResource(it.label) }
    Chips(options, now, { names.getValue(it) }, pick)
}

@Composable
private fun <T> Chips(options: List<T>, now: T, name: (T) -> String, pick: (T) -> Unit) {
    val ink = LocalInk.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.selectableGroup()) {
        for (o in options) {
            val on = o == now
            Text(
                name(o), style = Type.label, color = if (on) ink.bg else ink.ink2,
                modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(if (on) ink.ink else ink.bg.copy(alpha = 0f)).border(1.dp, if (on) ink.ink else ink.line, RoundedCornerShape(18.dp))
                    .selectable(on, role = Role.RadioButton) { pick(o) }.padding(horizontal = 13.dp, vertical = 9.dp),
            )
        }
    }
}
