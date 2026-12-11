package com.junkfood.seal.ui.page.nj

import com.junkfood.seal.App
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.updateInt
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * 3.7.0 – Musik-Extras: Schlaf-Timer, Ausblenden zwischen Liedern, Hör-Statistik (für die
 * intelligenten Listen) und Favoriten. Alles bleibt lokal auf dem Gerät.
 */

/** Schlaf-Timer: nach X Minuten oder am Ende des Liedes leise ausblenden und anhalten. */
object NjSleep {
    /** Ende als Uhrzeit (ms), 0 = aus. */
    val endAt = MutableStateFlow(0L)

    /** Am Ende des aktuellen Liedes anhalten. */
    val endOfTrack = MutableStateFlow(false)

    const val FADE_MS = 12_000L

    fun start(minutes: Int, now: Long = System.currentTimeMillis()) {
        endOfTrack.value = false
        endAt.value = now + minutes * 60_000L
    }

    fun startEndOfTrack() {
        endAt.value = 0
        endOfTrack.value = true
    }

    fun cancel() {
        endAt.value = 0
        endOfTrack.value = false
    }

    val active get() = endAt.value > 0 || endOfTrack.value

    /** Lautstärke-Faktor 0…1 für die letzten Sekunden; null = Zeit abgelaufen → anhalten. */
    fun factor(now: Long = System.currentTimeMillis()): Float? {
        val end = endAt.value
        if (end <= 0) return 1f
        val left = end - now
        if (left <= 0) return null
        return if (left >= FADE_MS) 1f else (left.toFloat() / FADE_MS).coerceIn(0f, 1f)
    }

    /** Restzeit in Minuten (aufgerundet) für die Anzeige. */
    fun minutesLeft(now: Long = System.currentTimeMillis()): Int {
        val end = endAt.value
        if (end <= 0) return 0
        return (((end - now).coerceAtLeast(0) + 59_999) / 60_000).toInt()
    }
}

/** Sanfter Übergang: Ende des Liedes ausblenden, Anfang des nächsten einblenden. */
object NjFade {
    private const val PREF = "nj_music_fade"
    val choices = listOf(0, 3, 6, 10)
    const val MAX = 12
    val seconds = MutableStateFlow(runCatching { PREF.getInt(0) }.getOrDefault(0))

    fun set(sec: Int) {
        seconds.value = sec
        runCatching { PREF.updateInt(sec) }
    }

    /** Lautstärke-Faktor an Stelle [pos] eines Liedes der Länge [dur]. */
    fun factor(pos: Long, dur: Long, sec: Int = seconds.value, fadeIn: Boolean = true, fadeOut: Boolean = true): Float {
        if (sec <= 0 || dur <= 0 || dur < sec * 4000L) return 1f
        val f = sec * 1000f
        val fadeIn = if (fadeIn) (pos / f).coerceIn(0f, 1f) else 1f
        val fadeOut = if (fadeOut) ((dur - pos) / f).coerceIn(0f, 1f) else 1f
        // weiche Kurve statt linear
        val v = minOf(fadeIn, fadeOut)
        return (v * v * (3 - 2 * v)).coerceIn(0.02f, 1f)
    }
}

@Serializable data class NjPlay(val count: Int = 0, val last: Long = 0, val first: Long = 0)

/** Wie oft und wann ein Lied gehört wurde (zählt ab 30 Sekunden Hören). */
object NjPlays {
    private val json = Json { ignoreUnknownKeys = true }
    @Volatile private var map: Map<String, NjPlay>? = null

    /** Wird nach jedem Zählen erhöht – damit die Listen sich neu berechnen. */
    val version = MutableStateFlow(0)

    const val COUNT_AFTER_MS = 30_000L

    private fun file() = File(App.context.filesDir, "nj_plays.json")

    @Synchronized
    fun all(): Map<String, NjPlay> {
        map?.let { return it }
        val m = runCatching { json.decodeFromString<Map<String, NjPlay>>(file().readText()) }.getOrDefault(emptyMap())
        map = m
        return m
    }

    @Synchronized
    fun record(path: String, now: Long = System.currentTimeMillis()) {
        val m = all().toMutableMap()
        val p = m[path] ?: NjPlay(first = now)
        m[path] = p.copy(count = p.count + 1, last = now)
        // nicht endlos wachsen: gelöschte Dateien entfernen (nur gelegentlich prüfen)
        if (m.size > 300) m.keys.filter { !NjLibrary.exists(it) }.forEach { m.remove(it) }
        map = m
        version.value++
        runCatching { file().writeText(json.encodeToString<Map<String, NjPlay>>(m.toMap())) }
    }

    /** 4.0: Statistik aus einer Sicherung übernehmen (jeweils der größere Wert). */
    @Synchronized
    fun merge(incoming: Map<String, NjPlay>) {
        val m = all().toMutableMap()
        incoming.forEach { (k, v) ->
            val o = m[k]
            m[k] =
                if (o == null) v
                else NjPlay(maxOf(o.count, v.count), maxOf(o.last, v.last), listOf(o.first, v.first).filter { it > 0 }.minOrNull() ?: 0)
        }
        map = m
        version.value++
        runCatching { file().writeText(json.encodeToString<Map<String, NjPlay>>(m.toMap())) }
    }

    internal fun setForTest(m: Map<String, NjPlay>) {
        map = m
        version.value++
    }
}

/** Lieblingslieder = feste Liste „fav“ unter den eigenen Listen (erscheint auch in Android Auto). */
object NjFavSongs {
    const val ID = "fav"

    fun isFav(path: String) = NjPlaylists.get(ID)?.paths?.contains(path) == true

    /** @return true, wenn das Lied jetzt Favorit ist. */
    fun toggle(path: String): Boolean {
        val pl = NjPlaylists.get(ID) ?: NjPlaylists.createWithId(ID, App.context.getString(com.junkfood.seal.R.string.nj_favorites))
        return if (path in pl.paths) {
            NjPlaylists.remove(ID, path)
            false
        } else {
            NjPlaylists.add(ID, listOf(path))
            true
        }
    }
}

/** Intelligente Listen: aus Hör-Statistik und Download-Datum, automatisch aktuell. */
object NjSmart {
    enum class Kind(val id: String) { MOST("__smart_most__"), NEW("__smart_new__"), FORGOTTEN("__smart_old__") }

    const val LIMIT = 50
    private const val DAY = 86_400_000L

    fun kind(id: String) = Kind.entries.firstOrNull { it.id == id }

    /** [library] neueste zuerst (wie NjLibrary.audio). */
    fun tracks(kind: Kind, library: List<NjTrack>, plays: Map<String, NjPlay> = NjPlays.all(), now: Long = System.currentTimeMillis()): List<NjTrack> =
        when (kind) {
            Kind.MOST ->
                library.filter { (plays[it.path]?.count ?: 0) >= 2 }
                    .sortedWith(compareByDescending<NjTrack> { plays[it.path]!!.count }.thenByDescending { plays[it.path]!!.last })
                    .take(LIMIT)
            Kind.NEW -> library.take(LIMIT)
            // gehört, aber seit 30 Tagen nicht mehr – oder nie gehört und nicht ganz neu
            Kind.FORGOTTEN ->
                library.drop(10)
                    .filter { t -> plays[t.path]?.let { now - it.last > 30 * DAY } ?: true }
                    .sortedBy { plays[it.path]?.last ?: 0L }
                    .take(LIMIT)
        }
}

/** Album eines Titels (für lückenloses Abspielen ohne Überblenden). */
object NjAlbum {
    private val cache = java.util.concurrent.ConcurrentHashMap<String, String>()

    fun of(path: String): String =
        cache.getOrPut(path) {
            if (NjStream.isStream(path)) return@getOrPut ""
            runCatching {
                    val r = android.media.MediaMetadataRetriever()
                    try {
                        if (path.startsWith("content://")) r.setDataSource(App.context, android.net.Uri.parse(path)) else r.setDataSource(path)
                        r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_ALBUM).orEmpty()
                    } finally {
                        r.release()
                    }
                }
                .getOrDefault("")
        }

    fun same(a: String?, b: String?) = !a.isNullOrBlank() && !b.isNullOrBlank() && a.trim().equals(b.trim(), ignoreCase = true)
}
