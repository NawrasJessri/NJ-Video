package com.junkfood.seal.ui.page.nj

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.net.Uri
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateString
import com.junkfood.seal.util.VideoInfo
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 4.19.0: gemeinsame Textregeln für Liedtitel (auch für Tests ohne Android). */
object NjSongText {
    /** Kleinschreibung, arabische Buchstabenformen vereinheitlicht, nur Buchstaben/Ziffern. */
    fun norm(s: String): String {
        val b = StringBuilder()
        for (ch in s.lowercase()) {
            val c =
                when (ch) {
                    'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                    'ة' -> 'ه'
                    'ى' -> 'ي'
                    'ؤ' -> 'و'
                    'ئ' -> 'ي'
                    else -> ch
                }
            if (c in '\u064B'..'\u0652' || c == 'ـ') continue // Harakat, Tatweel
            b.append(if (c.isLetterOrDigit()) c else ' ')
        }
        return b.toString().split(' ').filter { it.isNotBlank() }.joinToString(" ")
    }

    private val small = setOf("the", "a", "an", "of", "and", "ft", "feat", "x", "و", "مع")

    fun tokens(s: String): Set<String> = norm(s).split(' ').filter { it.isNotBlank() && it !in small }.toSet()

    private val bracketNoise =
        Regex(
            """(?i)[\(\[【「]\s*(official|offizielles|lyrics?|lyric video|kalimat|كلمات|مترجم|مترجمة|with lyrics|audio|video|visuali[sz]er|4k|8k|hd|hq|\d{3,4}p|remaster(ed)?|explicit|clean|clip|mv|m/v|كليب|فيديو|حصري|حصرياً|حصريا|اوديو|أوديو)[^\)\]】」]*[\)\]】」]"""
        )
    private val looseNoise =
        Regex("""(?i)(official\s+(music\s+)?video|official\s+audio|official\s+lyric\s+video|lyric\s+video|music\s+video|video\s*clip|(?<![\p{L}\p{N}])(4k|8k|hd|hq|1080p|720p|mv)(?![\p{L}\p{N}]))""")
    private val arabicNoise = Regex("""(فيديو كليب|الفيديو كليب|حصرياً|حصريا|حصري|كليب|اوديو|أوديو)""")
    private val emptyBrackets = Regex("""[\(\[【「]\s*[\)\]】」]""")
    private val tail = Regex("""\s*[|｜]\s*.*$""")
    private val hashtags = Regex("""[#＃][\p{L}\p{N}_]+""")
    private val marks = Regex("""[!?¡¿]{2,}""")

    /** Schmuck aus einem Titel entfernen (Official Video, 4K, Hashtags, „| Arabisch“ …). */
    fun clean(raw: String): String {
        var t = raw
        t = t.replace(bracketNoise, " ")
        t = t.replace(Regex(NjSmartDl.TITLE_NOISE), " ")
        t = t.replace(tail, "")
        t = t.replace(hashtags, " ")
        t = t.replace(looseNoise, " ")
        t = t.replace(arabicNoise, " ")
        t = t.replace(marks, " ")
        t = t.replace(emptyBrackets, " ")
        t = t.replace(Regex("""\s+"""), " ").trim().trim('-', '–', '—', '_', '.', ',', ':', '|', ' ')
        return t.ifBlank { raw.trim() }
    }

    private val versionRx =
        Regex("""(?i)^(remix|re-?mix|live|acoustic|cover|version|edit|mix|slowed|sped up|instrumental|karaoke|ريمكس|مباشر|نسخة|بطيء|موسيقى)(?![\p{L}])""")

    private val channelNoise = Regex("""(?i)(\s*-\s*topic$|vevo$|\s+official$|\s+music$|\s+tv$|\s+records?$)""")

    fun cleanChannel(c: String): String {
        var x = c.trim()
        repeat(3) { x = x.replace(channelNoise, "").trim() }
        return x
    }

    /** → (Künstler, Lied). „Künstler - Lied“ wird getrennt, sonst Künstler aus dem Kanal. */
    fun split(raw: String, uploader: String): Pair<String, String> {
        val c = clean(raw)
        val m = Regex("""\s+[-–—]\s+""").find(c)
        if (m != null && m.range.first > 0 && m.range.last < c.length - 1) {
            val a = c.substring(0, m.range.first).trim()
            val s = c.substring(m.range.last + 1).trim()
            if (a.isNotBlank() && s.isNotBlank()) {
                // „Lied - Remix 2026“ ist kein Künstler, sondern ein Zusatz
                if (versionRx.containsMatchIn(s)) return cleanChannel(uploader) to "$a ($s)"
                return a to s
            }
        }
        return cleanChannel(uploader) to c
    }
}

/**
 * 4.19.0 „الأغنية وليس الكليب“ (Entwurf „ج“, automatisch): Lädt jemand nur den Ton eines Musikvideos von YouTube,
 * suchen wir die Liedfassung des Kanals „Künstler - Topic“ (ohne Intro, Gespräche, Effekte) und laden diese.
 * Benachrichtigung mit „أريد صوت الكليب“ macht es rückgängig.
 */
object NjSongSwap {
    private const val ON = "nj_song_not_clip"
    private const val DONE = "nj_song_urls"
    private const val SKIP = "nj_song_skip"

    data class Hit(val url: String, val title: String, val channel: String, val duration: Int)
    data class Swap(val clipUrl: String, val songUrl: String, val savedSec: Int)

    private val swaps = ConcurrentHashMap<String, Swap>()

    fun enabled(): Boolean = runCatching { ON.getBoolean(true) }.getOrDefault(true)

    fun set(v: Boolean) = runCatching { ON.updateBoolean(v) }

    private val clipRx =
        Regex("""(?i)(official\s+(music\s+)?video|music\s+video|video\s*clip|vid[eé]o\s+officielle|offizielles\s+(musik)?video|(?<![\p{L}\p{N}])(clip|mv|m/v)(?![\p{L}\p{N}])|فيديو كليب|الفيديو كليب|كليب)""")

    fun isClip(title: String, channel: String, extractorKey: String): Boolean =
        extractorKey.startsWith("Youtube", ignoreCase = true) &&
            !channel.trim().endsWith("- Topic", ignoreCase = true) &&
            clipRx.containsMatchIn(title)

    fun query(title: String, uploader: String): String {
        val (artist, song) = NjSongText.split(title, uploader)
        return "$artist $song".trim()
    }

    /** Beste Liedfassung aus den Suchtreffern – oder null, wenn keine sicher passt. */
    fun pick(clipTitle: String, uploader: String, clipSec: Int, hits: List<Hit>): Hit? {
        val (artist, song) = NjSongText.split(clipTitle, uploader)
        val songTok = NjSongText.tokens(song.replace(Regex("""[\(\[].*?[\)\]]"""), " "))
        if (songTok.isEmpty()) return null
        val artistTok = NjSongText.tokens(artist) + NjSongText.tokens(NjSongText.cleanChannel(uploader))
        return hits
            .filter { it.channel.trim().endsWith("- Topic", ignoreCase = true) }
            .mapNotNull { h ->
                val candTok = NjSongText.tokens(h.title.replace(Regex("""[\(\[].*?[\)\]]"""), " "))
                if (candTok.isEmpty()) return@mapNotNull null
                val common = candTok.intersect(songTok).size.toFloat()
                val a = common / candTok.size
                val b = common / songTok.size
                if (a < .7f || b < .6f) return@mapNotNull null
                val chanTok = NjSongText.tokens(NjSongText.cleanChannel(h.channel))
                if (artistTok.isNotEmpty() && chanTok.intersect(artistTok).isEmpty()) return@mapNotNull null
                if (h.duration < 45) return@mapNotNull null
                if (clipSec > 0 && (h.duration > clipSec + 4 || h.duration < clipSec * .55f)) return@mapNotNull null
                h to (a + b)
            }
            .maxByOrNull { it.second }
            ?.first
    }

    /** Wird in DownloadUtil aufgerufen (IO-Thread). Gibt die URL der Liedfassung zurück oder null. */
    fun find(taskId: String, url: String, info: VideoInfo): String? {
        if (!enabled() || url in skipped()) return null
        val channel = info.channel ?: info.uploader.orEmpty()
        if (!isClip(info.title, channel, info.extractorKey)) return null
        return runCatching {
                val req = YoutubeDLRequest("ytsearch8:" + query(info.title, channel))
                req.addOption("--flat-playlist")
                req.addOption("--dump-single-json")
                req.addOption("--socket-timeout", "10")
                val out = YoutubeDL.getInstance().execute(req, "nj_song_$taskId").out
                val hits = NjSearch.parse(out).map { Hit(it.url, it.title, it.channel, it.duration) }
                val clipSec = info.duration?.toInt() ?: 0
                pick(info.title, channel, clipSec, hits)?.let { h ->
                    swaps[taskId] = Swap(url, h.url, (clipSec - h.duration).coerceAtLeast(0))
                    h.url
                }
            }
            .getOrNull()
    }

    /** Nach dem Download einmal abholen. */
    fun taken(taskId: String): Swap? = swaps.remove(taskId)

    fun markDone(url: String) {
        val list = (done() + url).toList().takeLast(400)
        runCatching { DONE.updateString(list.joinToString("\n")) }
    }

    fun done(): Set<String> = runCatching { DONE.getString("").split('\n').filter { it.isNotBlank() }.toSet() }.getOrDefault(emptySet())

    fun isSong(url: String): Boolean = url in done()

    private fun skipped(): Set<String> = runCatching { SKIP.getString("").split('\n').filter { it.isNotBlank() }.toSet() }.getOrDefault(emptySet())

    /** „أريد صوت الكليب“: diesen Link künftig nicht mehr tauschen. */
    fun skip(url: String) {
        val list = (skipped() + url).toList().takeLast(200)
        runCatching { SKIP.updateString(list.joinToString("\n")) }
        runCatching { DONE.updateString((done() - url).joinToString("\n")) }
    }
}

/** 4.19.0 Liedangaben bearbeiten (Entwurf „أ“) und Namen ordnen (Entwurf „ج“): schreibt Titel/Künstler/Album/Cover in die Datei. */
object NjTags {
    data class Tags(val title: String, val artist: String, val album: String)

    /** Steigt nach jedem Speichern – Listen laden dann neu. */
    val version = MutableStateFlow(0)

    private val noCover = setOf("opus", "ogg", "wav", "aac", "webm")

    fun canWrite(path: String): Boolean = !NjStream.isStream(path) && !path.startsWith("content://") && File(path).isFile

    fun read(context: Context, path: String): Tags {
        val r = android.media.MediaMetadataRetriever()
        return runCatching {
                r.setDataSource(path)
                Tags(
                    r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty(),
                    r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty(),
                    r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_ALBUM).orEmpty(),
                )
            }
            .getOrDefault(Tags("", "", ""))
            .also { runCatching { r.release() } }
    }

    fun args(input: String, cover: String?, output: String, tags: Tags): List<String> {
        val ext = input.substringAfterLast('.', "").lowercase()
        val meta = listOf("-metadata", "title=${tags.title}", "-metadata", "artist=${tags.artist}", "-metadata", "album=${tags.album}")
        return if (cover != null && ext !in noCover)
            listOf("-i", input, "-i", cover, "-map", "0:a", "-map", "1:v", "-c", "copy") +
                (if (ext == "mp3") listOf("-id3v2_version", "3") else emptyList()) +
                listOf("-disposition:v:0", "attached_pic") + meta + listOf(output)
        else listOf("-i", input, "-map", "0", "-c", "copy") + (if (ext == "mp3") listOf("-id3v2_version", "3") else emptyList()) + meta + listOf(output)
    }

    /** Bild aus der Galerie als JPEG (höchstens 1000 px) in den Cache legen. */
    fun coverFromUri(context: Context, uri: Uri): File? =
        runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
                var s = 1
                while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= 1000) s *= 2
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = s }) ?: return null
                val side = minOf(bmp.width, bmp.height)
                val sq = Bitmap.createBitmap(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side)
                val f = File(context.cacheDir, "nj_cover_edit.jpg")
                f.outputStream().use { sq.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                f
            }
            .getOrNull()

    /**
     * Schreibt die Angaben in die Datei (Kopie → ersetzen) und aktualisiert NJ Video.
     * @return true, wenn die Datei selbst geändert wurde (false: nur der Name in NJ Video).
     */
    suspend fun save(context: Context, path: String, tags: Tags, cover: File?): Boolean =
        withContext(Dispatchers.IO) {
            val title = tags.title.trim().replace(Regex("""\s+[-–—]\s+"""), " – ")
            val artist = tags.artist.trim()
            runCatching { DatabaseUtil.updateTitleByPath(path, title, artist) }
            var ok = false
            if (canWrite(path)) {
                val f = File(path)
                val tmp = File(f.parentFile, ".nj_tag_" + f.name)
                ok = NjFfmpeg.run(context, args(f.absolutePath, cover?.absolutePath, tmp.absolutePath, tags.copy(title = title, artist = artist)), 0L) && tmp.length() > 1024
                if (ok) {
                    ok = f.delete() && tmp.renameTo(f)
                    if (!ok && tmp.exists() && !f.exists()) tmp.copyTo(f, overwrite = true)
                }
                tmp.delete()
                runCatching { MediaScannerConnection.scanFile(context, arrayOf(f.absolutePath), null, null) }
            }
            NjTrackMeta.forget(path)
            NjStream.coverVersion.value = NjStream.coverVersion.value + 1
            runCatching { NjLibrary.audio() }
            version.value = version.value + 1
            ok
        }

    /** Lieder, deren Name „unordentlich“ ist: (Pfad, alter Name, Künstler, neuer Name). */
    data class Messy(val path: String, val raw: String, val artist: String, val title: String)

    fun messy(raw: String, uploader: String): Pair<String, String>? {
        val (a, t) = NjSongText.split(raw, uploader)
        val nice = if (a.isNotBlank()) "$t · $a" else t
        return if (NjSongText.norm(raw) == NjSongText.norm(t) || raw.trim() == nice) null else a to t
    }

    suspend fun findMessy(): List<Messy> =
        withContext(Dispatchers.IO) {
            runCatching { DatabaseUtil.getHistoryList() }
                .getOrDefault(emptyList())
                .asReversed()
                .filter { isAudioFile(it.videoPath) && File(it.videoPath).isFile }
                .distinctBy { it.videoPath }
                .mapNotNull { i -> messy(i.videoTitle, i.videoAuthor)?.let { (a, t) -> Messy(i.videoPath, i.videoTitle, a, t) } }
        }
}

/**
 * 4.19.0 „تخطّي الأجزاء غير الموسيقية“ (Entwurf „أ“): SponsorBlock-Kategorie music_offtopic für Lieder aus YouTube.
 * Läuft im Ticker von [NjMusicService] (auch im Hintergrund/Auto); der Player zeigt graue Marken und „تراجع“.
 */
object NjMusicSkip {
    private const val ON = "nj_music_skip"
    const val CATS = """["music_offtopic"]"""

    data class Skipped(val seg: NjSponsor.Seg, val path: String, val at: Long)

    val segs = MutableStateFlow<Pair<String, List<NjSponsor.Seg>>>("" to emptyList())
    val skipped = MutableStateFlow<Skipped?>(null)
    private val done = HashSet<Long>()
    @Volatile private var loading: String? = null

    fun enabled(): Boolean = runCatching { ON.getBoolean(true) }.getOrDefault(true)

    fun set(v: Boolean) = runCatching { ON.updateBoolean(v) }

    private suspend fun urlFor(path: String): String? =
        runCatching { DatabaseUtil.getHistoryList().firstOrNull { it.videoPath == path }?.videoUrl }.getOrNull()

    /** Im Ticker (alle 200 ms): lädt die Abschnitte beim Liedwechsel und gibt ggf. die Sprungstelle zurück. */
    fun tick(scope: CoroutineScope, path: String?, pos: Long, duration: Long): Long? {
        if (path == null || !enabled() || NjStream.isStream(path)) return null
        if (segs.value.first != path) {
            if (loading != path) {
                loading = path
                done.clear()
                segs.value = path to emptyList()
                scope.launch(Dispatchers.IO) {
                    val id = NjSponsor.videoId(urlFor(path)) ?: return@launch
                    val list = NjSponsor.fetch(id, CATS)
                    if (loading == path) segs.value = path to list
                }
            }
            return null
        }
        val usable = NjSponsor.usable(segs.value.second, duration)
        val hit = NjSponsor.hit(usable, pos, done) ?: return null
        done += hit.start
        skipped.value = Skipped(hit, path, System.currentTimeMillis())
        return hit.end
    }

    /** „تراجع“: zum Anfang des Abschnitts zurück, nicht erneut überspringen. */
    fun undo(context: Context) {
        val s = skipped.value ?: return
        done += s.seg.start
        skipped.value = null
        NjMusic.seekTo(context, s.seg.start)
    }

    enum class Kind { Intro, Outro, Part }

    fun kind(seg: NjSponsor.Seg, duration: Long): Kind =
        when {
            seg.start <= 1500 -> Kind.Intro
            duration > 0 && seg.end >= duration - 1500 -> Kind.Outro
            else -> Kind.Part
        }
}

/** 4.19.0: bewegter Cover-Hintergrund im Musikplayer (Entwurf „أ“), abschaltbar. */
object NjCoverMotion {
    private const val ON = "nj_cover_motion"

    fun enabled(): Boolean = runCatching { ON.getBoolean(true) }.getOrDefault(true)

    fun set(v: Boolean) = runCatching { ON.updateBoolean(v) }

    /** Sehr kleines Bild – groß gezogen wirkt es wie weich gezeichnet (auf allen Android-Versionen). */
    fun soft(bitmap: Bitmap?): Bitmap? = bitmap?.let { runCatching { Bitmap.createScaledBitmap(it, 28, 28, true) }.getOrNull() }
}
