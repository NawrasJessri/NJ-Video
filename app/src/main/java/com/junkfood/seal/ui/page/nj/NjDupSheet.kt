package com.junkfood.seal.ui.page.nj

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassPrimaryButton
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

/**
 * 4.25.0 (Entwurf 10): „Schon heruntergeladen“ als edles Blatt statt Dialog –
 * Vorschaubild mit goldenem Haken, „موجود في ملفاتي ✓“, Datum und Größe, zwei Knöpfe.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NjDupSheet(info: DownloadedVideoInfo, onOpen: () -> Unit, onAgain: () -> Unit, onDismiss: () -> Unit) {
    val c = LocalGlassColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.glassStrong,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
    ) { NjDupContent(info, onOpen, onAgain) }
}

@Composable
fun NjDupContent(info: DownloadedVideoInfo, onOpen: () -> Unit, onAgain: () -> Unit) {
    val c = LocalGlassColors.current
    val reduced = rememberNjReducedMotion()
    val view = androidx.compose.ui.platform.LocalView.current
    val meta by produceState<Pair<Long, Long>?>(null, info.videoPath) {
        value = withContext(Dispatchers.IO) {
            runCatching { File(info.videoPath).let { if (it.exists()) it.lastModified() to it.length() else null } }.getOrNull()
        }
    }
    val pop = remember { Animatable(if (reduced) 1f else 0f) }
    val rise = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        launch { rise.animateTo(1f, tween(380)) }
        kotlinx.coroutines.delay(160)
        // 4.25.0: weiche Bestätigung, wenn der goldene Haken aufspringt
        NjHaptic.confirm(view)
        pop.animateTo(1f, spring(dampingRatio = .45f, stiffness = 420f))
    }
    Column(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 18.dp, top = 2.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Überschrift über die volle Breite – bricht auch bei großer Schrift nicht unschön um
        NjAutoText(stringResource(R.string.nj_dup_in_files), GlassPalette.Gold, 17.sp, fontWeight = FontWeight.ExtraBold, minSize = 12.sp, fallbackLines = 2)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.graphicsLayer { alpha = rise.value; translationY = (1f - rise.value) * 18.dp.toPx() },
        ) {
            Box(Modifier.width(118.dp)) {
                NjGridThumb(info)
                // goldener Haken springt auf das Bild
                Box(
                    Modifier.align(Alignment.TopEnd).padding(5.dp).size(28.dp)
                        .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                        .background(GlassPalette.Gold, CircleShape).border(2.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Text("✓", color = GlassPalette.Navy, fontSize = 15.sp, fontWeight = FontWeight.Black) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(info.videoTitle, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                meta?.let { (date, size) ->
                    Text(
                        DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(date)) + "  ·  " + njSize(size),
                        color = c.inkSoft, fontSize = 12.sp, maxLines = 1,
                    )
                }
            }
        }
        Text(stringResource(R.string.nj_dup_save_data), color = c.inkSoft, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassPrimaryButton("▶  " + stringResource(R.string.nj_dup_open), Modifier.weight(1f), tint = GlassTint.Gold, onClick = onOpen)
            GlassPrimaryButton(stringResource(R.string.nj_dup_again), Modifier.weight(1f), tint = GlassTint.Navy, onClick = onAgain)
        }
    }
}

internal fun njSize(b: Long): String = when {
    b >= 1L shl 30 -> "%.1f GB".format(b / (1L shl 30).toDouble())
    b >= 1L shl 20 -> "%.0f MB".format(b / (1L shl 20).toDouble())
    else -> "%.0f KB".format(b / 1024.0)
}
