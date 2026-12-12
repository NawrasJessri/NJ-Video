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
import androidx.lifecycle.lifecycleScope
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

    private const val DESKTOP_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    private const val PREF_DESKTOP = "nj_fb_desktop"

    fun ua(desktop: Boolean) = if (desktop) DESKTOP_UA else UA

    /** Liste der Stories (Facebook bestimmt das Aussehen). */
    fun storiesUrl(desktop: Boolean) = if (desktop) "https://www.facebook.com/stories/" else "https://m.facebook.com/stories/"

    fun loginUrl(desktop: Boolean) = if (desktop) "https://www.facebook.com/login/" else LOGIN_URL

    fun desktop(): Boolean = runCatching { com.junkfood.seal.util.PreferenceUtil.run { PREF_DESKTOP.getBoolean(false) } }.getOrDefault(false)

    fun setDesktop(on: Boolean) { com.junkfood.seal.util.PreferenceUtil.updateValue(PREF_DESKTOP, on) }

    fun loggedIn(): Boolean =
        runCatching { CookieManager.getInstance().let { cm -> listOf("https://m.facebook.com", "https://www.facebook.com").any { cm.getCookie(it)?.contains("c_user=") == true } } }.getOrDefault(false)
}

/** 3.4.0: Anmeldung bei Instagram: Cookie „sessionid“ (bleibt auf dem Gerät). */
object NjIgLogin {
    const val LOGIN_URL = "https://www.instagram.com/accounts/login/"
    /** Startseite mit der Story-Leiste oben. */
    const val STORIES_URL = "https://www.instagram.com/"

    fun loggedIn(): Boolean =
        runCatching { CookieManager.getInstance().getCookie("https://www.instagram.com")?.contains("sessionid=") == true }.getOrDefault(false)
}

/**
 * 3.3.3: Klassischer Browser (WebView direkt in einem LinearLayout statt in Compose eingebettet) –
 * in Compose hatte die Seite beim Laden die Höhe 0, Facebooks Cookie-/Anmelde-Dialog lag dann außerhalb (grauer Bildschirm).
 * Kopf- und Fußleiste bleiben Compose.
 */
class NjFbStoriesActivity : ComponentActivity() {
    companion object {
        const val EXTRA_URL = "nj_fb_url"
        const val EXTRA_IG = "nj_ig"

        fun open(context: Context, url: String? = null, instagram: Boolean = url?.contains("instagram.com", true) == true) {
            context.startActivity(
                Intent(context, NjFbStoriesActivity::class.java).putExtra(EXTRA_URL, url).putExtra(EXTRA_IG, instagram)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    private lateinit var web: WebView
    private val busy = mutableStateOf(false)
    private val message = mutableStateOf<String?>(null)
    private val loggedIn = mutableStateOf(false)
    private val progress = mutableStateOf(0)
    private val pageError = mutableStateOf<String?>(null)
    private val desktop = mutableStateOf(false)
    /** 4.3.1: Zähler der in dieser Sitzung gespeicherten Storys + „Alle laden“ */
    private val savedCount = mutableStateOf(0)
    private val allRunning = mutableStateOf(false)
    private val pageUrl = mutableStateOf("")
    private var autoSwitched = false
    private var autoMsg = false
    private val seen = java.util.Collections.synchronizedList(mutableListOf<NjFbMedia.Media>())
    private var lastPage = ""
    private var wanted: String? = null
    private var introView: android.view.View? = null
    private var frameView: android.widget.FrameLayout? = null
    private var igSheet: android.view.View? = null
    /** 3.4.0: gleicher Browser für Instagram-Stories */
    private var ig = false

    private fun siteLoggedIn() = if (ig) NjIgLogin.loggedIn() else NjFbLogin.loggedIn()

    private fun siteStories(): String = if (ig) NjIgLogin.STORIES_URL else NjFbLogin.storiesUrl(desktop.value)

    private fun siteLogin(): String = if (ig) NjIgLogin.LOGIN_URL else NjFbLogin.loginUrl(desktop.value)

    private fun str(fb: Int, insta: Int) = if (ig) insta else fb

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        onBackPressedDispatcher.addCallback(this, backCallback)
        ig = intent.getBooleanExtra(EXTRA_IG, false)
        wanted = intent.getStringExtra(EXTRA_URL)?.takeIf { it.contains(if (ig) "instagram.com" else "facebook.com") }
        desktop.value = NjFbLogin.desktop()
        loggedIn.value = siteLoggedIn()

        CookieManager.getInstance().setAcceptCookie(true)
        web = WebView(this)
        with(web.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            @Suppress("DEPRECATION") databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(false)
            loadWithOverviewMode = true
            useWideViewPort = true
            userAgentString = NjFbLogin.ua(desktop.value)
        }
        // App-Kennung im Header „X-Requested-With“ nicht senden – sonst erkennt Facebook den eingebetteten Browser
        runCatching {
            if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST))
                androidx.webkit.WebSettingsCompat.setRequestedWithHeaderOriginAllowList(web.settings, emptySet())
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
        web.webChromeClient = object : android.webkit.WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) { progress.value = newProgress }
        }
        web.webViewClient = object : WebViewClient() {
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
                if (url != lastPage) { lastPage = url; synchronized(seen) { seen.clear() } }
                pageUrl.value = url
            }

            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) { message.value = null; pageError.value = null }

            override fun onPageFinished(view: WebView, url: String) {
                CookieManager.getInstance().flush()
                val was = loggedIn.value
                loggedIn.value = siteLoggedIn()
                // Gerade angemeldet → direkt zur Liste der Stories (bzw. zum geteilten Story-Link)
                if (!was && loggedIn.value) view.post { view.loadUrl(afterLoginUrl()) }
                // Story-Liste an die Bildschirmbreite anpassen (Computer-Version zeigt sonst abgeschnittene Reihen)
                view.evaluateJavascript(FIT_JS, null)
                if (autoMsg) { autoMsg = false; message.value = getString(R.string.nj_fb_auto_mobile) }
                // Bleiben Storys trotzdem abgeschnitten → einmalig automatisch zur Handy-Version (4.3.1)
                if (desktop.value && !ig && !autoSwitched) view.postDelayed({
                    if (!isFinishing && desktop.value && !autoSwitched) view.evaluateJavascript(CUT_JS) { r ->
                        if (r == "true" && desktop.value && !autoSwitched) { autoSwitched = true; autoMsg = true; switchDesktop() }
                    }
                }, 3500)
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: android.webkit.WebResourceError) {
                if (request.isForMainFrame) pageError.value = error.description?.toString() ?: "Error ${error.errorCode}"
            }

            // fb://, intent://, market:// kann der Browser nicht öffnen → im Browser bleiben
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val u = request.url
                if (u.scheme in setOf("http", "https", "about", "data", "blob", "javascript")) return false
                if (u.scheme == "intent") {
                    runCatching { Intent.parseUri(u.toString(), Intent.URI_INTENT_SCHEME).getStringExtra("browser_fallback_url") }
                        .getOrNull()?.takeIf { it.startsWith("http") }?.let { view.loadUrl(it) }
                }
                return true
            }
        }

        fun compose(content: @Composable () -> Unit) =
            androidx.compose.ui.platform.ComposeView(this).apply { setContent(content) }

        val frame = android.widget.FrameLayout(this).apply { setBackgroundColor(0xFF0B1D36.toInt()); fitsSystemWindows = true }
        val root = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
        }
        val wrap = android.widget.LinearLayout.LayoutParams.MATCH_PARENT
        val wrapC = android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
        root.addView(compose { FbHeader() }, android.widget.LinearLayout.LayoutParams(wrap, wrapC))
        root.addView(web, android.widget.LinearLayout.LayoutParams(wrap, 0, 1f))
        root.addView(compose { FbFooter() }, android.widget.LinearLayout.LayoutParams(wrap, wrapC))
        frame.addView(root, android.widget.FrameLayout.LayoutParams(wrap, wrap))
        frameView = frame
        // Startbildschirm mit 3 Schritten, solange nicht angemeldet (3.3.4)
        if (!loggedIn.value && savedInstanceState == null) {
            introView = compose { FbIntro() }
            frame.addView(introView, android.widget.FrameLayout.LayoutParams(wrap, wrap))
        }
        setContentView(frame)

        if (savedInstanceState != null) web.restoreState(savedInstanceState)
        else if (loggedIn.value) web.loadUrl(afterLoginUrl())
    }

    /** Nach der Anmeldung: geteilter Story-Link oder die Liste der Stories. */
    private fun afterLoginUrl(): String {
        val u = wanted ?: siteStories()
        return if (desktop.value && !ig) u.replace("://m.facebook.com", "://www.facebook.com") else u
    }

    private fun startLogin() {
        introView?.let { (it.parent as? android.view.ViewGroup)?.removeView(it) }
        introView = null
        web.loadUrl(siteLogin())
    }

    @Composable
    private fun FbIntro() {
        Column(
            Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF101A2E), Color(0xFF0A2A33))))
                .clickable(enabled = false) {}.padding(horizontal = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                Text("✕", color = Color.White, fontSize = 20.sp, modifier = Modifier.clip(CircleShape).clickable { finish() }.padding(8.dp))
            }
            androidx.compose.foundation.layout.Spacer(Modifier.weight(0.6f))
            Box(
                Modifier.size(86.dp).clip(RoundedCornerShape(26.dp)).background(
                    if (ig) Brush.linearGradient(listOf(Color(0xFF833AB4), Color(0xFFE1306C), Color(0xFFF77737), Color(0xFFFCAF45)))
                    else Brush.linearGradient(listOf(Color(0xFF1877F2), Color(0xFF1877F2)))
                ),
                contentAlignment = Alignment.Center,
            ) {
                if (ig) Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(5.dp).clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFE1306C)).padding(9.dp).clip(CircleShape).background(Color.White).padding(4.dp).clip(CircleShape).background(Color(0xFFE1306C)))
                else Text("f", color = Color.White, fontSize = 58.sp, fontWeight = FontWeight.Black)
            }
            Text(stringResource(str(R.string.nj_fb_intro_title, R.string.nj_ig_intro_title)), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp))
            Text(stringResource(R.string.nj_fb_intro_sub), color = Color(0xCCFFFFFF), fontSize = 15.sp, textAlign = TextAlign.Center)
            Column(Modifier.fillMaxWidth().padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(R.string.nj_fb_step1, R.string.nj_fb_step2, R.string.nj_fb_step3).forEachIndexed { i, res ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0x1FFFFFFF))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(Modifier.size(30.dp).clip(CircleShape).background(Color(0xFFF6CF72)), contentAlignment = Alignment.Center) {
                            Text("${i + 1}", color = navy, fontWeight = FontWeight.Black, fontSize = 15.sp)
                        }
                        Text(stringResource(res), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }
            }
            Text(
                stringResource(str(R.string.nj_fb_intro_login, R.string.nj_ig_intro_login)),
                color = navy, fontWeight = FontWeight.Black, fontSize = 18.sp, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 24.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White)
                    .clickable { startLogin() }.padding(vertical = 16.dp),
            )
            Text(stringResource(R.string.nj_fb_intro_lock), color = Color(0xBFFFFFFF), fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
            androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            Text(
                stringResource(R.string.nj_fb_intro_desktop), color = Color(0xFFC7D2E6), fontSize = 13.sp, textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 18.dp).clip(RoundedCornerShape(14.dp)).clickable {
                    desktop.value = true
                    NjFbLogin.setDesktop(true)
                    web.settings.userAgentString = NjFbLogin.ua(true)
                    startLogin()
                }.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        web.saveState(outState)
    }

    @Deprecated("Deprecated in Java")
    /** 3.6.0: Highlights + „Alle speichern“ für das Konto der aktuellen Seite (Entwurf 4أ). */
    private fun openIgProfile() {
        val frame = frameView ?: return
        if (igSheet != null) return
        val user = NjIg.usernameFrom(web.url)
        igSheet = androidx.compose.ui.platform.ComposeView(this).apply {
            setContent { NjIgProfileSheet(user) { closeIgProfile() } }
        }
        frame.addView(igSheet, android.widget.FrameLayout.LayoutParams(android.widget.FrameLayout.LayoutParams.MATCH_PARENT, android.widget.FrameLayout.LayoutParams.MATCH_PARENT))
    }

    private fun closeIgProfile() {
        igSheet?.let { frameView?.removeView(it) }
        igSheet = null
    }

    /** 4.0: Zurück über den Dispatcher – onBackPressed() wird mit enableOnBackInvokedCallback nicht mehr aufgerufen. */
    private val backCallback = object : androidx.activity.OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            if (igSheet != null) {
                closeIgProfile()
                return
            }
            if (::web.isInitialized && web.canGoBack()) web.goBack()
            else {
                isEnabled = false
                onBackPressedDispatcher.onBackPressed()
            }
        }
    }

    override fun onPause() { super.onPause(); CookieManager.getInstance().flush() }

    override fun onDestroy() { runCatching { web.destroy() }; super.onDestroy() }

    @Composable
    private fun FbHeader() {
        Column(Modifier.fillMaxWidth().background(navy)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("✕", color = Color.White, fontSize = 20.sp, modifier = Modifier.clip(CircleShape).clickable { finish() }.padding(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(str(R.string.nj_fb_title, R.string.nj_ig_title)), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                    Text(stringResource(str(R.string.nj_fb_hint, R.string.nj_ig_hint)), color = Color(0xFFC7D2E6), fontSize = 11.sp, maxLines = 2)
                }
                if (loggedIn.value) Text(
                    stringResource(R.string.nj_fb_stories_btn), color = navy, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xFFF6CF72))
                        .clickable { web.loadUrl(siteStories()) }.padding(horizontal = 10.dp, vertical = 6.dp),
                )
                Text("⟳", color = Color.White, fontSize = 20.sp, modifier = Modifier.clip(CircleShape).clickable { web.reload() }.padding(8.dp))
            }
            val p = progress.value
            if (p in 1..99) androidx.compose.material3.LinearProgressIndicator(
                progress = { p / 100f }, modifier = Modifier.fillMaxWidth(), color = Color(0xFFF6CF72), trackColor = Color(0x33FFFFFF))
            pageError.value?.let {
                Text(stringResource(R.string.nj_fb_page_error, it), color = Color(0xFFFFB4A8), fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp))
            }
        }
    }

    private fun switchDesktop() {
        desktop.value = !desktop.value
        NjFbLogin.setDesktop(desktop.value)
        web.settings.userAgentString = NjFbLogin.ua(desktop.value)
        web.loadUrl(if (siteLoggedIn()) afterLoginUrl() else siteLogin())
    }

    @Composable
    private fun FbFooter() {
        Column(
            Modifier.fillMaxWidth().background(navy).padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val desk = stringResource(if (desktop.value) R.string.nj_fb_mobile_mode else R.string.nj_fb_desktop_mode)
            if (!loggedIn.value) {
                Text(stringResource(str(R.string.nj_fb_login_needed, R.string.nj_ig_login_needed)), color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.nj_fb_login),
                        color = navy, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp,
                        modifier = Modifier.clip(RoundedCornerShape(22.dp)).background(Color.White)
                            .clickable { web.loadUrl(siteLogin()) }.padding(horizontal = 20.dp, vertical = 10.dp),
                    )
                    Text(
                        desk, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                        modifier = Modifier.clip(RoundedCornerShape(22.dp)).background(Color(0x26FFFFFF))
                            .clickable { switchDesktop() }.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
                return@Column
            }
            message.value?.let {
                Text(it, color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xE6141A26)).padding(horizontal = 14.dp, vertical = 8.dp))
            }
            if (savedCount.value > 0)
                Row(
                    Modifier.clip(RoundedCornerShape(18.dp)).background(Color(0x2648D6C5)).padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(stringResource(R.string.nj_fb_saved_count, savedCount.value), color = Color(0xFF7CEBDD), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                    Text(stringResource(R.string.nj_fb_open_saved), color = navy, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp,
                        modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xFF48D6C5)).clickable { openSaved() }.padding(horizontal = 12.dp, vertical = 5.dp))
                }
            Row(
                Modifier.clip(RoundedCornerShape(26.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFFF6CF72), Color(0xFFD48A1C))))
                    .clickable(enabled = !busy.value) { grab() }
                    .padding(horizontal = 26.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (busy.value) CircularProgressIndicator(Modifier.size(20.dp), color = navy, strokeWidth = 2.dp)
                Text(stringResource(R.string.nj_fb_download), color = navy, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
            }
            if (allRunning.value)
                Text("■ " + stringResource(R.string.nj_fb_stop), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                    modifier = Modifier.clip(RoundedCornerShape(22.dp)).background(Color(0x40FF6B6B)).clickable { allRunning.value = false }.padding(horizontal = 18.dp, vertical = 9.dp))
            else if (njStoryOwner(pageUrl.value) != null)
                Text(stringResource(R.string.nj_fb_save_all), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                    modifier = Modifier.clip(RoundedCornerShape(22.dp)).background(Color(0x33FFFFFF)).clickable(enabled = !busy.value) { grabAll() }.padding(horizontal = 18.dp, vertical = 9.dp))
            if (ig)
                Text(
                    "⭐ " + stringResource(R.string.nj_ig_hl_btn),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    modifier = Modifier.clip(RoundedCornerShape(22.dp)).background(Color(0x33FFFFFF)).clickable { openIgProfile() }.padding(horizontal = 18.dp, vertical = 10.dp),
                )
            Text(desk, color = Color(0xFFC7D2E6), fontSize = 12.sp, modifier = Modifier.clickable { switchDesktop() }.padding(4.dp))
        }
    }

    private suspend fun js(code: String): String =
        kotlinx.coroutines.suspendCancellableCoroutine { c -> web.evaluateJavascript(code) { c.resumeWith(Result.success(it ?: "")) } }

    /** 4.3.1: Alle Storys der geöffneten Person nacheinander speichern (höchstens 30, Abbruch bei anderer Person). */
    private fun grabAll() {
        if (busy.value) return
        val owner = njStoryOwner(web.url) ?: return grab()
        busy.value = true
        allRunning.value = true
        lifecycleScope.launch {
            val done = mutableSetOf<String>()
            var saved = 0
            var repeats = 0
            for (i in 1..30) {
                if (!allRunning.value || isFinishing) break
                kotlinx.coroutines.delay(1800)
                if (njStoryOwner(web.url) != owner) break
                val res = js(PAGE_JS)
                val arr = runCatching { JSONArray(JSONObject("{\"a\":$res}").getString("a")) }.getOrNull()
                val media = NjFbMedia.pick(arr?.optString(0), arr?.optString(1), synchronized(seen) { seen.toList() })
                val key = media.firstOrNull()?.url
                if (key == null || key in done) { if (++repeats >= 2) break }
                else {
                    repeats = 0
                    done += key
                    message.value = getString(R.string.nj_fb_saving_all, saved + 1)
                    if (NjFbSaver.save(this@NjFbStoriesActivity, media, web.url.orEmpty())) { saved++; savedCount.value++ }
                }
                js(NEXT_JS)
            }
            message.value = getString(R.string.nj_fb_all_done, saved)
            allRunning.value = false
            busy.value = false
        }
    }

    /** Gespeicherte Storys zeigen: App öffnen, Seite „Downloads“. */
    private fun openSaved() {
        NjBus.openDownloads.value = true
        startActivity(Intent(this, com.junkfood.seal.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        finish()
    }

    private fun grab() {
        busy.value = true
        web.evaluateJavascript(PAGE_JS) { res ->
            val arr = runCatching { JSONArray(JSONObject("{\"a\":$res}").getString("a")) }.getOrNull()
            val media = NjFbMedia.pick(arr?.optString(0), arr?.optString(1), synchronized(seen) { seen.toList() })
            lifecycleScope.launch {
                message.value = if (media.isEmpty()) getString(R.string.nj_fb_none)
                else NjFbSaver.save(this@NjFbStoriesActivity, media, web.url.orEmpty()).let { ok ->
                    if (ok) savedCount.value++
                    getString(if (ok) str(R.string.nj_fb_saved, R.string.nj_ig_saved) else R.string.nj_fb_failed)
                }
                busy.value = false
            }
        }
    }
}

private val navy = Color(0xFF0B1D36)

/** Besitzer der gerade gezeigten Story: Facebook /stories/<bucket>/…, Instagram /stories/<name>/… */
internal fun njStoryOwner(url: String?): String? =
    url?.let { Regex("/stories/([^/?#]+)").find(it)?.groupValues?.get(1) }?.takeIf { it.isNotBlank() && it != "highlights" }

/** true, wenn auf der Story-Liste noch Karten über den Bildschirmrand hinausragen. */
internal const val CUT_JS =
    """(function(){if(!/^\/stories\/?$/.test(location.pathname))return false;var W=document.documentElement.clientWidth,n=0;
document.querySelectorAll('div').forEach(function(k){var r=k.getBoundingClientRect();if(r.width>60&&r.height>r.width*1.2&&r.height<innerHeight&&r.top<innerHeight*1.5&&k.querySelector('img,video')&&(r.left<-8||r.right>W+8))n++});
return n>=2})()"""

/** Zur nächsten Story: Knopf „Weiter“ (aria-label), sonst Pfeiltaste, sonst Tippen auf den rechten Rand. */
internal const val NEXT_JS =
    """(function(){var re=/^(next|next card|weiter|nächste|التالي|التالية|suivant|siguiente|ileri|далі)/i,b=null;
document.querySelectorAll('[aria-label]').forEach(function(e){var l=(e.getAttribute('aria-label')||'').trim();var r=e.getBoundingClientRect();if(!b&&re.test(l)&&r.width>0&&r.height>0)b=e});
if(b){b.click();return 'button'}
var ev=new KeyboardEvent('keydown',{key:'ArrowRight',code:'ArrowRight',keyCode:39,which:39,bubbles:true});document.dispatchEvent(ev);(document.activeElement||document.body).dispatchEvent(ev);
var x=innerWidth*0.9,y=innerHeight*0.5,t=document.elementFromPoint(x,y);if(t){['pointerdown','mousedown','pointerup','mouseup','click'].forEach(function(n){t.dispatchEvent(new MouseEvent(n,{bubbles:true,clientX:x,clientY:y}))})}
return 'key'})()"""

/**
 * Ordnet die Story-Liste (nur /stories/) in zwei Spalten in Bildschirmbreite an. Facebook zeigt in der
 * Computer-Version breite Reihen, die auf dem Handy links und rechts abgeschnitten werden. Läuft dauerhaft
 * (MutationObserver), weil Facebook die Liste nachlädt; die Story-Ansicht selbst bleibt unverändert.
 */
internal const val FIT_JS =
    """(function(){if(window.__njFit)return;window.__njFit=1;
function list(){return /^\/stories\/?$/.test(location.pathname)||/^\/stories\/?$/.test(location.pathname.replace(/^\/[a-z]{2}_[A-Z]{2}/,''))}
function card(k){var r=k.getBoundingClientRect();return r.width>50&&r.height>r.width*1.2&&!!k.querySelector('img,video,image,[style*="background-image"]')}
function fix(){if(!list())return;var W=document.documentElement.clientWidth;
document.querySelectorAll('div,ul').forEach(function(d){if(d.__nj)return;var ks=d.children;if(ks.length<3)return;
var cs=getComputedStyle(d),r=d.getBoundingClientRect();var over=d.scrollWidth>d.clientWidth+4||r.left<-4||r.right>W+4;if(!over)return;
var g=cs.display.indexOf('grid')>=0,f=cs.display.indexOf('flex')>=0&&cs.flexDirection.indexOf('row')==0;if(!g&&!f)return;
var c=[];for(var i=0;i<ks.length;i++)if(card(ks[i]))c.push(ks[i]);if(c.length<3||c.length<ks.length*.6)return;
d.__nj=1;var gap=10,w=Math.floor((W-3*gap)/2);var rs=[];for(var q=0;q<ks.length;q++){var kr=ks[q].getBoundingClientRect();rs.push(kr.width>0?Math.max(1.2,Math.min(2,kr.height/kr.width)):1.6)}
d.style.cssText+=';display:grid!important;grid-template-columns:repeat(2,'+w+'px)!important;grid-auto-flow:row!important;grid-template-rows:none!important;grid-auto-rows:auto!important;gap:'+gap+'px!important;justify-content:center!important;width:'+W+'px!important;max-width:'+W+'px!important;transform:none!important;margin:0!important;left:auto!important;right:auto!important;position:relative!important;overflow:visible!important;height:auto!important';
for(var j=0;j<ks.length;j++){var k=ks[j];k.style.cssText+=';height:'+Math.round(w*rs[j])+'px!important;width:'+w+'px!important;min-width:0!important;max-width:none!important;flex:none!important;transform:none!important;margin:0!important;position:relative!important;left:auto!important;right:auto!important;grid-column:auto!important;grid-row:auto!important'}
var p=d.parentElement,n=0;while(p&&p!==document.body&&n<8){var pr=p.getBoundingClientRect();p.style.setProperty('overflow','visible','important');p.style.setProperty('height','auto','important');p.style.setProperty('max-height','none','important');if(pr.width>W||pr.left<0){p.style.setProperty('width',W+'px','important');p.style.setProperty('max-width',W+'px','important');p.style.setProperty('transform','none','important');p.style.setProperty('margin-left','0','important');p.style.setProperty('margin-right','0','important')}p=p.parentElement;n++}
});
document.querySelectorAll('[aria-label]').forEach(function(b){var l=(b.getAttribute('aria-label')||'').toLowerCase();if(b.__nj||!list())return;if(/next|previous|weiter|zurück|التالي|السابق/.test(l)&&b.getBoundingClientRect().width<80){b.style.setProperty('display','none','important')}});
}
var t=0;new MutationObserver(function(){clearTimeout(t);t=setTimeout(fix,250)}).observe(document.documentElement,{childList:true,subtree:true});
addEventListener('resize',function(){document.querySelectorAll('[style]').forEach(function(e){if(e.__nj)e.__nj=0});fix()});
setTimeout(fix,300);setTimeout(fix,1500);fix();})();"""

private const val PAGE_JS =
    """(function(){function vis(e){var r=e.getBoundingClientRect();return r.width>80&&r.height>80&&r.bottom>0&&r.right>0&&r.top<innerHeight&&r.left<innerWidth?r.width*r.height:0}
var v='',bv=0;document.querySelectorAll('video').forEach(function(e){var a=vis(e),s=e.currentSrc||e.src||'';if(a>bv){bv=a;v=s}});
var i='',bi=0;document.querySelectorAll('img').forEach(function(e){var a=vis(e),s=e.currentSrc||e.src||'';if((s.indexOf('fbcdn')>0||s.indexOf('cdninstagram')>0)&&a>bi&&e.naturalWidth>300){bi=a;i=s}});
return JSON.stringify([v,i]);})()"""

/** Speichert die erkannte Story (Video ggf. aus Bild + Ton zusammengefügt, sonst Bild). */
object NjFbSaver {
    private val client by lazy { OkHttpClient.Builder().readTimeout(60, TimeUnit.SECONDS).build() }
    private const val UA = NjFbLogin.UA

    private fun fetch(url: String, page: String, to: File): Boolean =
        runCatching {
                val req = Request.Builder().url(url).header("User-Agent", UA).header("Referer", if (page.contains("instagram.com")) "https://www.instagram.com/" else "https://m.facebook.com/")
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
            val site = if (page.contains("instagram.com")) "Instagram" else "Facebook"
            val name = "$site Story $stamp"
            val first = media.first()
            if (first.kind == NjFbMedia.Kind.Image) {
                val tmp = File(context.cacheDir, "nj_fb.img")
                if (!fetch(first.url, page, tmp)) return@withContext false
                val bytes = tmp.readBytes().also { tmp.delete() }
                val ext = if (String(bytes, 8, 4) == "WEBP") "webp" else if (bytes[0] == 0x89.toByte()) "png" else "jpg"
                return@withContext NjImages.saveImage(context, bytes, name, ext) != null
            }
            val dir = File(App.videoDownloadDir, site).apply { mkdirs() }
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
                    DownloadedVideoInfo(id = 0, videoTitle = name, videoAuthor = site, videoUrl = page, thumbnailUrl = "", videoPath = out.absolutePath, extractor = site)
                )
            }
            true
        }
}
