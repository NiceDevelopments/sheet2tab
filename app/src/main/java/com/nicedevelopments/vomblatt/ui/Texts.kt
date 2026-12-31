package com.nicedevelopments.vomblatt.ui

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource as androidPlural
import androidx.compose.ui.res.stringResource as androidString

// Wie die Fassungen von Compose, nur schreiben sie Zahlen immer mit den Ziffern der Tabs und Lochnummern:
// Android setzt in arabischem Text sonst ٣ ein, während daneben im Diagramm und unter den Noten 3 steht.

@Composable
fun stringResource(@StringRes id: Int): String = androidString(id)

@Composable
fun stringResource(@StringRes id: Int, vararg args: Any): String = latinDigits(androidString(id, *args))

@Composable
fun pluralStringResource(@PluralsRes id: Int, count: Int, vararg args: Any): String = latinDigits(androidPlural(id, count, *args))

internal fun latinDigits(s: String) = if (s.none { it in '٠'..'٩' }) s else buildString { s.forEach { append(if (it in '٠'..'٩') '0' + (it - '٠') else it) } }
