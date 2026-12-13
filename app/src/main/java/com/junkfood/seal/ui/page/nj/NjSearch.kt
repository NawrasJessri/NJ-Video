package com.junkfood.seal.ui.page.nj

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateString
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** 3.5.0: „Suchen und laden ohne Link“ (Entwurf أ) – YouTube-Suche über yt-dlp, Ergebnisse mit Video/Audio-Knöpfen. */
object NjSearch {
    data class Hit(val url: String, val title: String, val channel: String, val duration: Int, val thumb: String?)

    private const val RECENT = "nj_search_recent"
    private val json = Json { ignoreUnknownKeys = true }

    /** Text ohne Link und lang genug → als Suche verstehen. */
    fun isQuery(text: String, hasUrls: Boolean) = !hasUrls && text.trim().length >= 2 && !text.trim().startsWith("http")

    fun search(query: String, count: Int = 12): List<Hit> {
        val req = YoutubeDLRequest("ytsearch$count:${query.trim()}")
        req.addOption("--flat-playlist")
        req.addOption("--dump-single-json")
        req.addOption("--socket-timeout", "10")
        val out = YoutubeDL.getInstance().execute(req, "nj_search").out
        return parse(out)
    }

    fun parse(out: String): List<Hit> =
        runCatching {
            json.parseToJsonElement(out).jsonObject["entries"]?.jsonArray?.mapNotNull { e ->
                val o = e.jsonObject
                fun s(k: String) = o[k]?.jsonPrimitive?.contentOrNull
                val id = s("id") ?: return@mapNotNull null
                val url = s("url")?.takeIf { it.startsWith("http") } ?: "https://www.youtube.com/watch?v=$id"
                val thumb = (o["thumbnails"]?.jsonArray?.lastOrNull() as? JsonObject)?.get("url")?.jsonPrimitive?.contentOrNull
                    ?: "https://i.ytimg.com/vi/$id/mqdefault.jpg"
                Hit(
                    url = url,
                    title = s("title").orEmpty(),
                    channel = s("channel") ?: s("uploader").orEmpty(),
                    duration = o["duration"]?.jsonPrimitive?.doubleOrNull?.toInt() ?: 0,
                    thumb = thumb,
                )
            }.orEmpty()
        }.getOrDefault(emptyList())

    fun recent(): List<String> = runCatching { RECENT.getString("").split('\n').filter { it.isNotBlank() } }.getOrDefault(emptyList())

    fun remember(q: String) {
        val list = (listOf(q.trim()) + recent().filterNot { it.equals(q.trim(), true) }).take(6)
        RECENT.updateString(list.joinToString("\n"))
    }

    fun time(sec: Int): String = if (sec <= 0) "" else if (sec >= 3600) "%d:%02d:%02d".format(java.util.Locale.US, sec / 3600, sec / 60 % 60, sec % 60) else "%d:%02d".format(java.util.Locale.US, sec / 60, sec % 60)
}

@Composable
fun NjSearchResults(
    loading: Boolean,
    error: Boolean,
    hits: List<NjSearch.Hit>,
    onVideo: (NjSearch.Hit) -> Unit,
    onAudio: (NjSearch.Hit) -> Unit,
) {
    val c = LocalGlassColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when {
            loading -> NjSkeletonRows(3)
            error -> Text(stringResource(R.string.nj_search_error), color = c.inkSoft, fontSize = 14.sp, modifier = Modifier.padding(8.dp))
            hits.isEmpty() -> {}
            else -> hits.forEach { h -> NjSearchRow(h, { onVideo(h) }, { onAudio(h) }) }
        }
    }
}

@Composable
private fun NjSearchRow(h: NjSearch.Hit, onVideo: () -> Unit, onAudio: () -> Unit) {
    val c = LocalGlassColors.current
    GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(112.dp, 66.dp).clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF2F6FE0), Color(0xFF6A4FE0)))),
            ) {
                if (!h.thumb.isNullOrEmpty())
                    AsyncImageImpl(model = h.thumb, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                val t = NjSearch.time(h.duration)
                if (t.isNotEmpty())
                    Text(
                        t, color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.BottomStart).padding(4.dp).clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = .6f)).padding(horizontal = 5.dp),
                    )
            }
            Column(Modifier.weight(1f)) {
                Text(h.title, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 19.sp)
                if (h.channel.isNotEmpty())
                    Text(h.channel, color = c.inkSoft, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NjPill("🎬 " + stringResource(R.string.nj_video_short), listOf(Color(0xFF5AA9FF), Color(0xFF1F5FD1)), onVideo)
                    NjPill("🎵 " + stringResource(R.string.nj_audio_short), listOf(Color(0xFF48D6C5), Color(0xFF128A86)), onAudio)
                    val ctx = androidx.compose.ui.platform.LocalContext.current
                    NjPill("▶ " + stringResource(R.string.nj_listen), listOf(Color(0xFFFFD774), Color(0xFFE9A93A))) {
                        val (artist, title) = NjTrackMeta.split(h.title, h.channel)
                        njListen(ctx, h.url, title, artist, h.thumb.orEmpty())
                    }
                }
            }
        }
    }
}

@Composable
private fun NjPill(text: String, colors: List<Color>, onClick: () -> Unit) {
    Text(
        text,
        color = Color.White,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.ExtraBold,
        maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(colors)).clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

@Composable
fun NjRecentSearches(onPick: (String) -> Unit) {
    val c = LocalGlassColors.current
    val list = androidx.compose.runtime.remember { NjSearch.recent() }
    if (list.isEmpty()) return
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        list.forEach { q ->
            Text(
                "🕘 $q", color = c.ink, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(c.chip).clickable { onPick(q) }.padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
    }
}
