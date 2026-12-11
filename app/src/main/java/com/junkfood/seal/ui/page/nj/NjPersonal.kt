package com.junkfood.seal.ui.page.nj

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getLong
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateLong
import java.io.File
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 4.2.0 Persönlich 1: „Lied des Tages“ – jeden Tag ein anderes, aus den eigenen Lieblingsliedern. */
object NjDaySong {
    fun dayKey(cal: Calendar = Calendar.getInstance()) = cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)

    /** Bevorzugt oft gehörte Lieder (≥ 2×), sonst irgendein geladenes Lied – stabil für den ganzen Tag. */
    fun pick(library: List<NjTrack>, plays: Map<String, NjPlay>, day: Int = dayKey()): NjTrack? {
        // 4.3.0: nur echte Lieder (kein Facebook-Beitragstitel wie „1.2M views · 36K reactions“)
        val songs = library.filter(::isSong)
        if (songs.isEmpty()) return null
        val loved = songs.filter { (plays[it.path]?.count ?: 0) >= 2 }.sortedByDescending { plays[it.path]?.count ?: 0 }.take(30)
        val pool = loved.ifEmpty { songs }
        val t = pool[Math.floorMod(day * 31 + 7, pool.size)]
        return t.copy(title = clean(t.title))
    }

    private val socialEn = Regex("""(?i)\b(views?|reactions?|comments?|shares?|likes?|followers?|reels?)\b""")
    private val socialAr = listOf("مشاهدة", "مشاهدات", "تفاعل", "تعليق", "إعجاب", "متابع")
    private val counter = Regex("""\d+([.,]\d+)?\s?[KkMm]\b""")

    /** Sieht der Titel wie ein Lied aus (nicht wie ein Beitrag mit Zählern, Hashtags oder Links)? */
    fun isSong(t: NjTrack): Boolean {
        val s = t.title.trim()
        if (s.isBlank() || s.length > 90) return false
        if (s.contains("http", true) || s.contains('#') || s.contains('@')) return false
        if (counter.containsMatchIn(s) || socialEn.containsMatchIn(s) || socialAr.any { s.contains(it) }) return false
        return true
    }

    private val noise = Regex("""(?i)[(\[]\s*(official|offizielles?|lyrics?|lyric video|audio|video|music video|visuali[sz]er|hd|hq|4k|clip|فيديو|كليب|حصري|exclusive|مترجم)[^)\]]*[)\]]""")

    /** Entfernt Zusätze wie „(Official Video)“, „| Kanalname“, „- YouTube“. */
    fun clean(title: String): String =
        title.replace(noise, "")
            .replace(Regex("""\s*[|｜].*$"""), "")
            .replace(Regex("""(?i)\s*-\s*youtube$"""), "")
            .replace(Regex("""\s{2,}"""), " ")
            .trim(' ', '-', '–', '·', '_')
            .ifBlank { title }
}

/** Persönlich 2: Wochenrückblick am Freitag (nur lokal). */
object NjWeekly {
    private const val SEEN = "nj_weekly_seen"
    const val WEEK = 7L * 24 * 3600 * 1000

    data class Summary(val songs: Int, val plays: Int, val top: String?, val downloads: Int)

    fun isFriday(cal: Calendar = Calendar.getInstance()) = cal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY

    fun weekKey(cal: Calendar = Calendar.getInstance()) = cal.get(Calendar.YEAR) * 100 + cal.get(Calendar.WEEK_OF_YEAR)

    fun shouldShow(): Boolean = isFriday() && runCatching { SEEN.getLong(0L) }.getOrDefault(0L) != weekKey().toLong()

    fun dismiss() = runCatching { SEEN.updateLong(weekKey().toLong()) }

    fun summarize(plays: Map<String, NjPlay>, titles: Map<String, String>, downloadTimes: List<Long>, now: Long = System.currentTimeMillis()): Summary {
        val week = plays.filter { now - it.value.last < WEEK }
        val top = week.maxByOrNull { it.value.count }?.key
        return Summary(week.size, week.values.sumOf { it.count }, top?.let { titles[it] ?: File(it).nameWithoutExtension }, downloadTimes.count { now - it in 0 until WEEK })
    }
}

/** Persönlich 3: „Willkommen zurück“ nach mindestens einer Woche Pause. */
object NjWelcomeBack {
    private const val LAST = "nj_last_open"
    @Volatile private var gapDays: Int? = null

    /** Einmal pro App-Start: Abstand zum letzten Öffnen merken, dann „jetzt“ speichern. */
    fun daysAway(now: Long = System.currentTimeMillis()): Int {
        gapDays?.let { return it }
        val last = runCatching { LAST.getLong(0L) }.getOrDefault(0L)
        runCatching { LAST.updateLong(now) }
        val d = if (last <= 0) 0 else ((now - last) / (24 * 3600 * 1000L)).toInt()
        gapDays = d
        return d
    }

    fun dismiss() {
        gapDays = 0
    }
}

/** Persönlich 4: Musik zur Gebetszeit leiser (freiwillig, aus = Standard). Berechnung nach MWL (Fajr 18°, Isha 17°, Asr Schafiʿi). */
object NjPrayer {
    private const val KEY = "nj_prayer_duck"
    fun enabled() = runCatching { KEY.getBoolean(false) }.getOrDefault(false)
    fun setEnabled(v: Boolean) = runCatching { KEY.updateBoolean(v) }

    /** Ungefährer Ort aus der Zeitzone – keine Standortberechtigung nötig. */
    private val ZONES =
        mapOf(
            "Europe/Berlin" to (50.0 to 8.27), "Europe/Vienna" to (48.21 to 16.37), "Europe/Zurich" to (47.37 to 8.54),
            "Europe/Amsterdam" to (52.37 to 4.9), "Europe/Brussels" to (50.85 to 4.35), "Europe/Paris" to (48.86 to 2.35),
            "Europe/London" to (51.51 to -0.13), "Europe/Stockholm" to (59.33 to 18.07), "Europe/Copenhagen" to (55.68 to 12.57),
            "Europe/Oslo" to (59.91 to 10.75), "Europe/Istanbul" to (41.01 to 28.98), "Europe/Rome" to (41.9 to 12.5),
            "Europe/Madrid" to (40.42 to -3.7), "Europe/Athens" to (37.98 to 23.73), "Europe/Kiev" to (50.45 to 30.52), "Europe/Kyiv" to (50.45 to 30.52),
            "Asia/Damascus" to (33.51 to 36.29), "Asia/Beirut" to (33.89 to 35.5), "Asia/Amman" to (31.95 to 35.93),
            "Asia/Baghdad" to (33.31 to 44.36), "Asia/Riyadh" to (24.71 to 46.68), "Asia/Dubai" to (25.2 to 55.27),
            "Asia/Kuwait" to (29.38 to 47.99), "Asia/Qatar" to (25.29 to 51.53), "Asia/Bahrain" to (26.23 to 50.59),
            "Asia/Muscat" to (23.59 to 58.41), "Asia/Aden" to (12.79 to 45.04), "Asia/Jerusalem" to (31.77 to 35.21),
            "Asia/Gaza" to (31.5 to 34.47), "Asia/Hebron" to (31.53 to 35.1), "Africa/Cairo" to (30.04 to 31.24),
            "Africa/Tripoli" to (32.89 to 13.19), "Africa/Tunis" to (36.81 to 10.18), "Africa/Algiers" to (36.75 to 3.06),
            "Africa/Casablanca" to (33.57 to -7.59), "Africa/Khartoum" to (15.5 to 32.56), "Asia/Tehran" to (35.69 to 51.39),
            "Asia/Kabul" to (34.56 to 69.21), "Asia/Karachi" to (24.86 to 67.0), "America/New_York" to (40.71 to -74.0),
            "America/Toronto" to (43.65 to -79.38), "America/Chicago" to (41.88 to -87.63), "America/Los_Angeles" to (34.05 to -118.24),
        )

    fun location(tz: TimeZone = TimeZone.getDefault()): Pair<Double, Double> =
        ZONES[tz.id] ?: (35.0 to tz.rawOffset / 3_600_000.0 * 15)

    private fun d2r(d: Double) = Math.toRadians(d)
    private fun r2d(r: Double) = Math.toDegrees(r)

    /** Gebetszeiten (Minuten nach Mitternacht, Ortszeit) – Fajr, Dhuhr, Asr, Maghrib, Isha; null wenn nicht bestimmbar (Hochsommer im Norden). */
    fun times(cal: Calendar = Calendar.getInstance(), lat: Double = location().first, lon: Double = location().second, tzHours: Double = cal.timeZone.getOffset(cal.timeInMillis) / 3_600_000.0): List<Int?> {
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        val yy = if (m <= 2) y - 1 else y
        val mm = if (m <= 2) m + 12 else m
        val a = floor(yy / 100.0)
        val b = 2 - a + floor(a / 4)
        val jd = floor(365.25 * (yy + 4716)) + floor(30.6001 * (mm + 1)) + d + b - 1524.5 - lon / (15 * 24.0)

        fun sun(t: Double): Pair<Double, Double> {
            val dd = jd + t - 2451545.0
            val g = (357.529 + 0.98560028 * dd) % 360
            val q = (280.459 + 0.98564736 * dd) % 360
            val l = (q + 1.915 * sin(d2r(g)) + 0.020 * sin(d2r(2 * g))) % 360
            val e = 23.439 - 0.00000036 * dd
            val ra = r2d(atan2(cos(d2r(e)) * sin(d2r(l)), cos(d2r(l)))) / 15
            val eqt = q / 15 - ((ra % 24) + 24) % 24
            val decl = r2d(asin(sin(d2r(e)) * sin(d2r(l))))
            return decl to eqt
        }
        fun midDay(t: Double): Double {
            val eqt = sun(t).second
            return (((12 - eqt) % 24) + 24) % 24
        }
        fun timeFor(angle: Double, t: Double, ccw: Boolean): Double? {
            val decl = sun(t).first
            val cosV = (-sin(d2r(angle)) - sin(d2r(decl)) * sin(d2r(lat))) / (cos(d2r(decl)) * cos(d2r(lat)))
            if (cosV < -1 || cosV > 1) return null
            val v = r2d(acos(cosV)) / 15
            return midDay(t) + if (ccw) -v else v
        }
        fun asr(t: Double): Double? {
            val decl = sun(t).first
            val angle = -r2d(atan(1 / (1 + tan(d2r(abs(lat - decl))))))
            return timeFor(angle, t, false)
        }
        val fajr = timeFor(18.0, 5 / 24.0, true)
        val dhuhr = midDay(12 / 24.0)
        val asr = asr(13 / 24.0)
        val maghrib = timeFor(0.833, 18 / 24.0, false)
        val isha = timeFor(17.0, 18 / 24.0, false)
        val shift = tzHours - lon / 15
        return listOf(fajr, dhuhr, asr, maghrib, isha).map { h -> h?.let { (((it + shift) * 60).toInt() % 1440 + 1440) % 1440 } }
    }

    @Volatile private var cacheDay = -1
    @Volatile private var cache: List<Int?> = emptyList()

    /** Lautstärke-Faktor: zur Gebetszeit (−1 bis +4 Minuten) auf 20 % gedämpft, sanft ein- und ausgeblendet. */
    fun duck(now: Calendar = Calendar.getInstance()): Float {
        if (!enabled()) return 1f
        val day = NjDaySong.dayKey(now)
        if (day != cacheDay) {
            cache = runCatching { times(now) }.getOrDefault(emptyList())
            cacheDay = day
        }
        val minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE) + now.get(Calendar.SECOND) / 60f
        return factorAt(minute, cache)
    }

    fun factorAt(minute: Float, times: List<Int?>): Float {
        var f = 1f
        for (t in times.filterNotNull()) {
            val dt = minute - t
            val v =
                when {
                    dt < -1.5f || dt > 5f -> 1f
                    dt < -1f -> 1f - (dt + 1.5f) / .5f * .8f
                    dt <= 4f -> .2f
                    else -> .2f + (dt - 4f) * .8f
                }
            f = minOf(f, v)
        }
        return f
    }

    fun format(min: Int?) = min?.let { String.format(java.util.Locale.US, "%02d:%02d", it / 60, it % 60) } ?: "–"
}

/** Karten auf der Startseite: Willkommen zurück, Wochenrückblick (Freitag), Lied des Tages. */
@Composable
fun NjPersonalCards() {
    val context = LocalContext.current
    val away = remember { NjWelcomeBack.daysAway() }
    var showBack by remember { mutableStateOf(away >= 7) }
    var showWeek by remember { mutableStateOf(NjWeekly.shouldShow()) }
    val sum by produceState<NjWeekly.Summary?>(null) {
        if (!NjWeekly.shouldShow()) return@produceState
        value =
            withContext(Dispatchers.IO) {
                val lib = runCatching { NjLibrary.audio() }.getOrDefault(emptyList())
                val times = runCatching { DatabaseUtil.getHistoryList().map { File(it.videoPath).lastModified() } }.getOrDefault(emptyList())
                NjWeekly.summarize(NjPlays.all(), lib.associate { it.path to it.title }, times)
            }
    }
    // 4.3.0: keine Nullwerte („0 أغنية · استمعت 0 مرة“) – nur, was es wirklich gibt
    val weekParts = sum?.let { s ->
        buildList {
            if (s.downloads > 0) add(stringResource(R.string.nj_weekly_dl, s.downloads))
            if (s.songs > 0) add(stringResource(R.string.nj_weekly_songs, s.songs))
            if (s.plays > 0) add(stringResource(R.string.nj_weekly_plays, s.plays))
        }
    }.orEmpty()
    val song by produceState<NjTrack?>(null) {
        value = withContext(Dispatchers.IO) { NjDaySong.pick(runCatching { NjLibrary.audio() }.getOrDefault(emptyList()), NjPlays.all()) }
    }
    var hideSong by remember { mutableStateOf(false) }
    val weekVisible = showWeek && weekParts.isNotEmpty()
    val songVisible = song != null && !hideSong
    // Überschrift „لك“ nur, wenn mindestens eine Karte sichtbar ist
    if (!showBack && !weekVisible && !songVisible) return
    NjForYouTitle()
    if (showBack)
        NjSoftCard("👋", stringResource(R.string.nj_welcome_back, NjGreeting.name().let { if (it.isEmpty()) "" else stringResource(R.string.nj_greet_name, it) }),
            stringResource(R.string.nj_welcome_back_sub, away), listOf(Color(0xFF3B7BFF), Color(0xFF7B5BFF))) { showBack = false; NjWelcomeBack.dismiss() }
    if (weekVisible)
        NjSoftCard(
            "🗓", stringResource(R.string.nj_weekly_title),
            weekParts.joinToString(" · ") + (sum?.top?.let { "\n" + stringResource(R.string.nj_weekly_top, NjDaySong.clean(it)) } ?: ""),
            listOf(Color(0xFF0FA89A), Color(0xFF2F6FD6)),
        ) { showWeek = false; NjWeekly.dismiss() }
    if (songVisible) {
        val t = song!!
        NjSoftCard("🎵", stringResource(R.string.nj_day_song), t.title + (if (t.artist.isNotBlank()) " – " + t.artist else ""), listOf(Color(0xFFE9A93A), Color(0xFFD94F7A)),
            action = "▶ " + stringResource(R.string.nj_day_song_play), onAction = { NjMusic.play(context, listOf(t), 0) }) { hideSong = true }
    }
}

@Composable
private fun NjSoftCard(emoji: String, title: String, body: String, colors: List<Color>, action: String? = null, onAction: () -> Unit = {}, onClose: () -> Unit) {
    val c = LocalGlassColors.current
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(Brush.linearGradient(colors.map { it.copy(alpha = .22f) }))
            .border(1.dp, colors.first().copy(alpha = .45f), shape)
            .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(emoji, fontSize = 24.sp)
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(title, color = c.ink, fontSize = 14.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(body, color = c.inkSoft, fontSize = 12.5.sp, lineHeight = 17.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        if (action != null)
            Text(
                action, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(colors)).clickable(onClick = onAction).padding(horizontal = 10.dp, vertical = 7.dp),
            )
        Text("✕", color = c.inkSoft, modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(8.dp))
    }
}
