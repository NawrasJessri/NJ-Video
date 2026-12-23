package com.junkfood.seal.ui.page.nj

import android.content.Intent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.util.ToastUtil
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassIcon
import com.junkfood.seal.ui.glass.GlassPageTitle
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.FileUtil
import java.io.File
import kotlinx.coroutines.launch

enum class NjMediaFilter {
    All,
    Video,
    Audio,
    Lessons,
}

fun DownloadedVideoInfo.isAudio() = isAudioFile(videoPath)

fun formatSize(bytes: Long): String =
    when {
        bytes >= 1L shl 30 -> "%.1f GB".format(bytes / (1L shl 30).toDouble())
        bytes >= 1L shl 20 -> "%.0f MB".format(bytes / (1L shl 20).toDouble())
        bytes > 0 -> "%.0f KB".format(bytes / 1024.0)
        else -> "–"
    }

/** Download-Verlauf: Raster oder Liste, Suche, Filter, Sortierung und Mehrfachauswahl (4.4.0). */
@Composable
fun NjHistoryPage(
    onBack: () -> Unit,
    onPlay: (DownloadedVideoInfo) -> Unit,
    onOpenClassic: () -> Unit,
    trailing: @Composable RowScope.(DownloadedVideoInfo) -> Unit = { NjFavoriteStar(it) },
    initial: List<DownloadedVideoInfo>? = null,
) {
    val c = LocalGlassColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val flow = remember(initial) { if (initial != null) kotlinx.coroutines.flow.flowOf(initial) else DatabaseUtil.getDownloadHistoryFlow() }
    val all by flow.collectAsState(initial = initial ?: emptyList())
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(NjMediaFilter.All) }
    var grid by rememberSaveable { mutableStateOf(NjHistoryPrefs.grid()) }
    var sort by rememberSaveable { mutableStateOf(NjHistoryPrefs.sort()) }
    var selected by remember { mutableStateOf(setOf<Int>()) }
    val selecting = selected.isNotEmpty()
    var toDelete by remember { mutableStateOf<List<DownloadedVideoInfo>?>(null) }
    var toCompress by remember { mutableStateOf<DownloadedVideoInfo?>(null) }
    var capFor by remember { mutableStateOf<String?>(null) }
    var sortMenu by remember { mutableStateOf(false) }

    BackHandler(enabled = selecting) { selected = emptySet() }

    val list =
        remember(all, query, filter, sort) {
            NjSort.apply(all, sort).filter { info ->
                (query.isBlank() ||
                    info.videoTitle.contains(query, ignoreCase = true) ||
                    info.videoAuthor.contains(query, ignoreCase = true)) &&
                    when (filter) {
                        NjMediaFilter.All -> true
                        NjMediaFilter.Video -> !info.isAudio()
                        NjMediaFilter.Audio -> info.isAudio()
                        NjMediaFilter.Lessons -> NjLessons.isLesson(info)
                    }
            }
        }
    // Auswahl bereinigen, wenn Einträge verschwinden
    val ids = remember(all) { all.map { it.id }.toSet() }
    if (selected.any { it !in ids }) selected = selected.filter { it in ids }.toSet()

    fun toggle(info: DownloadedVideoInfo) {
        selected = if (info.id in selected) selected - info.id else selected + info.id
    }

    fun share(info: DownloadedVideoInfo) = njSharePaths(context, listOf(info.videoPath))

    val full: (LazyGridItemSpanScope.() -> GridItemSpan) = { GridItemSpan(maxLineSpan) }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = full, key = "top") {
            if (selecting)
                GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), strong = true) {
                    Row(Modifier.padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { selected = emptySet() }) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.cancel), tint = c.ink)
                        }
                        Text(
                            stringResource(R.string.nj_selected_n, selected.size),
                            color = c.ink,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                        )
                        IconButton(
                            onClick = {
                                val v = list.map { it.id }.toSet()
                                selected = if (selected.containsAll(v)) emptySet() else selected + v
                            }
                        ) {
                            Icon(Icons.Outlined.SelectAll, stringResource(R.string.select_all), tint = c.ink)
                        }
                        SmallIconButton(Icons.Outlined.Share, GlassTint.Violet, R.string.share) {
                            njShareMany(context, all.filter { it.id in selected })
                        }
                        Spacer(Modifier.width(6.dp))
                        SmallIconButton(Icons.Outlined.DeleteOutline, GlassTint.Rose, R.string.delete) {
                            toDelete = all.filter { it.id in selected }
                        }
                        Spacer(Modifier.width(6.dp))
                    }
                }
            else
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), tint = c.ink)
                    }
                    GlassPageTitle(stringResource(R.string.nj_history), Modifier.weight(1f))
                    IconButton(onClick = onOpenClassic) {
                        Icon(Icons.Outlined.ViewList, stringResource(R.string.nj_classic_view), tint = c.inkSoft)
                    }
                }
        }
        item(span = full, key = "search") {
            GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Search, null, tint = c.inkSoft)
                    TextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text(stringResource(R.string.nj_search_hint), color = c.inkSoft) },
                        singleLine = true,
                        textStyle = TextStyle(color = c.ink, fontSize = 16.sp),
                        colors =
                            TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                cursorColor = GlassPalette.Gold,
                            ),
                    )
                    if (query.isNotEmpty())
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.clear), tint = c.inkSoft)
                        }
                }
            }
        }
        item(span = full, key = "filters") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NjMediaFilter.entries.forEach { f ->
                    val sel = f == filter
                    Box(
                        Modifier.weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (sel) GlassPalette.Navy else c.chip)
                            .clickable { filter = f }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            stringResource(
                                when (f) {
                                    NjMediaFilter.All -> R.string.nj_all
                                    NjMediaFilter.Video -> R.string.nj_video
                                    NjMediaFilter.Audio -> R.string.nj_audio
                                    NjMediaFilter.Lessons -> R.string.nj_lessons
                                }
                            ),
                            color = if (sel) Color.White else c.ink,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        if (filter != NjMediaFilter.Lessons && all.isNotEmpty())
            item(span = full, key = "tools") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        Row(
                            Modifier.clip(RoundedCornerShape(14.dp))
                                .background(c.chip)
                                .clickable { sortMenu = true }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Sort, null, tint = c.ink, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(sort.label), color = c.ink, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                        }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            NjSort.entries.forEach { s ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(s.label), fontWeight = if (s == sort) FontWeight.ExtraBold else null) },
                                    leadingIcon = { if (s == sort) Icon(Icons.Rounded.Check, null) },
                                    onClick = {
                                        sort = s
                                        NjHistoryPrefs.setSort(s)
                                        sortMenu = false
                                    },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        stringResource(R.string.nj_items_n, list.size),
                        color = c.inkSoft,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    Row(Modifier.clip(RoundedCornerShape(14.dp)).background(c.chip).padding(3.dp)) {
                        listOf(true to Icons.Outlined.GridView, false to Icons.Outlined.ViewAgenda).forEach { (g, icon) ->
                            val on = grid == g
                            Box(
                                Modifier.clip(RoundedCornerShape(11.dp))
                                    .background(if (on) GlassPalette.Navy else Color.Transparent)
                                    .clickable {
                                        grid = g
                                        NjHistoryPrefs.setGrid(g)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    icon,
                                    stringResource(if (g) R.string.nj_view_grid else R.string.nj_view_list),
                                    tint = if (on) Color.White else c.inkSoft,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        if (filter == NjMediaFilter.Lessons) {
            val courses = NjLessons.courses(all)
            items(courses, key = { "course_" + it.name }, span = { GridItemSpan(maxLineSpan) }) { NjCourseCard(it, onPlay) }
            if (list.isEmpty())
                item(span = full) {
                    Text(stringResource(R.string.nj_lessons_hint), color = c.inkSoft, fontSize = 14.sp, modifier = Modifier.fillMaxWidth().padding(20.dp))
                }
        }
        if (list.isEmpty() && filter != NjMediaFilter.Lessons)
            item(span = full) {
                Text(
                    stringResource(if (all.isEmpty()) R.string.nj_downloads_empty else R.string.nj_no_results),
                    color = c.inkSoft,
                    fontSize = 15.sp,
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                )
            }
        if (grid)
            items(list, key = { it.id }) { info ->
                NjGridCard(
                    info = info,
                    selecting = selecting,
                    selected = info.id in selected,
                    onClick = { if (selecting) toggle(info) else onPlay(info) },
                    onLongClick = { toggle(info) },
                    onTools = { toCompress = info },
                    onShare = { share(info) },
                    onDelete = { toDelete = listOf(info) },
                    onCaption = { capFor = info.videoPath },
                )
            }
        else
            items(list, key = { it.id }, span = { GridItemSpan(maxLineSpan) }) { info ->
                NjMediaItem(
                    info = info,
                    onClick = { if (selecting) toggle(info) else onPlay(info) },
                    onLongClick = { toggle(info) },
                    selecting = selecting,
                    selected = info.id in selected,
                ) {
                    if (!selecting) {
                        trailing(info)
                        val ctx = androidx.compose.ui.platform.LocalContext.current
                        if (remember(info.videoPath) { NjCaption.has(ctx, info.videoPath) })
                            SmallIconButton(Icons.Outlined.Notes, GlassTint.Teal, R.string.nj_cap_title) { capFor = info.videoPath }
                        SmallIconButton(Icons.Outlined.AutoFixHigh, GlassTint.Gold, R.string.nj_tools) {
                            toCompress = info
                        }
                        SmallIconButton(Icons.Outlined.Share, GlassTint.Violet, R.string.share) { share(info) }
                        SmallIconButton(Icons.Outlined.DeleteOutline, GlassTint.Rose, R.string.delete) {
                            toDelete = listOf(info)
                        }
                    }
                }
            }
    }

    capFor?.let { p -> NjCaptionSheet(p) { capFor = null } }
    toCompress?.let { info -> NjToolsSheet(info = info, onDismiss = { toCompress = null }, onPlay = { onPlay(info) }) }

    toDelete?.let { items ->
        NjDeleteDialog(
            title =
                if (items.size == 1) items.first().videoTitle
                else stringResource(R.string.nj_items_n, items.size),
            onDismiss = { toDelete = null },
        ) { deleteFile ->
            // 4.9.0: geschützte Dateien bleiben, gelöschte kommen 30 Tage in den Papierkorb
            scope.launch {
                val (done, prot) = njDeleteToTrash(context, items, deleteFile)
                if (prot > 0) ToastUtil.makeToast(context.getString(R.string.nj_protect_skipped, prot))
                else if (done > 0 && deleteFile) ToastUtil.makeToast(context.getString(R.string.nj_trash_moved, NjTrash.DAYS))
            }
            selected = selected - items.map { it.id }.toSet()
            toDelete = null
        }
    }
}

@Composable
fun NjDeleteDialog(title: String, onDismiss: () -> Unit, onConfirm: (deleteFile: Boolean) -> Unit) {
    var deleteFile by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_info)) },
        text = {
            Column {
                Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(
                    Modifier.clickable { deleteFile = !deleteFile },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = deleteFile, onCheckedChange = { deleteFile = it })
                    Text(stringResource(R.string.delete_file))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(deleteFile) }) { Text(stringResource(R.string.delete)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun SmallIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: GlassTint,
    label: Int,
    onClick: () -> Unit,
) {
    Box(Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)) {
        GlassIcon(icon, tint, size = 36.dp, contentDescription = stringResource(label))
    }
}

/** Ein Eintrag (Video/Audio) als Glas-Karte; wird in Verlauf, Favoriten und Kindermodus genutzt. */
@Composable
fun NjMediaItem(
    info: DownloadedVideoInfo,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    selecting: Boolean = false,
    selected: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val c = LocalGlassColors.current
    val audio = info.isAudio()
    val size = remember(info.videoPath) { runCatching { File(info.videoPath).length() }.getOrDefault(0L) }
    GlassCard(
        Modifier.fillMaxWidth()
            .animateContentSize()
            .then(if (selected) Modifier.border(2.dp, GlassPalette.Gold, RoundedCornerShape(24.dp)) else Modifier),
        onClick = onClick,
        onLongClick = onLongClick,
    ) {
      Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier.size(width = 84.dp, height = 54.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(
                            if (audio) listOf(GlassTint.Gold.c1, GlassTint.Gold.c2)
                            else listOf(Color(0xFF355C9A), GlassPalette.Navy)
                        )
                    )
                    .border(1.dp, c.stroke, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (audio) Icons.Outlined.MusicNote else Icons.Outlined.Videocam, null, tint = Color.White)
                if (info.thumbnailUrl.startsWith("http"))
                    AsyncImageImpl(
                        model = info.thumbnailUrl,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                if (selecting) NjSelectMark(selected)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    NjTitle.clean(info.videoTitle),
                    color = c.ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOf(
                            if (audio) stringResource(R.string.nj_audio) else stringResource(R.string.nj_video),
                            formatSize(size),
                            info.videoAuthor.takeIf { it.isNotBlank() && it != "null" },
                        )
                        .filterNotNull()
                        .joinToString(" · "),
                    color = c.inkSoft,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            content = actions,
        )
      }
    }
}
