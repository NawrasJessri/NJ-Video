package com.junkfood.seal.ui.page.nj

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateInt
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Sortierung des Download-Verlaufs. */
enum class NjSort(val label: Int) {
    Newest(R.string.nj_sort_newest),
    Oldest(R.string.nj_sort_oldest),
    Largest(R.string.nj_sort_largest),
    Name(R.string.nj_sort_name),
    MostPlayed(R.string.nj_sort_played);

    companion object {
        /**
         * Sortiert eine Liste in Datenbank-Reihenfolge (älteste zuerst). [size] und [plays] werden nur
         * für die jeweilige Sortierung abgefragt.
         */
        fun apply(
            list: List<DownloadedVideoInfo>,
            sort: NjSort,
            size: (String) -> Long = { runCatching { File(it).length() }.getOrDefault(0L) },
            plays: (String) -> Int = { NjPlays.all()[it]?.count ?: 0 },
        ): List<DownloadedVideoInfo> =
            when (sort) {
                Newest -> list.reversed()
                Oldest -> list
                Largest -> list.reversed().map { it to size(it.videoPath) }.sortedByDescending { it.second }.map { it.first }
                Name -> list.sortedBy { it.videoTitle.trim().lowercase() }
                MostPlayed -> list.reversed().map { it to plays(it.videoPath) }.sortedByDescending { it.second }.map { it.first }
            }
    }
}

/** Gemerkte Ansicht (Raster/Liste) und Sortierung. */
object NjHistoryPrefs {
    private const val GRID = "nj_history_grid"
    private const val SORT = "nj_history_sort"

    fun grid() = runCatching { GRID.getBoolean(true) }.getOrDefault(true)

    fun setGrid(on: Boolean) = runCatching { GRID.updateBoolean(on) }

    fun sort(): NjSort = runCatching { NjSort.entries[SORT.getInt(0)] }.getOrDefault(NjSort.Newest)

    fun setSort(s: NjSort) = runCatching { SORT.updateInt(s.ordinal) }
}

/** Vorschaubild + Dauer aus der Datei (für Einträge ohne Online-Vorschau), mit kleinem Speicher. */
object NjLocalThumb {
    data class Meta(val frame: Bitmap?, val durationMs: Long)

    private val cache = LruCache<String, Meta>(80)

    fun cached(path: String): Meta? = cache.get(path)

    fun load(path: String, wantFrame: Boolean): Meta {
        cache.get(path)?.let { if (it.frame != null || !wantFrame) return it }
        val m =
            runCatching {
                    val r = MediaMetadataRetriever()
                    try {
                        r.setDataSource(path)
                        val d = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                        val f =
                            if (!wantFrame) null
                            else if (Build.VERSION.SDK_INT >= 27)
                                r.getScaledFrameAtTime(
                                    (d / 5).coerceAtMost(4000) * 1000,
                                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                                    360,
                                    220,
                                )
                            else r.getFrameAtTime((d / 5).coerceAtMost(4000) * 1000)
                        Meta(f ?: if (wantFrame) runCatching { r.embeddedPicture?.let { decode(it) } }.getOrNull() else null, d)
                    } finally {
                        runCatching { r.release() }
                    }
                }
                .getOrDefault(Meta(null, 0L))
        cache.put(path, m)
        return m
    }

    private fun decode(bytes: ByteArray): Bitmap? =
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 })

    /** „3:07“ bzw. „1:02:05“. */
    fun format(ms: Long): String {
        if (ms <= 0) return ""
        val s = ms / 1000
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
    }
}

/** Mehrere Dateien auf einmal teilen. */
fun njShareMany(context: Context, infos: List<DownloadedVideoInfo>) = njSharePaths(context, infos.map { it.videoPath })

/** Großes Vorschaubild mit Typ-Zeichen und Dauer (Raster-Karte). */
@Composable
fun NjGridThumb(info: DownloadedVideoInfo, modifier: Modifier = Modifier) {
    val c = LocalGlassColors.current
    val audio = info.isAudio()
    val online = info.thumbnailUrl.startsWith("http")
    val meta by
        produceState(NjLocalThumb.cached(info.videoPath), info.videoPath) {
            if (value == null || (!online && value?.frame == null))
                value = withContext(Dispatchers.IO) { NjLocalThumb.load(info.videoPath, wantFrame = !online) }
        }
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(16f / 10f)
            .njShared(njMediaKey(info.videoPath))
            .clip(shape)
            .background(
                Brush.linearGradient(
                    if (audio) listOf(GlassTint.Gold.c1, GlassTint.Gold.c2) else listOf(Color(0xFF355C9A), GlassPalette.Navy)
                )
            )
            .border(1.dp, c.stroke, shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (audio) Icons.Outlined.MusicNote else Icons.Outlined.Videocam,
            null,
            tint = Color.White.copy(alpha = .9f),
            modifier = Modifier.size(34.dp),
        )
        val frame = meta?.frame
        if (online)
            AsyncImageImpl(
                model = info.thumbnailUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        else if (frame != null)
            Image(frame.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        // Typ-Zeichen oben
        Box(
            Modifier.align(Alignment.TopStart)
                .padding(6.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = .55f))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                when {
                    NjLessons.isLesson(info) -> "📚"
                    audio -> "🎵"
                    else -> "🎬"
                },
                fontSize = 11.sp,
            )
        }
        // Dauer unten
        val d = NjLocalThumb.format(meta?.durationMs ?: 0L)
        if (d.isNotEmpty())
            Box(
                Modifier.align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = .62f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(d, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        // Weiterschauen-Balken
        NjWatched.progress(info.videoPath)?.let { p ->
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth()) {
                Box(Modifier.fillMaxWidth().height(3.dp).background(Color.White.copy(alpha = .25f)))
                Box(Modifier.fillMaxWidth(p).height(3.dp).background(GlassPalette.Gold))
            }
        }
    }
}

/** Auswahl-Häkchen (Kreis) für den Mehrfach-Modus. */
@Composable
fun NjSelectMark(selected: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(if (selected) GlassPalette.Gold else Color.Black.copy(alpha = .35f))
            .border(2.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}

/** Karte im Raster: Vorschau, Titel, Größe/Quelle und Menü (⋮). */
@Composable
fun NjGridCard(
    info: DownloadedVideoInfo,
    selecting: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onTools: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    star: @Composable () -> Unit = { NjFavoriteStar(info) },
    onCaption: (() -> Unit)? = null,
) {
    val c = LocalGlassColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val hasCap = remember(info.videoPath) { onCaption != null && NjCaption.has(context, info.videoPath) }
    val size = remember(info.videoPath) { runCatching { File(info.videoPath).length() }.getOrDefault(0L) }
    var guarded by remember(info.videoPath) { mutableStateOf(NjProtect.isProtected(info.videoPath)) }
    GlassCard(
        Modifier.fillMaxWidth()
            .then(if (selected) Modifier.border(2.dp, GlassPalette.Gold, RoundedCornerShape(20.dp)) else Modifier),
        shape = RoundedCornerShape(20.dp),
        onClick = onClick,
        onLongClick = onLongClick,
    ) {
        Box {
            NjGridThumb(info, Modifier.padding(6.dp))
            if (selecting) NjSelectMark(selected, Modifier.align(Alignment.TopEnd).padding(12.dp))
        }
        Column(Modifier.padding(start = 10.dp, end = 4.dp, bottom = 6.dp)) {
            Text(
                (if (guarded) "🛡 " else "") + NjTitle.clean(info.videoTitle),
                color = c.ink,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                minLines = 2,
                lineHeight = 17.sp,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    listOf(formatSize(size), info.videoAuthor.takeIf { it.isNotBlank() && it != "null" })
                        .filterNotNull()
                        .joinToString(" · "),
                    color = c.inkSoft,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (!selecting && hasCap) NjCaptionChip { onCaption?.invoke() }
                if (!selecting) {
                    var menu by remember { mutableStateOf(false) }
                    Box {
                        Box(
                            Modifier.size(32.dp).clip(CircleShape).clickable { menu = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Outlined.MoreVert, stringResource(R.string.nj_more_actions), tint = c.inkSoft)
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { star() }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.nj_tools)) },
                                leadingIcon = { Icon(Icons.Outlined.AutoFixHigh, null) },
                                onClick = { menu = false; onTools() },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.share)) },
                                leadingIcon = { Icon(Icons.Outlined.Share, null) },
                                onClick = { menu = false; onShare() },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.nj_select)) },
                                leadingIcon = { Icon(Icons.Rounded.Check, null) },
                                onClick = { menu = false; onLongClick() },
                            )
                            // 4.9.0: NJ Smart Source + NJ Original Protect
                            if (info.videoUrl.startsWith("http")) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.nj_open_source)) },
                                    onClick = { menu = false; njOpenSource(context, info.videoUrl) },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.nj_redownload)) },
                                    onClick = { menu = false; NjBus.sharedUrl.value = info.videoUrl },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(if (guarded) R.string.nj_protect_off else R.string.nj_protect_on)) },
                                onClick = {
                                    menu = false
                                    guarded = NjProtect.toggle(info.videoPath)
                                    com.junkfood.seal.util.ToastUtil.makeToast(context.getString(if (guarded) R.string.nj_protect_done else R.string.nj_protect_undone))
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.delete)) },
                                leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null) },
                                onClick = { menu = false; onDelete() },
                            )
                        }
                    }
                }
            }
        }
    }
}
