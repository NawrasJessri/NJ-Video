package com.junkfood.seal.ui.page.nj

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Language
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors

/**
 * 4.20.0 (Entwurf „أ“): Pille oben im Video „🌐 العربية · ترجمة ▾“ → drei Wege: Untertitel, Stimme (NjDub), wie es ist.
 * Die Wahl wird je Sprache gemerkt.
 */
@Composable
fun NjWatchPill(mode: String, modifier: Modifier = Modifier, onPick: (String) -> Unit) {
    val lang = remember { NjWatchLang.appLang() }
    var sheet by remember { mutableStateOf(false) }
    val label = when (mode) { "voice" -> R.string.nj_wl_voice; "off" -> R.string.nj_wl_asis; else -> R.string.nj_wl_sub }
    Text(
        "🌐 " + stringResource(R.string.nj_wl_pill, NjWatchLang.name(lang), stringResource(label)) + " ▾",
        color = Color.White,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = .55f))
            .border(1.dp, GlassPalette.Gold.copy(alpha = .7f), RoundedCornerShape(50))
            .clickable { sheet = true }.padding(horizontal = 12.dp, vertical = 6.dp),
    )
    if (sheet)
        NjWatchSheet(mode, lang, onDismiss = { sheet = false }) { m ->
            sheet = false
            NjWatchLang.setMode(lang, m)
            onPick(m)
        }
}

@Composable
fun NjWatchSheet(mode: String, lang: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val c = LocalGlassColors.current
    GlassSheet(onDismiss) {
        SheetHeader(Icons.Outlined.Translate, GlassTint.Teal, stringResource(R.string.nj_watch_lang) + " · " + NjWatchLang.name(lang))
        listOf(
            Triple("sub", R.string.nj_wl_sub, R.string.nj_wl_sub_desc) to "💬",
            Triple("voice", R.string.nj_wl_voice, R.string.nj_wl_voice_desc) to "🗣️",
            Triple("off", R.string.nj_wl_asis, R.string.nj_wl_asis_desc) to "🎬",
        ).forEach { (t, emoji) ->
            val sel = t.first == mode
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(if (sel) GlassPalette.Gold.copy(alpha = .22f) else c.chip)
                    .border(1.dp, if (sel) GlassPalette.Gold.copy(alpha = .7f) else Color.Transparent, RoundedCornerShape(18.dp))
                    .clickable { onPick(t.first) }.padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(emoji, fontSize = 24.sp)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(t.second), color = c.ink, fontSize = 15.5.sp, fontWeight = FontWeight.ExtraBold)
                    Text(stringResource(t.third), color = c.inkSoft, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
                if (sel) Text("✓", color = GlassPalette.Gold, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        Text("💡 " + stringResource(R.string.nj_wl_remember), color = c.inkSoft, fontSize = 12.5.sp, modifier = Modifier.padding(horizontal = 6.dp))
    }
}

/** 4.20.0 (Entwurf „أ“): „أين زر نسخ الرابط؟“ – App wählen, Mini-Bildschirm mit goldenem Ring, drei Schritte, App öffnen. */
private data class NjCopyApp(val key: String, val name: Int, val step1: Int, val color: Color, val pkg: List<String>, val side: Boolean, val target: Int)

private val copyApps = listOf(
    NjCopyApp("yt", R.string.nj_ch_app_yt, R.string.nj_ch_s1_yt, Color(0xFFFF0033), listOf("com.google.android.youtube"), false, 2),
    NjCopyApp("fb", R.string.nj_ch_app_fb, R.string.nj_ch_s1_fb, Color(0xFF1877F2), listOf("com.facebook.katana", "com.facebook.lite"), false, 2),
    NjCopyApp("ig", R.string.nj_ch_app_ig, R.string.nj_ch_s1_ig, Color(0xFFE1306C), listOf("com.instagram.android"), false, 2),
    NjCopyApp("tt", R.string.nj_ch_app_tt, R.string.nj_ch_s1_tt, Color(0xFF111111), listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"), true, 3),
    NjCopyApp("wa", R.string.nj_ch_app_wa, R.string.nj_ch_s1_wa, Color(0xFF25D366), listOf("com.whatsapp", "com.whatsapp.w4b"), false, -1),
)

@Composable
fun NjCopyHelpButton(modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val c = LocalGlassColors.current
    val dp1 = with(androidx.compose.ui.platform.LocalDensity.current) { 1.dp.toSp() }
    androidx.compose.foundation.layout.Box(
        modifier.size(30.dp).clip(androidx.compose.foundation.shape.CircleShape).background(c.chip).clickable { open = true },
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
    // Größe in dp: der Kreis wächst bei großer Schrift nicht mit, das Zeichen wurde sonst abgeschnitten
    Text(
        "؟".let { if (androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl) it else "?" },
        color = c.inkSoft,
        fontSize = dp1 * 15,
        lineHeight = dp1 * 22,
        fontWeight = FontWeight.ExtraBold,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
    }
    if (open) NjCopyHelpSheet { open = false }
}

@Composable
fun NjCopyHelpSheet(initial: String = "yt", onDismiss: () -> Unit) {
    val c = LocalGlassColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    var key by remember { mutableStateOf(initial) }
    val app = copyApps.first { it.key == key }
    GlassSheet(onDismiss) {
        SheetHeader(androidx.compose.material.icons.Icons.Outlined.Link, GlassTint.Gold, stringResource(R.string.nj_ch_title), stringResource(R.string.nj_ch_sub))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            copyApps.forEach { a ->
                val sel = a.key == key
                Text(
                    stringResource(a.name),
                    color = if (sel) Color.White else c.ink,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(if (sel) a.color else c.chip)
                        .clickable { key = a.key }.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            NjCopyMock(app)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(app.step1, if (app.key == "wa") R.string.nj_ch_s2_wa else R.string.nj_ch_s2, R.string.nj_ch_s3).forEachIndexed { i, st ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                        Text(
                            "${i + 1}", color = Color(0xFF13284A), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.size(24.dp).clip(androidx.compose.foundation.shape.CircleShape).background(GlassPalette.Gold).padding(top = 2.dp),
                        )
                        Text(stringResource(st), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, lineHeight = 19.sp, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        val name = stringResource(app.name)
        val missing = stringResource(R.string.nj_ch_not_installed, name)
        com.junkfood.seal.ui.glass.GlassPrimaryButton(stringResource(R.string.nj_ch_open, name), Modifier.fillMaxWidth()) {
            val pm = context.packageManager
            val launch = app.pkg.firstNotNullOfOrNull { p -> runCatching { pm.getLaunchIntentForPackage(p) }.getOrNull() }
            if (launch != null) runCatching { context.startActivity(launch.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
            else com.junkfood.seal.util.ToastUtil.makeToast(missing)
        }
        Text("💡 " + stringResource(R.string.nj_ch_tip), color = c.inkSoft, fontSize = 12.5.sp, modifier = Modifier.padding(horizontal = 6.dp))
    }
}

/** Mini-Bildschirm der App mit goldenem Ring um die richtige Taste. */
@Composable
private fun NjCopyMock(app: NjCopyApp) {
    val ring = Modifier.border(2.5.dp, GlassPalette.Gold, androidx.compose.foundation.shape.CircleShape)
    val icon = @Composable { i: Int, sym: String ->
        Text(
            sym, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.size(22.dp).then(if (i == app.target) ring else Modifier)
                .clip(androidx.compose.foundation.shape.CircleShape).background(Color.White.copy(alpha = .14f)).padding(top = 3.dp),
        )
    }
    Column(
        Modifier.size(width = 112.dp, height = 176.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF14161C))
            .border(2.dp, Color.White.copy(alpha = .25f), RoundedCornerShape(18.dp)).padding(7.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(4.dp)).background(app.color))
        if (app.key == "wa") {
            listOf(.7f, .85f, .6f).forEachIndexed { i, w ->
                Box(
                    Modifier.fillMaxWidth(w).height(22.dp).clip(RoundedCornerShape(8.dp))
                        .background(if (i == 1) Color(0xFF1F6F4A) else Color.White.copy(alpha = .12f))
                        .then(if (i == 1) Modifier.border(2.5.dp, GlassPalette.Gold, RoundedCornerShape(8.dp)) else Modifier),
                    contentAlignment = Alignment.Center,
                ) { if (i == 1) Text("🔗 https://…", color = Color.White, fontSize = 8.sp) }
            }
        } else if (app.side) {
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = .1f)), contentAlignment = Alignment.Center) {
                    Text("▶", color = Color.White.copy(alpha = .7f), fontSize = 18.sp)
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom), modifier = Modifier.fillMaxSize().weight(.45f)) {
                    listOf("♥", "💬", "★", "➦").forEachIndexed { i, sym -> icon(i, sym) }
                }
            }
        } else {
            Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = .1f)), contentAlignment = Alignment.Center) {
                Text("▶", color = Color.White.copy(alpha = .7f), fontSize = 20.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("♥", "💬", if (app.key == "ig") "✈" else "↗").forEachIndexed { i, sym -> icon(i, sym) }
            }
            Box(Modifier.fillMaxWidth(.8f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = .15f)))
        }
    }
}

/** 4.20.0: die sechs Sprachen der App mit Gruß. */
val njAppLanguages = listOf(
    Triple("ar", "العربية", "مرحباً"),
    Triple("de", "Deutsch", "Hallo"),
    Triple("en", "English", "Hello"),
    Triple("fr", "Français", "Bonjour"),
    Triple("es", "Español", "Hola"),
    Triple("uk", "Українська", "Привіт"),
)

fun njApplyLanguage(code: String) {
    NjAppLanguage.set(code)
    com.junkfood.seal.util.setLanguage(if (code.isEmpty()) null else java.util.Locale(code))
}

/** 4.20.0 (Entwurf „أ“): Sprache wählen – Schalter „لغة الهاتف“, darunter 2×3 Karten mit Gruß. */
@Composable
fun NjLanguageSheet(current: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val c = LocalGlassColors.current
    GlassSheet(onDismiss) {
        SheetHeader(androidx.compose.material.icons.Icons.Outlined.Language, GlassTint.Blue, stringResource(R.string.nj_language))
        val phone = current.isEmpty()
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.chip)
                .clickable { onPick(if (phone) java.util.Locale.getDefault().language.take(2).let { l -> if (njAppLanguages.any { it.first == l }) l else "en" } else "") }
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.nj_lang_phone), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                Text(stringResource(R.string.nj_lang_phone_desc), color = c.inkSoft, fontSize = 12.5.sp)
            }
            androidx.compose.material3.Switch(
                checked = phone,
                onCheckedChange = { onPick(if (it) "" else java.util.Locale.getDefault().language.take(2).let { l -> if (njAppLanguages.any { x -> x.first == l }) l else "en" }) },
                colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = GlassPalette.Teal, checkedThumbColor = Color.White, checkedBorderColor = Color.Transparent),
            )
        }
        val shown = if (phone) java.util.Locale.getDefault().language.take(2) else current
        njAppLanguages.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (code, name, hello) ->
                    val sel = code == shown
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(18.dp))
                            .background(if (sel) GlassPalette.Gold.copy(alpha = .22f) else c.chip)
                            .border(1.5.dp, if (sel) GlassPalette.Gold else Color.Transparent, RoundedCornerShape(18.dp))
                            .clickable { onPick(code) }.padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(name, color = c.ink, fontSize = 15.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, modifier = Modifier.weight(1f))
                            if (sel) Text("✓", color = GlassPalette.Gold, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Text(hello, color = c.inkSoft, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        Text("💡 " + stringResource(R.string.nj_lang_tip), color = c.inkSoft, fontSize = 12.5.sp, modifier = Modifier.padding(horizontal = 6.dp))
    }
}

/** 4.20.0 (Entwurf „ج“): einmaliger Gruß, wenn die App der Handysprache Französisch/Spanisch/Ukrainisch folgt. */
object NjLangWelcome {
    private const val SEEN = "nj_lw_seen"
    var forced: Boolean? = null

    fun shouldShow(): Boolean = forced ?: runCatching {
        NjAppLanguage.tag().isEmpty() && java.util.Locale.getDefault().language in listOf("fr", "es", "uk") &&
            !com.junkfood.seal.util.PreferenceUtil.run { SEEN.getBoolean(false) }
    }.getOrDefault(false)

    fun done() = runCatching { com.junkfood.seal.util.PreferenceUtil.run { SEEN.updateBoolean(true) } }
}

@Composable
fun NjLangWelcomeSheet(onDismiss: () -> Unit) {
    val c = LocalGlassColors.current
    val here = java.util.Locale.getDefault().language.take(2)
    GlassSheet(onDismiss) {
        Text("👋", fontSize = 40.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        Text(stringResource(R.string.nj_lw_title), color = c.ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.align(Alignment.CenterHorizontally))
        Text(stringResource(R.string.nj_lw_body), color = c.inkSoft, fontSize = 14.5.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        com.junkfood.seal.ui.glass.GlassPrimaryButton(stringResource(R.string.nj_lw_ok), Modifier.fillMaxWidth()) { onDismiss() }
        Text(stringResource(R.string.nj_lw_other), color = c.inkSoft, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            njAppLanguages.filter { it.first != here }.forEach { (code, name, _) ->
                Text(
                    name, color = c.ink, fontSize = 13.5.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(c.chip)
                        .clickable { onDismiss(); njApplyLanguage(code) }.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }
    }
}
