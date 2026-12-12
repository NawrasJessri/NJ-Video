package com.junkfood.seal.ui.page.nj

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassPrimaryButton
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.DownloadUtil
import java.text.Normalizer
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * 3.6.0 – „طابِق ونزّل“ (Entwurf 3أ, Listen 3ج): Titel/Künstler aus öffentlichen Seiten von Spotify,
 * Anghami, Apple Music, Deezer … lesen und die passende, öffentlich verfügbare Version auf YouTube
 * finden. Es wird kein Schutz umgangen – geladen wird nur die öffentliche YouTube-Version.
 */
object NjMatch {
    data class Song(val title: String, val artist: String, val durationMs: Long = 0, val cover: String? = null)

    data class Source(
        val service: String,
        val name: String,
        val owner: String,
        val cover: String?,
        val songs: List<Song>,
        val isList: Boolean,
    )

    data class Candidate(val hit: NjSearch.Hit, val score: Int)

    private val services =
        listOf(
            "spotify." to "Spotify",
            "spotify.link" to "Spotify",
            "anghami.com" to "Anghami",
            "music.apple.com" to "Apple Music",
            "deezer.com" to "Deezer",
            "deezer.page.link" to "Deezer",
            "tidal.com" to "TIDAL",
            "music.amazon." to "Amazon Music",
            "shazam.com" to "Shazam",
        )

    fun service(url: String): String? {
        val u = url.lowercase()
        return services.firstOrNull { (h, _) -> u.contains(h) }?.second
    }

    fun isMatchLink(url: String) = service(url) != null

    private val client by lazy {
        OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).followRedirects(true).build()
    }
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private const val UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"

    /** Vorschau-Abrufer bekommen bei vielen Musikdiensten fertige Seiten-Angaben (og:, JSON-LD) statt einer leeren App-Seite. */
    private const val PREVIEW_UA = "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)"

    private fun get(url: String, ua: String = UA): Pair<String, String>? {
        val req = Request.Builder().url(url).header("User-Agent", ua).header("Accept-Language", "ar,en;q=0.8,de;q=0.6").build()
        client.newCall(req).execute().use { r ->
            if (!r.isSuccessful) return null
            return r.request.url.toString() to r.body.string()
        }
    }

    /** Liest die Seite des Musikdienstes (blockierend – auf IO aufrufen). */
    fun resolve(url: String): Source? {
        val service = service(url) ?: return null
        return runCatching {
                when (service) {
                    "Spotify" -> spotify(url)
                    "Deezer" -> deezer(url)
                    else -> null
                } ?: generic(url, service)
            }
            .getOrNull()
    }

    // ---------- Spotify (öffentliche Einbett-Seite) ----------
    private val spotifyRe = Regex("""open\.spotify\.com/(?:intl-[a-zA-Z-]+/)?(?:embed/)?(track|album|playlist)/([A-Za-z0-9]+)""")

    private fun spotify(url: String): Source? {
        var m = spotifyRe.find(url)
        if (m == null) m = get(url)?.first?.let { spotifyRe.find(it) } ?: return null
        val (type, id) = m.destructured
        val html = get("https://open.spotify.com/embed/$type/$id")?.second ?: return null
        val data = Regex("""<script id="__NEXT_DATA__"[^>]*>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL).find(html)?.groupValues?.get(1)
        val root = data?.let { runCatching { json.parseToJsonElement(it) }.getOrNull() }
        val entity = root?.let { (path(it, "props", "pageProps", "state", "data", "entity") as? JsonObject) ?: findObj(it) { o -> o.containsKey("trackList") || (o.containsKey("artists") && o.containsKey("duration")) } }
        if (entity != null) {
            val cover = coverOf(entity)
            val name = entity.s("name") ?: entity.s("title").orEmpty()
            if (type == "track") {
                val artists = (entity["artists"] as? JsonArray)?.mapNotNull { (it as? JsonObject)?.s("name") }.orEmpty()
                val dur = msOf(entity["duration"])
                return Source("Spotify", name, artists.joinToString(", "), cover, listOf(Song(name, artists.joinToString(", "), dur, cover)), false)
            }
            val tracks =
                (entity["trackList"] as? JsonArray)?.mapNotNull { e ->
                    val o = e as? JsonObject ?: return@mapNotNull null
                    val t = o.s("title") ?: o.s("name") ?: return@mapNotNull null
                    Song(t, o.s("subtitle").orEmpty(), msOf(o["duration"]))
                }.orEmpty()
            if (tracks.isNotEmpty()) return Source("Spotify", name, entity.s("subtitle").orEmpty(), cover, tracks, true)
        }
        // Rückfall: Titel aus der Seiten-Vorschau
        return null
    }

    private fun coverOf(o: JsonObject): String? {
        (path(o, "coverArt", "sources") as? JsonArray)?.mapNotNull { (it as? JsonObject)?.s("url") }?.firstOrNull()?.let { return it }
        (path(o, "visualIdentity", "image") as? JsonArray)?.mapNotNull { (it as? JsonObject)?.s("url") }?.lastOrNull()?.let { return it }
        return null
    }

    // ---------- Deezer (offene API) ----------
    private val deezerRe = Regex("""deezer\.com/(?:[a-z]{2}/)?(track|album|playlist)/(\d+)""")

    private fun deezer(url: String): Source? {
        var m = deezerRe.find(url)
        if (m == null) m = get(url)?.first?.let { deezerRe.find(it) } ?: return null
        val (type, id) = m.destructured
        val o = get("https://api.deezer.com/$type/$id")?.second?.let { json.parseToJsonElement(it) as? JsonObject } ?: return null
        if (type == "track") {
            val artist = (o["artist"] as? JsonObject)?.s("name").orEmpty()
            val cover = (o["album"] as? JsonObject)?.s("cover_xl") ?: (o["album"] as? JsonObject)?.s("cover_medium")
            val t = o.s("title").orEmpty()
            return Source("Deezer", t, artist, cover, listOf(Song(t, artist, (o["duration"] as? JsonPrimitive)?.longOrNull?.times(1000) ?: 0, cover)), false)
        }
        val cover = o.s("cover_xl") ?: o.s("picture_xl") ?: o.s("cover_medium") ?: o.s("picture_medium")
        val listArtist = (o["artist"] as? JsonObject)?.s("name") ?: (o["creator"] as? JsonObject)?.s("name")
        val songs =
            ((o["tracks"] as? JsonObject)?.get("data") as? JsonArray)?.mapNotNull { e ->
                val t = e as? JsonObject ?: return@mapNotNull null
                Song(t.s("title") ?: return@mapNotNull null, (t["artist"] as? JsonObject)?.s("name") ?: listArtist.orEmpty(), (t["duration"] as? JsonPrimitive)?.longOrNull?.times(1000) ?: 0)
            }.orEmpty()
        return Source("Deezer", o.s("title").orEmpty(), listArtist.orEmpty(), cover, songs, true).takeIf { songs.isNotEmpty() }
    }

    // ---------- Anghami, Apple Music, TIDAL … (schema.org JSON-LD bzw. og:-Angaben) ----------
    private fun generic(url: String, service: String): Source? {
        var listHint: Source? = null
        var finalUrl = url
        for (ua in listOf(UA, PREVIEW_UA)) {
            val page = runCatching { get(url, ua) }.getOrNull() ?: continue
            finalUrl = page.first
            val found = genericFrom(page.second, service, trackId(url))
            if (found != null && found.isList) return found
            if (!isListPage(page.first, page.second, found?.name)) {
                if (found != null) return found
                continue
            }
            // Link auf eine Wiedergabeliste/ein Album: die Lieder darin zählen, nicht der Name der Liste (4.1.2)
            listFrom(page.second, service, found)?.let { return it }
            if (listHint == null) listHint = (found ?: Source(service, "", "", meta(page.second, "og:image"), emptyList(), true))
        }
        if (service == "Anghami") anghamiApi(finalUrl, listHint)?.let { return it }
        // Lieder nicht lesbar → leere Liste statt einer Suche nach dem Listennamen
        return listHint?.let { it.copy(name = cleanName(it.name), songs = emptyList(), isList = true) }
    }

    private val listUrlRe = Regex("""/(?:playlist|album|albums|playlists|mix)/""", RegexOption.IGNORE_CASE)
    private val listWordRe = Regex("""(?<![\p{L}\p{N}])(?:playlist|album|قائمة تشغيل|قائمة|ألبوم|البوم|Wiedergabeliste)(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)

    /** Erkennt Seiten von Wiedergabelisten/Alben (Adresse, og:type oder Titel). */
    fun isListPage(finalUrl: String, html: String, title: String?): Boolean {
        if (Regex("""[?&]i=\d+""").containsMatchIn(finalUrl)) return false
        if (listUrlRe.containsMatchIn(finalUrl)) return true
        val type = meta(html, "og:type").orEmpty().lowercase()
        if (type.contains("playlist") || type.contains("album")) return true
        val t = title ?: meta(html, "og:title").orEmpty()
        return listWordRe.containsMatchIn(t)
    }

    /** „أغاني إيطاليا 2026 playlist | Play“ → „أغاني إيطاليا 2026“. */
    fun cleanName(raw: String): String =
        raw.replace(serviceTail, "")
            .replace(Regex("""\s*\|\s*(?:Play|Listen|استمع|اسمع)(?:\s.*)?$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*[-–|]?\s*(?:playlist|album|قائمة تشغيل)\s*$""", RegexOption.IGNORE_CASE), "")
            .trim()

    /** Lieder einer Listen-Seite ohne schema.org-Liste: App-Zustand (JSON), Lied-Links oder music:song-Angaben. */
    fun listFrom(html: String, service: String, head: Source?): Source? {
        val name = cleanName(head?.name ?: meta(html, "og:title").orEmpty())
        val cover = head?.cover ?: meta(html, "og:image")
        val owner = head?.owner.orEmpty()
        fun src(songs: List<Song>) = Source(service, name, owner, cover, songs, true)
        songsFromState(html).takeIf { it.size >= 2 }?.let { return src(it) }
        songsFromLinks(html).takeIf { it.size >= 2 }?.let { return src(it) }
        val songUrls = Regex("""<meta[^>]+(?:property|name)=["']music:song["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .findAll(html).map { unescape(it.groupValues[1]) }.distinct().take(60).toList()
        if (songUrls.size >= 2) {
            val songs = songUrls.parallelStream().map { u ->
                runCatching { get(u, PREVIEW_UA)?.second?.let { genericFrom(it, service)?.songs?.firstOrNull() } }.getOrNull()
            }.collect(java.util.stream.Collectors.toList()).filterNotNull()
            if (songs.isNotEmpty()) return src(songs)
        }
        return null
    }

    /** Angular-/Next-Zustand der Seite (z. B. Anghami „serverApp-state“) nach Liedern durchsuchen. */
    fun songsFromState(html: String): List<Song> {
        val blocks = Regex("""<script[^>]+type=["']application/json["'][^>]*>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
            .findAll(html).map { it.groupValues[1] }.toList()
        var best = emptyList<Song>()
        for (b in blocks) {
            val txt = b.replace("&q;", "\"").replace("&s;", "'").replace("&l;", "<").replace("&g;", ">").replace("&a;", "&").trim()
            val root = runCatching { json.parseToJsonElement(txt) }.getOrNull() ?: continue
            val songs = songsIn(root)
            if (songs.size > best.size) best = songs
        }
        return best
    }

    /** Größte Liste lied-artiger Objekte (Titel + Künstler) in beliebigem JSON. */
    fun songsIn(root: JsonElement): List<Song> {
        var best = emptyList<Song>()
        fun visit(e: JsonElement) {
            when (e) {
                is JsonArray -> {
                    val songs = e.mapNotNull { (it as? JsonObject)?.let(::songOf) }.distinctBy { norm(it.title + " " + it.artist) }
                    if (songs.size >= 2 && songs.size * 2 >= e.size && songs.size > best.size) best = songs
                    e.forEach(::visit)
                }
                is JsonObject -> e.values.forEach(::visit)
                is JsonPrimitive -> {
                    // manche Seiten legen Antworten als JSON-Text ab
                    val c = e.contentOrNull ?: return
                    if (c.length > 40 && (c.startsWith("{") || c.startsWith("["))) runCatching { json.parseToJsonElement(c) }.getOrNull()?.let(::visit)
                }
            }
        }
        visit(root)
        return best
    }

    private fun songOf(o: JsonObject): Song? {
        val type = (o.s("type") ?: o.s("@type") ?: o.s("__typename")).orEmpty().lowercase()
        if (type.isNotEmpty() && type !in setOf("song", "track", "musicrecording", "audio")) return null
        val title = o.s("title") ?: o.s("name") ?: o.s("songTitle") ?: return null
        val artist = o.s("artist") ?: o.s("artistName") ?: o.s("artist_name") ?: o.s("singer")
            ?: (o["artist"] as? JsonObject)?.s("name")
            ?: (o["artists"] as? JsonArray)?.mapNotNull { (it as? JsonObject)?.s("name") ?: (it as? JsonPrimitive)?.contentOrNull }?.joinToString(", ")?.takeIf { it.isNotEmpty() }
            ?: artistOf(o).takeIf { it.isNotEmpty() }
            ?: return null
        val songish = type.isNotEmpty() || o.containsKey("duration") || o.containsKey("artistID") || o.containsKey("artist_id") ||
            o.containsKey("album") || o.containsKey("albumID") || o.containsKey("isrc")
        if (!songish) return null
        val d = (o["duration"] as? JsonPrimitive)?.contentOrNull
        val ms = d?.toDoubleOrNull()?.let { if (it > 10_000) it.toLong() else (it * 1000).toLong() } ?: iso(d)
        return Song(title.trim(), artist.trim(), ms)
    }

    /** Lied-Links im HTML (…/song/123 mit folgendem …/artist/…-Link). */
    fun songsFromLinks(html: String): List<Song> {
        val a = Regex("""<a\b[^>]*href=["']([^"']*)["'][^>]*>(.*?)</a>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val out = LinkedHashMap<String, Pair<String, String>>()
        var lastSong: String? = null
        for (m in a.findAll(html)) {
            val href = m.groupValues[1]
            val text = unescape(m.groupValues[2].replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim())
            val songId = Regex("""/(?:song|track)s?/([A-Za-z0-9]+)""").find(href)?.groupValues?.get(1)
            when {
                songId != null && text.isNotEmpty() -> { if (songId !in out) out[songId] = text to ""; lastSong = songId }
                href.contains("/artist") && text.isNotEmpty() && lastSong != null -> {
                    val (t, ar) = out[lastSong]!!
                    if (ar.isEmpty()) out[lastSong!!] = t to text
                }
            }
        }
        return out.values.map { (t, ar) -> Song(t, ar) }
    }

    /** Anghami: öffentliche Web-Schnittstelle als letzter Versuch (ohne Anmeldung). */
    private fun anghamiApi(finalUrl: String, head: Source?): Source? {
        val m = Regex("""/(playlist|album)/(\d+)""").find(finalUrl) ?: return null
        val (kind, id) = m.destructured
        val api = "https://api.anghami.com/gateway.php?type=GET${kind}data&${kind}id=$id&output=jsonhtml&lang=ar"
        val body = runCatching { get(api)?.second }.getOrNull() ?: return null
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() ?: return null
        val songs = songsIn(root).takeIf { it.isNotEmpty() } ?: return null
        val o = root as? JsonObject
        val name = cleanName(head?.name?.takeIf { it.isNotBlank() } ?: o?.s("title") ?: o?.s("name").orEmpty())
        return Source("Anghami", name, head?.owner.orEmpty(), head?.cover ?: o?.s("coverArtImage"), songs, true)
    }

    /** Apple Music: einzelnes Lied innerhalb eines Albums (…/album/…?i=123). */
    fun trackId(url: String): String? = Regex("""[?&]i=(\d+)""").find(url)?.groupValues?.get(1)

    private val serviceTail =
        Regex("""(?:\s*[|–—-]\s*|\s+(?:on|auf|على|في)\s+)(?:Anghami|أنغامي|انغامي|Apple\s*Music|TIDAL|Amazon\s*Music|Shazam|Spotify|Deezer)(?![\p{L}\p{N}]).*$""", RegexOption.IGNORE_CASE)

    /** „Lied by Künstler on Apple Music“, „استمع إلى … من …“ → Titel und Künstler. */
    fun splitTitle(raw: String): Pair<String, String> {
        val clean = raw.replace(serviceTail, "")
            .replace(Regex("""^(?:Listen to|استمع إلى|استمع الى|اسمع|Hör dir)\s+""", RegexOption.IGNORE_CASE), "")
            .trim()
        val single = Regex("""\s*[-–]\s*(?:Single|EP)$""", RegexOption.IGNORE_CASE)
        Regex("""^(.+?)\s+(?:by|von|من|لـ|للفنان|غناء)\s+(.+)$""", RegexOption.IGNORE_CASE).find(clean)?.let {
            return it.groupValues[1].replace(single, "").trim() to it.groupValues[2].trim()
        }
        return clean.replace(single, "").trim() to ""
    }

    fun genericFrom(html: String, service: String, pickId: String? = null): Source? {
        val blocks =
            Regex("""<script[^>]+type=["']application/ld\+json["'][^>]*>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
                .findAll(html)
                .mapNotNull { runCatching { json.parseToJsonElement(it.groupValues[1].trim()) }.getOrNull() }
                .toList()
        parseLd(blocks, service, pickId)?.let { return it }
        val title = meta(html, "og:title") ?: meta(html, "twitter:title") ?: meta(html, "apple:title")
            ?: Regex("""<title[^>]*>([^<]+)</title>""", RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1)?.let { unescape(it).trim() }
            ?: return null
        if (title.isBlank() || Regex("""^(Anghami|أنغامي|Apple Music|Spotify|Deezer|TIDAL)$""", RegexOption.IGNORE_CASE).matches(title.trim())) return null
        val cover = meta(html, "og:image")
        val musician = meta(html, "music:musician_description") ?: meta(html, "twitter:audio:artist_name")
        val dur = meta(html, "music:duration")?.toLongOrNull()?.times(1000) ?: 0
        val (t0, a0) = splitTitle(title)
        val (t, a) = if (musician != null) title.replace(serviceTail, "").trim() to musician else t0 to a0
        return Source(service, t, a, cover, listOf(Song(t, a, dur, cover)), false)
    }

    /** Wertet schema.org-Daten aus (MusicRecording, MusicAlbum, MusicPlaylist). */
    fun parseLd(blocks: List<JsonElement>, service: String, pickId: String? = null): Source? {
        val objs = blocks.flatMap { all(it) }
        // Apple Music: Link auf ein Lied im Album → nur dieses Lied
        if (pickId != null) {
            objs.firstOrNull { o -> o.s("url")?.let { u -> Regex("""[?&]i=$pickId(?!\d)""").containsMatchIn(u) } == true && o.s("name") != null }?.let { o ->
                val album = objs.firstOrNull { it.type().any { t -> t == "MusicAlbum" } }
                val n = o.s("name")!!
                val a = artistOf(o).ifEmpty { album?.let { artistOf(it) }.orEmpty() }
                val cover = imageOf(o) ?: album?.let { imageOf(it) }
                return Source(service, n, a, cover, listOf(Song(n, a, iso(o.s("duration")), cover)), false)
            }
        }
        val list = objs.firstOrNull { o -> o.type().any { it == "MusicPlaylist" || it == "MusicAlbum" } && (o["track"] != null || o["tracks"] != null) }
        if (list != null) {
            val listArtist = artistOf(list)
            val tracksEl = list["track"] ?: list["tracks"]
            val items = when (tracksEl) {
                is JsonArray -> tracksEl.toList()
                is JsonObject -> (tracksEl["itemListElement"] as? JsonArray)?.map { (it as? JsonObject)?.get("item") ?: it }.orEmpty()
                else -> emptyList()
            }
            val songs = items.mapNotNull { e ->
                val o = e as? JsonObject ?: return@mapNotNull null
                val n = o.s("name") ?: return@mapNotNull null
                Song(n, artistOf(o).ifEmpty { listArtist }, iso(o.s("duration")))
            }
            if (songs.isNotEmpty()) return Source(service, list.s("name").orEmpty(), listArtist, imageOf(list), songs, true)
        }
        val rec = objs.firstOrNull { o -> o.type().any { it == "MusicRecording" } } ?: objs.firstOrNull { o -> o.type().any { it == "MusicComposition" } }
        if (rec != null) {
            val n = rec.s("name") ?: return null
            val a = artistOf(rec).ifEmpty { objs.firstNotNullOfOrNull { artistOf(it).takeIf { s -> s.isNotEmpty() } }.orEmpty() }
            val cover = imageOf(rec) ?: objs.firstNotNullOfOrNull { imageOf(it) }
            return Source(service, n, a, cover, listOf(Song(n, a, iso(rec.s("duration")), cover)), false)
        }
        return null
    }

    private fun artistOf(o: JsonObject): String {
        val el = o["byArtist"] ?: o["author"] ?: o["creator"] ?: (o["audio"] as? JsonObject)?.get("byArtist") ?: return ""
        return when (el) {
            is JsonArray -> el.mapNotNull { (it as? JsonObject)?.s("name") ?: (it as? JsonPrimitive)?.contentOrNull }.joinToString(", ")
            is JsonObject -> el.s("name").orEmpty()
            is JsonPrimitive -> el.contentOrNull.orEmpty()
            else -> ""
        }
    }

    private fun imageOf(o: JsonObject): String? =
        when (val i = o["image"]) {
            is JsonPrimitive -> i.contentOrNull
            is JsonArray -> (i.firstOrNull() as? JsonPrimitive)?.contentOrNull ?: (i.firstOrNull() as? JsonObject)?.s("url")
            is JsonObject -> i.s("url")
            else -> null
        }

    /** ISO-8601-Dauer „PT3M18S“ → Millisekunden. */
    fun iso(s: String?): Long {
        s ?: return 0
        val m = Regex("""P(?:(\d+)D)?T?(?:(\d+)H)?(?:(\d+)M)?(?:(\d+(?:\.\d+)?)S)?""").find(s) ?: return 0
        val d = m.groupValues[1].toLongOrNull() ?: 0
        val h = m.groupValues[2].toLongOrNull() ?: 0
        val mi = m.groupValues[3].toLongOrNull() ?: 0
        val se = m.groupValues[4].toDoubleOrNull() ?: 0.0
        return ((d * 86400 + h * 3600 + mi * 60) * 1000 + (se * 1000).toLong())
    }

    private fun meta(html: String, prop: String): String? =
        (Regex("""<meta[^>]+(?:property|name)=["']${Regex.escape(prop)}["'][^>]+content=["']([^"']*)["']""", RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1)
            ?: Regex("""<meta[^>]+content=["']([^"']*)["'][^>]+(?:property|name)=["']${Regex.escape(prop)}["']""", RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1))
            ?.let { unescape(it) }?.takeIf { it.isNotBlank() }

    private fun unescape(s: String) =
        s.replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&#x27;", "'").replace("&lt;", "<").replace("&gt;", ">")

    private fun JsonObject.s(k: String): String? = (this[k] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

    private fun JsonObject.type(): List<String> =
        when (val t = this["@type"]) {
            is JsonPrimitive -> listOfNotNull(t.contentOrNull)
            is JsonArray -> t.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            else -> emptyList()
        }

    private fun msOf(e: JsonElement?): Long =
        when (e) {
            is JsonPrimitive -> e.longOrNull ?: 0
            is JsonObject -> (e["totalMilliseconds"] as? JsonPrimitive)?.longOrNull ?: 0
            else -> 0
        }

    private fun path(e: JsonElement, vararg keys: String): JsonElement? {
        var cur: JsonElement? = e
        for (k in keys) cur = (cur as? JsonObject)?.get(k) ?: return null
        return cur
    }

    private fun all(e: JsonElement): List<JsonObject> =
        when (e) {
            is JsonObject -> listOf(e) + e.values.flatMap { all(it) }
            is JsonArray -> e.flatMap { all(it) }
            else -> emptyList()
        }

    private fun findObj(e: JsonElement, pred: (JsonObject) -> Boolean): JsonObject? = all(e).firstOrNull(pred)

    // ---------- Abgleich ----------
    private val tashkeel = Regex("[\\u064B-\\u065F\\u0670\\u0640]")

    fun norm(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(tashkeel, "")
            .replace(Regex("[أإآٱ]"), "ا")
            .replace('ة', 'ه')
            .replace('ى', 'ي')
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()

    private fun tokens(s: String) = norm(s).split(' ').filter { it.length > 1 || it.any(Char::isDigit) }.toSet()

    private val variants = listOf(
        Regex("""(?<![\p{L}\p{N}])(live|concert|حفله|حفلة|مباشر)(?![\p{L}\p{N}])"""),
        Regex("""(?<![\p{L}\p{N}])(cover|كوفر)(?![\p{L}\p{N}])"""),
        Regex("""(?<![\p{L}\p{N}])(remix|ريمكس|mix)(?![\p{L}\p{N}])"""),
        Regex("""(?<![\p{L}\p{N}])(karaoke|كاريوكي|instrumental|موسيقي فقط|بدون موسيقي)(?![\p{L}\p{N}])"""),
        Regex("""(?<![\p{L}\p{N}])(slowed|reverb|sped|8d|nightcore|بطيء)(?![\p{L}\p{N}])"""),
    )

    /** Trefferquote 0–100: Titel, Künstler, Dauer; Abzug für Live/Cover/Remix, wenn nicht gesucht. */
    fun score(song: Song, hit: NjSearch.Hit): Int {
        val st = tokens(song.title.replace(Regex(NjSmartDl.TITLE_NOISE), ""))
        val ht = tokens(hit.title)
        val hc = tokens(hit.channel.removeSuffix(" - Topic"))
        val t = if (st.isEmpty()) .5 else st.count { it in ht }.toDouble() / st.size
        val sa = tokens(song.artist.split(',').first())
        val a = if (sa.isEmpty()) .5 else sa.count { it in ht || it in hc }.toDouble() / sa.size
        val sec = song.durationMs / 1000
        val d = if (sec <= 0 || hit.duration <= 0) .5 else (1.0 - ((kotlin.math.abs(hit.duration - sec) - 3).coerceAtLeast(0) / 27.0)).coerceIn(0.0, 1.0)
        val nh = norm(hit.title)
        val ns = norm(song.title)
        val penalty = variants.count { it.containsMatchIn(nh) && !it.containsMatchIn(ns) } * .22
        val bonus = (if (hit.channel.endsWith(" - Topic") || hit.channel.contains("VEVO", true)) .06 else 0.0) +
            (if (Regex("""official audio|audio officiel|offizielles audio|الصوت الرسمي|اوديو""", RegexOption.IGNORE_CASE).containsMatchIn(hit.title)) .05 else 0.0)
        val s = .45 * t + .30 * a + .25 * d + bonus - penalty.coerceAtMost(.45)
        return (s * 100).toInt().coerceIn(0, 99)
    }

    fun query(song: Song) = listOf(song.artist.split(',').first().trim(), song.title.replace(Regex(NjSmartDl.TITLE_NOISE), "").trim()).filter { it.isNotEmpty() }.joinToString(" - ")

    /** Sucht Kandidaten auf YouTube (blockierend – auf IO aufrufen), beste zuerst. */
    fun candidates(song: Song, count: Int = 6): List<Candidate> {
        val first = runCatching { NjSearch.search(query(song), count) }.getOrDefault(emptyList())
        var all = first.map { Candidate(it, score(song, it)) }
        // 3.6.3: unsicher → zweiter Anlauf („Titel Künstler audio“), Ergebnisse zusammenführen
        if ((all.maxOfOrNull { it.score } ?: 0) < 70) {
            val q2 = listOf(song.title.replace(Regex(NjSmartDl.TITLE_NOISE), "").trim(), song.artist.split(',').first().trim(), "audio")
                .filter { it.isNotEmpty() }.joinToString(" ")
            val more = runCatching { NjSearch.search(q2, count) }.getOrDefault(emptyList())
            all = (all + more.map { Candidate(it, score(song, it)) }).distinctBy { it.hit.url }
        }
        return all.sortedByDescending { it.score }.take(count + 2)
    }

    /** Freitext („فيروز كيفك انت“) als Lied für den Abgleich. */
    fun songFromText(text: String): Song {
        val t = text.trim()
        val parts = t.split(Regex("""\s+[-–]\s+"""), limit = 2)
        return if (parts.size == 2) Song(parts[1], parts[0]) else Song(t, "")
    }

    /** Lädt als MP3 mit Titel/Künstler aus dem Musikdienst (Cover und Liedtext kommen automatisch). */
    fun enqueue(downloader: DownloaderV2, song: Song, hitUrl: String, folder: String? = null, number: Int? = null) {
        val title = NjSmartDl.safe(song.title).ifEmpty { "Audio" }
        NjSmartDl.matched += title
        if (song.artist.isNotBlank()) NjSmartDl.matchArtist[title] = song.artist.split(',').joinToString(", ") { it.trim() }
        val dir = folder?.let { NjSmartDl.safe(it) }?.takeIf { it.isNotEmpty() }?.let { "$it/" }.orEmpty()
        val prefix = number?.let { "%02d - ".format(java.util.Locale.US, it) }.orEmpty()
        val prefs = NjDownloads.audioPreferences().copy(newTitle = title, outputTemplate = dir + prefix + DownloadUtil.OUTPUT_TEMPLATE_DEFAULT)
        downloader.enqueue(Task(url = hitUrl, preferences = prefs))
        NjHabits.record(listOf(hitUrl), audio = true)
    }
}

/** Karte auf der Startseite für Links aus Musikdiensten (Entwurf 3أ, Listen 3ج). */
@Composable
fun NjMatchCard(url: String, downloader: DownloaderV2, onDone: () -> Unit) {
    val c = LocalGlassColors.current
    val context = LocalContext.current
    var loading by remember(url) { mutableStateOf(true) }
    var source by remember(url) { mutableStateOf<NjMatch.Source?>(null) }
    var attempt by remember(url) { mutableIntStateOf(0) }
    var manual by remember(url) { mutableStateOf<NjMatch.Source?>(null) }
    val service = NjMatch.service(url) ?: ""
    LaunchedEffect(url, attempt) {
        loading = true
        source = withContext(Dispatchers.IO) { NjMatch.resolve(url) }
        loading = false
    }
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(GlassPalette.Teal.copy(alpha = .18f), GlassTint.Violet.c2.copy(alpha = .14f))))
            .border(1.dp, c.stroke, RoundedCornerShape(24.dp))
            .padding(14.dp)
            .animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("🎯 " + stringResource(R.string.nj_match_title), color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
        val s = manual ?: source
        when {
            manual == null && loading -> {
                Text(stringResource(R.string.nj_match_reading, service), color = c.inkSoft, fontSize = 13.sp)
                NjSkeletonRows(1, 60, 60)
            }
            s == null || s.songs.isEmpty() ->
                MatchManual(service, onRetry = { attempt++ }, message = if (s?.isList == true) stringResource(R.string.nj_match_list_unreadable, service) else null) { text ->
                    val song = NjMatch.songFromText(text)
                    manual = NjMatch.Source(service, song.title, song.artist, null, listOf(song), false)
                }
            s.isList -> MatchList(s, downloader, onDone)
            else -> MatchSingle(s, downloader, onDone)
        }
        Text(stringResource(R.string.nj_match_note), color = c.inkSoft, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun Cover(url: String?, size: Int, corner: Int = 14) {
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape(corner.dp)).background(Brush.linearGradient(listOf(GlassTint.Violet.c1, GlassTint.Rose.c2))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.MusicNote, null, tint = Color.White, modifier = Modifier.size((size * .45f).dp))
        if (!url.isNullOrEmpty()) AsyncImageImpl(model = url, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
private fun ScoreBar(score: Int) {
    val c = LocalGlassColors.current
    val color = when {
        score >= 75 -> GlassTint.Green.c1
        score >= 50 -> GlassTint.Gold.c1
        else -> GlassTint.Rose.c1
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(50)).background(c.chip)) {
            Box(Modifier.fillMaxWidth(score / 100f).height(8.dp).clip(RoundedCornerShape(50)).background(Brush.horizontalGradient(listOf(color, GlassPalette.Teal))))
        }
        Text(stringResource(R.string.nj_match_score, score), color = color, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, modifier = Modifier.padding(start = 10.dp))
    }
}

@Composable
private fun MatchSingle(s: NjMatch.Source, downloader: DownloaderV2, onDone: () -> Unit) {
    val c = LocalGlassColors.current
    val context = LocalContext.current
    val song = s.songs.first()
    var cands by remember(s) { mutableStateOf<List<NjMatch.Candidate>?>(null) }
    var pick by remember(s) { mutableIntStateOf(0) }
    var others by remember(s) { mutableStateOf(false) }
    LaunchedEffect(s) { cands = withContext(Dispatchers.IO) { runCatching { NjMatch.candidates(song) }.getOrDefault(emptyList()) } }

    // Original aus dem Musikdienst
    Row(verticalAlignment = Alignment.CenterVertically) {
        Cover(song.cover ?: s.cover, 60)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(stringResource(R.string.nj_match_from, s.service), color = c.inkSoft, fontSize = 12.sp)
            Text(song.title, color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(listOf(song.artist, NjSearch.time((song.durationMs / 1000).toInt())).filter { it.isNotBlank() }.joinToString(" · "), color = c.inkSoft, fontSize = 12.5.sp, maxLines = 1)
        }
    }
    Text("⬇", color = c.inkSoft, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    val list = cands
    if (list == null) {
        Text(stringResource(R.string.nj_match_searching), color = c.inkSoft, fontSize = 13.sp)
        NjSkeletonRows(2, 96, 56)
        return
    }
    if (list.isEmpty()) {
        Text(stringResource(R.string.nj_search_error), color = c.inkSoft, fontSize = 13.sp)
        return
    }
    val best = list[pick.coerceIn(0, list.size - 1)]
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(list) { if (list.first().score < 60 && list.size > 1) others = true }
    CandidateRow(best, highlight = true) {}
    if (best.score < 60)
        Text("⚠️ " + stringResource(R.string.nj_match_unsure), color = GlassTint.Gold.c1, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
    Text(
        "▶ " + stringResource(R.string.nj_listen_now),
        color = Color(0xFF00221F),
        fontWeight = FontWeight.ExtraBold,
        fontSize = 15.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF5FE6D6), Color(0xFF25A99B))))
            .clickable { njListen(context, best.hit.url, song.title, song.artist, song.cover ?: s.cover ?: best.hit.thumb.orEmpty()) }
            .padding(12.dp),
    )
    GlassPrimaryButton("🎵  " + stringResource(R.string.nj_match_download), Modifier.fillMaxWidth(), tint = GlassTint.Gold) {
        scope.launch {
            val dup = runCatching { NjQuick.alreadyDownloaded(listOf(best.hit.url)) }.getOrDefault(emptyList())
            if (dup.isNotEmpty()) {
                com.junkfood.seal.util.ToastUtil.makeToast(context.getString(R.string.nj_dup_quick, dup.first().videoTitle))
                return@launch
            }
            NjMatch.enqueue(downloader, song, best.hit.url)
            com.junkfood.seal.util.ToastUtil.makeToast(R.string.nj_added_to_queue)
            onDone()
        }
    }
    Text(
        "🔄 " + stringResource(R.string.nj_match_other),
        color = c.ink,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.chip).clickable { others = !others }.padding(12.dp),
    )
    if (others)
        list.forEachIndexed { i, cand ->
            if (i != pick) CandidateRow(cand, highlight = false) { pick = i; others = false }
        }
}

@Composable
private fun CandidateRow(cand: NjMatch.Candidate, highlight: Boolean, onClick: () -> Unit) {
    val c = LocalGlassColors.current
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(c.glass)
            .border(1.5.dp, if (highlight) GlassTint.Green.c1.copy(.7f) else Color.Transparent, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(88.dp).height(52.dp).clip(RoundedCornerShape(10.dp)).background(c.chip)) {
                if (!cand.hit.thumb.isNullOrEmpty()) AsyncImageImpl(model = cand.hit.thumb, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(cand.hit.title, color = c.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(listOf(NjSearch.time(cand.hit.duration), cand.hit.channel).filter { it.isNotBlank() }.joinToString(" · "), color = c.inkSoft, fontSize = 12.sp, maxLines = 1)
            }
        }
        ScoreBar(cand.score)
    }
}

/** Ganze Liste: jede Zeile wird automatisch abgeglichen, dann „Alle laden“ (Entwurf 3ج). */
@Composable
private fun MatchList(s: NjMatch.Source, downloader: DownloaderV2, onDone: () -> Unit) {
    val c = LocalGlassColors.current
    val context = LocalContext.current
    val songs = remember(s) { s.songs.take(500) }
    val results = remember(s) { mutableStateListOf<NjMatch.Candidate?>().apply { repeat(songs.size) { add(null) } } }
    val options = remember(s) { mutableStateListOf<List<NjMatch.Candidate>>().apply { repeat(songs.size) { add(emptyList()) } } }
    var open by remember(s) { mutableIntStateOf(-1) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val done = remember(s) { mutableStateListOf<Boolean>().apply { repeat(songs.size) { add(false) } } }
    LaunchedEffect(s) {
        val gate = Semaphore(3)
        coroutineScope {
            songs.indices.map { i ->
                async(Dispatchers.IO) {
                    gate.withPermit {
                        val all = runCatching { NjMatch.candidates(songs[i], 4) }.getOrDefault(emptyList())
                        withContext(Dispatchers.Main) {
                            options[i] = all
                            results[i] = all.firstOrNull()
                            done[i] = true
                        }
                    }
                }
            }.awaitAll()
        }
    }
    val finished = done.count { it }
    val matched = results.count { it != null && it.score >= 50 }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Cover(s.cover, 64, 16)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(stringResource(R.string.nj_match_list_from, s.service), color = c.inkSoft, fontSize = 12.sp)
            Text(s.name, color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.nj_match_list_count, songs.size, matched), color = c.inkSoft, fontSize = 12.5.sp)
        }
    }
    if (finished < songs.size)
        LinearProgressIndicator(progress = { finished.toFloat() / songs.size.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)), color = GlassPalette.Gold)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.glass).padding(horizontal = 10.dp, vertical = 4.dp)) {
        songs.forEachIndexed { i, song ->
            val r = results[i]
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = options[i].isNotEmpty()) { open = if (open == i) -1 else i }
                    .padding(vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("%02d".format(java.util.Locale.US, i + 1), color = c.inkSoft, fontSize = 12.sp, modifier = Modifier.width(26.dp))
                Column(Modifier.weight(1f)) {
                    Text(song.title, color = c.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (song.artist.isNotBlank()) Text(song.artist, color = c.inkSoft, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    when {
                        !done[i] -> "…"
                        r == null || r.score < 50 -> "✕"
                        else -> "✓ ${r.score}%"
                    },
                    color = when {
                        !done[i] -> c.inkSoft
                        r == null || r.score < 50 -> GlassTint.Rose.c1
                        else -> GlassTint.Green.c1
                    },
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                )
            }
            if (open == i)
                Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    options[i].forEach { cand ->
                        CandidateRow(cand, highlight = cand.hit.url == r?.hit?.url) {
                            // von Hand gewählt = sicher (mind. 50 %)
                            results[i] = if (cand.score >= 50) cand else cand.copy(score = 50)
                            open = -1
                        }
                    }
                }
        }
    }
    Text("👆 " + stringResource(R.string.nj_match_tap_row), color = c.inkSoft, fontSize = 11.5.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    GlassPrimaryButton(
        "⬇  " + stringResource(R.string.nj_match_all, matched),
        Modifier.fillMaxWidth(),
        tint = GlassTint.Gold,
    ) {
        if (matched == 0) return@GlassPrimaryButton
        scope.launch {
            val picks = songs.indices.mapNotNull { i -> results[i]?.takeIf { it.score >= 50 }?.let { i to it } }
            val have = runCatching { NjQuick.alreadyDownloaded(picks.map { it.second.hit.url }) }.getOrDefault(emptyList())
            var n = 0
            var skipped = 0
            picks.forEach { (i, r) ->
                if (have.any { NjQuick.sameUrl(it.videoUrl, r.hit.url) }) { skipped++; return@forEach }
                n++
                NjMatch.enqueue(downloader, songs[i], r.hit.url, folder = s.name, number = i + 1)
            }
            com.junkfood.seal.util.ToastUtil.makeToast(context.getString(R.string.nj_match_queued, n))
            if (skipped > 0) com.junkfood.seal.util.ToastUtil.makeToast(context.getString(R.string.nj_match_skipped, skipped))
            onDone()
        }
    }
    Spacer(Modifier.height(2.dp))
}

/** Lesen fehlgeschlagen: noch einmal versuchen oder den Namen selbst eingeben (3.6.3). */
@Composable
internal fun MatchManual(service: String, onRetry: () -> Unit, message: String? = null, onSearch: (String) -> Unit) {
    val c = LocalGlassColors.current
    var text by remember { mutableStateOf("") }
    Text(message ?: stringResource(R.string.nj_match_failed2, service), color = c.inkSoft, fontSize = 13.sp)
    androidx.compose.material3.OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        singleLine = true,
        placeholder = { Text(stringResource(R.string.nj_match_manual_hint), color = c.inkSoft, fontSize = 13.sp) },
        shape = RoundedCornerShape(16.dp),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { if (text.isNotBlank()) onSearch(text) }),
        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
            focusedTextColor = c.ink, unfocusedTextColor = c.ink, focusedBorderColor = GlassPalette.Gold,
            unfocusedBorderColor = c.stroke, cursorColor = GlassPalette.Gold,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        GlassPrimaryButton("🔎  " + stringResource(R.string.nj_match_manual_go), Modifier.weight(1f), tint = GlassTint.Gold) {
            if (text.isNotBlank()) onSearch(text)
        }
        Text(
            "↻ " + stringResource(R.string.nj_match_retry),
            color = c.ink,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(c.chip).clickable(onClick = onRetry).padding(14.dp),
        )
    }
}
