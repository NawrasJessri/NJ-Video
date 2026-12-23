package com.junkfood.seal.ui.page.nj

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.junkfood.seal.R
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassRow
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.FileUtil.getFileProvider
import kotlinx.coroutines.launch

// ───────────────────────── 1) Text des Beitrags (Entwurf „ب“) ─────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NjCaptionSheet(path: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val cap = remember(path) { NjCaption.get(context, path) }
    if (cap == null) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }
    GlassSheet(onDismiss) { NjCaptionContent(path, cap) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun androidx.compose.foundation.layout.ColumnScope.NjCaptionContent(path: String, cap: NjCaption.Cap) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    var auto by remember { mutableStateOf(NjCaption.autoCopy()) }
    run {
        Text("📝 " + stringResource(R.string.nj_cap_title), color = c.ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        val who = NjCaption.who(cap)
        if (who.isNotBlank() || cap.site.isNotBlank())
            Text(
                listOf(who.takeIf { it.isNotBlank() }?.let { stringResource(R.string.nj_cap_from, it) }, cap.site.takeIf { it.isNotBlank() })
                    .filterNotNull()
                    .joinToString(" · "),
                color = c.inkSoft,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 0.dp),
            )
        val body = NjCaption.body(cap)
        if (body.isNotBlank())
            Text(body, color = c.ink, fontSize = 15.sp, lineHeight = 24.sp, maxLines = 12, overflow = TextOverflow.Ellipsis)
        if (cap.tags.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                cap.tags.forEach { t ->
                    Text(
                        t,
                        color = if (c.isDark) GlassPalette.Gold else Color(0xFF8A5D12),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier =
                            Modifier.clip(RoundedCornerShape(12.dp))
                                .background(GlassPalette.Gold.copy(alpha = .22f))
                                .clickable {
                                    NjCaption.copy(context, t, toast = false)
                                    com.junkfood.seal.util.ToastUtil.makeToast(context.getString(R.string.nj_cap_tag_copied, t))
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Text(stringResource(R.string.nj_cap_tap_tag), color = c.inkSoft, fontSize = 12.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CapButton(stringResource(R.string.nj_cap_all), true, Modifier.weight(1f)) { NjCaption.copy(context, NjCaption.all(cap)) }
            if (body.isNotBlank() && cap.tags.isNotEmpty()) {
                CapButton(stringResource(R.string.nj_cap_text_only), false, Modifier.weight(1f)) { NjCaption.copy(context, body) }
                CapButton(stringResource(R.string.nj_cap_tags_only), false, Modifier.weight(1f)) { NjCaption.copy(context, cap.tags.joinToString(" ")) }
            }
        }
        CapButton(stringResource(R.string.nj_cap_repost), false, Modifier.fillMaxWidth()) {
            val credit = if (who.isNotBlank()) "\n\n" + context.getString(R.string.nj_cap_credit, who) else ""
            val text = NjCaption.all(cap) + credit
            NjCaption.copy(context, text, toast = false)
            runCatching {
                val uri =
                    if (path.startsWith("content://")) android.net.Uri.parse(path)
                    else androidx.core.content.FileProvider.getUriForFile(context, context.getFileProvider(), java.io.File(path))
                val send =
                    Intent(Intent.ACTION_SEND)
                        .setType(if (isAudioFile(path)) "audio/*" else "video/*")
                        .putExtra(Intent.EXTRA_STREAM, uri)
                        .putExtra(Intent.EXTRA_TEXT, text)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                context.startActivity(Intent.createChooser(send, context.getString(R.string.share)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        GlassRow(
            Icons.Outlined.Bolt,
            GlassTint.Gold,
            stringResource(R.string.nj_cap_auto),
            checked = auto,
            onClick = {
                auto = !auto
                NjCaption.setAutoCopy(auto)
            },
        )
    }
}

@Composable
private fun CapButton(label: String, primary: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalGlassColors.current
    Box(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (primary) Brush.linearGradient(listOf(Color(0xFFF8DC98), Color(0xFFF2C66D)))
                else Brush.linearGradient(listOf(c.chip, c.chip))
            )
            .border(1.dp, if (primary) Color.Transparent else c.stroke, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (primary) GlassPalette.Navy else c.ink,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 2,
            textAlign = TextAlign.Center,
        )
    }
}

/** Kleiner Knopf „📝 النص“ auf Karten in ملفاتي. */
@Composable
fun NjCaptionChip(onClick: () -> Unit) {
    val c = LocalGlassColors.current
    Text(
        "📝 " + stringResource(R.string.nj_cap_btn),
        color = c.ink,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(c.chip).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

// ───────────────────────── 2) Browser-Startseite (Entwurf „أ“) ─────────────────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NjBrowserHome(onOpen: (String) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    var query by remember { mutableStateOf("") }
    var custom by remember { mutableStateOf(NjSites.custom(context)) }
    var recent by remember { mutableStateOf(NjSites.recent(context)) }
    var adding by remember { mutableStateOf(false) }
    var customMenu by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🌐 " + stringResource(R.string.nj_browser), color = c.ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            Text("✕", color = c.ink, fontSize = 20.sp, modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(horizontal = 12.dp, vertical = 4.dp))
        }
        GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
            TextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                leadingIcon = { Icon(Icons.Outlined.Search, null, tint = c.inkSoft) },
                placeholder = { Text(stringResource(R.string.nj_browser_search), color = c.inkSoft, fontSize = 15.sp) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { if (query.isNotBlank()) onOpen(NjSites.toUrl(query)) }),
                colors =
                    TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedTextColor = c.ink,
                        unfocusedTextColor = c.ink,
                    ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
            val tiles = NjSites.defaults
            Column(Modifier.padding(vertical = 14.dp, horizontal = 6.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                tiles.chunked(4).forEachIndexed { r, row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { s -> SiteTile(s.name, s.glyph, Color(s.color), Modifier.weight(1f)) { onOpen(s.url) } }
                        if (r == 1) {
                            val cs = custom
                            Box(Modifier.weight(1f)) {
                                if (cs != null)
                                    SiteTile(cs.name, cs.glyph, Color(cs.color), Modifier.fillMaxWidth(), onLong = { customMenu = true }) { onOpen(cs.url) }
                                else SiteTile(stringResource(R.string.nj_browser_add_tile), "+", c.chip, Modifier.fillMaxWidth(), ink = c.ink) { adding = true }
                                androidx.compose.material3.DropdownMenu(expanded = customMenu, onDismissRequest = { customMenu = false }) {
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = { Text(stringResource(R.string.nj_browser_change)) },
                                        onClick = { customMenu = false; adding = true },
                                    )
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = { Text(stringResource(R.string.nj_browser_remove)) },
                                        onClick = {
                                            customMenu = false
                                            NjSites.setCustom(context, null)
                                            custom = null
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (recent.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.nj_browser_recent), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                Text(
                    stringResource(R.string.nj_browser_clear),
                    color = c.inkSoft,
                    fontSize = 13.sp,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { NjSites.clearRecent(context); recent = emptyList() }.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                recent.forEach { u ->
                    Text(
                        NjSites.host(u) + u.substringAfter(NjSites.host(u), "").take(40),
                        color = c.ink,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().clickable { onOpen(u) }.padding(horizontal = 16.dp, vertical = 11.dp),
                    )
                }
            }
        }
        Text("💡 " + stringResource(R.string.nj_browser_tip), color = c.inkSoft, fontSize = 13.sp, lineHeight = 20.sp)
    }

    if (adding) {
        var text by remember { mutableStateOf(custom?.url.orEmpty()) }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text(stringResource(R.string.nj_browser_add_title)) },
            text = {
                TextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    placeholder = { Text("example.com") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val u = NjSites.toUrl(text)
                        if (text.isNotBlank() && !u.contains("duckduckgo.com/?q=")) {
                            NjSites.setCustom(context, u)
                            custom = NjSites.custom(context)
                        }
                        adding = false
                    }
                ) { Text(stringResource(R.string.nj_browser_add)) }
            },
            dismissButton = { TextButton(onClick = { adding = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SiteTile(name: String, glyph: String, color: Color, modifier: Modifier, ink: Color = Color.White, onLong: (() -> Unit)? = null, onClick: () -> Unit) {
    val c = LocalGlassColors.current
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).combinedClickable(onClick = onClick, onLongClick = onLong).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.size(54.dp).clip(RoundedCornerShape(18.dp)).background(color), contentAlignment = Alignment.Center) {
            Text(glyph, color = ink, fontSize = 24.sp, fontWeight = FontWeight.Black)
        }
        Text(name, color = c.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

// ───────────────────────── 3) Player: Stille · Sperre · Werbung (Entwurf „أ“) ─────────────────────────

/** Zwei Chips „⚡ تخطّي الصمت“ und „🔒 قفل“ unter dem Video. */
@Composable
fun NjPlayChips(silence: Boolean, onSilence: () -> Unit, onLock: () -> Unit) {
    val c = LocalGlassColors.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PlayChip("⚡", stringResource(R.string.nj_skip_silence_short), silence, Modifier.weight(1f), onSilence)
        PlayChip("🔒", stringResource(R.string.nj_tlock_short), false, Modifier.weight(1f), onLock)
    }
}

@Composable
private fun PlayChip(emoji: String, label: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalGlassColors.current
    Row(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (on) GlassPalette.Gold else c.chip)
            .border(1.dp, if (on) GlassPalette.Gold else c.stroke, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(emoji, fontSize = 16.sp)
        Spacer(Modifier.width(6.dp))
        Text(label, color = if (on) GlassPalette.Navy else c.ink, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, textAlign = TextAlign.Center, lineHeight = 18.sp)
    }
}

/** Karte mit den drei Schaltern. */
@Composable
fun NjPlayToolsCard(
    silence: Boolean,
    onSilence: () -> Unit,
    sponsor: Boolean,
    sponsorCount: Int,
    youtube: Boolean,
    onSponsor: () -> Unit,
    onLock: () -> Unit,
) {
    GlassCard(Modifier.fillMaxWidth()) {
        GlassRow(Icons.Outlined.Bolt, GlassTint.Gold, stringResource(R.string.nj_skip_silence), subtitle = stringResource(R.string.nj_skip_silence_desc), checked = silence, onClick = onSilence)
        if (youtube)
            GlassRow(
                Icons.Outlined.SkipNext,
                GlassTint.Green,
                stringResource(R.string.nj_sb_auto),
                subtitle = if (sponsorCount > 0) stringResource(R.string.nj_sb_found, sponsorCount) else stringResource(R.string.nj_sb_desc),
                checked = sponsor,
                onClick = onSponsor,
            )
        GlassRow(Icons.Outlined.Lock, GlassTint.Navy, stringResource(R.string.nj_tlock), subtitle = stringResource(R.string.nj_tlock_desc), checked = false, onClick = onLock)
    }
}

/** Werbeabschnitte als grüne Streifen unter der Zeitleiste (immer links→rechts). */
@Composable
fun NjSponsorMarks(segs: List<NjSponsor.Seg>, duration: Long, modifier: Modifier = Modifier) {
    if (segs.isEmpty() || duration <= 0) return
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Canvas(modifier.fillMaxWidth().height(4.dp).padding(horizontal = 10.dp)) {
            segs.forEach { s ->
                val x0 = size.width * (s.start.toFloat() / duration).coerceIn(0f, 1f)
                val x1 = size.width * (s.end.toFloat() / duration).coerceIn(0f, 1f)
                drawRoundRect(Color(0xFF38D39F), Offset(x0, 0f), Size((x1 - x0).coerceAtLeast(3f), size.height), CornerRadius(3f, 3f))
            }
        }
    }
}

/** Hinweis über dem Video: übersprungen (mit „تراجع“) oder Knopf zum Überspringen (wenn automatisch aus). */
@Composable
fun NjSponsorPill(text: String, action: String, onAction: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xE60B1526)).clickable(onClick = onAction).padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        if (action.isNotEmpty()) {
            Text(" · ", color = Color.White.copy(alpha = .6f), fontSize = 13.sp)
            Text(action, color = GlassPalette.Gold, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        }
    }
}

/**
 * Touch-Sperre: nur Video + Schloss. Entsperren = Schloss 2 s gedrückt halten (goldener Ring füllt sich),
 * damit Kinder es nicht aus Versehen öffnen. Zurück-Taste ist gesperrt.
 */
@Composable
fun NjTouchLock(player: Player, onUnlock: () -> Unit) {
    BackHandler { /* gesperrt */ }
    val ring = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    Box(
        Modifier.fillMaxSize().background(Color(0xFF05080F)).pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center,
    ) {
        NjVideoSurface(player, Modifier.fillMaxWidth().aspectRatio(16f / 9f), gestures = false)
        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 60.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier.size(88.dp).pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            val job = scope.launch {
                                ring.animateTo(1f, tween(((1f - ring.value) * 2000).toInt().coerceAtLeast(1), easing = LinearEasing))
                                onUnlock()
                            }
                            tryAwaitRelease()
                            if (ring.value < 1f) {
                                job.cancel()
                                scope.launch { ring.animateTo(0f, tween(250)) }
                            }
                        }
                    )
                },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(Color.White.copy(alpha = .15f), style = Stroke(8f))
                    drawArc(GlassPalette.Gold, -90f, 360f * ring.value, false, style = Stroke(8f, cap = StrokeCap.Round))
                }
                Text("🔒", fontSize = 34.sp)
            }
            Text(stringResource(R.string.nj_lock_on), color = Color.White.copy(alpha = .9f), fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.nj_lock_hold), color = Color.White.copy(alpha = .6f), fontSize = 13.sp, textAlign = TextAlign.Center)
        }
    }
}
