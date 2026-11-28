package com.junkfood.seal.ui.page.nj

import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.util.CONVERT_MP3
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.UpdateUtil
import kotlinx.coroutines.flow.MutableStateFlow

/** Gemeinsamer Zustand zwischen Activity, Navigation und den neuen NJ-Seiten. */
object NjBus {
    /** Link, der über „Teilen“ aus YouTube/Facebook usw. in die App kam. */
    val sharedUrl = MutableStateFlow<String?>(null)

    /** Neue Version aus GitHub Releases (null = keine bekannt). */
    val availableRelease = MutableStateFlow<UpdateUtil.Release?>(null)

    /** Anfrage, den Update-Dialog zu öffnen. */
    val showUpdateDialog = MutableStateFlow(false)
}

const val NJ_LAST_QUALITY = "nj_last_quality"

/** Qualitätsstufen der Schnellauswahl; Codes entsprechen VIDEO_QUALITY in den Einstellungen. */
enum class NjQuality(val label: String, val code: Int) {
    Q360("360p", 6),
    Q720("720p", 4),
    Q1080("1080p", 3);

    companion object {
        fun last(): NjQuality = entries.firstOrNull { it.code == NJ_LAST_QUALITY.getInt(4) } ?: Q720
    }
}

object NjDownloads {
    private fun base() =
        DownloadUtil.DownloadPreferences.createFromPreferences()
            .copy(formatIdString = "", videoClips = emptyList(), newTitle = "", formatSorting = false)

    fun videoPreferences(quality: NjQuality) =
        base().copy(extractAudio = false, videoResolution = quality.code)

    fun audioPreferences() =
        base().copy(extractAudio = true, convertAudio = true, audioConvertFormat = CONVERT_MP3)

    fun enqueueVideo(downloader: DownloaderV2, urls: List<String>, quality: NjQuality) {
        NJ_LAST_QUALITY.updateInt(quality.code)
        val prefs = videoPreferences(quality)
        urls.forEach { downloader.enqueue(Task(url = it, preferences = prefs)) }
    }

    fun enqueueAudio(downloader: DownloaderV2, urls: List<String>) {
        val prefs = audioPreferences()
        urls.forEach { downloader.enqueue(Task(url = it, preferences = prefs)) }
    }
}
