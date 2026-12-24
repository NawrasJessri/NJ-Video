package com.junkfood.seal.ui.page.nj

import androidx.compose.foundation.layout.widthIn

import androidx.compose.foundation.background
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mosque
import androidx.compose.material.icons.outlined.SurroundSound
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.NjAvatar
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassIcon
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassRow
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors

/** 4.3.0 – Einstellungen nach Entwurf „أ“: Profilkarte, Suche, 8 Bereiche mit Zustandszeile; jeder Bereich hat eine eigene Seite. */

/** Glaskarte als Gruppe für Zeilen. */
@Composable
fun NjSetCard(content: @Composable () -> Unit) {
    // 4.20.0 (Entwurf „أ“): Bereich als Schalter-Kacheln (zwei Spalten) – ohne Scrollen
    com.junkfood.seal.ui.glass.GlassTileGrid(Modifier.fillMaxWidth(), content = content)
}

/** Zeile eines Bereichs: farbiges Glas-Symbol, Titel, aktueller Zustand, Pfeil. */
@Composable
fun NjCatRow(icon: ImageVector, tint: GlassTint, title: Int, summary: String, onOpen: (Int) -> Unit) {
    val c = LocalGlassColors.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { onOpen(title) }.padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlassIcon(icon, tint, size = 36.dp)
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), color = c.ink, fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
            Text(summary, color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = c.inkSoft)
    }
}

/** Kopf einer Bereichsseite mit Zurück-Pfeil. */
@Composable
fun NjCatHeader(title: Int, onBack: () -> Unit) {
    val c = LocalGlassColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), tint = c.ink) }
        Text(stringResource(title), color = c.ink, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
    }
}

/** Profilkarte: Foto, eigener Name (änderbar), Version und Update-Zustand. */
@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
fun NjProfileCard(updateAvailable: Boolean, readyToInstall: Boolean = false, label: String? = null, slim: Boolean = false, onUpdate: (() -> Unit)? = null) {
    val c = LocalGlassColors.current
    var name by remember { mutableStateOf(NjGreeting.name()) }
    var ask by remember { mutableStateOf(false) }
    // 4.13.0: Update-Knopf in der Profilkarte (früher eigene Karte darunter) – weniger Scrollen
    GlassCard(Modifier.fillMaxWidth(), onClick = { ask = true }) {
        if (slim) {
            // 4.20.1 (Wunsch des Nutzers): unten als schlanke Leiste in einer Zeile ohne Foto – das Foto steht schon in „كلمة من نورس“ oben;
            // bei großer Schrift rutscht die Taste in die nächste Zeile (FlowRow) statt Wörter zu brechen
            val ver = com.junkfood.seal.BuildConfig.VERSION_NAME.substringBefore('-')
            androidx.compose.foundation.layout.FlowRow(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text("✏️ " + name.ifEmpty { stringResource(R.string.app_name) }, color = c.ink, fontSize = 14.5.sp, fontWeight = FontWeight.ExtraBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 120.dp).padding(end = 8.dp))
                Text(
                    if (updateAvailable) "v$ver · " + stringResource(R.string.nj_sum_update_avail) else "✨ $ver",
                    color = GlassPalette.Gold, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { NjBus.showWhatsNew.value = true }.padding(vertical = 2.dp),
                )
                if (onUpdate != null)
                    Text(
                        label ?: ("🔄 " + stringResource(if (readyToInstall) R.string.nj_upd_install_now else R.string.nj_upd_check_short)),
                        color = if (updateAvailable || readyToInstall) Color(0xFF13284A) else GlassPalette.Teal,
                        fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, textAlign = TextAlign.Center,
                        modifier = Modifier.clip(RoundedCornerShape(14.dp))
                            .background(if (updateAvailable || readyToInstall) GlassPalette.Gold else c.chip)
                            .clickable(onClick = onUpdate).padding(horizontal = 10.dp, vertical = 6.dp),
                    )
            }
        } else
        // 4.20.1 (Wunsch des Nutzers): unten als schlanke Leiste ohne Foto – das Foto steht schon in „كلمة من نورس“ oben
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NjAvatar(size = 44.dp, modifier = Modifier.border(2.dp, GlassPalette.Gold, CircleShape))
            Column(Modifier.weight(1f)) {
                Text("✏️ " + name.ifEmpty { stringResource(R.string.app_name) }, color = c.ink, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val ver = com.junkfood.seal.BuildConfig.VERSION_NAME.substringBefore('-')
                if (updateAvailable)
                    Text(
                        "v$ver · " + stringResource(R.string.nj_sum_update_avail),
                        color = GlassPalette.Gold, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold,
                    )
                else
                    // 4.16.0: Version als feiner Link „✨ ما الجديد في …“ → Seite „Was ist neu“ (ohne zusätzliche Zeile)
                    Text(
                        stringResource(R.string.nj_note_whats_new, ver),
                        color = GlassPalette.Gold, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 2,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { NjBus.showWhatsNew.value = true }.padding(vertical = 2.dp),
                    )
            }
            if (onUpdate != null)
                Text(
                    label ?: ("🔄 " + stringResource(if (readyToInstall) R.string.nj_upd_install_now else R.string.nj_upd_check_short)),
                    color = if (updateAvailable || readyToInstall) Color(0xFF13284A) else GlassPalette.Teal,
                    fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 2, textAlign = TextAlign.Center,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp))
                        .background(if (updateAvailable || readyToInstall) GlassPalette.Gold else c.chip)
                        .clickable(onClick = onUpdate).padding(horizontal = 10.dp, vertical = 7.dp),
                )
            else Text("✏️ " + stringResource(R.string.nj_edit_name), color = GlassPalette.Teal, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
    if (ask) NjNameDialog(onDismiss = { ask = false }) { name = NjGreeting.name(); ask = false }
}

/** Bereich „الصوت والموسيقى“: Klang, Equalizer, Videoton, Gebetszeit. */
@Composable
fun NjSoundRows() {
    var sound by remember { mutableStateOf(false) }
    var eq by remember { mutableStateOf(false) }
    var boost by remember { mutableStateOf(NjVideoBoost.enabled()) }
    var prayer by remember { mutableStateOf(NjPrayer.enabled()) }
    GlassRow(Icons.Outlined.SurroundSound, GlassTint.Teal, stringResource(R.string.nj_snd_title), subtitle = stringResource(R.string.nj_snd_sub)) { sound = true }
    GlassRow(Icons.Outlined.GraphicEq, GlassTint.Violet, stringResource(R.string.nj_eq), subtitle = stringResource(R.string.nj_eq_desc)) { eq = true }
    GlassRow(Icons.Outlined.VolumeUp, GlassTint.Gold, stringResource(R.string.nj_boost), subtitle = stringResource(R.string.nj_boost_desc), checked = boost) {
        boost = !boost
        NjVideoBoost.setEnabled(boost)
    }
    GlassRow(Icons.Outlined.Mosque, GlassTint.Green, stringResource(R.string.nj_prayer_duck), subtitle = stringResource(R.string.nj_prayer_duck_sub), checked = prayer) {
        prayer = !prayer
        NjPrayer.setEnabled(prayer)
    }
    if (sound) NjSoundSheet(onDismiss = { sound = false }, onOpenEq = { sound = false; eq = true })
    if (eq) NjEqSheet { eq = false }
}
