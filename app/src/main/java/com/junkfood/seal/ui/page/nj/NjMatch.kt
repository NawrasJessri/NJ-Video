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

    private fun get(url: String): Pair<String, String>? {
        val req = Request.Builder().url(url).header("User-Agent", UA).header("Accept-Language", "ar,en;q=0.8,de;q=0.6").build()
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
        val (_, html) = get(url) ?: return null
        val blocks =
            Regex("""<script[^>]+type=["']application/ld\+json["'][^>]*>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
                .findAll(html)
                .mapNotNull { runCatching { json.parseToJsonElement(it.groupValues[1].trim()) }.getOrNull() }
                .toList()
        parseLd(blocks, service)?.let { return it }
        val title = meta(html, "og:title") ?: meta(html, "twitter:title") ?: return null
        val cover = meta(html, "og:image")
        val musician = meta(html, "music:musician_description") ?: meta(html, "twitter:audio:artist_name")
        val clean = title.replace(Regex("""\s*[|–-]\s*(Anghami|أنغامي|Apple Music|TIDAL|Amazon Music|Shazam).*$""", RegexOption.IGNORE_CASE), "").trim()
        val by = Regex("""^(.+?)\s+(?:by|von|من|لـ)\s+(.+)$""").find(clean)
        val (t, a) = when {
            musician != null -> clean to musician
            by != null -> by.groupValues[1] to by.groupValues[2]
            else -> clean to ""
        }
        return Source(service, t, a, cover, listOf(Song(t, a, 0, cover)), false)
    }

    /** Wertet schema.org-Daten aus (MusicRecording, MusicAlbum, MusicPlaylist). */
    fun parseLd(blocks: List<JsonElement>, service: String): Source? {
        val objs = blocks.flatMap { all(it) }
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
    fun candidates(song: Song, count: Int = 6): List<Candidate> =
        NjSearch.search(query(song), count).map { Candidate(it, score(song, it)) }.sortedByDescending { it.score }

    /** Lädt als MP3 mit Titel/Künstler aus dem Musikdienst (Cover und Liedtext kommen automatisch). */
    fun enqueue(downloader: DownloaderV2, song: Song, hitUrl: String, folder: String? = null, number: Int? = null) {
        val title = NjSmartDl.safe(song.title).ifEmpty { "Audio" }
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
    LaunchedEffect(url) {
        loading = true
        source = withContext(Dispatchers.IO) { NjMatch.resolve(url) }
        loading = false
    }
    val service = NjMatch.service(url) ?: ""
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
        val s = source
        when {
            loading ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = GlassPalette.Gold)
                    Text(stringResource(R.string.nj_match_reading, service), color = c.inkSoft, fontSize = 13.sp)
                }
            s == null || s.songs.isEmpty() -> Text(stringResource(R.string.nj_match_failed, service), color = c.inkSoft, fontSize = 13.sp)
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
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = GlassPalette.Gold)
            Text(stringResource(R.string.nj_match_searching), color = c.inkSoft, fontSize = 13.sp)
        }
        return
    }
    if (list.isEmpty()) {
        Text(stringResource(R.string.nj_search_error), color = c.inkSoft, fontSize = 13.sp)
        return
    }
    val best = list[pick.coerceIn(0, list.size - 1)]
    CandidateRow(best, highlight = true) {}
    GlassPrimaryButton("🎵  " + stringResource(R.string.nj_match_download), Modifier.fillMaxWidth(), tint = GlassTint.Gold) {
        NjMatch.enqueue(downloader, song, best.hit.url)
        com.junkfood.seal.util.ToastUtil.makeToast(R.string.nj_added_to_queue)
        onDone()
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
    val songs = remember(s) { s.songs.take(100) }
    val results = remember(s) { mutableStateListOf<NjMatch.Candidate?>().apply { repeat(songs.size) { add(null) } } }
    val done = remember(s) { mutableStateListOf<Boolean>().apply { repeat(songs.size) { add(false) } } }
    LaunchedEffect(s) {
        val gate = Semaphore(2)
        coroutineScope {
            songs.indices.map { i ->
                async(Dispatchers.IO) {
                    gate.withPermit {
                        val best = runCatching { NjMatch.candidates(songs[i], 4).firstOrNull() }.getOrNull()
                        withContext(Dispatchers.Main) {
                            results[i] = best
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
            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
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
        }
    }
    GlassPrimaryButton(
        "⬇  " + stringResource(R.string.nj_match_all, matched),
        Modifier.fillMaxWidth(),
        tint = GlassTint.Gold,
    ) {
        if (matched == 0) return@GlassPrimaryButton
        var n = 0
        songs.forEachIndexed { i, song ->
            val r = results[i] ?: return@forEachIndexed
            if (r.score < 50) return@forEachIndexed
            n++
            NjMatch.enqueue(downloader, song, r.hit.url, folder = s.name, number = i + 1)
        }
        com.junkfood.seal.util.ToastUtil.makeToast(context.getString(R.string.nj_match_queued, n))
        onDone()
    }
    Spacer(Modifier.height(2.dp))
}
