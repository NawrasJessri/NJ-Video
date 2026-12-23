package com.junkfood.seal.ui.page.nj

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.fillMaxSize
import com.junkfood.seal.ui.glass.LocalGlassColors

/**
 * 4.5.0 „NJ Signature Edition“ – Tab „الأدوات“ (Vorschlag aus ChatGPT, vom Nutzer gewählt):
 * alles, was über das reine Laden hinausgeht, nach Zweck gruppiert. Die Status-Seite bleibt eigene Route (Widget/Benachrichtigung).
 */
@Composable
fun NjToolsPage(bottomPadding: Dp, onOpenRoute: (String) -> Unit) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val clipboard = LocalClipboardManager.current
    var studio by remember { mutableStateOf(false) }
    var waChat by remember { mutableStateOf(false) }
    val save =
        listOf(
            NjSmartTile(Icons.Outlined.ChatBubbleOutline, GlassTint.Green, R.string.nj_tab_status, R.string.nj_tile_status_sub) { onOpenRoute(Route.NJ_STATUS) },
            NjSmartTile(Icons.Outlined.MenuBook, GlassTint.Blue, R.string.nj_tile_stories, R.string.nj_tools_fb_sub) { NjFbStoriesActivity.open(context) },
            NjSmartTile(Icons.Outlined.PhotoCamera, GlassTint.Rose, R.string.nj_ig_title, R.string.nj_tools_ig_sub) { NjFbStoriesActivity.open(context, instagram = true) },
            NjSmartTile(Icons.Outlined.AutoAwesome, GlassTint.Violet, R.string.nj_tile_match, R.string.nj_tile_match_sub) {
                njMatchFromClipboard(runCatching { clipboard.getText()?.text }.getOrNull(), { NjBus.sharedUrl.value = it }, context)
            },
            // 4.11.0: WhatsApp-Chat ohne die Nummer zu speichern
            NjSmartTile(Icons.Outlined.Phone, GlassTint.Teal, R.string.nj_wachat_tile, R.string.nj_wachat_sub) { waChat = true },
            NjSmartTile(Icons.Outlined.Public, GlassTint.Blue, R.string.nj_browser, R.string.nj_browser_sub) { NjWebActivity.openHome(context) },
        )
    val make =
        listOf(
            NjSmartTile(Icons.Outlined.MovieFilter, GlassTint.Gold, R.string.nj_tile_studio, R.string.nj_tile_studio_sub) { studio = true },
            NjSmartTile(Icons.Outlined.LibraryMusic, GlassTint.Teal, R.string.nj_tile_music, R.string.nj_tile_music_sub) { onOpenRoute(Route.NJ_LIBRARY) },
        )
    val keep =
        listOf(
            NjSmartTile(Icons.Outlined.Lock, GlassTint.Navy, R.string.nj_vault, R.string.nj_tile_vault_sub) { onOpenRoute(Route.NJ_VAULT) },
            NjSmartTile(Icons.Outlined.Star, GlassTint.Gold, R.string.nj_tab_favorites, R.string.nj_tools_fav_sub) { onOpenRoute(Route.NJ_FAVORITES) },
            NjSmartTile(Icons.Outlined.CleaningServices, GlassTint.Green, R.string.nj_clean, R.string.nj_tools_clean_sub) { onOpenRoute(Route.NJ_CLEAN) },
            NjSmartTile(Icons.Outlined.Storage, GlassTint.Slate, R.string.nj_storage, R.string.nj_tools_storage_sub) { onOpenRoute(Route.NJ_STORAGE) },
        )
    Column(
        Modifier.fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(top = 10.dp, bottom = bottomPadding + 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 4.13.0 (weniger Scrollen): 4 Kacheln pro Reihe ohne Unterzeile, kompakter Kopf
        // 4.14.1: Kopf ohne Unterzeile, kleinere Abschnittstitel – alles auf einen Bildschirm (Wunsch des Nutzers)
        Text(stringResource(R.string.nj_tab_tools), color = c.ink, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 4.dp))
        NjPillTitle(stringResource(R.string.nj_tools_save))
        NjToolPills(save)
        NjPillTitle(stringResource(R.string.nj_tools_make))
        NjToolPills(make)
        NjPillTitle(stringResource(R.string.nj_tools_keep))
        NjToolPills(keep)
    }
    if (studio) NjStudioPicker { studio = false }
    if (waChat) NjWaChatDialog { waChat = false }
}

/** Kacheln im Raster (Standard 3 pro Reihe) – gemeinsam für Startseite und Werkzeuge.
 *  4.13.1: Spaltenzahl richtet sich nach der echten Breite (Anzeigegröße/Schrift des Geräts),
 *  Namen werden gemessen und verkleinert, damit kein Wort mitten im Wort umbricht („موسيقا/ي“),
 *  alle Kacheln einer Reihe sind gleich hoch. */
@Composable
fun NjTileGrid(tiles: List<NjSmartTile>, columns: Int = 3, onLongClick: (() -> Unit)? = null, showSub: Boolean = columns <= 3) {
    val c = LocalGlassColors.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val titles = tiles.map { stringResource(it.title) }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 10.dp
        val minTile = (if (showSub) 96.dp else 70.dp) * density.fontScale.coerceAtLeast(1f)
        val cols = ((maxWidth + gap) / (minTile + gap)).toInt().coerceIn(2, columns.coerceAtLeast(2))
        val inner = (maxWidth - gap * (cols - 1)) / cols - 12.dp
        val base = if (showSub) 13f else 12f
        // Längstes Wort aller Namen muss in eine Zeile passen – gemeinsame Größe für ein ruhiges Raster
        val size = remember(titles, inner, cols, density) {
            val avail = with(density) { inner.toPx() }
            var s = base
            val words = titles.flatMap { it.split(' ') }.filter { it.isNotBlank() }
            while (s > 9f && words.any {
                    measurer.measure(it, androidx.compose.ui.text.TextStyle(fontSize = s.sp, fontWeight = FontWeight.ExtraBold), softWrap = false).size.width > avail
                }) s -= 0.5f
            s
        }
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            tiles.chunked(cols).forEach { row ->
                Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { t ->
                        GlassCard(Modifier.weight(1f).fillMaxHeight(), shape = RoundedCornerShape(22.dp), onClick = t.onClick, onLongClick = onLongClick) {
                            Column(
                                Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = if (showSub) 12.dp else 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                GlassIcon(t.icon, t.tint, size = if (showSub) 42.dp else 36.dp)
                                Text(
                                    stringResource(t.title), color = c.ink, fontSize = size.sp, fontWeight = FontWeight.ExtraBold,
                                    lineHeight = (size + 2.5f).sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                )
                                if (showSub)
                                    Text(
                                        stringResource(t.sub), color = c.inkSoft, fontSize = 10.5.sp, lineHeight = 13.sp,
                                        textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    )
                            }
                        }
                    }
                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/**
 * 4.14.0 – Werkzeuge als Glas-Leisten in zwei Spalten (Symbol neben dem Namen) statt Kacheln:
 * auf Geräten mit großer Anzeige blieben im 3er-Raster leere Plätze („3 + 2“, „3 + 1“) und es musste gescrollt werden.
 * Bei ungerader Anzahl steht die erste (wichtigste) Leiste über die ganze Breite – mit Unterzeile –, so bleibt nie ein Loch.
 */
@Composable
fun NjToolPills(tiles: List<NjSmartTile>) {
    val gap = 8.dp
    val density = androidx.compose.ui.platform.LocalDensity.current
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val titles = tiles.map { stringResource(it.title) }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Kein Wort darf mitten im Wort brechen – längstes Wort messen, Schrift gemeinsam verkleinern (auf dem Gerät gemessen)
        val icon = if (density.fontScale > 1.15f) 28.dp else 32.dp
        val inner = (maxWidth - gap) / 2 - 20.dp - icon - 8.dp - 14.dp
        val size = remember(titles, inner, density) {
            val avail = with(density) { inner.toPx() }
            val words = titles.flatMap { it.split(' ') }.filter { it.isNotBlank() }
            var f = 13.5f
            // gemessen + Sicherheitsschätzung (0,6 em je Zeichen) – falls die Messung arabischer Schrift zu klein ausfällt
            fun w(word: String, sz: Float) = maxOf(
                measurer.measure(word, androidx.compose.ui.text.TextStyle(fontSize = sz.sp, fontWeight = FontWeight.ExtraBold), softWrap = false).size.width.toFloat(),
                with(density) { (sz * 0.66f * word.length).sp.toPx() },
            )
            while (f > 9f && words.any { w(it, f) > avail }) f -= 0.5f
            f
        }
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            val rest = if (tiles.size % 2 == 1) {
                NjToolPill(tiles.first(), Modifier.fillMaxWidth(), size, icon, wide = true)
                tiles.drop(1)
            } else tiles
            rest.chunked(2).forEach { row ->
                Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { NjToolPill(it, Modifier.weight(1f).fillMaxHeight(), size, icon) }
                }
            }
        }
    }
}

/** Kleiner Abschnittstitel über einem Leisten-Raster. */
@Composable
fun NjPillTitle(text: String) {
    Text(text, color = LocalGlassColors.current.ink, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.dp))
}

@Composable
private fun NjToolPill(t: NjSmartTile, modifier: Modifier, size: Float, icon: Dp, wide: Boolean = false) {
    val c = LocalGlassColors.current
    GlassCard(modifier.heightIn(min = 48.dp), shape = RoundedCornerShape(18.dp), onClick = t.onClick) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassIcon(t.icon, t.tint, size = icon)
            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                Text(
                    stringResource(t.title), color = c.ink, fontSize = size.sp, fontWeight = FontWeight.ExtraBold,
                    lineHeight = (size + 3.5f).sp, maxLines = 3, overflow = TextOverflow.Ellipsis,
                )
                if (wide)
                    Text(stringResource(t.sub), color = c.inkSoft, fontSize = 11.5.sp, lineHeight = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
