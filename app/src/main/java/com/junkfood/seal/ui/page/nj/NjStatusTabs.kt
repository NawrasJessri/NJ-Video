package com.junkfood.seal.ui.page.nj

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.LocalGlassColors

/**
 * 3.4.1: Seite „Status“ – vier Mappen (WhatsApp · Facebook · Instagram · Gespeichert) als Glasleiste
 * mit gleitendem, leuchtendem Anzeiger in der Farbe der Plattform (vom Nutzer gewählter Entwurf „ج“).
 * Alle Zeichen sind Vektoren (Canvas/Icons) – auf jedem Bildschirm gestochen scharf.
 */
private val brand = listOf(Color(0xFF25C866), Color(0xFF1877F2), Color(0xFFE1306C), Color(0xFFE0A93A))
private val igColors = listOf(Color(0xFFFCAF45), Color(0xFFE1306C), Color(0xFF833AB4))

@Composable
fun NjStatusTabs(tab: Int, onTab: (Int) -> Unit) {
    val c = LocalGlassColors.current
    val labels = listOf(R.string.nj_status_wa, R.string.nj_tab_facebook, R.string.nj_tab_instagram, R.string.nj_status_saved)
    val color by animateColorAsState(brand[tab], label = "tabColor")
    BoxWithConstraints(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(if (c.isDark) Color.White.copy(alpha = .07f) else Color.White.copy(alpha = .55f))
            .border(1.dp, if (c.isDark) Color.White.copy(alpha = .14f) else GlassPalette.Navy.copy(alpha = .08f), RoundedCornerShape(24.dp))
            .padding(5.dp),
    ) {
        val seg = maxWidth / 4
        val x by animateDpAsState(seg * tab, spring(dampingRatio = .72f, stiffness = Spring.StiffnessMediumLow), label = "tabX")
        // gleitender Glas-Anzeiger (offset beachtet die Leserichtung → rechts beginnend auf Arabisch)
        Box(
            Modifier.offset(x = x).width(seg).height(60.dp).padding(horizontal = 1.dp)
                .shadow(14.dp, RoundedCornerShape(19.dp), ambientColor = color, spotColor = color)
                .clip(RoundedCornerShape(19.dp))
                .background(Brush.verticalGradient(listOf(color.copy(alpha = if (c.isDark) .50f else .30f), color.copy(alpha = if (c.isDark) .22f else .14f))))
                .background(if (c.isDark) Color.Transparent else Color.White.copy(alpha = .55f))
                .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .65f), color.copy(alpha = .45f))), RoundedCornerShape(19.dp)),
        )
        Row(Modifier.fillMaxWidth().height(60.dp)) {
            labels.forEachIndexed { i, res ->
                val sel = i == tab
                Column(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(19.dp))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onTab(i) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    NjBrandMark(i, 24.dp, muted = !sel)
                    Text(
                        stringResource(res), maxLines = 1, fontSize = 11.5.sp, textAlign = TextAlign.Center,
                        fontWeight = if (sel) FontWeight.Black else FontWeight.Bold,
                        color = if (sel) c.ink else c.inkSoft,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    Box(Modifier.padding(top = 2.dp).size(width = 16.dp, height = 3.dp).clip(CircleShape).background(if (sel) color else Color.Transparent))
                }
            }
        }
    }
}

/** Plattform-Zeichen als Vektor: 0 WhatsApp, 1 Facebook, 2 Instagram, 3 Gespeichert. */
@Composable
fun NjBrandMark(i: Int, size: Dp, muted: Boolean = false) {
    val a = if (muted) .62f else 1f
    when (i) {
        0 -> Box(Modifier.size(size).clip(CircleShape).background(brand[0].copy(alpha = a)), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.ChatBubbleOutline, null, tint = Color.White, modifier = Modifier.size(size * .58f))
        }
        1 -> Canvas(Modifier.size(size)) {
            drawCircle(brand[1].copy(alpha = a))
            val w = this.size.width
            // „f“ als Vektor: Stamm, Bogen oben, Querbalken
            val stroke = w * .13f
            val cx = w * .56f
            drawLine(Color.White, Offset(cx, w * .95f), Offset(cx, w * .42f), stroke)
            drawArc(Color.White, 180f, 90f, false, Offset(cx - stroke / 2, w * .2f), Size(w * .36f, w * .36f), style = Stroke(stroke))
            drawLine(Color.White, Offset(cx - w * .17f, w * .52f), Offset(cx + w * .17f, w * .52f), stroke * .9f)
        }
        2 -> Canvas(Modifier.size(size)) {
            val w = this.size.width
            drawRoundRect(Brush.linearGradient(igColors.map { it.copy(alpha = a) }, Offset(0f, w), Offset(w, 0f)), cornerRadius = CornerRadius(w * .3f))
            val s = w * .085f
            drawRoundRect(Color.White, Offset(w * .22f, w * .22f), Size(w * .56f, w * .56f), CornerRadius(w * .17f), style = Stroke(s))
            drawCircle(Color.White, w * .13f, Offset(w / 2, w / 2), style = Stroke(s))
            drawCircle(Color.White, w * .04f, Offset(w * .66f, w * .34f))
        }
        else -> Box(Modifier.size(size).clip(CircleShape).background(Brush.linearGradient(listOf(GlassPalette.Gold.copy(alpha = a), Color(0xFFD48A1C).copy(alpha = a)))), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Download, null, tint = GlassPalette.Navy, modifier = Modifier.size(size * .62f))
        }
    }
}

/** Mappe Facebook bzw. Instagram: drei Schritte + Knopf in Plattformfarbe, darunter das zuletzt Gespeicherte. */
@Composable
fun NjStorySitePanel(instagram: Boolean, hasItems: Boolean) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val btn = if (instagram) Brush.linearGradient(igColors) else Brush.linearGradient(listOf(Color(0xFF3B8DFF), Color(0xFF1659D6)))
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
            .background(if (c.isDark) Color.White.copy(alpha = .07f) else Color.White.copy(alpha = .6f))
            .border(1.dp, if (c.isDark) Color.White.copy(alpha = .14f) else GlassPalette.Navy.copy(alpha = .08f), RoundedCornerShape(26.dp))
            .padding(horizontal = 16.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        NjBrandMark(if (instagram) 2 else 1, 64.dp)
        Text(
            stringResource(if (instagram) R.string.nj_ig_intro_title else R.string.nj_fb_intro_title),
            color = c.ink, fontSize = 20.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp),
        )
        Text(stringResource(R.string.nj_fb_intro_sub), color = c.inkSoft, fontSize = 13.sp)
        Column(Modifier.fillMaxWidth().padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(R.string.nj_fb_step1, R.string.nj_fb_step2, R.string.nj_fb_step3).forEachIndexed { i, res ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.chip).padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.size(26.dp).clip(CircleShape).background(GlassPalette.Gold), contentAlignment = Alignment.Center) {
                        Text("${i + 1}", color = GlassPalette.Navy, fontWeight = FontWeight.Black, fontSize = 13.sp)
                    }
                    Text(stringResource(res), color = c.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
        Text(
            stringResource(if (instagram) R.string.nj_ig_open_btn else R.string.nj_fb_open_btn),
            color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 16.dp).fillMaxWidth()
                .shadow(10.dp, RoundedCornerShape(20.dp), spotColor = brand[if (instagram) 2 else 1])
                .clip(RoundedCornerShape(20.dp)).background(btn)
                .clickable { NjFbStoriesActivity.open(context, instagram = instagram) }.padding(vertical = 14.dp),
        )
        Text(stringResource(R.string.nj_fb_intro_lock), color = c.inkSoft, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
    }
    Text(
        stringResource(if (hasItems) R.string.nj_status_recent else R.string.nj_status_recent_none),
        color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp,
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp, start = 4.dp, end = 4.dp),
    )
}
