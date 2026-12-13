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
        root.addView(bar)
        root.addView(web, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(grab, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            setMargins((14 * dp).toInt(), (10 * dp).toInt(), (14 * dp).toInt(), (12 * dp).toInt())
        })
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(0, b.top, 0, b.bottom)
            insets
        }
        setContentView(root)
        if (savedInstanceState != null) web.restoreState(savedInstanceState) else web.loadUrl(url)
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
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        runCatching { web.destroy() }
        super.onDestroy()
    }
}
