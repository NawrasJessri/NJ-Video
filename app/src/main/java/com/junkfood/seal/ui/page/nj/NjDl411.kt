package com.junkfood.seal.ui.page.nj

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateString
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.util.concurrent.ConcurrentHashMap

/**
 * 4.11.0: Formate für alle Webseiten.
 * - Audio: MP3 (Standard), M4A, OPUS, FLAC, WAV
 * - Video: MP4 (läuft überall, Standard), MKV, Original (ohne Umpacken)
 * Die Optionen werden nach Seals eigenen Optionen angehängt (bei yt-dlp gilt die letzte Angabe).
 */
object NjFormats {
    private const val AUDIO = "nj_audio_fmt"
    private const val VIDEO = "nj_video_box"

    val audioChoices = listOf("mp3", "m4a", "opus", "flac", "wav")
    val videoChoices = listOf("mp4", "mkv", "orig")

    fun audio(): String = runCatching { AUDIO.getString("mp3") }.getOrDefault("mp3").takeIf { it in audioChoices } ?: "mp3"

    fun video(): String = runCatching { VIDEO.getString("mp4") }.getOrDefault("mp4").takeIf { it in videoChoices } ?: "mp4"

    fun setAudio(v: String) = AUDIO.updateString(v)

    fun setVideo(v: String) = VIDEO.updateString(v)

    /** Für Formate ohne Cover-Unterstützung (WAV) darf yt-dlp kein Vorschaubild einbetten – sonst Fehler. */
    fun audioSupportsCover(fmt: String = audio()) = fmt != "wav"

    fun apply(req: YoutubeDLRequest, audio: Boolean, convertingAudio: Boolean) {
        if (audio) {
            if (!convertingAudio) return // eigenes Format aus „Erweitert“ (formatIdString) nicht anfassen
            val fmt = audio()
            req.addOption("--audio-format", fmt)
            if (fmt == "mp3" || fmt == "m4a" || fmt == "opus") req.addOption("--audio-quality", "0")
            if (!audioSupportsCover(fmt)) req.addOption("--no-embed-thumbnail")
        } else {
            when (video()) {
                "mp4" -> {
                    // gleiche Auflösung → MP4/M4A bevorzugen, sonst ins MP4 umpacken (ohne neu zu kodieren)
                    req.addOption("--merge-output-format", "mp4")
                    req.addOption("--remux-video", "mp4")
                }
                "mkv" -> {
                    req.addOption("--merge-output-format", "mkv")
                    req.addOption("--remux-video", "mkv")
                }
                else -> {}
            }
        }
    }

    fun label(v: String) = when (v) { "orig" -> null; else -> v.uppercase() }
}

/**
 * 4.11.0: Rettungsleiter – jede Ursache wird höchstens einmal pro Aufgabe mit einer passenden Einstellung neu versucht:
 * TLS/Zertifikat → `--legacy-server-connect`, HTTP 403 → andere YouTube-Clients + IPv4, Zeitüberschreitung → IPv4,
 * 429 → warten, Fehler beim Zusammenfügen/Umwandeln → einfaches Einzelformat (in NjSmartDl).
 */
object NjRescueLadder {
    enum class Fix { Tls, Forbidden, Ipv4, Wait, NoRemux }

    private val fixes = ConcurrentHashMap<String, MutableSet<Fix>>()

    fun has(taskId: String, fix: Fix) = fixes[taskId]?.contains(fix) == true

    /** @return die neue Maßnahme oder null, wenn nichts (mehr) passt. */
    fun next(taskId: String, message: String): Fix? {
        val m = message.lowercase()
        fun any(vararg s: String) = s.any { m.contains(it) }
        val fix =
            when {
                any("ssl", "certificate", "handshake", "unsafe_legacy_renegotiation", "tlsv1", "wrong version number") -> Fix.Tls
                any("http error 403", "403: forbidden", "forbidden") -> Fix.Forbidden
                any("http error 429", "too many requests") -> Fix.Wait
                any("postprocessing", "conversion failed", "error merging", "merging formats", "remux", "could not write header") -> Fix.NoRemux
                any("timed out", "timeout", "connection reset", "network is unreachable", "temporary failure in name resolution",
                    "errno 101", "errno 110", "errno 104") -> Fix.Ipv4
                else -> null
            } ?: return null
        val set = fixes.getOrPut(taskId) { ConcurrentHashMap.newKeySet() }
        return if (set.add(fix)) fix else null
    }

    fun apply(req: YoutubeDLRequest, taskId: String) {
        val set = fixes[taskId] ?: return
        if (Fix.Tls in set) req.addOption("--legacy-server-connect")
        if (Fix.Ipv4 in set || Fix.Forbidden in set) req.addOption("--force-ipv4")
        if (Fix.Forbidden in set) {
            // andere YouTube-Abspieler; für andere Seiten wirkungslos
            req.addOption("--extractor-args", "youtube:player_client=default,mweb,android_vr,tv")
        }
        if (Fix.NoRemux in set) {
            // einfachstes Einzelformat, nichts zusammenfügen oder umpacken
            req.addOption("-f", "b/bv*+ba/bv*/ba")
            req.addOption("--no-embed-thumbnail")
            req.addOption("--no-embed-chapters")
        }
    }
}

/** Auswahl-Dialog für Audio- bzw. Videoformat (Einstellungen → Tanzil). */
@Composable
fun NjFormatDialog(audio: Boolean, onDismiss: () -> Unit, onPicked: () -> Unit) {
    val c = LocalGlassColors.current
    val choices = if (audio) NjFormats.audioChoices else NjFormats.videoChoices
    val cur = if (audio) NjFormats.audio() else NjFormats.video()
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        title = { Text(stringResource(if (audio) R.string.nj_fmt_audio else R.string.nj_fmt_video), fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                choices.forEach { v ->
                    val sel = v == cur
                    val tint = if (audio) GlassTint.Violet else GlassTint.Blue
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(if (sel) tint.c2.copy(alpha = .9f) else c.chip)
                            .clickable {
                                if (audio) NjFormats.setAudio(v) else NjFormats.setVideo(v)
                                onPicked()
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                NjFormats.label(v) ?: stringResource(R.string.nj_fmt_orig),
                                color = if (sel) Color.White else c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp,
                            )
                            Text(
                                stringResource(fmtDesc(v)),
                                color = if (sel) Color.White.copy(alpha = .85f) else c.inkSoft, fontSize = 12.sp, lineHeight = 16.sp,
                            )
                        }
                        if (sel) Text("✓", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                    }
                }
            }
        },
    )
}

private fun fmtDesc(v: String) =
    when (v) {
        "mp3" -> R.string.nj_fmt_mp3
        "m4a" -> R.string.nj_fmt_m4a
        "opus" -> R.string.nj_fmt_opus
        "flac" -> R.string.nj_fmt_flac
        "wav" -> R.string.nj_fmt_wav
        "mp4" -> R.string.nj_fmt_mp4
        "mkv" -> R.string.nj_fmt_mkv
        else -> R.string.nj_fmt_orig_desc
    }

/**
 * 4.11.0: „Chat ohne Speichern“ – Nummer eingeben → WhatsApp öffnet den Chat (wa.me), ohne Kontakt anzulegen.
 * Lokale Nummern (0151 …) bekommen die Landesvorwahl des Handys.
 */
object NjWaChat {
    private val codes = mapOf(
        "DE" to "49", "AT" to "43", "CH" to "41", "NL" to "31", "BE" to "32", "FR" to "33", "IT" to "39", "ES" to "34",
        "GB" to "44", "SE" to "46", "NO" to "47", "DK" to "45", "PL" to "48", "TR" to "90", "UA" to "380", "RU" to "7",
        "SY" to "963", "LB" to "961", "JO" to "962", "IQ" to "964", "SA" to "966", "AE" to "971", "KW" to "965", "QA" to "974",
        "OM" to "968", "BH" to "973", "EG" to "20", "MA" to "212", "DZ" to "213", "TN" to "216", "LY" to "218", "SD" to "249",
        "YE" to "967", "PS" to "970", "US" to "1", "CA" to "1",
    )

    fun country(context: android.content.Context): String {
        val tm = context.getSystemService(android.telephony.TelephonyManager::class.java)
        return listOfNotNull(runCatching { tm?.simCountryIso }.getOrNull(), runCatching { tm?.networkCountryIso }.getOrNull(), java.util.Locale.getDefault().country)
            .map { it.uppercase() }.firstOrNull { it in codes } ?: "DE"
    }

    /** @return nur Ziffern mit Landesvorwahl, oder null bei ungültiger Eingabe. */
    fun normalize(input: String, country: String): String? {
        val t = input.trim()
        // alle Ziffernarten (lateinisch, arabisch-indisch, persisch) → 0-9
        var d = t.mapNotNull { ch -> Character.digit(ch, 10).takeIf { it >= 0 } }.joinToString("")
        when {
            t.startsWith("+") -> {}
            d.startsWith("00") -> d = d.drop(2)
            d.startsWith("0") -> d = (codes[country] ?: return null) + d.drop(1)
        }
        return d.takeIf { it.length in 8..15 }
    }

    fun open(context: android.content.Context, number: String, text: String) {
        val url = "https://wa.me/$number" + if (text.isNotBlank()) "?text=" + android.net.Uri.encode(text) else ""
        val i = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        val wa = NjStatusSource.entries.firstOrNull { NjStatuses.installed(context, it) }
        runCatching { context.startActivity(if (wa != null) android.content.Intent(i).setPackage(wa.pkg) else i) }
            .onFailure { runCatching { context.startActivity(i) } }
    }
}

@Composable
fun NjWaChatDialog(onDismiss: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val c = LocalGlassColors.current
    val country = androidx.compose.runtime.remember { NjWaChat.country(context) }
    var number by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var msg by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    val norm = NjWaChat.normalize(number, country)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.nj_wachat_title), fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.nj_wachat_desc), color = c.inkSoft, fontSize = 13.sp, lineHeight = 18.sp)
                androidx.compose.material3.OutlinedTextField(
                    value = number,
                    onValueChange = { number = it.take(24) },
                    label = { Text(stringResource(R.string.nj_wachat_number)) },
                    placeholder = { Text("+49 151 2345678") },
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (number.isNotBlank())
                    Text(
                        if (norm != null) "✓ +$norm" else stringResource(R.string.nj_wachat_invalid),
                        color = if (norm != null) GlassTint.Green.c2 else GlassTint.Rose.c2, fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
                    )
                androidx.compose.material3.OutlinedTextField(
                    value = msg,
                    onValueChange = { msg = it.take(500) },
                    label = { Text(stringResource(R.string.nj_wachat_msg)) },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3,
                )
            }
        },
        confirmButton = {
            TextButton(enabled = norm != null, onClick = { norm?.let { NjWaChat.open(context, it, msg) }; onDismiss() }) {
                Text(stringResource(R.string.nj_wachat_open), fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
