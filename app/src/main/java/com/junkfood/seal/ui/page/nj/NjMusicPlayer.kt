package com.junkfood.seal.ui.page.nj

import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import kotlinx.coroutines.launch
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.SurroundSound
import androidx.compose.material.icons.outlined.Download
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Loop
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.junkfood.seal.R
import com.junkfood.seal.ui.glass.GlassIcon
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.ToastUtil
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal val Night = Color(0xFF0B1D36)
private val GoldLight = Color(0xFFF6CF72)

/** Nur für Vorschaubilder in Tests. */
internal object NjMusicDebug {
    @Volatile var pos: Long? = null
    @Volatile var karaoke = false
    @Volatile var drive = false
    @Volatile var offline = false
}

/** Zustand des Liedtexts in der Oberfläche. */
sealed interface LyricsUi {
    data object Loading : LyricsUi

    data object None : LyricsUi

    data class Found(val lyrics: NjLyrics.Lyrics) : LyricsUi
}

/** Gemeinsame Live-Daten für Player, Karaoke und Fahrmodus. */
private class MusicUi(
    val path: String,
    val title: String,
    val artist: String,
    val cover: Bitmap?,
    val accent: Color,
    val durationMs: Long,
)

@Composable
private fun rememberMusicUi(): MusicUi? {
    val context = LocalContext.current
    val now by NjMusic.now.collectAsState()
    val n = now ?: return null
    val cv by NjStream.coverVersion.collectAsState()
    val info by
        produceState<NjTrackMeta.Info?>(null, n.path, cv) {
            value = withContext(Dispatchers.IO) { NjTrackMeta.read(context, n.path, NjTrack(n.path, n.title, n.artist)) }
        }
    val accentInt = remember(info) { NjTrackMeta.accent(info?.cover) }
    val accent by animateColorAsState(accentInt?.let { Color(it) } ?: Color(0xFF6A4FE0), tween(700), label = "accent")
    return MusicUi(
        n.path,
        info?.title ?: n.title,
        info?.artist ?: n.artist,
        info?.cover,
        accent,
        info?.durationMs ?: 0L,
    )
}

@Composable
private fun rememberLyrics(ui: MusicUi?, retry: Int): LyricsUi {
    val state by
        produceState<LyricsUi>(LyricsUi.Loading, ui?.path, ui?.title, retry) {
            val u = ui ?: return@produceState
            value = LyricsUi.Loading
            val cached = withContext(Dispatchers.IO) { if (retry == 0) NjLyrics.cached(u.path) else null }
            if (cached != null) {
                value = LyricsUi.Found(cached)
                return@produceState
            }
            if (NjMusicDebug.offline) {
                value = LyricsUi.None
                return@produceState
            }
            val l =
                withContext(Dispatchers.IO) {
                    runCatching { NjLyrics.load(u.path, u.title, u.artist, u.durationMs, network = true, force = retry > 0) }.getOrNull()
                }
            value = if (l != null) LyricsUi.Found(l) else LyricsUi.None
        }
    return state
}

@Composable
private fun rememberPosition(): Long {
    var pos by remember { mutableLongStateOf(NjMusicDebug.pos ?: NjMusic.position()) }
    LaunchedEffect(Unit) {
        while (true) {
            pos = NjMusicDebug.pos ?: NjMusic.position()
            delay(120)
        }
    }
    return pos
}

/** Musik-Player (Entwurf 1أ): Hintergrund in Coverfarbe, synchroner Liedtext, Karaoke per Knopf. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NjMusicPlayerPage(path: String, title: String, onBack: () -> Unit) {
    val context = LocalContext.current
    // Titel starten (nicht neu starten, wenn er schon läuft – z. B. aus dem Mini-Player)
    LaunchedEffect(path) {
        if (NjMusicDebug.offline) return@LaunchedEffect
        val current = NjMusic.now.value?.path
        if (current == path || NjMusic.requested == path) {
            NjMusic.with(context)
            return@LaunchedEffect
        }
        val lib = NjLibrary.audio()
        val idx = lib.indexOfFirst { it.path == path }
        val resume = NjResume.get(path)
        if (idx >= 0) NjMusic.play(context, lib, idx, startMs = resume)
        else NjMusic.play(context, listOf(NjLibrary.trackFor(path, title)), 0, startMs = resume)
        if (resume > 0) ToastUtil.makeToast(context.getString(R.string.nj_resumed_at, formatTime(resume)))
    }
    val ui = rememberMusicUi()
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { NjPlaylists.load() } }
    val playing by NjMusic.playing.collectAsState()
    val repeat by NjMusic.repeat.collectAsState()
    val shuffle by NjMusic.shuffle.collectAsState()
    val pos = rememberPosition()
    var retry by remember { mutableIntStateOf(0) }
    val lyrics = rememberLyrics(ui, retry)
    var showLyrics by remember { mutableStateOf(true) }
    var karaoke by remember { mutableStateOf(NjMusicDebug.karaoke) }
    var drive by remember { mutableStateOf(NjMusicDebug.drive) }
    var eqSheet by remember { mutableStateOf(false) }
    var soundSheet by remember { mutableStateOf(false) }
    var radioSheet by remember { mutableStateOf(false) }
    val downloader: com.junkfood.seal.download.DownloaderV2 = org.koin.compose.koinInject()
    var toolsSheet by remember { mutableStateOf(false) }
    var ringtoneFor by remember { mutableStateOf<Pair<String, String>?>(null) }
    var addSheet by remember { mutableStateOf(false) }
    var sleepSheet by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf<Float?>(null) }
    var speed by remember { mutableFloatStateOf(NjMusic.controller?.playbackParameters?.speed ?: 1f) }
    var pointA by remember { mutableStateOf<Long?>(null) }
    var pointB by remember { mutableStateOf<Long?>(null) }

    // Stelle merken (lange Hörbücher/Kurse) und A–B-Wiederholung
    LaunchedEffect(ui?.path) {
        var tick = 0
        while (true) {
            val a = pointA
            val b = pointB
            val p = NjMusic.position()
            if (a != null && b != null && b > a && p >= b) NjMusic.seekTo(context, a)
            if (++tick % 50 == 0) ui?.let { NjResume.save(it.path, p, NjMusic.duration()) }
            delay(100)
        }
    }
    DisposableEffect(Unit) { onDispose { NjMusic.now.value?.let { NjResume.save(it.path, NjMusic.position(), NjMusic.duration()) } } }

    val accent = ui?.accent ?: Color(0xFF6A4FE0)
    val duration = NjMusic.duration().takeIf { it > 0 } ?: ui?.durationMs ?: 0L

    var tagSheet by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        // 4.19.0 (Entwurf „أ“): bewegter Hintergrund aus dem Cover
        NjCoverBackground(ui?.cover, accent, playing, Modifier.matchParentSize())
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            // Kopfzeile
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Outlined.KeyboardArrowDown, stringResource(R.string.back), tint = Color.White, modifier = Modifier.size(30.dp)) }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.nj_now_playing), color = Color.White.copy(.75f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("NJ Video", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                }
                IconButton(onClick = { drive = true }) { Icon(Icons.Outlined.DirectionsCar, stringResource(R.string.nj_drive_mode), tint = Color.White) }
                IconButton(onClick = { toolsSheet = true }) { Icon(Icons.Outlined.MoreHoriz, stringResource(R.string.nj_tools), tint = Color.White) }
            }
            // Umschalter Cover | Liedtext
            Row(Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(50)).background(Color.White.copy(.12f)).padding(3.dp)) {
                SegChip(stringResource(R.string.nj_view_lyrics), showLyrics) { showLyrics = true }
                SegChip(stringResource(R.string.nj_view_cover), !showLyrics) { showLyrics = false }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(showLyrics to (lyrics is LyricsUi.Found), transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) }, label = "view") { (wantLyrics, has) ->
                    if (wantLyrics && has) LyricsView((lyrics as? LyricsUi.Found)?.lyrics, pos) { NjMusic.seekTo(context, it) }
                    else CoverView(ui, if (wantLyrics) lyrics else null, onRetry = { retry++ }, onDoubleTap = {
                        ui?.let { u ->
                            if (NjStream.isStream(u.path)) return@let
                            NjPlaylists.load()
                            val fav = NjPlaylists.get(NjFavSongs.ID)?.paths?.contains(u.path) == true
                            if (!fav) NjFavSongs.toggle(u.path)
                            ToastUtil.makeToast(context.getString(R.string.nj_fav_added))
                        }
                    })
                }
            }
            // Titelzeile mit Karaoke-Knopf
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.njBreathHalo(playing, 1.25f)) { Thumb(ui?.cover, 46) }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(ui?.title.orEmpty(), color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(ui?.artist.orEmpty(), color = Color.White.copy(.75f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val lists by NjPlaylists.all.collectAsState()
                val fav = ui != null && lists.firstOrNull { it.id == NjFavSongs.ID }?.paths?.contains(ui.path) == true
                val heart by androidx.compose.animation.core.animateFloatAsState(if (fav) 1.15f else 1f, androidx.compose.animation.core.spring(dampingRatio = .35f), label = "heart")
                IconButton(onClick = {
                    ui?.let { u ->
                        NjPlaylists.load()
                        val now = NjFavSongs.toggle(u.path)
                        ToastUtil.makeToast(context.getString(if (now) R.string.nj_fav_added else R.string.nj_fav_removed))
                    }
                }) {
                    Icon(
                        if (fav) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        stringResource(R.string.nj_favorites),
                        tint = if (fav) Color(0xFFFF5A7A) else Color.White,
                        modifier = Modifier.size(26.dp).graphicsLayer { scaleX = heart; scaleY = heart },
                    )
                }
                val synced = (lyrics as? LyricsUi.Found)?.lyrics?.synced == true
                Row(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(if (synced) GoldLight.copy(.22f) else Color.White.copy(.1f))
                        .border(1.dp, if (synced) GoldLight.copy(.7f) else Color.White.copy(.2f), RoundedCornerShape(50))
                        .clickable(enabled = synced) { karaoke = true }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Mic, null, tint = if (synced) GoldLight else Color.White.copy(.5f), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.nj_karaoke), color = if (synced) Color.White else Color.White.copy(.5f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            // Zeitleiste + Knöpfe (immer links→rechts)
            // 4.19.0 (Entwurf „أ“): Nicht-Musik überspringen – Hinweis mit „تراجع“
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                NjSkipToast(ui?.path, duration, Modifier.padding(top = 6.dp))
            }
            val skipSegs by NjMusicSkip.segs.collectAsState()
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    if (skipSegs.first == ui?.path)
                        NjSkipMarks(NjSponsor.usable(skipSegs.second, duration), duration, Modifier.padding(horizontal = 10.dp).padding(top = 8.dp))
                    Slider(
                        value = dragging ?: if (duration > 0) (pos.toFloat() / duration).coerceIn(0f, 1f) else 0f,
                        onValueChange = { dragging = it },
                        onValueChangeFinished = {
                            dragging?.let { NjMusic.seekTo(context, (it * duration).toLong()) }
                            dragging = null
                        },
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = GoldLight, inactiveTrackColor = Color.White.copy(.25f)),
                    )
                    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
                        Text(formatTime(pos), color = Color.White.copy(.7f), fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Text(formatTime(duration), color = Color.White.copy(.7f), fontSize = 12.sp)
                    }
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        RoundBtn(Icons.Outlined.Shuffle, 44, active = shuffle) { NjMusic.toggleShuffle(context) }
                        RoundBtn(Icons.Outlined.SkipPrevious, 54) { NjMusic.prev(context) }
                        Box(Modifier.njBreathHalo(playing)) { PlayBtn(playing, 74) { NjMusic.toggle(context) } }
                        RoundBtn(Icons.Outlined.SkipNext, 54) { NjMusic.next(context) }
                        RoundBtn(if (repeat == Player.REPEAT_MODE_ONE) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat, 44, active = repeat != Player.REPEAT_MODE_OFF) { NjMusic.cycleRepeat(context) }
                    }
                }
            }
            // 4.2: Radio aus diesem Lied
            val isStream = NjStream.isStream(ui?.path)
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(Icons.Outlined.Radio, stringResource(R.string.nj_radio_button), false, Modifier.weight(1f)) { if (ui != null) radioSheet = true }
                if (isStream)
                    Pill(Icons.Outlined.Download, stringResource(R.string.nj_stream_download), true, Modifier.weight(1f)) {
                        ui?.let { u ->
                            NjAutoList.download(downloader, NjStream.known(u.path) ?: NjTrack(u.path, u.title, u.artist))
                            ToastUtil.makeToast(context.getString(R.string.nj_match_queued, 1))
                        }
                    }
            }
            // Zusatz: Ton · Zur Liste · Schlaf-Timer
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val eqOn by NjEq.enabled.collectAsState()
                val normOn by NjSound.normalize.collectAsState()
                Pill(Icons.Outlined.SurroundSound, stringResource(R.string.nj_snd_short), eqOn || normOn, Modifier.weight(1f)) { soundSheet = true }
                if (!isStream) Pill(Icons.AutoMirrored.Outlined.PlaylistAdd, stringResource(R.string.nj_add_to_playlist), false, Modifier.weight(1f)) { addSheet = true }
                val sleepAt by NjSleep.endAt.collectAsState()
                val sleepEnd by NjSleep.endOfTrack.collectAsState()
                val sleepText = when {
                    sleepEnd -> stringResource(R.string.nj_sleep_end_short)
                    sleepAt > 0 -> stringResource(R.string.nj_sleep_left, remember(pos / 10_000, sleepAt) { NjSleep.minutesLeft().coerceAtLeast(1) })
                    else -> stringResource(R.string.nj_sleep)
                }
                Pill(Icons.Outlined.Bedtime, sleepText, sleepAt > 0 || sleepEnd, Modifier.weight(1f)) { sleepSheet = true }
            }
        }

        if (karaoke) {
            BackHandler { karaoke = false }
            KaraokeView(ui, (lyrics as? LyricsUi.Found)?.lyrics, pos, playing, onClose = { karaoke = false })
        }
        if (drive) {
            BackHandler { drive = false }
            DriveView(ui, (lyrics as? LyricsUi.Found)?.lyrics, pos, playing, onClose = { drive = false })
        }
    }

    if (eqSheet) NjEqSheet { eqSheet = false }
    if (soundSheet) NjSoundSheet(onDismiss = { soundSheet = false }, onOpenEq = { soundSheet = false; eqSheet = true })
    if (radioSheet) ui?.let { u -> NjRadioSheet(NjStream.known(u.path) ?: NjTrack(u.path, u.title, u.artist)) { radioSheet = false } }
    if (sleepSheet) NjSleepSheet { sleepSheet = false }
    if (addSheet) ui?.let { u -> NjAddToListSheet(listOf(u.path)) { addSheet = false } }
    if (toolsSheet)
        GlassSheet(onDismiss = { toolsSheet = false }) {
            val c = LocalGlassColors.current
            SheetHeader(Icons.Outlined.Speed, GlassTint.Blue, stringResource(R.string.nj_speed))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NjSpeeds.forEach { s ->
                        val sel = s == speed
                        Box(
                            Modifier.weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (sel) GlassPalette.Gold.copy(alpha = .25f) else c.chip)
                                .border(1.5.dp, if (sel) GlassPalette.Gold else Color.Transparent, RoundedCornerShape(14.dp))
                                .clickable {
                                    speed = s
                                    NjMusic.setSpeed(context, s)
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text((if (s % 1f == 0f) s.toInt().toString() else s.toString()) + "×", color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
            SheetHeader(Icons.Outlined.Loop, if (pointA != null && pointB != null) GlassTint.Teal else GlassTint.Violet, stringResource(R.string.nj_ab_repeat))
            Text(
                when {
                    pointA != null && pointB != null -> stringResource(R.string.nj_ab_active, formatTime(pointA!!), formatTime(pointB!!))
                    pointA != null -> stringResource(R.string.nj_ab_set_b)
                    else -> stringResource(R.string.nj_ab_desc)
                },
                color = c.inkSoft,
                fontSize = 13.sp,
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("A", "B", "✕").forEach { l ->
                        val active = (l == "A" && pointA != null) || (l == "B" && pointB != null)
                        Box(
                            Modifier.weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) GlassPalette.Teal.copy(alpha = .3f) else c.chip)
                                .border(1.5.dp, if (active) GlassPalette.Teal else Color.Transparent, RoundedCornerShape(14.dp))
                                .clickable {
                                    val p = NjMusic.position()
                                    when (l) {
                                        "A" -> {
                                            pointA = p
                                            pointB = null
                                        }
                                        "B" -> pointA?.let { a -> if (p > a + 300) { pointB = p; NjMusic.seekTo(context, a) } }
                                        else -> {
                                            pointA = null
                                            pointB = null
                                        }
                                    }
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(l, color = c.ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
            // 4.2.0: Klingelton/Wecker direkt aus dem Player, Cover in voller Auflösung speichern
            val u = ui
            if (u != null) {
                val scope = androidx.compose.runtime.rememberCoroutineScope()
                if (NjTags.canWrite(u.path))
                    ToolPill("✏️ " + stringResource(R.string.nj_tag_title), Modifier.fillMaxWidth()) {
                        toolsSheet = false
                        tagSheet = true
                    }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!NjStream.isStream(u.path))
                        ToolPill("🔔 " + stringResource(R.string.nj_tool_ringtone), Modifier.weight(1f)) {
                            toolsSheet = false
                            ringtoneFor = u.path to u.title
                        }
                    ToolPill("🖼 " + stringResource(R.string.nj_save_cover), Modifier.weight(1f)) {
                        scope.launch {
                            val st = NjStream.known(u.path)
                            val ok =
                                if (st != null) NjCoverSave.fromUrl(context, NjCoverSave.bestThumb(NjStream.pageUrl(u.path)) + st.cover, u.title)
                                else NjCoverSave.fromFile(context, u.path, u.title)
                            com.junkfood.seal.util.ToastUtil.makeToast(if (ok) R.string.nj_save_cover_ok else R.string.nj_save_cover_fail)
                        }
                    }
                }
            }
        }
    if (tagSheet) ui?.let { u -> NjTagSheet(u.path, u.title, u.artist, u.cover, onDismiss = { tagSheet = false }) }
    ringtoneFor?.let { (p, t) ->
        com.junkfood.seal.ui.page.nj.NjRingtoneSheet(com.junkfood.seal.database.objects.DownloadedVideoInfo(0, t, ui?.artist.orEmpty(), "", "", p, "")) { ringtoneFor = null }
    }
}

@Composable
private fun ToolPill(text: String, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalGlassColors.current
    Box(
        modifier.clip(RoundedCornerShape(14.dp)).background(c.chip).clickable(onClick = onClick).padding(vertical = 12.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

private fun lerpColor(a: Color, b: Color, t: Float) =
    Color(a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t, 1f)

@Composable
private fun SegChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(50))
            .background(if (selected) Color.White.copy(.9f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Text(text, color = if (selected) Night else Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Thumb(cover: Bitmap?, size: Int, corner: Int = 12) {
    Box(
        Modifier.size(size.dp)
            .clip(RoundedCornerShape(corner.dp))
            .background(Brush.linearGradient(listOf(GlassTint.Violet.c1, GlassTint.Rose.c2))),
        contentAlignment = Alignment.Center,
    ) {
        if (cover != null) Image(cover.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Icon(Icons.Outlined.MusicNote, null, tint = Color.White, modifier = Modifier.size((size * .5f).dp))
    }
}

@Composable
private fun CoverView(ui: MusicUi?, lyrics: LyricsUi?, onRetry: () -> Unit, onDoubleTap: () -> Unit = {}) {
    // 4.2: Cover „fliegt“ beim Öffnen weich herein; Doppeltipp = Lieblingslied mit Herz
    val enter = remember { androidx.compose.animation.core.Animatable(.82f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = .62f, stiffness = 260f)) }
    val burst = remember { androidx.compose.animation.core.Animatable(0f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Column(Modifier.fillMaxSize().padding(horizontal = 36.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(
            Modifier.widthIn(max = 320.dp).fillMaxWidth().aspectRatio(1f)
                .graphicsLayer { scaleX = enter.value; scaleY = enter.value; alpha = ((enter.value - .82f) / .18f).coerceIn(0f, 1f) }
                .pointerInput(ui?.path) {
                    detectTapGestures(onDoubleTap = {
                        onDoubleTap()
                        scope.launch {
                            burst.snapTo(0f)
                            burst.animateTo(1f, tween(650))
                        }
                    })
                },
            contentAlignment = Alignment.Center,
        ) {
            ThumbFill(ui?.cover)
            val b = burst.value
            if (b in 0.01f..0.99f)
                Icon(
                    Icons.Filled.Favorite, null, tint = Color(0xFFFF5A7A),
                    modifier = Modifier.size(110.dp).graphicsLayer {
                        val sc = if (b < .35f) b / .35f * 1.2f else 1.2f - (b - .35f) * .3f
                        scaleX = sc; scaleY = sc; alpha = if (b < .7f) 1f else (1f - b) / .3f
                    },
                )
        }
        when (lyrics) {
            LyricsUi.Loading -> Text(stringResource(R.string.nj_lyrics_loading), color = Color.White.copy(.75f), fontSize = 14.sp, modifier = Modifier.padding(top = 18.dp))
            LyricsUi.None ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 16.dp)) {
                    Text(stringResource(R.string.nj_lyrics_none), color = Color.White.copy(.8f), fontSize = 14.sp, textAlign = TextAlign.Center)
                    Text(
                        "↻ " + stringResource(R.string.nj_lyrics_retry),
                        color = GoldLight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(50)).clickable(onClick = onRetry).padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            else -> {}
        }
    }
}

@Composable
private fun ThumbFill(cover: Bitmap?) {
    Box(
        Modifier.fillMaxSize()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(GlassTint.Violet.c1, GlassTint.Rose.c2)))
            .border(1.dp, Color.White.copy(.25f), RoundedCornerShape(28.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (cover != null) Image(cover.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Icon(Icons.Outlined.MusicNote, null, tint = Color.White, modifier = Modifier.size(96.dp))
    }
}

/** Liedtext: aktuelle Zeile hell und groß, scrollt mit; Antippen springt zur Zeile. */
@Composable
private fun LyricsView(lyrics: NjLyrics.Lyrics?, pos: Long, onSeek: (Long) -> Unit) {
    lyrics ?: return
    if (!lyrics.synced) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 18.dp)) {
            lyrics.lines.forEach { Text(it.text, color = Color.White.copy(.92f), fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp) }
            Spacer(Modifier.height(10.dp))
            Text("LRCLIB", color = Color.White.copy(.4f), fontSize = 11.sp)
        }
        return
    }
    val idx = lyrics.indexAt(pos)
    val state = rememberLazyListState()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val offset = with(LocalDensity.current) { -(maxHeight.toPx() * .32f).toInt() }
        LaunchedEffect(idx) { if (idx >= 0) runCatching { state.animateScrollToItem(idx, offset) } }
        LazyColumn(state = state, modifier = Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 24.dp, vertical = 120.dp)) {
            itemsIndexed(lyrics.lines) { i, line ->
                val cur = i == idx
                val alpha by animateFloatAsState(if (cur) 1f else if (i < idx) .38f else .5f, tween(300), label = "a")
                val scale by animateFloatAsState(if (cur) 1f else .92f, tween(300), label = "s")
                Text(
                    line.text,
                    color = Color.White.copy(alpha),
                    fontSize = (26 * scale).sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = (34 * scale).sp,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onSeek(line.t) }.padding(vertical = 9.dp),
                )
            }
            item { Text("LRCLIB", color = Color.White.copy(.35f), fontSize = 11.sp, modifier = Modifier.padding(top = 18.dp)) }
        }
    }
}

/** Karaoke (Entwurf ج): eine große Zeile füllt sich Wort für Wort mit Gold, darunter die nächste. */
@Composable
private fun KaraokeView(ui: MusicUi?, lyrics: NjLyrics.Lyrics?, pos: Long, playing: Boolean, onClose: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    Box(
        Modifier.fillMaxSize()
            .background(Brush.radialGradient(listOf(lerpColor(ui?.accent ?: Color(0xFF3A2A7A), Night, .35f), Night), radius = 1400f))
            .clickable(enabled = false) {}
    ) {
        IconButton(onClick = onClose, modifier = Modifier.statusBarsPadding().padding(8.dp)) { Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = Color.White) }
        val idx = lyrics?.indexAt(pos) ?: -1
        val line = lyrics?.lines?.getOrNull(idx)?.text ?: "♪"
        val next = lyrics?.lines?.getOrNull(idx + 1)?.text.orEmpty()
        val p = if (lyrics != null && idx >= 0) lyrics.progressAt(pos, idx) else 0f
        Column(Modifier.align(Alignment.Center).padding(horizontal = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedContent(idx, transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) }, label = "k") { _ ->
                Text(karaokeText(line, p), fontSize = 36.sp, lineHeight = 48.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(22.dp))
            Text(next, color = Color.White.copy(.4f), fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
        Row(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(22.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Thumb(ui?.cover, 44)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(ui?.title.orEmpty(), color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(ui?.artist.orEmpty(), color = Color.White.copy(.7f), fontSize = 12.sp, maxLines = 1)
            }
            PlayBtn(playing, 54) { NjMusic.toggle(context) }
        }
    }
}

/** Färbt die ersten Wörter gold – passend zum Fortschritt innerhalb der Zeile (funktioniert auch auf Arabisch). */
fun karaokeText(line: String, progress: Float): AnnotatedString {
    val target = (line.length * progress).toInt()
    var cut = if (target <= 0) 0 else line.indexOf(' ', target).let { if (it < 0) line.length else it }
    if (progress >= .999f) cut = line.length
    return buildAnnotatedString {
        withStyle(SpanStyle(color = GoldLight)) { append(line.substring(0, cut)) }
        withStyle(SpanStyle(color = Color.White.copy(.42f))) { append(line.substring(cut)) }
    }
}

/** Fahrmodus: große Knöpfe, große Schrift, Bildschirm bleibt an. */
@Composable
private fun DriveView(ui: MusicUi?, lyrics: NjLyrics.Lyrics?, pos: Long, playing: Boolean, onClose: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    Column(
        Modifier.fillMaxSize().background(Color(0xFF05080F)).clickable(enabled = false) {}.statusBarsPadding().navigationBarsPadding().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.DirectionsCar, null, tint = GoldLight, modifier = Modifier.size(28.dp))
            Text(stringResource(R.string.nj_drive_mode), color = GoldLight, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 10.dp).weight(1f))
            Box(Modifier.size(56.dp).clip(CircleShape).background(Color.White.copy(.12f)).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = Color.White, modifier = Modifier.size(30.dp))
            }
        }
        Spacer(Modifier.weight(1f))
        Text(ui?.title.orEmpty(), color = Color.White, fontSize = 34.sp, lineHeight = 42.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(ui?.artist.orEmpty(), color = Color.White.copy(.65f), fontSize = 22.sp, textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
        val idx = lyrics?.indexAt(pos) ?: -1
        val line = lyrics?.lines?.getOrNull(idx)?.text.orEmpty()
        Text(line, color = GoldLight, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.padding(top = 22.dp).height(70.dp))
        Spacer(Modifier.weight(1f))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                DriveBtn(Icons.Outlined.SkipPrevious, 96, false) { NjMusic.prev(context) }
                DriveBtn(if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, 132, true) { NjMusic.toggle(context) }
                DriveBtn(Icons.Outlined.SkipNext, 96, false) { NjMusic.next(context) }
            }
        }
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
private fun DriveBtn(icon: ImageVector, size: Int, gold: Boolean, onClick: () -> Unit) {
    val view = LocalView.current
    Box(
        Modifier.size(size.dp)
            .clip(CircleShape)
            .background(if (gold) Brush.linearGradient(listOf(GlassTint.Gold.c1, GlassTint.Gold.c2)) else Brush.linearGradient(listOf(Color.White.copy(.16f), Color.White.copy(.08f))))
            .clickable {
                view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = if (gold) Night else Color.White, modifier = Modifier.size((size * .5f).dp))
    }
}

@Composable
private fun RoundBtn(icon: ImageVector, size: Int, active: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(if (active) GoldLight.copy(.22f) else Color.Transparent).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = if (active) GoldLight else Color.White, modifier = Modifier.size((size * .55f).dp))
    }
}

@Composable
private fun PlayBtn(playing: Boolean, size: Int, onClick: () -> Unit) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(Brush.linearGradient(listOf(GlassTint.Gold.c1, GlassTint.Gold.c2))).border(1.dp, Color.White.copy(.6f), CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, null, tint = Night, modifier = Modifier.size((size * .5f).dp))
    }
}

@Composable
private fun Pill(icon: ImageVector, text: String, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(16.dp))
            .background(if (active) GoldLight.copy(.2f) else Color.White.copy(.1f))
            .border(1.dp, if (active) GoldLight.copy(.6f) else Color.White.copy(.15f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (active) GoldLight else Color.White, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Glas-Blatt von unten – gemeinsamer Rahmen für Equalizer, Listen und Werkzeuge. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassSheet(onDismiss: () -> Unit, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val c = LocalGlassColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.glassStrong,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
fun SheetHeader(icon: ImageVector, tint: GlassTint, title: String, subtitle: String? = null) {
    val c = LocalGlassColors.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassIcon(icon, tint, size = 40.dp)
        Column(Modifier.weight(1f)) {
            Text(title, color = c.ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            if (subtitle != null) Text(subtitle, color = c.inkSoft, fontSize = 12.5.sp)
        }
    }
}

/** Equalizer-Blatt: Ein/Aus, Voreinstellungen, 5 Regler. */
@Composable
fun NjEqSheet(onDismiss: () -> Unit) {
    val c = LocalGlassColors.current
    val on by NjEq.enabled.collectAsState()
    val preset by NjEq.preset.collectAsState()
    val custom by NjEq.custom.collectAsState()
    GlassSheet(onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { SheetHeader(Icons.Outlined.Equalizer, GlassTint.Violet, stringResource(R.string.nj_eq), stringResource(R.string.nj_eq_desc)) }
            Switch(on, { NjEq.setEnabled(it) }, colors = SwitchDefaults.colors(checkedTrackColor = GlassPalette.Gold))
        }
        val names =
            mapOf(
                NjEq.Preset.Normal to R.string.nj_eq_normal,
                NjEq.Preset.Bass to R.string.nj_eq_bass,
                NjEq.Preset.Voice to R.string.nj_eq_voice,
                NjEq.Preset.Treble to R.string.nj_eq_treble,
                NjEq.Preset.Car to R.string.nj_eq_car,
                NjEq.Preset.Custom to R.string.nj_eq_custom,
            )
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            names.forEach { (p, res) ->
                val sel = on && p == preset
                Text(
                    stringResource(res),
                    color = c.ink,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    modifier =
                        Modifier.clip(RoundedCornerShape(50))
                            .background(if (sel) GlassPalette.Gold.copy(.25f) else c.chip)
                            .border(1.5.dp, if (sel) GlassPalette.Gold else Color.Transparent, RoundedCornerShape(50))
                            .clickable {
                                if (!on) NjEq.setEnabled(true)
                                NjEq.setPreset(p)
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
        val gains = if (preset == NjEq.Preset.Custom) custom else preset.db
        val labels = listOf("60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz")
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column {
                labels.forEachIndexed { i, l ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(l, color = c.inkSoft, fontSize = 12.sp, modifier = Modifier.width(62.dp))
                        Slider(
                            value = gains[i],
                            onValueChange = { NjEq.setCustom(i, it) },
                            valueRange = -10f..10f,
                            enabled = on,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(thumbColor = GlassPalette.Gold, activeTrackColor = GlassPalette.Teal),
                        )
                        Text("%+.0f dB".format(java.util.Locale.US, gains[i]), color = c.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(50.dp), textAlign = TextAlign.End)
                    }
                }
            }
        }
    }
}

/** „Zur Liste hinzufügen“ – bestehende Liste wählen oder neue anlegen. */
@Composable
fun NjAddToListSheet(paths: List<String>, onDismiss: () -> Unit) {
    val c = LocalGlassColors.current
    val context = LocalContext.current
    LaunchedEffect(Unit) { NjPlaylists.load() }
    val lists by NjPlaylists.all.collectAsState()
    var name by remember { mutableStateOf("") }
    GlassSheet(onDismiss) {
        SheetHeader(Icons.AutoMirrored.Outlined.PlaylistAdd, GlassTint.Teal, stringResource(R.string.nj_add_to_playlist))
        lists.forEach { pl ->
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(c.chip)
                    .clickable {
                        NjPlaylists.add(pl.id, paths)
                        ToastUtil.makeToast(context.getString(R.string.nj_added_to, pl.name))
                        onDismiss()
                    }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassIcon(Icons.AutoMirrored.Outlined.QueueMusic, listTint(pl.id), size = 36.dp)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(pl.name, color = c.ink, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(context.resources.getQuantityString(R.plurals.nj_music_count, pl.paths.size, pl.paths.size), color = c.inkSoft, fontSize = 12.sp)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                name,
                { name = it },
                label = { Text(stringResource(R.string.nj_new_list)) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    if (name.isNotBlank()) {
                        val pl = NjPlaylists.create(name, paths)
                        ToastUtil.makeToast(context.getString(R.string.nj_added_to, pl.name))
                        onDismiss()
                    }
                }),
            )
            Box(
                Modifier.size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(GlassTint.Gold.c1, GlassTint.Gold.c2)))
                    .clickable(enabled = name.isNotBlank()) {
                        val pl = NjPlaylists.create(name, paths)
                        ToastUtil.makeToast(context.getString(R.string.nj_added_to, pl.name))
                        onDismiss()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Add, stringResource(R.string.nj_create), tint = Color.White)
            }
        }
    }
}

fun listTint(id: String): GlassTint =
    if (id == NjFavSongs.ID) GlassTint.Rose else listOf(GlassTint.Violet, GlassTint.Rose, GlassTint.Teal, GlassTint.Blue, GlassTint.Gold, GlassTint.Green)[(id.hashCode() and 0x7fffffff) % 6]

/** Mini-Player über der unteren Leiste – läuft weiter, während man in der App unterwegs ist. */
@Composable
fun NjMiniPlayer(modifier: Modifier = Modifier, onOpen: (String, String) -> Unit) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val now by NjMusic.now.collectAsState()
    val playing by NjMusic.playing.collectAsState()
    val n = now ?: return
    val cv by NjStream.coverVersion.collectAsState()
    val info by produceState<NjTrackMeta.Info?>(null, n.path, cv) {
        value = withContext(Dispatchers.IO) { NjTrackMeta.read(context, n.path, NjTrack(n.path, n.title, n.artist)) }
    }
    var progress by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(n.path) {
        while (true) {
            val d = NjMusic.duration()
            progress = if (d > 0) (NjMusic.position().toFloat() / d).coerceIn(0f, 1f) else 0f
            delay(500)
        }
    }
    val shape = RoundedCornerShape(22.dp)
    val stream = NjStream.isStream(n.path)
    val buffering by NjMusic.buffering.collectAsState()
    val downloader: com.junkfood.seal.download.DownloaderV2 = org.koin.compose.koinInject()
    // 4.2: Farben folgen dem Cover
    val miniAccentInt = remember(info) { NjTrackMeta.accent(info?.cover) }
    val miniAccent by animateColorAsState(miniAccentInt?.let { Color(it) } ?: c.stroke, tween(700), label = "miniAccent")
    // 4.2: nach oben wischen öffnet den großen Player (folgt dem Finger)
    var drag by remember { mutableFloatStateOf(0f) }
    val lift by androidx.compose.animation.core.animateFloatAsState(drag, label = "lift")
    Column(
        modifier.padding(horizontal = 14.dp)
            .fillMaxWidth()
            .graphicsLayer { translationY = lift; scaleX = 1f - (-lift / 2000f).coerceIn(0f, .04f); scaleY = scaleX }
            .pointerInput(n.path) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (drag < -60f) onOpen(n.path, n.title)
                        drag = 0f
                    },
                    onDragCancel = { drag = 0f },
                ) { _, dy: Float -> drag = (drag + dy).coerceIn(-160f, 30f) }
            }
            .clip(shape)
            .background(c.glassStrong)
            .background(Brush.horizontalGradient(listOf(miniAccent.copy(alpha = .38f), miniAccent.copy(alpha = .08f))))
            .border(1.dp, miniAccent.copy(alpha = .55f), shape)
            .clickable { onOpen(n.path, n.title) }
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Thumb(info?.cover, 42, 12)
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(info?.title ?: n.title, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (stream)
                    Text(
                        (if (buffering) "⏳ " else "📡 ") + stringResource(R.string.nj_stream_live),
                        color = GlassPalette.Teal, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                else Text(info?.artist ?: n.artist, color = c.inkSoft, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (stream)
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(GlassPalette.Teal.copy(alpha = .2f)).clickable {
                        NjAutoList.download(downloader, NjStream.known(n.path) ?: NjTrack(n.path, n.title, n.artist))
                        com.junkfood.seal.util.ToastUtil.makeToast(context.getString(R.string.nj_match_queued, 1))
                    },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Outlined.Download, stringResource(R.string.nj_stream_download), tint = GlassPalette.Teal, modifier = Modifier.size(22.dp)) }
            Box(Modifier.size(42.dp).clip(CircleShape).background(Brush.linearGradient(listOf(GlassTint.Gold.c1, GlassTint.Gold.c2))).clickable { NjMusic.toggle(context) }, contentAlignment = Alignment.Center) {
                Icon(if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, null, tint = Color.White)
            }
            Box(Modifier.size(40.dp).clip(CircleShape).clickable { NjMusic.next(context) }, contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.SkipNext, stringResource(R.string.nj_pw_next), tint = c.ink)
            }
            Box(Modifier.size(36.dp).clip(CircleShape).clickable { NjMusic.close(context) }, contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = c.inkSoft, modifier = Modifier.size(20.dp))
            }
        }
        Box(Modifier.fillMaxWidth().height(3.dp).background(c.chip)) {
            Box(Modifier.fillMaxWidth(progress).height(3.dp).background(if (miniAccentInt != null) miniAccent else GlassPalette.Gold))
        }
    }
}

@Composable
private fun ChoiceChip(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalGlassColors.current
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) GlassPalette.Gold.copy(alpha = .25f) else c.chip)
            .border(1.5.dp, if (selected) GlassPalette.Gold else Color.Transparent, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

/** 3.7.0 Schlaf-Timer: Minuten oder Ende des Liedes; Musik wird sanft leiser. */
@Composable
fun NjSleepSheet(onDismiss: () -> Unit) {
    val c = LocalGlassColors.current
    val endAt by NjSleep.endAt.collectAsState()
    val endTrack by NjSleep.endOfTrack.collectAsState()
    // Restzeit alle 5 s neu anzeigen; abgelaufener Timer = aus
    val left by produceState(NjSleep.minutesLeft(), endAt) {
        while (true) {
            value = NjSleep.minutesLeft()
            if (endAt > 0 && System.currentTimeMillis() >= endAt) NjSleep.cancel()
            delay(5_000)
        }
    }
    GlassSheet(onDismiss = onDismiss) {
        SheetHeader(Icons.Outlined.Bedtime, GlassTint.Violet, stringResource(R.string.nj_sleep), stringResource(R.string.nj_sleep_desc))
        if (endAt > 0 || endTrack)
            Text(
                if (endTrack) "🌙 " + stringResource(R.string.nj_sleep_end_active) else "🌙 " + stringResource(R.string.nj_sleep_active, left.coerceAtLeast(1)),
                color = GlassTint.Gold.c1,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
            )
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(15, 30, 45, 60).forEach { m ->
                    ChoiceChip(stringResource(R.string.nj_minutes_short, m), false, Modifier.weight(1f)) {
                        NjSleep.start(m)
                        onDismiss()
                    }
                }
            }
        }
        ChoiceChip("🎵  " + stringResource(R.string.nj_sleep_end), endTrack, Modifier.fillMaxWidth()) {
            NjSleep.startEndOfTrack()
            onDismiss()
        }
        if (endAt > 0 || endTrack)
            ChoiceChip("✕  " + stringResource(R.string.nj_sleep_off), false, Modifier.fillMaxWidth()) {
                NjSleep.cancel()
                onDismiss()
            }
        Text(stringResource(R.string.nj_sleep_hint), color = c.inkSoft, fontSize = 12.sp)
    }
}
