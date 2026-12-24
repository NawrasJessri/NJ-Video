package com.junkfood.seal.ui.page.nj

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.junkfood.seal.App
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val NJ_CLEAN_AUDIO = "nj_clean_audio"
const val NJ_NUMBERING = "nj_numbering"
const val NJ_AUTO_RESUME = "nj_auto_resume"

/**
 * 3.5.0: „Tanzil adhka“ – sauberes MP3 (Cover, Künstler/Titel, ohne „Official Video“), Nummerierung für Playlists,
 * Weiterladen nach Netzabbruch und automatische Ausweichlösung bei Formatfehlern.
 */
object NjSmartDl {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val resumes = ConcurrentHashMap<String, Int>()
    private val fallback = ConcurrentHashMap.newKeySet<String>()
    private val fellBack = ConcurrentHashMap.newKeySet<String>()

    fun cleanAudio() = runCatching { NJ_CLEAN_AUDIO.getBoolean(true) }.getOrDefault(true)
    fun numbering() = runCatching { NJ_NUMBERING.getBoolean(true) }.getOrDefault(true)
    fun autoResume() = runCatching { NJ_AUTO_RESUME.getBoolean(true) }.getOrDefault(true)

    /** Lärm aus Titeln wie „(Official Music Video)“, „[HD]“, „| Lyrics“. */
    const val TITLE_NOISE =
        """(?i)\s*[\(\[【]\s*(official|offizielles|music|lyrics?|lyric video|video|audio|hd|hq|4k|1080p|clip|visuali[sz]er|mv|m/v|كليب|فيديو كليب|حصري|حصرياً|اوديو|أوديو)[^\)\]】]*[\)\]】]"""

    /** Wird in DownloadUtil nach den Audio/Video-Optionen aufgerufen. */
    /** 3.6.0 „Abgleichen & laden“: Künstler je neuem Titel (aus Spotify/Anghami …). */
    val matchArtist = java.util.concurrent.ConcurrentHashMap<String, String>()

    /** 3.6.3: Titel aus „Abgleichen & laden“ – immer mit quadratischem Cover und Metadaten. */
    val matched: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    /** YouTube-Vorschaubild (16:9) mittig quadratisch zuschneiden – wie ein Album-Cover. */
    const val SQUARE_COVER = "ThumbnailsConvertor+FFmpeg_o:-c:v mjpeg -vf crop=\"'if(gt(ih,iw),iw,ih)':'if(gt(iw,ih),ih,iw)'\""

    /** Höchstlänge des Dateinamens in Zeichen (arabisch = 2 Byte je Zeichen, Grenze 255 Byte). */
    const val TRIM_NAME = 90

    const val TRIM_SILENCE =
        "ExtractAudio+ffmpeg_o:-af silenceremove=start_periods=1:start_duration=0.05:start_threshold=-50dB:stop_periods=-1:stop_duration=2.5:stop_threshold=-55dB"

    /** Für yt-dlp-Vorlagen unkritische Zeichen (auch für Dateinamen). */
    fun safe(s: String) = s.replace(Regex("""[/\\:*?"<>|%()\[\]{}]"""), " ").replace(Regex("""\s+"""), " ").trim()

    fun addOptions(
        req: YoutubeDLRequest,
        taskId: String,
        audio: Boolean,
        newTitle: String = "",
        isAudioFile: Boolean = audio,
        converting: Boolean = audio,
    ) {
        // stabileres Laden: Wiederholungen bei Aussetzern, unvollständige Teile weiterführen
        req.addOption("--retries", "10")
        req.addOption("--fragment-retries", "10")
        req.addOption("--retry-sleep", "exp=1:20")
        req.addOption("--continue")
        // 4.2.0: lange arabische Titel sprengen sonst die 255-Byte-Grenze für Dateinamen
        req.addOption("--trim-filenames", TRIM_NAME.toString())
        val isMatch = audio && newTitle.isNotEmpty() && newTitle in matched
        if (audio && (cleanAudio() || isMatch)) {
            if (isMatch) req.addOption("--ppa", SQUARE_COVER)
            req.addOption("--embed-thumbnail")
            req.addOption("--convert-thumbnails", "jpg")
            req.addOption("--embed-metadata")
            req.addCommands(listOf("--replace-in-metadata", "title", TITLE_NOISE, ""))
            req.addCommands(listOf("--replace-in-metadata", "title", """\s*\|.*$""", ""))
            // „Künstler - Titel“ aufteilen (nur wenn der Titel so aufgebaut ist)
            req.addOption("--parse-metadata", "title:%(artist)s - %(title)s")
            // 4.2.0 lückenlos: Stille am Anfang und am Ende entfernen (ohne areverse – auch lange Dateien sicher)
            if (runCatching { NjSound.gapless.value }.getOrDefault(true)) req.addOption("--ppa", TRIM_SILENCE)
        }
        // Künstler aus dem Musikdienst übernehmen (Wert als Vorgabe einer leeren Vorlage)
        matchArtist[newTitle]?.takeIf { audio && newTitle.isNotEmpty() && it.isNotBlank() }?.let { artist ->
            req.addOption("--embed-metadata")
            req.addOption("--parse-metadata", "%(nj_none|${safe(artist)})s:%(artist)s")
        }
        if (fallback.contains(taskId)) {
            // Ausweichlösung: einfachstes verfügbares Format
            req.addOption("-f", if (audio) "ba/b" else "b/bv*+ba/bv*")
        }
        // 4.11.0: Format (MP3/M4A/OPUS/FLAC/WAV bzw. MP4/MKV) und Rettungsleiter – zuletzt, damit sie gelten
        NjFormats.apply(req, isAudioFile, converting)
        NjRescueLadder.apply(req, taskId)
    }

    /** 4.2.0: Musik → „Audio/Künstler“, Videos → „Video/Webseite“ (abschaltbar; nicht bei eigenen Ordnern). */
    fun subfolders() = runCatching { NJ_SMART_SUBFOLDERS.getBoolean(true) }.getOrDefault(true)

    fun subfolder(audio: Boolean, title: String, uploader: String, site: String, template: String, enabled: Boolean = subfolders()): String? {
        if (!enabled || template.contains('/')) return null
        val name =
            if (audio) {
                val artist = matchArtist[title]?.split(',')?.firstOrNull()
                    ?: title.replace(Regex(TITLE_NOISE), "").let { t -> t.indexOf(" - ").takeIf { it in 1..60 }?.let { t.substring(0, it) } }
                    ?: uploader.removeSuffix(" - Topic").removeSuffix("VEVO").trim()
                artist
            } else site.removeSuffix("Tab").removeSuffix("Shorts")
        return safe(name).take(40).trim().takeIf { it.isNotEmpty() && it.lowercase() != "generic" }
    }

    /** Präfix für den Dateinamen bei Playlists: „01 - Titel“. */
    fun outputPrefix(playlistUrl: String, splitOrClip: Boolean): String =
        if (playlistUrl.isNotEmpty() && !splitOrClip && numbering()) "%(playlist_index)02d - " else ""

    /**
     * Nach einem Fehler: Netzabbruch → warten bis wieder Netz da ist und weiterladen (max. 5×);
     * Formatfehler → einmal mit einfachem Format; sonst yt-dlp-Selbstheilung (3.4.0).
     */
    fun onFailure(taskId: String, throwable: Throwable, restart: () -> Unit) {
        NjErrorLog.add(taskId, throwable)
        // 4.20.0: nur die Übersetzung scheiterte → Video ohne sie laden
        val fullMsg = generateSequence(throwable) { it.cause }.take(5).joinToString("\n") { it.message.orEmpty() }
        if (NjWatchLang.onFailure(taskId, fullMsg)) {
            scope.launch { runCatching { restart() } }
            return
        }
        val err = NjError.of(throwable)
        if (err == NjError.Network && autoResume()) {
            val n = resumes.merge(taskId, 1, Int::plus) ?: 1
            if (n <= 5) {
                scope.launch {
                    waitForNetwork(App.context)
                    delay(2000L * n)
                    runCatching { restart() }
                }
                return
            }
        }
        // 4.11.0: Rettungsleiter (TLS, 403, 429, Zusammenfügen, IPv4) – jede Maßnahme einmal pro Aufgabe
        val full = generateSequence(throwable) { it.cause }.take(5).joinToString("\n") { it.message.orEmpty() }
        when (NjRescueLadder.next(taskId, full)) {
            null -> {}
            NjRescueLadder.Fix.Wait -> { scope.launch { delay(25_000); runCatching { restart() } }; return }
            else -> { scope.launch { runCatching { restart() } }; return }
        }
        val msg = throwable.message.orEmpty().lowercase()
        if ((msg.contains("requested format is not available") || msg.contains("no video formats") ||
                msg.contains("format is not available")) && fellBack.add(taskId)) {
            fallback.add(taskId)
            scope.launch { runCatching { restart() } }
            return
        }
        NjAutoUpdate.heal(taskId, throwable, restart)
    }

    private suspend fun waitForNetwork(context: Context) {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return
        fun online() = cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        if (online()) return
        val done = kotlinx.coroutines.CompletableDeferred<Unit>()
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) done.complete(Unit)
            }
        }
        runCatching {
            cm.registerNetworkCallback(NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(), cb)
        }
        try {
            kotlinx.coroutines.withTimeoutOrNull(6 * 60 * 60 * 1000L) { done.await() }
        } finally {
            runCatching { cm.unregisterNetworkCallback(cb) }
        }
    }
}
