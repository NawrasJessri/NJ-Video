package com.junkfood.seal.ui.page.nj

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MovieFilter
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassIcon
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.ToastUtil
import java.io.File
import kotlinx.coroutines.flow.flowOf

/**
 * 4.3.0 – Startseite nach Entwurf „أ“ (Wunsch des Nutzers): Begrüßung → Link einfügen → Downloads → „أدواتك الذكية“ → „لك“.
 * Neue Funktionen kommen künftig als Kachel in [NjSmartTools], damit die Startseite nicht zerfällt.
 */

/** Abschnittsüberschrift der Startseite mit optionalem Link rechts („عرض الكل“). */
@Composable
fun NjHomeTitle(title: String, action: String? = null, onAction: () -> Unit = {}) {
    val c = LocalGlassColors.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = c.ink, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
        if (action != null)
            Row(
                Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onAction).padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(action, color = GlassPalette.Teal, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = GlassPalette.Teal, modifier = Modifier.size(18.dp))
            }
    }
}

/** Letzte Downloads, deren Datei noch existiert (neueste zuerst). */
internal fun njRecent(list: List<DownloadedVideoInfo>, n: Int): List<DownloadedVideoInfo> =
    list.sortedByDescending { it.id }.filter { runCatching { File(it.videoPath).exists() }.getOrDefault(false) }.take(n)

/** „Zuletzt geladen“: die letzten drei Downloads als Vorschaubilder mit Abspielen-Zeichen. */
@Composable
fun NjRecentStrip() {
    val c = LocalGlassColors.current
    val all by remember { runCatching { DatabaseUtil.getDownloadHistoryFlow() }.getOrDefault(flowOf(emptyList())) }.collectAsState(emptyList())
    val recent = remember(all) { njRecent(all, 3) }
    if (recent.isEmpty()) {
        Text("⬇ " + stringResource(R.string.nj_home_dl_empty), color = c.inkSoft, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 6.dp))
        return
    }
    GlassCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(9.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            recent.forEach { info ->
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { NjBus.playerItem.value = info.videoPath to info.videoTitle },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        NjGridThumb(info)
                        Box(
                            Modifier.size(28.dp).clip(CircleShape).background(Color.Black.copy(alpha = .45f)),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Outlined.PlayArrow, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
                    }
                    Text(
                        info.videoTitle, color = c.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 3.dp, vertical = 3.dp),
                    )
                }
            }
            repeat(3 - recent.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** Eine Kachel von „أدواتك الذكية“. */
data class NjSmartTile(val icon: ImageVector, val tint: GlassTint, val title: Int, val sub: Int, val onClick: () -> Unit)

/** Kacheln (3 pro Reihe). Neue Funktionen hier ergänzen. */
internal fun njSmartTiles(context: Context, onOpenRoute: (String) -> Unit, onMatch: () -> Unit, onStudio: () -> Unit) =
    listOf(
        NjSmartTile(Icons.Outlined.ChatBubbleOutline, GlassTint.Green, R.string.nj_tab_status, R.string.nj_tile_status_sub) { NjBus.openStatus.value = true },
        NjSmartTile(Icons.Outlined.MenuBook, GlassTint.Rose, R.string.nj_tile_stories, R.string.nj_tile_stories_sub) { NjFbStoriesActivity.open(context) },
        NjSmartTile(Icons.Outlined.AutoAwesome, GlassTint.Blue, R.string.nj_tile_match, R.string.nj_tile_match_sub, onMatch),
        NjSmartTile(Icons.Outlined.LibraryMusic, GlassTint.Gold, R.string.nj_tile_music, R.string.nj_tile_music_sub) { onOpenRoute(Route.NJ_LIBRARY) },
        NjSmartTile(Icons.Outlined.MovieFilter, GlassTint.Teal, R.string.nj_tile_studio, R.string.nj_tile_studio_sub, onStudio),
        NjSmartTile(Icons.Outlined.Lock, GlassTint.Violet, R.string.nj_vault, R.string.nj_tile_vault_sub) { onOpenRoute(Route.NJ_VAULT) },
    )

/** „أدواتك الذكية“ – Raster 3×2 statt der versteckten „Weitere Optionen“. */
@Composable
fun NjSmartTools(onOpenRoute: (String) -> Unit, onMatch: () -> Unit) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    var studio by remember { mutableStateOf(false) }
    val tiles = remember { njSmartTiles(context, onOpenRoute, onMatch) { studio = true } }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { t ->
                    GlassCard(Modifier.weight(1f), shape = RoundedCornerShape(22.dp), onClick = t.onClick) {
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            GlassIcon(t.icon, t.tint, size = 42.dp)
                            Text(
                                stringResource(t.title), color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                stringResource(t.sub), color = c.inkSoft, fontSize = 10.5.sp, lineHeight = 13.sp,
                                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    if (studio) NjStudioPicker { studio = false }
}

/** Studio: erst eine geladene Datei wählen, dann die bekannten Werkzeuge (MP3, Schneiden, Klingelton …). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NjStudioPicker(onDismiss: () -> Unit) {
    val c = LocalGlassColors.current
    val all by remember { runCatching { DatabaseUtil.getDownloadHistoryFlow() }.getOrDefault(flowOf(emptyList())) }.collectAsState(emptyList())
    val list = remember(all) { njRecent(all, 30) }
    var picked by remember { mutableStateOf<DownloadedVideoInfo?>(null) }
    picked?.let { info ->
        NjToolsSheet(info, onDismiss = onDismiss, onPlay = { NjBus.playerItem.value = info.videoPath to info.videoTitle })
        return
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.glassStrong, contentColor = c.ink) {
        Column(
            Modifier.padding(horizontal = 18.dp).padding(bottom = 18.dp).navigationBarsPadding().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassIcon(Icons.Outlined.MovieFilter, GlassTint.Teal)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.nj_tile_studio), fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                    Text(stringResource(R.string.nj_studio_pick), color = c.inkSoft, fontSize = 12.5.sp)
                }
            }
            if (list.isEmpty()) Text(stringResource(R.string.nj_home_dl_empty), color = c.inkSoft, fontSize = 14.sp, modifier = Modifier.padding(vertical = 18.dp))
            list.forEach { info ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.chip).clickable { picked = info }.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NjThumb(info, Modifier.size(width = 72.dp, height = 46.dp))
                    Column(Modifier.weight(1f)) {
                        Text(info.videoTitle, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (isAudioFile(info.videoPath)) "🎵 " + stringResource(R.string.nj_audio) else "🎬 " + stringResource(R.string.nj_video),
                            color = c.inkSoft, fontSize = 12.sp,
                        )
                    }
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = c.inkSoft)
                }
            }
        }
    }
}

/** „طابِق ونزّل“: kopierten Musik-Link übernehmen, sonst kurz erklären. */
internal fun njMatchFromClipboard(clip: String?, onLink: (String) -> Unit, context: Context) {
    val url = com.junkfood.seal.util.findURLsFromString(clip.orEmpty(), firstMatchOnly = true).firstOrNull()
    if (url != null && NjMatch.isMatchLink(url)) onLink(url)
    else ToastUtil.makeToast(context.getString(R.string.nj_tile_match_hint))
}

/** Rahmen für „لك“ (Lied des Tages, Wochenrückblick, Willkommen zurück). */
@Composable
internal fun NjForYouTitle() = NjHomeTitle(stringResource(R.string.nj_for_you))


/** 4.5.0: vier Abkürzungen auf der Startseite (Signature Edition) – alle weiteren im Tab „الأدوات“. */
@Composable
fun NjHomeShortcuts(onOpenRoute: (String) -> Unit) {
    val context = LocalContext.current
    var studio by remember { mutableStateOf(false) }
    val tiles =
        remember {
            listOf(
                NjSmartTile(Icons.Outlined.ChatBubbleOutline, GlassTint.Green, R.string.nj_tab_status, R.string.nj_tile_status_sub) { onOpenRoute(Route.NJ_STATUS) },
                NjSmartTile(Icons.Outlined.MenuBook, GlassTint.Violet, R.string.nj_tile_stories, R.string.nj_tile_stories_sub) { NjFbStoriesActivity.open(context) },
                NjSmartTile(Icons.Outlined.MovieFilter, GlassTint.Gold, R.string.nj_tile_studio, R.string.nj_tile_studio_sub) { studio = true },
                NjSmartTile(Icons.Outlined.Lock, GlassTint.Navy, R.string.nj_vault_short, R.string.nj_tile_vault_sub) { onOpenRoute(Route.NJ_VAULT) },
            )
        }
    NjTileGrid(tiles, columns = 4)
    if (studio) NjStudioPicker { studio = false }
}
