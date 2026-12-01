package com.junkfood.seal.ui.page.nj

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Gif
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.KeyboardVoice
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.ViewTimeline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/** Werkzeuge für eine heruntergeladene Datei. */
enum class NjTool { Vault, Ringtone, Trim, Sticker, Gif, Enhance, Voice, Cover, Compress, Split }

private enum class NjOut(val ext: String) { Video("mp4"), Sticker("webp"), Gif("gif"), Audio("mp3") }

private fun toolsDir(sub: String) = File(App.videoDownloadDir, "NJ Tools/$sub").apply { mkdirs() }

private fun uniqueFile(dir: File, base: String, ext: String): File {
    val clean = base.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(80)
    var f = File(dir, "$clean.$ext")
    var i = 2
    while (f.exists()) f = File(dir, "$clean ($i).$ext").also { i++ }
    return f
}

private fun scan(context: Context, f: File) = MediaScannerConnection.scanFile(context, arrayOf(f.absolutePath), null, null)

fun fmtTime(ms: Long): String {
    val s = (ms / 1000).toInt()
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

fun njShare(context: Context, path: String, whatsapp: Boolean = false) {
    val intent = FileUtil.createIntentForSharingFile(path) ?: return
    if (whatsapp) {
        val pkg = NjStickers.whatsappPackages(context).firstOrNull()
        if (pkg != null) {
            intent.setPackage(pkg)
            if (runCatching { context.startActivity(intent) }.isSuccess) return
            intent.setPackage(null)
        }
    }
    context.startActivity(Intent.createChooser(intent, context.getString(R.string.share)))
}

// ---------------------------------------------------------------------------------------------
// Werkzeug-Auswahl (Bottom Sheet)
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NjToolsSheet(info: DownloadedVideoInfo, onDismiss: () -> Unit, onPlay: () -> Unit) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val audio = info.isAudio()
    var tool by remember { mutableStateOf<NjTool?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    if (tool == null)
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            containerColor = c.glassStrong,
            contentColor = c.ink,
        ) {
            Column(
                Modifier.padding(horizontal = 18.dp).padding(bottom = 18.dp).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    NjThumb(info, Modifier.size(width = 92.dp, height = 58.dp))
                    Column(Modifier.weight(1f)) {
                        Text(info.videoTitle, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(stringResource(R.string.nj_tools_pick), color = c.inkSoft, fontSize = 12.sp)
                    }
                }
                val items = buildList {
                    add(Triple(NjTool.Vault, Icons.Outlined.Lock, GlassTint.Navy))
                    add(Triple(NjTool.Ringtone, Icons.Outlined.NotificationsActive, GlassTint.Gold))
                    add(Triple(NjTool.Trim, Icons.Outlined.ContentCut, GlassTint.Gold))
                    if (!audio) {
                        add(Triple(NjTool.Sticker, Icons.Outlined.EmojiEmotions, GlassTint.Green))
                        add(Triple(NjTool.Gif, Icons.Outlined.Gif, GlassTint.Violet))
                    }
                    add(Triple(NjTool.Enhance, Icons.Outlined.AutoFixHigh, GlassTint.Teal))
                    add(Triple(NjTool.Voice, Icons.Outlined.KeyboardVoice, GlassTint.Rose))
                    if (!audio) {
                        add(Triple(NjTool.Cover, Icons.Outlined.Image, GlassTint.Blue))
                        add(Triple(NjTool.Compress, Icons.Outlined.Compress, GlassTint.Slate))
                        add(Triple(NjTool.Split, Icons.Outlined.ViewTimeline, GlassTint.Green))
                    }
                }
                items.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { (t, icon, tint) ->
                            ToolTile(icon, tint, stringResource(t.title()), stringResource(t.hint()), Modifier.weight(1f)) { tool = t }
                        }
                        repeat(3 - row.size) { Box(Modifier.weight(1f)) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToolTile(Icons.Outlined.PlayArrow, GlassTint.Navy, stringResource(R.string.nj_play), null, Modifier.weight(1f)) {
                        onDismiss()
                        onPlay()
                    }
                    ToolTile(Icons.Outlined.Share, GlassTint.Slate, stringResource(R.string.share), null, Modifier.weight(1f)) {
                        njShare(context, info.videoPath)
                    }
                    Box(Modifier.weight(1f))
                }
            }
        }

    when (val t = tool) {
        null -> {}
        NjTool.Compress -> NjCompressDialog(info = info, onDismiss = onDismiss)
        NjTool.Enhance -> NjEnhanceSheet(info, onDismiss)
        NjTool.Voice -> NjVoiceSheet(info, onDismiss)
        NjTool.Cover -> NjCoverSheet(info, onDismiss)
        NjTool.Ringtone -> NjRingtoneSheet(info, onDismiss)
        NjTool.Vault -> NjMoveToVaultDialog(info, onDismiss)
        NjTool.Split -> NjSplitSheet(info, onDismiss)

        else -> NjTrimSheet(info, t, onDismiss)
    }
}

private fun NjTool.title() =
    when (this) {
        NjTool.Trim -> R.string.nj_tool_trim
        NjTool.Sticker -> R.string.nj_tool_sticker
        NjTool.Gif -> R.string.nj_tool_gif
        NjTool.Enhance -> R.string.nj_tool_enhance
        NjTool.Voice -> R.string.nj_tool_voice
        NjTool.Cover -> R.string.nj_tool_cover
        NjTool.Compress -> R.string.nj_compress
        NjTool.Ringtone -> R.string.nj_tool_ringtone
        NjTool.Vault -> R.string.nj_tool_vault
        NjTool.Split -> R.string.nj_tool_split
    }

private fun NjTool.hint() =
    when (this) {
        NjTool.Trim -> R.string.nj_tool_trim_hint
        NjTool.Sticker -> R.string.nj_tool_sticker_hint
        NjTool.Gif -> R.string.nj_tool_gif_hint
        NjTool.Enhance -> R.string.nj_tool_enhance_hint
        NjTool.Voice -> R.string.nj_tool_voice_hint
        NjTool.Cover -> R.string.nj_tool_cover_hint
        NjTool.Compress -> R.string.nj_tool_compress_hint
        NjTool.Ringtone -> R.string.nj_tool_ringtone_hint
        NjTool.Vault -> R.string.nj_tool_vault_hint
        NjTool.Split -> R.string.nj_tool_split_hint
    }

@Composable
private fun ToolTile(icon: ImageVector, tint: GlassTint, title: String, hint: String?, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalGlassColors.current
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(c.chip).clickable(onClick = onClick).padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        GlassIcon(icon, tint, size = 40.dp)
        Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp, textAlign = TextAlign.Center, maxLines = 2, lineHeight = 15.sp)
        if (hint != null) Text(hint, color = c.inkSoft, fontSize = 10.sp, textAlign = TextAlign.Center, maxLines = 1)
    }
}

@Composable
fun NjThumb(info: DownloadedVideoInfo, modifier: Modifier) {
    val c = LocalGlassColors.current
    val audio = info.isAudio()
    Box(
        modifier.clip(RoundedCornerShape(12.dp))
            .background(
                Brush.linearGradient(
                    if (audio) listOf(GlassTint.Gold.c1, GlassTint.Gold.c2) else listOf(Color(0xFF355C9A), GlassPalette.Navy)
                )
            )
            .border(1.dp, c.stroke, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(if (audio) Icons.Outlined.MusicNote else Icons.Outlined.Videocam, null, tint = Color.White)
        if (info.thumbnailUrl.startsWith("http"))
            AsyncImageImpl(model = info.thumbnailUrl, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

// ---------------------------------------------------------------------------------------------
// Gemeinsamer Rahmen: Glas-Sheet mit Titel, Inhalt, Fortschritt und Ergebnis
// ---------------------------------------------------------------------------------------------

private sealed interface JobState {
    data object Idle : JobState

    data class Running(val progress: Float) : JobState

    data class Done(val file: File, val note: String? = null) : JobState

    data class Failed(val message: String) : JobState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToolSheet(
    title: String,
    icon: ImageVector,
    tint: GlassTint,
    state: JobState,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val c = LocalGlassColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = { state !is JobState.Running })
    ModalBottomSheet(
        onDismissRequest = { if (state !is JobState.Running) onDismiss() },
        sheetState = sheetState,
        containerColor = c.glassStrong,
        contentColor = c.ink,
    ) {
        Column(
            Modifier.padding(horizontal = 18.dp).padding(bottom = 18.dp).navigationBarsPadding().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassIcon(icon, tint, size = 42.dp)
                Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 21.sp)
            }
            content()
        }
    }
}

@Composable
private fun ProgressBlock(state: JobState.Running) {
    val c = LocalGlassColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.nj_tool_working), fontWeight = FontWeight.Bold, fontSize = 14.sp)
        GlassProgressBar(progress = if (state.progress > 0f) state.progress else -1f)
        Text("${(state.progress * 100).toInt()} %", color = c.inkSoft, fontSize = 13.sp)
    }
}

@Composable
private fun ResultBanner(ok: Boolean, text: String) {
    val c = LocalGlassColors.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.chip).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
            null,
            tint = if (ok) GlassTint.Green.c2 else GlassTint.Rose.c2,
        )
        Text(text, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SwitchRow(icon: ImageVector, tint: GlassTint, title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalGlassColors.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.chip).clickable { onChange(!checked) }.padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlassIcon(icon, tint, size = 36.dp)
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(sub, color = c.inkSoft, fontSize = 11.5.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = GlassPalette.Teal, checkedThumbColor = Color.White),
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Schneiden · Sticker · GIF · Audio-Ausschnitt
// ---------------------------------------------------------------------------------------------

private fun frameAt(path: String, ms: Long, width: Int): Bitmap? =
    runCatching {
            MediaMetadataRetriever().run {
                setDataSource(path)
                val b =
                    if (Build.VERSION.SDK_INT >= 27)
                        getScaledFrameAtTime(ms * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, width, width * 9 / 16)
                    else getFrameAtTime(ms * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                release()
                b
            }
        }
        .getOrNull()

@Composable
private fun NjTrimSheet(info: DownloadedVideoInfo, tool: NjTool, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val scope = rememberCoroutineScope()
    val audio = info.isAudio()
    val total = remember { NjFfmpeg.durationMs(info.videoPath).coerceAtLeast(1000L) }
    var out by remember {
        mutableStateOf(
            when (tool) {
                NjTool.Sticker -> NjOut.Sticker
                NjTool.Gif -> NjOut.Gif
                else -> if (audio) NjOut.Audio else NjOut.Video
            }
        )
    }
    val maxLen = when (out) { NjOut.Sticker -> 6_000L; NjOut.Gif -> 10_000L; else -> total }
    var range by remember { mutableStateOf(0f..(minOf(total, maxLen).toFloat())) }
    var state by remember { mutableStateOf<JobState>(JobState.Idle) }
    var job by remember { mutableStateOf<Job?>(null) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var strip by remember { mutableStateOf<List<Bitmap>>(emptyList()) }

    // Länge begrenzen, wenn das Ziel gewechselt wird
    LaunchedEffect(out) {
        if (range.endInclusive - range.start > maxLen) range = range.start..(range.start + maxLen)
    }
    if (!audio) {
        LaunchedEffect(Unit) {
            strip = withContext(Dispatchers.IO) { (0 until 8).mapNotNull { frameAt(info.videoPath, total * it / 8 + 200, 160) } }
        }
        LaunchedEffect(range.start) {
            delay(250)
            preview = withContext(Dispatchers.IO) { frameAt(info.videoPath, range.start.toLong(), 480) }
        }
    }
    DisposableEffect(Unit) { onDispose { job?.cancel() } }

    fun start() {
        val s = range.start.toLong()
        val d = (range.endInclusive - range.start).toLong().coerceAtLeast(300)
        val base = info.videoTitle
        job = scope.launch {
            state = JobState.Running(0f)
            val ss = listOf("-ss", NjFfmpeg.seconds(s), "-t", NjFfmpeg.seconds(d), "-i", info.videoPath)
            val progress: (Float) -> Unit = { state = JobState.Running(it) }
            val result: Pair<Boolean, File> =
                when (out) {
                    NjOut.Video -> {
                        val f = uniqueFile(toolsDir("Clips"), "$base – ${fmtTime(s)}", "mp4")
                        NjFfmpeg.run(
                            context,
                            ss + listOf("-map", "0:v:0", "-map", "0:a:0?", "-c:v", "libx264", "-preset", "veryfast", "-crf", "22",
                                "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "160k", "-movflags", "+faststart", f.absolutePath),
                            d, progress,
                        ) to f
                    }
                    NjOut.Audio -> {
                        val f = uniqueFile(File(App.audioDownloadDir, "NJ Tools").apply { mkdirs() }, "$base – ${fmtTime(s)}", "mp3")
                        NjFfmpeg.run(context, ss + listOf("-vn", "-c:a", "libmp3lame", "-q:a", "2", f.absolutePath), d, progress) to f
                    }
                    NjOut.Gif -> {
                        val f = uniqueFile(toolsDir("GIF"), base, "gif")
                        NjFfmpeg.run(
                            context,
                            ss + listOf("-filter_complex",
                                "[0:v]fps=12,scale=480:-2:flags=lanczos,split[a][b];[a]palettegen=max_colors=160[p];[b][p]paletteuse=dither=bayer:bayer_scale=4",
                                "-loop", "0", f.absolutePath),
                            d, progress,
                        ) to f
                    }
                    NjOut.Sticker -> {
                        val pack = NjStickers.currentPack(context)
                        val f = NjStickers.newStickerFile(context)
                        var ok = false
                        // WhatsApp: höchstens 500 KB – bei Bedarf mit weniger Bildern/Qualität wiederholen
                        for ((fps, q) in listOf(15 to 60, 12 to 45, 10 to 32, 8 to 22)) {
                            ok = NjFfmpeg.run(
                                context,
                                ss + listOf("-vf",
                                    "fps=$fps,scale=512:512:force_original_aspect_ratio=decrease,format=rgba,pad=512:512:(ow-iw)/2:(oh-ih)/2:color=black@0",
                                    "-an", "-c:v", "libwebp", "-lossless", "0", "-q:v", "$q", "-compression_level", "4",
                                    "-loop", "0", "-preset", "picture", f.absolutePath),
                                d, progress,
                            )
                            if (!ok || f.length() <= 490_000) break
                        }
                        if (ok && f.length() > 490_000) ok = false
                        if (ok) NjStickers.onStickerAdded(context, pack) else f.delete()
                        ok to f
                    }
                }
            val (ok, f) = result
            state =
                if (ok && f.length() > 0) {
                    scan(context, f)
                    if (out == NjOut.Video || out == NjOut.Audio)
                        DatabaseUtil.insertInfo(info.copy(id = 0, videoTitle = f.nameWithoutExtension, videoPath = f.absolutePath))
                    JobState.Done(f)
                } else {
                    f.delete()
                    JobState.Failed(context.getString(R.string.nj_tool_failed))
                }
        }
    }

    ToolSheet(
        title = stringResource(if (tool == NjTool.Trim) R.string.nj_tool_trim else tool.title()),
        icon = when (out) { NjOut.Sticker -> Icons.Outlined.EmojiEmotions; NjOut.Gif -> Icons.Outlined.Gif; else -> Icons.Outlined.ContentCut },
        tint = when (out) { NjOut.Sticker -> GlassTint.Green; NjOut.Gif -> GlassTint.Violet; else -> GlassTint.Gold },
        state = state,
        onDismiss = onDismiss,
    ) {
        if (!audio)
            Box(
                Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF355C9A), GlassPalette.Navy))),
                contentAlignment = Alignment.Center,
            ) {
                preview?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                Text(
                    "${fmtTime(range.start.toLong())} / ${fmtTime(total)}",
                    color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = .4f)).padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        // Filmstreifen mit Bereichsauswahl
        Box(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF2A4C7C))) {
            Row(Modifier.fillMaxSize()) {
                strip.forEach { Image(it.asImageBitmap(), null, Modifier.weight(1f).fillMaxSize(), contentScale = ContentScale.Crop) }
            }
            RangeSlider(
                value = range,
                onValueChange = { r ->
                    var a = r.start
                    var b = r.endInclusive
                    if (b - a > maxLen) { if (a != range.start) b = a + maxLen else a = b - maxLen }
                    range = a.coerceAtLeast(0f)..b.coerceAtMost(total.toFloat())
                },
                valueRange = 0f..total.toFloat(),
                enabled = state !is JobState.Running,
                modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                colors = SliderDefaults.colors(
                    thumbColor = GlassPalette.Gold,
                    activeTrackColor = GlassPalette.Gold.copy(alpha = .55f),
                    inactiveTrackColor = Color.Black.copy(alpha = .35f),
                ),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                stringResource(R.string.nj_trim_from, fmtTime(range.start.toLong())),
                stringResource(R.string.nj_trim_length, fmtTime((range.endInclusive - range.start).toLong())),
                stringResource(R.string.nj_trim_to, fmtTime(range.endInclusive.toLong())),
            ).forEach {
                Text(it, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(c.chip).padding(vertical = 5.dp))
            }
        }
        if (tool == NjTool.Trim) {
            Text(stringResource(R.string.nj_trim_save_as), color = c.inkSoft, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val outs = if (audio) listOf(NjOut.Audio) else NjOut.entries
                outs.forEach { o ->
                    GlassChoice(
                        title = stringResource(when (o) { NjOut.Video -> R.string.nj_video; NjOut.Sticker -> R.string.nj_out_sticker; NjOut.Gif -> R.string.nj_out_gif; NjOut.Audio -> R.string.nj_audio }),
                        subtitle = o.ext.uppercase(),
                        selected = out == o,
                        modifier = Modifier.weight(1f),
                    ) { if (state !is JobState.Running) out = o }
                }
            }
        }
        if (out == NjOut.Sticker)
            Text(stringResource(R.string.nj_sticker_info), color = c.inkSoft, fontSize = 12.sp)

        when (val s = state) {
            JobState.Idle ->
                GlassPrimaryButton(
                    stringResource(if (out == NjOut.Sticker) R.string.nj_save_sticker else R.string.nj_save),
                    Modifier.fillMaxWidth(),
                    tint = if (out == NjOut.Sticker) GlassTint.Green else GlassTint.Navy,
                ) { start() }
            is JobState.Running -> ProgressBlock(s)
            is JobState.Failed -> {
                ResultBanner(false, s.message)
                GlassPrimaryButton(stringResource(R.string.nj_retry), Modifier.fillMaxWidth()) { start() }
            }
            is JobState.Done ->
                if (out == NjOut.Sticker) StickerDone(s.file) { state = JobState.Idle }
                else {
                    ResultBanner(true, stringResource(R.string.nj_tool_saved, s.file.name))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassPrimaryButton(stringResource(R.string.share), Modifier.weight(1f), tint = GlassTint.Violet, icon = Icons.Outlined.Share) {
                            njShare(context, s.file.absolutePath)
                        }
                        GlassPrimaryButton(stringResource(R.string.nj_done), Modifier.weight(1f)) { onDismiss() }
                    }
                }
        }
    }
}

@Composable
private fun StickerDone(file: File, onAnother: () -> Unit) {
    val context = LocalContext.current
    val pack = file.parentFile ?: return
    val count = remember(file) { NjStickers.stickers(pack).size }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        AsyncImageImpl(
            model = file,
            contentDescription = null,
            modifier = Modifier.size(96.dp).clip(RoundedCornerShape(16.dp)).background(LocalGlassColors.current.chip),
            contentScale = ContentScale.Fit,
        )
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.nj_sticker_saved, NjStickers.packName(pack), count), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            if (count < NjStickers.MIN)
                Text(stringResource(R.string.nj_sticker_need_more, NjStickers.MIN - count), color = LocalGlassColors.current.inkSoft, fontSize = 12.sp)
        }
    }
    if (count >= NjStickers.MIN)
        GlassPrimaryButton(stringResource(R.string.nj_sticker_add_wa), Modifier.fillMaxWidth(), tint = GlassTint.Green, icon = Icons.Outlined.EmojiEmotions) {
            (context as? Activity)?.let { NjStickers.addToWhatsApp(it, pack) }
        }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassPrimaryButton(stringResource(R.string.nj_sticker_another), Modifier.weight(1f), tint = GlassTint.Gold) { onAnother() }
        GlassPrimaryButton(stringResource(R.string.nj_sticker_send), Modifier.weight(1f), tint = GlassTint.Violet) {
            njShare(context, file.absolutePath, whatsapp = true)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Ton verbessern (mit Vorher/Nachher-Vergleich)
// ---------------------------------------------------------------------------------------------

@Composable
private fun NjEnhanceSheet(info: DownloadedVideoInfo, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var noise by remember { mutableStateOf(true) }
    var level by remember { mutableStateOf(true) }
    var speech by remember { mutableStateOf(false) }
    var state by remember { mutableStateOf<JobState>(JobState.Idle) }
    var job by remember { mutableStateOf<Job?>(null) }
    val player = remember { ExoPlayer.Builder(context).build() }
    var playing by remember { mutableStateOf<Int?>(null) } // 0 = vorher, 1 = nachher
    DisposableEffect(Unit) {
        onDispose {
            job?.cancel()
            player.release()
        }
    }

    fun play(which: Int, path: String) {
        val pos = player.currentPosition
        if (playing == which && player.isPlaying) {
            player.pause()
            playing = null
            return
        }
        player.setMediaItem(MediaItem.fromUri(Uri.fromFile(File(path))))
        player.prepare()
        player.seekTo(pos)
        player.play()
        playing = which
    }

    fun start() {
        val filters = buildList {
            if (speech) add("highpass=f=90,lowpass=f=9000,equalizer=f=3000:t=q:w=1.2:g=4")
            if (noise) add("afftdn=nf=-25")
            if (level) add("loudnorm=I=-16:TP=-1.5:LRA=11")
        }
        if (filters.isEmpty()) return
        val audio = info.isAudio()
        val total = NjFfmpeg.durationMs(info.videoPath)
        job = scope.launch {
            state = JobState.Running(0f)
            val src = File(info.videoPath)
            val ext = if (!audio) "mp4" else if (src.extension.equals("mp3", true)) "mp3" else "m4a"
            val dir = if (audio) File(App.audioDownloadDir, "NJ Tools").apply { mkdirs() } else toolsDir("Clips")
            val f = uniqueFile(dir, src.nameWithoutExtension + " (HD-Audio)", ext)
            val codec = if (ext == "mp3") listOf("-c:a", "libmp3lame", "-q:a", "2") else listOf("-c:a", "aac", "-b:a", "192k")
            val args =
                listOf("-i", info.videoPath) +
                    (if (audio) listOf("-vn") else listOf("-map", "0:v:0", "-map", "0:a:0", "-c:v", "copy")) +
                    listOf("-af", filters.joinToString(",")) + codec +
                    (if (ext == "mp4") listOf("-movflags", "+faststart") else emptyList()) + f.absolutePath
            val ok = NjFfmpeg.run(context, args, total) { state = JobState.Running(it) }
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

    ToolSheet(stringResource(R.string.nj_tool_enhance), Icons.Outlined.AutoFixHigh, GlassTint.Teal, state, onDismiss) {
        Text(info.videoTitle, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val enabled = state !is JobState.Running
        SwitchRow(Icons.Outlined.AutoFixHigh, GlassTint.Teal, stringResource(R.string.nj_enh_noise), stringResource(R.string.nj_enh_noise_hint), noise) { if (enabled) noise = it }
        SwitchRow(Icons.Outlined.GraphicEq, GlassTint.Gold, stringResource(R.string.nj_enh_level), stringResource(R.string.nj_enh_level_hint), level) { if (enabled) level = it }
        SwitchRow(Icons.Outlined.RecordVoiceOver, GlassTint.Rose, stringResource(R.string.nj_enh_speech), stringResource(R.string.nj_enh_speech_hint), speech) { if (enabled) speech = it }
        Text(stringResource(R.string.nj_enh_keep), color = LocalGlassColors.current.inkSoft, fontSize = 12.sp)
        when (val s = state) {
            JobState.Idle -> GlassPrimaryButton(stringResource(R.string.nj_enh_save), Modifier.fillMaxWidth()) { start() }
            is JobState.Running -> ProgressBlock(s)
            is JobState.Failed -> {
                ResultBanner(false, s.message)
                GlassPrimaryButton(stringResource(R.string.nj_retry), Modifier.fillMaxWidth()) { start() }
            }
            is JobState.Done -> {
                ResultBanner(true, stringResource(R.string.nj_tool_saved, s.file.name))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to info.videoPath, 1 to s.file.absolutePath).forEach { (i, path) ->
                        val on = playing == i
                        Text(
                            stringResource(if (i == 0) R.string.nj_enh_before else R.string.nj_enh_after),
                            color = if (on) Color.White else LocalGlassColors.current.ink,
                            fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                                .background(if (on) GlassPalette.Teal else LocalGlassColors.current.chip)
                                .clickable { play(i, path) }.padding(vertical = 10.dp),
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassPrimaryButton(stringResource(R.string.share), Modifier.weight(1f), tint = GlassTint.Violet, icon = Icons.Outlined.Share) {
                        njShare(context, s.file.absolutePath)
                    }
                    GlassPrimaryButton(stringResource(R.string.nj_done), Modifier.weight(1f)) { onDismiss() }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Sprachnachricht für WhatsApp (Opus/OGG)
// ---------------------------------------------------------------------------------------------

@Composable
private fun NjVoiceSheet(info: DownloadedVideoInfo, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<JobState>(JobState.Idle) }
    var job by remember { mutableStateOf<Job?>(null) }
    val total = remember { NjFfmpeg.durationMs(info.videoPath) }
    DisposableEffect(Unit) { onDispose { job?.cancel() } }

    fun start() {
        job = scope.launch {
            state = JobState.Running(0f)
            val f = uniqueFile(File(App.audioDownloadDir, "NJ Tools").apply { mkdirs() }, File(info.videoPath).nameWithoutExtension, "ogg")
            val ok = NjFfmpeg.run(
                context,
                listOf("-i", info.videoPath, "-vn", "-map", "0:a:0", "-ac", "1", "-ar", "48000", "-c:a", "libopus", "-b:a", "40k",
                    "-application", "voip", f.absolutePath),
                total,
            ) { state = JobState.Running(it) }
            state = if (ok && f.length() > 0) { scan(context, f); JobState.Done(f) } else { f.delete(); JobState.Failed(context.getString(R.string.nj_tool_failed)) }
        }
    }

    ToolSheet(stringResource(R.string.nj_tool_voice), Icons.Outlined.KeyboardVoice, GlassTint.Rose, state, onDismiss) {
        Text(info.videoTitle, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(stringResource(R.string.nj_voice_desc, fmtTime(total)), color = LocalGlassColors.current.inkSoft, fontSize = 13.sp)
        if (total > 15 * 60_000L) Text(stringResource(R.string.nj_voice_long), color = GlassTint.Rose.c2, fontSize = 12.sp)
        when (val s = state) {
            JobState.Idle -> GlassPrimaryButton(stringResource(R.string.nj_voice_make), Modifier.fillMaxWidth(), tint = GlassTint.Rose) { start() }
            is JobState.Running -> ProgressBlock(s)
            is JobState.Failed -> {
                ResultBanner(false, s.message)
                GlassPrimaryButton(stringResource(R.string.nj_retry), Modifier.fillMaxWidth()) { start() }
            }
            is JobState.Done -> {
                ResultBanner(true, stringResource(R.string.nj_voice_ready, fmtTime(total)))
                GlassPrimaryButton(stringResource(R.string.nj_send_wa), Modifier.fillMaxWidth(), tint = GlassTint.Green) {
                    njShare(context, s.file.absolutePath, whatsapp = true)
                }
                GlassPrimaryButton(stringResource(R.string.share), Modifier.fillMaxWidth(), tint = GlassTint.Violet, icon = Icons.Outlined.Share) {
                    njShare(context, s.file.absolutePath)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Titelbild in hoher Qualität speichern
// ---------------------------------------------------------------------------------------------

private fun youtubeId(url: String): String? =
    Regex("(?:v=|youtu\\.be/|shorts/|/vi(?:_webp)?/)([A-Za-z0-9_-]{11})").find(url)?.groupValues?.get(1)

private suspend fun fetchCover(info: DownloadedVideoInfo): ByteArray? =
    withContext(Dispatchers.IO) {
        val client = OkHttpClient()
        val candidates = buildList {
            (youtubeId(info.videoUrl) ?: youtubeId(info.thumbnailUrl))?.let { id ->
                add("https://i.ytimg.com/vi/$id/maxresdefault.jpg")
                add("https://i.ytimg.com/vi/$id/sddefault.jpg")
                add("https://i.ytimg.com/vi/$id/hqdefault.jpg")
            }
            if (info.thumbnailUrl.startsWith("http")) add(info.thumbnailUrl)
        }
        for (u in candidates) {
            val bytes = runCatching {
                    client.newCall(Request.Builder().url(u).build()).execute().use { r -> if (r.isSuccessful) r.body?.bytes() else null }
                }
                .getOrNull()
            if (bytes != null && bytes.size > 3000) return@withContext bytes
        }
        null
    }

/** Speichert ein Bild unter „Bilder/NJ Video“ und gibt den Pfad (oder die Uri) zurück. */
private fun saveImage(context: Context, bytes: ByteArray, name: String, mime: String = "image/jpeg"): String? {
    val clean = name.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(80)
    val ext = if (mime == "image/png") "png" else "jpg"
    return if (Build.VERSION.SDK_INT >= 29) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$clean.$ext")
            put(MediaStore.Images.Media.MIME_TYPE, mime)
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/NJ Video")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
        uri.toString()
    } else {
        @Suppress("DEPRECATION")
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "NJ Video").apply { mkdirs() }
        val f = uniqueFile(dir, clean, ext)
        f.writeBytes(bytes)
        scan(context, f)
        f.absolutePath
    }
}

@Composable
private fun NjCoverSheet(info: DownloadedVideoInfo, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var state by remember { mutableStateOf<JobState>(JobState.Running(0f)) }
    var image by remember { mutableStateOf<Bitmap?>(null) }
    var saved by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val bytes =
            fetchCover(info)
                ?: withContext(Dispatchers.IO) {
                    val total = NjFfmpeg.durationMs(info.videoPath)
                    runCatching {
                            MediaMetadataRetriever().run {
                                setDataSource(info.videoPath)
                                val b = getFrameAtTime(total * 100L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                                release()
                                b
                            }
                        }
                        .getOrNull()
                        ?.let { bmp -> java.io.ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }.toByteArray() }
                }
        if (bytes == null) {
            state = JobState.Failed(context.getString(R.string.nj_tool_failed))
            return@LaunchedEffect
        }
        image = withContext(Dispatchers.Default) { android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }
        saved = withContext(Dispatchers.IO) { saveImage(context, bytes, info.videoTitle) }
        state = if (saved != null) JobState.Done(File(info.videoTitle)) else JobState.Failed(context.getString(R.string.nj_tool_failed))
    }

    ToolSheet(stringResource(R.string.nj_tool_cover), Icons.Outlined.Image, GlassTint.Blue, state, onDismiss) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF355C9A), GlassPalette.Navy))),
            contentAlignment = Alignment.Center,
        ) {
            image?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
        when (val s = state) {
            is JobState.Running -> ProgressBlock(s)
            is JobState.Failed -> ResultBanner(false, s.message)
            is JobState.Done -> {
                val b = image
                ResultBanner(true, stringResource(R.string.nj_cover_saved, b?.width ?: 0, b?.height ?: 0))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassPrimaryButton(stringResource(R.string.share), Modifier.weight(1f), tint = GlassTint.Violet, icon = Icons.Outlined.Share) {
                        val uri = saved ?: return@GlassPrimaryButton
                        if (uri.startsWith("content://")) {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "image/jpeg"
                                putExtra(Intent.EXTRA_STREAM, Uri.parse(uri))
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(send, context.getString(R.string.share)))
                        } else njShare(context, uri)
                    }
                    GlassPrimaryButton(stringResource(R.string.nj_done), Modifier.weight(1f)) { onDismiss() }
                }
            }
            JobState.Idle -> {}
        }
    }
}

/** Gemeinsamer Glas-Rahmen für weitere Werkzeuge (z. B. Klingelton). */
@Composable
fun NjToolSheetFrame(title: String, icon: ImageVector, tint: GlassTint, running: Boolean, onDismiss: () -> Unit, content: @Composable () -> Unit) =
    ToolSheet(title, icon, tint, if (running) JobState.Running(0f) else JobState.Idle, onDismiss, content)

@Composable
fun NjResult(ok: Boolean, text: String) = ResultBanner(ok, text)

// ---------------------------------------------------------------------------------------------
// Für den WhatsApp-Status aufteilen: gleich lange Teile, nacheinander teilen
// ---------------------------------------------------------------------------------------------

/** Teilt [totalMs] in gleich lange Teile von höchstens [maxPartMs] (keine winzigen Reste am Ende). */
internal fun njSplitPlan(totalMs: Long, maxPartMs: Long): List<Pair<Long, Long>> {
    val count = ((totalMs + maxPartMs - 1) / maxPartMs).coerceAtLeast(1)
    val len = (totalMs + count - 1) / count
    return (0 until count).map { i -> val s = i * len; s to minOf(len, totalMs - s) }.filter { it.second > 0 }
}

/** Teilt mehrere Dateien in der richtigen Reihenfolge – bevorzugt direkt an WhatsApp („Mein Status“). */
fun njShareMany(context: Context, files: List<File>, whatsapp: Boolean) {
    val uris = ArrayList(files.map { FileProvider.getUriForFile(context, "${context.packageName}.provider", it) })
    val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
        type = "video/*"
        putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        clipData = android.content.ClipData.newRawUri(null, uris.first()).also { cd -> uris.drop(1).forEach { cd.addItem(android.content.ClipData.Item(it)) } }
    }
    if (whatsapp) {
        val pkg = NjStickers.whatsappPackages(context).firstOrNull()
        if (pkg != null && runCatching { context.startActivity(Intent(intent).setPackage(pkg)) }.isSuccess) return
    }
    context.startActivity(Intent.createChooser(intent, context.getString(R.string.share)))
}

@Composable
private fun NjSplitSheet(info: DownloadedVideoInfo, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val scope = rememberCoroutineScope()
    val total = remember { NjFfmpeg.durationMs(info.videoPath).coerceAtLeast(1000L) }
    var partSec by remember { mutableIntStateOf(60) }
    var state by remember { mutableStateOf<JobState>(JobState.Idle) }
    var parts by remember { mutableStateOf<List<File>>(emptyList()) }
    var job by remember { mutableStateOf<Job?>(null) }
    val plan = remember(partSec) { njSplitPlan(total, partSec * 1000L) }
    DisposableEffect(Unit) { onDispose { job?.cancel() } }

    fun start() {
        val dir = toolsDir("Status")
        val done = mutableListOf<File>()
        job = scope.launch {
            state = JobState.Running(0f)
            var ok = true
            for ((i, p) in plan.withIndex()) {
                val (s, d) = p
                val f = uniqueFile(dir, "${info.videoTitle} – ${i + 1}-${plan.size}", "mp4")
                ok = NjFfmpeg.run(
                    context,
                    listOf("-ss", NjFfmpeg.seconds(s), "-t", NjFfmpeg.seconds(d), "-i", info.videoPath,
                        "-map", "0:v:0", "-map", "0:a:0?",
                        "-vf", "scale=w='min(1280,iw)':h='min(1280,ih)':force_original_aspect_ratio=decrease:force_divisible_by=2",
                        "-c:v", "libx264", "-preset", "veryfast", "-crf", "23", "-pix_fmt", "yuv420p",
                        "-c:a", "aac", "-b:a", "128k", "-movflags", "+faststart", f.absolutePath),
                    d,
                ) { state = JobState.Running((i + it) / plan.size) }
                if (!ok || f.length() == 0L) { f.delete(); ok = false; break }
                scan(context, f)
                done += f
            }
            if (ok) {
                parts = done.toList()
                state = JobState.Done(done.first())
            } else {
                done.forEach { it.delete() }
                state = JobState.Failed(context.getString(R.string.nj_tool_failed))
            }
        }
    }

    ToolSheet(
        title = stringResource(R.string.nj_tool_split),
        icon = Icons.Outlined.ViewTimeline,
        tint = GlassTint.Green,
        state = state,
        onDismiss = onDismiss,
    ) {
        Text(stringResource(R.string.nj_split_desc), color = c.inkSoft, fontSize = 13.sp)
        Text(stringResource(R.string.nj_split_length), color = c.inkSoft, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15, 30, 60, 90).forEach { sec ->
                GlassChoice(
                    title = stringResource(R.string.nj_split_seconds, sec),
                    subtitle = if (sec == 60) stringResource(R.string.nj_split_recommended) else null,
                    selected = partSec == sec,
                    modifier = Modifier.weight(1f),
                ) { if (state !is JobState.Running) { partSec = sec; if (state is JobState.Done) state = JobState.Idle } }
            }
        }
        Text(
            stringResource(R.string.nj_split_plan, plan.size, fmtTime(plan.first().second), fmtTime(total)),
            fontWeight = FontWeight.Bold, fontSize = 14.sp,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.chip).padding(10.dp),
        )
        when (val s = state) {
            JobState.Idle ->
                GlassPrimaryButton(stringResource(R.string.nj_split_start, plan.size), Modifier.fillMaxWidth(), tint = GlassTint.Green) { start() }
            is JobState.Running -> ProgressBlock(s)
            is JobState.Failed -> {
                ResultBanner(false, s.message)
                GlassPrimaryButton(stringResource(R.string.nj_retry), Modifier.fillMaxWidth()) { start() }
            }
            is JobState.Done -> {
                ResultBanner(true, stringResource(R.string.nj_split_done, parts.size))
                GlassPrimaryButton(stringResource(R.string.nj_split_post_wa), Modifier.fillMaxWidth(), tint = GlassTint.Green, icon = Icons.Outlined.Share) {
                    njShareMany(context, parts, whatsapp = true)
                }
                Text(stringResource(R.string.nj_split_wa_hint), color = c.inkSoft, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassPrimaryButton(stringResource(R.string.share), Modifier.weight(1f), tint = GlassTint.Violet) { njShareMany(context, parts, whatsapp = false) }
                    GlassPrimaryButton(stringResource(R.string.nj_done), Modifier.weight(1f)) { onDismiss() }
                }
            }
        }
    }
}
