package com.junkfood.seal.ui.page.nj

import android.content.Context
import android.media.MediaScannerConnection
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.NotificationUtil
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * 4.28.0: Bilder und Videos eines Beitrags auswählen (Instagram, Facebook, Threads, X, TikTok-Fotos).
 * Liest die Medien in der Reihenfolge des Beitrags; Bilder → „Bilder/NJ Video“, Videos → „Video/<Seite>“ mit Verlauf.
 */
object NjPostMedia {
    data class Item(val url: String, val thumb: String, val isVideo: Boolean)

    data class Post(val site: String, val author: String?, val items: List<Item>)

    data class Saving(val done: Int, val failed: Int, val total: Int, val finished: Boolean, val paths: List<String> = emptyList())

    private const val MAX = 30
    private const val NOTIF_ID = 42_800
    val saving = MutableStateFlow<Saving?>(null)
    private var job: Job? = null

    private fun isFacebook(u: String) = Regex("""(?i)^https?://([a-z0-9-]+\.)*(facebook\.com|fb\.com)/""").containsMatchIn(u)

    /** Nur Beiträge, die Bilder enthalten können – keine Reels, Storys und reinen Videolinks. */
    fun canPick(url: String): Boolean {
        val u = url.trim()
        val path = u.substringBefore('?').lowercase()
        if (listOf("/stories", "/story.php", "/reel/", "/reels/", "/tv/", "/watch", "/videos/", "/live/", "video.php", "/share/v/", "/share/r/").any { it in path }) return false
        return when {
            NjRescue.isInstagram(u) -> "/p/" in path || "/share/" in path
            NjRescue.isThreads(u) -> "/post/" in path || "/share/" in path
            isFacebook(u) -> path.substringAfter("://").substringAfter('/', "").isNotBlank()
            Regex("""(?i)^https?://([a-z0-9-]+\.)*(x|twitter)\.com/""").containsMatchIn(u) -> "/status/" in path
            Regex("""(?i)^https?://([a-z0-9-]+\.)*tiktok\.com/""").containsMatchIn(u) -> "/photo/" in path
            else -> false
        }
    }

    fun siteOf(url: String): String =
        when {
            NjRescue.isInstagram(url) -> "Instagram"
            NjRescue.isThreads(url) -> "Threads"
            isFacebook(url) -> "Facebook"
            url.contains("tiktok.com", true) -> "TikTok"
            else -> "X"
        }

    // ---------- Lesen ----------

    private fun JsonElement?.str(key: String): String? = ((this as? JsonObject)?.get(key) as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

    private fun JsonElement?.arr(key: String): JsonArray? = (this as? JsonObject)?.get(key) as? JsonArray

    private fun JsonElement?.obj(key: String): JsonObject? = (this as? JsonObject)?.get(key) as? JsonObject

    /** Ein Medium aus der Instagram-API (image_versions2/video_versions) oder GraphQL (display_url/video_url). */
    private fun item(n: JsonElement): Item? {
        val image = n.obj("image_versions2").arr("candidates")?.firstOrNull().str("url") ?: n.str("display_url")
        val video = n.arr("video_versions")?.firstOrNull().str("url") ?: n.str("video_url")
        return when {
            video != null -> Item(video, image.orEmpty(), true)
            image != null -> Item(image, image, false)
            else -> null
        }
    }

    /** Ersten Beitrag suchen: Karussell (carousel_media / edge_sidecar_to_children) oder einzelnes Medium. */
    private fun find(e: JsonElement, depth: Int = 0): List<Item>? {
        if (depth > 12) return null
        if (e is JsonObject) {
            e.arr("carousel_media")?.mapNotNull { item(it) }?.takeIf { it.isNotEmpty() }?.let { return it }
            e.obj("edge_sidecar_to_children").arr("edges")?.mapNotNull { x -> x.obj("node")?.let { item(it) } }?.takeIf { it.isNotEmpty() }?.let { return it }
            item(e)?.let { return listOf(it) }
            return e.values.firstNotNullOfOrNull { find(it, depth + 1) }
        }
        if (e is JsonArray) return e.firstNotNullOfOrNull { find(it, depth + 1) }
        return null
    }

    /** Antwort der Instagram-API in der Reihenfolge des Beitrags; null, wenn es kein JSON ist oder nichts enthält. */
    fun parseInstagram(body: String): List<Item>? =
        if (!body.trimStart().startsWith("{")) null
        else runCatching { find(Json.parseToJsonElement(body)) }.getOrNull()?.distinctBy { fileKey(it.url) }?.take(MAX)

    /** Gleiches Bild in verschiedenen Größen hat denselben Dateinamen. */
    fun fileKey(url: String) = url.substringBefore('?').substringAfterLast('/')

    private fun of(found: NjRescue.Found?, extra: List<String> = emptyList()): List<Item> {
        val videos = found?.videos.orEmpty().mapIndexed { i, v -> Item(v, found?.images?.getOrNull(i).orEmpty(), true) }
        // Hat der Beitrag nur ein Video, ist das einzige Bild dessen Vorschaubild
        val covers = if (videos.isNotEmpty() && found?.images.orEmpty().size <= videos.size) found?.images.orEmpty().map(::fileKey).toSet() else emptySet()
        val images = (found?.images.orEmpty() + extra).filter { fileKey(it) !in covers }.map { Item(it, it, false) }
        return (videos + images).distinctBy { fileKey(it.url) }.take(MAX)
    }

    suspend fun load(context: Context, url: String): Post =
        withContext(Dispatchers.IO) {
            val site = siteOf(url)
            if (NjRescue.isInstagram(url)) {
                for (body in NjRescue.instagramBodies(url)) {
                    val items = parseInstagram(body) ?: continue
                    return@withContext Post(site, NjRescue.parse(body).author, items)
                }
                runCatching { NjRescue.findInstagram(url) }.getOrNull()?.let { f -> of(f).takeIf { it.isNotEmpty() }?.let { return@withContext Post(site, f.author, it) } }
            }
            if (NjRescue.isThreads(url))
                runCatching { NjRescue.findThreads(url, all = true) }.getOrNull()?.let { f -> of(f).takeIf { it.isNotEmpty() }?.let { return@withContext Post(site, f.author, it) } }
            // Facebook, X, TikTok und Rest: Vorschaubilder der Seite + unsichtbarer Browser
            val preview = runCatching { NjImages.previewUrls(url) }.getOrDefault(emptyList())
            val web = if (site == "X") null else runCatching { NjWebGrab.find(context, url, allImages = true) }.getOrNull()
            Post(site, web?.author, of(web, preview))
        }

    // ---------- Speichern ----------

    fun save(context: Context, post: Post, source: String, items: List<Item>) {
        if (job?.isActive == true || items.isEmpty()) return
        val app = context.applicationContext
        val stamp = java.text.SimpleDateFormat("yyyy-MM-dd HH.mm.ss", java.util.Locale.US).format(java.util.Date())
        val title = NjSmartDl.safe(listOfNotNull(post.site, post.author?.let { "@$it" }, stamp).joinToString(" "))
        saving.value = Saving(0, 0, items.size, false)
        job =
            App.applicationScope.launch(Dispatchers.IO) {
                val paths = mutableListOf<String>()
                var failed = 0
                items.forEachIndexed { i, m ->
                    if (!isActive) return@launch
                    val name = if (items.size > 1) "$title ${i + 1}" else title
                    val p = runCatching { if (m.isVideo) saveVideo(app, post, source, m, name) else saveImage(app, post, m, name) }.getOrNull()
                    if (!isActive) return@launch
                    if (p != null) paths += p else failed++
                    saving.value = Saving(paths.size, failed, items.size, false, paths.toList())
                    NotificationUtil.notifyProgress(
                        title = "🖼️ " + post.site,
                        notificationId = NOTIF_ID,
                        progress = (paths.size + failed) * 100 / items.size,
                        text = app.getString(R.string.nj_pin_saving, paths.size + failed, items.size),
                    )
                }
                saving.value = Saving(paths.size, failed, items.size, true, paths.toList())
                NotificationUtil.finishNotification(
                    notificationId = NOTIF_ID,
                    title = "🖼️ " + post.site,
                    text = app.getString(R.string.nj_post_saved, paths.size),
                )
            }
    }

    fun cancel() {
        job?.cancel()
        saving.value = null
        NotificationUtil.cancelNotification(NOTIF_ID)
    }

    private fun referer(site: String) =
        when (site) {
            "Instagram" -> "https://www.instagram.com/"
            "Threads" -> "https://www.threads.com/"
            "Facebook" -> "https://www.facebook.com/"
            "TikTok" -> "https://www.tiktok.com/"
            else -> "https://x.com/"
        }

    private fun saveImage(app: Context, post: Post, m: Item, name: String): String? {
        val tmp = File.createTempFile("nj_post", ".img", app.cacheDir)
        try {
            if (!NjRescue.fetch(m.url, referer(post.site), tmp, minBytes = 3_000)) return null
            val b = tmp.readBytes()
            val ext = imageExt(b) ?: return null
            return NjImages.saveImage(app, b, name, ext)
        } finally {
            tmp.delete()
        }
    }

    /** Bildart am Dateianfang erkennen; null = kein Bild (z. B. Fehlerseite). */
    fun imageExt(b: ByteArray): String? =
        when {
            b.size > 12 && String(b, 8, 4, Charsets.ISO_8859_1) == "WEBP" -> "webp"
            b.size > 4 && b[0] == 0x89.toByte() && b[1] == 'P'.code.toByte() -> "png"
            b.size > 4 && b[0] == 0xFF.toByte() && b[1] == 0xD8.toByte() -> "jpg"
            else -> null
        }

    private fun saveVideo(app: Context, post: Post, source: String, m: Item, name: String): String? {
        val dir = File(App.videoDownloadDir, post.site).apply { mkdirs() }
        val f = File(dir, "$name.mp4")
        if (!NjRescue.fetch(m.url, referer(post.site), f)) {
            f.delete()
            return null
        }
        MediaScannerConnection.scanFile(app, arrayOf(f.absolutePath), null, null)
        runCatching {
            DatabaseUtil.insertInfo(
                DownloadedVideoInfo(id = 0, videoTitle = name, videoAuthor = post.author ?: post.site, videoUrl = source, thumbnailUrl = m.thumb, videoPath = f.absolutePath, extractor = post.site)
            )
        }
        return f.absolutePath
    }
}
