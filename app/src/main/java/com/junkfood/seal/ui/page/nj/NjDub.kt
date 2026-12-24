package com.junkfood.seal.ui.page.nj

import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.exoplayer.ExoPlayer
import com.junkfood.seal.R
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * „Hör das Video auf Arabisch“ (3.2.0): Untertitel in der Zielsprache (bei YouTube auch automatisch
 * übersetzt) werden geladen und synchron zum Video von der Sprachausgabe des Handys vorgelesen;
 * der Originalton wird dabei leiser. Alles auf dem Gerät – nichts wird an einen Server geschickt.
 */
object NjDub {
    data class Cue(val start: Long, val end: Long, val text: String)

    private val timeRe = Regex("""((?:\d+:)?\d{1,2}:\d{2}[.,]\d{3})\s*-->\s*((?:\d+:)?\d{1,2}:\d{2}[.,]\d{3})""")

    private fun ms(t: String): Long {
        val p = t.replace(',', '.').split(':')
        val sec = p.last().toDouble()
        val min = p.getOrNull(p.size - 2)?.toLong() ?: 0
        val h = if (p.size == 3) p[0].toLong() else 0
        return ((h * 3600 + min * 60) * 1000 + sec * 1000).toLong()
    }

    /** Liest VTT/SRT; entfernt Tags und die doppelten „rollenden“ Zeilen der YouTube-Automatik. */
    fun parse(text: String): List<Cue> {
        val raw = mutableListOf<Cue>()
        val lines = text.replace("\r", "").split('\n')
        var i = 0
        while (i < lines.size) {
            val m = timeRe.find(lines[i])
            if (m == null) { i++; continue }
            val start = ms(m.groupValues[1])
            val end = ms(m.groupValues[2])
            i++
            val body = mutableListOf<String>()
            while (i < lines.size && lines[i].isNotBlank()) {
                body += lines[i]
                i++
            }
            val clean = body.map {
                it.replace(Regex("<[^>]*>"), "").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                    .replace("&nbsp;", " ").replace(Regex("\\[[^]]*]"), "").trim()
            }.filter { it.isNotEmpty() }
            if (clean.isNotEmpty()) raw += Cue(start, end, clean.joinToString("\n"))
        }
        // rollende Untertitel: bereits gesprochene Zeilen nicht wiederholen
        val out = mutableListOf<Cue>()
        val recent = ArrayDeque<String>()
        raw.forEach { c ->
            val fresh = c.text.split('\n').filter { l -> l !in recent }
            fresh.forEach { recent.addLast(it); if (recent.size > 4) recent.removeFirst() }
            if (fresh.isNotEmpty() && c.end - c.start > 50) out += Cue(c.start, c.end, fresh.joinToString(" "))
        }
        return sentences(out)
    }

    /** Kurze Stücke zu Sätzen zusammenfassen (natürlicheres Vorlesen). */
    private fun sentences(cues: List<Cue>): List<Cue> {
        val out = mutableListOf<Cue>()
        var cur: Cue? = null
        cues.forEachIndexed { idx, c ->
            cur = cur?.let { Cue(it.start, c.end, it.text + " " + c.text) } ?: c
            val next = cues.getOrNull(idx + 1)
            val k = cur!!
            val endsSentence = k.text.trimEnd().lastOrNull()?.let { it in ".!?؟…。" } == true
            if (endsSentence || k.end - k.start >= 6500 || next == null || next.start - c.end > 1200) {
                out += k
                cur = null
            }
        }
        return out
    }

    /** Untertitel neben der Datei (z. B. „Titel.ar.vtt“) oder über yt-dlp für den Original-Link. */
    suspend fun load(context: Context, path: String, url: String?, lang: String): List<Cue>? =
        withContext(Dispatchers.IO) {
            val f = File(path)
            val side = f.parentFile?.listFiles { x ->
                x.name.startsWith(f.nameWithoutExtension) && (x.extension == "vtt" || x.extension == "srt") &&
                    (x.name.contains(".$lang.") || x.name.contains(".$lang-"))
            }?.firstOrNull()
            side?.let { return@withContext parse(it.readText()).takeIf { c -> c.isNotEmpty() } }
            if (url.isNullOrBlank() || !url.startsWith("http")) return@withContext null
            val dir = File(context.cacheDir, "nj_dub").apply { deleteRecursively(); mkdirs() }
            runCatching {
                val req = YoutubeDLRequest(url).apply {
                    addOption("--skip-download")
                    addOption("--no-playlist")
                    addOption("--write-subs")
                    addOption("--write-auto-subs")
                    addOption("--sub-langs", "$lang,$lang-orig,$lang-.*")
                    addOption("--sub-format", "vtt/srt/best")
                    addOption("-o", File(dir, "sub.%(ext)s").absolutePath)
                }
                YoutubeDL.getInstance().execute(req, null, null)
            }
            val files = dir.listFiles { x -> x.extension == "vtt" || x.extension == "srt" }.orEmpty()
            val best = files.firstOrNull { it.name.contains(".$lang.") } ?: files.firstOrNull()
            best?.let { parse(it.readText()) }?.takeIf { it.isNotEmpty() }
        }
}

private enum class DubState { Off, Loading, Ready, NoSubs, NoVoice }

/** Karte im Player: Sprache wählen, einschalten – liest synchron vor. */
@Composable
fun NjDubCard(player: ExoPlayer, path: String, force: Boolean? = null) {
    val c = LocalGlassColors.current
    val context = LocalContext.current
    val langs = listOf("ar" to "العربية", "de" to "Deutsch", "en" to "English", "fr" to "Français", "es" to "Español", "uk" to "Українська")
    var lang by remember { mutableStateOf(runCatching { NjAppLanguage.tag().take(2) }.getOrDefault("ar").let { l -> if (langs.any { it.first == l }) l else "ar" }) }
    var on by remember { mutableStateOf(false) }
    // 4.20.0: „شاهد بلغتك“ im Player schaltet die Stimme ein/aus (in der App-Sprache)
    LaunchedEffect(force) {
        if (force != null) {
            if (force) lang = runCatching { NjAppLanguage.tag().take(2) }.getOrDefault(lang).let { l -> if (langs.any { it.first == l }) l else lang }
            on = force
        }
    }
    var state by remember { mutableStateOf(DubState.Off) }
    var cues by remember { mutableStateOf<List<NjDub.Cue>>(emptyList()) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var ttsReady by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context.applicationContext) { status -> ttsReady = status == TextToSpeech.SUCCESS }
        tts = engine
        onDispose {
            runCatching { engine.stop(); engine.shutdown() }
            runCatching { player.volume = 1f }
        }
    }

    LaunchedEffect(on, lang, ttsReady) {
        if (!on) {
            state = DubState.Off
            runCatching { tts?.stop(); player.volume = 1f }
            return@LaunchedEffect
        }
        if (!ttsReady) return@LaunchedEffect
        val engine = tts ?: return@LaunchedEffect
        val res = engine.setLanguage(Locale.forLanguageTag(lang))
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            state = DubState.NoVoice
            return@LaunchedEffect
        }
        state = DubState.Loading
        val url = NjQuick.infoForPath(path)?.videoUrl
        val loaded = NjDub.load(context, path, url, lang)
        if (loaded == null) {
            state = DubState.NoSubs
            return@LaunchedEffect
        }
        cues = loaded
        state = DubState.Ready
        player.volume = 0.22f
        var spoken = -1
        while (true) {
            val pos = player.currentPosition
            val idx = cues.indexOfLast { it.start <= pos + 120 }
            if (idx >= 0 && idx != spoken && pos < cues[idx].end && player.isPlaying) {
                val cue = cues[idx]
                val dur = (cue.end - cue.start).coerceAtLeast(900)
                // Sprechtempo an die verfügbare Zeit anpassen (ca. 14 Zeichen/s bei Tempo 1)
                val rate = (cue.text.length * 1000f / dur / 14f).coerceIn(0.95f, 1.75f) * player.playbackParameters.speed
                engine.setSpeechRate(rate)
                engine.speak(cue.text, TextToSpeech.QUEUE_FLUSH, null, "nj$idx")
                spoken = idx
            } else if (!player.isPlaying && engine.isSpeaking) {
                engine.stop()
                spoken = -1
            } else if (idx < spoken) spoken = idx - 1 // zurückgespult
            delay(120)
        }
    }

    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("🗣️", fontSize = 28.sp)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.nj_dub_title), color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.nj_dub_desc), color = c.inkSoft, fontSize = 12.5.sp)
                }
                Switch(checked = on, onCheckedChange = { on = it })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // 4.20.0: App-Sprache zuerst, höchstens vier Sprachen (Platz)
                val app = runCatching { NjAppLanguage.tag().take(2) }.getOrDefault("")
                (listOf(app, "ar", "de", "en").distinct().mapNotNull { k -> langs.find { it.first == k } }.take(4)).forEach { (code, label) ->
                    val sel = lang == code
                    Text(
                        label, color = if (sel) Color.White else c.ink, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (sel) GlassPalette.Teal else c.chip)
                            .clickable { lang = code }.padding(vertical = 8.dp),
                    )
                }
            }
            when (state) {
                DubState.Loading -> Text("⏳ " + stringResource(R.string.nj_dub_loading), color = GlassPalette.Teal, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                DubState.Ready -> Text("✔ " + stringResource(R.string.nj_dub_ready, cues.size), color = GlassPalette.Teal, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                DubState.NoSubs -> Text("⚠ " + stringResource(R.string.nj_dub_nosubs), color = Color(0xFFE0426B), fontSize = 13.sp)
                DubState.NoVoice -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("⚠ " + stringResource(R.string.nj_dub_novoice), color = Color(0xFFE0426B), fontSize = 13.sp)
                    Text(
                        "⬇ " + stringResource(R.string.nj_dub_install_voice), color = GlassPalette.Teal, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                        modifier = Modifier.clickable {
                            runCatching { context.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        }.padding(vertical = 4.dp),
                    )
                }
                DubState.Off -> {}
            }
        }
    }
}
