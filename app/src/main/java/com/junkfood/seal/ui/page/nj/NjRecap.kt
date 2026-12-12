package com.junkfood.seal.ui.page.nj

import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.component.NjAvatar
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassPrimaryButton
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.util.DatabaseUtil
import java.io.File
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** 4.0: „Dein Jahr mit NJ Video“ – wird nur auf dem Gerät berechnet, nichts wird gesendet. */
object NjRecap {
    data class Data(
        val year: Int,
        val videos: Int,
        val audios: Int,
        val bytes: Long,
        val topSource: String?,
        val topSong: String?,
        val topSongPlays: Int,
        val plays: Int,
        val busiestMonth: Int?,
    )

    fun year(now: Long = System.currentTimeMillis()) = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.YEAR)

    /** Monat (0–11) aus einem Zeitstempel. */
    private fun cal(t: Long) = Calendar.getInstance().apply { timeInMillis = t }

    fun compute(
        history: List<DownloadedVideoInfo>,
        plays: Map<String, NjPlay>,
        year: Int,
        modified: (String) -> Long = { File(it).lastModified() },
        size: (String) -> Long = { File(it).length() },
    ): Data {
        val mine = history.filter { modified(it.videoPath).let { t -> t > 0 && cal(t).get(Calendar.YEAR) == year } }
        val (audio, video) = mine.partition { it.isAudio() }
        val topSource =
            mine.map { it.extractor.takeIf { e -> e.isNotBlank() && e != "Unknown" } ?: it.videoAuthor }
                .filter { it.isNotBlank() }
                .groupingBy { it }
                .eachCount()
                .maxByOrNull { it.value }
                ?.key
        val yearPlays = plays.filter { (_, p) -> p.last > 0 && cal(p.last).get(Calendar.YEAR) == year }
        val top = yearPlays.maxByOrNull { it.value.count }
        val titleOf = history.associate { it.videoPath to it.videoTitle }
        val month =
            mine.map { cal(modified(it.videoPath)).get(Calendar.MONTH) }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
        return Data(
            year = year,
            videos = video.size,
            audios = audio.size,
            bytes = mine.sumOf { size(it.videoPath) },
            topSource = topSource,
            topSong = top?.let { titleOf[it.key] ?: File(it.key).nameWithoutExtension },
            topSongPlays = top?.value?.count ?: 0,
            plays = yearPlays.values.sumOf { it.count },
            busiestMonth = month,
        )
    }

    suspend fun load(): Data =
        withContext(Dispatchers.IO) { compute(DatabaseUtil.getDownloadHistoryFlow().first(), NjPlays.all(), year()) }

    /** Im Dezember und Januar auf der Musik-Seite anbieten. */
    fun season(now: Long = System.currentTimeMillis()) = cal(now).get(Calendar.MONTH).let { it == Calendar.DECEMBER || it == Calendar.JANUARY }

    fun shareText(context: Context, d: Data): String =
        buildString {
            appendLine("✨ " + context.getString(R.string.nj_recap_title, d.year.toString()))
            appendLine("🎬 " + context.getString(R.string.nj_recap_videos, d.videos.toString()))
            appendLine("🎵 " + context.getString(R.string.nj_recap_audios, d.audios.toString()))
            d.topSong?.let { appendLine("❤️ " + context.getString(R.string.nj_recap_top_song, it, d.topSongPlays.toString())) }
            appendLine()
            append("NJ Video – https://nawrasjessri.github.io/NJ-Video/")
        }
}

private val monthNames = java.text.DateFormatSymbols.getInstance()

@Composable
fun NjRecapPage(onBack: () -> Unit, preview: NjRecap.Data? = null) {
    val context = LocalContext.current
    val data by produceState(preview) { if (preview == null) value = runCatching { NjRecap.load() }.getOrNull() }
    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF1B1446), Color(0xFF0F2A4A), Color(0xFF0B3B3A))))
    ) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), tint = Color.White) }
                Text("NJ Video", color = Color.White.copy(.8f), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                NjAvatar(size = 34.dp)
            }
            val d = data
            Text(
                stringResource(R.string.nj_recap_title, (d?.year ?: NjRecap.year()).toString()),
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 30.sp,
                lineHeight = 38.sp,
            )
            Text(stringResource(R.string.nj_recap_private), color = Color.White.copy(.7f), fontSize = 13.sp)
            if (d == null) return@Column
            if (d.videos + d.audios == 0) {
                Text(stringResource(R.string.nj_recap_empty), color = Color.White, fontSize = 16.sp, modifier = Modifier.padding(top = 30.dp))
                return@Column
            }
            var i = 0
            RecapTile(i++, GlassTint.Gold, "🎬", "${d.videos}", stringResource(R.string.nj_recap_videos_label))
            RecapTile(i++, GlassTint.Violet, "🎵", "${d.audios}", stringResource(R.string.nj_recap_audios_label))
            RecapTile(i++, GlassTint.Teal, "💾", formatSize(d.bytes), stringResource(R.string.nj_recap_size_label))
            d.topSource?.let { RecapTile(i++, GlassTint.Blue, "🌐", it, stringResource(R.string.nj_recap_source_label)) }
            d.topSong?.let { RecapTile(i++, GlassTint.Rose, "❤️", it, stringResource(R.string.nj_recap_song_label, d.topSongPlays.toString())) }
            if (d.plays > 0) RecapTile(i++, GlassTint.Green, "🎧", "${d.plays}", stringResource(R.string.nj_recap_plays_label))
            d.busiestMonth?.let { RecapTile(i++, GlassTint.Slate, "📅", monthNames.months[it], stringResource(R.string.nj_recap_month_label)) }
            GlassPrimaryButton(stringResource(R.string.share), Modifier.fillMaxWidth(), tint = GlassTint.Gold, icon = Icons.Outlined.Share) {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, NjRecap.shareText(context, d))
                context.startActivity(Intent.createChooser(send, context.getString(R.string.share)))
            }
        }
    }
}

@Composable
private fun RecapTile(index: Int, tint: GlassTint, emoji: String, value: String, label: String) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(120L * index)
        anim.animateTo(1f, tween(500))
    }
    Row(
        Modifier.fillMaxWidth()
            .graphicsLayer {
                alpha = anim.value
                translationY = (1f - anim.value) * 40f
            }
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(tint.c1.copy(alpha = .35f), tint.c2.copy(alpha = .2f))))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(emoji, fontSize = 30.sp)
        Column(Modifier.weight(1f)) {
            Text(value, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(label, color = Color.White.copy(.75f), fontSize = 13.sp)
        }
    }
}

/** Karte auf der Musik-Seite (Dezember/Januar). */
@Composable
fun NjRecapCard(onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF3A2A7A), GlassPalette.Navy, Color(0xFF0B5C57))))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("✨", fontSize = 28.sp)
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.nj_recap_title, NjRecap.year().toString()), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            Text(stringResource(R.string.nj_recap_card), color = Color.White.copy(.75f), fontSize = 12.5.sp, textAlign = TextAlign.Start)
        }
        GlassPrimaryButton(stringResource(R.string.nj_recap_open), tint = GlassTint.Gold, onClick = onOpen)
    }
}
