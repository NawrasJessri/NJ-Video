package com.junkfood.seal.ui.page.nj

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MovieFilter
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.component.NjAvatar
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateString
import com.junkfood.seal.util.ToastUtil
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 4.6.0 Himmelskarte – Entwurf „أ · بطاقة السماء“ (vom Nutzer gewählt): Begrüßung oben auf der Startseite,
 * Farbe nach Tageszeit (Morgenröte, Tag, Abendrot, Nacht) mit bewegter Sonne/Mond, darunter kluge Chips, die nur
 * erscheinen, wenn sie etwas zu sagen haben. 4.9.0: Wetter groß (Entwurf أ+ج), Wochenrückblick entfernt.
 */
enum class NjSkyPhase(val c1: Color, val c2: Color, val c3: Color, val night: Boolean) {
    Dawn(Color(0xFF2B3A6B), Color(0xFFB8607A), Color(0xFFF2B36D), false),
    Day(Color(0xFF1D4A8A), Color(0xFF3A6FB5), Color(0xFF7DB4E8), false),
    Sunset(Color(0xFF2A2557), Color(0xFFA54A6B), Color(0xFFF09A55), false),
    Night(Color(0xFF0B1526), Color(0xFF13284A), Color(0xFF2A4A86), true);

    companion object {
        fun of(hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): NjSkyPhase =
            when (hour) {
                in 5..7 -> Dawn
                in 8..16 -> Day
                in 17..19 -> Sunset
                else -> Night
            }
    }
}

/** 4.6.0: Titel ohne Zähler („540K views · 12K reactions | …“ von Facebook/Instagram). */
object NjTitle {
    private val countRx =
        Regex(
            """(?i)^[\d.,]+\s*[kmb]?\s*(views?|reactions?|likes?|comments?|shares?|plays?|reels?|aufrufe|reaktionen|kommentare|مشاهدة|مشاهدات|تفاعل|تفاعلات|إعجاب|إعجابات|تعليق|تعليقات)$"""
        )
    private val splitRx = Regex("""\s*[·|•]\s*""")

    fun clean(title: String): String {
        val parts = title.split(splitRx).map { it.trim() }.filter { it.isNotEmpty() }
        val kept = parts.filterNot { countRx.matches(it) }
        if (kept.size == parts.size) return title
        return kept.joinToString(" · ").ifBlank { title }
    }
}

/** 4.6.0: Schrift wird kleiner, bis der Text in eine Zeile passt (statt „الاستو…“). */
@Composable
fun NjAutoText(
    text: String,
    color: Color,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight = FontWeight.ExtraBold,
    textAlign: TextAlign? = null,
    minSize: TextUnit = 9.sp,
    fallbackLines: Int = 1,
) {
    var size by remember(text, fontSize) { mutableStateOf(fontSize) }
    var lines by remember(text, fontSize) { mutableStateOf(1) }
    Text(
        text,
        color = color,
        fontSize = size,
        fontWeight = fontWeight,
        textAlign = textAlign,
        maxLines = lines,
        // 4.7.2: softWrap = false schnitt arabischen Text auf manchen Geräten am Anfang ab („ساء الخير“ statt „مساء الخير“):
        // die Box war schmaler als die gezeichnete Zeile (Ligaturen/Gerätschrift). Mit Umbruch + einer Zeile bleibt der Text
        // innerhalb der Box; passt er nicht, wird er umbrochen → Überlauf erkannt → kleinere Schrift.
        softWrap = true,
        overflow = TextOverflow.Clip,
        modifier = modifier,
        onTextLayout = {
            // 4.13.0: mit maxLines bleibt lineCount ≤ lines – deshalb zusätzlich prüfen, ob die letzte sichtbare Zeile
            // das Textende erreicht (sonst fehlte z. B. „إنستغرام“ in „قصص إنستغرام“ ohne jedes Zeichen)
            val cut = it.lineCount > 0 && it.getLineEnd(it.lineCount - 1, visibleEnd = true) < text.trimEnd().length
            val tooBig = cut || it.hasVisualOverflow || it.didOverflowWidth || it.lineCount > lines
            if (tooBig && size.value > minSize.value) size = maxOf(minSize.value, size.value * 0.9f).sp
            else if (tooBig && lines < fallbackLines) lines = fallbackLines
        },
    )
}

/** Laufende und fehlgeschlagene Downloads für die Chips. */
private fun DownloaderV2.njActive() =
    getTaskStateMap().entries.filter { (_, st) ->
        st.downloadState is Task.DownloadState.Running || st.downloadState is Task.DownloadState.FetchingInfo ||
            st.downloadState is Task.DownloadState.Idle || st.downloadState is Task.DownloadState.ReadyWithInfo
    }

private fun DownloaderV2.njFailed() = getTaskStateMap().entries.filter { (_, st) -> st.downloadState is Task.DownloadState.Error }

@Composable
fun NjSkyCard(
    downloader: DownloaderV2,
    clipboardUrl: String?,
    onPasteClip: () -> Unit,
    onDismissClip: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenRoute: (String) -> Unit,
    /** 4.12.0 (Entwurf „ب“): mit Link schrumpft die Karte zu einer schmalen Leiste – weniger Scrollen. */
    collapsed: Boolean = false,
    /** Verdichtungsstufe der Startseite (siehe [NjHomeFit]); 0 = bisheriges Aussehen. */
    dense: Int = 0,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val phase = remember { NjSkyPhase.of() }
    val occasion = remember { NjOccasion.current() }
    var name by remember { mutableStateOf(NjGreeting.name()) }
    var askName by remember { mutableStateOf(false) }
    var wxDialog by remember { mutableStateOf(false) }
    var errs by remember { mutableStateOf(false) }
    var wxState by remember { mutableStateOf(NjWeather.state()) }
    var wxPerm by remember { mutableStateOf(NjWeather.hasPermission(context)) }
    var wx by remember { mutableStateOf(if (wxState == "on") NjWeather.cached() else null) }
    val forced = NjWeather.forced
    val wxOn = forced != null || (wxState == "on" && wxPerm)
    LaunchedEffect(wxOn) { if (wxOn && forced == null) NjWeather.load(context)?.let { wx = it } }
    val permLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
            wxPerm = r.values.any { it } || NjWeather.hasPermission(context)
            if (wxPerm) {
                NjWeather.setState("on"); wxState = "on"
                scope.launch {
                    val w = NjWeather.load(context, force = true)
                    if (w != null) wx = w else ToastUtil.makeToast(context.getString(R.string.nj_wx_no_loc))
                }
            } else ToastUtil.makeToast(context.getString(R.string.nj_wx_denied))
        }
    var alertState by remember { mutableStateOf(NjWeather.alertState()) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val (res, _) = remember { NjGreeting.partOfDay() }
    val hello = stringResource(res) + (if (name.isNotEmpty()) stringResource(R.string.nj_greet_name, name) else "")
    val shownWx = forced ?: if (wxOn) wx else null
    val mood = stringResource(remember(shownWx) { NjWeather.mood(shownWx) })
    // schmale Anzeige/große Schrift: kurze Form, sonst fehlte der Monat; deutsch mit Punkt („26. Dezember“)
    val tight = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 350 || androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.1f
    val date = remember(tight) {
        val day = if (Locale.getDefault().language == "de") "d." else "d"
        // 4.25.0: Arabisch kennt keine kurzen Wochentage („الثلاثاء“ bleibt lang) – eng nur Tag + Monat, sonst fehlte der Monat
        val ar = Locale.getDefault().language == "ar"
        val fmt = when {
            !tight -> "EEEE · $day MMMM"
            ar -> "$day MMMM"
            else -> "EEE · $day MMM"
        }
        runCatching { SimpleDateFormat(fmt, Locale.getDefault()).format(Date()) }.getOrDefault("")
    }
    val active = downloader.njActive()
    val failed = downloader.njFailed()
    val shape = RoundedCornerShape(26.dp)
    val kind = shownWx?.kind
    val night = phase.night || (shownWx != null && !shownWx.day)
    val colors = remember(phase, kind, night) { njSkyColors(phase, kind, night) }
    // 4.9.0: Bewegung kurz zeigen, dann ruhig (und gar nicht bei „Animationen aus“/Energiesparen)
    val reduced = rememberNjReducedMotion()
    var live by remember { mutableStateOf(!reduced) }
    LaunchedEffect(Unit) { if (live) { kotlinx.coroutines.delay(12_000); live = false } }
    // Bei großer Schrift bleibt die Karte kompakt – Stundenkurve nur auf Wunsch (Feld „Link einfügen“ bleibt sichtbar)
    val big = LocalDensity.current.fontScale > 1.25f
    // 4.9.1: Karte kleiner (Nutzer: „zu groß“) – Entwurf „أ“ kompakt (Wetter im Kopf), „ب“ mittel (Stunden auf Wunsch)
    val style = NjSkyPrefs.style()
    val compact = style == "a"
    var hoursOpen by remember { mutableStateOf(!big && NjSkyPrefs.hours() && style != "b") }

    // Antippen der Leiste öffnet die Karte wieder; neuer Link → wieder schmal
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(collapsed) { open = false }
    androidx.compose.animation.AnimatedContent(
        targetState = collapsed && !open,
        transitionSpec = {
            (androidx.compose.animation.fadeIn(tween(260, 90)) togetherWith androidx.compose.animation.fadeOut(tween(150)))
                .using(androidx.compose.animation.SizeTransform(clip = true) { _, _ -> tween(if (reduced) 0 else 340, easing = androidx.compose.animation.core.FastOutSlowInEasing) })
        },
        label = "skyCollapse",
    ) { mini ->
    if (mini) {
        val bar = RoundedCornerShape(22.dp)
        Row(
            Modifier.fillMaxWidth().clip(bar)
                .background(Brush.linearGradient(colors))
                .border(1.dp, Color.White.copy(alpha = .16f), bar)
                .clickable { open = true }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NjAvatar(size = 32.dp, modifier = Modifier.border(1.5.dp, GlassPalette.Gold, CircleShape).clip(CircleShape))
            NjAutoText(hello.trim(), Color.White, 15.sp, fontWeight = FontWeight.ExtraBold, minSize = 10.sp, fallbackLines = 2, modifier = Modifier.weight(1f))
            if (active.isNotEmpty()) NjMiniPill("⬇ ${active.size}", GlassPalette.Teal) { onOpenDownloads() }
            if (failed.isNotEmpty()) NjMiniPill("⚠ ${failed.size}", Color(0xFFE0464A)) { errs = true }
            if (shownWx != null) {
                NjWxArt(phase, kind, night, false, Modifier.size(34.dp, 22.dp))
                val d = LocalDensity.current
                Text(njTemp(shownWx.temp), color = Color.White, fontSize = with(d) { 19.dp.toSp() }, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    } else
    Box(
        Modifier.fillMaxWidth().clip(shape)
            .background(Brush.linearGradient(colors))
            .border(1.dp, Color.White.copy(alpha = .16f), shape)
    ) {
        // 4.25.0: feine Tiefe beim Kippen – Glanz und Sterne wandern ein wenig (Karte bleibt gleich hoch)
        val tilt = rememberNjTilt()
        NjSkyGlow(kind, night, Modifier.matchParentSize().njParallax(tilt, 10.dp))
        if (night && (kind == null || kind == NjWeather.Kind.Clear || kind == NjWeather.Kind.Partly)) NjStars(live, Modifier.matchParentSize().njParallax(tilt, 6.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = if (dense >= 4) 8.dp else if (dense >= 1) 10.dp else if (compact) 12.dp else 16.dp), verticalArrangement = Arrangement.spacedBy(if (dense >= 1) 5.dp else if (compact) 7.dp else 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NjAvatar(
                    size = if (dense >= 4) 40.dp else 46.dp,
                    modifier = Modifier.border(2.dp, GlassPalette.Gold, CircleShape).clip(CircleShape).clickable { onOpenRoute(Route.NJ_ABOUT) },
                )
                Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    // 4.9.4: Name in eigener Zeile – nie abgeschnitten (auf dem Gerät fehlte „يا نورس“)
                    NjAutoText(stringResource(res), Color.White, if (compact) 19.sp else 21.sp, minSize = 12.sp, fallbackLines = 2)
                    if (name.isNotEmpty())
                        // Komma aus „, Nawras“ (de/en) entfällt, weil der Name in eigener Zeile steht
                        Text(stringResource(R.string.nj_greet_name, name).trim(',', ' '), color = Color.White, fontSize = if (compact) 17.sp else 19.sp,
                            fontWeight = FontWeight.ExtraBold, lineHeight = if (compact) 21.sp else 23.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (dense < 4) NjAutoText(date, Color.White.copy(alpha = .72f), 12.sp, fontWeight = FontWeight.SemiBold, minSize = 8.sp, fallbackLines = if (compact) 1 else 2)
                }
                if (compact && shownWx != null) {
                    Spacer(Modifier.size(6.dp))
                    // 4.9.3: Symbol + Zahl groß, aber in festem Rahmen (Nutzer: Karte darf nicht wachsen) –
                    // Zahl liegt halb über dem schwebenden Wetterbild, Größe in dp (wächst nicht mit der Systemschrift)
                    val d = LocalDensity.current
                    Box(
                        Modifier.size(118.dp, 54.dp).clip(RoundedCornerShape(16.dp)).clickable { wxDialog = true },
                    ) {
                        NjWxArt(phase, kind, night, !reduced, Modifier.align(Alignment.CenterStart).size(84.dp, 52.dp).njFloat(!reduced).njParallax(tilt, (-4).dp))
                        Box(Modifier.align(Alignment.CenterEnd)) {
                            NjTempCount(shownWx.temp, with(d) { 40.dp.toSp() }, animate = !reduced)
                        }
                    }
                }
                if (shownWx == null) {
                    Spacer(Modifier.size(8.dp))
                    NjWxArt(phase, kind, night, live, Modifier.size(84.dp, 50.dp).njParallax(tilt, (-4).dp))
                }
            }
            // Die feine Zeile – größer und mit ruhigem Zeilenabstand (Wunsch des Nutzers)
            Text(
                if (occasion != null) "${occasion.emoji}  ${stringResource(occasion.text)}" else mood,
                color = Color.White.copy(alpha = .95f), fontSize = if (compact) 14.5.sp else 15.5.sp, fontWeight = FontWeight.SemiBold,
                lineHeight = if (compact) 21.sp else 22.sp, maxLines = if (compact) 2 else 3, overflow = TextOverflow.Ellipsis,
            )
            if (shownWx != null && compact) {
                val place = listOfNotNull(shownWx.city.takeIf { it.isNotBlank() }?.let { "📍 $it" }, NjWeather.age(shownWx)?.toString())
                if (dense < 4) NjAutoText(
                    (listOf(stringResource(shownWx.kind.label), "↑" + njTemp(shownWx.max) + "  ↓" + njTemp(shownWx.min)) + place).joinToString("  ·  "),
                    Color.White.copy(alpha = .85f), 12.5.sp, fontWeight = FontWeight.Bold, minSize = 9.sp, fallbackLines = 2,
                    modifier = Modifier.clickable { wxDialog = true },
                )
                NjWeather.hint(shownWx)?.let { h ->
                    if (dense >= 3) Text(njHintText(h), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, lineHeight = 18.sp)
                    else NjHintPill(njHintText(h))
                }
                if (dense < 2 && shownWx.hours.isNotEmpty()) {
                    if (hoursOpen) NjHourCurve(shownWx, animate = !reduced, compact = true, modifier = Modifier.fillMaxWidth().clickable { if (big) hoursOpen = false })
                    else NjSkyChip(stringResource(R.string.nj_sky_hours)) { hoursOpen = true }
                }
            }
            if (shownWx != null && !compact) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { wxDialog = true },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            njTemp(shownWx.temp),
                            color = Color.White, fontSize = if (big) 34.sp else 42.sp, fontWeight = FontWeight.Light,
                            lineHeight = if (big) 38.sp else 46.sp, maxLines = 1,
                        )
                        NjAutoText(
                            stringResource(shownWx.kind.label) + "  ·  ↑" + njTemp(shownWx.max) + "  ↓" + njTemp(shownWx.min),
                            Color.White.copy(alpha = .92f), 13.sp, fontWeight = FontWeight.Bold, minSize = 9.sp, fallbackLines = 2,
                        )
                        val place = listOfNotNull(shownWx.city.takeIf { it.isNotBlank() }?.let { "📍 $it" }, NjWeather.age(shownWx)?.toString()).joinToString(" · ")
                        if (place.isNotEmpty()) NjAutoText(place, Color.White.copy(alpha = .72f), 12.sp, fontWeight = FontWeight.SemiBold, minSize = 8.sp, fallbackLines = 2)
                    }
                    NjWxArt(phase, kind, night, live, Modifier.size(if (big) 84.dp else 104.dp, if (big) 52.dp else 64.dp).njParallax(tilt, (-4).dp))
                }
                NjWeather.hint(shownWx)?.let { h -> NjHintPill(njHintText(h)) }
                if (shownWx.hours.isNotEmpty()) {
                    if (hoursOpen)
                        NjHourCurve(shownWx, animate = !reduced, modifier = Modifier.fillMaxWidth().clickable { hoursOpen = false })
                    else
                        NjSkyChip(stringResource(R.string.nj_sky_hours)) { hoursOpen = true }
                }
            }
            val chips = clipboardUrl != null || active.isNotEmpty() || failed.isNotEmpty() || (wxState != "off" && !wxOn) ||
                (wxOn && forced == null && alertState == "") || name.isEmpty()
            if (chips)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (clipboardUrl != null) {
                        val n = clipboardUrl.lines().count { it.isNotBlank() }
                        NjSkyChip(
                            if (n > 1) stringResource(R.string.nj_sky_clip_many, n) else stringResource(R.string.nj_sky_clip),
                            primary = true, onLongClick = onDismissClip, onClick = onPasteClip,
                        )
                    }
                    if (active.isNotEmpty()) NjSkyChip(stringResource(R.string.nj_sky_running, active.size), onClick = onOpenDownloads)
                    if (failed.isNotEmpty())
                        // 4.9.0: ein Fenster für alle Fehler (Ursache + Lösung + „أعد المحاولة للكل“)
                        NjSkyChip(stringResource(R.string.nj_sky_failed, failed.size), warn = true) { errs = true }
                    if (wxState != "off" && !wxOn)
                        NjSkyChip(stringResource(R.string.nj_wx_enable), onLongClick = { NjWeather.setState("off"); wxState = "off" }) {
                            permLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION))
                        }
                    if (wxOn && forced == null && alertState == "")
                        NjSkyChip(stringResource(R.string.nj_wxa_offer), onLongClick = { NjWeather.setAlert(context, false); alertState = "off" }) {
                            if (android.os.Build.VERSION.SDK_INT >= 33 &&
                                androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            NjWeather.setAlert(context, true); alertState = "on"
                            ToastUtil.makeToast(context.getString(R.string.nj_wxa_on, njAlertTime(NjWeather.alertMinutes())))
                        }
                    if (name.isEmpty()) NjSkyChip(stringResource(R.string.nj_sky_name)) { askName = true }
                }
        }
    }
    }

    if (errs) NjErrorsDialog(downloader) { errs = false }
    if (askName) NjNameDialog(onDismiss = { askName = false }) { name = NjGreeting.name(); askName = false }
    if (wxDialog && shownWx != null)
        NjWxDialog(shownWx, onDismiss = { wxDialog = false }, onHide = { NjWeather.setState("off"); wxState = "off"; wxDialog = false })
}

/** Stundenkurve ein/aus (bei großer Schrift standardmäßig zu). */
object NjSkyPrefs {
    private const val HOURS = "nj_sky_hours"

    fun hours(): Boolean = runCatching { HOURS.getString("1") != "0" }.getOrDefault(true)
    /** Für Vorschau-Bilder der Entwürfe; sonst Standard „a“ (kompakt). */
    var forcedStyle: String? = null
    fun style(): String = forcedStyle ?: "a"
}

/** Sanftes Schweben (±2,5 dp, 4 s). */
@Composable
private fun Modifier.njFloat(on: Boolean): Modifier {
    if (!on) return this
    val t = rememberInfiniteTransition(label = "float")
    val y by t.animateFloat(-1f, 1f, infiniteRepeatable(tween(2000, easing = androidx.compose.animation.core.FastOutSlowInEasing), RepeatMode.Reverse), label = "y")
    return this.graphicsLayer { translationY = y * 2.5.dp.toPx() }
}

/** Temperatur: zählt beim ersten Anzeigen weich hoch und wächst mit einer Feder auf. */
@Composable
private fun NjTempCount(temp: Int, size: androidx.compose.ui.unit.TextUnit, animate: Boolean) {
    val p = remember { androidx.compose.animation.core.Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(temp) { if (animate) { p.snapTo(0f); p.animateTo(1f, tween(900, easing = androidx.compose.animation.core.FastOutSlowInEasing)) } }
    val from = temp - 6
    val shown = (from + (temp - from) * p.value).let { kotlin.math.round(it).toInt() }
    Text(
        njTemp(shown), color = Color.White, fontSize = size, fontWeight = FontWeight.Light,
        lineHeight = size * 1.1f, maxLines = 1, softWrap = false,
        style = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color(0x55000000), Offset(0f, 2f), 8f)),
        modifier = Modifier.graphicsLayer {
            val sc = 0.86f + 0.14f * p.value
            scaleX = sc; scaleY = sc; alpha = 0.4f + 0.6f * p.value
        },
    )
}

/** Minus-Zeichen bleibt in arabischem Text vor der Zahl („‎-1°“ statt „1°-“). */
internal fun njTemp(t: Int): String = (if (t < 0) "‎" else "") + "$t°"

@Composable
private fun njHintText(h: NjWeather.Hint): String {
    val at = h.hour?.let { "%02d:%02d".format(it, 0) } ?: ""
    return when (h.kind) {
        NjWeather.HintKind.RainStops -> stringResource(R.string.nj_wxh_rain_stops, at)
        NjWeather.HintKind.RainAllDay -> stringResource(R.string.nj_wxh_rain_all)
        NjWeather.HintKind.RainStarts -> stringResource(R.string.nj_wxh_rain_starts, at)
        NjWeather.HintKind.SnowStarts -> stringResource(R.string.nj_wxh_snow_starts, at)
        NjWeather.HintKind.StormStarts -> stringResource(R.string.nj_wxh_storm_starts, at)
        NjWeather.HintKind.Frost -> if (h.hour != null) stringResource(R.string.nj_wxh_frost_at, at) else stringResource(R.string.nj_wxh_frost)
        NjWeather.HintKind.Hot -> stringResource(R.string.nj_wxh_hot)
    }
}

@Composable
private fun NjHintPill(text: String) {
    val shape = RoundedCornerShape(16.dp)
    Text(
        text,
        color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, lineHeight = 19.sp,
        modifier = Modifier.clip(shape)
            .background(Brush.linearGradient(listOf(Color.White.copy(alpha = .20f), Color.White.copy(alpha = .10f))))
            .border(1.dp, Color.White.copy(alpha = .26f), shape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

/**
 * 4.9.0 (Entwurf أ+ج): goldene Temperaturkurve für die nächsten Stunden – „الآن“ am Anfang der Leserichtung,
 * kleine Symbole über den Punkten, hellblaue Regenbalken darunter; die Linie zeichnet sich beim Öffnen.
 */
@Composable
private fun NjHourCurve(w: NjWeather.Wx, animate: Boolean, modifier: Modifier, compact: Boolean = false) {
    val pts = (listOf(NjWeather.Hour(-1, w.temp, w.code, w.day)) + w.hours).take(5)
    val progress = remember { androidx.compose.animation.core.Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(Unit) { if (animate) progress.animateTo(1f, tween(1100, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val now = stringResource(R.string.nj_sky_now)
    Column(
        modifier.clip(RoundedCornerShape(if (compact) 14.dp else 18.dp)).background(Color.White.copy(alpha = .08f))
            .padding(horizontal = 6.dp, vertical = if (compact) 5.dp else 8.dp),
    ) {
        Row(Modifier.fillMaxWidth()) {
            pts.forEach { h ->
                if (compact)
                    Text(
                        NjWeather.emoji(h.code, h.day) + " " + njTemp(h.temp), color = Color.White, fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold, lineHeight = 15.sp, maxLines = 1, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                else
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(NjWeather.emoji(h.code, h.day), fontSize = 13.sp, lineHeight = 15.sp)
                    Text(njTemp(h.temp), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 16.sp)
                }
            }
        }
        val gold = GlassPalette.Gold
        Canvas(Modifier.fillMaxWidth().height(if (compact) 22.dp else 34.dp)) {
            val n = pts.size
            val lo = pts.minOf { it.temp }
            val hi = pts.maxOf { it.temp }
            val span = (hi - lo).coerceAtLeast(3)
            fun x(i: Int): Float {
                val f = (i + 0.5f) / n
                return size.width * (if (rtl) 1f - f else f)
            }
            fun y(t: Int) = size.height * 0.12f + (1f - (t - lo).toFloat() / span) * size.height * 0.46f
            // Regenbalken (unten, hellblau)
            pts.forEachIndexed { i, h ->
                val r = when (NjWeather.Kind.of(h.code)) {
                    NjWeather.Kind.Drizzle -> .35f
                    NjWeather.Kind.Rain -> .7f
                    NjWeather.Kind.Storm -> 1f
                    NjWeather.Kind.Snow -> .5f
                    else -> 0f
                }
                if (r > 0f) {
                    val bh = size.height * 0.34f * r * progress.value
                    drawRoundRect(
                        Color(0xFFBFDBFF).copy(alpha = .55f),
                        Offset(x(i) - 5.dp.toPx(), size.height - bh), androidx.compose.ui.geometry.Size(10.dp.toPx(), bh),
                        androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()),
                    )
                }
            }
            val path = androidx.compose.ui.graphics.Path()
            pts.forEachIndexed { i, h ->
                val px = x(i)
                val py = y(h.temp)
                if (i == 0) path.moveTo(px, py)
                else {
                    val qx = x(i - 1)
                    val qy = y(pts[i - 1].temp)
                    val mx = (qx + px) / 2f
                    path.cubicTo(mx, qy, mx, py, px, py)
                }
            }
            val measure = androidx.compose.ui.graphics.PathMeasure().apply { setPath(path, false) }
            val part = androidx.compose.ui.graphics.Path()
            measure.getSegment(0f, measure.length * progress.value, part, true)
            drawPath(part, gold.copy(alpha = .35f), style = androidx.compose.ui.graphics.drawscope.Stroke(7.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
            drawPath(part, gold, style = androidx.compose.ui.graphics.drawscope.Stroke(2.5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
            pts.forEachIndexed { i, h ->
                val shown = progress.value >= i.toFloat() / (n - 1).coerceAtLeast(1) - 0.01f
                if (shown) {
                    drawCircle(Color.White, (if (i == 0) 4.5f else 3f).dp.toPx(), Offset(x(i), y(h.temp)))
                    if (i == 0) drawCircle(gold, 4.5.dp.toPx(), Offset(x(i), y(h.temp)), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
                }
            }
        }
        Row(Modifier.fillMaxWidth()) {
            pts.forEachIndexed { i, h ->
                Text(
                    if (i == 0) now else "%02d".format(h.hour),
                    color = Color.White.copy(alpha = if (i == 0) 1f else .75f), fontSize = 11.5.sp,
                    fontWeight = if (i == 0) FontWeight.ExtraBold else FontWeight.SemiBold,
                    textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * Himmelsfarben (4.9.0: edel nach Wetter): Regen blaugrau, klar azurblau mit Goldschein, Nacht marineblau mit Sternen,
 * Schnee eisig, Nebel perlgrau, Gewitter tief schiefergrau. Tageszeit bleibt als Grundton erhalten.
 */
internal fun njSkyColors(phase: NjSkyPhase, kind: NjWeather.Kind?, night: Boolean): List<Color> {
    val base = if (night && !phase.night) listOf(NjSkyPhase.Night.c1, NjSkyPhase.Night.c2, NjSkyPhase.Night.c3) else listOf(phase.c1, phase.c2, phase.c3)
    val (target, amount) =
        when (kind) {
            NjWeather.Kind.Drizzle, NjWeather.Kind.Rain ->
                (if (night) listOf(Color(0xFF141E2C), Color(0xFF22324A), Color(0xFF34496A)) else listOf(Color(0xFF2E3F57), Color(0xFF4A6382), Color(0xFF7891AE))) to .7f
            NjWeather.Kind.Storm -> listOf(Color(0xFF151A26), Color(0xFF2A3247), Color(0xFF46506A)) to .8f
            NjWeather.Kind.Snow ->
                (if (night) listOf(Color(0xFF1A2638), Color(0xFF34486A), Color(0xFF6F86A8)) else listOf(Color(0xFF5C7A9E), Color(0xFF8FA9C8), Color(0xFFC9DAEC))) to .7f
            NjWeather.Kind.Fog -> (if (night) listOf(Color(0xFF1C2330), Color(0xFF323C4E), Color(0xFF4E596C)) else listOf(Color(0xFF55606F), Color(0xFF7D8897), Color(0xFFA9B2BD))) to .65f
            NjWeather.Kind.Cloudy -> (if (night) listOf(Color(0xFF18202E), Color(0xFF2A3548), Color(0xFF445068)) else listOf(Color(0xFF3E5270), Color(0xFF5E7491), Color(0xFF8DA2BC))) to .55f
            NjWeather.Kind.Partly -> base to 0f
            NjWeather.Kind.Clear -> (if (night) base else listOf(Color(0xFF1569C7), Color(0xFF3B8EE0), Color(0xFF7CC0F4))) to (if (night) 0f else .55f)
            null -> base to 0f
        }
    if (amount == 0f) return base
    return base.mapIndexed { i, c -> lerp(c, target[i], amount) }
}

/** Feiner Schein passend zum Wetter: Gold bei Sonne, kühles Licht bei Regen/Schnee, Mondlicht nachts. */
@Composable
private fun NjSkyGlow(kind: NjWeather.Kind?, night: Boolean, modifier: Modifier) {
    val glow =
        when {
            night -> Color(0x33BFD4FF)
            kind == null || kind == NjWeather.Kind.Clear || kind == NjWeather.Kind.Partly -> Color(0x55F2C66D)
            kind == NjWeather.Kind.Snow -> Color(0x40FFFFFF)
            else -> Color(0x26BFDBFF)
        }
    Canvas(modifier) {
        val rtl = layoutDirection == LayoutDirection.Rtl
        val c = Offset(if (rtl) size.width * 0.12f else size.width * 0.88f, size.height * 0.38f)
        val r = size.width * 0.55f
        drawCircle(Brush.radialGradient(listOf(glow, Color.Transparent), c, r), r, c)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NjSkyChip(
    text: String,
    primary: Boolean = false,
    warn: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    val bg =
        when {
            primary -> Brush.linearGradient(listOf(Color(0xFFF8DC98), Color(0xFFF2C66D)))
            warn -> Brush.linearGradient(listOf(Color(0xFFFF8FA8).copy(alpha = .35f), Color(0xFFE0426B).copy(alpha = .35f)))
            else -> Brush.linearGradient(listOf(Color.White.copy(alpha = .18f), Color.White.copy(alpha = .12f)))
        }
    Text(
        text,
        color = if (primary) GlassPalette.Navy else Color.White,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier =
            Modifier.clip(shape).background(bg).border(1.dp, Color.White.copy(alpha = if (primary) 0f else .22f), shape)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

/** Funkelnde Sterne über die ganze Karte (nur nachts, klar). */
@Composable
private fun NjStars(live: Boolean, modifier: Modifier) {
    val twinkle =
        if (live) {
            val t = rememberInfiniteTransition(label = "stars")
            t.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(4000, easing = LinearEasing)), label = "tw").value
        } else 1f
    Canvas(modifier) {
        val stars = listOf(.06f to .62f, .14f to .35f, .30f to .12f, .38f to .55f, .48f to .25f, .58f to .70f, .66f to .14f, .74f to .45f, .52f to .82f, .22f to .80f, .44f to .08f, .34f to .38f)
        stars.forEachIndexed { i, (x, y) ->
            val a = 0.25f + 0.45f * ((sin(twinkle + i * 1.7f) + 1f) / 2f)
            drawCircle(Color.White.copy(alpha = a), radius = if (i % 3 == 0) 1.8.dp.toPx() else 1.2.dp.toPx(), center = Offset(size.width * x, size.height * y))
        }
    }
}

/**
 * Wetterbild im eigenen kleinen Feld (nie über dem Text): Sonne/Mond, Wolken, Regentropfen, Schneeflocken, Blitz, Nebel.
 */
@Composable
private fun NjWxArt(phase: NjSkyPhase, kind: NjWeather.Kind?, night: Boolean, live: Boolean, modifier: Modifier) {
    if (!live) {
        // ruhiges Standbild (nach den ersten Sekunden, bei „Animationen aus“ und im Energiesparmodus)
        NjWxArtFrame(phase, kind, night, .5f, .5f, .35f, .35f, .5f, 0f, modifier)
        return
    }
    val t = rememberInfiniteTransition(label = "wx")
    val pulse by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2600), RepeatMode.Reverse), label = "pulse")
    val drift by t.animateFloat(0f, 1f, infiniteRepeatable(tween(9000), RepeatMode.Reverse), label = "drift")
    val fall by t.animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "fall")
    val slow by t.animateFloat(0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "slow")
    val flash by t.animateFloat(0f, 1f, infiniteRepeatable(tween(5200, easing = LinearEasing)), label = "flash")
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(24000, easing = LinearEasing)), label = "spin")
    NjWxArtFrame(phase, kind, night, pulse, drift, fall, slow, flash, spin, modifier)
}

@Composable
private fun NjWxArtFrame(
    phase: NjSkyPhase, kind: NjWeather.Kind?, night: Boolean,
    pulse: Float, drift: Float, fall: Float, slow: Float, flash: Float, spin: Float, modifier: Modifier,
) {
    Canvas(modifier) {
        // 4.9.2: Zeichnung ist für 50 dp Höhe gebaut – größere/kleinere Felder werden mitskaliert (Wolken liefen über)
        val k = size.height / 50.dp.toPx()
        scale(k, k, Offset.Zero) {
        val w = size.width / k
        val h = size.height / k
        val showSun = kind == null || kind == NjWeather.Kind.Clear || kind == NjWeather.Kind.Partly
        val r = h * 0.30f
        val c = if (kind == NjWeather.Kind.Partly) Offset(w * 0.36f, h * 0.38f + pulse * 2f) else Offset(w * 0.5f, h * 0.48f + pulse * 2f)
        if (showSun) {
            if (night) {
                drawCircle(Brush.radialGradient(listOf(Color(0x55FFF3C4), Color.Transparent), c, r * 2.4f), r * 2.4f, c)
                drawCircle(Color(0xFFFFF3C4), r, c)
                drawCircle(NjSkyPhase.Night.c2, r * 0.86f, c + Offset(r * 0.45f, -r * 0.25f))
            } else {
                val glow = r * (2.0f + 0.4f * pulse)
                drawCircle(Brush.radialGradient(listOf(Color(0x99FFE7A0), Color.Transparent), c, glow), glow, c)
                // 4.9.0: langsam drehende Strahlen
                for (i in 0 until 8) {
                    val a = Math.toRadians((spin + i * 45f).toDouble())
                    val s1 = r * 1.35f
                    val s2 = r * (1.75f + 0.12f * pulse)
                    drawLine(
                        Color(0xCCFFE7A0),
                        c + Offset((kotlin.math.cos(a) * s1).toFloat(), (sin(a) * s1).toFloat()),
                        c + Offset((kotlin.math.cos(a) * s2).toFloat(), (sin(a) * s2).toFloat()),
                        strokeWidth = 2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    )
                }
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF6D6), Color(0xFFF2C66D)), c, r), r, c)
            }
        }
        fun cloud(cx: Float, cy: Float, s: Float, color: Color) {
            drawCircle(color, 9.dp.toPx() * s, Offset(cx - 12.dp.toPx() * s, cy + 2.dp.toPx() * s))
            drawCircle(color, 13.dp.toPx() * s, Offset(cx, cy - 3.dp.toPx() * s))
            drawCircle(color, 9.dp.toPx() * s, Offset(cx + 13.dp.toPx() * s, cy + 2.dp.toPx() * s))
            drawRoundRect(color, Offset(cx - 21.dp.toPx() * s, cy), androidx.compose.ui.geometry.Size(42.dp.toPx() * s, 11.dp.toPx() * s), androidx.compose.ui.geometry.CornerRadius(6.dp.toPx() * s))
        }
        val dx = (drift - .5f) * 8.dp.toPx()
        when (kind) {
            null, NjWeather.Kind.Clear -> Unit
            NjWeather.Kind.Partly -> cloud(w * 0.58f + dx, h * 0.62f, 1f, Color.White.copy(alpha = .92f))
            NjWeather.Kind.Fog -> {
                cloud(w * 0.5f + dx, h * 0.36f, 1f, Color.White.copy(alpha = .55f))
                for (i in 0..2) {
                    val y = h * (0.66f + i * 0.12f)
                    val off = (sin((slow * 2 * PI + i).toFloat()) * 5.dp.toPx())
                    drawRoundRect(Color.White.copy(alpha = .45f - i * .1f), Offset(w * 0.18f + off, y), androidx.compose.ui.geometry.Size(w * 0.64f, 3.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))
                }
            }
            else -> {
                val dark = kind == NjWeather.Kind.Storm || kind == NjWeather.Kind.Rain
                if (kind == NjWeather.Kind.Cloudy) cloud(w * 0.32f - dx, h * 0.34f, .75f, Color.White.copy(alpha = .55f))
                cloud(w * 0.52f + dx, h * 0.38f, 1.1f, if (dark) Color(0xFFDCE3EE) else Color.White.copy(alpha = .9f))
                when (kind) {
                    NjWeather.Kind.Drizzle, NjWeather.Kind.Rain, NjWeather.Kind.Storm -> {
                        val n = if (kind == NjWeather.Kind.Drizzle) 4 else 6
                        for (i in 0 until n) {
                            val x = w * (0.30f + i * (0.42f / (n - 1)))
                            val p = (fall + i * 0.37f) % 1f
                            val y = h * 0.58f + p * h * 0.40f
                            drawLine(Color(0xFFCFE3FF).copy(alpha = 1f - p), Offset(x, y), Offset(x - 2.dp.toPx(), y + 6.dp.toPx()), strokeWidth = 1.6.dp.toPx())
                        }
                        if (kind == NjWeather.Kind.Storm && flash in 0.0f..0.06f) {
                            val bx = w * 0.55f
                            val by = h * 0.55f
                            val path = androidx.compose.ui.graphics.Path().apply {
                                moveTo(bx, by); lineTo(bx - 6.dp.toPx(), by + 10.dp.toPx()); lineTo(bx, by + 10.dp.toPx()); lineTo(bx - 5.dp.toPx(), by + 20.dp.toPx())
                            }
                            drawPath(path, Color(0xFFFFE27A), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
                        }
                    }
                    NjWeather.Kind.Snow -> for (i in 0 until 6) {
                        val p = (slow + i * 0.29f) % 1f
                        val x = w * (0.28f + (i % 3) * 0.22f) + sin((p * 2 * PI + i).toFloat()) * 3.dp.toPx()
                        drawCircle(Color.White.copy(alpha = 1f - p * .7f), 2.dp.toPx(), Offset(x, h * 0.6f + p * h * 0.38f))
                    }
                    else -> Unit
                }
            }
        }
        }
    }
}

/** Antippen des Wetters: die nächsten Stunden, Höchst-/Tiefstwert, Quelle, ausblenden. */
@Composable
private fun NjWxDialog(w: NjWeather.Wx, onDismiss: () -> Unit, onHide: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${NjWeather.emoji(w.code, w.day)}  ${w.temp}° · ${stringResource(w.kind.label)}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (w.city.isNotBlank()) Text("📍 ${w.city}", fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.nj_wx_minmax, w.max, w.min))
                if (w.hours.isNotEmpty())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        w.hours.forEach { h ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("%02d".format(h.hour), fontSize = 12.sp)
                                Text(NjWeather.emoji(h.code, h.day), fontSize = 20.sp)
                                Text("${h.temp}°", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                Text(stringResource(R.string.nj_wx_source), fontSize = 11.sp)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
        dismissButton = { TextButton(onClick = onHide) { Text(stringResource(R.string.nj_wx_hide)) } },
    )
}

/** 4.6.0: Abkürzungen der Startseite selbst wählen (lange drücken oder „تخصيص“). */
object NjShortcutPrefs {
    private const val KEY = "nj_home_shortcuts"
    val ALL = listOf("status", "stories", "ig", "match", "studio", "music", "vault", "fav", "clean", "storage")
    val DEFAULT = listOf("status", "stories", "studio", "vault")

    fun parse(raw: String): List<String> = raw.split(',').map { it.trim() }.filter { it in ALL }.distinct().take(4).ifEmpty { DEFAULT }

    fun ids(): List<String> = parse(runCatching { KEY.getString("") }.getOrDefault(""))

    fun set(ids: List<String>) = runCatching { KEY.updateString(ids.filter { it in ALL }.take(4).joinToString(",")) }
}

@Composable
fun njShortcutPool(onOpenRoute: (String) -> Unit, openStudio: () -> Unit): Map<String, NjSmartTile> {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    return remember {
        linkedMapOf(
            "status" to NjSmartTile(Icons.Outlined.ChatBubbleOutline, GlassTint.Green, R.string.nj_tab_status, R.string.nj_tile_status_sub) { onOpenRoute(Route.NJ_STATUS) },
            "stories" to NjSmartTile(Icons.Outlined.MenuBook, GlassTint.Violet, R.string.nj_tile_stories, R.string.nj_tile_stories_sub) { NjFbStoriesActivity.open(context) },
            "ig" to NjSmartTile(Icons.Outlined.PhotoCamera, GlassTint.Rose, R.string.nj_ig_title, R.string.nj_tools_ig_sub) { NjFbStoriesActivity.open(context, instagram = true) },
            "match" to NjSmartTile(Icons.Outlined.AutoAwesome, GlassTint.Violet, R.string.nj_tile_match, R.string.nj_tile_match_sub) {
                njMatchFromClipboard(runCatching { clipboard.getText()?.text }.getOrNull(), { NjBus.sharedUrl.value = it }, context)
            },
            "studio" to NjSmartTile(Icons.Outlined.MovieFilter, GlassTint.Gold, R.string.nj_tile_studio, R.string.nj_tile_studio_sub) { openStudio() },
            "music" to NjSmartTile(Icons.Outlined.LibraryMusic, GlassTint.Teal, R.string.nj_tile_music, R.string.nj_tile_music_sub) { onOpenRoute(Route.NJ_LIBRARY) },
            "vault" to NjSmartTile(Icons.Outlined.Lock, GlassTint.Navy, R.string.nj_vault_short, R.string.nj_tile_vault_sub) { onOpenRoute(Route.NJ_VAULT) },
            "fav" to NjSmartTile(Icons.Outlined.Star, GlassTint.Gold, R.string.nj_tab_favorites, R.string.nj_tools_fav_sub) { onOpenRoute(Route.NJ_FAVORITES) },
            "clean" to NjSmartTile(Icons.Outlined.CleaningServices, GlassTint.Green, R.string.nj_clean, R.string.nj_tools_clean_sub) { onOpenRoute(Route.NJ_CLEAN) },
            "storage" to NjSmartTile(Icons.Outlined.Storage, GlassTint.Slate, R.string.nj_storage, R.string.nj_tools_storage_sub) { onOpenRoute(Route.NJ_STORAGE) },
        )
    }
}

@Composable
fun NjShortcutPicker(pool: Map<String, NjSmartTile>, onDismiss: () -> Unit, onSaved: (List<String>) -> Unit) {
    var picked by remember { mutableStateOf(NjShortcutPrefs.ids()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.nj_shortcuts_pick)) },
        text = {
            Column {
                Text(stringResource(R.string.nj_shortcuts_pick_desc), fontSize = 13.sp)
                pool.forEach { (id, tile) ->
                    val on = id in picked
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                            picked = if (on) picked - id else if (picked.size < 4) picked + id else picked
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = on, onCheckedChange = null, enabled = on || picked.size < 4)
                        Text(stringResource(tile.title), fontSize = 15.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = picked.isNotEmpty(), onClick = { NjShortcutPrefs.set(picked); onSaved(picked) }) { Text(stringResource(R.string.nj_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** „7:30“ aus Minuten seit Mitternacht. */
fun njAlertTime(m: Int) = "%d:%02d".format(m / 60, m % 60)

/** Kleine Zahl-Pille in der schmalen Himmelsleiste (laufend / fehlgeschlagen). */
@Composable
private fun NjMiniPill(text: String, color: Color, onClick: () -> Unit) {
    Text(
        text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = .85f)).clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}
