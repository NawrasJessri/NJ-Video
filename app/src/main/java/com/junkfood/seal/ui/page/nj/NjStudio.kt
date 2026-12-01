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
// NJ Studio (3.0): Status-Studio mit Vorlagen, Text-Sticker, Teilen für Status, Foto aus Video,
// Tempo und Video-Hintergrund
// =============================================================================================

/** Text- und Hintergrund-Grafik (Arabisch über StaticLayout mit Cairo). */
object NjArt {
    val inks: List<Int> = listOf(0xFFFFFFFF, 0xFFF6CF72, 0xFF0E1B33, 0xFF25D366, 0xFFFF6B8B, 0xFF7FD8FF).map { it.toInt() }
    val gradients: List<IntArray> =
        listOf(
            intArrayOf(0xFF0E1B33.toInt(), 0xFF128A86.toInt()),
            intArrayOf(0xFF2B1055.toInt(), 0xFFD53369.toInt()),
            intArrayOf(0xFF1F5FD1.toInt(), 0xFF5AA9FF.toInt()),
            intArrayOf(0xFF0B3D2E.toInt(), 0xFF25D366.toInt()),
            intArrayOf(0xFF8A4B0F.toInt(), 0xFFF6CF72.toInt()),
            intArrayOf(0xFF141E30.toInt(), 0xFF3A5A8C.toInt()),
            intArrayOf(0xFF3A1C71.toInt(), 0xFFD76D77.toInt(), 0xFFFFAF7B.toInt()),
            intArrayOf(0xFF0F0C29.toInt(), 0xFF302B63.toInt(), 0xFF24243E.toInt()),
        )

    private var cachedFont: Typeface? = null

    fun font(context: Context): Typeface =
        cachedFont
            ?: (runCatching { ResourcesCompat.getFont(context, R.font.cairo) }.getOrNull()?.let { Typeface.create(it, Typeface.BOLD) }
                    ?: Typeface.DEFAULT_BOLD)
                .also { cachedFont = it }

    fun isLight(color: Int): Boolean {
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        return (r * 299 + g * 587 + b * 114) / 1000 > 150
    }

    private fun layout(text: String, paint: TextPaint, width: Int): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.05f)
            .setIncludePad(false)
            .build()

    /** Zeichnet [text] zentriert um (cx, cy); verkleinert die Schrift, bis er in maxW × maxH passt. */
    fun drawText(
        canvas: Canvas,
        context: Context,
        text: String,
        cx: Float,
        cy: Float,
        maxW: Int,
        maxH: Int,
        size: Float,
        ink: Int,
        box: Boolean,
        outline: Boolean = false,
    ) {
        if (text.isBlank()) return
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = font(context)
            color = ink
        }
        var s = size
        var l: StaticLayout
        while (true) {
            paint.textSize = s
            l = layout(text, paint, maxW)
            if (l.height <= maxH || s < 14f) break
            s *= 0.9f
        }
        val h = l.height.toFloat()
        var w = 0f
        for (i in 0 until l.lineCount) w = maxOf(w, l.getLineWidth(i))
        val top = cy - h / 2
        if (box) {
            val pad = s * 0.45f
            val r = RectF(cx - w / 2 - pad, top - pad * 0.7f, cx + w / 2 + pad, top + h + pad * 0.7f)
            val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (isLight(ink)) 0x8C0E1B33.toInt() else 0xE6FFFFFF.toInt() }
            canvas.drawRoundRect(r, pad * 1.2f, pad * 1.2f, bp)
            bp.style = Paint.Style.STROKE
            bp.strokeWidth = s * 0.05f
            bp.color = 0x66FFFFFF
            canvas.drawRoundRect(r, pad * 1.2f, pad * 1.2f, bp)
        }
        canvas.save()
        canvas.translate(cx - maxW / 2f, top)
        if (outline) {
            val sp = TextPaint(paint).apply {
                style = Paint.Style.STROKE
                strokeWidth = s * 0.18f
                strokeJoin = Paint.Join.ROUND
                color = if (isLight(ink)) 0xFF0E1B33.toInt() else 0xFFFFFFFF.toInt()
            }
            layout(text, sp, maxW).draw(canvas)
        } else if (!box) paint.setShadowLayer(s * 0.14f, 0f, s * 0.05f, 0xAA000000.toInt())
        l.draw(canvas)
        canvas.restore()
    }

    private fun drawCover(canvas: Canvas, src: Bitmap, w: Int, h: Int, fit: Boolean) {
        val sc = if (fit) minOf(w.toFloat() / src.width, h.toFloat() / src.height) else maxOf(w.toFloat() / src.width, h.toFloat() / src.height)
        val m = android.graphics.Matrix().apply {
            postScale(sc, sc)
            postTranslate((w - src.width * sc) / 2f, (h - src.height * sc) / 2f)
        }
        canvas.drawBitmap(src, m, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
    }

    /** Fertiges Bild w × h: Foto (mit unscharfem Rand) oder Verlauf, darauf der Text. */
    fun compose(
        context: Context,
        w: Int,
        h: Int,
        photo: Bitmap?,
        gradient: IntArray,
        text: String,
        ink: Int,
        box: Boolean,
        pos: Int,
        scale: Float,
        transparent: Boolean = false,
    ): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(out)
        if (!transparent) {
            if (photo != null) {
                val small = Bitmap.createBitmap((w / 24).coerceAtLeast(2), (h / 24).coerceAtLeast(2), Bitmap.Config.ARGB_8888)
                drawCover(Canvas(small), photo, small.width, small.height, fit = false)
                cv.drawBitmap(small, null, android.graphics.Rect(0, 0, w, h), Paint(Paint.FILTER_BITMAP_FLAG))
                cv.drawColor(0x66000000)
                drawCover(cv, photo, w, h, fit = true)
            } else {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), gradient, null, Shader.TileMode.CLAMP)
                }
                cv.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
                val glass = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x16FFFFFF }
                cv.drawCircle(w * 0.88f, h * 0.12f, w * 0.38f, glass)
                cv.drawCircle(w * 0.08f, h * 0.9f, w * 0.30f, glass)
                cv.drawCircle(w * 0.2f, h * 0.22f, w * 0.10f, glass)
            }
        }
        val cy = when (pos) { 0 -> h * 0.2f; 2 -> h * 0.8f; else -> h * 0.5f }
        drawText(cv, context, text, w / 2f, cy, (w * 0.84f).toInt(), (h * 0.34f).toInt(), w * 0.085f * scale, ink, box)
        return out
    }

    /** Text-Sticker 512 × 512 (transparent). */
    fun stickerBase(context: Context, text: String, ink: Int, bubble: Boolean): Bitmap {
        val out = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        drawText(Canvas(out), context, text, 256f, 256f, 420, 400, 118f, ink, box = bubble, outline = !bubble)
        return out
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
    fun fit512(src: Bitmap): Bitmap =
        Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888).also { drawCover(Canvas(it), src, 512, 512, fit = true) }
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

/** Vorlagen für Anlässe – passende werden je nach Hidschri-Datum, Wochentag und Uhrzeit zuerst vorgeschlagen. */
data class NjTemplate(val id: String, @androidx.annotation.StringRes val text: Int, val gradient: Int, val ink: Int)

object NjOccasions {
    val all =
        listOf(
            NjTemplate("friday", R.string.nj_tpl_friday, 3, 0),
            NjTemplate("ramadan", R.string.nj_tpl_ramadan, 7, 1),
            NjTemplate("fitr", R.string.nj_tpl_fitr, 6, 0),
            NjTemplate("adha", R.string.nj_tpl_adha, 4, 0),
            NjTemplate("hijri", R.string.nj_tpl_hijri, 5, 1),
            NjTemplate("morning", R.string.nj_tpl_morning, 2, 0),
            NjTemplate("evening", R.string.nj_tpl_evening, 6, 0),
            NjTemplate("night", R.string.nj_tpl_night, 7, 1),
            NjTemplate("thanks", R.string.nj_tpl_thanks, 1, 0),
        )

    /** IDs der heute passenden Vorlagen (wichtigste zuerst). */
    fun suggested(now: java.util.Calendar = java.util.Calendar.getInstance()): List<String> {
        val out = mutableListOf<String>()
        runCatching {
            val ic = android.icu.util.IslamicCalendar()
            runCatching { ic.calculationType = android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA }
            ic.timeInMillis = now.timeInMillis
            val m = ic.get(android.icu.util.Calendar.MONTH) // 0 = Muharram … 8 = Ramadan, 9 = Schawwal, 11 = Dhu l-Hiddscha
            val d = ic.get(android.icu.util.Calendar.DAY_OF_MONTH)
            if ((m == 8 && d >= 27) || (m == 9 && d <= 4)) out += "fitr"
            if (m == 8) out += "ramadan"
            if (m == 7 && d >= 25) out += "ramadan"
            if (m == 11 && d in 7..14) out += "adha"
            if ((m == 0 && d <= 5) || (m == 11 && d >= 27)) out += "hijri"
        }
        val dow = now.get(java.util.Calendar.DAY_OF_WEEK)
        val hour = now.get(java.util.Calendar.HOUR_OF_DAY)
        if (dow == java.util.Calendar.FRIDAY || (dow == java.util.Calendar.THURSDAY && hour >= 18)) out += "friday"
        out += when (hour) {
            in 4..11 -> "morning"
            in 12..20 -> "evening"
            else -> "night"
        }
        return out.distinct()
    }
}

private val videoExt = setOf("mp4", "mkv", "webm", "mov", "3gp", "m4v", "avi")

private fun isVideoPath(path: String) = File(path).extension.lowercase() in videoExt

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

/** Kopiert eine Galerie-Datei in den Cache (FFmpeg braucht einen Pfad). */
private fun copyToCache(context: Context, uri: Uri): String? =
    runCatching {
            val mime = context.contentResolver.getType(uri).orEmpty()
            val ext = when {
                mime.startsWith("video") -> "mp4"
                mime.contains("png") -> "png"
                else -> "jpg"
            }
            val dir = File(context.cacheDir, "nj_studio").apply { mkdirs() }
            dir.listFiles()?.forEach { if (System.currentTimeMillis() - it.lastModified() > 86_400_000L) it.delete() }
            val f = File(dir, "in_${System.currentTimeMillis()}.$ext")
            context.contentResolver.openInputStream(uri)?.use { i -> f.outputStream().use { i.copyTo(it) } }
            f.takeIf { it.length() > 0 }?.absolutePath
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

@Composable
private fun ColorDots(colors: List<Int>, selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        colors.forEachIndexed { i, col ->
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(Color(col))
                    .border(if (i == selected) 3.dp else 1.dp, if (i == selected) GlassPalette.Gold else Color.Gray.copy(alpha = .5f), CircleShape)
                    .clickable { onSelect(i) }
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 1 · Für den Status teilen (30 / 60 / 90 s)
// ---------------------------------------------------------------------------------------------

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
            val base = safeName(info.videoTitle)
            var dir = File(toolsDir("Status"), base)
            var n = 2
            while (dir.exists()) dir = File(toolsDir("Status"), "$base ($n)").also { n++ }
            dir.mkdirs()
            // etwas kürzer als die Grenze, damit WhatsApp nicht nachschneidet
            val cut = String.format(Locale.US, "%.1f", secs - 0.2)
            val ok = NjFfmpeg.run(
                context,
                listOf("-i", info.videoPath, "-map", "0:v:0", "-map", "0:a:0?", "-c:v", "libx264", "-preset", "veryfast", "-crf", "23",
                    "-pix_fmt", "yuv420p", "-force_key_frames", "expr:gte(t,n_forced*$cut)", "-c:a", "aac", "-b:a", "128k",
                    "-f", "segment", "-segment_time", cut, "-segment_time_delta", "0.05", "-reset_timestamps", "1", "-segment_start_number", "1",
                    "-segment_format_options", "movflags=+faststart", File(dir, "$base %02d.mp4").absolutePath),
                total,
            ) { state = JobState.Running(it) }
            val files = dir.listFiles { f -> f.extension == "mp4" && f.length() > 0 }.orEmpty().sortedBy { it.name }
            if (ok && files.isNotEmpty()) {
                // sehr kurzen Rest (< 1,5 s) entfernen
                val list = files.filterIndexed { i, f -> i == 0 || NjFfmpeg.durationMs(f.absolutePath) >= 1500 || run { f.delete(); false } }
                list.forEach { scan(context, it) }
                parts = list
                state = JobState.Done(dir)
            } else {
                dir.deleteRecursively()
                state = JobState.Failed(context.getString(R.string.nj_tool_failed))
            }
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
// 6 + 15 · Status-Studio mit Vorlagen für Anlässe
// ---------------------------------------------------------------------------------------------

@Composable
fun NjStatusMakerSheet(initialPath: String? = null, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val scope = rememberCoroutineScope()
    val suggested = remember { NjOccasions.suggested() }
    val templates = remember { NjOccasions.all.sortedBy { t -> suggested.indexOf(t.id).let { if (it < 0) 99 else it } } }
    val first = templates.first()
    var text by remember { mutableStateOf(if (initialPath == null) context.getString(first.text) else "") }
    var grad by remember { mutableIntStateOf(first.gradient) }
    var ink by remember { mutableIntStateOf(first.ink) }
    var box by remember { mutableStateOf(initialPath != null) }
    var pos by remember { mutableIntStateOf(if (initialPath != null) 2 else 1) }
    var scale by remember { mutableFloatStateOf(1f) }
    var media by remember { mutableStateOf(initialPath) }
    val isVideo = media?.let(::isVideoPath) == true
    var bg by remember { mutableStateOf<Bitmap?>(null) }
    val total = remember(media) { media?.takeIf(::isVideoPath)?.let { NjFfmpeg.durationMs(it) } ?: 0L }
    var startMs by remember(media) { mutableLongStateOf(0L) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var state by remember { mutableStateOf<JobState>(JobState.Idle) }
    var job by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(Unit) { onDispose { job?.cancel() } }

    LaunchedEffect(media) { bg = withContext(Dispatchers.IO) { media?.let { loadBitmap(it) } } }
    LaunchedEffect(text, grad, ink, box, pos, scale, bg) {
        delay(100)
        preview = withContext(Dispatchers.Default) { NjArt.compose(context, 360, 640, bg, NjArt.gradients[grad], text, NjArt.inks[ink], box, pos, scale) }
        if (state is JobState.Done || state is JobState.Failed) state = JobState.Idle
    }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) scope.launch { withContext(Dispatchers.IO) { copyToCache(context, uri) }?.let { media = it; box = true; pos = 2 } }
        }

    fun save() {
        job = scope.launch {
            state = JobState.Running(0f)
            val base = "NJ Status " + java.text.SimpleDateFormat("yyyy-MM-dd HH.mm.ss", Locale.US).format(java.util.Date())
            val dir = toolsDir("Status")
            val src = media
            if (src != null && isVideoPath(src)) {
                val overlay = File(context.cacheDir, "nj_overlay.png")
                withContext(Dispatchers.Default) {
                    val o = NjArt.compose(context, 1080, 1920, null, NjArt.gradients[grad], text, NjArt.inks[ink], box, pos, scale, transparent = true)
                    overlay.outputStream().use { o.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }
                val dur = minOf(60_000L, (total - startMs).coerceAtLeast(1000L))
                val f = uniqueFile(dir, base, "mp4")
                val ok = NjFfmpeg.run(
                    context,
                    listOf("-ss", NjFfmpeg.seconds(startMs), "-t", NjFfmpeg.seconds(dur), "-i", src, "-i", overlay.absolutePath,
                        "-filter_complex",
                        "[0:v]split[a][b];[a]scale=270:480:force_original_aspect_ratio=increase,crop=270:480,gblur=sigma=10," +
                            "colorchannelmixer=rr=0.6:gg=0.6:bb=0.6,scale=1080:1920[bg];" +
                            "[b]scale=1080:1920:force_original_aspect_ratio=decrease[fg];[bg][fg]overlay=(W-w)/2:(H-h)/2[v0];" +
                            "[v0][1:v]overlay=0:0,format=yuv420p[v]",
                        "-map", "[v]", "-map", "0:a:0?", "-c:v", "libx264", "-preset", "veryfast", "-crf", "23", "-c:a", "aac", "-b:a", "128k",
                        "-movflags", "+faststart", f.absolutePath),
                    dur,
                ) { state = JobState.Running(it) }
                overlay.delete()
                state = if (ok && f.length() > 0) { scan(context, f); JobState.Done(f) } else { f.delete(); JobState.Failed(context.getString(R.string.nj_tool_failed)) }
            } else {
                val f = uniqueFile(dir, base, "jpg")
                val ok = withContext(Dispatchers.Default) {
                    runCatching {
                            val full = src?.let { loadBitmap(it, 2160) } ?: bg
                            val b = NjArt.compose(context, 1080, 1920, full, NjArt.gradients[grad], text, NjArt.inks[ink], box, pos, scale)
                            f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 93, it) }
                        }
                        .isSuccess
                }
                state = if (ok && f.length() > 0) { scan(context, f); JobState.Done(f) } else { f.delete(); JobState.Failed(context.getString(R.string.nj_tool_failed)) }
            }
        }
    }

    val running = state is JobState.Running
    ToolSheet(stringResource(R.string.nj_tool_studio), Icons.Outlined.AutoAwesome, GlassTint.Rose, state, onDismiss) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(
                Modifier.width(190.dp).aspectRatio(9f / 16f).clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(NjArt.gradients[grad].map { Color(it) }))
                    .border(2.dp, c.stroke, RoundedCornerShape(20.dp)),
            ) {
                preview?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                if (isVideo)
                    Text("🎬", fontSize = 18.sp, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp))
            }
        }
        // Vorlagen (heute passende zuerst)
        Text(stringResource(R.string.nj_studio_templates), color = c.inkSoft, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(templates, key = { it.id }) { t ->
                val today = t.id in suggested
                val full = stringResource(t.text)
                Column(
                    Modifier.clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(NjArt.gradients[t.gradient].map { Color(it) }))
                        .border(if (today) 2.dp else 0.dp, if (today) GlassPalette.Gold else Color.Transparent, RoundedCornerShape(16.dp))
                        .clickable(enabled = !running) {
                            text = full
                            ink = t.ink
                            if (media == null) grad = t.gradient
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (today) Text("✨ " + stringResource(R.string.nj_studio_today), color = GlassPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                    Text(full.lineSequence().first(), color = Color(NjArt.inks[t.ink]), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                }
            }
        }
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.take(160) },
            label = { Text(stringResource(R.string.nj_studio_text)) },
            minLines = 2,
            maxLines = 4,
            enabled = !running,
            modifier = Modifier.fillMaxWidth(),
        )
        // Hintergrund: Foto/Video oder Verlauf
        Text(stringResource(R.string.nj_studio_bg), color = c.inkSoft, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            item {
                Text(
                    "📷 " + stringResource(R.string.nj_studio_pick),
                    fontWeight = FontWeight.ExtraBold, fontSize = 13.sp,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(c.chip)
                        .border(if (media != null) 2.dp else 0.dp, if (media != null) GlassPalette.Gold else Color.Transparent, RoundedCornerShape(14.dp))
                        .clickable(enabled = !running) { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            if (media != null && media != initialPath || (media != null && initialPath != null))
                item {
                    Text(
                        "✕ " + stringResource(R.string.nj_studio_remove),
                        fontWeight = FontWeight.Bold, fontSize = 13.sp,
                        modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(c.chip)
                            .clickable(enabled = !running) { media = null; bg = null }.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            items(NjArt.gradients.size) { i ->
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(Brush.linearGradient(NjArt.gradients[i].map { Color(it) }))
                        .border(if (media == null && grad == i) 3.dp else 0.dp, GlassPalette.Gold, CircleShape)
                        .clickable(enabled = !running) { grad = i; media = null; bg = null }
                )
            }
        }
        Text(stringResource(R.string.nj_studio_color), color = c.inkSoft, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) { ColorDots(NjArt.inks, ink) { ink = it } }
            Text(
                "▭ " + stringResource(R.string.nj_studio_box),
                color = if (box) Color.White else c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (box) GlassPalette.Teal else c.chip)
                    .clickable { box = !box }.padding(horizontal = 10.dp, vertical = 7.dp),
            )
        }
        ChoiceRow(
            listOf(stringResource(R.string.nj_studio_top), stringResource(R.string.nj_studio_center), stringResource(R.string.nj_studio_bottom)),
            pos, !running,
        ) { pos = it }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.nj_studio_size), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Slider(
                value = scale, onValueChange = { scale = it }, valueRange = 0.6f..1.6f, enabled = !running,
                modifier = Modifier.weight(1f).padding(start = 10.dp),
                colors = SliderDefaults.colors(thumbColor = GlassTint.Rose.c2, activeTrackColor = GlassTint.Rose.c2),
            )
        }
        if (isVideo && total > 60_000L) {
            Text(stringResource(R.string.nj_studio_from, fmtTime(startMs)), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Slider(
                value = startMs.toFloat(), onValueChange = { startMs = it.toLong() }, valueRange = 0f..(total - 1000L).coerceAtLeast(1L).toFloat(),
                enabled = !running,
                colors = SliderDefaults.colors(thumbColor = GlassPalette.Teal, activeTrackColor = GlassPalette.Teal),
            )
        }
        when (val s = state) {
            JobState.Idle -> GlassPrimaryButton(stringResource(R.string.nj_studio_save), Modifier.fillMaxWidth(), tint = GlassTint.Rose, icon = Icons.Outlined.AutoAwesome) { save() }
            is JobState.Running -> ProgressBlock(s)
            is JobState.Failed -> {
                ResultBanner(false, s.message)
                GlassPrimaryButton(stringResource(R.string.nj_retry), Modifier.fillMaxWidth()) { save() }
            }
            is JobState.Done -> {
                ResultBanner(true, stringResource(R.string.nj_studio_saved, s.file.name))
                DoneActions(context, listOf(s.file.absolutePath), onDismiss)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 19 · Text-Sticker (arabischer Text als animierter WhatsApp-Sticker)
// ---------------------------------------------------------------------------------------------

@Composable
fun NjTextStickerSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var ink by remember { mutableIntStateOf(1) }
    var bubble by remember { mutableIntStateOf(0) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var state by remember { mutableStateOf<JobState>(JobState.Idle) }
    val shown = text.ifBlank { stringResource(R.string.nj_ts_placeholder) }
    LaunchedEffect(shown, ink, bubble) {
        delay(100)
        preview = withContext(Dispatchers.Default) { NjArt.stickerBase(context, shown, NjArt.inks[ink], bubble == 1) }
    }

    fun make() {
        if (text.isBlank()) return
        scope.launch {
            state = JobState.Running(0f)
            val frames = withContext(Dispatchers.Default) { NjArt.pulse(NjArt.stickerBase(context, text.trim(), NjArt.inks[ink], bubble == 1)) }
            val f = NjStickerMaker.fromFrames(context, frames)
            state = if (f != null) JobState.Done(f) else JobState.Failed(context.getString(R.string.nj_tool_failed))
        }
    }

    ToolSheet(stringResource(R.string.nj_text_sticker), Icons.Outlined.EmojiEmotions, GlassTint.Green, state, onDismiss) {
        val s = state
        if (s is JobState.Done) {
            StickerDone(s.file) {
                text = ""
                state = JobState.Idle
            }
            return@ToolSheet
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(170.dp).clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFFE9EEF6), Color(0xFFCFD8E6))))
                    .border(1.dp, c.stroke, RoundedCornerShape(24.dp)),
            ) {
                preview?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize().padding(6.dp), contentScale = ContentScale.Fit) }
            }
        }
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.take(40) },
            label = { Text(stringResource(R.string.nj_studio_text)) },
            placeholder = { Text(stringResource(R.string.nj_ts_placeholder)) },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )
        ColorDots(NjArt.inks, ink) { ink = it }
        ChoiceRow(listOf(stringResource(R.string.nj_ts_outline), stringResource(R.string.nj_ts_bubble)), bubble) { bubble = it }
        Text(stringResource(R.string.nj_text_sticker_hint), color = c.inkSoft, fontSize = 12.sp)
        when (s) {
            is JobState.Running -> ProgressBlock(s)
            is JobState.Failed -> {
                ResultBanner(false, s.message)
                GlassPrimaryButton(stringResource(R.string.nj_retry), Modifier.fillMaxWidth()) { make() }
            }
            else -> GlassPrimaryButton(stringResource(R.string.nj_save_sticker), Modifier.fillMaxWidth(), tint = GlassTint.Green, icon = Icons.Outlined.EmojiEmotions) { make() }
        }
    }
}
