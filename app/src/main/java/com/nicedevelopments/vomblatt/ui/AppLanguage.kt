package com.nicedevelopments.vomblatt.ui

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * Sprache der App, in den Einstellungen wählbar wie im Harmonica Cheatsheet; null = wie das System.
 * Ab Android 13 führt das System die Wahl (steht dann auch in den App-Einstellungen von Android), davor merkt sie sich die App selbst.
 */
object AppLanguage {
    /** Kürzel → Eigenname. Erst lateinische Schrift nach dem Alphabet, dann die übrigen nach Kürzel (wie im Harmonica Cheatsheet). */
    val ALL = listOf(
        "id" to "Bahasa Indonesia", "cs" to "Čeština", "da" to "Dansk", "de" to "Deutsch", "en" to "English", "es" to "Español", "fr" to "Français",
        "it" to "Italiano", "nl" to "Nederlands", "nb" to "Norsk", "pl" to "Polski", "pt" to "Português (Brasil)", "fi" to "Suomi", "sv" to "Svenska",
        "ar" to "العربية", "hi" to "हिन्दी", "ja" to "日本語", "ko" to "한국어", "ru" to "Русский", "th" to "ไทย", "zh" to "中文",
    )

    /** Nach dem Neuaufbau (nur vor Android 13) stehen die Einstellungen wieder offen, statt die Bibliothek zu zeigen. */
    var reopen = false

    private fun system(context: Context) = context.getSystemService(LocaleManager::class.java)
    private fun prefs(context: Context) = context.getSharedPreferences("app", Context.MODE_PRIVATE)

    /** Gewähltes Kürzel aus [ALL] oder null. */
    fun chosen(context: Context): String? {
        val tag = if (Build.VERSION.SDK_INT >= 33) system(context).applicationLocales.let { if (it.isEmpty) null else it[0].toLanguageTag() } else prefs(context).getString("language", null)
        return tag?.let(::known)
    }

    /** „pt-BR“ → „pt“; Indonesisch und Norwegisch haben bei Java alte Zweitnamen. */
    fun known(tag: String): String? = when (val l = tag.substringBefore('-')) { "in" -> "id"; "no", "nn" -> "nb"; else -> l }.takeIf { l -> ALL.any { it.first == l } }

    fun choose(activity: Activity, tag: String?) {
        if (Build.VERSION.SDK_INT >= 33) { system(activity).applicationLocales = LocaleList.forLanguageTags(tag.orEmpty()); return }
        prefs(activity).edit().putString("language", tag).commit()
        refresh(activity.applicationContext)
        reopen = true
        activity.recreate()
    }

    /** Nur die Sprache, alles andere bleibt offen – sonst fröre etwa das Hochformat mit ein. Null, wenn nichts zu tun ist. */
    fun override(context: Context): Configuration? {
        if (Build.VERSION.SDK_INT >= 33) return null
        val locale = chosen(context)?.let(Locale::forLanguageTag) ?: return null
        Locale.setDefault(locale)
        return Configuration().apply { fontScale = 0f; setLocale(locale) }
    }

    /** Auch die Texte, die über den App-Kontext kommen (Fehler der Erkennung), in der gewählten Sprache. */
    @Suppress("DEPRECATION")
    fun refresh(app: Context) {
        if (Build.VERSION.SDK_INT >= 33) return
        val locale = chosen(app)?.let(Locale::forLanguageTag) ?: systemLocale(app)
        Locale.setDefault(locale)
        app.resources.updateConfiguration(Configuration(app.resources.configuration).apply { setLocale(locale) }, app.resources.displayMetrics)
    }

    /** Vor Android 13 gewählte Sprache nach einem Systemupdate an Android übergeben. */
    fun handOver(context: Context) {
        if (Build.VERSION.SDK_INT < 33) return
        val tag = prefs(context).getString("language", null) ?: return
        prefs(context).edit().remove("language").apply()
        if (system(context).applicationLocales.isEmpty) system(context).applicationLocales = LocaleList.forLanguageTags(tag)
    }

    /** Sprache und Region des Handys, unabhängig von der Wahl in der App. */
    fun systemLocale(context: Context): Locale =
        (if (Build.VERSION.SDK_INT >= 33) system(context).systemLocales else android.content.res.Resources.getSystem().configuration.locales).let { if (it.isEmpty) Locale.getDefault() else it[0] }
}

/** Tab-Zeichen wie „-4“ in arabischem Text: Ohne diese Klammer rutscht das Minus auf die andere Seite. */
internal fun ltr(tab: String) = "\u2066$tab\u2069"
