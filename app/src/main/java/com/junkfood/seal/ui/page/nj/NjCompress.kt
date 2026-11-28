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
    Small(480, 900_000, R.string.nj_compress_small),
    Medium(720, 1_800_000, R.string.nj_compress_medium),
}

private sealed interface CompressState {
    data object Choose : CompressState

    data object Running : CompressState

    data class Done(val path: String, val before: Long, val after: Long) : CompressState

    data object Failed : CompressState
}

@OptIn(UnstableApi::class)
private fun buildTransformer(context: Context, level: NjCompressLevel, listener: Transformer.Listener) =
    Transformer.Builder(context)
        .setVideoMimeType(MimeTypes.VIDEO_H264)
        .setAudioMimeType(MimeTypes.AUDIO_AAC)
        .setEncoderFactory(
            DefaultEncoderFactory.Builder(context)
                .setRequestedVideoEncoderSettings(
                    VideoEncoderSettings.Builder().setBitrate(level.bitrate).build()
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
    var level by remember { mutableStateOf(NjCompressLevel.Small) }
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
        val t = buildTransformer(context, level, listener)
        val item =
            EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(source)))
                .setEffects(Effects(listOf(), listOf(Presentation.createForHeight(level.height))))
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
                                    title = "${l.height}p",
                                    subtitle = stringResource(l.label),
                                    selected = level == l,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    level = l
                                }
                            }
                        }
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
                    TextButton(onClick = {
                        FileUtil.createIntentForSharingFile(s.path)?.let {
                            context.startActivity(Intent.createChooser(it, context.getString(R.string.share)))
                        }
                        onDismiss()
                    }) { Text(stringResource(R.string.share)) }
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
