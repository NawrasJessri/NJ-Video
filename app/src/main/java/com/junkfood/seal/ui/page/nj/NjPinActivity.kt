package com.junkfood.seal.ui.page.nj

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassPrimaryButton
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors

/** 4.18.0: Galerie einer Pinterest-Pinnwand (Entwurf „ب“). */
class NjPinActivity : ComponentActivity() {
    companion object {
        fun open(context: Context, url: String) =
            context.startActivity(Intent(context, NjPinActivity::class.java).putExtra("url", url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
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
                    com.junkfood.seal.ui.glass.GlassBackground { NjPinBoardScreen(url, onClose = { finish() }) }
                }
            }
        }
    }
}

private sealed interface PinState {
    data class Loading(val count: Int) : PinState

    data class Ready(val board: NjPinterest.Board) : PinState

    data object Failed : PinState
}

@Composable
fun NjPinBoardScreen(url: String, onClose: () -> Unit, preview: NjPinterest.Board? = null) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val c = LocalGlassColors.current
    var state by remember { mutableStateOf<PinState>(preview?.let { PinState.Ready(it) } ?: PinState.Loading(0)) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(url, retry) {
        if (preview != null) return@LaunchedEffect
        state = PinState.Loading(0)
        state =
            runCatching { NjPinterest.load(url) { n -> state = PinState.Loading(n) } }
                .map { if (it.pins.isEmpty()) PinState.Failed else PinState.Ready(it) }
                .getOrDefault(PinState.Failed)
    }
    val saving by NjPinterest.saving.collectAsState()

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
        when (val s = state) {
            is PinState.Loading -> {
                Header("📌 Pinterest", null, onClose)
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassProgressBar(progress = -1f, modifier = Modifier.fillMaxWidth(.6f))
                        Text(
                            if (s.count == 0) stringResource(R.string.nj_pin_reading) else stringResource(R.string.nj_pin_reading_n, s.count),
                            color = c.inkSoft,
                            fontSize = 14.sp,
                        )
                    }
                }
            }
            PinState.Failed -> {
                Header("📌 Pinterest", null, onClose)
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(stringResource(R.string.nj_pin_failed), color = c.ink, fontSize = 15.sp, textAlign = TextAlign.Center)
                        GlassPrimaryButton(stringResource(R.string.nj_retry), tint = GlassTint.Gold) { retry++ }
                    }
                }
            }
            is PinState.Ready -> {
                val pins = s.board.pins
                var picked by remember(s.board) { mutableStateOf(pins.map { it.id }.toSet()) }
                val all = picked.size == pins.size
                Header(
                    "📌 " + s.board.name,
                    stringResource(R.string.nj_pin_picked, picked.size, pins.size),
                    onClose,
                    action = stringResource(if (all) R.string.nj_pin_none else R.string.nj_pin_all),
                    onAction = { picked = if (all) emptySet() else pins.map { it.id }.toSet() },
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.weight(1f).padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
                ) {
                    items(pins, key = { it.id }) { p ->
                        val on = p.id in picked
                        PinTile(p, on) { picked = if (on) picked - p.id else picked + p.id }
                    }
                }
                val sv = saving
                if (sv != null && sv.board == s.board.name) {
                    Column(Modifier.fillMaxWidth().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (sv.finished) stringResource(R.string.nj_pin_done, sv.done) else stringResource(R.string.nj_pin_saving, sv.done + sv.failed, sv.total),
                            color = c.ink,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                        )
                        if (!sv.finished) GlassProgressBar(progress = (sv.done + sv.failed).toFloat() / sv.total.coerceAtLeast(1))
                        GlassPrimaryButton(
                            stringResource(if (sv.finished) R.string.nj_done else R.string.cancel),
                            modifier = Modifier.fillMaxWidth(),
                            tint = if (sv.finished) GlassTint.Gold else GlassTint.Navy,
                        ) {
                            if (sv.finished) {
                                NjPinterest.saving.value = null
                                onClose()
                            } else NjPinterest.cancel()
                        }
                    }
                } else {
                    GlassPrimaryButton(
                        "📥  " + stringResource(R.string.nj_pin_save_n, picked.size),
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp).alpha(if (picked.isEmpty()) .5f else 1f),
                        tint = GlassTint.Gold,
                    ) {
                        if (picked.isNotEmpty()) NjPinterest.save(context, s.board, pins.filter { it.id in picked })
                    }
                    Text(
                        stringResource(R.string.nj_pin_hint),
                        color = c.inkSoft,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Header(title: String, sub: String?, onClose: () -> Unit, action: String? = null, onAction: () -> Unit = {}) {
    val c = LocalGlassColors.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // ganze Wörter umbrechen: lieber kleinere Schrift als ein zerteiltes Wort (Grundsatz des Nutzers)
            Text(title, color = c.ink, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = androidx.compose.ui.text.TextStyle(lineBreak = androidx.compose.ui.text.style.LineBreak.Heading),
                modifier = Modifier.weight(1f))
            Text("✕", color = c.ink, fontSize = 18.sp, modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(8.dp))
        }
        if (sub != null || action != null)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(sub.orEmpty(), color = c.inkSoft, fontSize = 13.sp, modifier = Modifier.weight(1f))
                if (action != null)
                    Text(
                        action,
                        color = c.ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(c.chip).clickable(onClick = onAction).padding(horizontal = 12.dp, vertical = 6.dp),
                    )
            }
    }
}

@Composable
private fun PinTile(p: NjPinterest.Pin, on: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier.fillMaxWidth()
            .aspectRatio(.82f)
            .clip(shape)
            .background(Color(0x22888888))
            .border(2.dp, if (on) GlassPalette.Gold else Color.Transparent, shape)
            .clickable(onClick = onClick)
    ) {
        AsyncImageImpl(
            model = p.thumb,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().alpha(if (on) 1f else .45f),
        )
        if (p.isVideo)
            Text(
                "▶",
                color = Color.White,
                fontSize = 12.sp,
                modifier = Modifier.align(Alignment.BottomStart).padding(5.dp).clip(CircleShape).background(Color(0x99000000)).padding(horizontal = 6.dp, vertical = 2.dp),
            )
        Box(
            Modifier.align(Alignment.TopEnd)
                .padding(5.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(if (on) GlassPalette.Gold else Color(0x66FFFFFF))
                .border(1.5.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (on) Text("✓", color = GlassPalette.Navy, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}
