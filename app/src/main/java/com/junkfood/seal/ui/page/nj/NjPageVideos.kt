package com.junkfood.seal.ui.page.nj

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassPrimaryButton
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.PlaylistResult
import com.junkfood.seal.util.VideoInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 3.5.0: „Alle Videos dieser Seite“ – yt-dlp liest die Seite, Liste zum Auswählen. */
object NjPageVideos {
    data class Item(val url: String, val title: String, val duration: Int)

    private val known = listOf("youtube.com", "youtu.be", "facebook.com", "fb.watch", "instagram.com", "tiktok.com", "x.com", "twitter.com")

    /** Für normale Webseiten anbieten (große Plattformen haben eigene Wege). */
    fun offerFor(url: String): Boolean {
        val h = NjHabits.host(url)
        return h.isNotEmpty() && known.none { h == it || h.endsWith(".$it") }
    }

    fun scan(url: String): List<Item> {
        val info = DownloadUtil.getPlaylistOrVideoInfo(url, DownloadUtil.DownloadPreferences.createFromPreferences().copy(downloadPlaylist = true)).getOrThrow()
        return when (info) {
            is PlaylistResult -> info.entries.orEmpty().mapIndexedNotNull { i, e ->
                val u = e.url ?: return@mapIndexedNotNull null
                Item(u, e.title?.takeIf { it.isNotBlank() } ?: "Video ${i + 1}", e.duration?.toInt() ?: 0)
            }
            is VideoInfo -> listOf(Item(info.webpageUrl ?: url, info.title, info.duration?.toInt() ?: 0))
            else -> emptyList()
        }
    }
}

@Composable
fun NjPageVideosDialog(url: String, audio: Boolean, onDismiss: () -> Unit, onDownload: (List<String>) -> Unit) {
    val c = LocalGlassColors.current
    var items by remember { mutableStateOf<List<NjPageVideos.Item>?>(null) }
    var failed by remember { mutableStateOf(false) }
    val picked = remember { mutableStateListOf<Int>() }
    LaunchedEffect(url) {
        val r = withContext(Dispatchers.IO) { runCatching { NjPageVideos.scan(url) } }
        items = r.getOrDefault(emptyList())
        failed = r.isFailure
        picked.clear(); picked.addAll(items.orEmpty().indices)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.glassStrong,
        title = { Text("🔎 " + stringResource(R.string.nj_page_videos), color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp) },
        text = {
            val list = items
            when {
                list == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(22.dp), color = GlassPalette.Gold, strokeWidth = 2.5.dp)
                    Text("  " + stringResource(R.string.nj_page_scanning), color = c.inkSoft, fontSize = 14.sp)
                }
                list.isEmpty() -> Text(stringResource(if (failed) R.string.nj_page_failed else R.string.nj_page_none), color = c.inkSoft, fontSize = 14.sp)
                else -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.nj_page_found, list.size), color = c.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text(
                            stringResource(if (picked.size == list.size) R.string.nj_page_none_sel else R.string.nj_page_all),
                            color = GlassPalette.Teal, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                                if (picked.size == list.size) picked.clear() else { picked.clear(); picked.addAll(list.indices) }
                            }.padding(6.dp),
                        )
                    }
                    LazyColumn(Modifier.heightIn(max = 340.dp)) {
                        itemsIndexed(list) { i, it ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { if (i in picked) picked.remove(i) else picked.add(i) },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(i in picked, { if (i in picked) picked.remove(i) else picked.add(i) }, colors = CheckboxDefaults.colors(checkedColor = GlassPalette.Gold))
                                Column(Modifier.weight(1f)) {
                                    Text(it.title, color = c.ink, fontSize = 13.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                                    val t = NjSearch.time(it.duration)
                                    if (t.isNotEmpty()) Text(t, color = c.inkSoft, fontSize = 11.5.sp)
                                }
                            }
                        }
                    }
                    GlassPrimaryButton(
                        "⬇  " + stringResource(R.string.nj_page_download, picked.size),
                        Modifier.fillMaxWidth().padding(top = 6.dp),
                        tint = if (audio) GlassTint.Gold else GlassTint.Teal,
                    ) {
                        if (picked.isNotEmpty()) onDownload(picked.sorted().map { list[it].url })
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = c.inkSoft) } },
    )
}
