package com.junkfood.seal.ui.page.nj

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.ui.glass.GlassBackground
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassIcon
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassPrimaryButton
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.ui.glass.blockTouches
import kotlin.math.absoluteValue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** 4.0: Kurze Einführung (3 Seiten) – nur bei der Erstinstallation, direkt nach der Zustimmung. */
object NjOnboarding {
    val pending = MutableStateFlow(false)

    fun done() {
        pending.value = false
    }
}

private class OnbPage(val icon: ImageVector, val tint: GlassTint, val title: Int, val body: Int, val points: List<Int>)

private val pages =
    listOf(
        OnbPage(
            Icons.Outlined.ContentPaste,
            GlassTint.Gold,
            R.string.nj_onb1_title,
            R.string.nj_onb1_body,
            listOf(R.string.nj_onb1_p1, R.string.nj_onb1_p2, R.string.nj_onb1_p3),
        ),
        OnbPage(
            Icons.Outlined.Share,
            GlassTint.Teal,
            R.string.nj_onb2_title,
            R.string.nj_onb2_body,
            listOf(R.string.nj_onb2_p1, R.string.nj_onb2_p2, R.string.nj_onb2_p3),
        ),
        OnbPage(
            Icons.Outlined.LibraryMusic,
            GlassTint.Violet,
            R.string.nj_onb3_title,
            R.string.nj_onb3_body,
            listOf(R.string.nj_onb3_p1, R.string.nj_onb3_p2, R.string.nj_onb3_p3),
        ),
    )

@Composable
fun NjOnboardingScreen(onDone: () -> Unit) {
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    GlassBackground(Modifier.blockTouches()) {
        val c = LocalGlassColors.current
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("NJ Video", color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, modifier = Modifier.weight(1f))
                if (pager.currentPage < pages.lastIndex)
                    TextButton(onClick = onDone) { Text(stringResource(R.string.nj_onb_skip), color = c.inkSoft) }
            }
            HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth()) { i ->
                val p = pages[i]
                val off = ((pager.currentPage - i) + pager.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                Column(
                    Modifier.fillMaxSize()
                        .graphicsLayer {
                            alpha = 1f - off * .6f
                            scaleX = 1f - off * .08f
                            scaleY = 1f - off * .08f
                        }
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                ) {
                    GlassIcon(p.icon, p.tint, size = 96.dp)
                    Text(
                        stringResource(p.title),
                        color = c.ink,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 25.sp,
                        lineHeight = 32.sp,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        stringResource(p.body),
                        color = c.inkSoft,
                        fontSize = 15.sp,
                        lineHeight = 23.sp,
                        textAlign = TextAlign.Center,
                    )
                    GlassCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            p.points.forEachIndexed { n, res ->
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                                    Box(
                                        Modifier.size(26.dp).clip(CircleShape).background(p.tint.c1),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text("${n + 1}", color = GlassPalette.Navy, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                    Text(stringResource(res), color = c.ink, fontSize = 14.5.sp, lineHeight = 22.sp, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center) {
                repeat(pages.size) { i ->
                    val sel = pager.currentPage == i
                    val w by animateDpAsState(if (sel) 26.dp else 8.dp, label = "dot")
                    val a by animateFloatAsState(if (sel) 1f else .35f, label = "dotA")
                    Box(
                        Modifier.padding(horizontal = 4.dp)
                            .height(8.dp)
                            .width(w)
                            .clip(CircleShape)
                            .background(GlassPalette.Gold.copy(alpha = a))
                    )
                }
            }
            val last = pager.currentPage == pages.lastIndex
            GlassPrimaryButton(
                text = stringResource(if (last) R.string.nj_onb_start else R.string.nj_onb_next),
                modifier = Modifier.fillMaxWidth(),
                tint = if (last) GlassTint.Gold else GlassTint.Navy,
            ) {
                if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
