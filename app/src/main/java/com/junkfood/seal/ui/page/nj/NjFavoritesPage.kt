package com.junkfood.seal.ui.page.nj

import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassIcon
import com.junkfood.seal.ui.glass.GlassPageTitle
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.DatabaseUtil

@Composable
fun listLabel(name: String) =
    if (name == NjFavorites.DEFAULT) stringResource(R.string.nj_tab_favorites) else name

/** Favoritenlisten: Listen als Chips, darunter die Einträge der gewählten Liste. */
@Composable
fun NjFavoritesPage(
    bottomPadding: Dp,
    onPlay: (DownloadedVideoInfo) -> Unit = {},
    history: List<DownloadedVideoInfo>? = null,
    readOnly: Boolean = false,
    onBack: (() -> Unit)? = null,
) {
    val c = LocalGlassColors.current
    val lists by NjFavorites.lists.collectAsState()
    val all =
        history
            ?: DatabaseUtil.getDownloadHistoryFlow().collectAsState(initial = emptyList()).value
    var selected by rememberSaveable { mutableStateOf(NjFavorites.DEFAULT) }
    if (selected !in lists.keys) selected = lists.keys.first()
    var showNew by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val ids = lists[selected].orEmpty()
    val items = remember(all, ids) { all.filter { it.id in ids }.sortedBy { ids.indexOf(it.id) } }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 10.dp, bottom = bottomPadding + 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null)
                    androidx.compose.material3.IconButton(onClick = onBack) {
                        androidx.compose.material3.Icon(
                            androidx.compose.material.icons.Icons.AutoMirrored.Outlined.ArrowBack,
                            stringResource(R.string.back),
                            tint = c.ink,
                        )
                    }
                GlassPageTitle(stringResource(R.string.nj_tab_favorites))
            }
        }
        item {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                lists.keys.forEach { name ->
                    val sel = name == selected
                    Text(
                        "${listLabel(name)}  ${lists[name].orEmpty().size}",
                        modifier =
                            Modifier.clip(RoundedCornerShape(14.dp))
                                .background(if (sel) GlassPalette.Gold else c.glass)
                                .border(1.dp, c.stroke, RoundedCornerShape(14.dp))
                                .clickable { selected = name }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        color = if (sel) Color.White else c.ink,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                }
                if (!readOnly) {
                    SmallIconButton(Icons.AutoMirrored.Outlined.PlaylistAdd, GlassTint.Teal, R.string.nj_new_list) { showNew = true }
                    if (selected != NjFavorites.DEFAULT)
                        SmallIconButton(Icons.Outlined.DeleteOutline, GlassTint.Rose, R.string.nj_delete_list) {
                            confirmDelete = true
                        }
                }
            }
        }
        if (items.isEmpty())
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GlassIcon(Icons.Outlined.StarOutline, GlassTint.Gold, size = 62.dp)
                        Text(
                            stringResource(R.string.nj_favorites_empty),
                            color = c.ink,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        if (!readOnly)
                            Text(
                                stringResource(R.string.nj_favorites_how),
                                color = c.inkSoft,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                            )
                    }
                }
            }
        items(items, key = { it.id }) { info ->
            NjMediaItem(info = info, onClick = { onPlay(info) }) {
                if (!readOnly)
                    SmallIconButton(Icons.Outlined.Star, GlassTint.Gold, R.string.nj_remove_favorite) {
                        NjFavorites.setMembership(info.id, selected, false)
                    }
            }
        }
    }

    if (showNew) NjNewListDialog(onDismiss = { showNew = false }) {
        NjFavorites.addList(it)
        selected = it.trim()
        showNew = false
    }
    if (confirmDelete)
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.nj_delete_list)) },
            text = { Text(selected) },
            confirmButton = {
                TextButton(onClick = {
                    NjFavorites.removeList(selected)
                    confirmDelete = false
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
}

@Composable
fun NjNewListDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.nj_new_list)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(30) },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.nj_list_name_hint)) },
            )
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onCreate(name) }) {
                Text(stringResource(R.string.nj_create))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Stern im Verlauf: Tippen öffnet die Auswahl der Listen. */
@Composable
fun NjFavoriteStar(info: DownloadedVideoInfo) {
    val lists by NjFavorites.lists.collectAsState()
    val fav = lists.values.any { info.id in it }
    var show by remember { mutableStateOf(false) }
    SmallIconButton(
        if (fav) Icons.Outlined.Star else Icons.Outlined.StarOutline,
        if (fav) GlassTint.Gold else GlassTint.Slate,
        R.string.nj_tab_favorites,
    ) {
        show = true
    }
    if (show) {
        var showNew by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { show = false },
            title = { Text(stringResource(R.string.nj_add_to_list)) },
            text = {
                Column {
                    lists.keys.forEach { name ->
                        val member = info.id in lists[name].orEmpty()
                        Row(
                            Modifier.fillMaxWidth().clickable { NjFavorites.setMembership(info.id, name, !member) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = member, onCheckedChange = { NjFavorites.setMembership(info.id, name, it) })
                            Text(listLabel(name), fontSize = 16.sp)
                        }
                    }
                    TextButton(onClick = { showNew = true }) { Text("+ " + stringResource(R.string.nj_new_list)) }
                }
            },
            confirmButton = { TextButton(onClick = { show = false }) { Text(stringResource(R.string.nj_done)) } },
        )
        if (showNew) NjNewListDialog(onDismiss = { showNew = false }) {
            NjFavorites.addList(it)
            NjFavorites.setMembership(info.id, it.trim(), true)
            showNew = false
        }
    }
}

