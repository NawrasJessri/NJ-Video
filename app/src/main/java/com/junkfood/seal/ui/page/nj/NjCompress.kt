package com.junkfood.seal.ui.page.nj

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassPrimaryButton
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.FileUtil
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * 4.18.0: Verkleinern auf eine Zielgröße (Entwurf „ج“). Rechnet aus Länge und Zielgröße die
 * Videobitrate und eine passende Auflösung; ist das Ergebnis zu groß, wird einmal stärker
 * verkleinert. Reine Rechnung in [NjSizeTarget] (getestet in Nj418Test).
 */
object NjSizeTarget {
    const val MB = 1024L * 1024L
    const val AUDIO_BPS = 128_000

    enum class Quality { Good, Medium, Fair, Low }

    data class Plan(val videoBps: Int, val height: Int, val quality: Quality, val possible: Boolean, val alreadySmaller: Boolean)

    /** [sourceHeight] 0 = unbekannt. */
    fun plan(durationMs: Long, sourceBytes: Long, sourceHeight: Int, targetBytes: Long): Plan {
        val already = sourceBytes in 1..targetBytes
        val sec = (durationMs / 1000.0).coerceAtLeast(1.0)
        // 6 % Reserve für Container und Schwankungen des Encoders
        val total = targetBytes * 8 * 0.94 / sec
        val video = (total - AUDIO_BPS).toInt()
        val h =
            when {
                video >= 2_600_000 -> 1080
                video >= 1_300_000 -> 720
                video >= 650_000 -> 480
                video >= 320_000 -> 360
                else -> 240
            }
        val height = if (sourceHeight in 1 until h) sourceHeight else h
        val q =
            when {
                height >= 720 -> Quality.Good
                height >= 480 -> Quality.Medium
                height >= 360 -> Quality.Fair
                else -> Quality.Low
            }
        return Plan(video.coerceAtLeast(100_000), height, q, possible = video >= 120_000, alreadySmaller = already)
    }

    /** Ziel „Platz sparen“: halbe Größe, mindestens 2 MB. */
    fun half(sourceBytes: Long) = (sourceBytes / 2).coerceAtLeast(2 * MB)
}

private enum class SizeGoal(val icon: String, val title: Int, val mb: Int) {
    Mail("📧", R.string.nj_cs_mail, 25),
    Message("💬", R.string.nj_cs_msg, 16),
    Space("🗂", R.string.nj_cs_space, 0),
    Custom("✏️", R.string.nj_cs_custom, 0),
}

private sealed interface CompressState {
    data object Choose : CompressState

    data class Running(val second: Boolean) : CompressState

    data class Done(val path: String, val before: Long, val after: Long) : CompressState

    data object Failed : CompressState
}

@OptIn(UnstableApi::class)
private fun buildTransformer(context: Context, bitrate: Int, listener: Transformer.Listener) =
    Transformer.Builder(context)
        .setVideoMimeType(MimeTypes.VIDEO_H264)
        .setAudioMimeType(MimeTypes.AUDIO_AAC)
        .setEncoderFactory(
            DefaultEncoderFactory.Builder(context)
                .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(bitrate).build())
                .build()
        )
        .addListener(listener)
        .build()

private data class SrcMeta(val durationMs: Long, val height: Int)

private fun readMeta(path: String): SrcMeta =
    runCatching {
            val r = MediaMetadataRetriever()
            try {
                r.setDataSource(path)
                val d = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                val h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                val rot = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                // „Höhe“ = kürzere Seite (Hochformat-Videos)
                SrcMeta(d, if (rot == 90 || rot == 270) minOf(w, h) else minOf(w, h).takeIf { it > 0 } ?: h)
            } finally {
                r.release()
            }
        }
        .getOrDefault(SrcMeta(0L, 0))

/** Blatt „أين سترسله؟“ → Fortschritt → Teilen. Das Original bleibt erhalten. */
@OptIn(UnstableApi::class)
@Composable
fun NjCompressDialog(
    info: DownloadedVideoInfo,
    onDismiss: () -> Unit,
    /** Nur für Vorschau-Tests: Größe, Dauer, Höhe; ohne Blatt. */
    preview: Triple<Long, Long, Int>? = null,
) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val source = File(info.videoPath)
    val sourceBytes = preview?.first ?: source.length()
    val meta by produceState<SrcMeta?>(preview?.let { SrcMeta(it.second, it.third) }) {
        if (preview == null) value = withContext(Dispatchers.IO) { readMeta(source.absolutePath) }
    }
    var goal by remember { mutableStateOf(SizeGoal.Mail) }
    var customMb by remember { mutableStateOf("") }
    var state by remember { mutableStateOf<CompressState>(CompressState.Choose) }
    var progress by remember { mutableFloatStateOf(0f) }
    var transformer by remember { mutableStateOf<Transformer?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    val outLazy = remember { lazy {
        File(File(App.videoDownloadDir, "Komprimiert").apply { mkdirs() }, source.nameWithoutExtension + "_klein.mp4")
    } }

    fun targetBytes(g: SizeGoal): Long =
        when (g) {
            SizeGoal.Space -> NjSizeTarget.half(sourceBytes)
            SizeGoal.Custom -> (customMb.trim().toDoubleOrNull() ?: 0.0).times(NjSizeTarget.MB).toLong()
            else -> g.mb * NjSizeTarget.MB
        }

    fun planFor(g: SizeGoal) = meta?.let { NjSizeTarget.plan(it.durationMs, sourceBytes, it.height, targetBytes(g)) }

    DisposableEffect(Unit) { onDispose { transformer?.cancel() } }

    LaunchedEffect(state) {
        if (state is CompressState.Running) {
            val holder = ProgressHolder()
            while (state is CompressState.Running) {
                if (transformer?.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE)
                    progress = holder.progress / 100f
                delay(300)
            }
        }
    }

    fun run(plan: NjSizeTarget.Plan, target: Long, second: Boolean) {
        val output = outLazy.value
        output.delete()
        val listener =
            object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    // Zu groß geraten? Einmal mit 25 % weniger Bitrate wiederholen.
                    if (!second && output.length() > target * 1.03) {
                        run(plan.copy(videoBps = (plan.videoBps * 0.72).toInt()), target, second = true)
                        return
                    }
                    state = CompressState.Done(output.absolutePath, source.length(), output.length())
                    DatabaseUtil.insertInfo(
                        info.copy(id = 0, videoTitle = info.videoTitle + " (${formatSize(output.length())})", videoPath = output.absolutePath)
                    )
                }

                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    exportException.printStackTrace()
                    output.delete()
                    state = CompressState.Failed
                }
            }
        val t = buildTransformer(context, plan.videoBps, listener)
        val item =
            EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(source)))
                .setEffects(Effects(listOf(), listOf(Presentation.createForHeight(plan.height))))
                .build()
        transformer = t
        progress = 0f
        attempt++
        state = CompressState.Running(second)
        t.start(item, output.absolutePath)
    }

    val body: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
        Text("🎯 " + stringResource(R.string.nj_cs_title), color = c.ink, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        Text(info.videoTitle, color = c.inkSoft, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        when (val s = state) {
            CompressState.Choose -> {
                Text(
                    stringResource(R.string.nj_cs_sub, formatSize(sourceBytes)),
                    color = c.inkSoft,
                    fontSize = 13.sp,
                )
                SizeGoal.entries.forEach { g ->
                    val p = planFor(g)
                    val sub =
                        when {
                            g == SizeGoal.Custom && targetBytes(g) <= 0 -> stringResource(R.string.nj_cs_custom_sub)
                            p == null -> "…"
                            p.alreadySmaller -> stringResource(R.string.nj_cs_already)
                            !p.possible -> stringResource(R.string.nj_cs_too_small)
                            else ->
                                stringResource(
                                    R.string.nj_cs_row_sub,
                                    formatSize(targetBytes(g)),
                                    stringResource(qualityLabel(p.quality)),
                                )
                        }
                    GoalRow(g, sub, selected = goal == g) { goal = g }
                    if (g == SizeGoal.Custom && goal == SizeGoal.Custom)
                        TextField(
                            value = customMb,
                            onValueChange = { v -> customMb = v.filter { it.isDigit() || it == '.' || it == ',' }.replace(',', '.').take(6) },
                            placeholder = { Text(stringResource(R.string.nj_cs_custom_hint)) },
                            singleLine = true,
                            suffix = { Text("MB") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(16.dp),
                            colors =
                                TextFieldDefaults.colors(
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                }
                val plan = planFor(goal)
                val ok = plan != null && plan.possible && !plan.alreadySmaller && targetBytes(goal) > 0
                GlassPrimaryButton(
                    text =
                        if (targetBytes(goal) > 0) stringResource(R.string.nj_cs_go, formatSize(targetBytes(goal)))
                        else stringResource(R.string.nj_compress_start),
                    tint = if (ok) GlassTint.Gold else GlassTint.Navy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (ok) run(plan!!, targetBytes(goal), second = false)
                }
                Text(
                    stringResource(R.string.nj_cs_keep),
                    color = c.inkSoft,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            is CompressState.Running -> {
                Text(
                    stringResource(if (s.second) R.string.nj_cs_retry else R.string.nj_compress_running),
                    color = c.ink,
                    fontSize = 14.sp,
                )
                GlassProgressBar(progress = if (progress > 0f) progress else -1f)
                Text("${(progress * 100).toInt()} %", color = c.inkSoft, fontSize = 13.sp)
                GlassPrimaryButton(text = stringResource(R.string.cancel), modifier = Modifier.fillMaxWidth()) {
                    transformer?.cancel()
                    outLazy.value.delete()
                    onDismiss()
                }
            }
            is CompressState.Done -> {
                Text(
                    stringResource(R.string.nj_compress_done, formatSize(s.before), formatSize(s.after)),
                    color = c.ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                GlassPrimaryButton(text = stringResource(R.string.share), tint = GlassTint.Gold, modifier = Modifier.fillMaxWidth()) {
                    FileUtil.createIntentForSharingFile(s.path)?.let {
                        context.startActivity(Intent.createChooser(it, context.getString(R.string.share)))
                    }
                    onDismiss()
                }
            }
            CompressState.Failed -> {
                Text(stringResource(R.string.nj_compress_failed), color = c.ink, fontSize = 14.sp)
                GlassPrimaryButton(text = stringResource(R.string.nj_done), modifier = Modifier.fillMaxWidth()) { onDismiss() }
            }
        }
    }
    if (preview != null)
        androidx.compose.foundation.layout.Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = body,
        )
    else GlassSheet(onDismiss = { if (state !is CompressState.Running) onDismiss() }, content = body)
}

private fun qualityLabel(q: NjSizeTarget.Quality) =
    when (q) {
        NjSizeTarget.Quality.Good -> R.string.nj_cs_q_good
        NjSizeTarget.Quality.Medium -> R.string.nj_cs_q_medium
        NjSizeTarget.Quality.Fair -> R.string.nj_cs_q_fair
        NjSizeTarget.Quality.Low -> R.string.nj_cs_q_low
    }

@Composable
private fun GoalRow(g: SizeGoal, sub: String, selected: Boolean, onClick: () -> Unit) {
    val c = LocalGlassColors.current
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth()
            .clip(shape)
            .background(if (selected) GlassPalette.Gold.copy(alpha = .16f) else c.chip)
            .border(2.dp, if (selected) GlassPalette.Gold else Color.Transparent, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(g.icon, fontSize = 24.sp)
        Column(Modifier.weight(1f)) {
            Text(stringResource(g.title), color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            Text(sub, color = c.inkSoft, fontSize = 12.5.sp, maxLines = 2)
        }
        if (selected) Text("✓", color = GlassPalette.Gold, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
    }
}
