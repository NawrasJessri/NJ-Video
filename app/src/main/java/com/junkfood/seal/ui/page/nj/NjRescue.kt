package com.junkfood.seal.ui.page.nj

import android.content.Context
import android.webkit.CookieManager
import com.junkfood.seal.App
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.util.DatabaseUtil
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import java.math.BigInteger
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * 4.3.2: Rettung für Instagram- und Threads-Links, wenn yt-dlp scheitert
 * (Threads kennt yt-dlp gar nicht, Instagram verlangt ohne Anmeldung oft „login required“).
 * Liest die Medienadressen selbst (Instagram-API mit Anmeldung aus dem Story-Browser, GraphQL, Embed-Seite,
 * Threads-Seite) und speichert Video bzw. Bild – ohne Einrichtung durch den Nutzer.
 */
object NjRescue {
    const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    private const val IG_APP = "936619743392459"
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

    private val client by lazy {
        OkHttpClient.Builder().connectTimeout(12, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).followRedirects(true).build()
    }

    fun isInstagram(url: String) = Regex("""(?i)^https?://([a-z0-9-]+\.)*instagram\.com/""").containsMatchIn(url.trim())

    fun isThreads(url: String) = Regex("""(?i)^https?://([a-z0-9-]+\.)*threads\.(net|com)/""").containsMatchIn(url.trim())

    fun handles(url: String) = isInstagram(url) || isThreads(url)

    fun igCode(url: String): String? = Regex("""instagram\.com/(?:[^/?#]+/)?(?:p|reels?|tv)/([A-Za-z0-9_-]+)""").find(url)?.groupValues?.get(1)

    /** Instagram-Kurzcode → Medien-ID (wie yt-dlp: die ersten 11 Zeichen zur Basis 64). */
    fun igMediaId(code: String): String =
        code.take(11).fold(BigInteger.ZERO) { acc, c -> acc.multiply(BigInteger.valueOf(64)).add(BigInteger.valueOf(ALPHABET.indexOf(c).toLong())) }.toString()

    // ---------- Anmeldung aus dem Story-Browser an yt-dlp weitergeben ----------

    /** Ist der Nutzer im eingebauten Story-Browser bei Instagram angemeldet, nutzt yt-dlp diese Anmeldung automatisch. */
    fun addCookies(req: YoutubeDLRequest, url: String) {
        if (!isInstagram(url)) return
        runCatching {
            val raw = CookieManager.getInstance().getCookie("https://www.instagram.com") ?: return
            if (!raw.contains("sessionid=")) return
            val file = File(App.context.cacheDir, "nj_ig_cookies.txt")
            file.writeText(netscape(raw, ".instagram.com"))
            req.addOption("--cookies", file.absolutePath)
        }
    }

    fun netscape(raw: String, domain: String): String {
        val expiry = System.currentTimeMillis() / 1000 + 30L * 24 * 3600
        return buildString {
            append("# Netscape HTTP Cookie File\n")
            raw.split(";").map { it.trim() }.filter { it.contains('=') }.forEach { c ->
                val name = c.substringBefore('=').trim()
                val value = c.substringAfter('=').trim()
                if (name.isNotEmpty()) append("$domain\tTRUE\t/\tTRUE\t$expiry\t$name\t$value\n")
            }
        }
    }

    // ---------- Medien finden ----------

    data class Found(val videos: List<String>, val images: List<String>, val author: String?)

    /** Escapes aus eingebettetem JSON entfernen (auch doppelt maskiert in Embed-Seiten). */
    fun unescape(s: String): String =
        s.replace(Regex("""\\+/"""), "/")
            .replace(Regex("""\\+u0026"""), "&")
            .replace(Regex("""\\+u003[cC]"""), "<")
            .replace(Regex("""\\+u003[eE]"""), ">")
            .replace(Regex("""\\+""""), "\"")
            .replace("&amp;", "&")

    private fun key(u: String) = u.substringBefore('?')

    /** Medienadressen aus einer Antwort (API-JSON, GraphQL, Embed- oder Threads-Seite). */
    fun parse(text: String, firstOnly: Boolean = false): Found {
        val t = unescape(text)
        val videos = LinkedHashMap<String, String>()
        Regex(""""video_versions"\s*:\s*\[\s*\{[^\]]*?"url"\s*:\s*"(https:[^"]+)"""").findAll(t).forEach { videos.putIfAbsent(key(it.groupValues[1]), it.groupValues[1]) }
        Regex(""""video_url"\s*:\s*"(https:[^"]+)"""").findAll(t).forEach { videos.putIfAbsent(key(it.groupValues[1]), it.groupValues[1]) }
        Regex("""<meta[^>]+property=["']og:video(?::secure_url)?["'][^>]*content=["'](https:[^"']+)["']""").findAll(t).forEach { videos.putIfAbsent(key(it.groupValues[1]), it.groupValues[1]) }
        val images = LinkedHashMap<String, String>()
        Regex(""""image_versions2"\s*:\s*\{\s*"candidates"\s*:\s*\[\s*\{[^\]]*?"url"\s*:\s*"(https:[^"]+)"""").findAll(t).forEach { images.putIfAbsent(key(it.groupValues[1]), it.groupValues[1]) }
        Regex(""""display_url"\s*:\s*"(https:[^"]+)"""").findAll(t).forEach { images.putIfAbsent(key(it.groupValues[1]), it.groupValues[1]) }
        val author = Regex(""""username"\s*:\s*"([A-Za-z0-9._]{1,40})"""").find(t)?.groupValues?.get(1)
        val v = videos.values.toList().let { if (firstOnly) it.take(1) else it.take(10) }
        val i = images.values.toList().let { if (firstOnly) it.take(1) else it.take(10) }
        return Found(v, i, author)
    }

    private fun get(url: String, headers: Map<String, String> = emptyMap(), cookieFor: String? = null): Pair<String, String>? =
        runCatching {
                val b = Request.Builder().url(url).header("User-Agent", UA).header("Accept-Language", "ar,de;q=0.8,en;q=0.6")
                headers.forEach { (k, v) -> b.header(k, v) }
                (cookieFor ?: url).let { CookieManager.getInstance().getCookie(it) }?.takeIf { it.isNotBlank() }?.let { b.header("Cookie", it) }
                client.newCall(b.build()).execute().use { r -> if (r.isSuccessful) r.request.url.toString() to (r.body?.string() ?: "") else null }
            }
            .getOrNull()

    private fun igCsrf(): String? =
        runCatching { CookieManager.getInstance().getCookie("https://www.instagram.com") }.getOrNull()
            ?.let { Regex("""csrftoken=([^;]+)""").find(it)?.groupValues?.get(1) }

    fun findInstagram(url: String): Found? {
        val code = igCode(url) ?: return null
        val ig = "https://www.instagram.com/"
        val h = buildMap {
            put("X-IG-App-ID", IG_APP); put("X-ASBD-ID", "198387"); put("X-IG-WWW-Claim", "0")
            put("Origin", "https://www.instagram.com"); put("Referer", "https://www.instagram.com/p/$code/"); put("Accept", "*/*")
            igCsrf()?.let { put("X-CSRFToken", it) }
        }
        val vars = URLEncoder.encode("""{"shortcode":"$code","fetch_tagged_user_count":null,"hoisted_comment_id":null,"hoisted_reply_id":null}""", "UTF-8")
        val tries = listOf(
            "https://i.instagram.com/api/v1/media/${igMediaId(code)}/info/" to h,
            "https://www.instagram.com/graphql/query/?doc_id=8845758582119845&variables=$vars" to h,
            "https://www.instagram.com/p/$code/embed/captioned/" to emptyMap(),
            "https://www.instagram.com/p/$code/" to emptyMap(),
        )
        var imagesOnly: Found? = null
        for ((u, hd) in tries) {
            val body = get(u, hd, ig)?.second ?: continue
            val f = parse(body)
            if (f.videos.isNotEmpty()) return f
            if (imagesOnly == null && f.images.isNotEmpty() && !u.endsWith("/p/$code/")) imagesOnly = f
        }
        return imagesOnly
    }

    fun findThreads(url: String): Found? {
        var (final, html) = get(url) ?: return null
        if (!final.contains("/post/")) {
            Regex("""https:(?:\\?/){2}www\.threads\.(?:net|com)(?:\\?/)@[A-Za-z0-9._]+(?:\\?/)post(?:\\?/)[A-Za-z0-9_-]+""").find(html)?.value
                ?.replace("\\/", "/")
                ?.let { get(it) }?.let { final = it.first; html = it.second }
        }
        val f = parse(html, firstOnly = true)
        val author = Regex("""threads\.(?:net|com)/@([A-Za-z0-9._]+)""").find(final)?.groupValues?.get(1) ?: f.author
        return f.copy(author = author).takeIf { it.videos.isNotEmpty() || it.images.isNotEmpty() }
    }

    // ---------- Laden und speichern ----------

    private fun fetch(url: String, referer: String, to: File, ua: String = UA): Boolean =
        runCatching {
                val req = Request.Builder().url(url).header("User-Agent", ua).header("Referer", referer)
                runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()?.takeIf { it.isNotBlank() }?.let { req.header("Cookie", it) }
                client.newCall(req.build()).execute().use { r ->
                    if (!r.isSuccessful) return false
                    r.body?.byteStream()?.use { input -> to.outputStream().use { input.copyTo(it) } }
                }
                to.length() > 10_000
            }
            .getOrDefault(false)

    data class Saved(val path: String, val title: String, val site: String)

    /** Versucht den Link selbst zu laden. Ergebnis: erste gespeicherte Datei oder null. */
    suspend fun download(context: Context, url: String, audio: Boolean): Saved? =
        withContext(Dispatchers.IO) {
            val ig = isInstagram(url)
            val site = if (ig) "Instagram" else "Threads"
            // 1) direkt lesen, 2) unsichtbarer Browser (echte Seite mit JS, Weiterleitungen, Anmeldung)
            val direct = runCatching { if (ig) findInstagram(url) else findThreads(url) }.getOrNull()
            val found =
                if (direct != null && direct.videos.isNotEmpty()) direct
                else NjWebGrab.find(context, url)?.takeIf { it.videos.isNotEmpty() || direct == null } ?: direct
            found ?: return@withContext null
            val referer = if (ig) "https://www.instagram.com/" else "https://www.threads.com/"
            val stamp = java.text.SimpleDateFormat("yyyy-MM-dd HH.mm.ss", java.util.Locale.US).format(java.util.Date())
            val title = listOfNotNull(site, found.author?.let { "@$it" }, stamp).joinToString(" ")
            var first: String? = null
            if (found.videos.isNotEmpty()) {
                found.videos.forEachIndexed { i, v ->
                    val name = NjSmartDl.safe(if (found.videos.size > 1) "$title ${i + 1}" else title)
                    val dir = File(App.videoDownloadDir, site).apply { mkdirs() }
                    val mp4 = File(dir, "$name.mp4")
                    if (!fetch(v, referer, mp4) && !fetch(v, referer, mp4, NjWebGrab.UA)) { mp4.delete(); return@forEachIndexed }
                    var out = mp4
                    if (audio) {
                        val adir = File(App.audioDownloadDir, site).apply { mkdirs() }
                        val mp3 = File(adir, "$name.mp3")
                        if (NjFfmpeg.run(context, listOf("-i", mp4.absolutePath, "-vn", "-c:a", "libmp3lame", "-q:a", "2", mp3.absolutePath), NjFfmpeg.durationMs(mp4.absolutePath)) && mp3.length() > 1000) {
                            mp4.delete(); out = mp3
                        } else mp3.delete()
                    }
                    android.media.MediaScannerConnection.scanFile(context, arrayOf(out.absolutePath), null, null)
                    runCatching {
                        DatabaseUtil.insertInfo(
                            DownloadedVideoInfo(id = 0, videoTitle = name, videoAuthor = found.author ?: site, videoUrl = url, thumbnailUrl = found.images.firstOrNull().orEmpty(), videoPath = out.absolutePath, extractor = site)
                        )
                    }
                    if (first == null) first = out.absolutePath
                }
            } else {
                found.images.forEachIndexed { i, img ->
                    val tmp = File(context.cacheDir, "nj_rescue.img")
                    if (!fetch(img, referer, tmp)) { tmp.delete(); return@forEachIndexed }
                    val bytes = tmp.readBytes().also { tmp.delete() }
                    val ext = if (bytes.size > 12 && String(bytes, 8, 4) == "WEBP") "webp" else if (bytes[0] == 0x89.toByte()) "png" else "jpg"
                    val p = NjImages.saveImage(context, bytes, NjSmartDl.safe(if (found.images.size > 1) "$title ${i + 1}" else title), ext)
                    if (first == null) first = p
                }
            }
            first?.let { Saved(it, title, site) }
        }
}

/**
 * Unsichtbarer Browser: öffnet den Beitrag wie ein Besucher (JS, Weiterleitungen wie /share/…, Cookies)
 * und liest die Video-Adresse aus dem <video>-Element bzw. aus den geladenen CDN-Anfragen.
 */
object NjWebGrab {
    const val UA = NjRescue.UA

    private const val JS =
        "(function(){var v=[].slice.call(document.querySelectorAll('video')).map(function(e){return e.currentSrc||e.src||''})" +
            ".filter(function(s){return s.indexOf('http')==0});" +
            "var m=function(p){var e=document.querySelector('meta[property=\"'+p+'\"]');return e?e.content:''};" +
            "var i=[].slice.call(document.querySelectorAll('img')).filter(function(e){return e.naturalWidth>=500&&/cdninstagram|fbcdn/.test(e.src)}).map(function(e){return e.src});" +
            "return JSON.stringify({v:v,ov:m('og:video'),oi:m('og:image'),i:i,u:location.href});})()"

    suspend fun find(context: Context, url: String, timeoutMs: Long = 25_000): NjRescue.Found? =
        kotlinx.coroutines.withTimeoutOrNull(timeoutMs) {
            withContext(Dispatchers.Main) {
                val web = runCatching { android.webkit.WebView(context.applicationContext) }.getOrNull() ?: return@withContext null
                val seen = java.util.Collections.synchronizedList(mutableListOf<NjFbMedia.Media>())
                try {
                    web.settings.javaScriptEnabled = true
                    web.settings.domStorageEnabled = true
                    web.settings.mediaPlaybackRequiresUserGesture = false
                    web.settings.userAgentString = UA
                    web.settings.blockNetworkImage = false
                    CookieManager.getInstance().setAcceptCookie(true)
                    web.webViewClient =
                        object : android.webkit.WebViewClient() {
                            override fun shouldInterceptRequest(view: android.webkit.WebView, request: android.webkit.WebResourceRequest): android.webkit.WebResourceResponse? {
                                val u = request.url.toString()
                                val k = NjFbMedia.classify(u)
                                if (k == NjFbMedia.Kind.Progressive || k == NjFbMedia.Kind.Video) seen += NjFbMedia.Media(NjFbMedia.clean(u), k)
                                return null
                            }

                            override fun shouldOverrideUrlLoading(view: android.webkit.WebView, request: android.webkit.WebResourceRequest): Boolean {
                                val s = request.url.scheme.orEmpty()
                                return s != "http" && s != "https" // App-Links (barcelona://, intent://) nicht öffnen
                            }
                        }
                    web.layout(0, 0, 1080, 1920)
                    web.loadUrl(url)
                    var result: NjRescue.Found? = null
                    repeat(22) {
                        kotlinx.coroutines.delay(1000)
                        val raw = kotlinx.coroutines.suspendCancellableCoroutine<String?> { cont ->
                            web.evaluateJavascript(JS) { r -> if (cont.isActive) cont.resume(r) {} }
                        }
                        val json = raw?.let { runCatching { org.json.JSONTokener(it).nextValue() as? String }.getOrNull() }
                        val o = json?.let { runCatching { org.json.JSONObject(it) }.getOrNull() }
                        val vids = mutableListOf<String>()
                        o?.optJSONArray("v")?.let { a -> for (i in 0 until a.length()) vids += a.optString(i) }
                        o?.optString("ov")?.takeIf { it.startsWith("http") }?.let { vids += it }
                        synchronized(seen) { seen.filter { it.kind == NjFbMedia.Kind.Progressive }.forEach { vids += it.url } }
                        val imgs = mutableListOf<String>()
                        o?.optJSONArray("i")?.let { a -> for (i in 0 until a.length()) imgs += a.optString(i) }
                        o?.optString("oi")?.takeIf { it.startsWith("http") }?.let { imgs += it }
                        val author = o?.optString("u")?.let { Regex("""/@([A-Za-z0-9._]+)""").find(it)?.groupValues?.get(1) }
                        if (vids.isNotEmpty()) {
                            result = NjRescue.Found(vids.distinct().take(1), imgs.distinct().take(1), author)
                            return@withContext result
                        }
                        // nach 12 s ohne Video: Bilder genügen (reiner Bild-Beitrag)
                        if (it >= 12 && imgs.isNotEmpty()) result = NjRescue.Found(emptyList(), imgs.distinct().take(10), author)
                    }
                    result
                } finally {
                    runCatching { web.stopLoading(); web.destroy() }
                }
            }
        }
}
