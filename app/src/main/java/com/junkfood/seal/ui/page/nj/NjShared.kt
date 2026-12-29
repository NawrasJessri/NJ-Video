package com.junkfood.seal.ui.page.nj

import com.junkfood.seal.util.PreferenceUtil.getBoolean

import com.junkfood.seal.util.PreferenceUtil.updateString

import com.junkfood.seal.util.PreferenceUtil.getString

import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.util.CONVERT_MP3
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.UpdateUtil
import com.junkfood.seal.util.ToastUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Gemeinsamer Zustand zwischen Activity, Navigation und den neuen NJ-Seiten. */
object NjBus {
    /** Link, der über „Teilen“ aus YouTube/Facebook usw. in die App kam. */
    val sharedUrl = MutableStateFlow<String?>(null)

    /** Neue Version aus GitHub Releases (null = keine bekannt). */
    val availableRelease = MutableStateFlow<UpdateUtil.Release?>(null)

    /** 4.16.0: „Was ist neu“ von Hand öffnen (Profilkarte in den Einstellungen). */
    val showWhatsNew = MutableStateFlow(false)

    /** Anfrage, den Update-Dialog zu öffnen. */
    val showUpdateDialog = MutableStateFlow(false)

    /** Update sofort herunterladen und installieren (ohne zweiten Tipp). */
    val oneTapUpdate = MutableStateFlow(false)

    /** Datei für den internen Player: Pfad und Titel. */
    val playerItem = MutableStateFlow<Pair<String, String>?>(null)

    /** 4.25.0: jede Bitte, den Player zu öffnen (zählt hoch) – vorher setzten Startseite/Blatt/Benachrichtigung nur das Element. */
    val playRequest = MutableStateFlow(0)
    /** Zuletzt erledigte Bitte – nach Drehen/Neuaufbau nicht erneut öffnen. */
    @Volatile var playHandled = 0

    fun play(path: String, title: String) {
        playerItem.value = path to title
        playRequest.value++
    }

    /** Musik-Benachrichtigung/Widget → Player für den aktuellen Titel öffnen (3.6.0) */
    val openMusic = MutableStateFlow(false)

    /** Widget „Status“ → Status-Tab öffnen */
    val openStatus = MutableStateFlow(false)

    /** Widget-Kachel „Meine Downloads“ → Downloads-Tab öffnen (3.3.1) */
    val openDownloads = MutableStateFlow(false)

    /** Benachrichtigung „Für Status“ → Teilen-Blatt für diese Datei öffnen (3.2.0) */
    val splitPath = MutableStateFlow<String?>(null)

    /** Link schon einmal geladen → Hinweis „Schon geladen“ (3.2.0) */
    val pendingDuplicate = MutableStateFlow<String?>(null)
}

const val NJ_LAST_QUALITY = "nj_last_quality"
const val NJ_SUBTITLES = "nj_subtitles"
const val NJ_AUTO_FOLDERS = "nj_auto_folders"
const val NJ_SMART_SUBFOLDERS = "nj_smart_subfolders"

/** Arabische und deutsche Untertitel (auch automatisch erzeugte, ohne Übersetzungen). */
const val NJ_SUBTITLE_LANGS = "ar,de,ar-orig,de-orig"

/** Qualitätsstufen der Schnellauswahl; Codes entsprechen VIDEO_QUALITY in den Einstellungen. */
enum class NjQuality(val label: String, val code: Int) {
    Q360("360p", 6),
    Q480("480p", 5),
    Q720("720p", 4),
    Q1080("1080p", 3),
    Q1440("2K", 2),
    Q2160("4K", 1);

    companion object {
        fun last(): NjQuality = entries.firstOrNull { it.code == NJ_LAST_QUALITY.getInt(4) } ?: Q720
    }
}

object NjDownloads {
    private fun base() =
        DownloadUtil.DownloadPreferences.createFromPreferences()
            .copy(
                formatIdString = "",
                videoClips = emptyList(),
                newTitle = "",
                formatSorting = false,
                downloadPlaylist = false,
            )

    fun videoPreferences(quality: NjQuality, subtitles: Boolean = false) =
        base()
            .copy(extractAudio = false, videoResolution = quality.code)
            .run {
                if (subtitles || NjSubs.translate())
                    copy(
                        downloadSubtitle = true,
                        embedSubtitle = true,
                        autoSubtitle = true,
                        autoTranslatedSubtitles = NjSubs.translate(),
                        subtitleLanguage = if (NjSubs.translate()) NjSubs.langs() else NJ_SUBTITLE_LANGS,
                    )
                else this
            }

    fun audioPreferences() =
        base().copy(extractAudio = true, convertAudio = true, audioConvertFormat = CONVERT_MP3)

    fun enqueueVideo(
        downloader: DownloaderV2,
        urls: List<String>,
        quality: NjQuality,
        subtitles: Boolean = false,
        clip: com.junkfood.seal.util.VideoClip? = null,
        rememberQuality: Boolean = true,
    ) {
        if (rememberQuality) NJ_LAST_QUALITY.updateInt(quality.code)
        NJ_SUBTITLES.updateBoolean(subtitles)
        val prefs =
            videoPreferences(quality, subtitles).run {
                if (clip != null) copy(videoClips = listOf(clip)) else this
            }
        urls.forEach { downloader.enqueue(Task(url = it, preferences = prefs)) }
        NjHabits.record(urls, audio = false)
    }

    /**
     * Lädt die Liste einer Playlist und reiht alle Einträge ein.
     *
     * @return Anzahl der eingereihten Downloads
     */
    fun enqueuePlaylist(
        downloader: DownloaderV2,
        url: String,
        preferences: DownloadUtil.DownloadPreferences,
    ): Result<Int> {
        val prefs = preferences.copy(downloadPlaylist = true)
        return DownloadUtil.getPlaylistOrVideoInfo(url, prefs).map { info ->
            when (info) {
                is com.junkfood.seal.util.PlaylistResult -> {
                    val count = info.entries?.size ?: 0
                    if (count == 0) return@map 0
                    com.junkfood.seal.download.TaskFactory.createWithPlaylistResult(
                            playlistUrl = url,
                            indexList = (1..count).toList(),
                            playlistResult = info,
                            preferences = prefs,
                        )
                        .forEach { downloader.enqueue(it) }
                    count
                }
                else -> {
                    downloader.enqueue(Task(url = url, preferences = preferences))
                    1
                }
            }
        }
    }

    /** 3.5.0: „Jahiz li-WhatsApp“ – MP4 mit H.264/AAC (läuft auf jedem Handy), höchstens 720p. */
    fun enqueueWhatsApp(downloader: DownloaderV2, urls: List<String>) {
        val prefs = videoPreferences(NjQuality.Q720).copy(
            formatSorting = true,
            sortingFields = "res:720,vcodec:h264,acodec:aac,ext:mp4:m4a",
            mergeToMkv = false,
        )
        urls.forEach { downloader.enqueue(Task(url = it, preferences = prefs)) }
        NjHabits.record(urls, audio = false)
    }

    /** 3.5.0: „Für Auto & Hören“ – MP3 128 kbit/s (spart Speicher und Daten) im eigenen Ordner „NJ Listen“. */
    fun enqueueListen(downloader: DownloaderV2, urls: List<String>) {
        val prefs = audioPreferences().copy(
            useCustomAudioPreset = true,
            audioQuality = com.junkfood.seal.util.MEDIUM,
            outputTemplate = "NJ Listen/" + DownloadUtil.OUTPUT_TEMPLATE_DEFAULT,
        )
        urls.forEach { downloader.enqueue(Task(url = it, preferences = prefs)) }
        NjHabits.record(urls, audio = true)
    }

    fun enqueueAudio(downloader: DownloaderV2, urls: List<String>, clip: com.junkfood.seal.util.VideoClip? = null) {
        val prefs = audioPreferences().run { if (clip != null) copy(videoClips = listOf(clip)) else this }
        urls.forEach { downloader.enqueue(Task(url = it, preferences = prefs)) }
        NjHabits.record(urls, audio = true)
    }
}

/** Sucht auf GitHub nach einer neuen Version und öffnet ggf. den Update-Dialog. */
fun njCheckForUpdate(context: android.content.Context, scope: kotlinx.coroutines.CoroutineScope) {
    scope.launch {
        val result = withContext(Dispatchers.IO) { runCatching { UpdateUtil.checkForUpdate() } }
        njShowUpdateResult(context, result)
    }
}

/**
 * 4.5.1: Ergebnis der Update-Suche anzeigen. Früher wurde jeder Netzfehler als „neueste Version“ gemeldet –
 * jetzt Hinweis + Download der neuesten APK über den festen Link im Browser.
 */
fun njShowUpdateResult(context: android.content.Context, result: Result<UpdateUtil.Release?>) {
    result
        .onSuccess { release ->
            if (release != null) {
                NjBus.availableRelease.value = release
                NjBus.showUpdateDialog.value = true
            } else ToastUtil.makeToast(context.getString(com.junkfood.seal.R.string.nj_up_to_date))
        }
        .onFailure {
            ToastUtil.makeToast(context.getString(com.junkfood.seal.R.string.nj_update_check_failed))
            UpdateUtil.openInBrowser(context)
        }
}

/** „1:30“, „90“ oder „1:02:03“ → Sekunden; null bei ungültiger Eingabe. */
fun parseTime(text: String): Int? {
    val parts = text.trim().split(':', '.').filter { it.isNotEmpty() }
    if (parts.isEmpty() || parts.size > 3) return null
    var sec = 0
    for (p in parts) sec = sec * 60 + (p.toIntOrNull() ?: return null)
    return sec
}

/** Erkennt Playlist-Links (YouTube „list=“ bzw. „/playlist“). */
fun isPlaylistUrl(url: String): Boolean =
    url.contains("list=") || url.contains("/playlist", ignoreCase = true)

/** Automatische Übersetzung der Untertitel (YouTube übersetzt automatisch, falls kein Untertitel vorhanden ist). */
object NjSubs {
    private const val ON = "nj_sub_translate"
    private const val LANG = "nj_sub_lang"

    fun translate() = runCatching { ON.getBoolean(false) }.getOrDefault(false)

    fun setTranslate(v: Boolean) = ON.updateBoolean(v)

    fun language(): String = runCatching { LANG.getString().ifEmpty { "ar" } }.getOrDefault("ar")

    fun setLanguage(v: String) = LANG.updateString(v)

    /** Sprachcodes für yt-dlp: Original zuerst, sonst automatisch übersetzt. */
    fun langs(): String = language().split(',').joinToString(",") { "$it,$it-orig" }
}
