package com.junkfood.seal.ui.page.nj

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.ui.glass.GlassIcon
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.DatabaseUtil

private enum class KidsSection(val tint: GlassTint, val icon: ImageVector, val label: Int) {
    Movies(GlassTint.Blue, Icons.Outlined.Movie, R.string.nj_kids_movies),
    Songs(GlassTint.Gold, Icons.Outlined.MusicNote, R.string.nj_kids_songs),
    Favorites(GlassTint.Rose, Icons.Outlined.Star, R.string.nj_tab_favorites),
    New(GlassTint.Green, Icons.Outlined.NewReleases, R.string.nj_kids_new),
}

/**
 * Kindermodus: vier große Tasten, keine Einstellungen. Verlassen nur durch langes Drücken auf das
 * Schloss und Eingabe der PIN.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NjKidsPage(onPlay: (DownloadedVideoInfo) -> Unit, onExit: () -> Unit) {
    val c = LocalGlassColors.current
    val all by DatabaseUtil.getDownloadHistoryFlow().collectAsState(initial = emptyList())
    val favs by NjFavorites.lists.collectAsState()
    var section by rememberSaveable { mutableStateOf<KidsSection?>(null) }
    var askPin by remember { mutableStateOf(false) }

    BackHandler(enabled = section != null) { section = null }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (section != null)
                Box(Modifier.clip(RoundedCornerShape(16.dp)).clickable { section = null }) {
                    GlassIcon(Icons.AutoMirrored.Outlined.ArrowBack, GlassTint.Slate, size = 52.dp)
                }
            else GlassIcon(Icons.Outlined.Star, GlassTint.Green, size = 52.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    section?.let { stringResource(it.label) } ?: stringResource(R.string.nj_kids_title),
                    color = c.ink,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            Box(
                Modifier.clip(RoundedCornerShape(14.dp))
                    .combinedClickable(onClick = {}, onLongClick = { askPin = true })
                    .padding(6.dp)
            ) {
                Icon(Icons.Outlined.Lock, stringResource(R.string.nj_kids_exit_hint), tint = c.inkSoft, modifier = Modifier.size(26.dp))
            }
        }

        AnimatedContent(
            targetState = section,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            modifier = Modifier.weight(1f),
            label = "kids",
        ) { sec ->
            if (sec == null) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    listOf(
                            KidsSection.Movies to KidsSection.Songs,
                            KidsSection.Favorites to KidsSection.New,
                        )
                        .forEach { (a, b) ->
                            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                KidsButton(a, Modifier.weight(1f)) { section = a }
                                KidsButton(b, Modifier.weight(1f)) { section = b }
                            }
                        }
                }
            } else {
                val favIds = favs.values.flatten().toSet()
                val list =
                    when (sec) {
                        KidsSection.Movies -> all.filter { !it.isAudio() }
                        KidsSection.Songs -> all.filter { it.isAudio() }
                        KidsSection.Favorites -> all.filter { it.id in favIds }
                        KidsSection.New -> all.takeLast(12)
                    }.reversed()
                if (list.isEmpty())
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.nj_kids_empty), color = c.inkSoft, fontSize = 20.sp, textAlign = TextAlign.Center)
                    }
                else
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(list, key = { it.id }) { info -> KidsTile(info, sec.tint) { onPlay(info) } }
                    }
            }
        }
        if (section == null)
            Text(
                stringResource(R.string.nj_kids_exit_hint),
                color = c.inkSoft,
                fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
    }

    if (askPin)
        NjCheckPinDialog(onDismiss = { askPin = false }) {
            askPin = false
            onExit()
        }
}

@Composable
private fun KidsButton(sec: KidsSection, modifier: Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .92f else 1f, label = "kb")
    val shape = RoundedCornerShape(32.dp)
    Column(
        modifier
            .fillMaxSize()
            .scale(scale)
            .shadow(14.dp, shape, ambientColor = sec.tint.c2, spotColor = sec.tint.c2)
            .clip(shape)
            .background(Brush.linearGradient(listOf(sec.tint.c1, sec.tint.c2)))
            .border(1.dp, Color.White.copy(alpha = .45f), shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(84.dp).clip(RoundedCornerShape(26.dp)).background(Color.White.copy(alpha = .22f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(sec.icon, null, tint = Color.White, modifier = Modifier.size(48.dp))
        }
        Text(
            stringResource(sec.label),
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}

@Composable
private fun KidsTile(info: DownloadedVideoInfo, tint: GlassTint, onClick: () -> Unit) {
    val c = LocalGlassColors.current
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.clip(shape).background(c.glass).border(1.dp, c.stroke, shape).clickable(onClick = onClick).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier.fillMaxWidth()
                .aspectRatio(16f / 10f)
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(tint.c1, tint.c2))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (info.isAudio()) Icons.Outlined.MusicNote else Icons.Outlined.Movie, null, tint = Color.White, modifier = Modifier.size(40.dp))
            if (info.thumbnailUrl.startsWith("http"))
                AsyncImageImpl(info.thumbnailUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Text(info.videoTitle, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Bildschirm „Zeit ist um“: weiter nur mit PIN (setzt den Zeitraum neu). */
@Composable
fun NjKidsTimeUp(onContinue: () -> Unit, onExit: () -> Unit) {
    val c = LocalGlassColors.current
    var askPin by remember { mutableStateOf<String?>(null) }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
    ) {
        GlassIcon(Icons.Outlined.Bedtime, GlassTint.Violet, size = 110.dp)
        Text(stringResource(R.string.nj_kids_time_up), color = c.ink, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
        Text(stringResource(R.string.nj_kids_time_up_desc), color = c.inkSoft, fontSize = 17.sp, textAlign = TextAlign.Center)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.clip(RoundedCornerShape(18.dp)).background(c.chip).combinedClickableCompat { askPin = "more" }.padding(horizontal = 18.dp, vertical = 12.dp)
            ) { Text(stringResource(R.string.nj_kids_more_time), color = c.ink, fontWeight = FontWeight.Bold) }
            Box(
                Modifier.clip(RoundedCornerShape(18.dp)).background(c.chip).combinedClickableCompat { askPin = "exit" }.padding(horizontal = 18.dp, vertical = 12.dp)
            ) { Text(stringResource(R.string.nj_kids_exit), color = c.ink, fontWeight = FontWeight.Bold) }
        }
    }
    askPin?.let { action ->
        NjCheckPinDialog(onDismiss = { askPin = null }) {
            askPin = null
            if (action == "exit") onExit() else onContinue()
        }
    }
}

private fun Modifier.combinedClickableCompat(onClick: () -> Unit) = this.clickable(onClick = onClick)
