package com.junkfood.seal.ui.page.nj

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.SurroundSound
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassPrimaryButton
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.ToastUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

@Composable
private fun SoundSwitch(title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalGlassColors.current
    Row(Modifier.fillMaxWidth().clickable { onChange(!on) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = c.inkSoft, fontSize = 12.5.sp)
        }
        Switch(on, onChange, colors = SwitchDefaults.colors(checkedTrackColor = GlassPalette.Teal, checkedThumbColor = Color.White))
    }
}

/** Entwurf 3: Lautheit vorher/nachher als Säulen (gemessene Werte der aktuellen Datei, sonst Beispiel). */
@Composable
private fun LoudnessMeter(lufs: Float?, on: Boolean) {
    val c = LocalGlassColors.current
    val before = listOf(.3f, .95f, .45f, .8f, .25f)
    val shownBefore = if (lufs != null) listOf(((lufs + 30f) / 24f).coerceIn(.1f, 1f)) + before.drop(1) else before
    val after = if (on) List(5) { .6f + (it % 2) * .03f } else shownBefore
    Row(Modifier.fillMaxWidth().height(64.dp).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
        (shownBefore + after).forEachIndexed { i, h ->
            Box(
                Modifier.weight(1f).fillMaxHeight(h).clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                    .background(if (i >= 5 && on) GlassPalette.Teal else c.inkSoft.copy(alpha = .3f))
            )
        }
    }
}

/** „Verbesserter Ton“ + „Übergänge“ (Entwürfe 3 und 4). */
@Composable
fun NjSoundSheet(onDismiss: () -> Unit, onOpenEq: () -> Unit) {
    val c = LocalGlassColors.current
    val context = LocalContext.current
    val norm by NjSound.normalize.collectAsState()
    val spatial by NjSound.spatial.collectAsState()
    val night by NjSound.night.collectAsState()
    val mode by NjSound.mode.collectAsState()
    val lufs by NjSound.currentLufs.collectAsState()
    val gapless by NjSound.gapless.collectAsState()
    val smart by NjSound.smartFade.collectAsState()
    val fade by NjFade.seconds.collectAsState()
    val dolby = remember { NjSound.systemSpatializer(context) }
    GlassSheet(onDismiss) {
        SheetHeader(Icons.Outlined.SurroundSound, GlassTint.Teal, stringResource(R.string.nj_snd_title), stringResource(R.string.nj_snd_sub))
        LoudnessMeter(lufs, norm)
        SoundSwitch(stringResource(R.string.nj_snd_norm), stringResource(R.string.nj_snd_norm_sub), norm) { NjSound.setNormalize(it) }
        SoundSwitch(
            stringResource(R.string.nj_snd_spatial),
            stringResource(if (dolby) R.string.nj_snd_spatial_sys else R.string.nj_snd_spatial_sub),
            spatial,
        ) { NjSound.setSpatial(it) }
        SoundSwitch(stringResource(R.string.nj_snd_night), stringResource(R.string.nj_snd_night_sub), night) { NjSound.setNight(it) }
        Text(stringResource(R.string.nj_snd_mode), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.chip).padding(3.dp)) {
            listOf(
                NjSound.Mode.Normal to R.string.nj_snd_m_normal,
                NjSound.Mode.Clear to R.string.nj_snd_m_clear,
                NjSound.Mode.Bass to R.string.nj_snd_m_bass,
                NjSound.Mode.Cinema to R.string.nj_snd_m_cinema,
            ).forEach { (m, label) ->
                val sel = m == mode
                Text(
                    stringResource(label),
                    color = if (sel) Color(0xFF2A1A00) else c.ink,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(11.dp))
                        .background(if (sel) Brush.verticalGradient(listOf(Color(0xFFFFD774), Color(0xFFE9A93A))) else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)))
                        .clickable { NjSound.setMode(m) }.padding(vertical = 8.dp),
                )
            }
        }
        Text(
            "🎚️ " + stringResource(R.string.nj_snd_eq_more),
            color = c.ink,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.chip).clickable(onClick = onOpenEq).padding(12.dp),
        )
        // Entwurf 4: Übergänge
        SheetHeader(Icons.Outlined.GraphicEq, if (fade > 0) GlassTint.Teal else GlassTint.Violet, stringResource(R.string.nj_snd_trans), null)
        SoundSwitch(stringResource(R.string.nj_snd_gapless), stringResource(R.string.nj_snd_gapless_sub), gapless) { NjSound.setGapless(it) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.nj_snd_mix), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(
                if (fade == 0) stringResource(R.string.nj_off) else stringResource(R.string.nj_seconds_short, fade),
                color = GlassPalette.Teal, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp,
            )
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Slider(
                value = fade.toFloat(),
                onValueChange = { NjFade.set(it.toInt()) },
                valueRange = 0f..NjFade.MAX.toFloat(),
                steps = NjFade.MAX - 1,
                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = GlassPalette.Gold, inactiveTrackColor = c.inkSoft.copy(alpha = .3f)),
            )
        }
        SoundSwitch(stringResource(R.string.nj_snd_smart), stringResource(R.string.nj_snd_smart_sub), smart) { NjSound.setSmartFade(it) }
        // 4.2.0: zur Gebetszeit leiser (freiwillig)
        var prayer by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(NjPrayer.enabled()) }
        val pt = androidx.compose.runtime.remember { runCatching { NjPrayer.times() }.getOrDefault(emptyList()) }
        SoundSwitch(
            "🕌 " + stringResource(R.string.nj_prayer_duck),
            stringResource(R.string.nj_prayer_duck_sub) + if (pt.size == 5) "\n" + pt.joinToString(" · ") { NjPrayer.format(it) } else "",
            prayer,
        ) {
            prayer = it
            NjPrayer.setEnabled(it)
        }
    }
}

/** Entwurf 2: „Radio aus diesem Lied“ – lädt den Mix, zeigt die nächsten Titel, alles laden. */
@Composable
fun NjRadioSheet(seed: NjTrack, onDismiss: () -> Unit) {
    val c = LocalGlassColors.current
    val context = LocalContext.current
    val downloader: DownloaderV2 = koinInject()
    var list by remember(seed.path) { mutableStateOf<List<NjTrack>?>(null) }
    var failed by remember(seed.path) { mutableStateOf(false) }
    var started by remember(seed.path) { mutableStateOf(false) }
    LaunchedEffect(seed.path) {
        val r = withContext(Dispatchers.IO) { runCatching { NjRadio.build(seed) }.getOrDefault(emptyList()) }
        if (r.isEmpty()) failed = true
        else {
            list = r
            NjMusic.setUpNext(context, r)
            started = true
        }
    }
    GlassSheet(onDismiss) {
        SheetHeader(Icons.Outlined.Radio, GlassTint.Teal, stringResource(R.string.nj_radio_title), seed.title)
        val l = list
        when {
            failed -> Text(stringResource(R.string.nj_radio_failed), color = c.inkSoft, fontSize = 14.sp)
            l == null ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = GlassPalette.Gold)
                    Text(stringResource(R.string.nj_radio_loading), color = c.inkSoft, fontSize = 13.sp)
                }
            else -> {
                Text(stringResource(R.string.nj_radio_next, l.size), color = c.ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.glass).padding(8.dp)) {
                    l.take(8).forEachIndexed { i, t ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .clickable { NjMusic.play(context, l, i) }
                                .padding(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("${i + 1}", color = c.inkSoft, fontSize = 13.sp, modifier = Modifier.width(22.dp))
                            Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(GlassTint.Violet.c2)) {
                                AsyncImageImpl(model = t.cover, contentDescription = null, modifier = Modifier.size(40.dp), contentScale = ContentScale.Crop)
                            }
                            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                Text(t.title, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(t.artist, color = c.inkSoft, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassPrimaryButton("🔀  " + stringResource(R.string.nj_radio_shuffle), Modifier.weight(1f), tint = GlassTint.Violet) {
                        val s = l.shuffled()
                        list = s
                        NjMusic.setUpNext(context, s)
                    }
                    GlassPrimaryButton("⬇  " + stringResource(R.string.nj_radio_download), Modifier.weight(1f), tint = GlassTint.Gold) {
                        val name = context.getString(R.string.nj_radio_list_name, seed.title)
                        val pl = NjPlaylists.create(name)
                        l.forEachIndexed { i, t -> NjAutoList.download(downloader, t, folder = name, number = i + 1, playlistId = pl.id) }
                        ToastUtil.makeToast(context.getString(R.string.nj_match_queued, l.size))
                        onDismiss()
                    }
                }
                if (started) Text(stringResource(R.string.nj_radio_note), color = c.inkSoft, fontSize = 12.sp)
            }
        }
    }
}

/** „Anhören“ für einen Link (Suche, Abgleich, Link-Karte): Stream starten, Mini-Player zeigt „Laden“. */
fun njListen(context: android.content.Context, pageUrl: String, title: String, artist: String = "", cover: String = "") {
    val t = NjStream.track(pageUrl, title.ifBlank { pageUrl }, artist, cover)
    NjMusic.play(context, listOf(t), 0)
    ToastUtil.makeToast(context.getString(R.string.nj_listen_started))
}
