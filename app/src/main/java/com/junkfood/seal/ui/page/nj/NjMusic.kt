package com.junkfood.seal.ui.page.nj

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaController
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionToken
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.junkfood.seal.App
import com.junkfood.seal.MainActivity
import com.junkfood.seal.R
import com.junkfood.seal.NjWidgetState
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateString
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/*
 * 3.6.0 – Musik: Hintergrund-Wiedergabe (media3-session), „قوائمي“ (eigene Listen), Equalizer,
 * Android Auto (MediaLibraryService) und Player-Widget 4×2 (Entwurf 5أ).
 */

/** Ein abspielbarer Titel (Pfad = mediaId). */
@Serializable
data class NjTrack(val path: String, val title: String, val artist: String = "", val cover: String = "")

@Serializable
data class NjPlaylist(val id: String, val name: String, val paths: List<String> = emptyList())

/** Alle heruntergeladenen Audiodateien (neueste zuerst) aus dem Verlauf. */
object NjLibrary {
    @Volatile private var cache: List<NjTrack> = emptyList()

    fun cached(): List<NjTrack> = cache

    internal fun setForTest(list: List<NjTrack>) {
        cache = list
    }

    suspend fun audio(): List<NjTrack> =
        withContext(Dispatchers.IO) {
            val list =
                runCatching { DatabaseUtil.getHistoryList() }
                    .getOrDefault(emptyList())
                    .asReversed()
                    .filter { isAudioFile(it.videoPath) && exists(it.videoPath) }
                    .distinctBy { it.videoPath }
                    .map { info ->
                        val (artist, title) = NjTrackMeta.split(info.videoTitle, info.videoAuthor)
                        NjTrack(info.videoPath, title, artist)
                    }
            cache = list
            list
        }

    fun exists(path: String) = NjStream.isStream(path) || path.startsWith("content://") || NjMusicDebug.offline || File(path).exists()

    fun find(path: String): NjTrack? = cache.firstOrNull { it.path == path }

    fun trackFor(path: String, fallbackTitle: String = ""): NjTrack =
        find(path) ?: NjStream.known(path)
            ?: NjTrackMeta.split(fallbackTitle.ifBlank { File(path).nameWithoutExtension }, "").let { (a, t) ->
                NjTrack(path, t, a)
            }
}

/** Eigene Wiedergabelisten – lokal in filesDir/nj_playlists.json (bleiben auf dem Gerät). */
object NjPlaylists {
    private val json = Json { ignoreUnknownKeys = true }
    val all = MutableStateFlow<List<NjPlaylist>>(emptyList())
    @Volatile private var loaded = false

    private fun file() = File(App.context.filesDir, "nj_playlists.json")

    fun load(): List<NjPlaylist> {
        if (!loaded) {
            all.value =
                runCatching { json.decodeFromString<List<NjPlaylist>>(file().readText()) }.getOrDefault(emptyList())
            loaded = true
        }
        localizeFavorites()
        return all.value
    }

    /** Lieblingslieder in der aktuellen Sprache benennen (sofern nicht selbst umbenannt). */
    private val favDefaults = setOf("Favorite songs", "Lieblingslieder", "أغانيّ المفضّلة")

    private fun localizeFavorites() {
        val fav = all.value.firstOrNull { it.id == NjFavSongs.ID } ?: return
        val name = runCatching { App.context.getString(com.junkfood.seal.R.string.nj_favorites) }.getOrNull() ?: return
        if (fav.name != name && fav.name in favDefaults) save(all.value.map { if (it.id == NjFavSongs.ID) it.copy(name = name) else it })
    }

    private fun save(list: List<NjPlaylist>) {
        all.value = list
        runCatching { file().writeText(json.encodeToString(list)) }
    }

    fun get(id: String) = load().firstOrNull { it.id == id }

    /** 4.0: Listen aus einer Sicherung zusammenführen (gleiche ID → fehlende Titel ergänzen). */
    fun merge(incoming: List<NjPlaylist>): Int {
        val cur = load().associateBy { it.id }.toMutableMap()
        var added = 0
        incoming.forEach { p ->
            val old = cur[p.id]
            if (old == null) {
                cur[p.id] = p
                added++
            } else cur[p.id] = old.copy(paths = (old.paths + p.paths).distinct())
        }
        save(cur.values.toList())
        return added
    }

    fun create(name: String, paths: List<String> = emptyList()): NjPlaylist {
        val p = NjPlaylist("p" + System.currentTimeMillis().toString(36), name.trim().ifEmpty { "♪" }, paths.distinct())
        save(load() + p)
        return p
    }

    /** Liste mit fester Kennung (Favoriten). */
    fun createWithId(id: String, name: String): NjPlaylist {
        get(id)?.let { return it }
        val p = NjPlaylist(id, name)
        save(listOf(p) + load())
        return p
    }

    fun rename(id: String, name: String) = save(load().map { if (it.id == id) it.copy(name = name.trim().ifEmpty { it.name }) else it })

    fun delete(id: String) = save(load().filterNot { it.id == id })

    fun add(id: String, paths: List<String>) =
        save(load().map { if (it.id == id) it.copy(paths = (it.paths + paths).distinct()) else it })

    fun remove(id: String, path: String) = save(load().map { if (it.id == id) it.copy(paths = it.paths - path) else it })

    fun move(id: String, from: Int, to: Int) =
        save(
            load().map { pl ->
                if (pl.id != id || from !in pl.paths.indices || to !in pl.paths.indices) pl
                else pl.copy(paths = pl.paths.toMutableList().apply { add(to, removeAt(from)) })
            }
        )

    /** Titel einer Liste (nur noch vorhandene Dateien). */
    fun tracks(pl: NjPlaylist): List<NjTrack> =
        pl.paths.filter { NjLibrary.exists(it) }.map { NjLibrary.trackFor(it) }
}

/** Titel/Künstler/Cover aus der Datei (ID3) – mit kleinem Zwischenspeicher. */
object NjTrackMeta {
    data class Info(val title: String, val artist: String, val durationMs: Long, val cover: Bitmap?)

    private val cache = object : LinkedHashMap<String, Info>(32, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Info>?) = size > 24
    }

    internal fun put(path: String, info: Info) = synchronized(cache) { cache[path] = info }

    /** 4.19.0: nach dem Bearbeiten der Liedangaben neu lesen. */
    fun forget(path: String) = synchronized(cache) { cache.remove(path) }

    /** „Künstler - Titel“ aufteilen, falls kein Künstler bekannt ist. */
    fun split(title: String, author: String): Pair<String, String> {
        val clean = title.replace(Regex(NjSmartDl.TITLE_NOISE), "").trim()
        val i = clean.indexOf(" - ")
        return if (i in 1 until clean.length - 3) clean.substring(0, i).trim() to clean.substring(i + 3).trim()
        else author.removeSuffix(" - Topic").trim() to clean
    }

    fun read(context: Context, path: String, fallback: NjTrack? = null): Info {
        synchronized(cache) { cache[path]?.let { return it } }
        if (NjStream.isStream(path)) {
            // Stream: Angaben aus der Suche, Cover wird im Hintergrund geladen (nie Netz auf dem Hauptthread)
            val base = fallback?.takeIf { it.title.isNotBlank() } ?: NjLibrary.trackFor(path)
            val pic = NjStream.cover(path)
            val info = Info(base.title, base.artist, 0L, pic)
            if (pic != null) synchronized(cache) { cache[path] = info }
            return info
        }
        val r = MediaMetadataRetriever()
        val info =
            runCatching {
                    if (path.startsWith("content://")) r.setDataSource(context, Uri.parse(path)) else r.setDataSource(path)
                    val t = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty()
                    val a = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty()
                    val d = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    val pic =
                        r.embeddedPicture?.let { bytes ->
                            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
                            var s = 1
                            while (o.outWidth / (s * 2) >= 480) s *= 2
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = s })
                        }
                    val base = fallback ?: NjLibrary.trackFor(path)
                    Info(t.ifBlank { base.title }, a.ifBlank { base.artist }, d, pic)
                }
                .getOrElse {
                    val base = fallback ?: NjLibrary.trackFor(path)
                    Info(base.title, base.artist, 0L, null)
                }
        runCatching { r.release() }
        synchronized(cache) { cache[path] = info }
        return info
    }

    /** Kräftigste Farbe des Covers für den Hintergrund (Entwurf 1أ). */
    fun accent(bitmap: Bitmap?): Int? {
        bitmap ?: return null
        val small = Bitmap.createScaledBitmap(bitmap, 12, 12, true)
        var best = 0
        var bestScore = -1f
        val hsv = FloatArray(3)
        for (x in 0 until 12) for (y in 0 until 12) {
            val p = small.getPixel(x, y)
            android.graphics.Color.colorToHSV(p, hsv)
            val score = hsv[1] * (1f - kotlin.math.abs(hsv[2] - .6f))
            if (score > bestScore) {
                bestScore = score
                best = p
            }
        }
        android.graphics.Color.colorToHSV(best, hsv)
        hsv[1] = hsv[1].coerceIn(.35f, .8f)
        hsv[2] = hsv[2].coerceIn(.38f, .62f)
        return android.graphics.Color.HSVToColor(hsv)
    }
}

/** Equalizer (abschaltbar) mit Voreinstellungen – Werte in Dezibel pro Bereich (tief → hoch). */
object NjEq {
    private const val ON = "nj_eq_on"
    private const val PRESET = "nj_eq_preset"
    private const val CUSTOM = "nj_eq_custom"

    enum class Preset(val db: FloatArray) {
        Normal(floatArrayOf(0f, 0f, 0f, 0f, 0f)),
        Bass(floatArrayOf(6f, 4f, 0f, 0f, 1f)),
        Voice(floatArrayOf(-2f, 0f, 3f, 4f, 1f)),
        Treble(floatArrayOf(0f, 0f, 0f, 3f, 6f)),
        Car(floatArrayOf(4f, 2f, 0f, 2f, 3f)),
        Custom(floatArrayOf(0f, 0f, 0f, 0f, 0f)),
    }

    val enabled = MutableStateFlow(runCatching { ON.getBoolean(false) }.getOrDefault(false))
    val preset = MutableStateFlow(runCatching { Preset.valueOf(PRESET.getString().ifEmpty { "Normal" }) }.getOrDefault(Preset.Normal))
    val custom =
        MutableStateFlow(
            runCatching { CUSTOM.getString().split(',').map { it.toFloat() }.toFloatArray().takeIf { it.size == 5 } }
                .getOrNull() ?: FloatArray(5)
        )

    private var eq: android.media.audiofx.Equalizer? = null

    fun gains(): FloatArray = if (preset.value == Preset.Custom) custom.value else preset.value.db

    fun attach(sessionId: Int) {
        runCatching { eq?.release() }
        eq = runCatching { android.media.audiofx.Equalizer(0, sessionId) }.getOrNull()
        apply()
    }

    fun release() {
        runCatching { eq?.release() }
        eq = null
    }

    fun setEnabled(v: Boolean) {
        enabled.value = v
        ON.updateBoolean(v)
        apply()
    }

    fun setPreset(p: Preset) {
        preset.value = p
        PRESET.updateString(p.name)
        apply()
    }

    fun setCustom(band: Int, db: Float) {
        val arr = gains().copyOf()
        arr[band] = db
        custom.value = arr
        CUSTOM.updateString(arr.joinToString(","))
        if (preset.value != Preset.Custom) {
            preset.value = Preset.Custom
            PRESET.updateString(Preset.Custom.name)
        }
        apply()
    }

    /** Überträgt die 5 Werte auf die Bänder des Geräts (nächstgelegene Mittenfrequenz). */
    fun apply() {
        val e = eq ?: return
        runCatching {
            if (!enabled.value) {
                e.enabled = false
                return
            }
            val g = gains()
            val centers = floatArrayOf(60f, 230f, 910f, 3600f, 14000f)
            val range = e.bandLevelRange
            for (b in 0 until e.numberOfBands) {
                val hz = e.getCenterFreq(b.toShort()) / 1000f
                var idx = 0
                var dist = Float.MAX_VALUE
                centers.forEachIndexed { i, c ->
                    val d = kotlin.math.abs(kotlin.math.ln(hz.coerceAtLeast(1f) / c))
                    if (d < dist) {
                        dist = d
                        idx = i
                    }
                }
                val mb = (g[idx] * 100).toInt().coerceIn(range[0].toInt(), range[1].toInt())
                e.setBandLevel(b.toShort(), mb.toShort())
            }
            e.enabled = true
        }
    }
}

/** Letzte Warteschlange – damit Weiterhören (Widget, Android Auto, Neustart) möglich ist. */
@Serializable
data class NjQueue(val tracks: List<NjTrack> = emptyList(), val index: Int = 0, val position: Long = 0L)

object NjQueueStore {
    private const val KEY = "nj_music_queue"
    private val json = Json { ignoreUnknownKeys = true }

    fun load(): NjQueue = runCatching { json.decodeFromString<NjQueue>(KEY.getString()) }.getOrDefault(NjQueue())

    fun save(q: NjQueue) = runCatching { KEY.updateString(json.encodeToString(q)) }
}

fun NjTrack.toMediaItem(): MediaItem {
    NjStream.remember(this)
    return MediaItem.Builder()
        .setMediaId(path)
        .setUri(
            when {
                NjStream.isStream(path) -> NjStream.playUri(path)
                path.startsWith("content://") -> Uri.parse(path)
                else -> Uri.fromFile(File(path))
            }
        )
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist.ifBlank { null })
                .setArtworkUri(cover.takeIf { it.startsWith("http") }?.let { Uri.parse(it) })
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                .build()
        )
        .build()
}

fun MediaItem.toTrack(): NjTrack =
    NjTrack(mediaId, mediaMetadata.title?.toString().orEmpty(), mediaMetadata.artist?.toString().orEmpty(), mediaMetadata.artworkUri?.toString().orEmpty())

/** Hintergrund-Wiedergabe + Bibliothek für Android Auto. */
@OptIn(UnstableApi::class)
class NjMusicService : MediaLibraryService() {
    private var session: MediaLibrarySession? = null
    private lateinit var player: ExoPlayer
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var ticker: Job? = null
    private var lyricsFor: String? = null
    private var lyrics: NjLyrics.Lyrics? = null
    private var lastLine = -2
    private var heardPath: String? = null
    private var heardMs = 0L
    private var counted = false
    private var retried: String? = null
    private var fadeIn = true
    private var fadeOut = true

    override fun onCreate() {
        super.onCreate()
        player =
            ExoPlayer.Builder(this)
                .setMediaSourceFactory(NjStream.mediaSourceFactory(this))
                .setAudioAttributes(NjSound.attributes(), true)
                .setHandleAudioBecomingNoisy(true)
                .setWakeMode(C.WAKE_MODE_LOCAL)
                .build()
        val sessionId = Util.generateAudioSessionIdV21(this)
        player.audioSessionId = sessionId
        NjEq.attach(sessionId)
        NjSound.attach(this, player, sessionId)

        val open =
            PendingIntent.getActivity(
                this,
                7301,
                Intent(this, MainActivity::class.java).putExtra(EXTRA_OPEN_MUSIC, true).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        session = MediaLibrarySession.Builder(this, player, LibraryCallback()).setSessionActivity(open).build()

        // letzte Warteschlange wiederherstellen (pausiert)
        val q = NjQueueStore.load()
        val tracks = q.tracks.filter { NjLibrary.exists(it.path) }
        if (tracks.isNotEmpty()) {
            player.setMediaItems(tracks.map { it.toMediaItem() }, q.index.coerceIn(0, tracks.size - 1), q.position)
            player.prepare()
        }

        player.addListener(
            object : Player.Listener {
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    // Schlaf-Timer „Ende des Liedes“: beim automatischen Wechsel anhalten
                    // Wiederholung desselben Liedes zählt erneut
                    if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) {
                        heardMs = 0
                        counted = false
                    }
                    if ((reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO || reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) && NjSleep.endOfTrack.value) {
                        player.pause()
                        player.seekTo(0)
                        NjSleep.cancel()
                    }
                    persist()
                    refresh()
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    // Ende der Warteschlange: „Ende des Liedes“ ist erledigt
                    if (playbackState == Player.STATE_ENDED) NjSleep.endOfTrack.value = false
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    // Timer ist während der Pause abgelaufen → einfach aus, nicht sofort wieder anhalten
                    if (isPlaying && NjSleep.endAt.value in 1..System.currentTimeMillis()) {
                        NjSleep.cancel()
                        player.volume = 1f
                    }
                    persist()
                    refresh()
                    if (isPlaying) startTicker() else {
                    ticker?.cancel()
                    if (NjSleep.endAt.value == 0L) player.volume = 1f
                }
                }

                override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) = refresh()

                /** Stream nicht abspielbar (Adresse abgelaufen, Netz weg) → einmal neu holen, sonst nächstes Lied. */
                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    val path = player.currentMediaItem?.mediaId ?: return
                    if (!NjStream.isStream(path)) return
                    NjStream.forget(NjStream.pageUrl(path))
                    if (retried != path) {
                        retried = path
                        player.prepare()
                        player.play()
                    } else if (player.hasNextMediaItem()) {
                        player.seekToNextMediaItem()
                        player.prepare()
                        player.play()
                    }
                }
            }
        )
        refresh()
    }

    private fun persist() {
        val count = player.mediaItemCount
        if (count == 0) {
            NjQueueStore.save(NjQueue())
            return
        }
        val items = (0 until count).map { player.getMediaItemAt(it).toTrack() }
        NjQueueStore.save(NjQueue(items, player.currentMediaItemIndex, player.currentPosition))
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker =
            scope.launch {
                var n = 0
                while (isActive) {
                    // Schlaf-Timer + sanfter Übergang (Lautstärke)
                    val sleep = NjSleep.factor()
                    if (sleep == null) {
                        player.pause()
                        player.volume = 1f
                        NjSleep.cancel()
                    } else {
                        val fade = NjFade.factor(player.currentPosition, player.duration.takeIf { it > 0 } ?: 0L, fadeIn = fadeIn, fadeOut = fadeOut)
                        val v = minOf(sleep, fade) * NjPrayer.duck()
                        if (kotlin.math.abs(player.volume - v) > .005f) player.volume = v
                    }
                    // Hör-Statistik: ab 30 s zählt das Lied als gehört
                    val cur = player.currentMediaItem?.mediaId
                    if (cur != heardPath) {
                        heardPath = cur
                        heardMs = 0
                        counted = false
                    } else if (!counted && cur != null && !NjStream.isStream(cur)) {
                        heardMs += 200
                        if (heardMs >= NjPlays.COUNT_AFTER_MS) {
                            counted = true
                            val p = cur
                            launch(Dispatchers.IO) { NjPlays.record(p) }
                        }
                    }
                    // 4.19.0: Nicht-Musik überspringen (music_offtopic)
                    NjMusicSkip.tick(this, cur, player.currentPosition, player.duration.takeIf { it > 0 } ?: 0L)?.let { player.seekTo(it) }
                    val l = lyrics
                    if (l != null && l.synced) {
                        val line = l.indexAt(player.currentPosition)
                        if (line != lastLine) {
                            lastLine = line
                            NjPlayerWidget.update(this@NjMusicService, snapshot())
                        }
                    }
                    if (++n % 40 == 0) persist()
                    delay(200)
                }
            }
    }

    private fun refresh() {
        val item = player.currentMediaItem
        val path = item?.mediaId
        if (path != null && path != lyricsFor) {
            lyricsFor = path
            NjSound.onTrack(path)
            smartFade(path)
            lyrics = null
            lastLine = -2
            val t = item.toTrack()
            scope.launch {
                val meta = withContext(Dispatchers.IO) { NjTrackMeta.read(this@NjMusicService, path, t) }
                val l = withContext(Dispatchers.IO) { runCatching { NjLyrics.load(path, meta.title, meta.artist, meta.durationMs, network = true) }.getOrNull() }
                if (lyricsFor == path) {
                    lyrics = l
                    NjPlayerWidget.update(this@NjMusicService, snapshot())
                }
            }
        }
        NjPlayerWidget.update(this, snapshot())
    }

    /** Lückenlos: zwischen Titeln desselben Albums nicht aus-/einblenden. */
    private fun smartFade(path: String) {
        fadeIn = true
        fadeOut = true
        if (!NjSound.smartFade.value) return
        val i = player.currentMediaItemIndex
        val prev = if (i > 0) player.getMediaItemAt(i - 1).mediaId else null
        val next = if (i + 1 < player.mediaItemCount) player.getMediaItemAt(i + 1).mediaId else null
        scope.launch {
            val (a, p, n) = withContext(Dispatchers.IO) { Triple(NjAlbum.of(path), prev?.let { NjAlbum.of(it) }, next?.let { NjAlbum.of(it) }) }
            if (lyricsFor != path) return@launch
            fadeIn = !NjAlbum.same(p, a)
            fadeOut = !NjAlbum.same(a, n)
        }
    }

    private fun snapshot(): NjPlayerWidget.State {
        val item = player.currentMediaItem ?: return NjPlayerWidget.State()
        val t = item.toTrack()
        val meta = NjTrackMeta.read(this, t.path, t)
        val l = lyrics
        val idx = if (l != null && l.synced) l.indexAt(player.currentPosition) else -1
        return NjPlayerWidget.State(
            title = meta.title,
            artist = meta.artist,
            cover = meta.cover,
            playing = player.isPlaying,
            line = if (idx >= 0) l!!.lines[idx].text else "",
            next = if (idx >= -1 && l != null && l.synced) l.lines.getOrNull(idx + 1)?.text.orEmpty() else "",
            hasItem = true,
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE -> if (player.isPlaying) player.pause() else {
                if (player.playbackState == Player.STATE_IDLE) player.prepare()
                if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
                player.play()
            }
            ACTION_NEXT -> if (player.hasNextMediaItem()) player.seekToNextMediaItem()
            ACTION_PREV -> player.seekToPrevious()
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.playWhenReady || player.mediaItemCount == 0) {
            persist()
            stopSelf()
        }
    }

    override fun onDestroy() {
        persist()
        ticker?.cancel()
        NjEq.release()
        NjSound.release()
        session?.run {
            player.release()
            release()
        }
        session = null
        NjPlayerWidget.update(this, NjPlayerWidget.State())
        super.onDestroy()
    }

    /** Bibliothek für Android Auto und andere Media-Browser. */
    private val io = com.google.common.util.concurrent.MoreExecutors.listeningDecorator(java.util.concurrent.Executors.newSingleThreadExecutor())

    private inner class LibraryCallback : MediaLibrarySession.Callback {
        private fun folder(id: String, title: String, sub: String = "") =
            MediaItem.Builder()
                .setMediaId(id)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(title)
                        .setSubtitle(sub.ifEmpty { null })
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                        .build()
                )
                .build()

        private fun children(parentId: String): List<MediaItem> {
            val ctx = this@NjMusicService
            return when {
                parentId == ROOT -> {
                    val all = runBlocking { NjLibrary.audio() }
                    listOf(
                        folder(ALL, ctx.getString(R.string.nj_music_all), ctx.resources.getQuantityString(R.plurals.nj_music_count, all.size, all.size))
                    ) + NjSmart.Kind.entries.mapNotNull { k ->
                        val n = NjSmart.tracks(k, all).size
                        if (n == 0) null else folder(SMART + k.id, ctx.getString(smartName(k)), ctx.resources.getQuantityString(R.plurals.nj_music_count, n, n))
                    } + NjPlaylists.load().map { folder(PL + it.id, it.name, ctx.resources.getQuantityString(R.plurals.nj_music_count, it.paths.size, it.paths.size)) }
                }
                parentId == ALL -> queueOf(ALL).map { it.toMediaItem().withParent(ALL) }
                parentId.startsWith(PL) || parentId.startsWith(SMART) -> queueOf(parentId).map { it.toMediaItem().withParent(parentId) }
                else -> emptyList()
            }
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> =
            Futures.immediateFuture(LibraryResult.ofItem(folder(ROOT, getString(R.string.app_name)), params))

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> =
            io.submit<LibraryResult<ImmutableList<MediaItem>>> {
                val list = children(parentId)
                val from = (page * pageSize).coerceAtMost(list.size)
                val to = (from + pageSize).coerceAtMost(list.size)
                LibraryResult.ofItemList(ImmutableList.copyOf(list.subList(from, to)), params)
            }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val path = mediaId.substringAfter(SEP)
            return Futures.immediateFuture(LibraryResult.ofItem(NjLibrary.trackFor(path).toMediaItem(), null))
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> =
            Futures.immediateFuture(
                mediaItems
                    .map { item ->
                        if (item.localConfiguration != null) item
                        else if (NjStream.isStream(item.mediaId))
                            (NjStream.known(item.mediaId) ?: item.toTrack()).toMediaItem()
                        else NjLibrary.trackFor(item.mediaId.substringAfter(SEP), item.mediaMetadata.title?.toString().orEmpty()).toMediaItem()
                    }
                    .toMutableList()
            )

        /** Auto wählt einen Titel aus einer Liste → ganze Liste ab diesem Titel abspielen. */
        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val single = mediaItems.singleOrNull()
            if (single != null && single.localConfiguration == null && single.mediaId.contains(SEP)) {
                val parent = single.mediaId.substringBefore(SEP)
                val path = single.mediaId.substringAfter(SEP)
                return io.submit<MediaSession.MediaItemsWithStartPosition> {
                    val q = queueOf(parent)
                    val i = q.indexOfFirst { it.path == path }
                    if (i >= 0) MediaSession.MediaItemsWithStartPosition(q.map { it.toMediaItem() }, i, C.TIME_UNSET)
                    else MediaSession.MediaItemsWithStartPosition(listOf(NjLibrary.trackFor(path).toMediaItem()), 0, C.TIME_UNSET)
                }
            }
            return super.onSetMediaItems(mediaSession, controller, mediaItems, startIndex, startPositionMs)
        }

        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val q = NjQueueStore.load()
            val tracks = q.tracks.filter { NjLibrary.exists(it.path) }
            return Futures.immediateFuture(
                MediaSession.MediaItemsWithStartPosition(
                    tracks.map { it.toMediaItem() },
                    q.index.coerceIn(0, (tracks.size - 1).coerceAtLeast(0)),
                    q.position,
                )
            )
        }

        private fun queueOf(parent: String): List<NjTrack> =
            when {
                parent == ALL -> runBlocking { NjLibrary.audio() }
                parent.startsWith(PL) -> NjPlaylists.get(parent.removePrefix(PL))?.let { NjPlaylists.tracks(it) }.orEmpty()
                parent.startsWith(SMART) -> NjSmart.kind(parent.removePrefix(SMART))?.let { NjSmart.tracks(it, runBlocking { NjLibrary.audio() }) }.orEmpty()
                else -> emptyList()
            }

        private fun MediaItem.withParent(parent: String) = buildUpon().setMediaId(parent + SEP + mediaId).build()
    }

    companion object {
        const val EXTRA_OPEN_MUSIC = "nj_open_music"
        const val ACTION_TOGGLE = "com.nawrasjessri.njvideo.music.TOGGLE"
        const val ACTION_NEXT = "com.nawrasjessri.njvideo.music.NEXT"
        const val ACTION_PREV = "com.nawrasjessri.njvideo.music.PREV"
        private const val ROOT = "nj_root"
        private const val ALL = "nj_all"
        private const val PL = "nj_pl:"
        private const val SMART = "nj_smart:"

        fun smartName(k: NjSmart.Kind) = when (k) {
            NjSmart.Kind.MOST -> R.string.nj_smart_most
            NjSmart.Kind.NEW -> R.string.nj_smart_new
            NjSmart.Kind.FORGOTTEN -> R.string.nj_smart_old
        }
        private const val SEP = "\u0001"
    }
}

/** Verbindung der Oberfläche zum Musik-Dienst. */
object NjMusic {
    data class Now(val path: String, val title: String, val artist: String)

    val now = MutableStateFlow<Now?>(null)
    val playing = MutableStateFlow(false)
    val repeat = MutableStateFlow(Player.REPEAT_MODE_OFF)
    val shuffle = MutableStateFlow(false)
    val hasNext = MutableStateFlow(false)
    val buffering = MutableStateFlow(false)

    /** Zuletzt angeforderter Titel (bevor der Dienst ihn meldet). */
    @Volatile var requested: String? = null

    @Volatile var controller: MediaController? = null
        private set

    private var future: ListenableFuture<MediaController>? = null
    private val waiting = mutableListOf<(MediaController) -> Unit>()

    private val listener =
        object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) = sync(player)
        }

    private fun sync(p: Player) {
        val item = p.currentMediaItem
        now.value = item?.let { Now(it.mediaId, it.mediaMetadata.title?.toString().orEmpty(), it.mediaMetadata.artist?.toString().orEmpty()) }
        playing.value = p.isPlaying
        repeat.value = p.repeatMode
        shuffle.value = p.shuffleModeEnabled
        hasNext.value = p.hasNextMediaItem()
        buffering.value = p.playbackState == Player.STATE_BUFFERING
    }

    /** Verbindet (einmal) und führt [block] aus, sobald der Dienst bereit ist. */
    fun with(context: Context, block: (MediaController) -> Unit = {}) {
        controller?.let {
            block(it)
            return
        }
        synchronized(waiting) { waiting += block }
        if (future != null) return
        val token = SessionToken(context.applicationContext, ComponentName(context.applicationContext, NjMusicService::class.java))
        val f = MediaController.Builder(context.applicationContext, token).buildAsync()
        future = f
        f.addListener(
            {
                val c = runCatching { f.get() }.getOrNull()
                if (c == null) {
                    future = null
                    return@addListener
                }
                controller = c
                c.addListener(listener)
                sync(c)
                val run = synchronized(waiting) { waiting.toList().also { waiting.clear() } }
                run.forEach { it(c) }
            },
            ContextCompat.getMainExecutor(context.applicationContext),
        )
    }

    /** Spielt [tracks] ab Position [index]; optional an einer gemerkten Stelle. */
    fun play(context: Context, tracks: List<NjTrack>, index: Int = 0, shuffle: Boolean = false, startMs: Long = 0L) {
        if (tracks.isEmpty()) return
        val start = if (shuffle && index == 0) tracks.indices.random() else index.coerceIn(0, tracks.size - 1)
        requested = tracks[start].path
        with(context) { c ->
            c.shuffleModeEnabled = shuffle
            c.setMediaItems(tracks.map { it.toMediaItem() }, start, startMs)
            c.prepare()
            c.play()
        }
    }

    /** Radio: Lieder nach dem aktuellen ersetzen, ohne das laufende Lied zu unterbrechen. */
    fun setUpNext(context: Context, tracks: List<NjTrack>) =
        with(context) { c ->
            val cur = c.currentMediaItemIndex
            if (c.mediaItemCount == 0 || cur < 0) {
                play(context, tracks)
                return@with
            }
            if (cur + 1 < c.mediaItemCount) c.removeMediaItems(cur + 1, c.mediaItemCount)
            c.shuffleModeEnabled = false
            c.addMediaItems(tracks.map { it.toMediaItem() })
        }

    /** Titel der Warteschlange ab dem aktuellen (für „Als Nächstes im Radio“). */
    fun upNext(): List<NjTrack> {
        val c = controller ?: return emptyList()
        val cur = c.currentMediaItemIndex
        return (cur + 1 until c.mediaItemCount).map { c.getMediaItemAt(it).toTrack() }
    }

    fun toggle(context: Context) =
        with(context) { c ->
            if (c.isPlaying) c.pause()
            else {
                if (c.playbackState == Player.STATE_ENDED) c.seekTo(0)
                c.prepare()
                c.play()
            }
        }

    fun next(context: Context) = with(context) { if (it.hasNextMediaItem()) it.seekToNextMediaItem() }

    fun prev(context: Context) = with(context) { it.seekToPrevious() }

    fun seekTo(context: Context, ms: Long) = with(context) { it.seekTo(ms) }

    fun cycleRepeat(context: Context) =
        with(context) {
            it.repeatMode =
                when (it.repeatMode) {
                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                    else -> Player.REPEAT_MODE_OFF
                }
        }

    fun toggleShuffle(context: Context) = with(context) { it.shuffleModeEnabled = !it.shuffleModeEnabled }

    fun setSpeed(context: Context, s: Float) = with(context) { it.setPlaybackSpeed(s) }

    /** Wiedergabe beenden und Mini-Player ausblenden. */
    fun close(context: Context) =
        with(context) {
            it.stop()
            it.clearMediaItems()
            NjQueueStore.save(NjQueue())
        }

    fun position(): Long = controller?.currentPosition ?: 0L

    fun duration(): Long = controller?.duration?.takeIf { it > 0 } ?: 0L
}

/** Player-Widget 4×2 (Entwurf 5أ): Cover, Titel, aktuelle Liedzeile in Gold, Knöpfe. */
object NjPlayerWidget {
    data class State(
        val title: String = "",
        val artist: String = "",
        val cover: Bitmap? = null,
        val playing: Boolean = false,
        val line: String = "",
        val next: String = "",
        val hasItem: Boolean = false,
    )

    private var last: State? = null

    fun update(context: Context, s: State) {
        if (s == last) return
        last = s
        val mgr = android.appwidget.AppWidgetManager.getInstance(context)
        val ids = mgr.getAppWidgetIds(ComponentName(context, NjPlayerWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val views = views(context, s)
        runCatching { mgr.updateAppWidget(ids, views) }
    }

    fun views(context: Context, s: State): android.widget.RemoteViews {
        val v = android.widget.RemoteViews(context.packageName, R.layout.nj_wg_player)
        val ctx = NjWidgetState.localized(context)
        v.setTextViewText(R.id.nj_pw_title, if (s.hasItem) s.title else ctx.getString(R.string.nj_pw_empty))
        v.setTextViewText(R.id.nj_pw_artist, if (s.hasItem) s.artist else ctx.getString(R.string.nj_pw_empty_sub))
        if (s.cover != null) v.setImageViewBitmap(R.id.nj_pw_cover, Bitmap.createScaledBitmap(s.cover, 160, 160, true))
        else v.setImageViewResource(R.id.nj_pw_cover, R.drawable.nj_wg_ic_audio)
        val hasLine = s.line.isNotBlank()
        v.setTextViewText(R.id.nj_pw_line, if (hasLine) "🎤 " + s.line else "")
        v.setViewVisibility(R.id.nj_pw_line, if (hasLine) android.view.View.VISIBLE else android.view.View.GONE)
        v.setTextViewText(R.id.nj_pw_next, s.next)
        v.setViewVisibility(R.id.nj_pw_next, if (hasLine && s.next.isNotBlank()) android.view.View.VISIBLE else android.view.View.GONE)
        v.setImageViewResource(R.id.nj_pw_play, if (s.playing) R.drawable.nj_pw_pause else R.drawable.nj_pw_play)
        v.setOnClickPendingIntent(R.id.nj_pw_play, action(context, NjMusicService.ACTION_TOGGLE, 1))
        v.setOnClickPendingIntent(R.id.nj_pw_next_btn, action(context, NjMusicService.ACTION_NEXT, 2))
        v.setOnClickPendingIntent(R.id.nj_pw_prev, action(context, NjMusicService.ACTION_PREV, 3))
        v.setOnClickPendingIntent(
            R.id.nj_pw_root,
            PendingIntent.getActivity(
                context,
                7304,
                Intent(context, MainActivity::class.java)
                    .putExtra(NjMusicService.EXTRA_OPEN_MUSIC, true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ),
        )
        return v
    }

    /** Knöpfe → Broadcast an den Provider (Widget-Tipp erlaubt den Start des Dienstes). */
    private fun action(context: Context, action: String, code: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            7310 + code,
            Intent(context, NjPlayerWidgetProvider::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}

class NjPlayerWidgetProvider : android.appwidget.AppWidgetProvider() {
    override fun onUpdate(context: Context, mgr: android.appwidget.AppWidgetManager, ids: IntArray) {
        val s = NjQueueStore.load().let { q ->
            q.tracks.getOrNull(q.index)?.let { NjPlayerWidget.State(it.title, it.artist, null, false, "", "", true) }
        } ?: NjPlayerWidget.State()
        runCatching { mgr.updateAppWidget(ids, NjPlayerWidget.views(context, s)) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == NjMusicService.ACTION_TOGGLE || action == NjMusicService.ACTION_NEXT || action == NjMusicService.ACTION_PREV) {
            val pending = goAsync()
            val app = context.applicationContext
            var done = false
            val finish = { if (!done) { done = true; runCatching { pending.finish() } } }
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ finish() }, 8000)
            NjMusic.with(app) { c ->
                when (action) {
                    NjMusicService.ACTION_TOGGLE ->
                        if (c.isPlaying) c.pause()
                        else {
                            if (c.playbackState == Player.STATE_ENDED) c.seekTo(0)
                            c.prepare()
                            c.play()
                        }
                    NjMusicService.ACTION_NEXT -> if (c.hasNextMediaItem()) c.seekToNextMediaItem()
                    else -> c.seekToPrevious()
                }
                finish()
            }
            return
        }
        super.onReceive(context, intent)
    }
}

