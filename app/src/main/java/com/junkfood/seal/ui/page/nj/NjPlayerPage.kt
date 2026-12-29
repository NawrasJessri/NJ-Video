package com.junkfood.seal.ui.page.nj

import kotlinx.coroutines.launch
import android.net.Uri
import android.view.ViewGroup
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Loop
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.runtime.mutableIntStateOf
import com.junkfood.seal.R
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassIcon
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import java.io.File
import kotlinx.coroutines.delay

val NjSpeeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

fun isAudioFile(path: String): Boolean =
    path.substringAfterLast('.', "").lowercase() in
        setOf("mp3", "m4a", "m4b", "opus", "ogg", "oga", "aac", "flac", "wav", "wma", "amr", "aif", "aiff", "mka", "weba", "webm_audio")

/** Interner Player mit Geschwindigkeit und Wiederholung. */
@Composable
fun NjPlayerPage(path: String, title: String, onBack: () -> Unit) {
    // 3.6.0: Audio läuft im neuen Musik-Player (Hintergrund, Liedtext, Karaoke, Listen)
    if (isAudioFile(path)) {
        NjMusicPlayerPage(path, title, onBack)
        return
    }
    // 4.1.0: Video als Ton im Hintergrund weiterhören (Bildschirm aus) – übergibt an NjMusicService
    var listenOnly by androidx.compose.runtime.saveable.rememberSaveable(path) { mutableStateOf(false) }
    if (listenOnly) {
        NjMusicPlayerPage(path, title, onBack)
        return
    }
    val c = LocalGlassColors.current
    val context = LocalContext.current
    val audio = remember(path) { isAudioFile(path) }

    val player = remember {
        // 4.9.0 NJ Headphone Guard: Kopfhörer/Bluetooth getrennt → anhalten (nicht laut weiterspielen)
        ExoPlayer.Builder(context).setHandleAudioBecomingNoisy(true).build().apply {
            val uri = if (path.startsWith("content://")) Uri.parse(path) else Uri.fromFile(File(path))
            setMediaItem(MediaItem.fromUri(uri))
            prepare()
            playWhenReady = true
        }
    }
    var playing by remember { mutableStateOf(true) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var speed by remember { mutableFloatStateOf(1f) }
    var repeat by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf<Float?>(null) }
    // A–B-Wiederholung (z. B. einen Satz zum Nachsprechen)
    var pointA by remember { mutableStateOf<Long?>(null) }
    var pointB by remember { mutableStateOf<Long?>(null) }
    // Fortsetzen an der zuletzt gesehenen Stelle
    val resumeAt = remember(path) { NjResume.get(path) }
    var resumedHint by remember { mutableStateOf(false) }
    // 4.17.0: Stille überspringen, Touch-Sperre, Werbung überspringen (SponsorBlock, nur YouTube)
    var silence by remember { mutableStateOf(NjPlayPrefs.skipSilence()) }
    LaunchedEffect(silence) { runCatching { player.skipSilenceEnabled = silence } }
    var locked by androidx.compose.runtime.saveable.rememberSaveable(path) { mutableStateOf(false) }
    var sbAuto by remember { mutableStateOf(NjPlayPrefs.sponsorAuto()) }
    val ytId by androidx.compose.runtime.produceState<String?>(null, path) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { com.junkfood.seal.util.DatabaseUtil.getHistoryList().firstOrNull { it.videoPath == path }?.videoUrl }.getOrNull()
        }.let { NjSponsor.videoId(it) }
    }
    var sbAll by remember { mutableStateOf<List<NjSponsor.Seg>>(emptyList()) }
    LaunchedEffect(ytId) { ytId?.let { sbAll = NjSponsor.fetch(it) } }
    var sbSkipped by remember { mutableStateOf<NjSponsor.Seg?>(null) }
    var sbHere by remember { mutableStateOf<NjSponsor.Seg?>(null) }
    var sbDone by remember { mutableStateOf(setOf<Long>()) }
    LaunchedEffect(sbSkipped) { if (sbSkipped != null) { delay(4500); sbSkipped = null } }

    DisposableEffect(player) {
        val listener =
            object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    playing = isPlaying
                }

                override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                    if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY)
                        com.junkfood.seal.util.ToastUtil.makeToast(R.string.nj_headphone_paused)
                }
            }
        player.addListener(listener)
        onDispose {
            NjResume.save(path, player.currentPosition, player.duration)
            player.removeListener(listener)
            player.release()
        }
    }
    LaunchedEffect(player) {
        if (resumeAt > 0) {
            player.seekTo(resumeAt)
            resumedHint = true
        }
        var tick = 0
        while (true) {
            position = player.currentPosition
            duration = player.duration.coerceAtLeast(0L)
            val a = pointA
            val b = pointB
            if (a != null && b != null && b > a && position >= b) player.seekTo(a)
            val segs = NjSponsor.usable(sbAll, duration)
            val hit = NjSponsor.hit(segs, position, sbDone)
            if (hit != null && sbAuto && player.isPlaying) {
                player.seekTo(hit.end)
                sbDone = sbDone + hit.start
                sbSkipped = hit
                sbHere = null
            } else sbHere = if (!sbAuto) hit else null
            if (++tick % 40 == 0) NjResume.save(path, position, player.duration)
            if (tick % 40 == 0 && duration > 60_000 && position > duration * 9 / 10) NjLessons.markDone(path)
            if (tick == 24) resumedHint = false
            delay(if (a != null && b != null) 80 else 125)
        }
    }

    // 4.0: Bild-im-Bild, Vollbild, Gesten, Untertitel-Stil
    val activity = context.njActivity()
    val inPip = rememberInPip()
    var full by remember { mutableStateOf(false) }
    var subSize by remember { mutableIntStateOf(NjSubStyle.size) }
    var subBox by remember { mutableStateOf(NjSubStyle.box) }
    var subOn by remember { mutableStateOf(NjSubStyle.on) }
    var hasSubs by remember { mutableStateOf(false) }
    // 4.20.0 „شاهد بلغتك“: Wahl je Sprache (Untertitel / Stimme / wie es ist)
    var wlMode by remember { mutableStateOf(NjWatchLang.mode(NjWatchLang.appLang())) }
    var dubForce by remember { mutableStateOf<Boolean?>(null) }
    fun applyWl(m: String) {
        wlMode = m
        subOn = m == "sub"
        NjSubStyle.select(player, subOn)
        dubForce = m == "voice"
    }
    LaunchedEffect(hasSubs) { if (hasSubs && !audio) applyWl(wlMode) }
    DisposableEffect(player) {
        NjSubStyle.select(player, subOn)
        val l =
            object : Player.Listener {
                override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
                    hasSubs = NjSubStyle.hasText(player)
                }
            }
        player.addListener(l)
        onDispose {
            player.removeListener(l)
            NjPip.autoEnter(activity, player, false)
        }
    }
    LaunchedEffect(playing) { NjPip.autoEnter(activity, player, playing && !audio) }
    if (inPip) {
        NjVideoSurface(player, Modifier.fillMaxSize(), gestures = false, subSize = subSize, subBox = subBox)
        return
    }
    if (locked) {
        NjTouchLock(player) { locked = false }
        return
    }
    if (full) {
        androidx.activity.compose.BackHandler { full = false }
        NjVideoFullscreen(player, title) { full = false }
        return
    }

    // 4.26.0 (Entwurf أ) Kinomodus: Seite immer dunkel, beim Abspielen Licht in den Farben des Bildes;
    // nach 3 s ohne Berührung treten Titel und Bedienelemente zurück.
    val grab = remember(path) { NjFrameGrab(context, path) }
    DisposableEffect(grab) { onDispose { grab.release() } }
    var cineColors by remember(path) { mutableStateOf<List<Color>?>(null) }
    LaunchedEffect(playing, path) {
        while (playing && !audio) {
            NjCinema.colors(grab.frame(player.currentPosition, 72, 40))?.let { cineColors = it }
            delay(2600)
        }
    }
    val reducedMotion = rememberNjReducedMotion()
    val cineGlow by androidx.compose.animation.core.animateFloatAsState(
        if (playing && !audio) 1f else .35f, androidx.compose.animation.core.tween(if (reducedMotion) 0 else 1200), label = "cine",
    )
    var touches by remember { mutableIntStateOf(0) }
    var idle by remember { mutableStateOf(false) }
    LaunchedEffect(touches, playing) {
        idle = false
        if (playing && !audio) { delay(3000); idle = true }
    }
    val dimA by androidx.compose.animation.core.animateFloatAsState(if (idle) .28f else 1f, androidx.compose.animation.core.tween(if (idle) 900 else 220), label = "dim")
    val hostView = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(Unit) {
        val ctl = activity?.window?.let { androidx.core.view.WindowCompat.getInsetsController(it, hostView) }
        val prev = ctl?.isAppearanceLightStatusBars
        ctl?.isAppearanceLightStatusBars = false
        onDispose { if (prev != null) ctl.isAppearanceLightStatusBars = prev }
    }
    // 4.26.0 (Entwurf ج): Vorschaubild beim Ziehen der Zeitleiste
    var seekFrame by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(grab) {
        androidx.compose.runtime.snapshotFlow { dragging?.let { (it * duration / 1000f).toLong() } }
            .collectLatest { sec ->
                if (sec == null) { seekFrame = null; return@collectLatest }
                delay(50)
                grab.frame(sec * 1000, 256, 144)?.asImageBitmap()?.let { seekFrame = it }
            }
    }

    CompositionLocalProvider(LocalGlassColors provides com.junkfood.seal.ui.glass.GlassPalette.Dark) {
    val c = LocalGlassColors.current
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                    touches++
                }
            }
        }
    ) {
    NjCinemaBackdrop(cineColors, cineGlow)

    Column(
        Modifier.fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.graphicsLayer { alpha = dimA }, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), tint = c.ink)
            }
            Text(
                title,
                color = c.ink,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }

        // Bild bzw. Audio-Cover
        // 4.25.0 (Entwurf 5): Schein in der Farbe des Vorschaubilds hinter dem Bild
        val tint by androidx.compose.runtime.produceState<Color?>(NjTint.of(NjLocalThumb.cached(path)?.frame), path) {
            if (value == null) value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                NjTint.of(NjLocalThumb.load(path, wantFrame = true).frame)
            }
        }
        val glowA by androidx.compose.animation.core.animateFloatAsState(if (tint != null) .5f else 0f, androidx.compose.animation.core.tween(700), label = "glow")
        Box(
            Modifier.fillMaxWidth()
                .njAmbientGlow(cineColors?.get(1) ?: tint, glowA)
                .aspectRatio(16f / 9f)
                .njShared(njMediaKey(path), 26.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Color.Black)
                .border(1.dp, c.stroke, RoundedCornerShape(26.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (audio) {
                Box(
                    Modifier.fillMaxSize()
                        .background(
                            androidx.compose.ui.graphics.Brush.linearGradient(
                                listOf(GlassTint.Gold.c1, GlassTint.Gold.c2)
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.MusicNote, null, tint = Color.White, modifier = Modifier.size(80.dp))
                }
            } else {
                NjVideoSurface(player, Modifier.fillMaxSize(), subSize = subSize, subBox = subBox)
                // 4.25.0: das Vorschaubild bleibt kurz sichtbar und blendet in das laufende Video über
                val cover = remember(path) { NjLocalThumb.cached(path)?.frame }
                if (cover != null) {
                    val coverAlpha = remember { androidx.compose.animation.core.Animatable(1f) }
                    LaunchedEffect(path) { kotlinx.coroutines.delay(650); coverAlpha.animateTo(0f, androidx.compose.animation.core.tween(450)) }
                    if (coverAlpha.value > 0f)
                        androidx.compose.foundation.Image(cover.asImageBitmap(), null, Modifier.fillMaxSize().graphicsLayer { alpha = coverAlpha.value }, contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                }
                Box(
                    Modifier.align(Alignment.TopStart).padding(10.dp).clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = .4f)).clickable { locked = true }.padding(horizontal = 8.dp, vertical = 4.dp)
                ) { Text("🔒", fontSize = 18.sp) }
                if (hasSubs) NjWatchPill(wlMode, Modifier.align(Alignment.TopEnd).padding(10.dp)) { applyWl(it) }
                val skipped = sbSkipped
                val here = sbHere
                if (skipped != null)
                    NjSponsorPill(
                        stringResource(R.string.nj_sb_skipped, formatTime(skipped.end - skipped.start)),
                        stringResource(R.string.nj_sb_undo),
                        { player.seekTo(skipped.start); sbSkipped = null },
                        Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp),
                    )
                else if (here != null)
                    NjSponsorPill(
                        stringResource(R.string.nj_sb_skip_now),
                        "",
                        { player.seekTo(here.end); sbDone = sbDone + here.start; sbHere = null },
                        Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp),
                    )
            }
        }

        Column(Modifier.graphicsLayer { alpha = dimA }, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (!audio)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NjVideoChip(Icons.Outlined.Fullscreen, stringResource(R.string.nj_fullscreen), Modifier.weight(1f)) { full = true }
                if (NjPip.supported)
                    NjVideoChip(Icons.Outlined.PictureInPictureAlt, stringResource(R.string.nj_pip), Modifier.weight(1f)) {
                        NjPip.enter(activity, player)
                    }
            }
        if (!audio)
            NjPlayChips(silence, onSilence = { silence = !silence; NjPlayPrefs.setSkipSilence(silence) }, onLock = { locked = true })
        // 4.9.0 NJ Smart Source: zum Original springen
        val srcUrl by androidx.compose.runtime.produceState<String?>(null, path) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { com.junkfood.seal.util.DatabaseUtil.getHistoryList().firstOrNull { it.videoPath == path }?.videoUrl }.getOrNull()
            }?.takeIf { it.startsWith("http") }
        }
        srcUrl?.let { u ->
            NjVideoChip(Icons.Outlined.Link, stringResource(R.string.nj_open_source), Modifier.fillMaxWidth()) { njOpenSource(context, u) }
        }
        if (!audio)
            NjVideoChip(Icons.Outlined.Headphones, stringResource(R.string.nj_listen_bg), Modifier.fillMaxWidth()) {
                val pos = player.currentPosition
                player.pause()
                NjMusic.play(context, listOf(NjTrack(path, title)), 0, startMs = pos)
                com.junkfood.seal.util.ToastUtil.makeToast(R.string.nj_listen_bg_toast)
                listenOnly = true
            }
        // 4.2.0: leise Videos lauter, MP3 daraus machen, Vorschaubild in voller Auflösung speichern
        val scope42 = androidx.compose.runtime.rememberCoroutineScope()
        var boostOn by remember { mutableStateOf(NjVideoBoost.enabled()) }
        var lufs by remember(path) { mutableStateOf<Float?>(NjLoudness.get(path)) }
        val enhancer = remember(player) { NjVideoBoost.create(player.audioSessionId) }
        DisposableEffect(enhancer) { onDispose { runCatching { enhancer?.release() } } }
        LaunchedEffect(path) {
            if (lufs == null && !path.startsWith("content://")) lufs = NjLoudness.measure(context, path)
        }
        LaunchedEffect(lufs, boostOn, enhancer) { NjVideoBoost.apply(enhancer, lufs, boostOn) }
        var mp3Progress by remember { mutableStateOf<Float?>(null) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val gain = NjVideoBoost.gainMb(lufs) / 100
            NjVideoChip(
                Icons.Outlined.Headphones,
                if (boostOn && gain > 0) stringResource(R.string.nj_boost_on, gain) else stringResource(R.string.nj_boost),
                Modifier.weight(1f),
            ) {
                boostOn = !boostOn
                NjVideoBoost.setEnabled(boostOn)
            }
            NjVideoChip(Icons.Outlined.MusicNote, stringResource(R.string.nj_save_cover), Modifier.weight(1f)) {
                scope42.launch {
                    val info = runCatching { com.junkfood.seal.util.DatabaseUtil.getHistoryList().firstOrNull { it.videoPath == path } }.getOrNull()
                    val ok = NjCoverSave.fromFile(context, path, title, info?.thumbnailUrl.orEmpty(), info?.videoUrl.orEmpty())
                    com.junkfood.seal.util.ToastUtil.makeToast(if (ok) R.string.nj_save_cover_ok else R.string.nj_save_cover_fail)
                }
            }
        }
        if (!audio)
            NjVideoChip(
                Icons.Outlined.MusicNote,
                mp3Progress?.let { stringResource(R.string.nj_make_mp3_busy, (it * 100).toInt()) } ?: stringResource(R.string.nj_make_mp3),
                Modifier.fillMaxWidth(),
            ) {
                if (mp3Progress != null) return@NjVideoChip
                mp3Progress = 0f
                scope42.launch {
                    val out = NjToMp3.convert(context, path, title) { p -> mp3Progress = p }
                    mp3Progress = null
                    if (out != null) com.junkfood.seal.util.ToastUtil.makeToast(context.getString(R.string.nj_make_mp3_ok, out.name))
                    else com.junkfood.seal.util.ToastUtil.makeToast(R.string.nj_make_mp3_fail)
                }
            }
        if (!audio)
            Text("💡 " + stringResource(R.string.nj_gesture_hint), color = c.inkSoft, fontSize = 12.sp, lineHeight = 18.sp)

        GlassCard(Modifier.fillMaxWidth(), strong = true) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Zeitleiste – immer links→rechts, auch auf Arabisch
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val frac = dragging
                        if (frac != null && !audio && duration > 0) {
                            val density = androidx.compose.ui.platform.LocalDensity.current
                            val pw = with(density) { 132.dp.roundToPx() }
                            val ph = with(density) { 116.dp.roundToPx() }
                            val maxW = constraints.maxWidth
                            val x = (frac * maxW - pw / 2f).toInt().coerceIn(0, (maxW - pw).coerceAtLeast(0))
                            androidx.compose.ui.window.Popup(
                                alignment = Alignment.TopStart,
                                offset = androidx.compose.ui.unit.IntOffset(x, -ph + with(density) { 8.dp.roundToPx() }),
                                properties = androidx.compose.ui.window.PopupProperties(focusable = false, clippingEnabled = false),
                            ) { NjSeekPreview(seekFrame, formatTime((frac * duration).toLong())) }
                        }
                    }
                    Column {
                        Slider(
                            value = dragging ?: if (duration > 0) position.toFloat() / duration else 0f,
                            onValueChange = { dragging = it },
                            onValueChangeFinished = {
                                dragging?.let { player.seekTo((it * duration).toLong()) }
                                dragging = null
                            },
                            colors =
                                SliderDefaults.colors(
                                    thumbColor = GlassPalette.Gold,
                                    activeTrackColor = GlassPalette.Teal,
                                ),
                        )
                        NjSponsorMarks(NjSponsor.usable(sbAll, duration), duration)
                        Row(Modifier.fillMaxWidth()) {
                            Text(formatTime(position), color = c.inkSoft, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Text(formatTime(duration), color = c.inkSoft, fontSize = 12.sp)
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PlayerButton(Icons.Outlined.Replay10, GlassTint.Slate, 48) {
                                player.seekTo((player.currentPosition - 10_000).coerceAtLeast(0))
                            }
                            PlayerButton(
                                if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                GlassTint.Gold,
                                66,
                            ) {
                                if (player.isPlaying) player.pause()
                                else {
                                    if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
                                    player.play()
                                }
                            }
                            PlayerButton(Icons.Outlined.Forward10, GlassTint.Slate, 48) {
                                player.seekTo(player.currentPosition + 10_000)
                            }
                        }
                    }
                }
            }
        }

        // Geschwindigkeit
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassIcon(Icons.Outlined.Speed, GlassTint.Blue, size = 36.dp)
                    Text(stringResource(R.string.nj_speed), color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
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
                                        player.setPlaybackSpeed(s)
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    (if (s % 1f == 0f) s.toInt().toString() else s.toString()) + "×",
                                    color = c.ink,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!audio)
            NjPlayToolsCard(
                silence = silence,
                onSilence = { silence = !silence; NjPlayPrefs.setSkipSilence(silence) },
                sponsor = sbAuto,
                sponsorCount = NjSponsor.usable(sbAll, duration).size,
                youtube = ytId != null,
                onSponsor = { sbAuto = !sbAuto; NjPlayPrefs.setSponsorAuto(sbAuto) },
                onLock = { locked = true },
            )

        if (resumedHint)
            Text(
                stringResource(R.string.nj_resumed_at, formatTime(resumeAt)),
                color = GlassPalette.Teal,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )

        // „Hör das Video auf Arabisch“ (3.2.0) – nur bei Videos
        if (!audio) NjDubCard(player, path, dubForce)

        if (!audio && hasSubs)
            NjSubCard(
                on = subOn,
                size = subSize,
                box = subBox,
                onOn = {
                    subOn = it
                    NjSubStyle.on = it
                    NjSubStyle.select(player, it)
                },
                onSize = {
                    subSize = it
                    NjSubStyle.size = it
                },
                onBox = {
                    subBox = it
                    NjSubStyle.box = it
                },
            )

        // A–B-Wiederholung
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassIcon(Icons.Outlined.Loop, if (pointA != null && pointB != null) GlassTint.Teal else GlassTint.Violet, size = 36.dp)
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.nj_ab_repeat), color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(
                            when {
                                pointA != null && pointB != null ->
                                    stringResource(R.string.nj_ab_active, formatTime(pointA!!), formatTime(pointB!!))
                                pointA != null -> stringResource(R.string.nj_ab_set_b)
                                else -> stringResource(R.string.nj_ab_desc)
                            },
                            color = c.inkSoft,
                            fontSize = 12.5.sp,
                        )
                    }
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AbButton("A", pointA != null, Modifier.weight(1f)) {
                            pointA = player.currentPosition
                            pointB = null
                        }
                        AbButton("B", pointB != null, Modifier.weight(1f)) {
                            val a = pointA
                            if (a != null && player.currentPosition > a + 300) {
                                pointB = player.currentPosition
                                player.seekTo(a)
                                if (!player.isPlaying) player.play()
                            }
                        }
                        AbButton("✕", false, Modifier.weight(1f)) {
                            pointA = null
                            pointB = null
                        }
                    }
                }
            }
        }

        // Wiederholung
        GlassCard(
            Modifier.fillMaxWidth(),
            onClick = {
                repeat = !repeat
                player.repeatMode = if (repeat) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            },
        ) {
            Row(
                Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassIcon(
                    if (repeat) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat,
                    if (repeat) GlassTint.Teal else GlassTint.Slate,
                    size = 36.dp,
                )
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.nj_repeat), color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(
                        stringResource(if (repeat) R.string.nj_repeat_on else R.string.nj_repeat_off),
                        color = c.inkSoft,
                        fontSize = 12.5.sp,
                    )
                }
            }
        }
    }
    }
    }
    }
}

@Composable
private fun PlayerButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: GlassTint,
    size: Int,
    onClick: () -> Unit,
) {
    Box(Modifier.clip(RoundedCornerShape((size * .32f).dp)).clickable(onClick = onClick)) {
        GlassIcon(icon, tint, size = size.dp)
    }
}

fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

@Composable
private fun AbButton(label: String, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalGlassColors.current
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) GlassPalette.Teal.copy(alpha = .3f) else c.chip)
            .border(1.5.dp, if (active) GlassPalette.Teal else Color.Transparent, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = c.ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
    }
}

/** Merkt sich pro Datei die zuletzt gesehene Stelle. */
object NjResume {
    private fun key(path: String) = "nj_pos_" + path.hashCode()

    fun get(path: String): Long =
        runCatching { com.junkfood.seal.util.PreferenceUtil.run { key(path).getLong(0L) } }.getOrDefault(0L)

    fun save(path: String, pos: Long, duration: Long) {
        val k = key(path)
        val keep = pos > 5_000 && (duration <= 0 || pos < duration - 5_000)
        runCatching { com.junkfood.seal.util.PreferenceUtil.run { k.updateLong(if (keep) pos else 0L) } }
        NjWatched.saveDuration(path, duration)
    }
}

@Composable
private fun NjVideoChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalGlassColors.current
    GlassCard(modifier, shape = RoundedCornerShape(16.dp), onClick = onClick) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, null, tint = GlassPalette.Gold, modifier = Modifier.size(22.dp))
            Text(label, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun NjSubCard(on: Boolean, size: Int, box: Boolean, onOn: (Boolean) -> Unit, onSize: (Int) -> Unit, onBox: (Boolean) -> Unit) {
    val c = LocalGlassColors.current
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassIcon(Icons.Outlined.ClosedCaption, if (on) GlassTint.Teal else GlassTint.Slate, size = 36.dp)
                Text(stringResource(R.string.nj_sub_style), color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                androidx.compose.material3.Switch(checked = on, onCheckedChange = onOn)
            }
            if (on) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(R.string.nj_sub_small, R.string.nj_sub_medium, R.string.nj_sub_large).forEachIndexed { i, r ->
                        SubChip(stringResource(r), size == i, Modifier.weight(1f)) { onSize(i) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SubChip(stringResource(R.string.nj_sub_outline), !box, Modifier.weight(1f)) { onBox(false) }
                    SubChip(stringResource(R.string.nj_sub_box), box, Modifier.weight(1f)) { onBox(true) }
                }
            }
        }
    }
}

@Composable
private fun SubChip(label: String, sel: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalGlassColors.current
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (sel) GlassPalette.Gold.copy(alpha = .25f) else c.chip)
            .border(1.5.dp, if (sel) GlassPalette.Gold else Color.Transparent, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = c.ink, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
