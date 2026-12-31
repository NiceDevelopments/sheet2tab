package com.nicedevelopments.vomblatt.ui

import android.content.Context
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.nicedevelopments.vomblatt.BuildConfig
import com.nicedevelopments.vomblatt.R
import com.nicedevelopments.vomblatt.harp.Grip
import com.nicedevelopments.vomblatt.harp.Harp
import com.nicedevelopments.vomblatt.harp.HarpPrefs
import com.nicedevelopments.vomblatt.harp.Signs
import com.nicedevelopments.vomblatt.ui.theme.LocalInk
import com.nicedevelopments.vomblatt.ui.theme.Type
import com.nicedevelopments.vomblatt.ui.theme.capped

/*
 * Einstellungen nach dem Vorbild des Harmonica Cheatsheet: eine eigene Seite,
 * farbige Abschnitte und nur zwei Zeilenarten – [SettingRow] (Name links, gewählter Wert rechts zum Aufklappen) und
 * [SettingLink] (führt weiter). Keine Schalter, keine Umschaltleisten, keine Kästen dazwischen.
 */

/** Seite über die ganze Fläche, aus der Bibliothek und aus einem Stück heraus. */
@Composable
internal fun SettingsPage(title: String, onBack: () -> Unit, scroll: ScrollState = rememberScrollState(), content: @Composable ColumnScope.() -> Unit) {
    val ink = LocalInk.current
    Dialog(onBack, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val view = LocalView.current
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let { w ->
                androidx.core.view.WindowCompat.getInsetsController(w, view).run {
                    val light = ink.bg.luminance() > .5f
                    isAppearanceLightStatusBars = light; isAppearanceLightNavigationBars = light
                }
            }
        }
        Box(Modifier.fillMaxSize().background(ink.bg).windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconAction(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), onBack)
                    Text(title, style = Type.title, color = ink.ink, modifier = Modifier.padding(start = 8.dp))
                }
                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(scroll).padding(horizontal = 20.dp).padding(bottom = 24.dp), content = content)
            }
        }
    }
}

/** Überschrift eines Abschnitts; ab dem zweiten mit Trennlinie davor. */
@Composable
internal fun SettingSection(title: String?, first: Boolean = false) {
    val ink = LocalInk.current
    if (!first) Box(Modifier.padding(vertical = 12.dp).fillMaxWidth().height(1.dp).background(ink.line))
    if (title != null) Text(title, style = Type.item, color = ink.accentText, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
}

private fun String.capital() = replaceFirstChar { it.titlecase() }

/** Eine Einstellung: links der Name, rechts der gewählte Wert, darunter in voller Breite eine kurze Erklärung [help]. Tippen klappt die Auswahl auf. */
@Composable
internal fun SettingRow(title: String, options: List<String>, selected: Int, sub: String? = null, short: List<String> = options, help: String? = null, onPick: (Int) -> Unit) {
    val ink = LocalInk.current
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clickable(role = Role.DropdownList) { open = true }) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = Type.body.capped(1.2f), color = ink.ink)
            if (sub != null) Text(sub, style = Type.label, color = ink.ink2, modifier = Modifier.padding(top = 2.dp))
        }
        Box {
            Row(
                Modifier.widthIn(max = 210.dp).clip(RoundedCornerShape(10.dp)).background(ink.surface).padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(short[selected].capital(), style = Type.body.copy(fontWeight = FontWeight(600)).capped(1.2f), color = ink.ink, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Icon(Icons.Outlined.ExpandMore, null, tint = ink.ink2, modifier = Modifier.padding(start = 4.dp).size(20.dp))
            }
            DropdownMenu(open, { open = false }) {
                options.forEachIndexed { i, t ->
                    DropdownMenuItem(
                        text = { Text(t.capital(), style = Type.body.copy(fontWeight = FontWeight(if (i == selected) 600 else 400)), color = if (i == selected) ink.accentText else ink.ink) },
                        onClick = { open = false; if (i != selected) onPick(i) },
                    )
                }
            }
        }
    }
        if (help != null) Text(help, style = Type.label, color = ink.ink2, modifier = Modifier.padding(bottom = 10.dp))
    }
}

/** An/Aus in derselben Zeilenform. */
@Composable
internal fun OnOffRow(title: String, on: Boolean, onChange: (Boolean) -> Unit) =
    SettingRow(title, listOf(stringResource(R.string.on), stringResource(R.string.off)), if (on) 0 else 1) { onChange(it == 0) }

/** Zeile, die weiterführt. */
@Composable
internal fun SettingLink(title: String, sub: String? = null, onClick: () -> Unit) {
    val ink = LocalInk.current
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 56.dp).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.body.capped(1.2f), color = ink.ink)
            if (sub != null) Text(sub, style = Type.label, color = ink.ink2, modifier = Modifier.padding(top = 2.dp))
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = ink.ink2, modifier = Modifier.padding(end = 6.dp))
    }
}

/** „4 blasen, -4 ziehen, -4' Bending“ in der Schreibweise [s]. */
@Composable
private fun signsText(s: Signs): String {
    val rows = listOf("4" to R.string.grip_blow, "-4" to R.string.grip_draw, "-4'" to R.string.tab_signs_bend)
    return rows.map { (tab, what) ->
        val way = remember(tab) { Harp.WAYS.values.flatten().first { it.tab == tab } }
        Grip(way, listOf(way.hole)).text(s).let(::ltr) + " " + stringResource(what)
    }.joinToString(" · ")
}

/**
 * Einstellungen der App. Auch aus einem Stück heraus zu öffnen: [onChanged] meldet jede Änderung.
 * Sicherung und Lizenzen gibt es nur in der Bibliothek (sonst null).
 */
@Composable
internal fun SettingsDialog(
    dark: Boolean,
    onDark: (Boolean) -> Unit,
    pro: com.nicedevelopments.vomblatt.pro.ProBilling,
    onLicenses: (() -> Unit)? = null,
    canBackup: Boolean = false,
    onBackup: () -> Unit = {},
    onRestore: (() -> Unit)? = null,
    onChanged: () -> Unit = {},
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val activity = androidx.activity.compose.LocalActivity.current
    val app = remember { context.getSharedPreferences("app", Context.MODE_PRIVATE) }
    val store = remember { HarpStore(context) }
    var harp by remember { mutableStateOf(store.load()) }
    fun set(p: HarpPrefs) { harp = p; store.save(p); onChanged() }
    var bars by remember { mutableStateOf(app.getInt("lineMode", 0).coerceIn(0, 1)) }
    var countIn by remember { mutableStateOf(app.getBoolean("countIn", true)) }
    var songbook by remember { mutableStateOf(app.getBoolean("songbook", true)) }
    var top by remember { mutableStateOf(store.holesOnTop) }
    val scroll = rememberScrollState()
    @Composable fun text(vararg ids: Int) = ids.map { stringResource(it) }

    SettingsPage(stringResource(R.string.settings), onClose, scroll) {
        SettingSection(stringResource(R.string.set_display), first = true)
        SettingRow(stringResource(R.string.set_theme), text(R.string.set_light, R.string.set_dark), if (dark) 1 else 0) { onDark(it == 1) }
        SettingRow(stringResource(R.string.settings_bars_per_line), text(R.string.settings_always_2, R.string.settings_2_or_3), bars) { bars = it; app.edit().putInt("lineMode", it).apply(); onChanged() }
        SettingRow(
            stringResource(R.string.tab_signs), Signs.entries.map { signsText(it) }, Signs.entries.indexOf(harp.signs), sub = signsText(harp.signs),
            short = Signs.entries.map { s -> listOf("4", "-4").joinToString("  ") { t -> Harp.WAYS.values.flatten().first { it.tab == t }.let { Grip(it, listOf(it.hole)).text(s) } }.let(::ltr) },
        ) { set(harp.copy(signs = Signs.entries[it])) }
        SettingRow(stringResource(R.string.hole_row), text(R.string.hole_row_middle, R.string.hole_row_top), if (top) 1 else 0) { top = it == 1; store.holesOnTop = top; onChanged() }

        SettingSection(stringResource(R.string.set_harmonica))
        SettingRow(stringResource(R.string.harp_prefer), text(R.string.harp_easy, R.string.harp_expressive), if (harp.expressive) 1 else 0, help = stringResource(R.string.help_prefer)) { set(harp.copy(expressive = it == 1)) }
        SettingRow(stringResource(R.string.rate_for), text(R.string.rate_for_song, R.string.rate_for_improvising), if (harp.improvise) 1 else 0, help = stringResource(R.string.help_rate)) { set(harp.copy(improvise = it == 1)) }
        SettingRow(stringResource(R.string.harp_chords), text(R.string.harp_level_0, R.string.harp_level_1, R.string.harp_level_2, R.string.harp_level_3, R.string.harp_level_4), harp.level.coerceIn(0, 4), help = stringResource(R.string.help_chords)) { set(harp.copy(level = it)) }
        if (harp.level > 0) SettingRow(stringResource(R.string.harp_chords_where), text(R.string.harp_where_stressed, R.string.harp_where_all), if (harp.everywhere) 1 else 0, help = stringResource(R.string.help_where)) { set(harp.copy(everywhere = it == 1)) }

        SettingSection(stringResource(R.string.set_general))
        // jede Sprache mit ihrem eigenen Namen: So findet auch zurück, wer versehentlich umgestellt hat
        val language = AppLanguage.chosen(context)
        SettingRow(
            stringResource(R.string.set_language), listOf(stringResource(R.string.set_language_system)) + AppLanguage.ALL.map { it.second },
            AppLanguage.ALL.indexOfFirst { it.first == language } + 1,
        ) { i -> activity?.let { AppLanguage.choose(it, AppLanguage.ALL.getOrNull(i - 1)?.first) } }
        OnOffRow(stringResource(R.string.count_in), countIn) { countIn = it; app.edit().putBoolean("countIn", it).apply(); onChanged() }
        OnOffRow(stringResource(R.string.show_songbook), songbook) { songbook = it; app.edit().putBoolean("songbook", it).apply(); onChanged() }

        SettingSection(null)
        SettingLink(stringResource(R.string.pro_title)) { onClose(); pro.open() }
        if (canBackup) SettingLink(stringResource(R.string.backup), onClick = onBackup)
        onRestore?.let { SettingLink(stringResource(R.string.restore), onClick = it) }
        val uri = androidx.compose.ui.platform.LocalUriHandler.current
        SettingLink(stringResource(R.string.privacy_policy)) { runCatching { uri.openUri(PRIVACY_URL) } }
        onLicenses?.let { SettingLink(stringResource(R.string.licenses), onClick = it) }
        // Nur Testfassung: die App ohne Premium ansehen
        if (BuildConfig.DEBUG) OnOffRow(stringResource(R.string.simulate_pro), pro.isPro.value) { pro.simulate(it) }
    }
}
