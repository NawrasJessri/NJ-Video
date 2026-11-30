package com.junkfood.seal.ui.page.nj

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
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
import com.junkfood.seal.ui.component.NjAvatar

/** Erststart: Nutzungsbedingungen bestätigen (Häkchen + Schaltfläche). */
@Composable
fun NjConsentScreen(onAccept: () -> Unit) {
    var checked by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    GlassBackground(Modifier.blockTouches()) {
        val c = LocalGlassColors.current
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NjAvatar(size = 44.dp, modifier = Modifier.border(2.dp, GlassPalette.Gold, CircleShape))
                Column {
                    Text("NJ Video", color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                    Text(stringResource(R.string.nj_name), color = c.inkSoft, fontSize = 12.sp)
                }
            }
            GlassCard(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    GlassIcon(Icons.Outlined.VerifiedUser, GlassTint.Teal, size = 64.dp)
                    Text(stringResource(R.string.nj_consent_title), color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 21.sp)
                    listOf(R.string.nj_consent_1, R.string.nj_consent_2, R.string.nj_consent_3, R.string.nj_consent_4).forEach {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.padding(top = 7.dp).size(7.dp).clip(CircleShape).background(GlassPalette.Gold))
                            Text(stringResource(it), color = c.ink, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.weight(1f))
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.chip).clickable { checked = !checked }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            Modifier.size(26.dp).clip(RoundedCornerShape(8.dp))
                                .background(if (checked) GlassPalette.Teal else Color.Transparent)
                                .border(2.dp, if (checked) GlassPalette.Teal else c.inkSoft, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (checked) Icon(Icons.Outlined.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        Text(stringResource(R.string.nj_consent_check), color = c.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        Text(
                            stringResource(R.string.nj_terms_title), color = c.inkSoft, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                            textDecoration = TextDecoration.Underline,
                            modifier = Modifier.clickable { dialog = R.string.nj_terms_title to R.string.nj_disclaimer_text },
                        )
                        Text(
                            stringResource(R.string.nj_privacy_title), color = c.inkSoft, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                            textDecoration = TextDecoration.Underline,
                            modifier = Modifier.clickable { dialog = R.string.nj_privacy_title to R.string.nj_privacy_text },
                        )
                    }
                }
            }
            GlassPrimaryButton(
                stringResource(R.string.nj_consent_start),
                Modifier.fillMaxWidth().then(if (checked) Modifier else Modifier.background(Color.Transparent)),
                tint = if (checked) GlassTint.Gold else GlassTint.Slate,
            ) {
                if (checked) onAccept()
            }
            if (!checked)
                Text(
                    stringResource(R.string.nj_consent_tick_first), color = c.inkSoft, fontSize = 12.sp,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                )
        }
    }
    dialog?.let { (title, text) ->
        AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(stringResource(title)) },
            text = { Text(stringResource(text), modifier = Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.close)) } },
        )
    }
}
