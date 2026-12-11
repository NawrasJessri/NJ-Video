package com.junkfood.seal.ui.page.nj

import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.audiofx.LoudnessEnhancer
import android.os.StatFs
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/** 4.2.0 Extra 1: aus einem geladenen Video ein MP3 mit Cover (Standbild) machen – für Player und „قوائمي“. */
object NjToMp3 {
    suspend fun convert(context: Context, videoPath: String, title: String, artist: String = "", onProgress: (Float) -> Unit = {}): File? =
        withContext(Dispatchers.IO) {
            if (videoPath.startsWith("content://")) return@withContext null
            val total = NjFfmpeg.durationMs(videoPath)
            val dir = File(App.audioDownloadDir).apply { mkdirs() }
            val base = NjSmartDl.safe(title).ifEmpty { File(videoPath).nameWithoutExtension }.take(NjSmartDl.TRIM_NAME)
            var out = File(dir, "$base.mp3")
            var n = 2
            while (out.exists()) out = File(dir, "$base ($n).mp3").also { n++ }
            val cover = File(context.cacheDir, "nj_mp3_cover.jpg")
            val at = NjFfmpeg.seconds((total / 3).coerceAtMost(60_000L))
            val hasCover = NjFfmpeg.run(context, listOf("-ss", at, "-i", videoPath, "-frames:v", "1", "-vf", "crop='min(iw,ih)':'min(iw,ih)',scale=600:600", cover.absolutePath), 0L)
            val meta = listOf("-metadata", "title=$title") + if (artist.isNotBlank()) listOf("-metadata", "artist=$artist") else emptyList()
            val args =
                if (hasCover && cover.exists())
                    listOf("-i", videoPath, "-i", cover.absolutePath, "-map", "0:a:0", "-map", "1:v:0", "-c:a", "libmp3lame", "-q:a", "2",
                        "-c:v", "mjpeg", "-id3v2_version", "3", "-disposition:v", "attached_pic") + meta + listOf(out.absolutePath)
                else listOf("-i", videoPath, "-vn", "-c:a", "libmp3lame", "-q:a", "2", "-id3v2_version", "3") + meta + listOf(out.absolutePath)
            val ok = NjFfmpeg.run(context, args, total, onProgress = onProgress)
            cover.delete()
            if (!ok || !out.exists()) {
                out.delete()
                return@withContext null
            }
            android.media.MediaScannerConnection.scanFile(context, arrayOf(out.absolutePath), null, null)
            val src = runCatching { DatabaseUtil.getHistoryList().firstOrNull { it.videoPath == videoPath } }.getOrNull()
            DatabaseUtil.insertInfo(
                DownloadedVideoInfo(0, title, artist.ifBlank { src?.videoAuthor.orEmpty() }, src?.videoUrl.orEmpty(), src?.thumbnailUrl.orEmpty(), out.absolutePath, src?.extractor ?: "Unknown")
            )
            out
        }
}

/** Praktisch 5: Cover/Vorschaubild in voller Auflösung in „Bilder/NJ Video“ speichern. */
object NjCoverSave {
    private val client by lazy { OkHttpClient() }

    /** YouTube-Vorschaubild in höchster Auflösung (maxresdefault, sonst hqdefault). */
    fun bestThumb(url: String): List<String> {
        val id = NjRadio.videoId(url) ?: return listOf(url)
        return listOf("https://i.ytimg.com/vi/$id/maxresdefault.jpg", "https://i.ytimg.com/vi/$id/hqdefault.jpg")
    }

    suspend fun fromUrl(context: Context, urls: List<String>, name: String): Boolean =
        withContext(Dispatchers.IO) {
            for (u in urls.filter { it.startsWith("http") }) {
                val bytes = runCatching { client.newCall(Request.Builder().url(u).build()).execute().use { r -> if (r.isSuccessful) r.body.bytes() else null } }.getOrNull()
                if (bytes != null && bytes.size > 4000) return@withContext NjImages.saveImage(context, bytes, NjSmartDl.safe(name).take(60).ifEmpty { "NJ cover" }, "jpg") != null
            }
            false
        }

    /** Eingebettetes Cover einer Datei (MP3/M4A) oder ein Standbild eines Videos. */
    suspend fun fromFile(context: Context, path: String, name: String, thumbUrl: String = "", pageUrl: String = ""): Boolean =
        withContext(Dispatchers.IO) {
            val r = MediaMetadataRetriever()
            val bytes =
                runCatching {
                        if (path.startsWith("content://")) r.setDataSource(context, android.net.Uri.parse(path)) else r.setDataSource(path)
                        r.embeddedPicture
                    }
                    .getOrNull()
            runCatching { r.release() }
            if (bytes != null && bytes.size > 2000) return@withContext NjImages.saveImage(context, bytes, NjSmartDl.safe(name).take(60).ifEmpty { "NJ cover" }, "jpg") != null
            val urls = (if (pageUrl.isNotBlank()) bestThumb(pageUrl) else emptyList()) + listOf(thumbUrl)
            fromUrl(context, urls, name)
        }
}

/** Extra 3: leise Videos automatisch lauter (gemessen mit EBU R128, nur Anheben, eingebauter Begrenzer). */
object NjVideoBoost {
    private const val K = "nj_video_boost"
    fun enabled() = runCatching { K.getBoolean(true) }.getOrDefault(true)
    fun setEnabled(v: Boolean) = runCatching { K.updateBoolean(v) }

    /** Zusätzliche Verstärkung in Millibel für eine gemessene Lautheit (−16 LUFS Ziel, max. +12 dB). */
    fun gainMb(lufs: Float?): Int = if (lufs == null) 0 else ((-16f - lufs).coerceIn(0f, 12f) * 100).toInt()

    fun create(sessionId: Int): LoudnessEnhancer? = runCatching { LoudnessEnhancer(sessionId) }.getOrNull()

    fun apply(e: LoudnessEnhancer?, lufs: Float?, on: Boolean) {
        e ?: return
        runCatching {
            val g = if (on) gainMb(lufs) else 0
            e.setTargetGain(g)
            e.enabled = g > 0
        }
    }
}

/** Extra 2: Speicher fast voll → Hinweis mit Weg zum Aufräumen. */
object NjStorage {
    const val LOW_BYTES = 1_000L * 1024 * 1024

    fun freeBytes(path: String? = null): Long =
        runCatching { StatFs(File(path ?: App.videoDownloadDir).let { if (it.exists()) it.absolutePath else App.context.filesDir.absolutePath }).availableBytes }.getOrDefault(Long.MAX_VALUE)

    fun low(): Boolean = freeBytes() < LOW_BYTES

    @Volatile private var warned = false

    /** Beim Start eines Downloads einmal pro Sitzung warnen, wenn der Speicher knapp ist. */
    fun warnOnce() {
        if (warned) return
        Thread {
            val free = freeBytes()
            if (free < LOW_BYTES && !warned) {
                warned = true
                com.junkfood.seal.util.ToastUtil.makeToastSuspend(App.context.getString(R.string.nj_storage_low, gb(free)))
            }
        }.start()
    }

    fun gb(bytes: Long): String = String.format(java.util.Locale.US, "%.1f", bytes / 1024f / 1024f / 1024f)
}

@Composable
fun NjStorageCard(onClean: () -> Unit) {
    val c = LocalGlassColors.current
    val free by produceState(Long.MAX_VALUE) { value = withContext(Dispatchers.IO) { NjStorage.freeBytes() } }
    var hidden by remember { mutableStateOf(false) }
    if (hidden || free >= NjStorage.LOW_BYTES) return
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Color(0xFFFF8A3D).copy(alpha = .16f)).border(1.dp, Color(0xFFFF8A3D).copy(alpha = .5f), shape).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("💾", fontSize = 22.sp)
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(stringResource(R.string.nj_storage_low, NjStorage.gb(free)), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.nj_storage_low_sub), color = c.inkSoft, fontSize = 12.sp)
        }
        Text(
            stringResource(R.string.nj_storage_clean), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp,
            modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFFFF8A3D)).clickable { onClean() }.padding(horizontal = 12.dp, vertical = 7.dp),
        )
        Text("✕", color = c.inkSoft, modifier = Modifier.clip(CircleShape).clickable { hidden = true }.padding(8.dp))
    }
}

/** Extra 8: kurze Startanimation (unter 1 Sekunde) – NJ-Logo mit goldenem Lichtstreif, nur beim Kaltstart. */
object NjSplashState {
    @Volatile var shown = false
}

@Composable
fun NjSplash() {
    if (NjSplashState.shown) return
    var visible by remember { mutableStateOf(true) }
    val scale = remember { Animatable(.7f) }
    val shine = remember { Animatable(-1f) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        scale.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
        shine.animateTo(1.2f, tween(360))
        fade.animateTo(0f, tween(220))
        NjSplashState.shown = true
        visible = false
    }
    if (!visible) return
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = fade.value }
            .background(Brush.verticalGradient(listOf(Color(0xFF1D1540), Color(0xFF0B0818))))
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value }) {
            Box(Modifier.size(120.dp).clip(RoundedCornerShape(32.dp)).background(Brush.linearGradient(listOf(Color(0xFFFFE08A), Color(0xFFE9A93A), Color(0xFFB8741A)))), contentAlignment = Alignment.Center) {
                Text("NJ", color = Color(0xFF2A1A00), fontSize = 50.sp, fontWeight = FontWeight.Black)
                // Lichtstreif
                Box(
                    Modifier.fillMaxSize().graphicsLayer { translationX = shine.value * 260f }
                        .background(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = .55f), Color.Transparent)))
                )
            }
            Text("NJ Video", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Text("نورس جسري · Nawras Jessri", color = GlassPalette.Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** Gemerkte Stelle als Anteil (für den „Weiterschauen“-Balken auf den Karten). */
object NjWatched {
    private fun key(path: String) = "nj_dur_" + path.hashCode()

    fun saveDuration(path: String, duration: Long) {
        if (duration > 0) runCatching { com.junkfood.seal.util.PreferenceUtil.run { key(path).updateLong(duration) } }
    }

    fun progress(path: String): Float? {
        val pos = NjResume.get(path)
        if (pos <= 0) return null
        val d = runCatching { com.junkfood.seal.util.PreferenceUtil.run { key(path).getLong(0L) } }.getOrDefault(0L)
        return if (d > 0) (pos.toFloat() / d).coerceIn(0.02f, 1f) else null
    }
}
