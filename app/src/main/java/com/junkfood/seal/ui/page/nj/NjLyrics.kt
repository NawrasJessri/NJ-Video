package com.junkfood.seal.ui.page.nj

import com.junkfood.seal.App
import java.io.File
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * 3.6.0 – Liedtexte (Entwurf 1أ + Karaoke ج): zuerst eine .lrc-Datei neben dem Lied, dann der
 * Zwischenspeicher, dann die freie Datenbank LRCLIB (lrclib.net, ohne Konto/Schlüssel).
 */
object NjLyrics {
    data class Line(val t: Long, val text: String)

    data class Lyrics(val lines: List<Line>, val synced: Boolean) {
        /** Index der aktuellen Zeile (-1 = vor der ersten Zeile). */
        fun indexAt(ms: Long): Int {
            if (!synced || lines.isEmpty()) return -1
            var lo = 0
            var hi = lines.size - 1
            var ans = -1
            while (lo <= hi) {
                val mid = (lo + hi) / 2
                if (lines[mid].t <= ms + 250) {
                    ans = mid
                    lo = mid + 1
                } else hi = mid - 1
            }
            return ans
        }

        /** Fortschritt 0..1 innerhalb der Zeile (für das Karaoke-Füllen). */
        fun progressAt(ms: Long, index: Int): Float {
            val cur = lines.getOrNull(index) ?: return 0f
            val end = lines.getOrNull(index + 1)?.t ?: (cur.t + 4000)
            val len = (end - cur.t).coerceIn(800, 9000)
            // Zeile füllt sich in ~85 % der Zeit bis zur nächsten Zeile
            return ((ms - cur.t).toFloat() / (len * .85f)).coerceIn(0f, 1f)
        }
    }

    private val client by lazy {
        OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS).readTimeout(12, TimeUnit.SECONDS).build()
    }
    private val json = Json { ignoreUnknownKeys = true }
    private const val API = "https://lrclib.net/api"
    private const val UA = "NJ Video (https://github.com/NawrasJessri/NJ-Video)"
    private const val NONE = "#none"

    private fun cacheDir() = File(App.context.filesDir, "lyrics").apply { mkdirs() }

    private fun cacheFile(path: String): File {
        val md = MessageDigest.getInstance("MD5").digest(path.toByteArray())
        return File(cacheDir(), md.joinToString("") { "%02x".format(it) } + ".lrc")
    }

    /** Liest LRC („[mm:ss.xx] Text“) bzw. reinen Text. */
    fun parse(text: String): Lyrics? {
        if (text.isBlank()) return null
        val stamp = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
        val out = mutableListOf<Line>()
        var anyStamp = false
        text.lineSequence().forEach { raw ->
            val stamps = stamp.findAll(raw).toList()
            if (stamps.isEmpty()) return@forEach
            anyStamp = true
            val body = raw.substring(stamps.last().range.last + 1).replace(Regex("""<\d{1,3}:\d{1,2}(?:[.:]\d{1,3})?>"""), "").trim()
            stamps.forEach { m ->
                val min = m.groupValues[1].toLong()
                val sec = m.groupValues[2].toLong()
                val frac = m.groupValues[3]
                val ms = when (frac.length) {
                    0 -> 0L
                    1 -> frac.toLong() * 100
                    2 -> frac.toLong() * 10
                    else -> frac.take(3).toLong()
                }
                out += Line(min * 60_000 + sec * 1000 + ms, body)
            }
        }
        if (anyStamp) {
            val lines = out.sortedBy { it.t }.filterIndexed { i, l -> l.text.isNotEmpty() || i == 0 }
            return if (lines.any { it.text.isNotEmpty() }) Lyrics(lines.map { if (it.text.isEmpty()) it.copy(text = "♪") else it }, true) else null
        }
        val plain = text.lineSequence().map { it.trim() }.filter { !it.startsWith("[") }.toList()
        return if (plain.any { it.isNotEmpty() }) Lyrics(plain.map { Line(0, it) }, false) else null
    }

    /** Nur Zwischenspeicher/Datei – ohne Netz. */
    fun cached(path: String): Lyrics? {
        sidecar(path)?.let { return it }
        val f = cacheFile(path)
        if (!f.exists()) return null
        val t = f.readText()
        return if (t.startsWith(NONE)) null else parse(t)
    }

    private fun sidecar(path: String): Lyrics? {
        if (path.startsWith("content://")) return null
        val f = File(path.substringBeforeLast('.') + ".lrc")
        return if (f.exists()) runCatching { parse(f.readText()) }.getOrNull() else null
    }

    /** Wurde schon (erfolglos) gesucht? Dann nicht bei jedem Öffnen erneut anfragen (7 Tage). */
    private fun recentlyMissed(path: String): Boolean {
        val f = cacheFile(path)
        return f.exists() && f.readText().startsWith(NONE) && System.currentTimeMillis() - f.lastModified() < 7L * 24 * 3600_000
    }

    /**
     * Lädt den Liedtext. [force] = erneut im Netz suchen (Knopf „Erneut suchen“).
     *
     * @return null, wenn nichts gefunden wurde
     */
    fun load(path: String, title: String, artist: String, durationMs: Long, network: Boolean, force: Boolean = false): Lyrics? {
        if (!force) {
            cached(path)?.let { return it }
            if (!network || recentlyMissed(path)) return null
        }
        val text = runCatching { fetch(title, artist, durationMs) }.getOrNull()
        val f = cacheFile(path)
        if (text.isNullOrBlank()) {
            runCatching { f.writeText(NONE) }
            return null
        }
        runCatching { f.writeText(text) }
        return parse(text)
    }

    /** Eigener Text (z. B. eingefügt) speichern. */
    fun save(path: String, text: String) = runCatching { cacheFile(path).writeText(text) }

    private fun clean(s: String) =
        s.replace(Regex(NjSmartDl.TITLE_NOISE), "")
            .replace(Regex("""(?i)\s*[\(\[](feat|ft)\.?[^\)\]]*[\)\]]"""), "")
            .replace(Regex("""\s*\|.*$"""), "")
            .trim()

    private fun get(url: String): JsonElement? {
        val req = Request.Builder().url(url).header("User-Agent", UA).build()
        client.newCall(req).execute().use { r ->
            if (!r.isSuccessful) return null
            return json.parseToJsonElement(r.body.string())
        }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun JsonObject.str(k: String): String? =
        this[k]?.takeIf { it !is JsonNull }?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }

    fun fetch(rawTitle: String, rawArtist: String, durationMs: Long): String? {
        val title = clean(rawTitle)
        val artist = clean(rawArtist)
        val sec = durationMs / 1000
        // 1) genaue Anfrage
        if (artist.isNotBlank() && title.isNotBlank()) {
            val url = "$API/get?track_name=${enc(title)}&artist_name=${enc(artist)}" + if (sec > 0) "&duration=$sec" else ""
            (runCatching { get(url) }.getOrNull() as? JsonObject)?.let { o ->
                (o.str("syncedLyrics") ?: o.str("plainLyrics"))?.let { return it }
            }
        }
        // 2) Suche – bevorzugt synchronisierte Texte mit passender Länge
        val q = listOf(artist, title).filter { it.isNotBlank() }.joinToString(" ")
        val arr = runCatching { get("$API/search?q=${enc(q)}") }.getOrNull() as? JsonArray ?: return null
        val hits = arr.mapNotNull { it as? JsonObject }
        fun durOk(o: JsonObject): Boolean {
            val d = o["duration"]?.jsonPrimitive?.doubleOrNull ?: return true
            return sec <= 0 || kotlin.math.abs(d - sec) <= 6
        }
        hits.firstOrNull { durOk(it) && it.str("syncedLyrics") != null }?.let { return it.str("syncedLyrics") }
        hits.firstOrNull { it.str("syncedLyrics") != null && sec <= 0 }?.let { return it.str("syncedLyrics") }
        hits.firstOrNull { durOk(it) && it.str("plainLyrics") != null }?.let { return it.str("plainLyrics") }
        return null
    }
}
