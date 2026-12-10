package com.junkfood.seal.ui.page.nj

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.junkfood.seal.App
import com.junkfood.seal.BuildConfig
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.ui.glass.GlassBackground
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import org.koin.compose.koinInject

/**
 * „Was ist das für ein Lied?“ (4.1.0) – erkennt Musik über AudD (api.audd.io).
 * Aufnahme 10 s vom Mikrofon oder ein Ausschnitt aus einer Datei; das Ergebnis läuft durch den
 * bestehenden Abgleich (NjMatch) und kann als MP3 geladen werden.
 * Schlüssel: GitHub-Secret AUDD_API_TOKEN → BuildConfig.AUDD_TOKEN, oder eigener Schlüssel des Nutzers.
 */
object NjSongId {
    const val SECONDS = 10
    private const val PREFS = "nj_songid"
    private const val KEY_TOKEN = "token"

    /** Aus dem Player: Datei + Position, die beim Öffnen der Seite erkannt werden soll. */
    val pending = MutableStateFlow<Pair<String, Long>?>(null)

    data class Found(
        val title: String,
        val artist: String,
        val album: String = "",
        val cover: String? = null,
        val durationMs: Long = 0,
        val link: String? = null,
        val at: Long = 0,
    ) {
        fun song() = NjMatch.Song(title, artist, durationMs, cover)
    }

    sealed interface Outcome {
        data class Hit(val found: Found) : Outcome
        data object NotFound : Outcome
        /** AudD-Fehlercode (900 Schlüssel ungültig, 901/902 Grenze erreicht, …) oder -1 = Netz. */
        data class Error(val code: Int, val message: String) : Outcome
    }

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val client by lazy {
        OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(40, TimeUnit.SECONDS).writeTimeout(40, TimeUnit.SECONDS).build()
    }

    // ---------- Schlüssel ----------
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun ownToken(context: Context): String = prefs(context).getString(KEY_TOKEN, "").orEmpty()

    fun setOwnToken(context: Context, token: String) = prefs(context).edit().putString(KEY_TOKEN, token.trim()).apply()

    fun token(context: Context): String = ownToken(context).ifBlank { BuildConfig.AUDD_TOKEN }

    // ---------- Auswertung ----------
    private fun JsonElement?.str(): String? = (this as? JsonPrimitive)?.takeIf { it.isString || it.content != "null" }?.content?.takeIf { it.isNotBlank() && it != "null" }

    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

    /** Wertet die Antwort von AudD aus (rein, für Tests). */
    fun parse(body: String, now: Long = System.currentTimeMillis()): Outcome {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrElse { return Outcome.Error(-2, "bad response") }
        if (root["status"].str() == "error") {
            val e = root.obj("error")
            val code = e?.get("error_code").str()?.toIntOrNull() ?: 0
            return Outcome.Error(code, e?.get("error_message").str().orEmpty())
        }
        val r = root["result"] as? JsonObject ?: return Outcome.NotFound
        val title = r["title"].str() ?: return Outcome.NotFound
        val spotify = r.obj("spotify")
        val apple = r.obj("apple_music")
        val deezer = r.obj("deezer")
        val cover =
            spotify?.obj("album")?.get("images")?.let { (it as? JsonArray)?.firstOrNull() as? JsonObject }?.get("url").str()
                ?: apple?.obj("artwork")?.get("url").str()?.replace("{w}", "600")?.replace("{h}", "600")
                ?: deezer?.obj("album")?.let { it["cover_xl"].str() ?: it["cover_big"].str() }
        val duration =
            spotify?.get("duration_ms").str()?.toLongOrNull()
                ?: apple?.get("durationInMillis").str()?.toLongOrNull()
                ?: deezer?.get("duration").str()?.toLongOrNull()?.times(1000)
                ?: 0L
        val link =
            r["song_link"].str()
                ?: spotify?.obj("external_urls")?.get("spotify").str()
                ?: apple?.get("url").str()
                ?: deezer?.get("link").str()
        return Outcome.Hit(
            Found(
                title = title,
                artist = r["artist"].str().orEmpty(),
                album = r["album"].str().orEmpty(),
                cover = cover,
                durationMs = duration,
                link = link,
                at = now,
            )
        )
    }

    /** Schickt die Aufnahme an AudD (blockierend – auf IO aufrufen). */
    fun recognize(context: Context, file: File): Outcome =
        runCatching {
                val form =
                    MultipartBody.Builder()
                        .setType(MultipartBody.FORM)
                        .apply { token(context).takeIf { it.isNotBlank() }?.let { addFormDataPart("api_token", it) } }
                        .addFormDataPart("return", "spotify,apple_music,deezer")
                        .addFormDataPart("file", file.name, file.asRequestBody("audio/mp4".toMediaType()))
                        .build()
                val req = Request.Builder().url("https://api.audd.io/").post(form).build()
                client.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) Outcome.Error(-1, "HTTP ${r.code}") else parse(r.body.string())
                }
            }
            .getOrElse { if (it is CancellationException) throw it else Outcome.Error(-1, it.message.orEmpty()) }

    // ---------- Aufnahme ----------
    fun hasMic(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    /** Nimmt [SECONDS] Sekunden auf; [level] bekommt die Lautstärke 0..1 und die verstrichene Zeit. */
    suspend fun record(context: Context, level: (Float, Float) -> Unit): File? =
        withContext(Dispatchers.IO) {
            val out = File(context.cacheDir, "nj_songid.m4a").apply { delete() }
            @Suppress("DEPRECATION")
            val rec = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
            try {
                rec.setAudioSource(MediaRecorder.AudioSource.MIC)
                rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                rec.setAudioSamplingRate(44100)
                rec.setAudioEncodingBitRate(128_000)
                rec.setAudioChannels(1)
                rec.setOutputFile(out.absolutePath)
                rec.prepare()
                rec.start()
                val start = System.currentTimeMillis()
                while (isActive) {
                    val t = (System.currentTimeMillis() - start) / 1000f
                    if (t >= SECONDS) break
                    level((rec.maxAmplitude / 22000f).coerceIn(0f, 1f), t)
                    delay(80)
                }
                runCatching { rec.stop() }
                out.takeIf { isActive && it.length() > 1000 }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                null
            } finally {
                runCatching { rec.release() }
            }
        }

    /** Schneidet 20 s aus einer Datei (ab [fromMs], sonst ab 30 %) als m4a. */
    suspend fun clip(context: Context, path: String, fromMs: Long? = null): File? {
        val out = File(context.cacheDir, "nj_songid_clip.m4a").apply { delete() }
        val total = NjFfmpeg.durationMs(path)
        val start = fromMs?.coerceAtLeast(0) ?: if (total > 40_000) (total * 0.3).toLong() else 0L
        val ok =
            NjFfmpeg.run(
                context,
                listOf("-ss", NjFfmpeg.seconds(start), "-i", path, "-t", "20", "-vn", "-ac", "1", "-ar", "44100", "-c:a", "aac", "-b:a", "128k", out.absolutePath),
                20_000,
            )
        return out.takeIf { ok && it.length() > 1000 }
    }

    /** Kopiert eine gewählte Datei (content://) in den Cache, damit FFmpeg sie lesen kann. */
    suspend fun copyIn(context: Context, uri: Uri): File? =
        withContext(Dispatchers.IO) {
            runCatching {
                    val f = File(context.cacheDir, "nj_songid_src").apply { delete() }
                    context.contentResolver.openInputStream(uri)!!.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
                    f
                }
                .getOrNull()
        }

    // ---------- Verlauf (filesDir/nj_heard.json, nur lokal) ----------
    val history = MutableStateFlow<List<Found>>(emptyList())
    private var loaded = false

    private fun file() = File(App.context.filesDir, "nj_heard.json")

    fun encode(list: List<Found>): String =
        buildJsonArray {
                list.forEach { f ->
                    add(
                        buildJsonObject {
                            put("title", f.title)
                            put("artist", f.artist)
                            put("album", f.album)
                            f.cover?.let { put("cover", it) }
                            put("duration", f.durationMs)
                            f.link?.let { put("link", it) }
                            put("at", f.at)
                        }
                    )
                }
            }
            .toString()

    fun decode(text: String): List<Found> =
        runCatching {
                json.parseToJsonElement(text).jsonArray.mapNotNull { e ->
                    val o = e as? JsonObject ?: return@mapNotNull null
                    Found(
                        title = o["title"].str() ?: return@mapNotNull null,
                        artist = o["artist"].str().orEmpty(),
                        album = o["album"].str().orEmpty(),
                        cover = o["cover"].str(),
                        durationMs = o["duration"].str()?.toLongOrNull() ?: 0,
                        link = o["link"].str(),
                        at = o["at"].str()?.toLongOrNull() ?: 0,
                    )
                }
            }
            .getOrDefault(emptyList())

    fun load() {
        if (loaded) return
        loaded = true
        history.value = runCatching { decode(file().readText()) }.getOrDefault(history.value)
    }

    fun remember(f: Found) {
        load()
        val list = (listOf(f) + history.value.filterNot { it.title.equals(f.title, true) && it.artist.equals(f.artist, true) }).take(30)
        history.value = list
        runCatching { file().writeText(encode(list)) }
    }

    fun clearHistory() {
        history.value = emptyList()
        runCatching { file().delete() }
    }
}

private enum class SidPhase { Idle, Listening, Cutting, Searching }

@Composable
fun NjSongIdPage(
    onBack: () -> Unit,
    downloader: DownloaderV2 = koinInject(),
    preview: NjSongId.Outcome? = null,
    previewListening: Boolean = false,
    previewCands: List<NjMatch.Candidate>? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf(if (previewListening) SidPhase.Listening else SidPhase.Idle) }
    var level by remember { mutableFloatStateOf(if (previewListening) .6f else 0f) }
    var elapsed by remember { mutableFloatStateOf(if (previewListening) 3.2f else 0f) }
    var outcome by remember { mutableStateOf(preview) }
    var job by remember { mutableStateOf<Job?>(null) }
    var keyDialog by remember { mutableStateOf(false) }
    val history by NjSongId.history.collectAsState()
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { NjSongId.load() } }

    fun finish(o: NjSongId.Outcome) {
        outcome = o
        phase = SidPhase.Idle
        if (o is NjSongId.Outcome.Hit) NjSongId.remember(o.found)
    }

    fun fromFile(path: String, at: Long?) {
        job?.cancel()
        outcome = null
        job =
            scope.launch {
                phase = SidPhase.Cutting
                val clip = NjSongId.clip(context, path, at)
                if (clip == null) {
                    finish(NjSongId.Outcome.Error(-3, ""))
                    return@launch
                }
                phase = SidPhase.Searching
                finish(withContext(Dispatchers.IO) { NjSongId.recognize(context, clip) })
            }
    }

    fun listen() {
        job?.cancel()
        outcome = null
        job =
            scope.launch {
                phase = SidPhase.Listening
                val f = NjSongId.record(context) { l, t ->
                    level = l
                    elapsed = t
                }
                level = 0f
                if (f == null) {
                    finish(NjSongId.Outcome.Error(-4, ""))
                    return@launch
                }
                phase = SidPhase.Searching
                finish(withContext(Dispatchers.IO) { NjSongId.recognize(context, f) })
            }
    }

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) listen() else finish(NjSongId.Outcome.Error(-5, "")) }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null)
                scope.launch {
                    phase = SidPhase.Cutting
                    val f = NjSongId.copyIn(context, uri)
                    if (f == null) finish(NjSongId.Outcome.Error(-3, "")) else fromFile(f.absolutePath, null)
                }
        }
    // Aus dem Player: Datei an der aktuellen Stelle erkennen
    LaunchedEffect(Unit) {
        NjSongId.pending.value?.let { (path, pos) ->
            NjSongId.pending.value = null
            fromFile(path, (pos - 5_000).coerceAtLeast(0))
        }
    }

    GlassBackground {
        val c = LocalGlassColors.current
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp).animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), tint = c.ink) }
                Text(stringResource(R.string.nj_sid_title), color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = { keyDialog = true }) { Icon(Icons.Outlined.Key, stringResource(R.string.nj_sid_key), tint = c.inkSoft) }
            }
            Text(
                stringResource(
                    when (phase) {
                        SidPhase.Listening -> R.string.nj_sid_listening
                        SidPhase.Cutting -> R.string.nj_sid_cutting
                        SidPhase.Searching -> R.string.nj_sid_searching
                        SidPhase.Idle -> R.string.nj_sid_hint
                    }
                ),
                color = c.inkSoft,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            SidOrb(phase, level, elapsed) {
                when {
                    phase != SidPhase.Idle -> {
                        job?.cancel()
                        phase = SidPhase.Idle
                    }
                    NjSongId.hasMic(context) -> listen()
                    else -> micPermission.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
            if (phase == SidPhase.Idle)
                GlassCard(shape = RoundedCornerShape(50), onClick = { picker.launch(arrayOf("audio/*", "video/*")) }) {
                    Row(Modifier.padding(horizontal = 18.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.VideoFile, null, tint = GlassPalette.Gold, modifier = Modifier.size(20.dp))
                        Text(stringResource(R.string.nj_sid_from_file), color = c.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }

            when (val o = outcome) {
                is NjSongId.Outcome.Hit ->
                    Column(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(Brush.linearGradient(listOf(GlassPalette.Teal.copy(alpha = .18f), GlassTint.Violet.c2.copy(alpha = .14f))))
                            .border(1.dp, c.stroke, RoundedCornerShape(24.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("🎉 " + stringResource(R.string.nj_sid_found), color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                        val f = o.found
                        NjMatchSingle(NjMatch.Source("AudD", f.title, f.artist, f.cover, listOf(f.song()), false), downloader, previewCands) {}
                        if (f.album.isNotBlank()) Text("💿 " + f.album, color = c.inkSoft, fontSize = 12.5.sp)
                        f.link?.let { link ->
                            Text(
                                "🔗 " + stringResource(R.string.nj_sid_open_link),
                                color = GlassPalette.Teal,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                modifier = Modifier.clickable { runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(link))) } },
                            )
                        }
                    }
                NjSongId.Outcome.NotFound -> SidMessage("🤔", stringResource(R.string.nj_sid_not_found), stringResource(R.string.nj_sid_not_found_tip))
                is NjSongId.Outcome.Error -> {
                    val (title, tip) =
                        when (o.code) {
                            900 -> R.string.nj_sid_err_key to R.string.nj_sid_err_key_tip
                            901, 902 -> R.string.nj_sid_err_limit to R.string.nj_sid_err_limit_tip
                            -3 -> R.string.nj_sid_err_file to R.string.nj_sid_not_found_tip
                            -4 -> R.string.nj_sid_err_mic to R.string.nj_sid_err_mic_tip
                            -5 -> R.string.nj_sid_err_perm to R.string.nj_sid_err_mic_tip
                            -1 -> R.string.nj_sid_err_net to R.string.nj_sid_err_net_tip
                            else -> R.string.nj_sid_err_other to R.string.nj_sid_err_net_tip
                        }
                    SidMessage("⚠️", stringResource(title), stringResource(tip)) { if (o.code in 900..902) keyDialog = true }
                }
                null -> {}
            }

            if (history.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.nj_sid_history), color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.nj_sid_clear), color = c.inkSoft, fontSize = 13.sp, modifier = Modifier.clip(RoundedCornerShape(50)).clickable { NjSongId.clearHistory() }.padding(8.dp))
                }
                history.forEach { f ->
                    GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), onClick = { outcome = NjSongId.Outcome.Hit(f) }) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(GlassTint.Violet.c1, GlassTint.Rose.c2))), contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.MusicNote, null, tint = Color.White, modifier = Modifier.size(22.dp))
                                if (!f.cover.isNullOrEmpty()) AsyncImageImpl(model = f.cover, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            }
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(f.title, color = c.ink, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(f.artist, color = c.inkSoft, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            Text("🔒 " + stringResource(R.string.nj_sid_privacy), color = c.inkSoft, fontSize = 11.5.sp, lineHeight = 17.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        }
    }

    if (keyDialog) SidKeyDialog { keyDialog = false }
}

@Composable
private fun SidOrb(phase: SidPhase, level: Float, elapsed: Float, onClick: () -> Unit) {
    val busy = phase != SidPhase.Idle
    val t = rememberInfiniteTransition(label = "orb")
    val pulse by t.animateFloat(1f, 1.35f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart), label = "p")
    val pulse2 by t.animateFloat(1f, 1.35f, infiniteRepeatable(tween(1400, 700, LinearEasing), RepeatMode.Restart), label = "p2")
    val lvl by animateFloatAsState(level, tween(120), label = "l")
    Box(Modifier.size(260.dp), contentAlignment = Alignment.Center) {
        if (busy) {
            listOf(pulse, pulse2).forEach { p ->
                Box(Modifier.size(180.dp).scale(p).clip(CircleShape).background(GlassPalette.Gold.copy(alpha = (1.35f - p) * .5f)))
            }
        }
        Box(Modifier.size(196.dp).scale(1f + lvl * .12f).clip(CircleShape).background(Brush.radialGradient(listOf(GlassTint.Gold.c1.copy(.35f), Color.Transparent))))
        Box(
            Modifier.size(172.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(GlassTint.Violet.c1, GlassTint.Blue.c2, GlassTint.Teal.c2)))
                .border(2.dp, Color.White.copy(.45f), CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(if (busy) Icons.Outlined.MusicNote else Icons.Outlined.Mic, null, tint = Color.White, modifier = Modifier.size(64.dp))
                Text(
                    when (phase) {
                        SidPhase.Listening -> "${(NjSongId.SECONDS - elapsed).toInt().coerceAtLeast(1)}"
                        SidPhase.Idle -> stringResource(R.string.nj_sid_tap)
                        else -> "…"
                    },
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (phase == SidPhase.Listening) 26.sp else 15.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp),
                )
            }
        }
    }
}

@Composable
private fun SidMessage(emoji: String, title: String, tip: String, onClick: (() -> Unit)? = null) {
    val c = LocalGlassColors.current
    GlassCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("$emoji  $title", color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            Text(tip, color = c.inkSoft, fontSize = 13.5.sp, lineHeight = 20.sp)
        }
    }
}

@Composable
private fun SidKeyDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var text by remember { mutableStateOf(NjSongId.ownToken(context)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.nj_sid_key)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.nj_sid_key_desc), fontSize = 14.sp)
                OutlinedTextField(text, { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth(), placeholder = { Text("api_token") })
            }
        },
        confirmButton = {
            TextButton(onClick = {
                NjSongId.setOwnToken(context, text)
                onDismiss()
            }) { Text(stringResource(R.string.nj_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
