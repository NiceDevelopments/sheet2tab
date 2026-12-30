package com.nicedevelopments.vomblatt.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.nicedevelopments.vomblatt.R
import com.nicedevelopments.vomblatt.ui.theme.LocalInk

/**
 * Schriftzug „Sheet2Tab“; das S ist das Notenschlüssel-S der Schwester-App NoteScan.
 * Höchstens [maxWidth] breit, auf schmalen Bildschirmen so breit wie der Platz neben dem Menü.
 */
@Composable
fun AppLogo(maxWidth: Dp, modifier: Modifier = Modifier) {
    val ink = LocalInk.current
    val name = stringResource(R.string.app_name)
    val inkPaths = remember { LogoPaths.ink.map { PathParser().parsePathString(it).toPath() } }
    val accentPaths = remember { LogoPaths.accent.map { PathParser().parsePathString(it).toPath() } }
    Canvas(
        modifier.widthIn(max = maxWidth).fillMaxWidth().aspectRatio(LogoPaths.WIDTH / LogoPaths.HEIGHT)
            .semantics { contentDescription = name; heading() },
    ) {
        val s = size.width / LogoPaths.WIDTH
        scale(s, s, pivot = Offset.Zero) {
            translate(-LogoPaths.LEFT, -LogoPaths.TOP) {
                for (p in inkPaths) drawPath(p, ink.ink)
                for (p in accentPaths) drawPath(p, ink.accent)
            }
        }
    }
}
