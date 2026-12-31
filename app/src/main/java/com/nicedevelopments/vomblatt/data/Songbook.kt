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
    /** Neu und noch nicht angehört: in der Testfassung rot. */
    val fresh: Boolean = false,
    /** Ohne Premium: null = ganz zu haben, sonst nur diese Takte (Hörprobe). */
    val hear: IntRange? = null,
) {
    /** Womit die App das Lied von sich aus begleitet – Mundharmonika allein klingt schnell quäkig. */
    val band: com.nicedevelopments.vomblatt.model.Instrument get() =
        if (area in setOf("jazz", "ragtime", "classic", "gospel", "xmas")) com.nicedevelopments.vomblatt.model.Instrument.PIANO else com.nicedevelopments.vomblatt.model.Instrument.STEEL
    val pieceId: String get() = PREFIX + id

    companion object {
        /** Stücke mit dieser Kennung gehören dem Liederbuch, nicht der eigenen Bibliothek. */
        const val PREFIX = "song-"
        /** Alle Lieder bleiben auf der C-Harmonika, auch in einer anderen Position: Dann wandert die Tonart mit. */
        const val HARMONICA = 0
        /** [Song.style]: kräftige Spielweise (tiefer angezogen, Zungenschlag, mehr Vibrato). */
        const val BLUES = "blues"
    }
}

object Songbook {
    /** Bereiche in der Reihenfolge der Anzeige. */
    val AREAS = listOf("rock", "folk", "jazz", "ragtime", "latin", "celtic", "gospel", "classic", "world", "xmas")

    fun load(context: Context): List<Song> = read(
        context.assets.open("songbook/index.json").bufferedReader().use { it.readText() },
        context.resources.getString(com.nicedevelopments.vomblatt.R.string.lang), countries(context),
        // die Testfassung zeigt auch Lieder, die erst 2027 frei werden
        if (com.nicedevelopments.vomblatt.BuildConfig.DEBUG) maxOf(2027, LocalDate.now().year) else LocalDate.now().year,
    )

    fun xml(context: Context, song: Song): String = context.assets.open("songbook/${song.id}.musicxml").bufferedReader().use { it.readText() }

    /** Ohne Premium ([locked]): erst alles, was ganz zu haben ist, darunter die Hörproben – sonst hat man überall Schlösser. */
    fun freeFirst(songs: List<Song>, locked: Boolean): List<Song> = if (locked) songs.sortedBy { it.hear != null } else songs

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
                o.getString("id"), o.optJSONObject("t")?.optString(lang).orEmpty().ifEmpty { o.getString("title") }, o.getString("area"),
                listOf(o.optString("by"), if (o.has("year")) o.getInt("year").toString() else "").filter { it.isNotEmpty() }.joinToString(" · "),
                o.getString("mode"), if (o.has("pos")) o.getInt("pos") else null, o.optInt("oct"), o.optString("style"), o.optBoolean("new"), if (o.optBoolean("free")) null else o.getJSONArray("hear").let { it.getInt(0)..it.getInt(1) },
            )
        }, lang)
    }

    /** Wo das Handy gerade ist: Netz, SIM-Karte, eingestellte Region. */
    private fun countries(context: Context): Set<String> {
        val t = context.getSystemService(android.telephony.TelephonyManager::class.java)
        return listOf(runCatching { t?.networkCountryIso }.getOrNull(), runCatching { t?.simCountryIso }.getOrNull(), com.nicedevelopments.vomblatt.ui.AppLanguage.systemLocale(context).country)
            .mapNotNull { it?.uppercase(Locale.ROOT)?.ifEmpty { null } }.toSet()
    }
}
