package com.junkfood.seal.ui.page.nj

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.os.Build
import android.util.Rational
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateInt
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** 4.0: Untertitel-Stil (Größe 0/1/2, Hintergrund-Kasten) – gilt für alle Videos. */
object NjSubStyle {
    private const val SIZE = "nj_sub_size"
    private const val BOX = "nj_sub_box"
    private const val ON = "nj_sub_on"

    var size: Int
        get() = SIZE.getInt(1)
        set(v) { SIZE.updateInt(v) }

    var box: Boolean
        get() = BOX.getBoolean(false)
        set(v) { BOX.updateBoolean(v) }

    var on: Boolean
        get() = ON.getBoolean(true)
        set(v) { ON.updateBoolean(v) }

    fun fraction(size: Int = this.size) = SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * when (size) { 0 -> .8f; 2 -> 1.45f; else -> 1.1f }

    fun apply(view: PlayerView, size: Int = this.size, box: Boolean = this.box) {
        view.subtitleView?.apply {
            setApplyEmbeddedStyles(false)
            setFractionalTextSize(fraction(size))
            setStyle(
                CaptionStyleCompat(
                    android.graphics.Color.WHITE,
                    if (box) 0xB3000000.toInt() else android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT,
                    if (box) CaptionStyleCompat.EDGE_TYPE_NONE else CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                    android.graphics.Color.BLACK,
                    null,
                )
            )
        }
    }

    /** Eingebettete Untertitel ein-/ausschalten (bevorzugt App-Sprache, dann ar/de/en). */
    fun select(player: Player, on: Boolean = this.on) {
        val lang = runCatching { NjAppLanguage.tag() }.getOrDefault("").ifEmpty { java.util.Locale.getDefault().language }
        player.trackSelectionParameters =
            player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !on)
                .setPreferredTextLanguages(*listOf(lang, "ar", "de", "en").distinct().toTypedArray())
                .setSelectUndeterminedTextLanguage(true)
                .build()
    }

    fun hasText(player: Player) = player.currentTracks.groups.any { it.type == C.TRACK_TYPE_TEXT }
}

tailrec fun Context.njActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.njActivity()
        else -> null
    }

/** Bild-im-Bild: Seitenverhältnis aus dem Video (Android erlaubt 1:2,39 … 2,39:1). */
object NjPip {
    val supported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O

    private fun params(player: Player, auto: Boolean): PictureInPictureParams? {
        if (!supported) return null
        val vs = player.videoSize
        val r = if (vs.width > 0 && vs.height > 0) (vs.width.toFloat() / vs.height).coerceIn(.42f, 2.38f) else 16f / 9
        val b = PictureInPictureParams.Builder().setAspectRatio(Rational((r * 1000).roundToInt(), 1000))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) b.setAutoEnterEnabled(auto).setSeamlessResizeEnabled(true)
        return b.build()
    }

    fun enter(activity: Activity?, player: Player) {
        val p = params(player, true) ?: return
        runCatching { activity?.enterPictureInPictureMode(p) }
    }

    /** Beim Verlassen der App (Home) automatisch in Bild-im-Bild, solange das Video läuft (Android 12+). */
    fun autoEnter(activity: Activity?, player: Player, enabled: Boolean) {
        val p = params(player, enabled) ?: return
        runCatching { activity?.setPictureInPictureParams(p) }
    }
}

@Composable
fun rememberInPip(): Boolean {
    val act = LocalContext.current.njActivity() as? ComponentActivity
    var inPip by remember { mutableStateOf(act?.let { Build.VERSION.SDK_INT >= 24 && it.isInPictureInPictureMode } ?: false) }
    DisposableEffect(act) {
        val l = androidx.core.util.Consumer<androidx.core.app.PictureInPictureModeChangedInfo> { inPip = it.isInPictureInPictureMode }
        act?.addOnPictureInPictureModeChangedListener(l)
        onDispose { act?.removeOnPictureInPictureModeChangedListener(l) }
    }
    return inPip
}

/**
 * Videofläche mit Gesten:
 * Doppeltipp links/rechts = ±10 s, senkrecht wischen rechts = Lautstärke, links = Helligkeit,
 * zwei Finger = Zoom (1–3×), einfacher Tipp = [onTap].
 */
@Composable
fun NjVideoSurface(
    player: Player,
    modifier: Modifier = Modifier,
    gestures: Boolean = true,
    subSize: Int = NjSubStyle.size,
    subBox: Boolean = NjSubStyle.box,
    onTap: () -> Unit = { if (player.isPlaying) player.pause() else player.play() },
) {
    val context = LocalContext.current
    val activity = context.njActivity()
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    var scale by remember { mutableFloatStateOf(1f) }
    var hud by remember { mutableStateOf<String?>(null) }
    var hudKey by remember { mutableStateOf(0) }
    LaunchedEffect(hudKey) {
        if (hud != null) {
            delay(800)
            hud = null
        }
    }
    fun show(s: String) {
        hud = s
        hudKey++
    }
    Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
        AndroidView(
            factory = {
                PlayerView(it).apply {
                    useController = false
                    this.player = player
                    NjSubStyle.apply(this)
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                }
            },
            update = { NjSubStyle.apply(it, subSize, subBox) },
            onRelease = { it.player = null },
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        )
        if (gestures)
            Box(
                Modifier.fillMaxSize()
                    .pointerInput(player) {
                        detectTapGestures(
                            onTap = { onTap() },
                            onDoubleTap = { o ->
                                val fwd = o.x > size.width / 2f
                                val pos = player.currentPosition + if (fwd) 10_000 else -10_000
                                player.seekTo(pos.coerceAtLeast(0))
                                show(if (fwd) "+10 s ⏩" else "⏪ −10 s")
                            },
                        )
                    }
                    .pointerInput(player) {
                        var right = true
                        var acc = 0f
                        detectVerticalDragGestures(
                            onDragStart = { o ->
                                right = o.x > size.width / 2f
                                acc = 0f
                            },
                        ) { change, dy ->
                            change.consume()
                            if (right) {
                                val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                acc += -dy / size.height * max * 1.6f
                                val step = acc.toInt()
                                if (step != 0) {
                                    acc -= step
                                    val v = (audio.getStreamVolume(AudioManager.STREAM_MUSIC) + step).coerceIn(0, max)
                                    runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0) }
                                }
                                show("🔊 " + (audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max.coerceAtLeast(1)) + "%")
                            } else {
                                val w = activity?.window ?: return@detectVerticalDragGestures
                                val cur = w.attributes.screenBrightness.let { if (it < 0) .5f else it }
                                val nb = (cur - dy / size.height * 1.4f).coerceIn(.02f, 1f)
                                w.attributes = w.attributes.apply { screenBrightness = nb }
                                show("☀ " + (nb * 100).roundToInt() + "%")
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val ev = awaitPointerEvent()
                                if (ev.changes.count { it.pressed } >= 2) {
                                    scale = (scale * ev.calculateZoom()).coerceIn(1f, 3f)
                                    ev.changes.forEach { it.consume() }
                                    show("🔍 " + ((scale * 10).roundToInt() / 10f) + "×")
                                }
                            } while (ev.changes.any { it.pressed })
                        }
                    }
            )
        AnimatedVisibility(hud != null, enter = fadeIn(), exit = fadeOut()) {
            Text(
                hud.orEmpty(),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                modifier = Modifier.background(Color.Black.copy(alpha = .55f), RoundedCornerShape(14.dp)).padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
    // Helligkeit beim Verlassen zurück auf System
    DisposableEffect(activity) {
        onDispose {
            activity?.window?.let { w -> w.attributes = w.attributes.apply { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE } }
        }
    }
}

/** Vollbild: Systemleisten aus, Querformat bei breiten Videos, Steuerung blendet sich aus. */
@Composable
fun NjVideoFullscreen(player: Player, title: String, onExit: () -> Unit) {
    val activity = LocalContext.current.njActivity()
    DisposableEffect(activity) {
        val w = activity?.window
        val ctl = w?.let { WindowCompat.getInsetsController(it, it.decorView) }
        ctl?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        ctl?.hide(WindowInsetsCompat.Type.systemBars())
        val before = activity?.requestedOrientation
        val vs = player.videoSize
        if (vs.width > vs.height) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            ctl?.show(WindowInsetsCompat.Type.systemBars())
            if (before != null) activity.requestedOrientation = before
        }
    }
    var controls by remember { mutableStateOf(true) }
    var playing by remember { mutableStateOf(player.isPlaying) }
    var pos by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(controls) {
        if (controls) {
            delay(3500)
            controls = false
        }
    }
    LaunchedEffect(player) {
        while (true) {
            playing = player.isPlaying
            val d = player.duration
            pos = if (d > 0) player.currentPosition.toFloat() / d else 0f
            delay(250)
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        NjVideoSurface(player, Modifier.fillMaxSize(), onTap = { controls = !controls })
        AnimatedVisibility(controls, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(
                    Modifier.fillMaxWidth().background(Color.Black.copy(alpha = .35f)).padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onExit) { Icon(Icons.Outlined.FullscreenExit, null, tint = Color.White) }
                    Text(title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (NjPip.supported)
                        IconButton(onClick = { NjPip.enter(activity, player) }) {
                            Icon(Icons.Outlined.PictureInPictureAlt, null, tint = Color.White)
                        }
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = .35f)).padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        IconButton(onClick = { if (player.isPlaying) player.pause() else player.play() }) {
                            Icon(if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, null, tint = Color.White)
                        }
                        Slider(
                            value = pos,
                            onValueChange = {
                                pos = it
                                player.seekTo((it * player.duration.coerceAtLeast(0)).toLong())
                                controls = true
                            },
                            colors = SliderDefaults.colors(thumbColor = GlassPalette.Gold, activeTrackColor = GlassPalette.Teal),
                            modifier = Modifier.weight(1f),
                        )
                        Text(formatTime(player.currentPosition), color = Color.White, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
