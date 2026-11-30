package com.junkfood.seal.ui.page.nj

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import com.junkfood.seal.MainActivity
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateString
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Hintergrund-Wiedergabe für die Hörbibliothek (Benachrichtigung, Sperrbildschirm, Bluetooth-Tasten). */
class NjAudioService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val player =
            ExoPlayer.Builder(this)
                .setAudioAttributes(
                    AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(),
                    true,
                )
                .setHandleAudioBecomingNoisy(true)
                .setSeekBackIncrementMs(15_000)
                .setSeekForwardIncrementMs(15_000)
                .build()
        val open =
            PendingIntent.getActivity(
                this,
                11,
                Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        session = MediaSession.Builder(this, player).setSessionActivity(open).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }
}

/** Zustand der Hörbibliothek für die Oberfläche. */
data class NjNowPlaying(
    val path: String = "",
    val title: String = "",
    val category: String = "",
    val playing: Boolean = false,
    val position: Long = 0,
    val duration: Long = 0,
    val index: Int = 0,
    val count: Int = 0,
    val speed: Float = 1f,
    val sleepEndsAt: Long = 0, // 0 = aus, -1 = am Ende des Titels
)

object NjAudio {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var controller: MediaController? = null
    private var connecting = false
    private val pending = mutableListOf<(MediaController) -> Unit>()
    private val state = MutableStateFlow(NjNowPlaying())
    val nowPlaying: StateFlow<NjNowPlaying> = state.asStateFlow()
    private var ticker: Job? = null
    private var sleepJob: Job? = null
    private var endOfTrack = false
    private var categories: Map<String, String> = emptyMap()

    private fun withController(context: Context, block: (MediaController) -> Unit) {
        controller?.let { return block(it) }
        pending += block
        if (connecting) return
        connecting = true
        val token = SessionToken(context.applicationContext, ComponentName(context.applicationContext, NjAudioService::class.java))
        val future = MediaController.Builder(context.applicationContext, token).buildAsync()
        future.addListener(
            {
                connecting = false
                val c = runCatching { future.get() }.getOrNull() ?: return@addListener
                controller = c
                c.addListener(
                    object : Player.Listener {
                        override fun onEvents(player: Player, events: Player.Events) = update()

                        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                            // Schlaf-Timer „Ende des Titels“: beim automatischen Wechsel anhalten
                            if (endOfTrack && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                                controller?.pause()
                                endOfTrack = false
                                state.value = state.value.copy(sleepEndsAt = 0)
                            }
                        }
                    }
                )
                pending.toList().forEach { it(c) }
                pending.clear()
                startTicker()
            },
            MoreExecutors.directExecutor(),
        )
    }

    private fun startTicker() {
        if (ticker?.isActive == true) return
        ticker = scope.launch {
            while (isActive) {
                update()
                val c = controller
                if (c != null && c.isPlaying) {
                    val path = c.currentMediaItem?.mediaId.orEmpty()
                    if (path.isNotEmpty()) NjResume.save(path, c.currentPosition, c.duration)
                }
                delay(1000)
            }
        }
    }

    private fun update() {
        val c = controller ?: return
        val item = c.currentMediaItem
        state.value =
            state.value.copy(
                path = item?.mediaId.orEmpty(),
                title = item?.mediaMetadata?.title?.toString().orEmpty(),
                category = item?.mediaMetadata?.albumTitle?.toString().orEmpty(),
                playing = c.isPlaying,
                position = c.currentPosition.coerceAtLeast(0),
                duration = c.duration.takeIf { it > 0 } ?: 0,
                index = c.currentMediaItemIndex,
                count = c.mediaItemCount,
                speed = c.playbackParameters.speed,
            )
    }

    /** Spielt [list] ab, beginnend bei [start] – an der zuletzt gehörten Stelle. */
    fun play(context: Context, list: List<DownloadedVideoInfo>, start: Int, categoryLabel: (DownloadedVideoInfo) -> String) {
        context.startService(Intent(context, NjAudioService::class.java))
        withController(context) { c ->
            val items =
                list.map { info ->
                    MediaItem.Builder()
                        .setMediaId(info.videoPath)
                        .setUri(Uri.fromFile(File(info.videoPath)))
                        .setMediaMetadata(
                            MediaMetadata.Builder()
                                .setTitle(info.videoTitle)
                                .setArtist(info.videoAuthor.takeIf { it.isNotBlank() && it != "null" } ?: "NJ Video")
                                .setAlbumTitle(categoryLabel(info))
                                .apply { if (info.thumbnailUrl.startsWith("http")) setArtworkUri(Uri.parse(info.thumbnailUrl)) }
                                .build()
                        )
                        .build()
                }
            c.setMediaItems(items, start, NjResume.get(list[start].videoPath))
            c.prepare()
            c.play()
            update()
        }
    }

    fun toggle(context: Context) = withController(context) { if (it.isPlaying) it.pause() else it.play() }

    fun seekBy(context: Context, ms: Long) = withController(context) { it.seekTo((it.currentPosition + ms).coerceAtLeast(0)) }

    fun seekTo(context: Context, ms: Long) = withController(context) { it.seekTo(ms) }

    fun next(context: Context) = withController(context) { if (it.hasNextMediaItem()) it.seekToNextMediaItem() }

    fun previous(context: Context) = withController(context) { it.seekToPreviousMediaItem() }

    fun setSpeed(context: Context, speed: Float) = withController(context) { it.setPlaybackSpeed(speed) }

    fun stop(context: Context) = withController(context) {
        it.stop()
        it.clearMediaItems()
        cancelSleep(context)
        update()
    }

    /** Schlaf-Timer: [minutes] > 0 → nach Minuten pausieren, -1 → am Ende des Titels, 0 → aus. */
    fun sleep(context: Context, minutes: Int) {
        sleepJob?.cancel()
        withController(context) { c ->
            endOfTrack = minutes == -1
            state.value =
                state.value.copy(sleepEndsAt = when {
                    minutes > 0 -> System.currentTimeMillis() + minutes * 60_000L
                    minutes == -1 -> -1
                    else -> 0
                })
            if (minutes > 0)
                sleepJob = scope.launch {
                    delay(minutes * 60_000L)
                    controller?.pause()
                    state.value = state.value.copy(sleepEndsAt = 0)
                }
        }
    }

    private fun cancelSleep(context: Context) {
        sleepJob?.cancel()
        endOfTrack = false
        state.value = state.value.copy(sleepEndsAt = 0)
    }

    // ---------------------------------------------------------------- Kategorien

    private const val CAT_KEY = "nj_audio_categories"
    private const val CUSTOM_KEY = "nj_audio_custom_categories"
    val builtIn = listOf("lesson", "nasheed", "quran", "story")
    private val catState = MutableStateFlow(loadCats())
    val categoryMap: StateFlow<Map<String, String>> = catState.asStateFlow()
    private val customState = MutableStateFlow(loadCustom())
    val customCategories: StateFlow<List<String>> = customState.asStateFlow()

    private fun loadCats(): Map<String, String> =
        runCatching {
                Json.parseToJsonElement(CAT_KEY.getString().ifEmpty { "{}" }).jsonObject.mapValues { it.value.jsonPrimitive.content }
            }
            .getOrDefault(emptyMap())

    private fun loadCustom(): List<String> =
        runCatching { CUSTOM_KEY.getString().split('\n').filter { it.isNotBlank() } }.getOrDefault(emptyList())

    fun categoryOf(path: String): String = catState.value[path].orEmpty()

    fun setCategory(path: String, category: String) {
        val m = catState.value.toMutableMap()
        m[path] = category // "" = in der Bibliothek ohne Kategorie
        catState.value = m
        CAT_KEY.updateString(JsonObject(m.mapValues { JsonPrimitive(it.value) }).toString())
    }

    fun addCustom(name: String) {
        val n = name.trim().take(24)
        if (n.isEmpty() || n in customState.value || n in builtIn) return
        customState.value = customState.value + n
        CUSTOM_KEY.updateString(customState.value.joinToString("\n"))
    }

    fun removeCustom(name: String) {
        customState.value = customState.value - name
        CUSTOM_KEY.updateString(customState.value.joinToString("\n"))
        catState.value.filterValues { it == name }.keys.forEach { setCategory(it, "") }
    }

    fun removeFromLibrary(path: String) {
        val m = catState.value.toMutableMap()
        m.remove(path)
        catState.value = m
        CAT_KEY.updateString(JsonObject(m.mapValues { JsonPrimitive(it.value) }).toString())
    }
}
