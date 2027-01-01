package com.junkfood.seal.ui.page.nj

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassPrimaryButton
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors

/** 4.28.0: Bilder eines Beitrags auswählen – ein Bild, mehrere oder alle (Entwurf vom Nutzer genehmigt). */
class NjPostPickActivity : ComponentActivity() {
    companion object {
        fun open(context: Context, url: String) =
            context.startActivity(Intent(context, NjPostPickActivity::class.java).putExtra("url", url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val url = intent.getStringExtra("url").orEmpty()
        setContent {
            com.junkfood.seal.ui.common.SettingsProvider(androidx.compose.material3.windowsizeclass.WindowWidthSizeClass.Compact) {
                com.junkfood.seal.ui.theme.SealTheme(
                    darkTheme = com.junkfood.seal.ui.common.LocalDarkTheme.current.isDarkTheme(),
                    isHighContrastModeEnabled = com.junkfood.seal.ui.common.LocalDarkTheme.current.isHighContrastModeEnabled,
                ) {
                    com.junkfood.seal.ui.glass.GlassBackground { NjPostPickScreen(url, onClose = { finish() }) }
                }
            }
        }
    }
}

private sealed interface PickState {
    data object Loading : PickState

    data object Failed : PickState

    data class Ready(val post: NjPostMedia.Post) : PickState
}

@Composable
fun NjPostPickScreen(url: String, onClose: () -> Unit, preview: NjPostMedia.Post? = null, previewPicked: Set<Int>? = null, previewSaving: NjPostMedia.Saving? = null) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    var state by remember { mutableStateOf<PickState>(preview?.let { PickState.Ready(it) } ?: PickState.Loading) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(url, retry) {
        if (preview != null) return@LaunchedEffect
        // Ergebnis eines früheren Beitrags nicht zeigen
        if (NjPostMedia.saving.value?.finished == true) NjPostMedia.saving.value = null
        state = PickState.Loading
        state = runCatching { NjPostMedia.load(context, url) }.getOrNull()?.takeIf { it.items.isNotEmpty() }?.let { PickState.Ready(it) } ?: PickState.Failed
    }
    val live by NjPostMedia.saving.collectAsState()
    val saving = previewSaving ?: live

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
        when (val s = state) {
            PickState.Loading -> {
                PickHeader(stringResource(R.string.nj_post_title), onClose)
                Middle(Modifier.weight(1f)) {
                    GlassProgressBar(progress = -1f, modifier = Modifier.fillMaxWidth(.6f))
                    Text(stringResource(R.string.nj_post_loading), color = c.inkSoft, fontSize = 14.sp, textAlign = TextAlign.Center)
                }
            }
            PickState.Failed -> {
                PickHeader(stringResource(R.string.nj_post_title), onClose)
                Middle(Modifier.weight(1f)) {
                    Text(stringResource(R.string.nj_post_failed), color = c.ink, fontSize = 15.sp, textAlign = TextAlign.Center)
                    GlassPrimaryButton(stringResource(R.string.nj_retry), tint = GlassTint.Gold) { retry++ }
                }
            }
            is PickState.Ready -> {
                if (saving?.finished == true) Done(s.post, saving, onClose, Modifier.weight(1f))
                else Pick(s.post, url, saving, previewPicked, onClose, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Middle(modifier: Modifier, content: @Composable () -> Unit) =
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
    }

@Composable
private fun Pick(post: NjPostMedia.Post, url: String, saving: NjPostMedia.Saving?, start: Set<Int>?, onClose: () -> Unit, grid: Modifier) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val items = post.items
    val photos = remember(post) { items.indices.filter { !items[it].isVideo }.toSet() }
    var picked by remember(post) { mutableStateOf(start ?: items.indices.toSet()) }
    PickHeader(stringResource(R.string.nj_post_title), onClose, stringResource(R.string.nj_pin_picked, picked.size, items.size))
    if (items.size > 1)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PickChip(stringResource(R.string.nj_post_all), picked.size == items.size) { picked = items.indices.toSet() }
            if (photos.isNotEmpty() && photos.size < items.size) PickChip(stringResource(R.string.nj_post_photos), picked == photos) { picked = photos }
            PickChip(stringResource(R.string.nj_pin_none), picked.isEmpty()) { picked = emptySet() }
        }
    LazyVerticalGrid(
        columns = GridCells.Fixed(if (items.size == 1) 1 else 2),
        modifier = grid.padding(top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 8.dp),
    ) {
        // ungerade Anzahl: letztes Bild über die ganze Breite (Grundsatz des Nutzers: keine Löcher in Rastern)
        val wide = { i: Int -> items.size > 1 && items.size % 2 == 1 && i == items.lastIndex }
        itemsIndexed(items, span = { i, _ -> GridItemSpan(if (wide(i)) 2 else 1) }) { i, m ->
            val on = i in picked
            PickTile(m, i + 1, on, enabled = saving == null, ratio = if (wide(i)) 2.05f else 1f) { picked = if (on) picked - i else picked + i }
        }
    }
    if (saving != null) {
        Column(Modifier.fillMaxWidth().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.nj_pin_saving, saving.done + saving.failed, saving.total), color = c.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            GlassProgressBar(progress = (saving.done + saving.failed).toFloat() / saving.total.coerceAtLeast(1))
            GlassPrimaryButton(stringResource(R.string.cancel), modifier = Modifier.fillMaxWidth()) { NjPostMedia.cancel() }
        }
    } else
        GlassPrimaryButton(
            "⬇  " + stringResource(R.string.nj_post_save_n, picked.size),
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp).alpha(if (picked.isEmpty()) .5f else 1f),
            tint = GlassTint.Gold,
        ) {
            if (picked.isNotEmpty()) NjPostMedia.save(context, post, url, picked.sorted().map { items[it] })
        }
}

@Composable
private fun Done(post: NjPostMedia.Post, saving: NjPostMedia.Saving, onClose: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val ok = saving.done > 0
    PickHeader(stringResource(R.string.nj_post_title), onClose)
    Middle(modifier) {
        if (ok) {
            NjCheckBurst(Modifier.size(96.dp))
            Text(stringResource(R.string.nj_post_saved, saving.done), color = c.ink, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            val photo = saving.paths.any { !it.endsWith(".mp4") }
            val video = saving.paths.any { it.endsWith(".mp4") }
            if (photo) Text(stringResource(R.string.nj_post_where_photos), color = c.inkSoft, fontSize = 14.sp, textAlign = TextAlign.Center)
            if (video) Text(stringResource(R.string.nj_post_where_videos), color = c.inkSoft, fontSize = 14.sp, textAlign = TextAlign.Center)
        }
        if (saving.failed > 0) Text(stringResource(R.string.nj_post_some_failed, saving.failed), color = c.ink, fontSize = 14.sp, textAlign = TextAlign.Center)
    }
    if (ok)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassPrimaryButton(stringResource(R.string.share), modifier = Modifier.weight(1f)) { njSharePaths(context, saving.paths) }
            GlassPrimaryButton(stringResource(R.string.nj_post_show), modifier = Modifier.weight(1f), tint = GlassTint.Gold) {
                showSaved(context, saving.paths)
                onClose()
            }
        }
    else GlassPrimaryButton(stringResource(R.string.nj_retry), modifier = Modifier.fillMaxWidth(), tint = GlassTint.Gold) { NjPostMedia.saving.value = null }
}

/** Videos → „ملفاتي“; nur Bilder → das erste Bild in der Galerie. */
private fun showSaved(context: Context, paths: List<String>) {
    val image = paths.firstOrNull { it.startsWith("content://") }
    val opened =
        paths.none { it.endsWith(".mp4") } && image != null &&
            runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(image), "image/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                .isSuccess
    if (!opened) {
        NjBus.openDownloads.value = true
        context.startActivity(
            Intent(context, com.junkfood.seal.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        )
    }
}

@Composable
private fun PickHeader(title: String, onClose: () -> Unit, sub: String? = null) {
    val c = LocalGlassColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = c.ink, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
            if (sub != null) Text(sub, color = c.inkSoft, fontSize = 13.sp)
        }
        Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) { Text("✕", color = c.ink, fontSize = 18.sp) }
    }
}

@Composable
private fun PickChip(text: String, on: Boolean, onClick: () -> Unit) {
    val c = LocalGlassColors.current
    Text(
        text,
        color = if (on) GlassPalette.Navy else c.ink,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier =
            Modifier.clip(RoundedCornerShape(99.dp))
                .background(if (on) GlassPalette.Gold else c.chip)
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 40.dp)
                .wrapContentHeight()
                .padding(horizontal = 14.dp),
    )
}

@Composable
private fun PickTile(m: NjPostMedia.Item, number: Int, on: Boolean, enabled: Boolean, ratio: Float, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    // leichte Auswahl-Bewegung; still bei reduzierter Bewegung
    val scale by animateFloatAsState(if (on) 1f else .95f, if (rememberNjReducedMotion()) snap() else NjMotion.responsive(), label = "pick")
    val label = (if (m.isVideo) "▶ " else "") + number
    Box(
        Modifier.fillMaxWidth()
            .aspectRatio(ratio)
            .scale(scale)
            .clip(shape)
            .background(Color(0x22888888))
            .border(2.dp, if (on) GlassPalette.Gold else Color.Transparent, shape)
            .clickable(enabled = enabled, role = Role.Checkbox, onClick = onClick)
            .semantics { contentDescription = label; toggleableState = if (on) ToggleableState.On else ToggleableState.Off }
    ) {
        AsyncImageImpl(model = m.thumb, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().alpha(if (on) 1f else .5f))
        if (m.isVideo)
            Text("▶", color = Color.White, fontSize = 13.sp,
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp).clip(CircleShape).background(Color(0x99000000)).padding(horizontal = 8.dp, vertical = 3.dp))
        Box(
            Modifier.align(Alignment.TopEnd).padding(8.dp).size(26.dp).clip(CircleShape)
                .background(if (on) GlassPalette.Gold else Color(0x66000000))
                .border(1.5.dp, if (on) GlassPalette.Gold else Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (on) Text("✓", color = GlassPalette.Navy, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}
