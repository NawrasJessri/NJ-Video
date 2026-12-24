package com.junkfood.seal.ui.page.nj

import com.junkfood.seal.util.VideoInfo
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateString
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * 4.20.0 „شاهد بلغتك“ (Entwurf „ب“ beim Laden): Ist ein YouTube-Video in einer anderen Sprache als die App,
 * laden wir die automatische Übersetzung von YouTube in der App-Sprache mit und betten sie ins Video ein.
 * Kein Schlüssel, kein Konto – nur yt-dlp. Scheitert der Untertitel (z. B. HTTP 429), lädt das Video ohne ihn neu.
 */
object NjWatchLang {
    private const val ON = "nj_watch_lang_on"
    private const val MODE = "nj_wl_mode_"

    fun enabled() = runCatching { ON.getBoolean(true) }.getOrDefault(true)

    fun set(v: Boolean) = ON.updateBoolean(v)

    /** Sprache der App (zwei Buchstaben). */
    fun appLang(): String =
        runCatching { NjAppLanguage.tag() }.getOrDefault("").ifEmpty { Locale.getDefault().language }.take(2).lowercase()

    /** Name einer Sprache in ihr selbst („العربية“, „Deutsch“, „Français“). */
    fun name(code: String): String =
        Locale(code).let { it.getDisplayLanguage(it) }.replaceFirstChar { it.titlecase(Locale(code)) }.ifEmpty { code }

    private val added = ConcurrentHashMap<String, String>()
    private val skip = ConcurrentHashMap.newKeySet<String>()

    private fun isYouTube(url: String) =
        Regex("""(^|[/.])(youtube\.com|youtu\.be|youtube-nocookie\.com)(/|$)""", RegexOption.IGNORE_CASE).containsMatchIn(url)

    /** Ursprüngliche Sprache: `language` von yt-dlp, sonst die automatische Spur „xx-orig“. */
    fun videoLang(info: VideoInfo): String? =
        info.language?.take(2)?.lowercase()?.takeIf { it.isNotBlank() }
            ?: info.automaticCaptions.keys.firstOrNull { it.endsWith("-orig") }?.substringBefore('-')?.lowercase()

    /** Welche Untertitel-Sprache mitladen? null = keine. */
    fun pick(info: VideoInfo, url: String, audio: Boolean, already: Boolean, app: String = appLang()): String? {
        if (audio || already || !isYouTube(url)) return null
        val v = videoLang(info) ?: return null
        if (v == app) return null
        val keys = info.automaticCaptions.keys + info.subtitles.keys
        return keys.firstOrNull { it == app } ?: keys.firstOrNull { it.startsWith("$app-") && !it.endsWith("-orig") }
    }

    fun apply(req: com.yausername.youtubedl_android.YoutubeDLRequest, taskId: String, info: VideoInfo, url: String, audio: Boolean, already: Boolean) {
        if (!enabled() || taskId in skip) return
        val l = runCatching { pick(info, url, audio, already) }.getOrNull() ?: return
        req.addOption("--write-auto-subs")
        req.addOption("--sub-langs", l)
        req.addOption("--embed-subs")
        added[taskId] = l
    }

    /** Fertig mit eingebetteter Übersetzung? (für die Benachrichtigung) */
    fun made(taskId: String) = added.remove(taskId) != null

    /** Scheiterte nur der Untertitel → ohne ihn neu starten. */
    fun onFailure(taskId: String, message: String): Boolean {
        if (!added.containsKey(taskId)) return false
        if (!message.contains("subtitle", ignoreCase = true)) return false
        added.remove(taskId)
        skip += taskId
        return true
    }

    /** Wahl im Player je Sprache: "sub", "voice" oder "off" (Standard: Untertitel). */
    fun mode(lang: String): String = runCatching { (MODE + lang).getString() }.getOrDefault("").ifEmpty { "sub" }

    fun setMode(lang: String, m: String) = (MODE + lang).updateString(m)
}
