package com.junkfood.seal.ui.page.nj

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.NjAvatar
import com.junkfood.seal.ui.glass.GlassBackground
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassIcon
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassPrimaryButton
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.ui.glass.blockTouches

/**
 * „Was ist neu“: erscheint nach einem Update einmal als ganze Glas-Seite – mit den Höhepunkten der Version
 * (`nj_whats_new_highlights`: je Zeile „Emoji|Titel|Beschreibung“), der vollständigen Liste und dem Gruß des Entwicklers.
 */
@Composable
fun NjWhatsNewDialog(version: String, onTry: (() -> Unit)? = null, onDismiss: () -> Unit) {
    val highlights =
        stringResource(R.string.nj_whats_new_highlights).split('\n').mapNotNull { line ->
            line.split('|').takeIf { it.size == 3 }?.let { Triple(it[0].trim(), it[1].trim(), it[2].trim()) }
        }
    GlassBackground(Modifier.blockTouches()) {
        val c = LocalGlassColors.current
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GlassIcon(Icons.Outlined.AutoAwesome, GlassTint.Gold, size = 64.dp)
            Text(
                stringResource(R.string.nj_whats_new_title, version),
                color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 25.sp, textAlign = TextAlign.Center,
            )
            Text(stringResource(R.string.nj_whats_new_sub), color = c.inkSoft, fontSize = 14.sp, textAlign = TextAlign.Center)

            highlights.forEach { (emoji, title, desc) ->
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(
                            Modifier.size(58.dp).clip(RoundedCornerShape(18.dp)).background(c.chip),
                            contentAlignment = Alignment.Center,
                        ) { Text(emoji, fontSize = 30.sp) }
                        Column(Modifier.weight(1f)) {
                            Text(title, color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, lineHeight = 23.sp)
                            Text(desc, color = c.inkSoft, fontSize = 13.5.sp, lineHeight = 20.sp)
                        }
                    }
                }
            }

            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.nj_whats_new_all), color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    Text(stringResource(R.string.nj_whats_new_body), color = c.ink, fontSize = 14.sp, lineHeight = 23.sp)
                }
            }

            // 3.4.0: Dank bei großen Versionen (x.y.0)
            if (version.substringBefore('-').split('.').getOrNull(2) == "0")
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                        .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(GlassPalette.Gold.copy(alpha = .28f), GlassPalette.Teal.copy(alpha = .18f))))
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("💛", fontSize = 30.sp)
                    Text(stringResource(R.string.nj_thanks_title), color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, textAlign = TextAlign.Center)
                    Text(stringResource(R.string.nj_thanks_body), color = c.ink, fontSize = 14.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
                }

            // Gruß des Entwicklers
            Column(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                NjAvatar(size = 76.dp, modifier = Modifier.border(3.dp, GlassPalette.Gold, CircleShape))
                Text(stringResource(R.string.nj_whats_new_greeting), color = c.inkSoft, fontSize = 15.sp, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center)
                Text(stringResource(R.string.nj_name), color = c.ink, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
            }

            if (onTry != null)
                GlassPrimaryButton(stringResource(R.string.nj_whats_new_try), Modifier.fillMaxWidth(), tint = GlassTint.Green) { onTry() }
            GlassPrimaryButton(stringResource(R.string.nj_whats_new_ok), Modifier.fillMaxWidth(), tint = GlassTint.Gold) { onDismiss() }
        }
    }
}
