package com.junkfood.seal.ui.page.nj

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.FileUtil.getFileProvider
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateString
import com.junkfood.seal.util.ToastUtil
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * 4.9.0 – kleine Helfer rund ums Laden, Teilen und Löschen (alle ohne Konto/Schlüssel, sofort für alle):
 * saubere Links, letzter Link, klarere Dateinamen, sauberes Teilen, Schutz vor dem Löschen, Papierkorb (30 Tage).
 */

/** (2) Tracking-Anhänge entfernen (si, fbclid, igsh, utm_* …) – der Inhalt des Links bleibt gleich. */
object NjLinkClean {
    private val always =
        setOf(
            "si", "fbclid", "gclid", "dclid", "msclkid", "igsh", "igshid", "mibextid", "ref_src", "ref_url",
            "feature", "pp", "_rdc", "_rdr", "rdid", "share_app_id", "sender_device", "sender_web_id",
            "is_from_webapp", "is_copy_url", "share_link_id", "_t", "_r", "xmt", "wtsrc", "app",
        )
    private val xHosts = setOf("x.com", "twitter.com", "mobile.twitter.com", "mobile.x.com")

    fun clean(url: String): String =
        runCatching {
                val q = url.indexOf('?')
                if (q < 0) return url
                val hash = url.indexOf('#', q).let { if (it < 0) url.length else it }
                val head = url.substring(0, q)
                val host = Uri.parse(url).host.orEmpty().lowercase().removePrefix("www.")
                val keep =
                    url.substring(q + 1, hash).split('&').filter { p ->
                        val k = p.substringBefore('=').lowercase()
                        p.isNotEmpty() && k !in always && !k.startsWith("utm_") &&
                            !(host in xHosts && (k == "s" || k == "t")) &&
                            // YouTube: „feature=share“ & Co. weg, aber v, list, t, index bleiben
                            !(host.endsWith("instagram.com") && k == "img_index")
                    }
                head + (if (keep.isEmpty()) "" else "?" + keep.joinToString("&")) + url.substring(hash)
            }
            .getOrDefault(url)
}

/** (س) Letzter Link bleibt im Eingabefeld, auch wenn die App geschlossen wurde (höchstens 3 Tage). */
object NjLastLink {
    private const val KEY = "nj_last_link"
    private const val TIME = "nj_last_link_t"
    private const val MAX_AGE = 3L * 24 * 3600 * 1000

    fun get(now: Long = System.currentTimeMillis()): String =
        runCatching {
                val t = TIME.getString("0").toLongOrNull() ?: 0L
                if (now - t > MAX_AGE) "" else KEY.getString("")
            }
            .getOrDefault("")

    fun set(text: String) {
        runCatching {
            KEY.updateString(text.take(4000))
            TIME.updateString(System.currentTimeMillis().toString())
        }
    }
}

/** (ط) Klarere Dateinamen „القناة – العنوان“ (Einstellung, aus = Standard). */
object NjNames {
    private const val KEY = "nj_name_channel"

    fun channelFirst(): Boolean = runCatching { KEY.getBoolean(false) }.getOrDefault(false)

    fun set(v: Boolean) = runCatching { KEY.updateBoolean(v) }

    /** Präfix für yt-dlp – nur wenn die Vorlage nicht schon Kanal/Uploader enthält. */
    fun prefix(template: String, enabled: Boolean = channelFirst()): String =
        if (!enabled || template.contains("channel") || template.contains("uploader") || template.contains('/')) ""
        else "%(channel,uploader,extractor_key)s – "
}

/** NJ Clean Share: geteilte Kopie ohne Quell-Link/Beschreibung in den Metadaten (Titel, Künstler, Cover bleiben). */
object NjCleanShare {
    private const val KEY = "nj_clean_share"
    private const val LIMIT = 700L * 1024 * 1024

    fun enabled(): Boolean = runCatching { KEY.getBoolean(true) }.getOrDefault(true)

    fun set(v: Boolean) = runCatching { KEY.updateBoolean(v) }

    fun args(input: String, output: String): List<String> =
        listOf("-i", input, "-map", "0:v?", "-map", "0:a?", "-map", "0:s?", "-c", "copy", "-map_metadata", "0") +
            listOf("comment", "purl", "description", "synopsis", "url", "website", "source").flatMap { listOf("-metadata", "$it=") } +
            listOf(output)

    /** Gibt den Pfad der sauberen Kopie zurück – oder das Original, wenn es nicht geht. */
    suspend fun prepare(context: Context, path: String): String =
        withContext(Dispatchers.IO) {
            val f = File(path)
            if (!enabled() || !f.isFile || f.length() > LIMIT || f.extension.lowercase() in setOf("gif", "webp", "jpg", "png", "ogg", "opus"))
                return@withContext path
            val dir = File(context.cacheDir, "share").apply { mkdirs() }
            dir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 3600_000 }?.forEach { it.delete() }
            val out = File(dir, f.name)
            if (out.exists()) out.delete()
            val ok = NjFfmpeg.run(context, args(f.absolutePath, out.absolutePath), 0L)
            if (ok && out.length() > 0) out.absolutePath else path.also { out.delete() }
        }

    fun uri(context: Context, path: String): Uri? =
        if (path.startsWith(context.cacheDir.absolutePath))
            runCatching { FileProvider.getUriForFile(context, context.getFileProvider(), File(path)) }.getOrNull()
        else FileUtil.createIntentForSharingFile(path)?.data
}

/** Teilen (eine oder mehrere Dateien) – mit sauberer Kopie, wenn eingeschaltet. */
fun njSharePaths(context: Context, paths: List<String>, whatsapp: Boolean = false) {
    if (paths.isEmpty()) return
    App.applicationScope.launch(Dispatchers.Main) {
        val big = paths.sumOf { runCatching { File(it).length() }.getOrDefault(0L) } > 40L * 1024 * 1024
        if (NjCleanShare.enabled() && big) ToastUtil.makeToast(context.getString(R.string.nj_clean_share_busy))
        val ready = paths.map { NjCleanShare.prepare(context, it) }
        val uris = ready.mapNotNull { NjCleanShare.uri(context, it) }
        if (uris.isEmpty()) return@launch
        val type =
            when {
                ready.all { it.endsWith(".mp3") || it.endsWith(".m4a") || it.endsWith(".opus") || it.endsWith(".ogg") } -> "audio/*"
                ready.all { it.endsWith(".mp4") || it.endsWith(".webm") || it.endsWith(".mkv") } -> "video/*"
                ready.size == 1 -> context.contentResolver.getType(uris.first()) ?: "*/*"
                else -> "*/*"
            }
        val intent =
            (if (uris.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.first())
                else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris)))
                .apply {
                    setType(type)
                    clipData = ClipData.newRawUri(null, uris.first()).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
        if (whatsapp) {
            val pkg = NjStickers.whatsappPackages(context).firstOrNull()
            if (pkg != null && runCatching { context.startActivity(Intent(intent).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return@launch
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, context.getString(R.string.share)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

/** NJ Original Protect: geschützte Dateien werden weder gelöscht noch vom Aufräumen erfasst. */
object NjProtect {
    private const val KEY = "nj_protected"

    private fun all(): Set<String> = runCatching { KEY.getString("").split('\n').filter { it.isNotBlank() }.toSet() }.getOrDefault(emptySet())

    fun isProtected(path: String): Boolean = path.isNotEmpty() && path in all()

    fun toggle(path: String): Boolean {
        val s = all().toMutableSet()
        val now = if (path in s) { s.remove(path); false } else { s.add(path); true }
        runCatching { KEY.updateString(s.joinToString("\n")) }
        return now
    }
}

/** (10) Papierkorb in „ملفاتي“: Gelöschtes bleibt 30 Tage und lässt sich wiederherstellen. */
object NjTrash {
    const val DAYS = 30
    private const val DAY = 24L * 3600 * 1000

    data class Item(val file: File, val info: DownloadedVideoInfo, val deletedAt: Long, val original: String) {
        val daysLeft: Int get() = (DAYS - ((System.currentTimeMillis() - deletedAt) / DAY)).toInt().coerceAtLeast(0)
    }

    private fun dir(context: Context) = File(context.getExternalFilesDir(null) ?: context.filesDir, "trash").apply { mkdirs() }

    private fun index(context: Context) = File(dir(context), "index.json")

    private fun read(context: Context): JSONArray = runCatching { JSONArray(index(context).readText()) }.getOrDefault(JSONArray())

    private fun write(context: Context, a: JSONArray) = runCatching { index(context).writeText(a.toString()) }

    fun list(context: Context): List<Item> {
        val a = read(context)
        return (0 until a.length()).mapNotNull { i ->
            val o = a.getJSONObject(i)
            val f = File(o.getString("file"))
            if (!f.exists()) null
            else Item(
                f,
                DownloadedVideoInfo(0, o.optString("title"), o.optString("author"), o.optString("url"), o.optString("thumb"), o.getString("orig"), o.optString("ext", "Unknown")),
                o.getLong("at"),
                o.getString("orig"),
            )
        }
    }

    /** Verschiebt die Datei in den Papierkorb (gleiches Laufwerk → nur umbenennen, sonst kopieren). */
    suspend fun moveIn(context: Context, info: DownloadedVideoInfo): Boolean =
        withContext(Dispatchers.IO) {
            val src = File(info.videoPath)
            if (!src.isFile) return@withContext false
            val target = uniqueFile(dir(context), src.nameWithoutExtension, src.extension)
            val moved = src.renameTo(target) || runCatching { src.copyTo(target); src.delete() }.getOrDefault(false)
            if (!moved) return@withContext false
            runCatching { scan(context, src) }
            val a = read(context)
            a.put(
                JSONObject()
                    .put("file", target.absolutePath).put("orig", info.videoPath).put("at", System.currentTimeMillis())
                    .put("title", info.videoTitle).put("author", info.videoAuthor).put("url", info.videoUrl)
                    .put("thumb", info.thumbnailUrl).put("ext", info.extractor)
            )
            write(context, a)
            true
        }

    suspend fun restore(context: Context, item: Item): Boolean =
        withContext(Dispatchers.IO) {
            val back = File(item.original).let { if (it.exists()) uniqueFile(it.parentFile ?: return@withContext false, it.nameWithoutExtension, it.extension) else it }
            back.parentFile?.mkdirs()
            val ok = item.file.renameTo(back) || runCatching { item.file.copyTo(back); item.file.delete() }.getOrDefault(false)
            if (!ok) return@withContext false
            drop(context, item.file.absolutePath)
            runCatching { scan(context, back) }
            runCatching { DatabaseUtil.insertInfo(item.info.copy(id = 0, videoPath = back.absolutePath)) }
            true
        }

    suspend fun deleteForever(context: Context, item: Item) =
        withContext(Dispatchers.IO) {
            item.file.delete()
            drop(context, item.file.absolutePath)
        }

    private fun drop(context: Context, file: String) {
        val a = read(context)
        val b = JSONArray()
        for (i in 0 until a.length()) a.getJSONObject(i).let { if (it.getString("file") != file) b.put(it) }
        write(context, b)
    }

    /** Beim Start: alles, was älter als 30 Tage ist, endgültig löschen. */
    fun purge(context: Context, now: Long = System.currentTimeMillis()) {
        val a = read(context)
        val b = JSONArray()
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            val f = File(o.getString("file"))
            if (!f.exists()) continue
            if (now - o.getLong("at") > DAYS * DAY) f.delete() else b.put(o)
        }
        write(context, b)
    }

    fun size(context: Context): Int = runCatching { list(context).size }.getOrDefault(0)
}

/**
 * Löschen aus „ملفاتي“ (4.9.0): geschützte Dateien bleiben, die anderen kommen in den Papierkorb
 * (Datei wird nur sofort gelöscht, wenn der Papierkorb nicht geht). Ergebnis: (gelöscht, geschützt übersprungen).
 */
suspend fun njDeleteToTrash(context: Context, items: List<DownloadedVideoInfo>, deleteFile: Boolean): Pair<Int, Int> {
    val (prot, rest) = items.partition { NjProtect.isProtected(it.videoPath) }
    rest.forEach { info ->
        if (deleteFile && !NjTrash.moveIn(context, info)) FileUtil.deleteFile(info.videoPath)
        NjFavorites.removeEverywhere(info.id)
    }
    DatabaseUtil.deleteInfoList(rest, deleteFile = false)
    return rest.size to prot.size
}

/** NJ Smart Source: Original-Link im Browser bzw. in der passenden App öffnen. */
fun njOpenSource(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure { ToastUtil.makeToast(context.getString(R.string.nj_open_source_fail)) }
}
