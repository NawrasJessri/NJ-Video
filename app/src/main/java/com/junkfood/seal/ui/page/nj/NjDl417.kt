package com.junkfood.seal.ui.page.nj

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.junkfood.seal.R
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.ToastUtil
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * 4.17.0: Text des Beitrags (Beschreibung + Hashtags) wird beim Download neben der Datei gemerkt
 * (filesDir/nj_captions/<md5(Pfad)>.json) – Anzeige über „📝 النص“ in ملفاتي (Entwurf „ب“).
 */
object NjCaption {
    data class Cap(
        val text: String,
        val tags: List<String>,
        val author: String,
        val handle: String,
        val site: String,
        val url: String,
    )

    private const val AUTO = "nj_cap_autocopy"
    private val tagRx = Regex("""#[\p{L}\p{N}_]+""")

    fun autoCopy(): Boolean = runCatching { AUTO.getBoolean(false) }.getOrDefault(false)

    fun setAutoCopy(on: Boolean) {
        runCatching { AUTO.updateBoolean(on) }
    }

    private fun md5(s: String): String =
        MessageDigest.getInstance("MD5").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    private fun file(context: Context, path: String): File =
        File(File(context.filesDir, "nj_captions").apply { mkdirs() }, md5(path) + ".json")

    /** Hashtags aus dem Text; sonst die Schlagwörter der Seite (YouTube) als #Wort. */
    fun hashtags(text: String?, tags: List<String>?): List<String> {
        val inText = tagRx.findAll(text.orEmpty()).map { it.value }.distinct().toList()
        if (inText.isNotEmpty()) return inText.take(30)
        return tags.orEmpty()
            .map { "#" + it.trim().replace(Regex("""[\s\-]+"""), "_").trimStart('#') }
            .filter { it.length > 1 && tagRx.matches(it) }
            .distinct()
            .take(15)
    }

    /** Text ohne Hashtags (für „النص فقط“). */
    fun body(cap: Cap): String =
        cap.text.replace(tagRx, "").lines().joinToString("\n") { it.trimEnd() }.replace(Regex("""\n{3,}"""), "\n\n").trim()

    /** Alles: Text + fehlende Hashtags. */
    fun all(cap: Cap): String {
        val missing = cap.tags.filter { !cap.text.contains(it) }
        return listOf(cap.text.trim(), missing.joinToString(" ")).filter { it.isNotBlank() }.joinToString("\n\n")
    }

    fun who(cap: Cap): String = cap.handle.ifBlank { cap.author }

    fun save(
        context: Context,
        path: String,
        description: String?,
        tags: List<String>?,
        author: String?,
        handle: String?,
        site: String?,
        url: String?,
    ) {
        val text = description.orEmpty().trim().take(6000)
        val hs = hashtags(text, tags)
        if (text.isBlank() && hs.isEmpty()) return
        runCatching {
            val o = JSONObject()
                .put("text", text)
                .put("tags", JSONArray(hs))
                .put("author", author.orEmpty().takeIf { it != "null" }.orEmpty())
                .put("handle", handle.orEmpty())
                .put("site", site.orEmpty())
                .put("url", url.orEmpty())
            file(context, path).writeText(o.toString())
        }
    }

    fun get(context: Context, path: String): Cap? =
        runCatching {
            val f = file(context, path)
            if (!f.exists()) return null
            val o = JSONObject(f.readText())
            val a = o.optJSONArray("tags") ?: JSONArray()
            Cap(
                o.optString("text"),
                (0 until a.length()).map { a.getString(it) },
                o.optString("author"),
                o.optString("handle"),
                o.optString("site"),
                o.optString("url"),
            )
        }.getOrNull()

    fun has(context: Context, path: String): Boolean = runCatching { file(context, path).exists() }.getOrDefault(false)

    fun remove(context: Context, path: String) {
        runCatching { file(context, path).delete() }
    }

    /** Handle aus yt-dlp-Feldern: Kanalname ohne Leerzeichen (Instagram/TikTok) als @name. */
    fun handleOf(channel: String?, uploaderId: String?, uploader: String?): String {
        val c = channel?.trim().orEmpty()
        if (c.isNotEmpty() && !c.contains(' ') && c != "null") return "@" + c.removePrefix("@")
        val u = uploaderId?.trim().orEmpty()
        if (u.isNotEmpty() && u != "null" && !u.all { it.isDigit() } && !u.startsWith("UC")) return "@" + u.removePrefix("@")
        return uploader?.takeIf { it.isNotBlank() && it != "null" }.orEmpty()
    }

    /** Aus DownloadUtil nach jedem fertigen Download. */
    fun afterDownload(
        context: Context,
        paths: List<String>,
        description: String?,
        tags: List<String>?,
        uploader: String?,
        channel: String?,
        uploaderId: String?,
        site: String?,
        url: String?,
    ) {
        val handle = handleOf(channel, uploaderId, uploader)
        paths.forEach { save(context, it, description, tags, uploader ?: channel, handle, site, url) }
        if (!autoCopy()) return
        val cap = paths.firstNotNullOfOrNull { get(context, it) } ?: return
        Handler(Looper.getMainLooper()).post { copy(context, all(cap), toast = true) }
    }

    fun copy(context: Context, text: String, toast: Boolean = true) {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("NJ Video", text))
            if (toast) ToastUtil.makeToast(R.string.nj_cap_copied)
        }
    }
}

/** 4.17.0: Einstellungen des Video-Players (Stille überspringen, Werbung überspringen). */
object NjPlayPrefs {
    private const val SILENCE = "nj_skip_silence"
    private const val SB = "nj_sb_auto"

    fun skipSilence(): Boolean = runCatching { SILENCE.getBoolean(false) }.getOrDefault(false)

    fun setSkipSilence(on: Boolean) {
        runCatching { SILENCE.updateBoolean(on) }
    }

    fun sponsorAuto(): Boolean = runCatching { SB.getBoolean(true) }.getOrDefault(true)

    fun setSponsorAuto(on: Boolean) {
        runCatching { SB.updateBoolean(on) }
    }
}

/**
 * 4.17.0: Werbeabschnitte in YouTube-Videos über die freie SponsorBlock-Datenbank (ohne Konto, ohne Schlüssel).
 * Abfrage nur mit den ersten 4 Zeichen des SHA-256 der Video-ID (k-Anonymität), passende ID wird lokal gewählt.
 */
object NjSponsor {
    data class Seg(val start: Long, val end: Long, val videoDuration: Long, val category: String)

    private val idRx = Regex("""(?:[?&]v=|youtu\.be/|/shorts/|/embed/|/live/)([A-Za-z0-9_-]{11})""")
    private val cache = HashMap<String, List<Seg>>()
    const val CATEGORIES = """["sponsor","selfpromo","interaction"]"""

    fun videoId(url: String?): String? {
        val u = url ?: return null
        if (!u.contains("youtu")) return null
        return idRx.find(u)?.groupValues?.get(1)
    }

    fun prefix(id: String): String =
        MessageDigest.getInstance("SHA-256").digest(id.toByteArray()).joinToString("") { "%02x".format(it) }.take(4)

    fun parse(json: String, id: String): List<Seg> =
        runCatching {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val v = arr.getJSONObject(i)
                if (v.optString("videoID") != id) continue
                val segs = v.optJSONArray("segments") ?: return emptyList()
                return (0 until segs.length()).mapNotNull { j ->
                    val s = segs.getJSONObject(j)
                    if (s.optString("actionType", "skip") != "skip") return@mapNotNull null
                    val se = s.optJSONArray("segment") ?: return@mapNotNull null
                    val a = (se.optDouble(0) * 1000).toLong()
                    val b = (se.optDouble(1) * 1000).toLong()
                    if (b - a < 1000) null else Seg(a, b, (s.optDouble("videoDuration", 0.0) * 1000).toLong(), s.optString("category"))
                }.sortedBy { it.start }
            }
            emptyList<Seg>()
        }.getOrDefault(emptyList())

    /** Nur wenn die Datei so lang ist wie das Original (sonst wurde geschnitten – Zeiten stimmen nicht). */
    fun usable(segs: List<Seg>, durationMs: Long): List<Seg> {
        if (durationMs <= 0) return emptyList()
        return segs.filter { s ->
            s.end <= durationMs + 1500 && (s.videoDuration <= 0 || kotlin.math.abs(s.videoDuration - durationMs) <= 2500)
        }
    }

    suspend fun fetch(id: String, categories: String = CATEGORIES): List<Seg> =
        cache[id + categories] ?: withContext(Dispatchers.IO) {
            runCatching {
                val q = URLEncoder.encode(categories, "UTF-8")
                val c = URL("https://sponsor.ajay.app/api/skipSegments/${prefix(id)}?categories=$q").openConnection() as HttpURLConnection
                c.connectTimeout = 6000
                c.readTimeout = 6000
                c.setRequestProperty("User-Agent", "NJVideo")
                val code = c.responseCode
                val list = if (code == 200) parse(c.inputStream.bufferedReader().readText(), id) else emptyList()
                c.disconnect()
                if (code == 200 || code == 404) cache[id + categories] = list
                list
            }.getOrDefault(emptyList())
        }

    /** Abschnitt, in dem die Wiedergabe gerade steht (und der noch nicht übersprungen wurde). */
    fun hit(segs: List<Seg>, pos: Long, done: Set<Long>): Seg? =
        segs.firstOrNull { pos >= it.start && pos < it.end - 400 && it.start !in done }
}

/** 4.17.0: Schnelle Webseiten im eigenen Browser (Entwurf „أ“: 4×2-Raster, letzter Platz = eigene Seite / „＋“). */
object NjSites {
    data class Site(val name: String, val url: String, val glyph: String, val color: Long)

    val defaults =
        listOf(
            Site("YouTube", "https://m.youtube.com", "▶", 0xFFE62117),
            Site("Facebook", "https://m.facebook.com", "f", 0xFF1877F2),
            Site("Instagram", "https://www.instagram.com", "◎", 0xFFDD2A7B),
            Site("TikTok", "https://www.tiktok.com", "♪", 0xFF111111),
            Site("X", "https://x.com", "X", 0xFF000000),
            Site("Vimeo", "https://vimeo.com", "v", 0xFF1AB7EA),
            Site("Reddit", "https://www.reddit.com", "r", 0xFFFF4500),
        )

    private fun prefs(context: Context) = context.getSharedPreferences("nj_sites", Context.MODE_PRIVATE)

    fun host(url: String): String =
        runCatching { java.net.URI(url).host.orEmpty().removePrefix("www.").removePrefix("m.") }.getOrDefault("")

    fun custom(context: Context): Site? {
        val u = prefs(context).getString("custom", null)?.takeIf { it.startsWith("http") } ?: return null
        val h = host(u)
        val name = h.substringBefore('.').replaceFirstChar { it.uppercase() }.ifBlank { h }
        return Site(name, u, name.take(1).uppercase(), 0xFF13284A)
    }

    fun setCustom(context: Context, url: String?) {
        prefs(context).edit().apply { if (url == null) remove("custom") else putString("custom", url) }.apply()
    }

    fun recent(context: Context): List<String> =
        prefs(context).getString("recent", "").orEmpty().split('\n').filter { it.startsWith("http") }

    fun remember(context: Context, url: String) {
        if (!url.startsWith("http")) return
        val h = host(url)
        val list = (listOf(url) + recent(context).filter { host(it) != h }).take(4)
        prefs(context).edit().putString("recent", list.joinToString("\n")).apply()
    }

    fun clearRecent(context: Context) {
        prefs(context).edit().remove("recent").apply()
    }

    /** Eingabe → Adresse: Link bleibt Link, „seite.de“ bekommt https, sonst Suche. */
    fun toUrl(input: String): String {
        val t = input.trim()
        if (t.startsWith("http://") || t.startsWith("https://")) return t
        if (!t.contains(' ') && Regex("""^[\w-]+(\.[\w-]+)+(/.*)?$""").matches(t)) return "https://$t"
        return "https://duckduckgo.com/?q=" + URLEncoder.encode(t, "UTF-8")
    }
}
