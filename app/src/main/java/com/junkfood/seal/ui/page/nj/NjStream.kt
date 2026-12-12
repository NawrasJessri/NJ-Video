package com.junkfood.seal.ui.page.nj

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * 4.2.0 – „Vor dem Laden anhören“ und „Radio aus diesem Lied“.
 * Ein Stream-Titel hat den Pfad `njstream:<Seiten-Link>`; die echte Ton-Adresse holt yt-dlp erst beim Abspielen
 * (ResolvingDataSource im Musik-Dienst), deshalb laufen auch lange Radio-Listen ohne Wartezeit an.
 */
object NjStream {
    const val PREFIX = "njstream:"
    private const val SCHEME = "njstream"

    fun isStream(path: String?) = path?.startsWith(PREFIX) == true

    fun pageUrl(path: String) = path.removePrefix(PREFIX)

    /** Titel, Künstler und Cover der Stream-Titel (der Dienst kennt nur die mediaId). */
    private val known = ConcurrentHashMap<String, NjTrack>()

    fun track(pageUrl: String, title: String, artist: String = "", cover: String = ""): NjTrack {
        val t = NjTrack(PREFIX + pageUrl, title, artist, cover)
        known[t.path] = t
        return t
    }

    fun known(path: String): NjTrack? = known[path]

    fun remember(t: NjTrack) {
        if (isStream(t.path)) known[t.path] = t
    }

    /** Adresse, die ExoPlayer bekommt (wird beim Öffnen aufgelöst). */
    fun playUri(path: String): Uri = Uri.Builder().scheme(SCHEME).authority("p").appendQueryParameter("u", pageUrl(path)).build()

    data class Resolved(val url: String, val headers: Map<String, String>, val at: Long)

    private val resolved = ConcurrentHashMap<String, Resolved>()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** Beste Tonspur über yt-dlp (blockierend). Ergebnis wird 2 Stunden gemerkt (Adressen laufen nach ~6 h ab). */
    fun resolve(pageUrl: String): Resolved {
        resolved[pageUrl]?.takeIf { System.currentTimeMillis() - it.at < 2 * 3600_000L }?.let { return it }
        val req = YoutubeDLRequest(pageUrl)
        req.addOption("-f", "bestaudio[ext=m4a]/bestaudio/best")
        req.addOption("--no-playlist")
        req.addOption("--dump-single-json")
        req.addOption("--socket-timeout", "10")
        val out = YoutubeDL.getInstance().execute(req, "nj_stream_${pageUrl.hashCode()}").out
        val r = parseResolved(out) ?: throw IOException("no audio url")
        resolved[pageUrl] = r
        return r
    }

    fun parseResolved(out: String): Resolved? {
        val o = runCatching { json.parseToJsonElement(out) as? JsonObject }.getOrNull() ?: return null
        val url = (o["url"] as? JsonPrimitive)?.contentOrNull
            ?: ((o["requested_formats"] as? JsonArray)?.firstOrNull() as? JsonObject)?.let { (it["url"] as? JsonPrimitive)?.contentOrNull }
            ?: return null
        val headers = (o["http_headers"] as? JsonObject)?.mapNotNull { (k, v) -> (v as? JsonPrimitive)?.contentOrNull?.let { k to it } }?.toMap().orEmpty()
        return Resolved(url, headers, System.currentTimeMillis())
    }

    /** Medienquelle des Dienstes: njstream:// → echte Adresse mit den von yt-dlp verlangten Kopfzeilen. */
    @OptIn(UnstableApi::class)
    fun mediaSourceFactory(context: Context): DefaultMediaSourceFactory {
        val http = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true).setConnectTimeoutMs(12_000).setReadTimeoutMs(20_000)
        val upstream = DefaultDataSource.Factory(context, http)
        val resolving =
            ResolvingDataSource.Factory(upstream) { spec ->
                if (spec.uri.scheme != SCHEME) spec
                else {
                    val page = spec.uri.getQueryParameter("u") ?: throw IOException("no page")
                    val r = resolve(page)
                    spec.buildUpon().setUri(Uri.parse(r.url)).setHttpRequestHeaders(spec.httpRequestHeaders + r.headers).build()
                }
            }
        return DefaultMediaSourceFactory(resolving)
    }

    /** Fehler beim Öffnen → Adresse vergessen, beim nächsten Versuch neu holen. */
    fun forget(pageUrl: String) {
        resolved.remove(pageUrl)
    }

    // ---------- Cover für Stream-Titel (Benachrichtigung/Player) ----------
    private val covers = ConcurrentHashMap<String, Bitmap>()
    private val loading = ConcurrentHashMap.newKeySet<String>()
    private val pool = Executors.newFixedThreadPool(2)
    private val client by lazy { OkHttpClient() }
    val coverVersion = MutableStateFlow(0)

    /** Cover sofort, falls schon geladen; sonst im Hintergrund laden. */
    fun cover(path: String): Bitmap? {
        covers[path]?.let { return it }
        val url = known[path]?.cover?.takeIf { it.startsWith("http") } ?: return null
        if (loading.add(path))
            pool.execute {
                runCatching {
                    client.newCall(Request.Builder().url(url).build()).execute().use { r ->
                        val bytes = r.body.bytes()
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let {
                            covers[path] = it
                            coverVersion.value++
                        }
                    }
                }
            }
        return null
    }
}

/** „Radio aus diesem Lied“ – YouTube-Mix (RD-Liste) über yt-dlp, ohne Konto und ohne Schlüssel. */
object NjRadio {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** YouTube-Kennung aus einem Link. */
    fun videoId(url: String): String? =
        Regex("""(?:youtube\.com/(?:watch\?(?:.*&)?v=|shorts/|embed/|live/)|youtu\.be/|music\.youtube\.com/watch\?(?:.*&)?v=)([A-Za-z0-9_-]{11})""").find(url)?.groupValues?.get(1)

    /** Lied aus der Bibliothek oder Stream → YouTube-Kennung (bei Dateien über eine Suche nach Künstler + Titel). */
    fun seedId(track: NjTrack): String? {
        if (NjStream.isStream(track.path)) videoId(NjStream.pageUrl(track.path))?.let { return it }
        val q = listOf(track.artist, track.title).filter { it.isNotBlank() }.joinToString(" - ")
        if (q.isBlank()) return null
        return runCatching { NjSearch.search(q, 1) }.getOrNull()?.firstOrNull()?.let { videoId(it.url) }
    }

    /** Lieder des Mixes (ohne das Ausgangslied). Blockierend. */
    fun build(track: NjTrack, max: Int = 30): List<NjTrack> {
        val id = seedId(track) ?: return emptyList()
        val req = YoutubeDLRequest("https://www.youtube.com/watch?v=$id&list=RD$id")
        req.addOption("--flat-playlist")
        req.addOption("--dump-single-json")
        req.addOption("--playlist-end", (max + 1).toString())
        req.addOption("--socket-timeout", "10")
        val out = YoutubeDL.getInstance().execute(req, "nj_radio_$id").out
        return parse(out, id).take(max)
    }

    fun parse(out: String, seedId: String): List<NjTrack> {
        val root = runCatching { json.parseToJsonElement(out) as? JsonObject }.getOrNull() ?: return emptyList()
        val entries = root["entries"] as? JsonArray ?: return emptyList()
        return entries.mapNotNull { e ->
            val o = e as? JsonObject ?: return@mapNotNull null
            fun s(k: String) = (o[k] as? JsonPrimitive)?.contentOrNull
            val id = s("id") ?: return@mapNotNull null
            if (id == seedId) return@mapNotNull null
            val dur = (o["duration"] as? JsonPrimitive)?.doubleOrNull ?: 0.0
            // sehr lange Videos (Mixe, Live) passen nicht ins Radio
            if (dur > 15 * 60) return@mapNotNull null
            val (artist, title) = NjTrackMeta.split(s("title").orEmpty(), s("channel") ?: s("uploader").orEmpty())
            NjStream.track("https://www.youtube.com/watch?v=$id", title, artist, "https://i.ytimg.com/vi/$id/hqdefault.jpg")
        }.distinctBy { it.path }
    }
}

/** Nach dem Download automatisch in eine Liste von „قوائمي“ eintragen (Radio laden). */
object NjAutoList {
    private val pending = ConcurrentHashMap<String, String>()

    fun expect(title: String, playlistId: String) {
        pending[NjSmartDl.safe(title).ifEmpty { "Audio" }] = playlistId
    }

    fun onDownloaded(title: String, paths: List<String>) {
        if (title.isEmpty()) return
        val id = pending.remove(title) ?: return
        val audio = paths.filter { isAudioFile(it) || it.startsWith("content://") }.take(1)
        if (audio.isNotEmpty()) runCatching { NjPlaylists.add(id, audio) }
    }

    /** Stream-Titel als MP3 laden (mit Titel/Künstler, Cover und Liedtext). */
    fun download(downloader: com.junkfood.seal.download.DownloaderV2, t: NjTrack, folder: String? = null, number: Int? = null, playlistId: String? = null) {
        if (!NjStream.isStream(t.path)) return
        if (playlistId != null) expect(t.title, playlistId)
        NjMatch.enqueue(downloader, NjMatch.Song(t.title, t.artist), NjStream.pageUrl(t.path), folder, number)
    }
}
