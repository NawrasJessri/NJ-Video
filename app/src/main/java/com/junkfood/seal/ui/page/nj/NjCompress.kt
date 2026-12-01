package com.junkfood.seal.ui.page.nj

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
import com.junkfood.seal.ui.glass.GlassChoice
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.FileUtil
import java.io.File
import kotlinx.coroutines.delay

/** Zielgrößen für das Verkleinern (z. B. vor dem Senden über WhatsApp). */
enum class NjCompressLevel(val height: Int, val bitrate: Int, val label: Int) {
    /** Passt die Qualität so an, dass die Datei unter das WhatsApp-Limit (16 MB) passt. */
    WhatsApp(0, 0, R.string.nj_compress_whatsapp),
    Small(480, 900_000, R.string.nj_compress_small),
    Medium(720, 1_800_000, R.string.nj_compress_medium),
}

/** WhatsApp-Grenze für Videos; etwas Reserve für Container und Ton. */
private const val NJ_WA_LIMIT = 16L * 1024 * 1024
private const val NJ_AUDIO_BPS = 128_000

/** Höhe und Video-Bitrate für [level] bei einem Video von [durationMs]. */
internal fun njCompressTarget(level: NjCompressLevel, durationMs: Long): Pair<Int, Int> {
    if (level != NjCompressLevel.WhatsApp) return level.height to level.bitrate
    val sec = (durationMs / 1000.0).coerceAtLeast(1.0)
    val bitrate = ((NJ_WA_LIMIT * 8 * 0.9 / sec) - NJ_AUDIO_BPS).toInt().coerceIn(150_000, 2_500_000)
    val height = when {
        bitrate >= 1_400_000 -> 720
        bitrate >= 600_000 -> 480
        else -> 360
    }
    return height to bitrate
}

/** Passt das Video überhaupt unter 16 MB? Bei sehr langen Videos nicht – dann besser „Für Status“ (Teile). */
internal fun njCompressFitsWhatsApp(durationMs: Long): Boolean =
    njCompressEstimate(NjCompressLevel.WhatsApp, durationMs) < NJ_WA_LIMIT

/** Geschätzte Größe des Ergebnisses in Bytes. */
internal fun njCompressEstimate(level: NjCompressLevel, durationMs: Long): Long {
    val (_, bitrate) = njCompressTarget(level, durationMs)
    return ((bitrate + NJ_AUDIO_BPS).toLong() * durationMs / 8000)
}

private sealed interface CompressState {
    data object Choose : CompressState

    data object Running : CompressState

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
                .setRequestedVideoEncoderSettings(
                    VideoEncoderSettings.Builder().setBitrate(bitrate).build()
                )
                .build()
        )
        .addListener(listener)
        .build()

/** Dialog: Größe wählen → Fortschritt → Teilen. Das Original bleibt erhalten. */
@OptIn(UnstableApi::class)
@Composable
fun NjCompressDialog(info: DownloadedVideoInfo, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    var level by remember { mutableStateOf(NjCompressLevel.WhatsApp) }
    val durationMs = remember { NjFfmpeg.durationMs(info.videoPath) }
    var state by remember { mutableStateOf<CompressState>(CompressState.Choose) }
    var progress by remember { mutableFloatStateOf(0f) }
    var transformer by remember { mutableStateOf<Transformer?>(null) }
    val source = File(info.videoPath)
    val output = remember {
        File(File(App.videoDownloadDir, "Komprimiert").apply { mkdirs() }, source.nameWithoutExtension + "_klein.mp4")
    }

    DisposableEffect(Unit) { onDispose { transformer?.cancel() } }

    LaunchedEffect(state) {
        if (state == CompressState.Running) {
            val holder = ProgressHolder()
            while (state == CompressState.Running) {
                if (transformer?.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE)
                    progress = holder.progress / 100f
                delay(300)
            }
        }
    }

    fun start() {
        output.delete()
        val listener =
            object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    state = CompressState.Done(output.absolutePath, source.length(), output.length())
                    DatabaseUtil.insertInfo(
                        info.copy(id = 0, videoTitle = info.videoTitle + " (klein)", videoPath = output.absolutePath)
                    )
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException,
                ) {
                    exportException.printStackTrace()
                    output.delete()
                    state = CompressState.Failed
                }
            }
        val (height, bitrate) = njCompressTarget(level, durationMs)
        val t = buildTransformer(context, bitrate, listener)
        val item =
            EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(source)))
                .setEffects(Effects(listOf(), listOf(Presentation.createForHeight(height))))
                .build()
        transformer = t
        progress = 0f
        state = CompressState.Running
        t.start(item, output.absolutePath)
    }

    AlertDialog(
        onDismissRequest = { if (state != CompressState.Running) onDismiss() },
        title = { Text(stringResource(R.string.nj_compress)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(info.videoTitle, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                when (val s = state) {
                    CompressState.Choose -> {
                        Text(stringResource(R.string.nj_compress_desc), fontSize = 14.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            NjCompressLevel.entries.forEach { l ->
                                GlassChoice(
                                    title = if (l == NjCompressLevel.WhatsApp) "WhatsApp" else "${l.height}p",
                                    subtitle = stringResource(l.label) +
                                        if (durationMs > 0) " · ≈ " + formatSize(njCompressEstimate(l, durationMs)) else "",
                                    selected = level == l,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    level = l
                                }
                            }
                        }
                        if (level == NjCompressLevel.WhatsApp && durationMs > 0 && !njCompressFitsWhatsApp(durationMs))
                            Text(stringResource(R.string.nj_compress_too_long), color = c.inkSoft, fontSize = 13.sp)
                    }
                    CompressState.Running -> {
                        Text(stringResource(R.string.nj_compress_running), fontSize = 14.sp)
                        GlassProgressBar(progress = if (progress > 0f) progress else -1f)
                        Text("${(progress * 100).toInt()} %", color = c.inkSoft, fontSize = 13.sp)
                    }
                    is CompressState.Done ->
                        Text(
                            stringResource(R.string.nj_compress_done, formatSize(s.before), formatSize(s.after)),
                            fontSize = 15.sp,
                        )
                    CompressState.Failed -> Text(stringResource(R.string.nj_compress_failed), fontSize = 14.sp)
                }
            }
        },
        confirmButton = {
            when (val s = state) {
                CompressState.Choose -> TextButton(onClick = { start() }) { Text(stringResource(R.string.nj_compress_start)) }
                is CompressState.Done ->
                    Row {
                        TextButton(onClick = {
                            FileUtil.createIntentForSharingFile(s.path)?.let {
                                context.startActivity(Intent.createChooser(it, context.getString(R.string.share)))
                            }
                            onDismiss()
                        }) { Text(stringResource(R.string.share)) }
                        if (NjStickers.whatsappPackages(context).isNotEmpty())
                            TextButton(onClick = {
                                njShare(context, s.path, whatsapp = true)
                                onDismiss()
                            }) { Text(stringResource(R.string.nj_send_whatsapp)) }
                    }
                else -> {}
            }
        },
        dismissButton = {
            TextButton(onClick = {
                if (state == CompressState.Running) {
                    transformer?.cancel()
                    output.delete()
                }
                onDismiss()
            }) {
                Text(stringResource(if (state is CompressState.Done) R.string.nj_done else R.string.cancel))
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}
