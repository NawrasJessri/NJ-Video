package com.junkfood.seal

import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.PreferenceUtil.updateString
import com.junkfood.seal.util.findURLsFromString
import kotlinx.coroutines.launch

/**
 * 4.21.0 (Entwurf „أ+ج“): ein einziges Ziel „NJ Video“ im Teilen-Menü.
 * Ohne Sofort-Modus: Blatt unten (Vorschau, Video · Audio · Status, Schalter „nächstes Mal sofort“).
 * Mit Sofort-Modus: kleine Leiste mit Ring – startet nach 2 s mit der letzten Wahl, „تغيير“ öffnet das Blatt.
 */
object NjSharePrefs {
    private const val INSTANT = "nj_ss_instant"
    private const val LAST = "nj_ss_last"
    private const val USES = "nj_ss_uses"
    private const val PIN_SEEN = "nj_ss_pin_seen"

    fun instant() = runCatching { INSTANT.getBoolean(false) }.getOrDefault(false)

    fun setInstant(on: Boolean) = runCatching { INSTANT.updateBoolean(on) }

    fun last(): String =
        runCatching { LAST.getString(NjPasteActivity.MODE_VIDEO) }.getOrNull()
            ?.takeIf { it in listOf(NjPasteActivity.MODE_VIDEO, NjPasteActivity.MODE_AUDIO, NjPasteActivity.MODE_STATUS) }
            ?: NjPasteActivity.MODE_VIDEO

    fun used(mode: String) = runCatching {
        LAST.updateString(mode)
        USES.updateInt(USES.getInt(0) + 1)
    }

    /** Hinweis „anpinnen“ ab dem zweiten Teilen, bis „فهمت“ (Anpinnen gibt es ab Android 10). */
    fun showPinHint() =
        android.os.Build.VERSION.SDK_INT >= 29 && runCatching { !PIN_SEEN.getBoolean(false) && USES.getInt(0) >= 1 }.getOrDefault(false)

    fun pinSeen() = runCatching { PIN_SEEN.updateBoolean(true) }

    private val ytId = Regex("""(?:v=|youtu\.be/|shorts/|embed/|live/)([A-Za-z0-9_-]{11})""")

    /** Vorschaubild ohne Netzabfrage – nur bei YouTube aus der Video-ID ableitbar. */
    fun thumbFor(url: String): String? = ytId.find(url)?.groupValues?.get(1)?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }

    fun hostOf(url: String): String =
        runCatching { android.net.Uri.parse(url).host.orEmpty().removePrefix("www.").removePrefix("m.") }.getOrDefault("")

    /** Titel aus dem Betreff (YouTube, Instagram …) oder dem Text ohne Link. */
    fun titleOf(text: String, subject: String?, urls: List<String>): String {
        subject?.trim()?.takeIf { it.isNotEmpty() && findURLsFromString(it).isEmpty() }?.let { return it }
        var rest = text
        urls.forEach { rest = rest.replace(it, " ") }
        rest = rest.replace(Regex("\\s+"), " ").trim().trim('-', '·', '|', ':').trim()
        return rest.takeIf { it.length >= 3 } ?: hostOf(urls.firstOrNull().orEmpty())
    }
}

private val SsNavy = Color(0xFF13284A)
private val SsDeep = Color(0xFF0B1526)
private val SsGold = Color(0xFFF2C66D)
private val SsGoldLight = Color(0xFFF8DC98)

class NjShareSheetActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawable(ColorDrawable(0))
        val text = intent?.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        val subject = intent?.getStringExtra(Intent.EXTRA_SUBJECT)
        val urls = findURLsFromString(text)
        when {
            urls.isEmpty() -> {
                Toast.makeText(applicationContext, R.string.nj_widget_no_link, Toast.LENGTH_SHORT).show()
                return close()
            }
            // Spotify/Anghami … → in der App abgleichen
            com.junkfood.seal.ui.page.nj.NjMatch.isMatchLink(urls.first()) -> {
                openInApp(urls)
                return close()
            }
            !PreferenceUtil.isNetworkAvailableForDownload() -> {
                Toast.makeText(applicationContext, R.string.nj_widget_no_wifi, Toast.LENGTH_SHORT).show()
                return close()
            }
        }
        // Direktziel „NJ · فيديو“ / „NJ · صوت“ (4.18.0) → ohne Blatt sofort laden
        val shortcut = if (android.os.Build.VERSION.SDK_INT >= 29) intent?.getStringExtra(Intent.EXTRA_SHORTCUT_ID) else null
        when (shortcut) {
            "nj_ds_video" -> return start(urls, NjPasteActivity.MODE_VIDEO)
            "nj_ds_audio" -> return start(urls, NjPasteActivity.MODE_AUDIO)
        }
        enableEdgeToEdge()
        val quality = com.junkfood.seal.ui.page.nj.NjDataSaver.quality(this).label
        val info =
            NjShareInfo(
                title = if (urls.size > 1) getString(R.string.nj_ss_links, urls.size) else NjSharePrefs.titleOf(text, subject, urls),
                host = NjSharePrefs.hostOf(urls.first()),
                thumb = NjSharePrefs.thumbFor(urls.first()),
                quality = quality,
            )
        setContent {
            com.junkfood.seal.ui.theme.SealTheme(darkTheme = true) {
                NjShareSheetUi(
                    info = info,
                    startInstant = NjSharePrefs.instant(),
                    last = NjSharePrefs.last(),
                    showPin = NjSharePrefs.showPinHint(),
                    onPick = { mode -> start(urls, mode) },
                    // 4.28.0: Beitrag mit Bildern → Auswahl
                    onPhotos =
                        if (urls.size == 1 && com.junkfood.seal.ui.page.nj.NjPostMedia.canPick(urls.first())) {
                            {
                                com.junkfood.seal.ui.page.nj.NjPostPickActivity.open(applicationContext, urls.first())
                                close()
                            }
                        } else null,
                    onAdvanced = {
                        openInApp(urls)
                        close()
                    },
                    onDismiss = { close() },
                )
            }
        }
    }

    private var started = false

    private fun start(urls: List<String>, mode: String) {
        if (started) return
        started = true
        NjSharePrefs.used(mode)
        val ctx = applicationContext
        kotlinx.coroutines.MainScope().launch {
            NjPasteActivity.startDownloads(ctx, urls, mode, shared = true)
            close()
        }
    }

    private fun openInApp(urls: List<String>) {
        startActivity(
            Intent(this, MainActivity::class.java)
                .setAction(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, urls.joinToString("\n"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        )
    }

    private fun close() {
        finish()
        @Suppress("DEPRECATION") overridePendingTransition(0, 0)
    }
}

data class NjShareInfo(val title: String, val host: String, val thumb: String?, val quality: String)

/** Oberfläche des Teilen-Blatts – öffentlich für die Vorschau-Tests (`frozen` = Ring steht still). */
@Composable
fun NjShareSheetUi(
    info: NjShareInfo,
    startInstant: Boolean,
    last: String,
    showPin: Boolean,
    onPick: (String) -> Unit,
    onAdvanced: () -> Unit,
    onDismiss: () -> Unit,
    frozen: Boolean = false,
    onPhotos: (() -> Unit)? = null,
) {
    var pill by remember { mutableStateOf(startInstant) }
    BackHandler { onDismiss() }
    Box(
        Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = if (pill) 0.18f else 0.45f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { if (!pill) onDismiss() },
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedContent(
            targetState = pill,
            transitionSpec = { (fadeIn() + slideInVertically { it / 3 }) togetherWith fadeOut() },
            label = "ss",
        ) { isPill ->
            if (isPill) NjSharePill(info, last, frozen, onPick = onPick, onChange = { pill = false })
            else NjShareSheet(info, last, showPin, onPick, onAdvanced, onPhotos)
        }
    }
}

@Composable
private fun NjSharePill(info: NjShareInfo, mode: String, frozen: Boolean, onPick: (String) -> Unit, onChange: () -> Unit) {
    val progress = remember { Animatable(if (frozen) 0.62f else 0f) }
    LaunchedEffect(Unit) {
        if (frozen) return@LaunchedEffect
        progress.animateTo(1f, tween(2000, easing = LinearEasing))
        onPick(mode)
    }
    Row(
        Modifier.navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .background(Brush.horizontalGradient(listOf(SsNavy, SsDeep)))
            .border(1.dp, SsGold.copy(alpha = 0.45f), RoundedCornerShape(30.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val w = 3.5.dp.toPx()
                val inset = w / 2
                drawArc(SsGold.copy(alpha = 0.2f), 0f, 360f, false, Offset(inset, inset), Size(size.width - w, size.height - w), style = Stroke(w))
                drawArc(SsGold, -90f, 360f * progress.value, false, Offset(inset, inset), Size(size.width - w, size.height - w), style = Stroke(w, cap = StrokeCap.Round))
            }
            Text(modeEmoji(mode), fontSize = 17.sp)
        }
        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Text(
                when (mode) {
                    NjPasteActivity.MODE_AUDIO -> stringResource(R.string.nj_ss_pill_audio)
                    NjPasteActivity.MODE_STATUS -> stringResource(R.string.nj_ss_pill_status)
                    else -> stringResource(R.string.nj_ss_pill_video, info.quality)
                },
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                lineHeight = 18.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(stringResource(R.string.nj_ss_starts), color = SsGoldLight, fontSize = 12.sp, maxLines = 2, lineHeight = 15.sp)
        }
        Text(
            stringResource(R.string.nj_ss_change),
            color = SsDeep,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            maxLines = 1,
            modifier = Modifier.clip(CircleShape).background(SsGold).clickable { onChange() }.padding(horizontal = 11.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun NjShareSheet(info: NjShareInfo, last: String, showPin: Boolean, onPick: (String) -> Unit, onAdvanced: () -> Unit, onPhotos: (() -> Unit)?) {
    var instant by remember { mutableStateOf(NjSharePrefs.instant()) }
    var pin by remember { mutableStateOf(showPin) }
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(Brush.verticalGradient(listOf(SsNavy, SsDeep)))
            .border(BorderStroke(1.dp, SsGold.copy(alpha = 0.25f)), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .heightIn(max = 640.dp)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = 10.dp, bottom = 12.dp)
    ) {
        Box(Modifier.align(Alignment.CenterHorizontally).size(width = 38.dp, height = 4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)))
        Spacer(Modifier.height(14.dp))
        // Vorschau
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(width = 92.dp, height = 52.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center,
            ) {
                Text("▶", color = SsGold, fontSize = 20.sp)
                if (info.thumb != null)
                    coil.compose.AsyncImage(model = info.thumb, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(info.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 20.sp)
                if (info.host.isNotEmpty() && info.host != info.title)
                    Text(info.host, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ModeButton("🎬", stringResource(R.string.nj_ss_video), info.quality, last == NjPasteActivity.MODE_VIDEO) { onPick(NjPasteActivity.MODE_VIDEO) }
            ModeButton("🎵", stringResource(R.string.nj_ss_audio), "MP3", last == NjPasteActivity.MODE_AUDIO) { onPick(NjPasteActivity.MODE_AUDIO) }
            ModeButton("📱", stringResource(R.string.nj_ss_status), stringResource(R.string.nj_ss_status_sub), last == NjPasteActivity.MODE_STATUS) { onPick(NjPasteActivity.MODE_STATUS) }
        }
        if (onPhotos != null) {
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(SsGold.copy(alpha = 0.16f))
                    .border(1.5.dp, SsGold, RoundedCornerShape(20.dp))
                    .clickable { onPhotos() }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("🖼️", fontSize = 24.sp)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(stringResource(R.string.nj_ss_photos), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, lineHeight = 19.sp)
                    Text(stringResource(R.string.nj_ss_photos_sub), color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, lineHeight = 16.sp)
                }
                Text("›", color = SsGold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.06f))
                .clickable { instant = !instant; NjSharePrefs.setInstant(instant) }
                .padding(start = 14.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.nj_ss_instant), color = Color.White, fontSize = 13.5.sp, modifier = Modifier.weight(1f), lineHeight = 18.sp)
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = instant,
                onCheckedChange = { instant = it; NjSharePrefs.setInstant(it) },
                colors = SwitchDefaults.colors(checkedThumbColor = SsDeep, checkedTrackColor = SsGold, uncheckedTrackColor = Color.White.copy(alpha = 0.12f)),
            )
        }
        if (pin) {
            Spacer(Modifier.height(10.dp))
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SsGold.copy(alpha = 0.12f))
                    .border(1.dp, SsGold.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            ) {
                Text(stringResource(R.string.nj_ss_pin), color = SsGoldLight, fontSize = 12.5.sp, lineHeight = 17.sp)
                Text(
                    stringResource(R.string.nj_ss_got_it),
                    color = SsDeep,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    modifier = Modifier.align(Alignment.End).padding(top = 6.dp).clip(CircleShape).background(SsGold).clickable { pin = false; NjSharePrefs.pinSeen() }.padding(horizontal = 14.dp, vertical = 5.dp),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(R.string.nj_ss_more) + " ›",
            color = SsGold,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.CenterHorizontally).clip(CircleShape).clickable { onAdvanced() }.padding(horizontal = 12.dp, vertical = 6.dp),
        )
        Text(
            "NJ Video · " + stringResource(R.string.nj_about_dev) + " · " + stringResource(R.string.nj_name).replace(' ', '\u00A0'),
            color = Color.White.copy(alpha = 0.45f),
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.ModeButton(emoji: String, label: String, sub: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.weight(1f)
            .heightIn(min = 84.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) SsGold.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.07f))
            .border(if (selected) 1.5.dp else 1.dp, if (selected) SsGold else Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(emoji, fontSize = 26.sp)
        Spacer(Modifier.height(4.dp))
        Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, textAlign = TextAlign.Center)
        Text(sub, color = if (selected) SsGoldLight else Color.White.copy(alpha = 0.6f), fontSize = 11.5.sp, maxLines = 1, textAlign = TextAlign.Center)
    }
}

private fun modeEmoji(mode: String) =
    when (mode) {
        NjPasteActivity.MODE_AUDIO -> "🎵"
        NjPasteActivity.MODE_STATUS -> "📱"
        else -> "🎬"
    }
