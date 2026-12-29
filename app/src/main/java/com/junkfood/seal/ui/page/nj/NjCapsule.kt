package com.junkfood.seal.ui.page.nj

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.ui.glass.GlassPalette
import kotlinx.coroutines.delay

/**
 * 4.9.0 (Ideen 9 + 10): schwebende Glas-Kapsel oben, solange etwas lädt – „⬇ 2 · 45 % · 3 MB/s“ mit goldenem Ring.
 * Antippen öffnet die Liste. Ist alles fertig, verwandelt sich der Ring in „▶ تشغيل ✓“ (mit Vibration) und
 * verschwindet nach ein paar Sekunden. Bewegung über die Federn aus [NjMotion].
 */
@Composable
fun NjDownloadCapsule(
    downloader: DownloaderV2,
    visibleHere: Boolean,
    onOpenDownloads: () -> Unit,
    onPlay: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val map = downloader.getTaskStateMap()
    val active = map.entries.filter { (_, st) ->
        st.downloadState is Task.DownloadState.Running || st.downloadState is Task.DownloadState.FetchingInfo ||
            st.downloadState is Task.DownloadState.Idle || st.downloadState is Task.DownloadState.ReadyWithInfo
    }
    val haptic = LocalHapticFeedback.current
    var expanded by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf<Pair<String, String>?>(null) }
    var hadActive by remember { mutableStateOf(false) }
    var burst by remember { mutableStateOf(false) }
    val view = androidx.compose.ui.platform.LocalView.current
    // Übergang „lädt“ → „fertig“: letzte fertige Datei merken, Vibration, nach 6 s ausblenden
    LaunchedEffect(active.isEmpty()) {
        if (active.isNotEmpty()) {
            hadActive = true
            done = null
        } else if (hadActive) {
            hadActive = false
            val last = map.entries.filter { it.value.downloadState is Task.DownloadState.Completed }
                .maxByOrNull { it.key.timeCreated }
            val path = (last?.value?.downloadState as? Task.DownloadState.Completed)?.filePath
            if (path != null) {
                done = path to last.value.viewState.title
                burst = true
                // 4.25.0: feine Haptik im Takt der Animation – Tick beim Ring, Bestätigung beim Haken
                NjHaptic.tick(view)
                delay(420)
                NjHaptic.confirm(view)
                // 4.24.0 (Entwurf 2): erst goldener Haken, dann „Abspielen“
                delay(680)
                burst = false
                delay(6000)
                done = null
            }
            expanded = false
        }
    }
    val show = visibleHere && (active.isNotEmpty() || done != null)
    val running = active.mapNotNull { it.value.downloadState as? Task.DownloadState.Running }
    val progress = running.filter { it.progress >= 0 }.let { r -> if (r.isEmpty()) -1f else r.map { it.progress }.average().toFloat() }
    val speed = running.firstNotNullOfOrNull { Regex("""[\d.,]+\s*[KMG]i?B/s""").find(it.progressText)?.value }

    AnimatedVisibility(
        visible = show,
        modifier = modifier.statusBarsPadding().padding(top = 6.dp),
        enter = slideInVertically(NjMotion.expressive()) { -it * 2 } + fadeIn(),
        exit = slideOutVertically(NjMotion.gentle()) { -it * 2 } + fadeOut(),
    ) {
        val shape = RoundedCornerShape(26.dp)
        Column(
            Modifier.widthIn(max = 360.dp).clip(shape)
                .background(Brush.linearGradient(listOf(Color(0xE613284A), Color(0xE60B1526))))
                .border(1.dp, Color.White.copy(alpha = .22f), shape)
                .animateContentSize(NjMotion.expressive())
                .clickable {
                    val d = done
                    when {
                        d != null -> { onPlay(d.first, d.second); done = null }
                        active.size <= 1 && !expanded -> onOpenDownloads()
                        else -> expanded = !expanded
                    }
                }
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            AnimatedContent(
                targetState = if (done == null) 0 else if (burst) 1 else 2,
                transitionSpec = { (scaleIn(NjMotion.expressive(), initialScale = .6f) + fadeIn()) togetherWith (scaleOut(targetScale = .6f) + fadeOut()) },
                label = "morph",
            ) { phase ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (phase == 1) {
                        NjCheckBurst(Modifier.size(30.dp))
                        Text(stringResource(R.string.nj_lux_saved), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    } else if (phase == 2) {
                        Box(Modifier.size(26.dp).clip(RoundedCornerShape(13.dp)).background(GlassPalette.Gold), contentAlignment = Alignment.Center) {
                            Text("▶", color = GlassPalette.Navy, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Text(stringResource(R.string.nj_capsule_play), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                        Text(done?.second.orEmpty(), color = Color.White.copy(alpha = .75f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 150.dp))
                    } else {
                        NjRing(progress, Modifier.size(26.dp))
                        Text("⬇ ${active.size}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        // 4.25.0: Prozent rollen wie ein Zählwerk
                        if (progress >= 0) NjRollingText("${(progress * 100).toInt()}%", Color.White, 14.sp, FontWeight.ExtraBold)
                        if (speed != null) Text(speed, color = Color.White.copy(alpha = .85f), fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
            if (expanded && done == null)
                Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    active.take(5).forEach { (t, st) ->
                        val p = (st.downloadState as? Task.DownloadState.Running)?.progress ?: -1f
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NjRing(p, Modifier.size(18.dp))
                            Text(st.viewState.title.ifEmpty { t.url }, color = Color.White.copy(alpha = .9f), fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            if (p >= 0) NjRollingText("${(p * 100).toInt()}%", GlassPalette.Gold, 12.sp, FontWeight.Bold)
                        }
                    }
                    Text(
                        stringResource(R.string.nj_capsule_all),
                        color = GlassPalette.Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { expanded = false; onOpenDownloads() }.padding(vertical = 4.dp),
                    )
                }
        }
    }
}

/** Goldener Fortschrittsring (unbestimmt = drehender Bogen). */
@Composable
fun NjRing(progress: Float, modifier: Modifier) {
    val p by animateFloatAsState(if (progress < 0) .25f else progress, NjMotion.gentle(), label = "ring")
    val spin =
        if (progress < 0) {
            val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "spin")
            t.animateFloat(0f, 360f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1100, easing = androidx.compose.animation.core.LinearEasing)), label = "s").value
        } else -90f
    Canvas(modifier) {
        val w = 3.dp.toPx()
        val tl = Offset(w / 2, w / 2)
        val sz = Size(size.width - w, size.height - w)
        drawArc(Color.White.copy(alpha = .18f), 0f, 360f, false, tl, sz, style = Stroke(w))
        drawArc(GlassPalette.Gold, spin, 360f * p, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
    }
}


/** 4.24.0: goldener Kreis zeichnet sich, Haken erscheint, kurzer Lichtschein. */
@Composable
fun NjCheckBurst(modifier: Modifier) {
    val reduced = rememberNjReducedMotion()
    val ring = remember { androidx.compose.animation.core.Animatable(if (reduced) 1f else 0f) }
    val tick = remember { androidx.compose.animation.core.Animatable(if (reduced) 1f else 0f) }
    val glow = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) {
        if (reduced) return@LaunchedEffect
        ring.animateTo(1f, androidx.compose.animation.core.tween(420, easing = androidx.compose.animation.core.FastOutSlowInEasing))
        launch { glow.animateTo(1f, androidx.compose.animation.core.tween(220)); glow.animateTo(0f, androidx.compose.animation.core.tween(480)) }
        tick.animateTo(1f, androidx.compose.animation.core.tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }
    val gold = Color(0xFFF2C66D)
    androidx.compose.foundation.Canvas(modifier) {
        val sw = size.minDimension * .11f
        if (glow.value > 0f) drawCircle(gold.copy(alpha = .45f * glow.value), radius = size.minDimension / 2 * (1f + .35f * glow.value))
        drawArc(gold.copy(alpha = .25f), 0f, 360f, false, style = androidx.compose.ui.graphics.drawscope.Stroke(sw))
        drawArc(gold, -90f, 360f * ring.value, false, style = androidx.compose.ui.graphics.drawscope.Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        if (tick.value > 0f) {
            val w = size.width; val h = size.height
            val a = androidx.compose.ui.geometry.Offset(w * .29f, h * .52f)
            val b = androidx.compose.ui.geometry.Offset(w * .44f, h * .67f)
            val c = androidx.compose.ui.geometry.Offset(w * .72f, h * .36f)
            val l1 = (b - a).getDistance(); val l2 = (c - b).getDistance(); val d = (l1 + l2) * tick.value
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(a.x, a.y)
                if (d <= l1) lineTo(a.x + (b.x - a.x) * d / l1, a.y + (b.y - a.y) * d / l1)
                else { lineTo(b.x, b.y); val t = (d - l1) / l2; lineTo(b.x + (c.x - b.x) * t, b.y + (c.y - b.y) * t) }
            }
            drawPath(path, gold, style = androidx.compose.ui.graphics.drawscope.Stroke(sw * 1.15f, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        }
    }
}
