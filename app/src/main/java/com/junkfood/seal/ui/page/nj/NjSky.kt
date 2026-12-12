package com.junkfood.seal.ui.page.nj

import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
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
import kotlinx.coroutines.withContext

/**
 * 4.6.0 Himmelskarte – Entwurf „أ · بطاقة السماء“ (vom Nutzer gewählt): Begrüßung oben auf der Startseite,
 * Farbe nach Tageszeit (Morgenröte, Tag, Abendrot, Nacht) mit bewegter Sonne/Mond, darunter kluge Chips, die nur
 * erscheinen, wenn sie etwas zu sagen haben. Antippen → Wochenrückblick.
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
) {
    var size by remember(text, fontSize) { mutableStateOf(fontSize) }
    Text(
        text,
        color = color,
        fontSize = size,
        fontWeight = fontWeight,
        textAlign = textAlign,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        modifier = modifier,
        onTextLayout = { if (it.hasVisualOverflow && size.value > minSize.value) size = (size.value * 0.9f).sp },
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
) {
    val context = LocalContext.current
    val phase = remember { NjSkyPhase.of() }
    val occasion = remember { NjOccasion.current() }
    var name by remember { mutableStateOf(NjGreeting.name()) }
    var askName by remember { mutableStateOf(false) }
    var week by remember { mutableStateOf(false) }
    val (res, _) = remember { NjGreeting.partOfDay() }
    val hello = stringResource(res) + (if (name.isNotEmpty()) stringResource(R.string.nj_greet_name, name) else "")
    val date = remember { runCatching { SimpleDateFormat("EEEE · d MMMM", Locale.getDefault()).format(Date()) }.getOrDefault("") }
    val active = downloader.njActive()
    val failed = downloader.njFailed()
    val shape = RoundedCornerShape(26.dp)

    Box(
        Modifier.fillMaxWidth().clip(shape)
            .background(Brush.linearGradient(listOf(phase.c1, phase.c2, phase.c3)))
            .border(1.dp, Color.White.copy(alpha = .14f), shape)
            .clickable { week = true }
    ) {
        NjSkyArt(phase, Modifier.matchParentSize())
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NjAvatar(
                    size = 52.dp,
                    modifier = Modifier.border(2.dp, GlassPalette.Gold, CircleShape).clip(CircleShape).clickable { onOpenRoute(Route.NJ_ABOUT) },
                )
                Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f)) {
                    NjAutoText(hello, Color.White, 22.sp, minSize = 14.sp)
                    Text(
                        if (occasion != null) "${occasion.emoji}  ${stringResource(occasion.text)}" else date,
                        color = Color.White.copy(alpha = .88f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.size(64.dp)) // Platz für Sonne/Mond
            }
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
                    NjSkyChip(stringResource(R.string.nj_sky_failed, failed.size), warn = true) {
                        failed.forEach { (task, _) -> runCatching { downloader.restart(task) } }
                        ToastUtil.makeToast(context.getString(R.string.nj_sky_retried, failed.size))
                    }
                if (name.isEmpty()) NjSkyChip(stringResource(R.string.nj_sky_name)) { askName = true }
                NjSkyChip(stringResource(R.string.nj_sky_week)) { week = true }
            }
        }
    }

    if (askName) NjNameDialog(onDismiss = { askName = false }) { name = NjGreeting.name(); askName = false }
    if (week) NjWeekDialog(onDismiss = { week = false }, onYear = { week = false; onOpenRoute(Route.NJ_RECAP) })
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

/** Sonne mit pulsierendem Schein und ziehenden Wolken – nachts Mond mit funkelnden Sternen. */
@Composable
private fun NjSkyArt(phase: NjSkyPhase, modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "sky")
    val pulse by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2600), RepeatMode.Reverse), label = "pulse")
    val drift by t.animateFloat(0f, 1f, infiniteRepeatable(tween(24000, easing = LinearEasing)), label = "drift")
    val twinkle by t.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(4000, easing = LinearEasing)), label = "tw")
    Canvas(modifier) {
        val unit = size.minDimension
        val center = Offset(unit * 0.22f, unit * 0.22f + pulse * 4f)
        val r = 24.dp.toPx()
        if (phase.night) {
            val stars = listOf(.06f to .62f, .14f to .35f, .30f to .12f, .38f to .55f, .48f to .25f, .58f to .70f, .66f to .14f, .74f to .45f, .52f to .82f, .22f to .80f, .44f to .08f, .34f to .38f)
            stars.forEachIndexed { i, (x, y) ->
                val a = 0.35f + 0.55f * ((sin(twinkle + i * 1.7f) + 1f) / 2f)
                drawCircle(Color.White.copy(alpha = a), radius = if (i % 3 == 0) 2.2.dp.toPx() else 1.4.dp.toPx(), center = Offset(size.width * x, size.height * y))
            }
            drawCircle(Brush.radialGradient(listOf(Color(0x55FFF3C4), Color.Transparent), center, r * 2.6f), r * 2.6f, center)
            drawCircle(Color(0xFFFFF3C4), r, center)
            drawCircle(phase.c2, r * 0.86f, center + Offset(r * 0.45f, -r * 0.25f))
        } else {
            val glow = r * (2.4f + 0.5f * pulse)
            drawCircle(Brush.radialGradient(listOf(Color(0x99FFE7A0), Color.Transparent), center, glow), glow, center)
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF6D6), Color(0xFFF2C66D)), center, r), r, center)
            val cloud = Color.White.copy(alpha = if (phase == NjSkyPhase.Day) .22f else .14f)
            listOf(0f to .16f, .5f to .95f).forEach { (off, y) ->
                val x = ((drift + off) % 1f) * (size.width + 160.dp.toPx()) - 80.dp.toPx()
                val cy = size.height * y
                drawCircle(cloud, 18.dp.toPx(), Offset(x, cy))
                drawCircle(cloud, 24.dp.toPx(), Offset(x + 22.dp.toPx(), cy - 8.dp.toPx()))
                drawCircle(cloud, 16.dp.toPx(), Offset(x + 46.dp.toPx(), cy))
            }
        }
    }
}

/** Antippen der Begrüßung: Wochenrückblick (jederzeit, nicht nur freitags). */
@Composable
fun NjWeekDialog(onDismiss: () -> Unit, onYear: () -> Unit) {
    val sum by produceState<NjWeekly.Summary?>(null) {
        value =
            withContext(Dispatchers.IO) {
                val lib = runCatching { NjLibrary.audio() }.getOrDefault(emptyList())
                val times = runCatching { DatabaseUtil.getHistoryList().map { File(it.videoPath).lastModified() } }.getOrDefault(emptyList())
                runCatching { NjWeekly.summarize(NjPlays.all(), lib.associate { it.path to it.title }, times) }.getOrNull()
            }
    }
    val parts = sum?.let { s ->
        buildList {
            if (s.downloads > 0) add(stringResource(R.string.nj_weekly_dl, s.downloads))
            if (s.songs > 0) add(stringResource(R.string.nj_weekly_songs, s.songs))
            if (s.plays > 0) add(stringResource(R.string.nj_weekly_plays, s.plays))
        }
    }.orEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🗓  " + stringResource(R.string.nj_weekly_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (parts.isEmpty()) Text(stringResource(R.string.nj_week_empty))
                else parts.forEach { Text("• $it", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                sum?.top?.let { Text(stringResource(R.string.nj_weekly_top, it), fontSize = 14.sp) }
            }
        },
        confirmButton = { TextButton(onClick = onYear) { Text(stringResource(R.string.nj_week_year)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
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
