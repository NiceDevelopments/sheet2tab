package com.nicedevelopments.vomblatt.ui

import kotlinx.coroutines.launch
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import com.nicedevelopments.vomblatt.R
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ripple
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nicedevelopments.vomblatt.ui.theme.LocalInk
import com.nicedevelopments.vomblatt.ui.theme.Type
import com.nicedevelopments.vomblatt.ui.theme.capped

/** Die eine Hauptaktion eines Bildschirms – Signalfarbe, voll abgerundet. */
@Composable
fun PrimaryButton(text: String, icon: ImageVector?, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val ink = LocalInk.current
    Row(
        modifier
            .heightIn(min = 56.dp)
            .then(if (enabled) Modifier.lifted(RoundedCornerShape(28.dp), 2.dp) else Modifier)
            .clip(RoundedCornerShape(28.dp))
            .background(if (enabled) ink.accent else ink.raised)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (enabled) ink.onAccent else ink.ink3, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(text, style = Type.button.capped(1.25f), color = if (enabled) ink.onAccent else ink.ink3)
    }
}

/** Zweitrangige Aktion: Tinte auf leicht erhabener Fläche. */
@Composable
fun SecondaryButton(text: String, icon: ImageVector?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val ink = LocalInk.current
    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(ink.raised)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = ink.ink, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = Type.label, color = ink.ink)
    }
}

/** Runder Symbolknopf. */
@Composable
fun IconAction(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 48.dp, filled: Boolean = false) {
    val ink = LocalInk.current
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(if (filled) ink.raised else ink.bg.copy(alpha = 0f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true),
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = label, tint = ink.ink, modifier = Modifier.size(24.dp)) }
}

/** Kleines Schloss oben rechts am Symbol: gehört zu NoteScan Pro (nur solange nicht gekauft). */
@Composable
fun androidx.compose.foundation.layout.BoxScope.LockMark() {
    val ink = LocalInk.current
    Icon(Icons.Outlined.Lock, stringResource(R.string.pro_title), tint = ink.ink3, modifier = Modifier.align(Alignment.TopEnd).offset(x = 11.dp, y = (-3).dp).size(11.dp))
}

/** Umschalter mit Symbol und kurzer Beschriftung (Hände, Schleife, Metronom). */
@Composable
fun ToggleTile(icon: ImageVector, label: String, on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, locked: Boolean = false) {
    val ink = LocalInk.current
    androidx.compose.foundation.layout.Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (on) ink.accentSoft else ink.bg.copy(alpha = 0f))
            .toggleable(on, role = Role.Switch) { onClick() }
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp, maxWidth = 96.dp)
            .padding(horizontal = 3.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (on) ink.accent else ink.ink2, modifier = Modifier.size(22.dp))
            if (locked) LockMark()
        }
        Spacer(Modifier.height(3.dp))
        // lange Namen brechen auf schmalen Bildschirmen an der weichen Trennstelle um, statt abgeschnitten zu werden
        Text(label, style = Type.small.capped().copy(hyphens = androidx.compose.ui.text.style.Hyphens.Auto), textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = if (on) ink.accentText else ink.ink2, maxLines = if (label.any { it == '\u00AD' || it == '\u200B' }) 2 else 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}

/** Notensymbol-Knopf: Bravura-Glyph, optisch mittig über seine tatsächlichen Umrisse gesetzt. */
@Composable
fun SymbolPill(symbol: String, label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val ink = LocalInk.current
    val font = rememberMusicFont()
    val paint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { typeface = font.typeface } }
    val bounds = remember { android.graphics.Rect() }
    val color = if (selected) ink.bg else ink.ink
    Box(
        modifier
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(if (selected) ink.ink else ink.raised)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label },
    ) {
        androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
            paint.textSize = 30.dp.toPx()
            paint.color = color.toArgb()
            paint.getTextBounds(symbol, 0, symbol.length, bounds)
            val x = size.width / 2 - bounds.exactCenterX()
            val y = size.height / 2 - bounds.exactCenterY()
            drawContext.canvas.nativeCanvas.drawText(symbol, x, y, paint)
        }
    }
}

/** Kleine Auswahlpille (Notenwerte, Vorzeichen). */
@Composable
fun Pill(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val ink = LocalInk.current
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) ink.ink else ink.raised)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = Type.label, color = if (selected) ink.bg else ink.ink) }
}

/** Segmentierter Umschalter (z. B. Noten | Foto). */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, tight: Boolean = false) {
    val ink = LocalInk.current
    // Der dunkle Grund gleitet zur neuen Wahl
    val places = remember(options.size) { androidx.compose.runtime.mutableStateMapOf<Int, androidx.compose.ui.geometry.Rect>() }
    val left = remember { androidx.compose.animation.core.Animatable(-1f) }
    val right = remember { androidx.compose.animation.core.Animatable(-1f) }
    val spot = places[selected]
    androidx.compose.runtime.LaunchedEffect(spot) {
        if (spot == null) return@LaunchedEffect
        if (left.value < 0f) { left.snapTo(spot.left); right.snapTo(spot.right); return@LaunchedEffect }
        val move = androidx.compose.animation.core.tween<Float>(220)
        kotlinx.coroutines.coroutineScope { launch { left.animateTo(spot.left, move) }; launch { right.animateTo(spot.right, move) } }
    }
    Row(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, ink.line, RoundedCornerShape(20.dp))
            .padding(3.dp)
            .drawBehind {
                val b = spot ?: return@drawBehind
                val x = if (left.value < 0f) b.left else left.value
                val w = (if (left.value < 0f) b.right else right.value) - x
                drawRoundRect(ink.ink, androidx.compose.ui.geometry.Offset(x, b.top), androidx.compose.ui.geometry.Size(w, b.height), androidx.compose.ui.geometry.CornerRadius(17.dp.toPx()))
            }
    ) {
        options.forEachIndexed { i, s ->
            val tint by androidx.compose.animation.animateColorAsState(if (i == selected) ink.bg else ink.ink2, androidx.compose.animation.core.tween(220), label = "Schrift")
            Box(
                Modifier
                    .onPlaced { places[i] = it.boundsInParent() }
                    .clip(RoundedCornerShape(17.dp))
                    .selectable(i == selected, role = Role.Tab) { onSelect(i) }
                    .padding(horizontal = if (tight) 9.dp else 14.dp, vertical = 9.dp),
            ) { Text(s, style = if (tight) Type.label.capped() else Type.label.capped(1.3f), color = tint, maxLines = 1) }
        }
    }
}
