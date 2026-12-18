package com.junkfood.seal.ui.page.nj

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.service.wallpaper.WallpaperService
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.SurfaceHolder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Gif
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.KeyboardVoice
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.ViewWeek
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassChoice
import com.junkfood.seal.ui.glass.GlassIcon
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassPrimaryButton
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.ToastUtil
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

// =============================================================================================
// NJ Studio (3.0): Teilen für Status, Foto aus Video, Tempo und Video-Hintergrund
// (Status-Studio und Text-Sticker wurden in 3.0.2 auf Wunsch des Nutzers entfernt)
// =============================================================================================

/** Bildhilfen für Sticker aus Videobildern. */
object NjArt {
    private fun drawFit(canvas: Canvas, src: Bitmap, w: Int, h: Int) {
        val sc = minOf(w.toFloat() / src.width, h.toFloat() / src.height)
        val m = android.graphics.Matrix().apply {
            postScale(sc, sc)
            postTranslate((w - src.width * sc) / 2f, (h - src.height * sc) / 2f)
        }
        canvas.drawBitmap(src, m, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
    }

    /** Leicht pulsierende Bildfolge (für animierte WhatsApp-Sticker). */
    fun pulse(base: Bitmap, frames: Int = 12, from: Float = 0.9f, to: Float = 1f): List<Bitmap> =
        (0 until frames).map { i ->
            val t = kotlin.math.sin(Math.PI * i / frames).toFloat()
            val sc = from + (to - from) * t
            Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888).also { b ->
                val cv = Canvas(b)
                cv.scale(sc, sc, 256f, 256f)
                cv.drawBitmap(base, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
            }
        }

    /** Bild passend in 512 × 512 mit transparentem Rand. */
    fun fit512(src: Bitmap): Bitmap = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888).also { drawFit(Canvas(it), src, 512, 512) }
}

/** Animierte WhatsApp-Sticker aus Einzelbildern (über FFmpeg/libwebp, höchstens 500 KB). */
object NjStickerMaker {
    suspend fun fromFrames(context: Context, frames: List<Bitmap>, fps: Int = 10): File? =
        withContext(Dispatchers.IO) {
            val tmp = File(context.cacheDir, "nj_frames").apply {
                deleteRecursively()
                mkdirs()
            }
            frames.forEachIndexed { i, b -> File(tmp, "f%02d.png".format(Locale.US, i)).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
            val pack = NjStickers.currentPack(context)
            val f = NjStickers.newStickerFile(context)
            var ok = false
            for (q in listOf(75, 55, 35, 20)) {
                ok = NjFfmpeg.run(
                    context,
                    listOf("-framerate", "$fps", "-i", File(tmp, "f%02d.png").absolutePath, "-vf", "format=rgba", "-an",
                        "-c:v", "libwebp", "-lossless", "0", "-q:v", "$q", "-compression_level", "4", "-loop", "0", "-preset", "picture",
                        f.absolutePath),
                    0,
                )
                if (!ok || f.length() <= 490_000) break
            }
            tmp.deleteRecursively()
            if (ok && f.length() in 1..490_000) {
                NjStickers.onStickerAdded(context, pack)
                f
            } else {
                f.delete()
                null
            }
        }
}

private val videoExt = setOf("mp4", "mkv", "webm", "mov", "3gp", "m4v", "avi")

internal fun isVideoPath(path: String) = File(path).extension.lowercase() in videoExt

private fun loadBitmap(path: String, maxSide: Int = 1280): Bitmap? =
    runCatching {
            if (isVideoPath(path))
                MediaMetadataRetriever().run {
                    setDataSource(path)
                    val d = extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    val b = getFrameAtTime(minOf(1_000_000L, d * 500), MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    release()
                    b
                }
            else if (Build.VERSION.SDK_INT >= 28)
                android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(File(path))) { dec, info, _ ->
                    dec.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                    val big = maxOf(info.size.width, info.size.height)
                    if (big > maxSide) dec.setTargetSampleSize((big / maxSide).coerceAtLeast(1))
                }
            else {
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, o)
                val big = maxOf(o.outWidth, o.outHeight)
                BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = (big / maxSide).coerceAtLeast(1) })
            }
        }
        .getOrNull()

/** Mehrere Dateien auf einmal teilen (z. B. alle Teile an WhatsApp). */
fun njShareMany(context: Context, paths: List<String>, whatsapp: Boolean = false) {
    if (paths.isEmpty()) return
    if (paths.size == 1) return njShare(context, paths.first(), whatsapp)
    val uris = ArrayList(paths.map { FileProvider.getUriForFile(context, context.packageName + ".provider", File(it)) })
    val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
        type = if (paths.all(::isVideoPath)) "video/*" else "*/*"
        putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    if (whatsapp) {
        NjStickers.whatsappPackages(context).firstOrNull()?.let { pkg ->
            if (runCatching { context.startActivity(Intent(intent).setPackage(pkg)) }.isSuccess) return
        }
    }
    runCatching { context.startActivity(Intent.createChooser(intent, context.getString(R.string.share))) }
}

private fun safeName(s: String) = s.replace(Regex("[\\\\/:*?\"<>|%]"), "_").trim().take(60).ifEmpty { "NJ" }

@Composable
private fun DoneActions(context: Context, paths: List<String>, onDismiss: () -> Unit) {
    GlassPrimaryButton(stringResource(R.string.nj_send_wa), Modifier.fillMaxWidth(), tint = GlassTint.Green) {
        njShareMany(context, paths, whatsapp = true)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassPrimaryButton(stringResource(R.string.share), Modifier.weight(1f), tint = GlassTint.Violet, icon = Icons.Outlined.Share) {
            njShareMany(context, paths)
        }
        GlassPrimaryButton(stringResource(R.string.nj_done), Modifier.weight(1f)) { onDismiss() }
    }
}

@Composable
private fun ChoiceRow(labels: List<String>, selected: Int, enabled: Boolean = true, onSelect: (Int) -> Unit) {
    val c = LocalGlassColors.current
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.forEachIndexed { i, label ->
            val sel = i == selected
            Text(
                label,
                color = if (sel) Color.White else c.ink,
                fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, textAlign = TextAlign.Center, maxLines = 1,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                    .background(if (sel) GlassPalette.Teal else c.chip)
                    .clickable(enabled = enabled) { onSelect(i) }.padding(vertical = 9.dp),
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 1 · Für den Status teilen (30 / 60 / 90 s)
// ---------------------------------------------------------------------------------------------

/** Teilt ein Video in Status-Teile (30/60/90 s); gemeinsam für das Blatt und die automatische Variante (3.2.0). */
internal object NjStatusSplit {
    suspend fun run(
        context: android.content.Context,
        path: String,
        title: String,
        secs: Int,
        total: Long = NjFfmpeg.durationMs(path).coerceAtLeast(1000L),
        onProgress: (Float) -> Unit = {},
    ): Pair<File, List<File>>? {
        val base = safeName(title)
        var dir = File(toolsDir("Status"), base)
        var n = 2
        while (dir.exists()) dir = File(toolsDir("Status"), "$base ($n)").also { n++ }
        dir.mkdirs()
        // etwas kürzer als die Grenze, damit WhatsApp nicht nachschneidet
        val cut = String.format(Locale.US, "%.1f", secs - 0.2)
        val ok = NjFfmpeg.run(
            context,
            listOf("-i", path, "-map", "0:v:0", "-map", "0:a:0?", "-c:v", "libx264", "-preset", "veryfast", "-crf", "23",
                "-pix_fmt", "yuv420p", "-force_key_frames", "expr:gte(t,n_forced*$cut)", "-c:a", "aac", "-b:a", "128k",
                "-f", "segment", "-segment_time", cut, "-segment_time_delta", "0.05", "-reset_timestamps", "1", "-segment_start_number", "1",
                "-segment_format_options", "movflags=+faststart", File(dir, "$base %02d.mp4").absolutePath),
            total,
            onProgress = onProgress,
        )
        val files = dir.listFiles { f -> f.extension == "mp4" && f.length() > 0 }.orEmpty().sortedBy { it.name }
        if (!ok || files.isEmpty()) {
            dir.deleteRecursively()
            return null
        }
        // sehr kurzen Rest (< 1,5 s) entfernen
        val list = files.filterIndexed { i, f -> i == 0 || NjFfmpeg.durationMs(f.absolutePath) >= 1500 || run { f.delete(); false } }
        list.forEach { scan(context, it) }
        return dir to list
    }
}

@Composable
internal fun NjSplitSheet(info: DownloadedVideoInfo, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val scope = rememberCoroutineScope()
    val total = remember { NjFfmpeg.durationMs(info.videoPath).coerceAtLeast(1000L) }
    val options = listOf(30, 60, 90)
    var seg by remember { mutableIntStateOf(1) }
    var state by remember { mutableStateOf<JobState>(JobState.Idle) }
    var parts by remember { mutableStateOf<List<File>>(emptyList()) }
    var job by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(Unit) { onDispose { job?.cancel() } }
    val secs = options[seg]
    val count = ((total + secs * 1000L - 1500) / (secs * 1000L)).toInt().coerceAtLeast(1)

    fun start() {
        job = scope.launch {
            state = JobState.Running(0f)
            val res = NjStatusSplit.run(context, info.videoPath, info.videoTitle, secs, total) { state = JobState.Running(it) }
            if (res != null) {
                parts = res.second
                state = JobState.Done(res.first)
            } else state = JobState.Failed(context.getString(R.string.nj_tool_failed))
        }
    }

    ToolSheet(stringResource(R.string.nj_tool_split), Icons.Outlined.ViewWeek, GlassTint.Green, state, onDismiss) {
        Text(info.videoTitle, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(stringResource(R.string.nj_split_desc), color = c.inkSoft, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { i, s ->
                GlassChoice(
                    title = stringResource(R.string.nj_split_sec, s),
                    subtitle = stringResource(R.string.nj_split_parts, ((total + s * 1000L - 1500) / (s * 1000L)).toInt().coerceAtLeast(1)),
                    selected = seg == i,
                    modifier = Modifier.weight(1f),
                ) { if (state !is JobState.Running) seg = i }
            }
        }
        when (val s = state) {
            JobState.Idle ->
                GlassPrimaryButton(stringResource(R.string.nj_split_make) + " · " + stringResource(R.string.nj_split_parts, count), Modifier.fillMaxWidth(), tint = GlassTint.Green) { start() }
            is JobState.Running -> ProgressBlock(s)
            is JobState.Failed -> {
                ResultBanner(false, s.message)
                GlassPrimaryButton(stringResource(R.string.nj_retry), Modifier.fillMaxWidth()) { start() }
            }
            is JobState.Done -> {
                ResultBanner(true, stringResource(R.string.nj_split_done, parts.size))
                parts.forEachIndexed { i, f ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.chip).padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("🎬 " + stringResource(R.string.nj_part, i + 1), fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text(
                            fmtTime(NjFfmpeg.durationMs(f.absolutePath)),
                            color = c.inkSoft, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp),
                        )
                        Icon(Icons.Outlined.Share, stringResource(R.string.share), tint = GlassPalette.Teal,
                            modifier = Modifier.size(22.dp).clickable { njShare(context, f.absolutePath, whatsapp = true) })
                    }
                }
                GlassPrimaryButton(stringResource(R.string.nj_send_all_wa), Modifier.fillMaxWidth(), tint = GlassTint.Green) {
                    njShareMany(context, parts.map { it.absolutePath }, whatsapp = true)
                }
                GlassPrimaryButton(stringResource(R.string.nj_done), Modifier.fillMaxWidth()) { onDismiss() }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 4 · Foto aus dem Video (genaues Einzelbild in voller Qualität)
// ---------------------------------------------------------------------------------------------

private fun videoFps(path: String): Float =
    runCatching {
            MediaMetadataRetriever().run {
                setDataSource(path)
                val fps =
                    extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)?.toFloatOrNull()
                        ?: if (Build.VERSION.SDK_INT >= 28) {
                            val n = extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toFloatOrNull()
                            val d = extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toFloatOrNull()
                            if (n != null && d != null && d > 0) n * 1000f / d else null
                        } else null
                release()
                fps
            }
        }
        .getOrNull()
        ?.takeIf { it in 5f..120f } ?: 30f

private fun exactFrame(path: String, ms: Long, maxSide: Int?): Bitmap? =
    runCatching {
            MediaMetadataRetriever().run {
                setDataSource(path)
                val b =
                    if (maxSide != null && Build.VERSION.SDK_INT >= 27) getScaledFrameAtTime(ms * 1000, MediaMetadataRetriever.OPTION_CLOSEST, maxSide, maxSide)
                    else getFrameAtTime(ms * 1000, MediaMetadataRetriever.OPTION_CLOSEST)
                release()
                b
            }
        }
        .getOrNull()

@Composable
internal fun NjFrameSheet(info: DownloadedVideoInfo, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val scope = rememberCoroutineScope()
    val total = remember { NjFfmpeg.durationMs(info.videoPath).coerceAtLeast(1L) }
    val step = remember { (1000f / videoFps(info.videoPath)).toLong().coerceAtLeast(10L) }
    var pos by remember { mutableLongStateOf(minOf(1000L, total / 2)) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var state by remember { mutableStateOf<JobState>(JobState.Idle) }
    var saved by remember { mutableStateOf<File?>(null) }
    var size by remember { mutableStateOf(0 to 0) }
    var sticker by remember { mutableStateOf<File?>(null) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(pos) {
        delay(120)
        preview = withContext(Dispatchers.IO) { exactFrame(info.videoPath, pos, 720) }
    }

    fun move(d: Long) {
        pos = (pos + d).coerceIn(0L, (total - 1).coerceAtLeast(0L))
        state = JobState.Idle
        saved = null
    }

    fun save() {
        scope.launch {
            state = JobState.Running(0f)
            val f = withContext(Dispatchers.IO) {
                val b = exactFrame(info.videoPath, pos, null) ?: return@withContext null
                size = b.width to b.height
                uniqueFile(toolsDir("Photos"), safeName(info.videoTitle) + " – " + fmtTime(pos).replace(':', '.'), "jpg").also { out ->
                    out.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                }
            }
            if (f != null && f.length() > 0) {
                scan(context, f)
                saved = f
                state = JobState.Done(f)
            } else state = JobState.Failed(context.getString(R.string.nj_tool_failed))
        }
    }

    ToolSheet(stringResource(R.string.nj_tool_frame), Icons.Outlined.PhotoCamera, GlassTint.Blue, state, onDismiss) {
        if (sticker != null) {
            StickerDone(sticker!!) { sticker = null }
            return@ToolSheet
        }
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF355C9A), GlassPalette.Navy))),
            contentAlignment = Alignment.Center,
        ) {
            preview?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
            Text(
                "${fmtTime(pos)}.${"%03d".format(Locale.US, pos % 1000)}",
                color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = .45f)).padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        Slider(
            value = pos.toFloat(),
            onValueChange = { move(it.toLong() - pos) },
            valueRange = 0f..total.toFloat(),
            colors = SliderDefaults.colors(thumbColor = GlassPalette.Gold, activeTrackColor = GlassPalette.Gold),
        )
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("−1s" to -1000L, "‹ 1" to -step, "1 ›" to step, "+1s" to 1000L).forEach { (label, d) ->
                    Text(
                        label, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(c.chip).clickable { move(d) }.padding(vertical = 10.dp),
                    )
                }
            }
        }
        when (val s = state) {
            JobState.Idle -> GlassPrimaryButton(stringResource(R.string.nj_frame_save), Modifier.fillMaxWidth(), tint = GlassTint.Blue, icon = Icons.Outlined.PhotoCamera) { save() }
            is JobState.Running -> ProgressBlock(s)
            is JobState.Failed -> {
                ResultBanner(false, s.message)
                GlassPrimaryButton(stringResource(R.string.nj_retry), Modifier.fillMaxWidth()) { save() }
            }
            is JobState.Done -> {
                val f = saved ?: return@ToolSheet
                ResultBanner(true, stringResource(R.string.nj_frame_saved, size.first, size.second))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassPrimaryButton(stringResource(R.string.nj_frame_sticker), Modifier.weight(1f), tint = GlassTint.Green, icon = Icons.Outlined.EmojiEmotions) {
                        if (busy) return@GlassPrimaryButton
                        busy = true
                        scope.launch {
                            val frames = withContext(Dispatchers.Default) {
                                val b = loadBitmap(f.absolutePath, 1024) ?: return@withContext emptyList()
                                NjArt.pulse(NjArt.fit512(b), frames = 10, from = 0.94f, to = 1f)
                            }
                            sticker = if (frames.isEmpty()) null else NjStickerMaker.fromFrames(context, frames)
                            if (sticker == null) ToastUtil.makeToast(context.getString(R.string.nj_tool_failed))
                            busy = false
                        }
                    }
                    GlassPrimaryButton(stringResource(R.string.nj_frame_vault), Modifier.weight(1f), tint = GlassTint.Navy, icon = Icons.Outlined.Lock) {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { NjVault.add(context, f) }
                            ToastUtil.makeToast(context.getString(if (ok) R.string.nj_frame_vaulted else R.string.nj_tool_failed))
                            if (ok) {
                                saved = null
                                state = JobState.Idle
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassPrimaryButton(stringResource(R.string.share), Modifier.weight(1f), tint = GlassTint.Violet, icon = Icons.Outlined.Share) {
                        njShare(context, f.absolutePath)
                    }
                    GlassPrimaryButton(stringResource(R.string.nj_done), Modifier.weight(1f)) { onDismiss() }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 20 · Tempo (0,5× – 2×)
// ---------------------------------------------------------------------------------------------

@Composable
internal fun NjSpeedSheet(info: DownloadedVideoInfo, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val scope = rememberCoroutineScope()
    val audio = info.isAudio()
    val total = remember { NjFfmpeg.durationMs(info.videoPath) }
    val hasAudio = remember {
        runCatching {
                MediaMetadataRetriever().run {
                    setDataSource(info.videoPath)
                    val a = extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
                    release()
                    a
                }
            }
            .getOrDefault(true)
    }
    val speeds = listOf(0.5f, 0.75f, 1.25f, 1.5f, 2f)
    var sel by remember { mutableIntStateOf(3) }
    var state by remember { mutableStateOf<JobState>(JobState.Idle) }
    var job by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(Unit) { onDispose { job?.cancel() } }
    val sp = speeds[sel]
    val spText = String.format(Locale.US, "%.2f", sp).trimEnd('0').trimEnd('.')

    fun start() {
        job = scope.launch {
            state = JobState.Running(0f)
            val src = File(info.videoPath)
            val ext = if (!audio) "mp4" else if (src.extension.equals("mp3", true)) "mp3" else "m4a"
            val dir = if (audio) File(App.audioDownloadDir, "NJ Tools").apply { mkdirs() } else toolsDir("Clips")
            val f = uniqueFile(dir, src.nameWithoutExtension + " (${spText}x)", ext)
            val s = String.format(Locale.US, "%.3f", sp)
            val aCodec = if (ext == "mp3") listOf("-c:a", "libmp3lame", "-q:a", "2") else listOf("-c:a", "aac", "-b:a", "160k")
            val args =
                if (audio) listOf("-i", info.videoPath, "-vn", "-af", "atempo=$s") + aCodec + f.absolutePath
                else
                    listOf("-i", info.videoPath, "-filter_complex",
                        "[0:v]setpts=PTS/$s[v]" + if (hasAudio) ";[0:a]atempo=$s[a]" else "", "-map", "[v]") +
                        (if (hasAudio) listOf("-map", "[a]") + aCodec else listOf("-an")) +
                        listOf("-c:v", "libx264", "-preset", "veryfast", "-crf", "22", "-pix_fmt", "yuv420p", "-movflags", "+faststart", f.absolutePath)
            val ok = NjFfmpeg.run(context, args, (total / sp).toLong()) { state = JobState.Running(it) }
            state =
                if (ok && f.length() > 0) {
                    scan(context, f)
                    DatabaseUtil.insertInfo(info.copy(id = 0, videoTitle = f.nameWithoutExtension, videoPath = f.absolutePath))
                    JobState.Done(f)
                } else {
                    f.delete()
                    JobState.Failed(context.getString(R.string.nj_tool_failed))
                }
        }
    }

    ToolSheet(stringResource(R.string.nj_tool_speed), Icons.Outlined.Speed, GlassTint.Violet, state, onDismiss) {
        Text(info.videoTitle, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            speeds.forEachIndexed { i, v ->
                GlassChoice(
                    title = String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.') + "×",
                    subtitle = stringResource(if (v < 1f) R.string.nj_speed_slow else R.string.nj_speed_fast),
                    selected = sel == i,
                    modifier = Modifier.weight(1f),
                ) { if (state !is JobState.Running) sel = i }
            }
        }
        Text(stringResource(R.string.nj_speed_desc, fmtTime(total), fmtTime((total / sp).toLong())), color = c.inkSoft, fontSize = 13.sp)
        when (val s = state) {
            JobState.Idle -> GlassPrimaryButton(stringResource(R.string.nj_save), Modifier.fillMaxWidth(), tint = GlassTint.Violet) { start() }
            is JobState.Running -> ProgressBlock(s)
            is JobState.Failed -> {
                ResultBanner(false, s.message)
                GlassPrimaryButton(stringResource(R.string.nj_retry), Modifier.fillMaxWidth()) { start() }
            }
            is JobState.Done -> {
                ResultBanner(true, stringResource(R.string.nj_tool_saved, s.file.name))
                DoneActions(context, listOf(s.file.absolutePath), onDismiss)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 23 · Video als Live-Hintergrund
// ---------------------------------------------------------------------------------------------

object NjWallpaper {
    fun file(context: Context) = File(context.filesDir, "nj_wallpaper.mp4")

    fun open(context: Context) {
        val component = ComponentName(context, NjVideoWallpaper::class.java)
        val ok = runCatching {
                context.startActivity(
                    Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                        .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            .isSuccess
        if (!ok) runCatching { context.startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    fun isActive(context: Context): Boolean =
        runCatching { WallpaperManager.getInstance(context).wallpaperInfo?.packageName == context.packageName }.getOrDefault(false)
}

class NjVideoWallpaper : WallpaperService() {
    override fun onCreateEngine(): Engine = VideoEngine()

    inner class VideoEngine : Engine() {
        private var player: MediaPlayer? = null
        private var loaded = 0L

        private fun release() {
            runCatching { player?.release() }
            player = null
        }

        private fun start(holder: SurfaceHolder) {
            release()
            val f = NjWallpaper.file(this@NjVideoWallpaper)
            if (!f.exists()) return
            loaded = f.lastModified()
            player = runCatching {
                    MediaPlayer().apply {
                        setSurface(holder.surface)
                        setDataSource(f.absolutePath)
                        isLooping = true
                        setVolume(0f, 0f)
                        setOnPreparedListener { mp ->
                            runCatching { mp.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING) }
                            if (isVisible) mp.start()
                        }
                        prepareAsync()
                    }
                }
                .getOrNull()
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            start(holder)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            if (visible) {
                if (NjWallpaper.file(this@NjVideoWallpaper).lastModified() != loaded || player == null) start(surfaceHolder)
                else runCatching { player?.start() }
            } else runCatching { player?.pause() }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            release()
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            release()
            super.onDestroy()
        }
    }
}

@Composable
internal fun NjWallpaperSheet(info: DownloadedVideoInfo, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val scope = rememberCoroutineScope()
    val total = remember { NjFfmpeg.durationMs(info.videoPath).coerceAtLeast(1000L) }
    val lengths = listOf(5, 10, 15, 30)
    var len by remember { mutableIntStateOf(1) }
    var start by remember { mutableLongStateOf(0L) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var state by remember { mutableStateOf<JobState>(JobState.Idle) }
    var job by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(Unit) { onDispose { job?.cancel() } }
    val dur = minOf(lengths[len] * 1000L, total)
    val maxStart = (total - dur).coerceAtLeast(0L)
    LaunchedEffect(start) {
        delay(150)
        preview = withContext(Dispatchers.IO) { frameAt(info.videoPath, start, 480) }
    }

    fun make() {
        job = scope.launch {
            state = JobState.Running(0f)
            val dm = context.resources.displayMetrics
            val sw = minOf(dm.widthPixels, dm.heightPixels)
            val sh = maxOf(dm.widthPixels, dm.heightPixels)
            val w = (minOf(sw, 1080) / 2) * 2
            val h = ((w.toLong() * sh / sw).toInt() / 2) * 2
            val tmp = File(context.filesDir, "nj_wallpaper_tmp.mp4")
            val ok = NjFfmpeg.run(
                context,
                listOf("-ss", NjFfmpeg.seconds(start), "-t", NjFfmpeg.seconds(dur), "-i", info.videoPath, "-an",
                    "-vf", "scale=$w:$h:force_original_aspect_ratio=increase,crop=$w:$h,fps=30",
                    "-c:v", "libx264", "-preset", "veryfast", "-crf", "23", "-pix_fmt", "yuv420p", "-movflags", "+faststart", tmp.absolutePath),
                dur,
            ) { state = JobState.Running(it) }
            if (ok && tmp.length() > 0) {
                val target = NjWallpaper.file(context)
                target.delete()
                tmp.renameTo(target)
                state = JobState.Done(target)
                if (!NjWallpaper.isActive(context)) NjWallpaper.open(context)
            } else {
                tmp.delete()
                state = JobState.Failed(context.getString(R.string.nj_tool_failed))
            }
        }
    }

    ToolSheet(stringResource(R.string.nj_tool_wallpaper), Icons.Outlined.Wallpaper, GlassTint.Teal, state, onDismiss) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.width(96.dp).aspectRatio(9f / 19f).clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF355C9A), GlassPalette.Navy)))
                    .border(2.dp, c.stroke, RoundedCornerShape(16.dp)),
            ) {
                preview?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(info.videoTitle, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.nj_wp_desc), color = c.inkSoft, fontSize = 12.5.sp)
            }
        }
        ChoiceRow(lengths.map { stringResource(R.string.nj_split_sec, it) }, len, state !is JobState.Running) { len = it }
        if (maxStart > 0) {
            Text(stringResource(R.string.nj_wp_from, fmtTime(start)), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Slider(
                value = start.coerceAtMost(maxStart).toFloat(),
                onValueChange = { start = it.toLong() },
                valueRange = 0f..maxStart.toFloat(),
                enabled = state !is JobState.Running,
                colors = SliderDefaults.colors(thumbColor = GlassPalette.Teal, activeTrackColor = GlassPalette.Teal),
            )
        }
        when (val s = state) {
            JobState.Idle -> GlassPrimaryButton(stringResource(R.string.nj_wp_make), Modifier.fillMaxWidth(), tint = GlassTint.Teal, icon = Icons.Outlined.Wallpaper) { make() }
            is JobState.Running -> ProgressBlock(s)
            is JobState.Failed -> {
                ResultBanner(false, s.message)
                GlassPrimaryButton(stringResource(R.string.nj_retry), Modifier.fillMaxWidth()) { make() }
            }
            is JobState.Done -> {
                ResultBanner(true, stringResource(if (NjWallpaper.isActive(context)) R.string.nj_wp_updated else R.string.nj_wp_ready))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassPrimaryButton(stringResource(R.string.nj_wp_open), Modifier.weight(1f), tint = GlassTint.Teal) { NjWallpaper.open(context) }
                    GlassPrimaryButton(stringResource(R.string.nj_done), Modifier.weight(1f)) { onDismiss() }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 4.11.0 · Ton des Videos: stumm, durch Lied ersetzen oder Lied unterlegen
// ---------------------------------------------------------------------------------------------

internal enum class NjSoundMode { Mute, Replace, Mix }

internal object NjSoundSwap {
    /** FFmpeg-Argumente; Video wird nie neu kodiert (-c:v copy). */
    fun args(video: String, song: String?, mode: NjSoundMode, out: String, videoHasAudio: Boolean): List<String> =
        when {
            mode == NjSoundMode.Mute || song == null ->
                listOf("-i", video, "-map", "0:v:0", "-c:v", "copy", "-an", "-movflags", "+faststart", out)
            mode == NjSoundMode.Mix && videoHasAudio ->
                listOf("-i", video, "-stream_loop", "-1", "-i", song, "-filter_complex",
                    "[0:a]volume=0.35[o];[1:a]volume=1.0[s];[o][s]amix=inputs=2:duration=first:dropout_transition=0[a]",
                    "-map", "0:v:0", "-map", "[a]", "-c:v", "copy", "-c:a", "aac", "-b:a", "192k", "-shortest", "-movflags", "+faststart", out)
            else ->
                listOf("-i", video, "-stream_loop", "-1", "-i", song,
                    "-map", "0:v:0", "-map", "1:a:0", "-c:v", "copy", "-c:a", "aac", "-b:a", "192k", "-shortest", "-movflags", "+faststart", out)
        }
}

@Composable
internal fun NjSoundSwapSheet(info: DownloadedVideoInfo, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val scope = rememberCoroutineScope()
    val total = remember { NjFfmpeg.durationMs(info.videoPath) }
    val hasAudio = remember {
        runCatching {
                MediaMetadataRetriever().run {
                    setDataSource(info.videoPath)
                    val a = extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
                    release()
                    a
                }
            }
            .getOrDefault(true)
    }
    var mode by remember { mutableStateOf(NjSoundMode.Replace) }
    var song by remember { mutableStateOf<File?>(null) }
    var songName by remember { mutableStateOf("") }
    var state by remember { mutableStateOf<JobState>(JobState.Idle) }
    var job by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(Unit) { onDispose { job?.cancel() } }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val f = withContext(Dispatchers.IO) {
                runCatching {
                    val dst = File(context.cacheDir, "nj_song_swap")
                    context.contentResolver.openInputStream(uri)?.use { i -> dst.outputStream().use { i.copyTo(it) } }
                    dst.takeIf { it.length() > 0 }
                }.getOrNull()
            }
            song = f
            songName = runCatching {
                context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) it.getString(0) else null
                }
            }.getOrNull() ?: "♪"
        }
    }

    fun start() {
        job = scope.launch {
            state = JobState.Running(0f)
            val src = File(info.videoPath)
            val tag = context.getString(if (mode == NjSoundMode.Mute) R.string.nj_snd_tag_mute else R.string.nj_snd_tag_new)
            val f = uniqueFile(toolsDir("Clips"), src.nameWithoutExtension + " ($tag)", "mp4")
            val ok = NjFfmpeg.run(context, NjSoundSwap.args(info.videoPath, song?.absolutePath, mode, f.absolutePath, hasAudio), total) {
                state = JobState.Running(it)
            }
            state =
                if (ok && f.length() > 0) {
                    scan(context, f)
                    DatabaseUtil.insertInfo(info.copy(id = 0, videoTitle = f.nameWithoutExtension, videoPath = f.absolutePath))
                    JobState.Done(f)
                } else {
                    f.delete()
                    JobState.Failed(context.getString(R.string.nj_tool_failed))
                }
        }
    }

    ToolSheet(stringResource(R.string.nj_tool_sound), Icons.Outlined.MusicNote, GlassTint.Rose, state, onDismiss) {
        Text(info.videoTitle, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NjSoundMode.entries.filter { it != NjSoundMode.Mix || hasAudio }.forEach { m ->
                GlassChoice(
                    title = stringResource(when (m) {
                        NjSoundMode.Mute -> R.string.nj_snd_mute
                        NjSoundMode.Replace -> R.string.nj_snd_replace
                        NjSoundMode.Mix -> R.string.nj_snd_mix
                    }),
                    subtitle = stringResource(when (m) {
                        NjSoundMode.Mute -> R.string.nj_snd_mute_sub
                        NjSoundMode.Replace -> R.string.nj_snd_replace_sub
                        NjSoundMode.Mix -> R.string.nj_snd_mix_sub
                    }),
                    selected = mode == m,
                    modifier = Modifier.weight(1f),
                ) { if (state !is JobState.Running) mode = m }
            }
        }
        if (mode != NjSoundMode.Mute) {
            GlassPrimaryButton(
                if (song == null) stringResource(R.string.nj_snd_pick) else "♪ $songName",
                Modifier.fillMaxWidth(),
                tint = GlassTint.Slate,
            ) { if (state !is JobState.Running) picker.launch("audio/*") }
        }
        Text(stringResource(R.string.nj_snd_desc), color = c.inkSoft, fontSize = 13.sp)
        val ready = mode == NjSoundMode.Mute || song != null
        when (val s = state) {
            JobState.Idle -> if (ready) GlassPrimaryButton(stringResource(R.string.nj_save), Modifier.fillMaxWidth(), tint = GlassTint.Rose) { start() }
            is JobState.Running -> ProgressBlock(s)
            is JobState.Failed -> {
                ResultBanner(false, s.message)
                GlassPrimaryButton(stringResource(R.string.nj_retry), Modifier.fillMaxWidth()) { start() }
            }
            is JobState.Done -> {
                ResultBanner(true, stringResource(R.string.nj_tool_saved, s.file.name))
                DoneActions(context, listOf(s.file.absolutePath), onDismiss)
            }
        }
    }
}
