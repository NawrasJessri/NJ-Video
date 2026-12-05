package com.junkfood.seal.ui.page.nj

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.util.DatabaseUtil
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

/**
 * 3.3.0: Facebook-Stories laden. yt-dlp unterstützt Stories nicht (nur mit Anmeldung sichtbar).
 * Deshalb: Facebook in einem eingebauten Browser (Anmeldung bleibt auf dem Gerät), die App erkennt
 * Video/Ton/Bild der gerade gezeigten Story und speichert sie.
 */
object NjFbMedia {
    enum class Kind { Video, Audio, Progressive, Image, None }

    data class Media(val url: String, val kind: Kind, val time: Long = System.currentTimeMillis())

    private val cdn = Regex("""^https://[^/]*(fbcdn\.net|cdninstagram\.com)/""")

    /** Entfernt Byte-Bereiche, damit die ganze Datei geladen wird. */
    fun clean(url: String): String =
        url.replace(Regex("""[?&](bytestart|byteend)=\d+"""), "").let { u ->
            if (!u.contains('?') && u.contains('&')) u.replaceFirst('&', '?') else u
        }

    /** Kodierungs-Kennzeichen aus dem „efg“-Parameter (Base64-JSON), z. B. „dash_…_audio“. */
    fun tag(url: String): String =
        runCatching {
                val efg = Regex("""[?&]efg=([^&]+)""").find(url)?.groupValues?.get(1) ?: return ""
                val raw = java.net.URLDecoder.decode(efg, "UTF-8")
                val json = String(Base64.decode(raw, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING))
                Regex(""""vencode_tag"\s*:\s*"([^"]*)"""").find(json)?.groupValues?.get(1).orEmpty()
            }
            .getOrDefault("")

    fun classify(url: String, tag: String = tag(url)): Kind {
        if (!cdn.containsMatchIn(url)) return Kind.None
        val path = url.substringBefore('?').lowercase()
        return when {
            path.endsWith(".mp4") || path.endsWith(".m4a") || path.endsWith(".m4v") ->
                when {
                    tag.contains("audio", true) || path.endsWith(".m4a") -> Kind.Audio
                    tag.contains("dash", true) -> Kind.Video
                    else -> Kind.Progressive
                }
            path.endsWith(".jpg") || path.endsWith(".jpeg") || path.endsWith(".webp") || path.endsWith(".png") -> Kind.Image
            else -> Kind.None
        }
    }

    /**
     * Wählt aus dem, was die Seite gerade zeigt (JS) und was geladen wurde (Netz), die Story:
     * sichtbares Video mit echter Adresse → sonst neuestes Video (+ Ton) → sonst größtes Bild.
     */
    fun pick(pageVideo: String?, pageImage: String?, seen: List<Media>, now: Long = System.currentTimeMillis()): List<Media> {
        if (!pageVideo.isNullOrBlank() && pageVideo.startsWith("http")) return listOf(Media(clean(pageVideo), Kind.Progressive))
        val recent = seen.filter { now - it.time < 45_000 }
        recent.lastOrNull { it.kind == Kind.Progressive }?.let { return listOf(it) }
        val v = recent.lastOrNull { it.kind == Kind.Video }
        if (v != null) return listOfNotNull(v, recent.lastOrNull { it.kind == Kind.Audio })
        if (!pageImage.isNullOrBlank() && pageImage.startsWith("http")) return listOf(Media(pageImage, Kind.Image))
        return emptyList()
    }
}

/** Anmeldung bei Facebook: Cookie „c_user“ ist nur nach dem Einloggen gesetzt (bleibt auf dem Gerät). */
object NjFbLogin {
    const val LOGIN_URL = "https://m.facebook.com/login/"
    /** Normales Chrome für Android – mit WebView-Kennung („wv“) zeigt Facebook oft nur „App öffnen“ statt der Anmeldung. */
    const val UA = "Mozilla/5.0 (Linux; Android 14; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    fun loggedIn(): Boolean =
        runCatching { CookieManager.getInstance().getCookie("https://m.facebook.com")?.contains("c_user=") == true }.getOrDefault(false)
}

class NjFbStoriesActivity : ComponentActivity() {
    companion object {
        const val EXTRA_URL = "nj_fb_url"

        fun open(context: Context, url: String? = null) {
            context.startActivity(
                Intent(context, NjFbStoriesActivity::class.java).putExtra(EXTRA_URL, url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val wanted = intent.getStringExtra(EXTRA_URL)?.takeIf { it.contains("facebook.com") } ?: "https://m.facebook.com/"
        // Nicht angemeldet → direkt die Anmeldeseite, danach zurück zur gewünschten Seite
        val start = if (NjFbLogin.loggedIn()) wanted
            else NjFbLogin.LOGIN_URL + "?next=" + android.net.Uri.encode(wanted)
        setContent { NjFbStoriesScreen(start) { finish() } }
    }
}

private const val PAGE_JS =
    """(function(){function vis(e){var r=e.getBoundingClientRect();return r.width>80&&r.height>80&&r.bottom>0&&r.right>0&&r.top<innerHeight&&r.left<innerWidth?r.width*r.height:0}
var v='',bv=0;document.querySelectorAll('video').forEach(function(e){var a=vis(e),s=e.currentSrc||e.src||'';if(a>bv){bv=a;v=s}});
var i='',bi=0;document.querySelectorAll('img').forEach(function(e){var a=vis(e),s=e.currentSrc||e.src||'';if(s.indexOf('fbcdn')>0&&a>bi&&e.naturalWidth>300){bi=a;i=s}});
return JSON.stringify([v,i]);})()"""

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun NjFbStoriesScreen(startUrl: String, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var web by remember { mutableStateOf<WebView?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val seen = remember { java.util.Collections.synchronizedList(mutableListOf<NjFbMedia.Media>()) }
    var lastPage by remember { mutableStateOf("") }
    var loggedIn by remember { mutableStateOf(NjFbLogin.loggedIn()) }
    val navy = Color(0xFF0B1D36)

    BackHandler { if (web?.canGoBack() == true) web?.goBack() else onClose() }

    Box(Modifier.fillMaxSize().background(navy)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("✕", color = Color.White, fontSize = 20.sp, modifier = Modifier.clip(CircleShape).clickable { onClose() }.padding(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.nj_fb_title), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                    Text(stringResource(R.string.nj_fb_hint), color = Color(0xFFC7D2E6), fontSize = 11.sp, maxLines = 2)
                }
                Text("⟳", color = Color.White, fontSize = 20.sp, modifier = Modifier.clip(CircleShape).clickable { web?.reload() }.padding(8.dp))
            }
            AndroidView(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                factory = { ctx ->
                    CookieManager.getInstance().setAcceptCookie(true)
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.userAgentString = NjFbLogin.UA
                        settings.javaScriptCanOpenWindowsAutomatically = true
                        settings.setSupportMultipleWindows(false)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        webViewClient =
                            object : WebViewClient() {
                                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                                    val u = request.url.toString()
                                    val k = NjFbMedia.classify(u)
                                    if (k == NjFbMedia.Kind.Video || k == NjFbMedia.Kind.Audio || k == NjFbMedia.Kind.Progressive) {
                                        val c = NjFbMedia.clean(u)
                                        synchronized(seen) {
                                            seen.removeAll { it.url == c }
                                            seen += NjFbMedia.Media(c, k)
                                            if (seen.size > 40) seen.removeAt(0)
                                        }
                                    }
                                    return null
                                }

                                override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
                                    // Neue Story → alte Funde verwerfen
                                    if (url != lastPage) { lastPage = url; synchronized(seen) { seen.clear() } }
                                }

                                override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) { message = null }

                                override fun onPageFinished(view: WebView, url: String) {
                                    CookieManager.getInstance().flush()
                                    loggedIn = NjFbLogin.loggedIn()
                                }

                                // fb://, intent://, market:// kann der Browser nicht öffnen → im Browser bleiben
                                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                    val u = request.url
                                    if (u.scheme == "http" || u.scheme == "https") return false
                                    if (u.scheme == "intent") {
                                        runCatching { Intent.parseUri(u.toString(), Intent.URI_INTENT_SCHEME).getStringExtra("browser_fallback_url") }
                                            .getOrNull()?.takeIf { it.startsWith("http") }?.let { view.loadUrl(it) }
                                    }
                                    return true
                                }
                            }
                        loadUrl(startUrl)
                        web = this
                    }
                },
            )
            Column(
                Modifier.padding(horizontal = 16.dp, vertical = 10.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!loggedIn) {
                    Text(stringResource(R.string.nj_fb_login_needed), color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center)
                    Text(
                        stringResource(R.string.nj_fb_login),
                        color = navy, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp,
                        modifier = Modifier.clip(RoundedCornerShape(22.dp)).background(Color.White)
                            .clickable { web?.loadUrl(NjFbLogin.LOGIN_URL) }.padding(horizontal = 24.dp, vertical = 10.dp),
                    )
                    return@Column
                }
                message?.let {
                    Text(it, color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xE6141A26)).padding(horizontal = 14.dp, vertical = 8.dp))
                }
                Row(
                    Modifier.clip(RoundedCornerShape(26.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFFF6CF72), Color(0xFFD48A1C))))
                        .clickable(enabled = !busy) {
                            val w = web ?: return@clickable
                            busy = true
                            w.evaluateJavascript(PAGE_JS) { res ->
                                val arr = runCatching { JSONArray(JSONObject("{\"a\":$res}").getString("a")) }.getOrNull()
                                val media = NjFbMedia.pick(arr?.optString(0), arr?.optString(1), synchronized(seen) { seen.toList() })
                                scope.launch {
                                    message = if (media.isEmpty()) w.context.getString(R.string.nj_fb_none)
                                    else NjFbSaver.save(w.context, media, w.url.orEmpty()).let { ok ->
                                        w.context.getString(if (ok) R.string.nj_fb_saved else R.string.nj_fb_failed)
                                    }
                                    busy = false
                                }
                            }
                        }
                        .padding(horizontal = 26.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = navy, strokeWidth = 2.dp)
                    Text(stringResource(R.string.nj_fb_download), color = navy, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                }
            }
        }
    }
}

/** Speichert die erkannte Story (Video ggf. aus Bild + Ton zusammengefügt, sonst Bild). */
object NjFbSaver {
    private val client by lazy { OkHttpClient.Builder().readTimeout(60, TimeUnit.SECONDS).build() }
    private const val UA = NjFbLogin.UA

    private fun fetch(url: String, page: String, to: File): Boolean =
        runCatching {
                val req = Request.Builder().url(url).header("User-Agent", UA).header("Referer", "https://m.facebook.com/")
                CookieManager.getInstance().getCookie(url)?.let { req.header("Cookie", it) }
                client.newCall(req.build()).execute().use { r ->
                    if (!r.isSuccessful) return false
                    r.body?.byteStream()?.use { input -> to.outputStream().use { input.copyTo(it) } }
                }
                to.length() > 10_000
            }
            .getOrDefault(false)

    suspend fun save(context: Context, media: List<NjFbMedia.Media>, page: String): Boolean =
        withContext(Dispatchers.IO) {
            val stamp = java.text.SimpleDateFormat("yyyy-MM-dd HH.mm.ss", java.util.Locale.US).format(java.util.Date())
            val name = "Facebook Story $stamp"
            val first = media.first()
            if (first.kind == NjFbMedia.Kind.Image) {
                val tmp = File(context.cacheDir, "nj_fb.img")
                if (!fetch(first.url, page, tmp)) return@withContext false
                val bytes = tmp.readBytes().also { tmp.delete() }
                val ext = if (String(bytes, 8, 4) == "WEBP") "webp" else if (bytes[0] == 0x89.toByte()) "png" else "jpg"
                return@withContext NjImages.saveImage(context, bytes, name, ext) != null
            }
            val dir = File(App.videoDownloadDir, "Facebook").apply { mkdirs() }
            val out = File(dir, "$name.mp4")
            val ok =
                if (media.size >= 2) {
                    val v = File(context.cacheDir, "nj_fb_v.mp4")
                    val a = File(context.cacheDir, "nj_fb_a.mp4")
                    val got = fetch(media[0].url, page, v) && fetch(media[1].url, page, a)
                    val merged = got && NjFfmpeg.run(context, listOf("-i", v.absolutePath, "-i", a.absolutePath, "-map", "0:v:0", "-map", "1:a:0", "-c", "copy", "-movflags", "+faststart", out.absolutePath), NjFfmpeg.durationMs(v.absolutePath))
                    if (!merged && v.exists() && v.length() > 10_000) v.copyTo(out, overwrite = true)
                    v.delete(); a.delete()
                    out.exists() && out.length() > 10_000
                } else fetch(first.url, page, out)
            if (!ok) { out.delete(); return@withContext false }
            android.media.MediaScannerConnection.scanFile(context, arrayOf(out.absolutePath), null, null)
            runCatching {
                DatabaseUtil.insertInfo(
                    DownloadedVideoInfo(id = 0, videoTitle = name, videoAuthor = "Facebook", videoUrl = page, thumbnailUrl = "", videoPath = out.absolutePath, extractor = "Facebook")
                )
            }
            true
        }
}
