package com.nicedevelopments.vomblatt.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nicedevelopments.vomblatt.R
import com.nicedevelopments.vomblatt.VomBlattApp
import com.nicedevelopments.vomblatt.audio.HarmonicaBank
import com.nicedevelopments.vomblatt.harp.DemoSong
import com.nicedevelopments.vomblatt.harp.Natural
import com.nicedevelopments.vomblatt.harp.PlayStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun harmonicaName(sound: String): Int = when (sound) {
    "vib" -> R.string.hs_vib
    "strong" -> R.string.hs_strong
    "hand" -> R.string.hs_hand
    "leeoskar" -> R.string.hs_leeoskar
    "silverstar" -> R.string.hs_silverstar
    "bluesharp" -> R.string.hs_bluesharp
    "old" -> R.string.hs_old
    "chromatic" -> R.string.hs_chromatic
    else -> R.string.hs_standard
}

/**
 * Klang und Spielweise der Mundharmonika, mit Probelied. Alles wirkt sofort, auch im laufenden Probelied.
 * [song]: Stil des offenen Lieds ([PlayStyle.BLUES] …), leer = keins offen oder kein Blues.
 */
@Composable
internal fun PlayStyleDialog(song: String, onChanged: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val engine = (context.applicationContext as VomBlattApp).engine
    val store = remember { HarpStore(context) }
    var style by remember { mutableStateOf(store.style) }
    val n = style.natural
    fun set(s: PlayStyle) { style = s; store.style = s; onChanged() }
    fun set(x: Natural) = set(style.copy(natural = x))
    val demoing by engine.demoing.collectAsState()
    fun demo() = engine.playDemo(DemoSong.notes(style.natural, style.strongFor(song)))
    LaunchedEffect(style) {
        withContext(Dispatchers.IO) { engine.bank.harmonica.use(style.sound) }
        if (engine.demoing.value) demo()
    }
    DisposableEffect(Unit) { onDispose { engine.stopDemo() } }
    SettingsPage(stringResource(R.string.set_sound_style), onClose) {
        val names = HarmonicaBank.NAMES
        SettingSection(stringResource(R.string.sound), first = true)
        SettingRow(stringResource(R.string.set_model), names.map { stringResource(harmonicaName(it)) }, names.indexOf(style.sound)) { set(style.copy(sound = names[it])) }
        Spacer(Modifier.height(8.dp))
        SecondaryButton(stringResource(if (demoing) R.string.demo_stop else R.string.demo_play), if (demoing) Icons.Outlined.Stop else Icons.Outlined.PlayArrow, { if (demoing) engine.stopDemo() else demo() }, Modifier.fillMaxWidth())
        SettingSection(stringResource(R.string.natural))
        OnOffRow(stringResource(R.string.natural_bends), n.bends) { set(n.copy(bends = it)) }
        OnOffRow(stringResource(R.string.natural_scoop), n.scoop) { set(n.copy(scoop = it)) }
        OnOffRow(stringResource(R.string.natural_slide), n.slide) { set(n.copy(slide = it)) }
        OnOffRow(stringResource(R.string.natural_leak), n.leak) { set(n.copy(leak = it)) }
        OnOffRow(stringResource(R.string.natural_vibrato), n.vibrato) { set(n.copy(vibrato = it)) }
        OnOffRow(stringResource(R.string.natural_swell), n.swell) { set(n.copy(swell = it)) }
        OnOffRow(stringResource(R.string.natural_alive), n.alive) { set(n.copy(alive = it)) }
    }
}
