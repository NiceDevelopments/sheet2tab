package com.nicedevelopments.vomblatt.data

import android.content.Context
import org.json.JSONArray
import java.time.LocalDate
import java.util.Locale

/** Ein Lied des mitgelieferten Liederbuchs (assets/songbook, erzeugt von songbook/bauen.py). */
data class Song(
    val id: String, val title: String, val area: String,
    /** „Scott Joplin · 1899“, leer = Volkslied. */
    val credit: String,
    /** Tonart-Geschlecht ([com.nicedevelopments.vomblatt.harp.Mode]) – nicht jedes Lied endet auf dem Grundton. */
    val mode: String,
    /** Feste Position und Oktavlage, wo der Vorschlag der App Overblows bräuchte. */
    val position: Int?, val octave: Int,
    /** „blues“ = kräftige Spielweise; sonst leer. */
    val style: String = "",
) {
    /** Womit die App das Lied von sich aus begleitet – Mundharmonika allein klingt schnell quäkig. */
    val band: com.nicedevelopments.vomblatt.model.Instrument get() =
        if (area in setOf("jazz", "ragtime", "classic", "gospel", "xmas")) com.nicedevelopments.vomblatt.model.Instrument.PIANO else com.nicedevelopments.vomblatt.model.Instrument.STEEL
    val pieceId: String get() = PREFIX + id

    companion object {
        /** Stücke mit dieser Kennung gehören dem Liederbuch, nicht der eigenen Bibliothek. */
        const val PREFIX = "song-"
    }
}

object Songbook {
    /** Bereiche in der Reihenfolge der Anzeige. */
    val AREAS = listOf("rock", "folk", "jazz", "ragtime", "latin", "celtic", "gospel", "classic", "world", "xmas")

    fun load(context: Context): List<Song> = read(
        context.assets.open("songbook/index.json").bufferedReader().use { it.readText() },
        context.resources.getString(com.nicedevelopments.vomblatt.R.string.lang), countries(context), LocalDate.now().year,
    )

    fun xml(context: Context, song: Song): String = context.assets.open("songbook/${song.id}.musicxml").bufferedReader().use { it.readText() }

    /** Alphabetisch nach dem angezeigten Titel, Wort für Wort („Carol of …“ vor „Carolina“); Satzzeichen zählen nicht. */
    private fun sorted(songs: List<Song>, lang: String): List<Song> {
        val abc = java.text.Collator.getInstance(Locale.forLanguageTag(lang))
        fun words(s: Song) = s.title.replace('-', ' ').filter { it.isLetterOrDigit() || it == ' ' }.split(' ').filter { it.isNotEmpty() }
        return songs.map { it to words(it) }.sortedWith { (_, a), (_, b) ->
            a.zip(b).firstNotNullOfOrNull { (x, y) -> abc.compare(x, y).takeIf { it != 0 } } ?: (a.size - b.size)
        }.map { it.first }
    }

    /** Lieder, die im Land ([countries]) oder im Jahr noch geschützt sind, fehlen. */
    fun read(json: String, lang: String, countries: Set<String>, year: Int): List<Song> {
        val a = JSONArray(json)
        return sorted((0 until a.length()).map { a.getJSONObject(it) }.filter { o ->
            // „not“: Land → erstes Jahr, in dem das Lied dort frei ist
            val not = o.optJSONObject("not")
            o.optInt("from") <= year && (not == null || countries.all { not.optInt(it) <= year })
        }.map { o ->
            Song(
                o.getString("id"), if (lang == "de") o.optString("de").ifEmpty { o.getString("title") } else o.getString("title"), o.getString("area"),
                listOf(o.optString("by"), if (o.has("year")) o.getInt("year").toString() else "").filter { it.isNotEmpty() }.joinToString(" · "),
                o.getString("mode"), if (o.has("pos")) o.getInt("pos") else null, o.optInt("oct"), o.optString("style"),
            )
        }, lang)
    }

    /** Wo das Handy gerade ist: Netz, SIM-Karte, eingestellte Region. */
    private fun countries(context: Context): Set<String> {
        val t = context.getSystemService(android.telephony.TelephonyManager::class.java)
        return listOf(runCatching { t?.networkCountryIso }.getOrNull(), runCatching { t?.simCountryIso }.getOrNull(), Locale.getDefault().country)
            .mapNotNull { it?.uppercase(Locale.ROOT)?.ifEmpty { null } }.toSet()
    }
}
