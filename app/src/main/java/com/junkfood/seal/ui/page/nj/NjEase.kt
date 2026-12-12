package com.junkfood.seal.ui.page.nj

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.LocalGlassColors

/** 4.2.0 Schimmer statt Ladekreis (Skelett-Zeilen). */
fun Modifier.njShimmer(): Modifier = composed {
    val c = LocalGlassColors.current
    val t = rememberInfiniteTransition(label = "shimmer")
    val x by t.animateFloat(-400f, 1200f, infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart), label = "x")
    background(
        Brush.linearGradient(
            listOf(c.chip, c.inkSoft.copy(alpha = .22f), c.chip),
            start = Offset(x, 0f),
            end = Offset(x + 400f, 120f),
        )
    )
}

/** Skelett einer Ergebnis-Zeile (Bild + zwei Textzeilen). */
@Composable
fun NjSkeletonRows(count: Int = 3, thumbW: Int = 112, thumbH: Int = 66) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(count) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth().padding(4.dp)) {
                Box(Modifier.size(thumbW.dp, thumbH.dp).clip(RoundedCornerShape(14.dp)).njShimmer())
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.fillMaxWidth(.9f).height(14.dp).clip(RoundedCornerShape(7.dp)).njShimmer())
                    Box(Modifier.fillMaxWidth(.55f).height(11.dp).clip(RoundedCornerShape(6.dp)).njShimmer())
                    Box(Modifier.width(120.dp).height(22.dp).clip(RoundedCornerShape(11.dp)).njShimmer())
                }
            }
        }
    }
}

/** Laufender Download als Fortschritts-Knopf auf der Startseite – kein Seitenwechsel nötig (4.2.0). */
@Composable
fun NjLiveProgress(downloader: DownloaderV2, onOpen: () -> Unit) {
    val c = LocalGlassColors.current
    val map = downloader.getTaskStateMap()
    val active =
        map.entries
            .filter { (_, st) -> st.downloadState is Task.DownloadState.Running || st.downloadState is Task.DownloadState.FetchingInfo || st.downloadState is Task.DownloadState.Idle || st.downloadState is Task.DownloadState.ReadyWithInfo }
            .sortedByDescending { it.key.timeCreated }
    AnimatedVisibility(active.isNotEmpty(), enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        val (_, st) = active.firstOrNull() ?: return@AnimatedVisibility
        val running = st.downloadState as? Task.DownloadState.Running
        val p = running?.progress?.takeIf { it >= 0f }?.let { it / 100f }
        val shown by animateFloatAsState(p ?: 0f, tween(400), label = "p")
        val title = st.viewState.title.takeIf { it.isNotBlank() && !it.startsWith("http") } ?: stringResource(R.string.nj_live_reading)
        val shape = RoundedCornerShape(18.dp)
        Box(
            Modifier.fillMaxWidth().clip(shape).background(c.glassStrong).border(1.dp, GlassPalette.Teal.copy(alpha = .5f), shape).clickable(onClick = onOpen)
        ) {
            // Füllung wächst im Knopf selbst
            if (p != null) Box(Modifier.fillMaxWidth(shown).height(58.dp).background(Brush.horizontalGradient(listOf(GlassPalette.Teal.copy(alpha = .35f), GlassPalette.Gold.copy(alpha = .30f)))))
            else Box(Modifier.fillMaxWidth().height(58.dp).njShimmer())
            Row(Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("⬇", fontSize = 18.sp, color = c.ink)
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(title, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val more = active.size - 1
                    Text(
                        if (more > 0) stringResource(R.string.nj_live_more, more) else stringResource(R.string.nj_live_tap),
                        color = c.inkSoft, fontSize = 11.5.sp, maxLines = 1,
                    )
                }
                Text(if (p != null) "${(p * 100).toInt()}%" else "…", color = GlassPalette.Teal, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}
