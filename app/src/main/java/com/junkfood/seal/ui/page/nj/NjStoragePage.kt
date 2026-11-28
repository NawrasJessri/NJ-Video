package com.junkfood.seal.ui.page.nj

import android.os.StatFs
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassPageTitle
import com.junkfood.seal.ui.glass.GlassRow
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.DatabaseUtil
import java.io.File
import kotlinx.coroutines.launch

/** Speicheranzeige: belegter Platz für Video/Audio, freier Speicher, größte Dateien löschen. */
@Composable
fun NjStoragePage(onBack: () -> Unit, onPlay: (DownloadedVideoInfo) -> Unit) {
    val c = LocalGlassColors.current
    val scope = rememberCoroutineScope()
    val all by DatabaseUtil.getDownloadHistoryFlow().collectAsState(initial = emptyList())
    val sized =
        remember(all) {
            all.map { it to runCatching { File(it.videoPath).length() }.getOrDefault(0L) }
                .sortedByDescending { it.second }
        }
    val video = sized.filter { !it.first.isAudio() }.sumOf { it.second }
    val audio = sized.filter { it.first.isAudio() }.sumOf { it.second }
    val missing = sized.filter { !File(it.first.videoPath).exists() }.map { it.first }
    val (free, total) =
        remember(all) {
            runCatching {
                    val st = StatFs(File(App.videoDownloadDir).let { if (it.exists()) it else it.parentFile ?: it }.path)
                    st.availableBytes to st.totalBytes
                }
                .getOrDefault(0L to 0L)
        }
    var toDelete by remember { mutableStateOf<DownloadedVideoInfo?>(null) }
    var confirmClean by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), tint = c.ink)
                }
                GlassPageTitle(stringResource(R.string.nj_storage))
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row {
                        Text(
                            stringResource(R.string.nj_storage_used),
                            color = c.ink,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Text(formatSize(video + audio), color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                    }
                    val denom = (total.takeIf { it > 0 } ?: (video + audio).coerceAtLeast(1L)).toFloat()
                    val vF by animateFloatAsState(video / denom, tween(700), label = "v")
                    val aF by animateFloatAsState(audio / denom, tween(700), label = "a")
                    val otherF = if (total > 0) ((total - free - video - audio).coerceAtLeast(0) / denom) else 0f
                    Row(
                        Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(14.dp)).background(c.chip)
                    ) {
                        if (vF > 0f) Box(Modifier.weight(vF.coerceAtLeast(.005f)).fillMaxHeight().background(GlassTint.Blue.c2))
                        if (aF > 0f) Box(Modifier.weight(aF.coerceAtLeast(.005f)).fillMaxHeight().background(GlassTint.Gold.c2))
                        if (otherF > 0f) Box(Modifier.weight(otherF).fillMaxHeight().background(GlassTint.Slate.c1.copy(alpha = .5f)))
                        val rest = 1f - vF.coerceAtLeast(if (vF > 0f) .005f else 0f) - aF.coerceAtLeast(if (aF > 0f) .005f else 0f) - otherF
                        if (rest > 0f) Box(Modifier.weight(rest).fillMaxHeight())
                    }
                    Legend(GlassTint.Blue.c2, stringResource(R.string.nj_video), formatSize(video))
                    Legend(GlassTint.Gold.c2, stringResource(R.string.nj_audio), formatSize(audio))
                    if (total > 0) Legend(c.chip, stringResource(R.string.nj_storage_free), formatSize(free))
                }
            }
        }
        if (missing.isNotEmpty())
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    GlassRow(
                        icon = Icons.Outlined.CleaningServices,
                        tint = GlassTint.Teal,
                        title = stringResource(R.string.nj_clean_missing),
                        subtitle = stringResource(R.string.nj_clean_missing_desc, missing.size),
                        modifier = Modifier.padding(6.dp),
                    ) {
                        confirmClean = true
                    }
                }
            }
        item {
            Text(
                stringResource(R.string.nj_largest_files),
                color = c.inkSoft,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
        items(sized.filter { it.second > 0 }.take(30), key = { it.first.id }) { (info, _) ->
            NjMediaItem(info = info, onClick = { onPlay(info) }) {
                SmallIconButton(Icons.Outlined.DeleteOutline, GlassTint.Rose, R.string.delete) { toDelete = info }
            }
        }
    }

    toDelete?.let { info ->
        NjDeleteDialog(title = info.videoTitle, onDismiss = { toDelete = null }) { deleteFile ->
            scope.launch {
                DatabaseUtil.deleteInfoList(listOf(info), deleteFile = deleteFile)
                NjFavorites.removeEverywhere(info.id)
            }
            toDelete = null
        }
    }
    if (confirmClean)
        AlertDialog(
            onDismissRequest = { confirmClean = false },
            title = { Text(stringResource(R.string.nj_clean_missing)) },
            text = { Text(stringResource(R.string.nj_clean_missing_desc, missing.size)) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        DatabaseUtil.deleteInfoList(missing, deleteFile = false)
                        missing.forEach { NjFavorites.removeEverywhere(it.id) }
                    }
                    confirmClean = false
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmClean = false }) { Text(stringResource(R.string.cancel)) } },
        )
}

@Composable
private fun Legend(color: Color, label: String, value: String) {
    val c = LocalGlassColors.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(color))
        Text(label, color = c.inkSoft, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(value, color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}
