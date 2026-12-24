package com.junkfood.seal.ui.page.nj

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Whatshot
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassIcon
import com.junkfood.seal.ui.glass.GlassPageTitle
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassSectionTitle
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors

private const val ALL_ID = "__all__"

/** 3.6.0 – Tab „قوائمي“: alle Audios, eigene Listen, Abspielen/Zufall, Android Auto. */
@Composable
fun NjLibraryPage(bottomPadding: Dp, onOpenPlayer: (String, String) -> Unit) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    var all by remember { mutableStateOf(NjLibrary.cached()) }
    val tagsV by NjTags.version.collectAsState()
    LaunchedEffect(tagsV) {
        NjPlaylists.load()
        all = if (NjMusicDebug.offline) NjLibrary.cached() else NjLibrary.audio()
    }
    // 4.19.0 (Entwurf „ج“): Namen ordnen
    val messy by produceState(0, tagsV) { value = if (NjMusicDebug.offline) 0 else NjTags.findMessy().size }
    var tidy by remember { mutableStateOf(false) }
    var editTag by remember { mutableStateOf<NjTags.Messy?>(null) }
    if (tidy) NjTidySheet(onDismiss = { tidy = false }, onEdit = { tidy = false; editTag = it })
    editTag?.let { m -> NjTagSheet(m.path, m.title, m.artist, null, onDismiss = { editTag = null }) }
    val lists by NjPlaylists.all.collectAsState()
    var open by remember { mutableStateOf<String?>(null) }
    var newList by remember { mutableStateOf(false) }

    val openId = open
    if (openId != null) {
        BackHandler { open = null }
        NjListDetail(openId, all, bottomPadding, onBack = { open = null }, onOpenPlayer = onOpenPlayer)
        return
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomPadding + 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            // 4.20.0 (Plan 2): kompakte Kopfzeile – 🧹 Namen ordnen und 🚗 Android Auto als kleine Chips (statt eigener Karten)
            var autoInfo by remember { mutableStateOf(false) }
            Row(Modifier.statusBarsPadding().padding(top = 8.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassPageTitle(stringResource(R.string.nj_tab_mylists), Modifier.weight(1f))
                if (messy > 0)
                    Text(
                        "🧹 $messy", color = c.ink, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(GlassTint.Gold.c1.copy(alpha = .28f)).clickable { tidy = true }.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                Text(
                    "🚗", fontSize = 16.sp,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(c.chip).clickable { autoInfo = true }.padding(horizontal = 11.dp, vertical = 5.dp),
                )
            }
            if (autoInfo)
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { autoInfo = false },
                    confirmButton = { androidx.compose.material3.TextButton(onClick = { autoInfo = false }) { Text(stringResource(R.string.confirm)) } },
                    title = { Text("🚗 " + stringResource(R.string.nj_auto_title), fontWeight = FontWeight.ExtraBold) },
                    text = { Text(stringResource(R.string.nj_auto_desc)) },
                )
        }
        // Alle Audios
        item {
            GlassCard(Modifier.fillMaxWidth(), strong = true, onClick = { open = ALL_ID }) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    ListTile(GlassTint.Gold, Icons.Outlined.LibraryMusic, 36)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(stringResource(R.string.nj_music_all), color = c.ink, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(context.resources.getQuantityString(R.plurals.nj_music_count, all.size, all.size), color = c.inkSoft, fontSize = 13.sp)
                    }
                    if (all.isNotEmpty()) {
                        RoundAction(Icons.Outlined.Shuffle, GlassTint.Violet) {
                            NjMusic.play(context, all, 0, shuffle = true)
                            NjMusic.requested?.let { p -> onOpenPlayer(p, "") }
                        }
                        Spacer(Modifier.width(8.dp))
                        RoundAction(Icons.Outlined.PlayArrow, GlassTint.Gold) {
                            NjMusic.play(context, all, 0)
                            onOpenPlayer(all.first().path, all.first().title)
                        }
                    }
                }
            }
        }
        if (all.isEmpty())
            item { Text(stringResource(R.string.nj_music_empty), color = c.inkSoft, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 6.dp)) }

        // 3.7.0 Intelligente Listen
        if (all.isNotEmpty())
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        GlassSectionTitle(stringResource(R.string.nj_smart_title), Modifier.weight(1f))
                        Text("✨ " + stringResource(R.string.nj_smart_sub), color = c.inkSoft, fontSize = 12.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NjSmart.Kind.entries.forEach { k ->
                            val v by NjPlays.version.collectAsState()
                            val n by produceState(0, all, k, v) { value = withContext(Dispatchers.IO) { NjSmart.tracks(k, all).size } }
                            SmartCard(k, n, Modifier.weight(1f)) { open = k.id }
                        }
                    }
                }
            }

        item {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassSectionTitle(stringResource(R.string.nj_playlists), Modifier.weight(1f))
                Row(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(Brush.linearGradient(listOf(GlassTint.Gold.c1, GlassTint.Gold.c2)))
                        .clickable { newList = true }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Add, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.nj_new_list), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
        if (lists.isEmpty())
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        GlassIcon(Icons.AutoMirrored.Outlined.QueueMusic, GlassTint.Teal, size = 36.dp)
                        Text(stringResource(R.string.nj_lists_empty), color = c.inkSoft, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 12.dp))
                    }
                }
            }
        // 4.14.0: Listen als kompakte Glas-Leisten in zwei Spalten (große Bildkacheln ließen bei ungerader Zahl ein Loch);
        // bei ungerader Zahl steht die erste Liste über die ganze Breite.
        val odd = lists.size % 2 == 1
        if (odd) item(key = lists.first().id) { PlaylistPill(lists.first(), Modifier.fillMaxWidth()) { open = lists.first().id } }
        (if (odd) lists.drop(1) else lists).chunked(2).forEach { row ->
            item(key = row.first().id) {
                Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { pl -> PlaylistPill(pl, Modifier.weight(1f).fillMaxHeight()) { open = pl.id } }
                }
            }
        }
    }

    if (newList)
        NameDialog(stringResource(R.string.nj_new_list), "", onDismiss = { newList = false }) {
            val pl = NjPlaylists.create(it)
            newList = false
            open = pl.id
        }
}

@Composable
private fun ListTile(tint: GlassTint, icon: ImageVector, size: Int) {
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape((size * .3f).dp)).background(Brush.linearGradient(listOf(tint.c1, tint.c2))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size((size * .5f).dp))
    }
}

@Composable
private fun RoundAction(icon: ImageVector, tint: GlassTint, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(50)).background(Brush.linearGradient(listOf(tint.c1, tint.c2))).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = Color.White)
    }
}

@Composable
private fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onOk: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(name, { name = it }, singleLine = true, label = { Text(stringResource(R.string.nj_list_name)) }) },
        confirmButton = { TextButton(onClick = { if (name.isNotBlank()) onOk(name) }, enabled = name.isNotBlank()) { Text(stringResource(R.string.confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Inhalt einer Liste (oder „Alle Audios“) mit Abspielen, Zufall, Bearbeiten. */
@Composable
private fun NjListDetail(id: String, all: List<NjTrack>, bottomPadding: Dp, onBack: () -> Unit, onOpenPlayer: (String, String) -> Unit) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val lists by NjPlaylists.all.collectAsState()
    val pl = lists.firstOrNull { it.id == id }
    val smart = NjSmart.kind(id)
    val isAll = id == ALL_ID || smart != null
    if (!isAll && pl == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val tracks = when {
        smart != null -> {
            val v by NjPlays.version.collectAsState()
            produceState(emptyList(), all, smart, v) { value = withContext(Dispatchers.IO) { NjSmart.tracks(smart, all) } }.value
        }
        isAll -> all
        else -> NjPlaylists.tracks(pl!!)
    }
    val name = when {
        smart != null -> stringResource(smartTitle(smart))
        isAll -> stringResource(R.string.nj_music_all)
        else -> pl!!.name
    }
    val tint = when {
        smart != null -> smartTint(smart)
        isAll -> GlassTint.Gold
        else -> listTint(id)
    }
    var rename by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf(false) }
    var addFor by remember { mutableStateOf<String?>(null) }
    var editFor by remember { mutableStateOf<NjTrack?>(null) }
    editFor?.let { t -> NjTagSheet(t.path, t.title, t.artist, null, onDismiss = { editFor = null }) }

    fun playAt(i: Int, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        NjMusic.play(context, tracks, i, shuffle)
        NjMusic.requested?.let { onOpenPlayer(it, "") }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding + 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(Modifier.statusBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), tint = c.ink) }
                Spacer(Modifier.weight(1f))
                if (!isAll) {
                    IconButton(onClick = { picker = true }) { Icon(Icons.AutoMirrored.Outlined.PlaylistAdd, stringResource(R.string.nj_add_songs), tint = c.ink) }
                    IconButton(onClick = { rename = true }) { Icon(Icons.Outlined.Edit, stringResource(R.string.rename), tint = c.ink) }
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.Delete, stringResource(R.string.nj_delete_list), tint = c.ink) }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.dp)) {
                ListTile(tint, smart?.let { smartIcon(it) } ?: if (id == NjFavSongs.ID) Icons.Filled.Favorite else if (isAll) Icons.Outlined.LibraryMusic else Icons.AutoMirrored.Outlined.QueueMusic, 92)
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(name, color = c.ink, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(context.resources.getQuantityString(R.plurals.nj_music_count, tracks.size, tracks.size), color = c.inkSoft, fontSize = 13.sp)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigAction(Icons.Outlined.PlayArrow, stringResource(R.string.nj_play_all), GlassTint.Gold, Modifier.weight(1f), tracks.isNotEmpty()) { playAt(0) }
                BigAction(Icons.Outlined.Shuffle, stringResource(R.string.nj_shuffle), GlassTint.Violet, Modifier.weight(1f), tracks.isNotEmpty()) { playAt(0, true) }
            }
        }
        if (tracks.isEmpty())
            item {
                Text(
                    stringResource(if (smart != null) R.string.nj_smart_empty else if (isAll) R.string.nj_music_empty else R.string.nj_list_empty_hint),
                    color = c.inkSoft,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(6.dp),
                )
            }
        itemsIndexed(tracks, key = { i, t -> t.path + i }) { i, t ->
            var menu by remember { mutableStateOf(false) }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.glass).clickable { playAt(i) }.padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("%02d".format(java.util.Locale.US, i + 1), color = c.inkSoft, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(28.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.title, color = c.ink, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (t.artist.isNotBlank()) Text(t.artist, color = c.inkSoft, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, null, tint = c.inkSoft) }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.nj_add_to_playlist)) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.PlaylistAdd, null) },
                            onClick = {
                                menu = false
                                addFor = t.path
                            },
                        )
                        if (NjTags.canWrite(t.path))
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.nj_tag_title)) },
                                leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                                onClick = {
                                    menu = false
                                    editFor = t
                                },
                            )
                        if (!isAll) {
                            if (i > 0)
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.nj_move_up)) },
                                    leadingIcon = { Icon(Icons.Outlined.ArrowUpward, null) },
                                    onClick = {
                                        menu = false
                                        NjPlaylists.move(id, pl!!.paths.indexOf(t.path), pl.paths.indexOf(t.path) - 1)
                                    },
                                )
                            if (i < tracks.size - 1)
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.nj_move_down)) },
                                    leadingIcon = { Icon(Icons.Outlined.ArrowDownward, null) },
                                    onClick = {
                                        menu = false
                                        NjPlaylists.move(id, pl!!.paths.indexOf(t.path), pl.paths.indexOf(t.path) + 1)
                                    },
                                )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.nj_remove_from_list)) },
                                leadingIcon = { Icon(Icons.Outlined.RemoveCircleOutline, null) },
                                onClick = {
                                    menu = false
                                    NjPlaylists.remove(id, t.path)
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (rename && pl != null)
        NameDialog(stringResource(R.string.rename), pl.name, onDismiss = { rename = false }) {
            NjPlaylists.rename(id, it)
            rename = false
        }
    if (confirmDelete && pl != null)
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.nj_delete_list)) },
            text = { Text(stringResource(R.string.nj_delete_list_desc, pl.name)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    NjPlaylists.delete(id)
                    onBack()
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    addFor?.let { p -> NjAddToListSheet(listOf(p)) { addFor = null } }
    if (picker && pl != null) {
        val chosen = remember { mutableStateListOf<String>() }
        val candidates = all.filter { it.path !in pl.paths }
        AlertDialog(
            onDismissRequest = { picker = false },
            title = { Text(stringResource(R.string.nj_add_songs)) },
            text = {
                if (candidates.isEmpty()) Text(stringResource(R.string.nj_music_empty))
                else
                    LazyColumn(Modifier.height(380.dp)) {
                        itemsIndexed(candidates) { _, t ->
                            Row(
                                Modifier.fillMaxWidth().clickable { if (t.path in chosen) chosen.remove(t.path) else chosen.add(t.path) },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(t.path in chosen, { if (it) chosen.add(t.path) else chosen.remove(t.path) }, colors = CheckboxDefaults.colors(checkedColor = GlassPalette.Gold))
                                Column {
                                    Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                                    if (t.artist.isNotBlank()) Text(t.artist, fontSize = 12.sp, maxLines = 1)
                                }
                            }
                        }
                    }
            },
            confirmButton = {
                TextButton(onClick = {
                    NjPlaylists.add(id, chosen.toList())
                    picker = false
                }, enabled = chosen.isNotEmpty()) { Text(stringResource(R.string.nj_add_songs) + if (chosen.isNotEmpty()) " (${chosen.size})" else "") }
            },
            dismissButton = { TextButton(onClick = { picker = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun BigAction(icon: ImageVector, text: String, tint: GlassTint, modifier: Modifier, enabled: Boolean, onClick: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(tint.c1, tint.c2)))
            .border(1.dp, Color.White.copy(.4f), RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 13.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Color.White)
        Spacer(Modifier.width(6.dp))
        Text(text, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
    }
}

private fun smartTitle(k: NjSmart.Kind) = NjMusicService.smartName(k)

private fun smartTint(k: NjSmart.Kind) = when (k) {
    NjSmart.Kind.MOST -> GlassTint.Rose
    NjSmart.Kind.NEW -> GlassTint.Teal
    NjSmart.Kind.FORGOTTEN -> GlassTint.Violet
}

private fun smartIcon(k: NjSmart.Kind): ImageVector = when (k) {
    NjSmart.Kind.MOST -> Icons.Outlined.Whatshot
    NjSmart.Kind.NEW -> Icons.Outlined.NewReleases
    NjSmart.Kind.FORGOTTEN -> Icons.Outlined.History
}

/** 4.14.0: Wiedergabeliste als kompakte Glas-Leiste (Farbfeld mit Symbol, Name, Anzahl). */
@Composable
private fun PlaylistPill(pl: NjPlaylist, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalGlassColors.current
    val context = LocalContext.current
    GlassCard(modifier, onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(listTint(pl.id).c1, listTint(pl.id).c2))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (pl.id == NjFavSongs.ID) Icons.Filled.Favorite else Icons.AutoMirrored.Outlined.QueueMusic, null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(pl.name, color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, lineHeight = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(context.resources.getQuantityString(R.plurals.nj_music_count, pl.paths.size, pl.paths.size), color = c.inkSoft, fontSize = 12.sp, maxLines = 1)
            }
        }
    }
}

/** Kachel einer intelligenten Liste (Farbverlauf, Symbol, Anzahl). */
@Composable
private fun SmartCard(k: NjSmart.Kind, count: Int, modifier: Modifier, onClick: () -> Unit) {
    val context = LocalContext.current
    val t = smartTint(k)
    // 4.14.1 kompakt (Wunsch des Nutzers – Karten waren zu hoch): Symbol + Anzahl in einer Zeile, Name darunter (immer 2 Zeilen → gleich hoch)
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(t.c1, t.c2)))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(24.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(.22f)), contentAlignment = Alignment.Center) {
                Icon(smartIcon(k), null, tint = Color.White, modifier = Modifier.size(15.dp))
            }
            Spacer(Modifier.width(6.dp))
            Text(context.resources.getQuantityString(R.plurals.nj_music_count, count, count), color = Color.White.copy(.9f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(stringResource(smartTitle(k)), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp, lineHeight = 18.sp, minLines = 2, maxLines = 2)
    }
}
