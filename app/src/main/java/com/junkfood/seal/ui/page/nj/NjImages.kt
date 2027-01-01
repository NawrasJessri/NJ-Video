package com.junkfood.seal.ui.page.nj

import android.content.ContentValues
import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Bilder aus öffentlichen Beiträgen (Instagram, Facebook, X, Pinterest, Threads, TikTok-Fotos …) laden:
 * Die Vorschau-Bilder (og:image), die diese Seiten für Link-Vorschauen bereitstellen.
 */
object NjImages {
    private val hosts = listOf("instagram.com", "facebook.com", "fb.watch", "fb.com", "threads.net", "threads.com", "x.com", "twitter.com", "pinterest.", "pin.it", "tiktok.com/@", "/photo")

    fun looksLikeImagePost(url: String) = hosts.any { url.contains(it, ignoreCase = true) }

    private val client by lazy {
        OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(25, TimeUnit.SECONDS).followRedirects(true).build()
    }

    private fun get(url: String, ua: String): okhttp3.Response? =
        runCatching {
                client.newCall(Request.Builder().url(url).header("User-Agent", ua).header("Accept-Language", "ar,de;q=0.8,en;q=0.6").build()).execute()
            }
            .getOrNull()

    /** Bild-Adressen aus og:image / twitter:image (ohne Duplikate). */
    private fun imageUrls(html: String): List<String> {
        val re = Regex("""<meta[^>]+(?:property|name)=["'](?:og:image(?::secure_url)?|twitter:image)["'][^>]*content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        val re2 = Regex("""<meta[^>]+content=["']([^"']+)["'][^>]*(?:property|name)=["'](?:og:image|twitter:image)["']""", RegexOption.IGNORE_CASE)
        return (re.findAll(html) + re2.findAll(html))
            .map { it.groupValues[1].replace("&amp;", "&") }
            .filter { it.startsWith("http") }
            .distinct()
            .toList()
    }

    /** Bild-Adressen, die die Seite für Link-Vorschauen bereitstellt (blockierend – nur im Hintergrund aufrufen). */
    fun previewUrls(url: String): List<String> {
        val candidates = mutableListOf<String>()
        for (ua in listOf("facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)", "Mozilla/5.0 (compatible; Googlebot/2.1; +http://www.google.com/bot.html)", "WhatsApp/2.23")) {
            val html = get(url, ua)?.use { r -> if (r.isSuccessful) r.body?.string() else null } ?: continue
            candidates += imageUrls(html)
            if (candidates.isNotEmpty()) break
        }
        // Instagram: direkte Medienadresse als Ersatz
        Regex("instagram\\.com/(?:p|reel|tv)/([A-Za-z0-9_-]+)").find(url)?.let {
            candidates += "https://www.instagram.com/p/${it.groupValues[1]}/media/?size=l"
        }
        return candidates.distinct()
    }

    /** Lädt die Bilder des Beitrags und speichert sie unter „Bilder/NJ Video“. Ergebnis: Anzahl gespeicherter Bilder. */
    suspend fun download(context: Context, url: String): Int =
        withContext(Dispatchers.IO) {
            val candidates = previewUrls(url)
            var saved = 0
            val seen = mutableSetOf<Int>()
            for (img in candidates.distinct().take(10)) {
                val bytes = get(img, "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124 Mobile Safari/537.36")?.use { r ->
                    val type = r.header("Content-Type").orEmpty()
                    if (r.isSuccessful && type.startsWith("image")) r.body?.bytes() else null
                } ?: continue
                if (bytes.size < 8_000 || !seen.add(bytes.contentHashCode())) continue // Symbole/Duplikate überspringen
                val ext = if (bytes.size > 3 && bytes[0] == 0x89.toByte()) "png" else if (String(bytes, 8, 4) == "WEBP") "webp" else "jpg"
                if (saveImage(context, bytes, "NJ ${System.currentTimeMillis()}", ext) != null) saved++
            }
            saved
        }

    fun saveImage(context: Context, bytes: ByteArray, name: String, ext: String): String? {
        val mime = when (ext) { "png" -> "image/png"; "webp" -> "image/webp"; else -> "image/jpeg" }
        return runCatching {
                if (Build.VERSION.SDK_INT >= 29) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, "$name.$ext")
                        put(MediaStore.Images.Media.MIME_TYPE, mime)
                        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/NJ Video")
                    }
                    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                    uri.toString()
                } else {
                    @Suppress("DEPRECATION")
                    val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "NJ Video").apply { mkdirs() }
                    val f = File(dir, "$name.$ext")
                    f.writeBytes(bytes)
                    android.media.MediaScannerConnection.scanFile(context, arrayOf(f.absolutePath), null, null)
                    f.absolutePath
                }
            }
            .getOrNull()
    }
}

/** Datensparmodus: über mobile Daten automatisch 360p vorschlagen. */
object NjDataSaver {
    private const val KEY = "nj_data_saver"

    fun enabled() = runCatching { KEY.getBoolean(true) }.getOrDefault(true)

    fun set(on: Boolean) = KEY.updateBoolean(on)

    fun metered(context: Context): Boolean =
        runCatching { (context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager).isActiveNetworkMetered }.getOrDefault(false)

    fun active(context: Context) = enabled() && metered(context)

    /** Qualität für einen Download: im Datensparmodus 360p, sonst die zuletzt gewählte. */
    fun quality(context: Context): NjQuality = if (active(context)) NjQuality.Q360 else NjQuality.last()
}
