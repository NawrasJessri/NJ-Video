package com.junkfood.seal.ui.page.nj

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.util.ToastUtil
import org.koin.java.KoinJavaComponent

/**
 * 4.9.0: Wenn das Laden scheitert – Link im eigenen Browser öffnen. Man sieht die Seite wie gewohnt
 * (anmelden, Video starten) und tippt „⬇ نزّل ما يُعرض“: geladen wird das Video, das gerade abgespielt wird.
 * Klassisches Layout (kein Compose-AndroidView – vgl. 3.3.3, grauer Bildschirm).
 */
class NjWebActivity : ComponentActivity() {
    companion object {
        private const val EXTRA_URL = "url"

        /** 4.17.0: Browser mit Startseite (schnelle Webseiten), aus „الأدوات“. */
        fun openHome(context: Context) = open(context, "")

        fun open(context: Context, url: String) {
            runCatching {
                context.startActivity(Intent(context, NjWebActivity::class.java).putExtra(EXTRA_URL, url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }

        private const val JS =
            "(function(){var v=[].slice.call(document.querySelectorAll('video')).map(function(e){return {s:e.currentSrc||e.src||'',p:!e.paused,w:e.videoWidth||0}})" +
                ".filter(function(o){return o.s.indexOf('http')==0});" +
                "var m=document.querySelector('meta[property=\"og:video\"],meta[property=\"og:video:url\"]');" +
                "return JSON.stringify({v:v,ov:m?m.content:'',u:location.href});})()"

        private val mediaRx = Regex("""(?i)\.(mp4|m4v|webm|m3u8|mov)(\?|$)""")

        /** Beste Adresse: laufendes Video > größtes Video > og:video > CDN-Anfrage > Seitenadresse. */
        internal fun pick(json: String?, seen: List<String>, page: String): String {
            val o = json?.let { runCatching { org.json.JSONObject(it) }.getOrNull() }
            val vids = o?.optJSONArray("v")?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.orEmpty()
            vids.firstOrNull { it.optBoolean("p") }?.optString("s")?.takeIf { it.isNotEmpty() }?.let { return it }
            vids.maxByOrNull { it.optInt("w") }?.optString("s")?.takeIf { it.isNotEmpty() }?.let { return it }
            o?.optString("ov")?.takeIf { it.startsWith("http") }?.let { return it }
            seen.lastOrNull { it.contains(".m3u8") }?.let { return it }
            seen.lastOrNull()?.let { return it }
            return o?.optString("u")?.takeIf { it.startsWith("http") } ?: page
        }
    }

    private lateinit var web: WebView
    private var home: androidx.compose.ui.platform.ComposeView? = null
    private var browsing = false
    private var fromHome = false
    private var grabView: TextView? = null
    private var barView: LinearLayout? = null
    private val seen = java.util.Collections.synchronizedList(mutableListOf<String>())

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val url = intent.getStringExtra(EXTRA_URL).orEmpty()
        val dp = resources.displayMetrics.density
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.parseColor("#0B1526")) }
        val bar =
            LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding((12 * dp).toInt(), (8 * dp).toInt(), (12 * dp).toInt(), (8 * dp).toInt())
            }
        val close =
            TextView(this).apply {
                text = "✕"
                textSize = 20f
                setTextColor(Color.WHITE)
                setPadding((10 * dp).toInt(), (6 * dp).toInt(), (14 * dp).toInt(), (6 * dp).toInt())
                setOnClickListener { finish() }
            }
        val title =
            TextView(this).apply {
                text = getString(R.string.nj_web_hint)
                textSize = 13f
                setTextColor(Color.parseColor("#CFE0FF"))
                maxLines = 2
            }
        bar.addView(close)
        bar.addView(title, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.mediaPlaybackRequiresUserGesture = true
        web.settings.userAgentString = NjWebGrab.UA
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
        web.webViewClient =
            object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                    val u = request.url.toString()
                    val k = NjFbMedia.classify(u)
                    if (mediaRx.containsMatchIn(u) || k == NjFbMedia.Kind.Progressive) seen += if (k == NjFbMedia.Kind.Progressive) NjFbMedia.clean(u) else u
                    return null
                }

                override fun onPageFinished(view: WebView, u: String?) {
                    if (fromHome && u != null) NjSites.remember(this@NjWebActivity, u)
                }

                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val s = request.url.scheme.orEmpty()
                    return s != "http" && s != "https" // App-Links (intent://, fb://) nicht öffnen
                }
            }
        val grab =
            TextView(this).apply {
                text = getString(R.string.nj_web_grab)
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor("#13284A"))
                background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.parseColor("#F8DC98"), Color.parseColor("#F2C66D"))).apply { cornerRadius = 18 * dp }
                setPadding(0, (14 * dp).toInt(), 0, (14 * dp).toInt())
                setOnClickListener { grab(url) }
            }
        grabView = grab
        barView = bar
        root.addView(bar)
        root.addView(web, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(grab, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            setMargins((14 * dp).toInt(), (10 * dp).toInt(), (14 * dp).toInt(), (12 * dp).toInt())
        })
        if (url.isEmpty()) {
            // 4.17.0: Startseite mit schnellen Webseiten (Entwurf „أ“); „🏠“ in der Leiste führt zurück
            fromHome = true
            close.text = "🏠"
            close.setOnClickListener { showHome(true) }
            val compose =
                androidx.compose.ui.platform.ComposeView(this).apply {
                    setContent {
                        com.junkfood.seal.ui.common.SettingsProvider(androidx.compose.material3.windowsizeclass.WindowWidthSizeClass.Compact) {
                            com.junkfood.seal.ui.theme.SealTheme(
                                darkTheme = com.junkfood.seal.ui.common.LocalDarkTheme.current.isDarkTheme(),
                                isHighContrastModeEnabled = com.junkfood.seal.ui.common.LocalDarkTheme.current.isHighContrastModeEnabled,
                            ) {
                                com.junkfood.seal.ui.glass.GlassBackground {
                                    NjBrowserHome(onOpen = { u -> showHome(false); web.loadUrl(u) }, onClose = { finish() })
                                }
                            }
                        }
                    }
                }
            home = compose
            root.addView(compose, 0, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(0, b.top, 0, b.bottom)
            insets
        }
        setContentView(root)
        if (savedInstanceState != null) {
            web.restoreState(savedInstanceState)
            if (fromHome) showHome(!savedInstanceState.getBoolean("nj_browsing", false))
        } else if (url.isNotEmpty()) web.loadUrl(url)
        else showHome(true)
    }

    private fun showHome(show: Boolean) {
        browsing = !show
        val v = if (show) android.view.View.GONE else android.view.View.VISIBLE
        home?.visibility = if (show) android.view.View.VISIBLE else android.view.View.GONE
        barView?.visibility = v
        web.visibility = v
        grabView?.visibility = v
        if (show) web.onPause() else web.onResume()
    }

    private fun grab(page: String) {
        web.evaluateJavascript(JS) { raw ->
            val json = raw?.let { runCatching { org.json.JSONTokener(it).nextValue() as? String }.getOrNull() }
            val target = pick(json, seen.toList(), web.url ?: page)
            val downloader = runCatching { KoinJavaComponent.get<DownloaderV2>(DownloaderV2::class.java) }.getOrNull() ?: return@evaluateJavascript
            // Cookies der Seite an yt-dlp weitergeben (z. B. nach Anmeldung)
            NjDownloads.enqueueVideo(downloader, listOf(target), NjQuality.last(), rememberQuality = false)
            ToastUtil.makeToast(getString(R.string.nj_web_started))
            finish()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        web.saveState(outState)
        outState.putBoolean("nj_browsing", browsing)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (fromHome && !browsing) super.onBackPressed()
        else if (web.canGoBack()) web.goBack()
        else if (fromHome) showHome(true)
        else super.onBackPressed()
    }

    override fun onDestroy() {
        runCatching { web.destroy() }
        super.onDestroy()
    }
}
