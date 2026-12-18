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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Phone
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
    // 4.13.0: 4 Kacheln pro Reihe; bei großer Schrift 3 (sonst brechen Wörter mitten im Wort um)
    val cols = if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.15f) 3 else 4
    Column(
        Modifier.fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(top = 10.dp, bottom = bottomPadding + 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 4.13.0 (weniger Scrollen): 4 Kacheln pro Reihe ohne Unterzeile, kompakter Kopf
        Column(Modifier.padding(horizontal = 4.dp)) {
            Text(stringResource(R.string.nj_tab_tools), color = c.ink, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Text(stringResource(R.string.nj_tools_sub), color = c.inkSoft, fontSize = 13.sp, maxLines = 2)
        }
        NjHomeTitle(stringResource(R.string.nj_tools_save))
        NjTileGrid(save, columns = cols, showSub = false)
        NjHomeTitle(stringResource(R.string.nj_tools_make))
        NjTileGrid(make, columns = cols, showSub = false)
        NjHomeTitle(stringResource(R.string.nj_tools_keep))
        NjTileGrid(keep, columns = cols, showSub = false)
    }
    if (studio) NjStudioPicker { studio = false }
    if (waChat) NjWaChatDialog { waChat = false }
}

/** Kacheln im Raster (Standard 3 pro Reihe) – gemeinsam für Startseite und Werkzeuge. */
@Composable
fun NjTileGrid(tiles: List<NjSmartTile>, columns: Int = 3, onLongClick: (() -> Unit)? = null, showSub: Boolean = columns <= 3) {
    val c = LocalGlassColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { t ->
                    GlassCard(Modifier.weight(1f), shape = RoundedCornerShape(22.dp), onClick = t.onClick, onLongClick = onLongClick) {
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = if (showSub) 12.dp else 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            GlassIcon(t.icon, t.tint, size = if (showSub) 42.dp else 36.dp)
                            // 4.6.0: Schrift passt sich an, statt den Namen abzuschneiden („الاستو…“)
                            // 4.13.0: Name darf zwei Zeilen haben (normaler Umbruch) – nie still abgeschnitten („قصص“ statt „قصص إنستغرام“)
                            if (showSub) NjAutoText(stringResource(t.title), c.ink, 13.sp, textAlign = TextAlign.Center, minSize = 8.sp, fallbackLines = 2)
                            else Text(
                                stringResource(t.title), color = c.ink, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 14.sp,
                                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                            if (showSub)
                                Text(
                                    stringResource(t.sub), color = c.inkSoft, fontSize = 10.5.sp, lineHeight = 13.sp,
                                    textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                )
                        }
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
