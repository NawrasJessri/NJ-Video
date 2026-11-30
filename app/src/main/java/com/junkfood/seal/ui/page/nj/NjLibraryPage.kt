package com.junkfood.seal.ui.page.nj

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.glass.GlassBackground
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassIcon
import com.junkfood.seal.ui.glass.GlassPageTitle
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.ui.glass.blockTouches
import com.junkfood.seal.util.DatabaseUtil

/** Emoji und Farbe einer Kategorie. */
private fun catEmoji(cat: String) = when (cat) { "lesson" -> "📚"; "nasheed" -> "🎵"; "quran" -> "📖"; "story" -> "🧸"; "" -> "🎧"; else -> "🏷️" }

private fun catTint(cat: String) =
    when (cat) { "lesson" -> GlassTint.Blue; "nasheed" -> GlassTint.Gold; "quran" -> GlassTint.Teal; "story" -> GlassTint.Rose; else -> GlassTint.Violet }

@Composable
fun njCategoryLabel(cat: String): String =
    when (cat) {
        "lesson" -> stringResource(R.string.nj_cat_lesson)
        "nasheed" -> stringResource(R.string.nj_cat_nasheed)
        "quran" -> stringResource(R.string.nj_cat_quran)
        "story" -> stringResource(R.string.nj_cat_story)
        "" -> stringResource(R.string.nj_cat_none)
        else -> cat
    }

/** Hörbibliothek: Kategorien, Fortsetzen, Mini-Player und großer Player mit Schlaf-Timer. */
@Composable
fun NjLibraryPage(bottomPadding: Dp, onOpenFavorites: () -> Unit, history: List<DownloadedVideoInfo>? = null) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val all = history ?: DatabaseUtil.getDownloadHistoryFlow().collectAsState(initial = emptyList()).value
    val cats by NjAudio.categoryMap.collectAsStateWithLifecycle()
    val custom by NjAudio.customCategories.collectAsStateWithLifecycle()
    val now by NjAudio.nowPlaying.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf("*") }
    var full by rememberSaveable { mutableStateOf(false) }
    var addCat by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<DownloadedVideoInfo?>(null) }

    val library = remember(all, cats) { all.reversed().filter { it.isAudio() || cats.containsKey(it.videoPath) } }
    val list = remember(library, filter, cats) { if (filter == "*") library else library.filter { (cats[it.videoPath] ?: "") == filter } }
    val labelOf: @Composable (DownloadedVideoInfo) -> String = { njCategoryLabel(cats[it.videoPath].orEmpty()) }
    val labels = list.associate { it.videoPath to catEmoji(cats[it.videoPath].orEmpty()) + " " + njCategoryLabel(cats[it.videoPath].orEmpty()) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = bottomPadding + (if (now.path.isNotEmpty()) 86.dp else 16.dp)),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassIcon(Icons.AutoMirrored.Outlined.LibraryBooks, GlassTint.Violet)
                    Column(Modifier.weight(1f)) {
                        GlassPageTitle(stringResource(R.string.nj_library))
                        Text(stringResource(R.string.nj_library_count, library.size), color = c.inkSoft, fontSize = 12.sp)
                    }
                }
            }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip(stringResource(R.string.nj_all), filter == "*") { filter = "*" }
                    Chip("⭐ " + stringResource(R.string.nj_tab_favorites), false) { onOpenFavorites() }
                    (NjAudio.builtIn + custom).forEach { cat -> Chip(catEmoji(cat) + " " + njCategoryLabel(cat), filter == cat) { filter = cat } }
                    Chip("+ " + stringResource(R.string.nj_cat_add), false) { addCat = true }
                }
            }
            if (list.isEmpty())
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text(
                            stringResource(if (library.isEmpty()) R.string.nj_library_empty else R.string.nj_library_cat_empty),
                            color = c.inkSoft, fontSize = 14.sp, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(22.dp),
                        )
                    }
                }
            items(list, key = { it.id }) { info ->
                val cat = cats[info.videoPath].orEmpty()
                val resume = remember(info.videoPath, now.path) { NjResume.get(info.videoPath) }
                val playingThis = now.path == info.videoPath
                GlassCard(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    onClick = { NjAudio.play(context, list, list.indexOf(info)) { labels[it.videoPath].orEmpty() } },
                ) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                                .background(Brush.linearGradient(listOf(catTint(cat).c1, catTint(cat).c2))),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (playingThis && now.playing) Icon(Icons.Outlined.Pause, null, tint = Color.White)
                            else Text(catEmoji(cat), fontSize = 22.sp)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(info.videoTitle, color = c.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                catEmoji(cat) + " " + labelOf(info) +
                                    (if (resume > 0) " · " + stringResource(R.string.nj_library_resume, fmtTime(resume)) else ""),
                                color = if (playingThis) GlassPalette.Teal else c.inkSoft, fontSize = 11.5.sp, maxLines = 1,
                            )
                        }
                        Box {
                            IconButton(onClick = { menuFor = info }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.nj_cat_move), tint = c.inkSoft) }
                            DropdownMenu(expanded = menuFor == info, onDismissRequest = { menuFor = null }) {
                                (listOf("") + NjAudio.builtIn + custom).forEach { k ->
                                    DropdownMenuItem(
                                        text = { Text(catEmoji(k) + "  " + njCategoryLabel(k) + if (k == cat) "  ✓" else "") },
                                        onClick = {
                                            NjAudio.setCategory(info.videoPath, k)
                                            menuFor = null
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (now.path.isNotEmpty())
            MiniPlayer(now, Modifier.align(Alignment.BottomCenter).padding(bottom = bottomPadding + 4.dp, start = 14.dp, end = 14.dp)) { full = true }
    }

    if (full && now.path.isNotEmpty()) {
        BackHandler { full = false }
        NjAudioPlayer(now) { full = false }
    }

    if (addCat) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { addCat = false },
            title = { Text(stringResource(R.string.nj_cat_add)) },
            text = { OutlinedTextField(value = name, onValueChange = { name = it.take(24) }, singleLine = true, placeholder = { Text(stringResource(R.string.nj_cat_name)) }) },
            confirmButton = { TextButton(onClick = { NjAudio.addCustom(name); addCat = false }) { Text(stringResource(R.string.nj_save)) } },
            dismissButton = { TextButton(onClick = { addCat = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun Chip(text: String, on: Boolean, onClick: () -> Unit) {
    val c = LocalGlassColors.current
    Text(
        text,
        color = if (on) Color.White else c.ink,
        fontWeight = FontWeight.ExtraBold, fontSize = 13.sp,
        modifier = Modifier.clip(RoundedCornerShape(14.dp))
            .background(if (on) Brush.linearGradient(listOf(GlassTint.Gold.c1, GlassTint.Gold.c2)) else Brush.linearGradient(listOf(c.chip, c.chip)))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun MiniPlayer(now: NjNowPlaying, modifier: Modifier, onOpen: () -> Unit) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    GlassCard(modifier.fillMaxWidth(), strong = true, shape = RoundedCornerShape(22.dp), onClick = onOpen) {
        Column {
            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(GlassTint.Teal.c1, GlassTint.Teal.c2))),
                    contentAlignment = Alignment.Center,
                ) { Text("🎧", fontSize = 20.sp) }
                Column(Modifier.weight(1f)) {
                    Text(now.title, color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(sleepText(now).ifEmpty { now.category }, color = c.inkSoft, fontSize = 11.sp, maxLines = 1)
                }
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(GlassPalette.Navy).clickable { NjAudio.toggle(context) },
                    contentAlignment = Alignment.Center,
                ) { Icon(if (now.playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, null, tint = Color.White) }
                IconButton(onClick = { NjAudio.stop(context) }) { Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = c.inkSoft) }
            }
            if (now.duration > 0)
                Box(Modifier.fillMaxWidth().height(3.dp).background(c.chip)) {
                    Box(Modifier.fillMaxWidth(now.position.toFloat() / now.duration).height(3.dp).background(GlassPalette.Gold))
                }
        }
    }
}

@Composable
private fun sleepText(now: NjNowPlaying): String =
    when {
        now.sleepEndsAt == -1L -> stringResource(R.string.nj_sleep_end_track)
        now.sleepEndsAt > 0 -> stringResource(R.string.nj_sleep_in, ((now.sleepEndsAt - System.currentTimeMillis()) / 60_000 + 1).coerceAtLeast(1))
        else -> ""
    }

/** Großer Player (ganze Seite, Glas-Design). */
@Composable
fun NjAudioPlayer(now: NjNowPlaying, onClose: () -> Unit) {
    val context = LocalContext.current
    var sleepSel by remember { mutableStateOf(when { now.sleepEndsAt == -1L -> -1; now.sleepEndsAt > 0 -> 1; else -> 0 }) }
    GlassBackground(Modifier.blockTouches()) {
        val c = LocalGlassColors.current
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth()) {
                IconButton(onClick = onClose) { Icon(Icons.Outlined.KeyboardArrowDown, stringResource(R.string.close), tint = c.ink) }
            }
            Box(
                Modifier.size(210.dp).clip(RoundedCornerShape(36.dp))
                    .background(Brush.linearGradient(listOf(GlassTint.Gold.c1, GlassTint.Gold.c2, GlassTint.Violet.c2))),
                contentAlignment = Alignment.Center,
            ) { Text(now.category.take(2).ifBlank { "🎧" }, fontSize = 80.sp) }
            Text(now.title, color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, textAlign = TextAlign.Center, maxLines = 3)
            Text(
                now.category + if (now.count > 1) " · " + stringResource(R.string.nj_library_of, now.index + 1, now.count) else "",
                color = c.inkSoft, fontSize = 13.sp, fontWeight = FontWeight.Bold,
            )
            var dragging by remember { mutableStateOf<Float?>(null) }
            Slider(
                value = dragging ?: (if (now.duration > 0) now.position.toFloat() / now.duration else 0f),
                onValueChange = { dragging = it },
                onValueChangeFinished = {
                    dragging?.let { NjAudio.seekTo(context, (it * now.duration).toLong()) }
                    dragging = null
                },
                colors = SliderDefaults.colors(thumbColor = GlassPalette.Gold, activeTrackColor = GlassPalette.Gold),
            )
            Row(Modifier.fillMaxWidth()) {
                Text(fmtTime(now.position), color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Box(Modifier.weight(1f))
                Text(fmtTime(now.duration), color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                IconButton(onClick = { NjAudio.seekBy(context, -15_000) }) { Icon(Icons.Outlined.Replay10, "-15 s", tint = c.ink) }
                IconButton(onClick = { NjAudio.previous(context) }) { Icon(Icons.Outlined.SkipPrevious, null, tint = c.ink, modifier = Modifier.size(32.dp)) }
                Box(
                    Modifier.size(72.dp).clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFF2F6FE0), GlassPalette.Navy)))
                        .clickable { NjAudio.toggle(context) },
                    contentAlignment = Alignment.Center,
                ) { Icon(if (now.playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, null, tint = Color.White, modifier = Modifier.size(36.dp)) }
                IconButton(onClick = { NjAudio.next(context) }) { Icon(Icons.Outlined.SkipNext, null, tint = c.ink, modifier = Modifier.size(32.dp)) }
                IconButton(onClick = { NjAudio.seekBy(context, 15_000) }) { Icon(Icons.Outlined.Forward10, "+15 s", tint = c.ink) }
            }
            Text(stringResource(R.string.nj_speed), color = c.inkSoft, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { s ->
                    Seg("${s}×".replace(".0×", "×"), now.speed == s, Modifier.weight(1f)) { NjAudio.setSpeed(context, s) }
                }
            }
            Text("⏱ " + stringResource(R.string.nj_sleep_timer) + sleepText(now).let { if (it.isEmpty()) "" else " · $it" },
                color = c.inkSoft, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0, 15, 30, 45, 60, -1).forEach { m ->
                    Seg(
                        when (m) { 0 -> stringResource(R.string.nj_off); -1 -> stringResource(R.string.nj_sleep_end_short); else -> "$m" },
                        (m == 0 && now.sleepEndsAt == 0L) || (m == -1 && now.sleepEndsAt == -1L) || (m > 0 && sleepSel == m && now.sleepEndsAt > 0),
                        Modifier.weight(1f),
                    ) {
                        sleepSel = m
                        NjAudio.sleep(context, m)
                    }
                }
            }
            Text(stringResource(R.string.nj_library_bg_hint), color = c.inkSoft, fontSize = 12.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun Seg(text: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalGlassColors.current
    Text(
        text, color = if (on) Color.White else c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp, textAlign = TextAlign.Center, maxLines = 1,
        modifier = modifier.clip(RoundedCornerShape(12.dp)).background(if (on) GlassPalette.Teal else c.chip).clickable(onClick = onClick).padding(vertical = 9.dp),
    )
}
