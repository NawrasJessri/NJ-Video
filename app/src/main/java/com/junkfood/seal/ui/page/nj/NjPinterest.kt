package com.junkfood.seal.ui.page.nj

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.util.NotificationUtil
import java.io.File
import java.io.InputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.koin.java.KoinJavaComponent

/**
 * 4.18.0: Ganze Pinterest-Pinnwand speichern (Entwurf „ب“: Galerie mit Auswahl).
 * Gleiche öffentliche Schnittstelle wie yt-dlp (BoardResource + BoardFeedResource), ohne Anmeldung.
 * yt-dlp selbst liefert nur Video-Pins – Bilder lädt dieses Objekt direkt.
 */
object NjPinterest {
    data class Pin(
        val id: String,
        val thumb: String?,
        val image: String?,
        /** Direkte MP4-Adresse (Video-Pin). */
        val video: String?,
        /** Video nur als HLS/Einbettung → über yt-dlp laden. */
        val needsYtdlp: Boolean,
    ) {
        val isVideo get() = video != null || needsYtdlp
        val pageUrl get() = "https://www.pinterest.com/pin/$id/"
    }

    data class Board(val id: String, val name: String, val owner: String, val pins: List<Pin>)

    private val reserved =
        setOf("pin", "search", "ideas", "today", "_", "explore", "business", "settings", "categories", "topics", "pin-builder", "resource", "news_hub", "login", "signup", "videos")

    private val hostRe = Regex("""^https?://(?:[^/]+\.)?pinterest\.[a-z.]{2,8}/""", RegexOption.IGNORE_CASE)

    /** Benutzer + Pinnwand aus einer Pinnwand-Adresse, sonst null (Pin, Suche, Profil …). */
    fun boardPath(url: String): Pair<String, String>? {
        val u = url.trim()
        if (!hostRe.containsMatchIn(u)) return null
        val path = u.replace(hostRe, "").substringBefore('?').substringBefore('#')
        val seg = path.split('/').filter { it.isNotBlank() }
        if (seg.size !in 2..3) return null
        if (seg[0].lowercase() in reserved || seg[1].lowercase() in setOf("_saved", "_created", "pins", "boards")) return null
        return seg[0] to java.net.URLDecoder.decode(seg[1], "UTF-8")
    }

    fun isBoard(url: String) = boardPath(url) != null

    // ---------- JSON (getestet in Nj418Test) ----------

    private fun JSONObject.str(k: String) = optString(k).takeIf { it.isNotBlank() && it != "null" }

    /** Beste MP4 aus einer video_list; HLS nur, wenn nichts anderes da ist. */
    internal fun bestVideo(list: JSONObject?): Pair<String?, Boolean> {
        if (list == null) return null to false
        var best: String? = null
        var bestW = -1
        var hls = false
        for (k in list.keys()) {
            val v = list.optJSONObject(k) ?: continue
            val url = v.str("url") ?: continue
            if (k.contains("HLS", true) || url.contains(".m3u8")) {
                hls = true
                continue
            }
            val w = v.optInt("width", 0)
            if (w > bestW) {
                bestW = w
                best = url
            }
        }
        return best to (best == null && hls)
    }

    internal fun parsePin(o: JSONObject): Pin? {
        if (o.optString("type") != "pin") return null
        val id = o.str("id") ?: return null
        val images = o.optJSONObject("images")
        fun img(vararg keys: String) = keys.firstNotNullOfOrNull { images?.optJSONObject(it)?.str("url") }
        var list = o.optJSONObject("videos")?.optJSONObject("video_list")
        var storyImage: String? = null
        if (list == null) {
            // Story-Pins: Seiten mit Blöcken (Video oder Bild)
            val pages = o.optJSONObject("story_pin_data")?.optJSONArray("pages")
            loop@ for (i in 0 until (pages?.length() ?: 0)) {
                val blocks = pages!!.optJSONObject(i)?.optJSONArray("blocks") ?: continue
                for (j in 0 until blocks.length()) {
                    val b = blocks.optJSONObject(j) ?: continue
                    val vl = b.optJSONObject("video")?.optJSONObject("video_list")
                    if (vl != null) {
                        list = vl
                        break@loop
                    }
                    if (storyImage == null)
                        storyImage = b.optJSONObject("image")?.optJSONObject("images")?.let { im ->
                            listOf("originals", "orig", "736x").firstNotNullOfOrNull { im.optJSONObject(it)?.str("url") }
                        }
                }
            }
        }
        val (mp4, hls) = bestVideo(list)
        val embedded = o.optString("domain").lowercase() != "uploaded by user" && o.optJSONObject("embed")?.str("src") != null
        val image = img("orig", "originals", "736x", "474x") ?: storyImage
        val thumb = img("236x", "474x", "orig") ?: image
        if (image == null && mp4 == null && !hls && !embedded) return null
        return Pin(id, thumb, image, mp4, needsYtdlp = mp4 == null && (hls || embedded))
    }

    /** Ein Seitenergebnis von BoardFeedResource → Pins + nächstes Lesezeichen (null = Ende). */
    internal fun parseFeed(json: JSONObject): Pair<List<Pin>, String?> {
        val rr = json.optJSONObject("resource_response") ?: json
        val data: JSONArray = rr.optJSONArray("data") ?: JSONArray()
        val pins = (0 until data.length()).mapNotNull { data.optJSONObject(it)?.let(::parsePin) }
        val bm = rr.str("bookmark") ?: json.optJSONObject("resource")?.optJSONObject("options")?.optJSONArray("bookmarks")?.optString(0)
        return pins to bm?.takeIf { it.isNotBlank() && it != "-end-" && it != "null" }
    }

    // ---------- Netz ----------

    private val client by lazy {
        OkHttpClient.Builder().connectTimeout(12, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).followRedirects(true).build()
    }

    private const val UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124 Mobile Safari/537.36"

    private fun api(resource: String, options: JSONObject): JSONObject {
        val data = URLEncoder.encode(JSONObject().put("options", options).toString(), "UTF-8")
        val req =
            Request.Builder()
                .url("https://www.pinterest.com/resource/${resource}Resource/get/?data=$data")
                .header("User-Agent", UA)
                .header("X-Pinterest-PWS-Handler", "www/[username].js")
                .header("Accept", "application/json")
                .build()
        client.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw IllegalStateException("HTTP ${r.code}")
            return JSONObject(r.body!!.string())
        }
    }

    /** Kurzlinks (pin.it) auflösen. */
    fun resolve(url: String): String =
        if (!url.contains("pin.it/", true)) url
        else
            runCatching {
                    client.newCall(Request.Builder().url(url).header("User-Agent", UA).build()).execute().use { it.request.url.toString() }
                }
                .getOrDefault(url)

    /** Lädt die Pinnwand (höchstens [max] Pins). */
    suspend fun load(url: String, max: Int = 500, onCount: (Int) -> Unit = {}): Board =
        withContext(Dispatchers.IO) {
            val real = resolve(url)
            val (user, slug) = boardPath(real) ?: throw IllegalArgumentException("not a board")
            val board = api("Board", JSONObject().put("username", user).put("slug", slug)).optJSONObject("resource_response")?.optJSONObject("data")
                ?: throw IllegalStateException("board")
            val id = board.optString("id")
            val name = board.optString("name").ifBlank { slug }
            val pins = mutableListOf<Pin>()
            var bookmark: String? = null
            do {
                val opt = JSONObject().put("board_id", id).put("page_size", 50)
                bookmark?.let { opt.put("bookmarks", JSONArray().put(it)) }
                val (page, next) = parseFeed(api("BoardFeed", opt))
                page.forEach { p -> if (pins.none { it.id == p.id }) pins += p }
                onCount(pins.size)
                bookmark = next
            } while (bookmark != null && pins.size < max && page.isNotEmpty())
            Board(id, name, user, pins.take(max))
        }

    // ---------- Speichern ----------

    data class Saving(val board: String, val done: Int, val total: Int, val failed: Int, val finished: Boolean)

    val saving = MutableStateFlow<Saving?>(null)
    private var job: Job? = null
    private const val NOTIF_ID = 41_800

    fun safeName(s: String) = s.replace(Regex("""[\\/:*?"<>|\n\r\t]"""), " ").trim().take(60).ifBlank { "Pinterest" }

    /** Speichert die gewählten Pins nach „Bilder/NJ Video/<Pinnwand>“; Videos ohne MP4 gehen an yt-dlp. */
    fun save(context: Context, board: Board, pins: List<Pin>) {
        if (job?.isActive == true) return
        val app = context.applicationContext
        val folder = safeName(board.name)
        saving.value = Saving(board.name, 0, pins.size, 0, false)
        job =
            App.applicationScope.launch(Dispatchers.IO) {
                var done = 0
                var failed = 0
                val viaYtdlp = mutableListOf<String>()
                pins.forEachIndexed { i, p ->
                    if (!isActive) return@launch
                    val ok =
                        when {
                            p.video != null -> fetch(p.video)?.use { write(app, it, folder, "${folder} ${i + 1}", "mp4") } != null
                            p.needsYtdlp -> { viaYtdlp += p.pageUrl; true }
                            p.image != null -> {
                                val ext = p.image.substringAfterLast('.').substringBefore('?').lowercase().takeIf { it in setOf("jpg", "jpeg", "png", "webp", "gif") } ?: "jpg"
                                fetch(p.image)?.use { write(app, it, folder, "${folder} ${i + 1}", ext) } != null
                            }
                            else -> false
                        }
                    if (ok) done++ else failed++
                    saving.value = Saving(board.name, done, pins.size, failed, false)
                    NotificationUtil.notifyProgress(
                        title = "📌 " + board.name,
                        notificationId = NOTIF_ID,
                        progress = ((done + failed) * 100 / pins.size.coerceAtLeast(1)),
                        text = app.getString(R.string.nj_pin_saving, done + failed, pins.size),
                    )
                }
                if (viaYtdlp.isNotEmpty())
                    runCatching {
                        val dl = KoinJavaComponent.get<DownloaderV2>(DownloaderV2::class.java)
                        val prefs = NjDownloads.videoPreferences(NjQuality.last(), false)
                        viaYtdlp.forEach { dl.enqueue(Task(url = it, preferences = prefs)) }
                    }
                saving.value = Saving(board.name, done, pins.size, failed, true)
                NotificationUtil.finishNotification(
                    notificationId = NOTIF_ID,
                    title = "📌 " + board.name,
                    text = app.getString(R.string.nj_pin_done, done),
                )
            }
    }

    fun cancel() {
        job?.cancel()
        saving.value = null
        NotificationUtil.cancelNotification(NOTIF_ID)
    }

    private fun fetch(url: String): InputStream? =
        runCatching {
                val r = client.newCall(Request.Builder().url(url).header("User-Agent", UA).header("Referer", "https://www.pinterest.com/").build()).execute()
                if (!r.isSuccessful) {
                    r.close()
                    null
                } else r.body?.byteStream()
            }
            .getOrNull()

    private fun write(context: Context, input: InputStream, folder: String, name: String, ext: String): String? {
        val video = ext == "mp4"
        val mime =
            when (ext) {
                "mp4" -> "video/mp4"
                "png" -> "image/png"
                "webp" -> "image/webp"
                "gif" -> "image/gif"
                else -> "image/jpeg"
            }
        return runCatching {
                if (Build.VERSION.SDK_INT >= 29) {
                    val values =
                        ContentValues().apply {
                            put(MediaStore.MediaColumns.DISPLAY_NAME, "$name.$ext")
                            put(MediaStore.MediaColumns.MIME_TYPE, mime)
                            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/NJ Video/" + folder)
                        }
                    val coll = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    val uri = context.contentResolver.insert(coll, values) ?: return null
                    context.contentResolver.openOutputStream(uri)?.use { input.copyTo(it) }
                    uri.toString()
                } else {
                    @Suppress("DEPRECATION")
                    val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "NJ Video/$folder").apply { mkdirs() }
                    val f = File(dir, "$name.$ext")
                    f.outputStream().use { input.copyTo(it) }
                    android.media.MediaScannerConnection.scanFile(context, arrayOf(f.absolutePath), null, null)
                    f.absolutePath
                }
            }
            .getOrNull()
    }
}
