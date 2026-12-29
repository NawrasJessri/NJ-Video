package com.junkfood.seal.ui.page.nj

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import android.content.Intent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.download.Task.DownloadState
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassIcon
import com.junkfood.seal.ui.glass.GlassPageTitle
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.makeToast
import org.koin.compose.koinInject

@Composable
fun NjDownloadsPage(
    bottomPadding: Dp,
    onOpenHistory: () -> Unit,
    onPlay: (path: String, title: String) -> Unit = { _, _ -> },
    onOpenFavorites: () -> Unit = {},
    downloader: DownloaderV2 = koinInject(),
    onOpenTrash: () -> Unit = {},
    onGoHome: (() -> Unit)? = null,
) {
    val c = LocalGlassColors.current
    val context = LocalContext.current
    val taskMap = downloader.getTaskStateMap()
    val trashCount by androidx.compose.runtime.produceState(0) { value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { NjTrash.size(context) } }
    val tasks = taskMap.toList().sortedByDescending { it.first.timeCreated }
    val later by NjLater.items.collectAsState()
    LaunchedEffect(Unit) { runCatching { NjLater.refresh() } }

    // 4.20.0 (Plan 2): Kopfzeile und Kacheln bleiben stehen – nur die Liste scrollt
    androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().statusBarsPadding()) {
    androidx.compose.foundation.layout.Column(
        Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        run {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassPageTitle(stringResource(R.string.nj_tab_downloads), Modifier.weight(1f))
                val running = tasks.filter { it.second.downloadState is DownloadState.Cancelable }
                val paused = tasks.filter { it.second.downloadState is DownloadState.Restartable }
                if (running.isNotEmpty())
                    SmallGlassAction(Icons.Outlined.Pause, GlassTint.Gold) {
                        running.forEach { downloader.cancel(it.first) }
                    }
                else if (paused.isNotEmpty())
                    SmallGlassAction(Icons.Outlined.PlayArrow, GlassTint.Teal) {
                        paused.forEach { downloader.restart(it.first) }
                    }
                androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp))
                if (tasks.any { it.second.downloadState is DownloadState.Completed })
                    SmallGlassAction(Icons.Outlined.CleaningServices, GlassTint.Teal) {
                        tasks
                            .filter { it.second.downloadState is DownloadState.Completed }
                            .forEach { downloader.remove(it.first) }
                    }
            }
        }
        // 4.13.0 (weniger Scrollen): Verlauf · Favoriten · Papierkorb als eine Reihe kompakter Kacheln
        run {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NjFilesTile(Icons.Outlined.History, GlassTint.Navy, stringResource(R.string.nj_history), null, Modifier.weight(1f), onOpenHistory)
                NjFilesTile(Icons.Outlined.Star, GlassTint.Gold, stringResource(R.string.nj_tab_favorites), null, Modifier.weight(1f), onOpenFavorites)
                if (trashCount > 0)
                    NjFilesTile(Icons.Outlined.DeleteOutline, GlassTint.Rose, stringResource(R.string.nj_trash), "$trashCount", Modifier.weight(1f), onOpenTrash)
            }
        }
    }
    LazyColumn(
        modifier = Modifier.fillMaxWidth().weight(1f),
        contentPadding =
            PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = bottomPadding + 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 4.9.0: ein Fenster für alle Fehler
        val failedN = tasks.count { it.second.downloadState is DownloadState.Error }
        if (failedN >= 2)
            item {
                var errs by remember { mutableStateOf(false) }
                GlassCard(Modifier.fillMaxWidth(), onClick = { errs = true }) {
                    Text(
                        "⚠️ " + stringResource(R.string.nj_errs_open, failedN),
                        color = Color(0xFFE0426B), fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(14.dp),
                    )
                }
                if (errs) NjErrorsDialog(downloader) { errs = false }
            }
        // 3.4.0: „Später laden“ – wartende Links
        if (later.isNotEmpty())
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("⏰ " + stringResource(R.string.nj_later_list, later.size), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        later.forEach { it0 ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(if (it0.mode == NjLater.MODE_WIFI) "📶" else "🌙", fontSize = 16.sp)
                                Text(
                                    (if (it0.audio) "🎵 " else "🎬 ") + it0.url,
                                    color = c.inkSoft, fontSize = 12.sp, maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text("⬇", color = GlassPalette.Teal, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp)).clickable { NjLater.startNow(it0); NjLater.schedule(context) }.padding(6.dp))
                                Text("✕", color = c.inkSoft, fontSize = 16.sp,
                                    modifier = Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp)).clickable { NjLater.remove(it0); NjLater.schedule(context) }.padding(6.dp))
                            }
                        }
                    }
                }
            }
        if (tasks.isEmpty()) {
            item {
                // 4.25.0 (Entwurf 8): lebendiger leerer Zustand mit Weg zurück zur Startseite
                NjEmptyState(
                    Icons.Rounded.Download, GlassTint.Blue,
                    stringResource(R.string.nj_empty_files_title),
                    stringResource(R.string.nj_downloads_empty_desc),
                    action = onGoHome?.let { stringResource(R.string.nj_empty_go_home) },
                    onAction = onGoHome,
                )
            }
        }
        // 4.25.0 (Entwurf 13): wartende Downloads – lange drücken und verschieben
        val waiting = NjQueueOrder.sort(
            tasks.filter { it.second.downloadState == DownloadState.Idle || it.second.downloadState == DownloadState.ReadyWithInfo },
            { it.first.id }, { it.first.timeCreated },
        )
        if (waiting.size >= 2)
            item(key = "nj-waiting") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("⇅  " + stringResource(R.string.nj_queue_reorder_hint), color = c.inkSoft, fontSize = 12.5.sp, modifier = Modifier.padding(horizontal = 6.dp))
                    NjReorderColumn(waiting, key = { it.first.id }, onMove = { l -> NjQueueOrder.set(l.map { it.first.id }) }) { (task, state), _ ->
                        NjTaskItem(
                            task = task,
                            state = state,
                            onPause = { downloader.cancel(task) },
                            onResume = { downloader.restart(task) },
                            onDelete = { downloader.cancel(task); downloader.remove(task) },
                            onOpen = { path -> onPlay(path, state.viewState.title) },
                            onShare = { path -> njSharePaths(context, listOf(path)) },
                        )
                    }
                }
            }
        val waitIds = if (waiting.size >= 2) waiting.map { it.first.id }.toSet() else emptySet()
        items(tasks.filter { it.first.id !in waitIds }, key = { it.first.id }) { (task, state) ->
            NjTaskItem(
                task = task,
                state = state,
                onPause = { downloader.cancel(task) },
                onResume = { downloader.restart(task) },
                onDelete = {
                    if (state.downloadState is DownloadState.Cancelable) downloader.cancel(task)
                    downloader.remove(task)
                },
                onOpen = { path -> onPlay(path, state.viewState.title) },
                onShare = { path -> njSharePaths(context, listOf(path)) },
            )
        }
    }
    }
}

@Composable
private fun SmallGlassAction(icon: ImageVector, tint: GlassTint, onClick: () -> Unit) {
    val view = LocalView.current
    Box(
        Modifier.clip(RoundedCornerShape(14.dp)).clickable {
            view.slightHapticFeedback()
            onClick()
        }
    ) {
        GlassIcon(icon, tint, size = 40.dp)
    }
}

@Composable
private fun NjTaskItem(
    task: Task,
    state: Task.State,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onDelete: () -> Unit,
    onOpen: (String) -> Unit,
    onShare: (String) -> Unit,
) {
    val c = LocalGlassColors.current
    val ds = state.downloadState
    val isAudio = task.preferences.extractAudio
    val title = state.viewState.title.ifEmpty { task.url }

    GlassCard(Modifier.fillMaxWidth().animateContentSize()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    Modifier.size(width = 84.dp, height = 52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                if (isAudio) listOf(GlassTint.Gold.c1, GlassTint.Gold.c2)
                                else listOf(Color(0xFF355C9A), GlassPalette.Navy)
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (isAudio) Icons.Outlined.MusicNote else Icons.Outlined.Videocam,
                        null,
                        tint = Color.White,
                    )
                    val thumb = state.viewState.thumbnailUrl
                    if (!thumb.isNullOrEmpty() && !isAudio)
                        AsyncImageImpl(
                            model = thumb,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    // 4.18.0 (Entwurf „أ“): TikTok ohne Wasserzeichen
                    if (!isAudio && NjTikTok.isTikTok(task.url))
                        Text(
                            "✓ " + stringResource(R.string.nj_tt_badge),
                            color = Color.White,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            modifier = Modifier.align(Alignment.TopStart).padding(3.dp).clip(RoundedCornerShape(6.dp))
                                .background(Color(0xE61E9E55)).padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    // 4.19.0 (Entwurf „ج“): Liedfassung statt Clip
                    if (isAudio && ds is DownloadState.Completed && remember(task.url, ds) { NjSongSwap.isSong(task.url) })
                        Text(
                            "🎵 " + stringResource(R.string.nj_song_badge),
                            color = Color(0xFF0B1526),
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            modifier = Modifier.align(Alignment.TopStart).padding(3.dp).clip(RoundedCornerShape(6.dp))
                                .background(Color(0xF2F2C66D)).padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    // 4.2.0: „Weiterschauen“ – gesehener Anteil als Balken unten im Vorschaubild
                    val watched = (ds as? DownloadState.Completed)?.filePath?.let { remember(it) { NjWatched.progress(it) } }
                    if (watched != null)
                        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color.Black.copy(alpha = .45f))) {
                            Box(Modifier.fillMaxWidth(watched).height(4.dp).background(Color(0xFFFF4D4D)))
                        }
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        color = c.ink,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        statusText(ds, isAudio, task),
                        color = statusColor(ds, c.inkSoft),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (ds is DownloadState.Error) NjErrorHint(NjError.of(ds.throwable), onResume, task.url)
            when (ds) {
                is DownloadState.Running ->
                    GlassProgressBar(progress = ds.progress)
                is DownloadState.FetchingInfo,
                DownloadState.Idle,
                DownloadState.ReadyWithInfo -> GlassProgressBar(progress = -1f)
                is DownloadState.Canceled -> ds.progress?.let { GlassProgressBar(it, paused = true) }
                else -> {}
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                when (ds) {
                    is DownloadState.Running,
                    is DownloadState.FetchingInfo ->
                        TaskButton(Icons.Outlined.Pause, R.string.nj_pause, GlassTint.Gold, onPause)
                    is DownloadState.Canceled,
                    is DownloadState.Error ->
                        TaskButton(
                            Icons.Outlined.PlayArrow,
                            R.string.resume,
                            GlassTint.Teal,
                            onResume,
                        )
                    is DownloadState.Completed -> {
                        ds.filePath?.let { path ->
                            TaskButton(
                                Icons.Outlined.PlayArrow,
                                R.string.nj_open,
                                GlassTint.Blue,
                            ) {
                                onOpen(path)
                            }
                            TaskButton(Icons.Outlined.Share, R.string.share, GlassTint.Violet) {
                                onShare(path)
                            }
                            // 4.9.0: „أين حُفظ؟“
                            var where by remember { mutableStateOf(false) }
                            TaskButton(Icons.Outlined.FolderOpen, R.string.nj_where_saved, GlassTint.Navy) { where = true }
                            if (where) NjWhereDialog(path) { where = false }
                            // 3.6.0: Audio direkt in „قوائمي“ legen
                            if (isAudioFile(path)) {
                                var addList by remember { mutableStateOf(false) }
                                TaskButton(Icons.AutoMirrored.Outlined.PlaylistAdd, R.string.nj_add_to_playlist, GlassTint.Teal) { addList = true }
                                if (addList) NjAddToListSheet(listOf(path)) { addList = false }
                            }
                        }
                    }
                    else -> {}
                }
                TaskButton(Icons.Outlined.DeleteOutline, R.string.delete, GlassTint.Rose, onDelete)
            }
        }
    }
}

@Composable
private fun statusText(ds: DownloadState, isAudio: Boolean, task: Task): String {
    val type =
        if (isAudio) "MP3"
        else
            NjQuality.entries.firstOrNull { it.code == task.preferences.videoResolution }?.label
                ?: stringResource(R.string.nj_video)
    val s =
        when (ds) {
            DownloadState.Idle,
            DownloadState.ReadyWithInfo -> stringResource(R.string.nj_status_waiting)
            is DownloadState.FetchingInfo -> stringResource(R.string.nj_status_fetching)
            is DownloadState.Running ->
                if (ds.progress >= 0) "${(ds.progress * 100).toInt()} %  ${ds.progressText}"
                else stringResource(R.string.nj_status_fetching)
            is DownloadState.Canceled -> stringResource(R.string.nj_status_paused)
            is DownloadState.Error -> stringResource(R.string.nj_status_error)
            is DownloadState.Completed -> stringResource(R.string.nj_status_done)
        }
    return "$type · $s"
}

private fun statusColor(ds: DownloadState, default: Color): Color =
    when (ds) {
        is DownloadState.Error -> Color(0xFFE0426B)
        is DownloadState.Completed -> GlassPalette.Teal
        else -> default
    }

@Composable
private fun TaskButton(icon: ImageVector, label: Int, tint: GlassTint, onClick: () -> Unit) {
    val view = LocalView.current
    Box(
        Modifier.clip(RoundedCornerShape(14.dp)).clickable {
            view.slightHapticFeedback()
            onClick()
        }
    ) {
        GlassIcon(icon, tint, size = 40.dp, contentDescription = stringResource(label))
    }
}

/** Fortschrittsbalken mit sanfter Animation und Glanzlauf; -1 = unbestimmt. */
@Composable
fun GlassProgressBar(progress: Float, modifier: Modifier = Modifier, paused: Boolean = false) {
    val c = LocalGlassColors.current
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), tween(450), label = "prog")
    val transition = rememberInfiniteTransition(label = "shine")
    val shift by
        transition.animateFloat(
            initialValue = -1f,
            targetValue = 2f,
            animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
            label = "shift",
        )
    val brush =
        if (paused) Brush.horizontalGradient(listOf(GlassTint.Slate.c1, GlassTint.Slate.c2))
        else Brush.horizontalGradient(listOf(GlassPalette.Teal, Color(0xFF5AA9FF)))
    BoxWithConstraints(
        modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(9.dp)).background(c.chip)
    ) {
        val fraction = if (progress < 0) .35f else animated
        val barWidth = maxWidth * fraction
        val offset = if (progress < 0) maxWidth * ((shift + 1f) / 3f * 1.35f - .35f) else 0.dp
        Box(
            Modifier.offset(x = offset)
                .width(barWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(9.dp))
                .background(brush)
        ) {
            if (!paused && progress >= 0)
                Box(
                    Modifier.fillMaxHeight()
                        .width(40.dp)
                        .offset(x = barWidth * shift.coerceIn(-1f, 1f))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = .55f),
                                    Color.Transparent,
                                )
                            )
                        )
                )
        }
    }
}


/** Verständliche Fehlerursache mit nächstem Schritt und ggf. „Download-Werkzeug aktualisieren“. */
@Composable
private fun NjErrorHint(err: NjError, onRetry: () -> Unit, url: String = "") {
    val c = LocalGlassColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var busy by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFFE0426B).copy(alpha = .10f)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text("⚠ " + stringResource(err.reason), color = Color(0xFFE0426B), fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text("💡 " + stringResource(err.fix), color = c.ink, fontSize = 12.5.sp)
        // 4.9.0: im eigenen Browser öffnen und „نزّل ما يُعرض“
        if (url.startsWith("http") && err != NjError.Network && err != NjError.Storage)
            Text(
                "🌐 " + stringResource(R.string.nj_web_open),
                color = GlassPalette.Teal,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { NjWebActivity.open(context, url) }.padding(vertical = 4.dp, horizontal = 2.dp),
            )
        if (err.canUpdateTool)
            Text(
                if (busy) "⏳ " + stringResource(R.string.nj_err_updating) else "🔄 " + stringResource(R.string.nj_err_update_tool),
                color = GlassPalette.Teal,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                    if (busy) return@clickable
                    busy = true
                    scope.launch {
                        val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            runCatching { com.junkfood.seal.util.UpdateUtil.updateYtDlp() }.isSuccess
                        }
                        busy = false
                        com.junkfood.seal.util.ToastUtil.makeToast(context.getString(if (ok) R.string.nj_ytdlp_updated else R.string.nj_ytdlp_failed))
                        if (ok) onRetry()
                    }
                }.padding(vertical = 4.dp, horizontal = 2.dp),
            )
    }
}

/** 4.13.0: kompakte Kachel (Symbol, Name, optional Zahl) für „ملفاتي“. */
@Composable
private fun NjFilesTile(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: GlassTint, title: String, badge: String?, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalGlassColors.current
    GlassCard(modifier, shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp), onClick = onClick) {
        // 4.14.1: kompakter (Symbol 30 dp, weniger Innenabstand) – mehr Platz für die Downloads
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Box {
                GlassIcon(icon, tint, size = 30.dp)
                if (badge != null)
                    Text(
                        badge, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.align(Alignment.TopEnd).clip(androidx.compose.foundation.shape.CircleShape)
                            .background(Color(0xFFE0426B)).padding(horizontal = 5.dp, vertical = 1.dp),
                    )
            }
            Text(title, color = c.ink, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, lineHeight = 16.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2)
        }
    }
}
