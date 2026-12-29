package com.junkfood.seal.ui.page.nj

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.NjAvatar
import com.junkfood.seal.ui.glass.GlassBackground
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassPrimaryButton
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.ui.glass.blockTouches
import kotlin.math.PI
import kotlin.math.absoluteValue
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * 4.10: Bebilderte Tour durch alle Funktionen (Glas + Motion) – bei der Erstinstallation direkt nach der Zustimmung
 * und nach jedem Update (dann mit der Seite „Neu in Version …“ vorneweg; ersetzt den Dialog „Was ist neu“).
 * Erneut aufrufbar über Einstellungen → Über.
 */
object NjOnboarding {
    val pending = MutableStateFlow(false)

    /** Nur für Vorschau-Tests: feste Seite und keine Bewegung. */
    var forcedPage: Int? = null

    fun done() {
        pending.value = false
    }
}

private enum class TourKind { Welcome, WhatsNew, Feature, Finish }

private class TourPage(
    val kind: TourKind,
    val icon: ImageVector,
    val tint: GlassTint,
    val title: Int,
    val body: Int,
    val points: List<Int>,
    val chips: List<String>,
    val scene: TourScene = TourScene.Orbit,
)

private val featurePages =
    listOf(
        TourPage(TourKind.Feature, Icons.Outlined.ContentPaste, GlassTint.Gold, R.string.nj_onb1_title, R.string.nj_onb1_body,
            listOf(R.string.nj_onb1_p1, R.string.nj_onb1_p2, R.string.nj_onb1_p3), listOf("YouTube", "Facebook", "TikTok"), TourScene.Paste),
        TourPage(TourKind.Feature, Icons.Outlined.Videocam, GlassTint.Blue, R.string.nj_tour_q_title, R.string.nj_tour_q_body,
            listOf(R.string.nj_tour_q_p1, R.string.nj_tour_q_p2, R.string.nj_tour_q_p3), listOf("1080p", "MP3", "4K"), TourScene.Morph),
        TourPage(TourKind.Feature, Icons.Outlined.Share, GlassTint.Teal, R.string.nj_onb2_title, R.string.nj_onb2_body,
            listOf(R.string.nj_onb2_p1, R.string.nj_onb2_p2, R.string.nj_onb2_p3), listOf("🔔", "📱", "⚡"), TourScene.Share),
        TourPage(TourKind.Feature, Icons.Outlined.VideoLibrary, GlassTint.Green, R.string.nj_tour_st_title, R.string.nj_tour_st_body,
            listOf(R.string.nj_tour_st_p1, R.string.nj_tour_st_p2, R.string.nj_tour_st_p3), listOf("WhatsApp", "Instagram", "Facebook"), TourScene.Stack),
        TourPage(TourKind.Feature, Icons.Outlined.LibraryMusic, GlassTint.Violet, R.string.nj_tour_mu_title, R.string.nj_tour_mu_body,
            listOf(R.string.nj_tour_mu_p1, R.string.nj_tour_mu_p2, R.string.nj_tour_mu_p3), listOf("🎵", "🎤", "🚗"), TourScene.Vinyl),
        TourPage(TourKind.Feature, Icons.Outlined.AutoFixHigh, GlassTint.Rose, R.string.nj_tour_to_title, R.string.nj_tour_to_body,
            listOf(R.string.nj_tour_to_p1, R.string.nj_tour_to_p2, R.string.nj_tour_to_p3), listOf("✂️", "🔒", "GIF"), TourScene.Cut),
        // 4.25.0 „الحركة الحية“
        TourPage(TourKind.Feature, Icons.Outlined.AutoAwesome, GlassTint.Rose, R.string.nj_tour_lv_title, R.string.nj_tour_lv_body,
            listOf(R.string.nj_tour_lv_p1, R.string.nj_tour_lv_p2, R.string.nj_tour_lv_p3), listOf("🎬", "🎨", "✓"), TourScene.Grow),
        // 4.26.0 „وضع السينما“
        TourPage(TourKind.Feature, Icons.Outlined.Movie, GlassTint.Violet, R.string.nj_tour_ci_title, R.string.nj_tour_ci_body,
            listOf(R.string.nj_tour_ci_p1, R.string.nj_tour_ci_p2, R.string.nj_tour_ci_p3), listOf("🎬", "🖼️", "🌅"), TourScene.Cinema),
        TourPage(TourKind.Feature, Icons.Outlined.WbSunny, GlassTint.Blue, R.string.nj_tour_sk_title, R.string.nj_tour_sk_body,
            listOf(R.string.nj_tour_sk_p1, R.string.nj_tour_sk_p2, R.string.nj_tour_sk_p3), listOf("🌤️", "☔", "8°"), TourScene.Sky),
        TourPage(TourKind.Finish, Icons.Outlined.Celebration, GlassTint.Gold, R.string.nj_tour_end_title, R.string.nj_tour_end_body,
            listOf(R.string.nj_tour_end_p1, R.string.nj_tour_end_p2, R.string.nj_tour_end_p3), listOf("✨", "🎬", "🎵"), TourScene.Confetti),
    )

private val welcomePage = TourPage(TourKind.Welcome, Icons.Outlined.AutoAwesome, GlassTint.Gold, 0, R.string.nj_tour_welcome_body, emptyList(), emptyList())
private val whatsNewPage = TourPage(TourKind.WhatsNew, Icons.Outlined.AutoAwesome, GlassTint.Gold, R.string.nj_tour_new_title, 0, emptyList(), listOf("✨", "⚡", "🎁"), TourScene.Gift)

/**
 * @param whatsNewVersion gesetzt → Update: zuerst „Neu in Version …“, danach die Tour.
 */
@Composable
fun NjOnboardingScreen(whatsNewVersion: String? = null, onDone: () -> Unit) {
    val pages = remember(whatsNewVersion) { (if (whatsNewVersion != null) listOf(whatsNewPage) else listOf(welcomePage)) + featurePages }
    val pager = rememberPagerState(initialPage = NjOnboarding.forcedPage?.coerceIn(0, pages.lastIndex) ?: 0) { pages.size }
    val scope = rememberCoroutineScope()
    val reduced = rememberNjReducedMotion() || NjOnboarding.forcedPage != null
    val tint by animateColorAsState(pages[pager.currentPage].tint.c1, tween(600), label = "tourTint")
    GlassBackground(Modifier.blockTouches()) {
        val c = LocalGlassColors.current
        TourAurora(tint, !reduced, Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 10.dp)) {
            // Kopf: Fortschritt in Segmenten (wie Storys) + Überspringen
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    pages.indices.forEach { i ->
                        val f by animateFloatAsState(
                            when {
                                i < pager.currentPage -> 1f
                                i == pager.currentPage -> 1f
                                else -> 0f
                            },
                            tween(if (reduced) 0 else 450),
                            label = "seg",
                        )
                        Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(c.ink.copy(alpha = .12f))) {
                            Box(Modifier.fillMaxWidth(f).height(4.dp).clip(CircleShape).background(Brush.horizontalGradient(listOf(GlassPalette.Gold, tint))))
                        }
                    }
                }
                if (pager.currentPage < pages.lastIndex)
                    TextButton(onClick = onDone) { Text(stringResource(R.string.nj_onb_skip), color = c.inkSoft, fontWeight = FontWeight.SemiBold) }
                else Spacer(Modifier.size(48.dp))
            }
            HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth()) { i ->
                TourPageView(pages[i], i, pager, whatsNewVersion, reduced)
            }
            val last = pager.currentPage == pages.lastIndex
            GlassPrimaryButton(
                text = stringResource(if (last) R.string.nj_onb_start else R.string.nj_onb_next),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                tint = if (last) GlassTint.Gold else GlassTint.Navy,
            ) {
                if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun TourPageView(p: TourPage, index: Int, pager: PagerState, version: String?, reduced: Boolean) {
    val c = LocalGlassColors.current
    val off = (pager.currentPage - index) + pager.currentPageOffsetFraction
    val big = LocalDensity.current.fontScale > 1.25f
    // Eintritt der Inhalte, sobald die Seite angekommen ist (gestaffelt)
    val enter = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(pager.settledPage == index) {
        if (pager.settledPage == index && !reduced) {
            enter.snapTo(0f)
            enter.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        }
    }
    fun stage(k: Int): Float = ((enter.value * 1.6f) - k * 0.18f).coerceIn(0f, 1f)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat()
        // 4.10.1: alles passt ohne Scrollen – der Text wird zuerst gemessen, die Bühne bekommt den Rest
        // und verkleinert sich (Nutzer: „كانت الصفحات تتسع بدون الاضطرار الى السكرول“).
        Column(
            Modifier.fillMaxSize().padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Bühne mit Parallaxe: bewegt sich langsamer als der Text
            BoxWithConstraints(
                Modifier.weight(1f).fillMaxWidth().graphicsLayer {
                    translationX = off * w * 0.45f
                    val s = 1f - off.absoluteValue.coerceIn(0f, 1f) * 0.15f
                    scaleX = s; scaleY = s
                    alpha = 1f - off.absoluteValue.coerceIn(0f, 1f) * 0.7f
                },
                contentAlignment = Alignment.Center,
            ) {
                val scale = (maxHeight / 250.dp).coerceIn(0f, 1f)
                if (maxHeight >= 64.dp)
                    Box(Modifier.requiredSize(250.dp).graphicsLayer { scaleX = scale; scaleY = scale }, contentAlignment = Alignment.Center) {
                        if (p.kind == TourKind.Welcome) TourWelcomeHero(!reduced)
                        else if (p.scene == TourScene.Orbit) TourHero(p.icon, p.tint, p.chips, !reduced, if (big) 84.dp else 100.dp)
                        else TourSceneView(p.scene, p.icon, p.tint, !reduced, p.chips, if (big) 84.dp else 100.dp)
                    }
            }
            Spacer(Modifier.height(10.dp))
            val textShift = Modifier.graphicsLayer { translationX = off * w * 0.12f; alpha = 1f - off.absoluteValue.coerceIn(0f, 1f) }
            // Nur bei sehr großer Schrift (Text allein höher als der Bildschirm) darf der Text scrollen
            Column(
                textShift.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (p.kind) {
                    TourKind.Welcome -> {
                        TourKicker(stringResource(R.string.nj_tour_welcome_kicker), p.tint, Modifier.tourIn(stage(0)))
                        Text("NJ Video", color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 34.sp, lineHeight = 40.sp,
                            modifier = Modifier.tourIn(stage(1)))
                        Text(stringResource(R.string.nj_tour_welcome_body), color = c.inkSoft, fontSize = 16.sp, lineHeight = 24.sp,
                            textAlign = TextAlign.Center, modifier = Modifier.tourIn(stage(2)))
                        Spacer(Modifier.height(6.dp))
                        Column(Modifier.tourIn(stage(3)), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(stringResource(R.string.nj_tour_by), color = c.inkSoft, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(stringResource(R.string.nj_tour_name), color = GlassPalette.Gold, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 28.sp)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(stringResource(R.string.nj_tour_swipe), color = c.inkSoft.copy(alpha = .8f), fontSize = 13.sp,
                            textAlign = TextAlign.Center, modifier = Modifier.tourIn(stage(4)))
                    }
                    TourKind.WhatsNew -> {
                        TourKicker(stringResource(R.string.nj_tour_new_kicker), p.tint, Modifier.tourIn(stage(0)))
                        Text(stringResource(R.string.nj_tour_new_title, version.orEmpty()), color = c.ink, fontWeight = FontWeight.ExtraBold,
                            fontSize = 24.sp, lineHeight = 31.sp, textAlign = TextAlign.Center, modifier = Modifier.tourIn(stage(1)))
                        val lines = stringResource(R.string.nj_whats_new_body).split("\n").map { it.removePrefix("•").trim() }.filter { it.isNotEmpty() }
                        TourPoints(lines, p.tint, numbered = false) { k -> stage(2 + k) }
                    }
                    else -> {
                        Text(stringResource(p.title), color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 25.sp, lineHeight = 32.sp,
                            textAlign = TextAlign.Center, modifier = Modifier.tourIn(stage(0)))
                        Text(stringResource(p.body), color = c.inkSoft, fontSize = 15.sp, lineHeight = 23.sp, textAlign = TextAlign.Center,
                            modifier = Modifier.tourIn(stage(1)))
                        Spacer(Modifier.height(4.dp))
                        TourPoints(p.points.map { stringResource(it) }, p.tint, numbered = p.kind != TourKind.Finish) { k -> stage(2 + k) }
                    }
                }
            }
        }
    }
}

/** Sanftes Einblenden von unten. */
private fun Modifier.tourIn(f: Float): Modifier = graphicsLayer {
    alpha = f
    translationY = (1f - f) * 28.dp.toPx()
}

@Composable
private fun TourKicker(text: String, tint: GlassTint, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(50)
    Text(
        text,
        color = GlassPalette.Navy,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 13.sp,
        modifier = modifier.clip(shape).background(Brush.horizontalGradient(listOf(tint.c1, GlassPalette.Gold.copy(alpha = .85f))))
            .padding(horizontal = 14.dp, vertical = 4.dp),
    )
}

/** Punkte als einzelne Glas-Zeilen, die nacheinander hereingleiten. */
@Composable
private fun TourPoints(lines: List<String>, tint: GlassTint, numbered: Boolean, stage: (Int) -> Float) {
    val c = LocalGlassColors.current
    val shape = RoundedCornerShape(18.dp)
    val dir = if (androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl) -1f else 1f
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        lines.forEachIndexed { n, line ->
            val f = stage(n)
            Row(
                Modifier.fillMaxWidth()
                    .graphicsLayer { alpha = f; translationX = (1f - f) * 40.dp.toPx() * dir }
                    .clip(shape)
                    .background(Brush.linearGradient(listOf(c.glassStrong, c.glass)))
                    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = if (c.isDark) .22f else .9f), tint.c2.copy(alpha = .18f))), shape)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(Brush.linearGradient(listOf(tint.c1, tint.c2))),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (numbered) "${n + 1}" else "✓", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                }
                Text(line, color = c.ink, fontSize = 14.5.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** Bühne: leuchtender Kreis, schwebendes Glas-Symbol, kreisende Glas-Chips. */
@Composable
private fun TourHero(icon: ImageVector, tint: GlassTint, chips: List<String>, live: Boolean, iconSize: Dp) {
    val t = rememberInfiniteTransition(label = "hero")
    val float by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "float")
    val spin by t.animateFloat(0f, 1f, infiniteRepeatable(tween(14000, easing = LinearEasing)), label = "spin")
    val fl = if (live) float else 0.5f
    val sp = if (live) spin else 0.08f
    val c = LocalGlassColors.current
    Box(Modifier.size(250.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(230.dp)) {
            val r = size.minDimension / 2f
            drawCircle(Brush.radialGradient(listOf(tint.c1.copy(alpha = .45f), tint.c1.copy(alpha = .10f), Color.Transparent), center, r), r)
            drawCircle(tint.c1.copy(alpha = .35f), r * 0.78f, style = Stroke(1.dp.toPx()))
            drawCircle(Color.White.copy(alpha = if (c.isDark) .10f else .5f), r * 0.58f, style = Stroke(1.dp.toPx()))
            // Lichtpunkt, der auf dem Ring wandert
            val a = sp * 2f * PI.toFloat()
            drawCircle(Brush.radialGradient(listOf(Color.White, tint.c1.copy(alpha = 0f)), Offset(center.x + cos(a) * r * .78f, center.y + sin(a) * r * .78f), 14.dp.toPx()),
                14.dp.toPx(), Offset(center.x + cos(a) * r * .78f, center.y + sin(a) * r * .78f))
        }
        // Glas-Symbol
        val shape = RoundedCornerShape(iconSize * 0.3f)
        Box(
            Modifier.graphicsLayer { translationY = (fl - .5f) * 14.dp.toPx(); rotationZ = (fl - .5f) * 4f }
                .size(iconSize)
                .shadow(18.dp, shape, ambientColor = tint.c2, spotColor = tint.c2)
                .clip(shape)
                .background(Brush.linearGradient(listOf(tint.c1, tint.c2)))
                .border(1.5.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .7f), Color.Transparent)), shape),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.White.copy(alpha = .28f), .5f to Color.Transparent)))
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(iconSize * 0.48f))
        }
        // Kreisende Chips
        chips.forEachIndexed { i, label ->
            val base = i * (2f * PI.toFloat() / chips.size.coerceAtLeast(1)) - PI.toFloat() / 2f
            val a = base + sp * 2f * PI.toFloat() * 0.25f
            val bob = sin((fl + i * .33f) * PI.toFloat() * 2f) * 4f
            TourChip(label, tint, Modifier.offset((cos(a) * 98f).dp, (sin(a) * 82f + bob).dp))
        }
    }
}

@Composable
private fun TourChip(text: String, tint: GlassTint, modifier: Modifier) {
    val c = LocalGlassColors.current
    val shape = RoundedCornerShape(50)
    Text(
        text,
        color = c.ink,
        fontSize = 13.sp,
        fontWeight = FontWeight.ExtraBold,
        maxLines = 1,
        modifier = modifier.shadow(8.dp, shape, ambientColor = tint.c2.copy(alpha = .5f), spotColor = tint.c2.copy(alpha = .5f))
            .clip(shape)
            .background(Brush.linearGradient(listOf(c.glassStrong, c.glass)))
            .border(1.dp, Color.White.copy(alpha = if (c.isDark) .3f else .95f), shape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

/** Begrüßung: Foto mit goldenem, drehendem Lichtring und Funken. */
@Composable
private fun TourWelcomeHero(live: Boolean) {
    val t = rememberInfiniteTransition(label = "welcome")
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "ring")
    val pulse by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")
    val rot = if (live) spin else 30f
    val pl = if (live) pulse else .5f
    Box(Modifier.size(250.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(240.dp)) {
            val r = size.minDimension / 2f
            drawCircle(Brush.radialGradient(listOf(GlassPalette.Gold.copy(alpha = .35f + pl * .15f), Color.Transparent), center, r), r)
            // Funken
            for (k in 0 until 10) {
                val a = (k * 36f + rot * 0.6f) * PI.toFloat() / 180f
                val rr = r * (0.80f + 0.12f * sin((pl + k * .21f) * PI.toFloat() * 2f))
                drawCircle(Color.White.copy(alpha = .55f + .4f * ((k % 3) / 2f)), (1.6f + (k % 3)).dp.toPx(), Offset(center.x + cos(a) * rr, center.y + sin(a) * rr))
            }
        }
        Canvas(Modifier.size(176.dp).graphicsLayer { rotationZ = rot }) {
            drawCircle(
                Brush.sweepGradient(listOf(GlassPalette.Gold, Color(0xFFFFF1C9), GlassPalette.Gold.copy(alpha = .2f), Color(0xFFF2C66D), GlassPalette.Gold)),
                size.minDimension / 2f - 3.dp.toPx(),
                style = Stroke(5.dp.toPx()),
            )
        }
        NjAvatar(size = 154.dp, modifier = Modifier.graphicsLayer { val s = 1f + (pl - .5f) * .03f; scaleX = s; scaleY = s })
    }
}

/** Ruhige, farbige Lichtflecken im Hintergrund – Farbe folgt der aktuellen Seite. */
@Composable
private fun TourAurora(tint: Color, live: Boolean, modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "aurora")
    val drift by t.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "drift")
    val d = if (live) drift else .5f
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawCircle(Brush.radialGradient(listOf(tint.copy(alpha = .30f), Color.Transparent), Offset(w * (.15f + .2f * d), h * .22f), w * .75f), w * .75f, Offset(w * (.15f + .2f * d), h * .22f))
        drawCircle(Brush.radialGradient(listOf(GlassPalette.Gold.copy(alpha = .14f), Color.Transparent), Offset(w * (.9f - .2f * d), h * .78f), w * .7f), w * .7f, Offset(w * (.9f - .2f * d), h * .78f))
    }
}
