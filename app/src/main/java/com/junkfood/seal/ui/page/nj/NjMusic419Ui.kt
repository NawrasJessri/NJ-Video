package com.junkfood.seal.ui.page.nj

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassPrimaryButton
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.ToastUtil
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Für Vorschau-Tests: Inhalt ohne Blatt zeigen. */
@Composable
private fun SheetOrColumn(preview: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    if (preview) Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    else GlassSheet(onDismiss = onDismiss, content = content)
}

@Composable
private fun TagField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    TextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
        modifier = modifier.fillMaxWidth(),
    )
}

/**
 * 4.19.0 „تعديل معلومات الأغنية“ (Entwurf „أ“): Name, Künstler, Album, Cover + automatischer Vorschlag.
 * @param preview (Titel, Künstler, Album, Vorschlag) für Vorschau-Tests
 */
@Composable
fun NjTagSheet(
    path: String,
    fallbackTitle: String,
    fallbackArtist: String,
    cover: Bitmap?,
    onDismiss: () -> Unit,
    preview: List<String>? = null,
) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf(preview?.getOrNull(0) ?: fallbackTitle) }
    var artist by remember { mutableStateOf(preview?.getOrNull(1) ?: fallbackArtist) }
    var album by remember { mutableStateOf(preview?.getOrNull(2).orEmpty()) }
    var suggestion by remember { mutableStateOf(preview?.getOrNull(3)?.let { it.substringAfter(" · ", "") to it.substringBefore(" · ") }) }
    var newCover by remember { mutableStateOf<File?>(null) }
    var newBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var saving by remember { mutableStateOf(false) }
    var loadedCover by remember { mutableStateOf(cover) }
    LaunchedEffect(path) {
        if (preview != null) return@LaunchedEffect
        if (loadedCover == null) loadedCover = withContext(Dispatchers.IO) { runCatching { NjTrackMeta.read(context, path).cover }.getOrNull() }
        val t = withContext(Dispatchers.IO) { NjTags.read(context, path) }
        if (t.title.isNotBlank()) title = t.title
        if (t.artist.isNotBlank()) artist = t.artist
        album = t.album
        val raw = withContext(Dispatchers.IO) { runCatching { DatabaseUtil.getHistoryList().firstOrNull { it.videoPath == path } }.getOrNull() }
        if (raw != null) {
            val (a, s) = NjSongText.split(raw.videoTitle, raw.videoAuthor)
            if (s.isNotBlank() && (NjSongText.norm(s) != NjSongText.norm(title) || (a.isNotBlank() && NjSongText.norm(a) != NjSongText.norm(artist)))) suggestion = a to s
        }
    }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            uri ?: return@rememberLauncherForActivityResult
            scope.launch {
                val f = withContext(Dispatchers.IO) { NjTags.coverFromUri(context, uri) }
                if (f != null) {
                    newCover = f
                    newBitmap = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(f.absolutePath) }
                }
            }
        }
    SheetOrColumn(preview != null, onDismiss) {
        SheetHeader(Icons.Outlined.Edit, GlassTint.Gold, stringResource(R.string.nj_tag_title), stringResource(R.string.nj_tag_sub))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(76.dp).clip(RoundedCornerShape(18.dp)).background(c.chip).clickable(enabled = !saving) {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            ) {
                val bmp = newBitmap ?: loadedCover
                if (bmp != null) Image(bmp.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else Text("🎵", fontSize = 30.sp, modifier = Modifier.align(Alignment.Center))
                Text(
                    "📷",
                    fontSize = 14.sp,
                    modifier = Modifier.align(Alignment.BottomStart).padding(4.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(.45f)).padding(3.dp),
                )
            }
            TagField(stringResource(R.string.nj_tag_song), title, { title = it }, Modifier.weight(1f))
        }
        TagField(stringResource(R.string.nj_tag_artist), artist, { artist = it })
        TagField(stringResource(R.string.nj_tag_album), album, { album = it })
        suggestion?.let { (a, s) ->
            val nice = if (a.isNotBlank()) "$s – $a" else s
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(GlassPalette.Gold.copy(alpha = .14f))
                    .border(1.dp, GlassPalette.Gold.copy(alpha = .5f), RoundedCornerShape(18.dp)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("✨ " + stringResource(R.string.nj_tag_suggest), color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                Text(stringResource(R.string.nj_tag_suggest_found, nice), color = c.inkSoft, fontSize = 13.sp)
                Text(
                    stringResource(R.string.nj_tag_use),
                    color = GlassPalette.Navy,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(GlassPalette.Gold).clickable {
                        title = s
                        if (a.isNotBlank()) artist = a
                        suggestion = null
                    }.padding(horizontal = 14.dp, vertical = 5.dp),
                )
            }
        }
        if (saving) GlassProgressBar(-1f, Modifier.fillMaxWidth())
        GlassPrimaryButton(stringResource(R.string.nj_tag_save), Modifier.fillMaxWidth(), tint = GlassTint.Gold) {
            if (saving || title.isBlank()) return@GlassPrimaryButton
            saving = true
            scope.launch {
                val ok = NjTags.save(context, path, NjTags.Tags(title, artist, album), newCover)
                ToastUtil.makeToast(context.getString(if (ok) R.string.nj_tag_saved else R.string.nj_tag_failed))
                saving = false
                onDismiss()
            }
        }
    }
}

/** 4.19.0 „ترتيب أسماء الأغاني“ (Entwurf „ج“): alle unordentlichen Namen auf einmal ordnen. */
@Composable
fun NjTidySheet(onDismiss: () -> Unit, onEdit: (NjTags.Messy) -> Unit, preview: List<NjTags.Messy>? = null) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val scope = rememberCoroutineScope()
    var reload by remember { mutableIntStateOf(0) }
    val list by produceState<List<NjTags.Messy>?>(preview, reload) { if (preview == null) value = NjTags.findMessy() }
    var working by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    SheetOrColumn(preview != null, onDismiss) {
        val items = list
        SheetHeader(
            Icons.Outlined.CleaningServices,
            GlassTint.Gold,
            stringResource(R.string.nj_tidy_title),
            when {
                items == null -> null
                items.isEmpty() -> stringResource(R.string.nj_tidy_none)
                else -> stringResource(R.string.nj_tidy_sub, items.size)
            },
        )
        if (items == null) NjSkeletonRows(3)
        items?.take(30)?.forEach { m ->
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.chip).clickable(enabled = working == null) { onEdit(m) }.padding(horizontal = 14.dp, vertical = 9.dp)
            ) {
                Text(m.raw, color = c.inkSoft, fontSize = 11.5.sp, textDecoration = TextDecoration.LineThrough, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "✓ " + m.title + if (m.artist.isNotBlank()) " · " + m.artist else "",
                    color = c.ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (items != null && items.size > 30) Text("+ ${items.size - 30}", color = c.inkSoft, fontSize = 13.sp)
        if (!items.isNullOrEmpty()) {
            Text(stringResource(R.string.nj_tidy_hint), color = c.inkSoft, fontSize = 12.5.sp)
            working?.let { (a, b) ->
                Text(stringResource(R.string.nj_tidy_working, a, b), color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                GlassProgressBar(a / b.toFloat(), Modifier.fillMaxWidth())
            }
            GlassPrimaryButton(stringResource(R.string.nj_tidy_all, items.size), Modifier.fillMaxWidth(), tint = GlassTint.Gold) {
                if (working != null) return@GlassPrimaryButton
                scope.launch {
                    var n = 0
                    items.forEachIndexed { i, m ->
                        working = i + 1 to items.size
                        val album = withContext(Dispatchers.IO) { NjTags.read(context, m.path).album }
                        NjTags.save(context, m.path, NjTags.Tags(m.title, m.artist, album), null)
                        n++
                    }
                    working = null
                    ToastUtil.makeToast(context.getString(R.string.nj_tidy_done, n))
                    reload++
                }
            }
        }
    }
}

/** Kleiner Einstieg in „قوائمي“ – nur sichtbar, wenn es unordentliche Namen gibt. */
@Composable
fun NjTidyChip(count: Int, onClick: () -> Unit) {
    val c = LocalGlassColors.current
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(GlassPalette.Gold.copy(alpha = .16f))
            .border(1.dp, GlassPalette.Gold.copy(alpha = .55f), RoundedCornerShape(50)).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("🧹 " + stringResource(R.string.nj_tidy_title), color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text("  $count", color = c.inkSoft, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
    }
}

/** 4.19.0 (Entwurf „أ“): graue Marken der übersprungenen Abschnitte über der Zeitleiste (immer links→rechts). */
@Composable
fun NjSkipMarks(segs: List<NjSponsor.Seg>, duration: Long, modifier: Modifier = Modifier) {
    if (segs.isEmpty() || duration <= 0) return
    BoxWithConstraints(modifier.fillMaxWidth().height(6.dp)) {
        val w = maxWidth
        segs.forEach { s ->
            val a = (s.start.toFloat() / duration).coerceIn(0f, 1f)
            val b = (s.end.toFloat() / duration).coerceIn(0f, 1f)
            Box(Modifier.offset(x = w * a).width((w * (b - a)).coerceAtLeast(3.dp)).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(Color(0xD9A0A0AA)))
        }
    }
}

/** Hinweis „⏭ تخطّينا مقدمة الكليب (0:34) · تراجع“ – verschwindet nach 5 s. */
@Composable
fun NjSkipToast(path: String?, duration: Long, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val s by NjMusicSkip.skipped.collectAsState()
    val cur = s?.takeIf { it.path == path && System.currentTimeMillis() - it.at < 5000 } ?: return
    LaunchedEffect(cur) {
        delay(5000)
        if (NjMusicSkip.skipped.value == cur) NjMusicSkip.skipped.value = null
    }
    val what =
        stringResource(
            when (NjMusicSkip.kind(cur.seg, duration)) {
                NjMusicSkip.Kind.Intro -> R.string.nj_ms_intro
                NjMusicSkip.Kind.Outro -> R.string.nj_ms_outro
                NjMusicSkip.Kind.Part -> R.string.nj_ms_part
            }
        )
    Row(
        modifier.clip(RoundedCornerShape(22.dp)).background(Color(0xE60B1526)).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.nj_ms_skipped, what, "\u2066" + formatTime(cur.seg.end - cur.seg.start) + "\u2069"),
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Text(
            stringResource(R.string.nj_ms_undo),
            color = GlassPalette.Gold,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(start = 8.dp).clip(RoundedCornerShape(50)).clickable { NjMusicSkip.undo(context) }.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

/**
 * 4.19.0 „خلفية متحركة من غلاف الأغنية“ (Entwurf „أ“): das Cover groß und weich gezeichnet hinter allem, langsam zoomend und
 * drehend. Steht still bei Pause und bei reduzierter Bewegung.
 */
@Composable
fun NjCoverBackground(cover: Bitmap?, accent: Color, playing: Boolean, modifier: Modifier = Modifier) {
    val soft = remember(cover) { NjCoverMotion.soft(cover) }
    val reduced = rememberNjReducedMotion()
    val phase = remember { Animatable(0f) }
    val on = NjCoverMotion.enabled()
    LaunchedEffect(playing, reduced, on) {
        while (playing && !reduced && on) phase.animateTo(phase.value + 1f, tween(32_000, easing = LinearEasing))
    }
    Box(modifier.background(Brush.verticalGradient(listOf(accent, Night)))) {
        if (soft != null && on) {
            val t = phase.value * 2f * PI.toFloat()
            Image(
                soft.asImageBitmap(),
                null,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.High,
                modifier =
                    Modifier.fillMaxSize().graphicsLayer {
                        val sc = 1.5f + .12f * sin(t)
                        scaleX = sc
                        scaleY = sc
                        rotationZ = 7f * sin(t * .5f)
                        translationX = size.width * .04f * cos(t)
                        translationY = size.height * .03f * sin(t)
                        alpha = .9f
                    },
            )
        }
        // 4.27.0 (Entwurf 5): Kinolicht – drei Farben aus dem Cover oben, wie im Videoplayer (NjCinema)
        val lights = remember(cover) { cover?.let { NjCinema.colors(it) } }
        val glow by androidx.compose.animation.core.animateFloatAsState(if (playing) 1f else .45f, tween(1200), label = "musicGlow")
        if (lights != null) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                listOf(Triple(.18f, .10f, 0), Triple(.55f, .04f, 1), Triple(.9f, .12f, 2)).forEach { (x, y, i) ->
                    val c = androidx.compose.ui.geometry.Offset(w * x, size.height * y)
                    drawCircle(Brush.radialGradient(listOf(lights[i].copy(.5f * glow), Color.Transparent), c, w * .62f), w * .62f, c)
                }
            }
        }
        // Lesbarkeit: oben leicht, unten kräftig abdunkeln (4.27: unten etwas dunkler für die Tasten)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(.12f), .5f to Color.Black.copy(.34f), .8f to Night.copy(.86f), 1f to Night.copy(.96f))))
    }
}

/** 4.27.0 (Entwurf 5): ruhig atmender Goldschein hinter Play und kleinem Cover, nur beim Abspielen; still bei reduzierter Bewegung. */
@Composable
fun Modifier.njBreathHalo(playing: Boolean, spread: Float = 1.35f): Modifier {
    val reduced = rememberNjReducedMotion()
    val on by androidx.compose.animation.core.animateFloatAsState(if (playing) 1f else 0f, tween(600), label = "haloOn")
    val beat = remember { Animatable(0f) }
    LaunchedEffect(playing, reduced) {
        if (!playing || reduced) { beat.snapTo(.5f); return@LaunchedEffect }
        while (true) { beat.animateTo(1f, tween(1700)); beat.animateTo(0f, tween(1700)) }
    }
    return this.drawBehind {
        if (on <= .01f) return@drawBehind
        val r = size.minDimension / 2f * (spread + .12f * beat.value)
        drawCircle(Brush.radialGradient(listOf(Color(0xFFF2C66D).copy(.55f * on * (.7f + .3f * beat.value)), Color.Transparent), center, r), r, center)
    }
}
