package com.junkfood.seal.ui.page.nj

import android.content.Context
import android.media.AudioManager
import android.media.audiofx.DynamicsProcessing
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.junkfood.seal.App
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateString
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * 4.2.0 – „Verbesserter Ton“ (Entwurf 3):
 * - Lautheit angleichen: jede Datei wird einmal mit FFmpeg (EBU R128) gemessen und auf −14 LUFS gebracht
 *   (wie Spotify/YouTube Music); Streams bekommen eine sanfte Kompression. Ein Begrenzer verhindert Übersteuern.
 * - 3D-Raumklang: fordert den Spatializer des Systems an (auf Geräten mit Dolby Atmos nutzt Android diesen),
 *   sonst Android-Virtualizer.
 * - Nachtmodus: starke Kompression gegen plötzlich laute Stellen.
 * - Klangbild: Normal / Klar / Bass / Kino (Vor-EQ von DynamicsProcessing, unabhängig vom eigenen Equalizer).
 * - Lückenlos: Stille am Anfang/Ende von MP3-Downloads entfernen, kein Überblenden zwischen Album-Titeln.
 */
@OptIn(UnstableApi::class)
object NjSound {
    private const val K_NORM = "nj_snd_norm"
    private const val K_SPATIAL = "nj_snd_spatial"
    private const val K_NIGHT = "nj_snd_night"
    private const val K_MODE = "nj_snd_mode"
    private const val K_GAPLESS = "nj_snd_gapless"
    private const val K_SMART = "nj_snd_smartfade"
    const val TARGET_LUFS = -14f

    enum class Mode(val db: FloatArray) {
        Normal(floatArrayOf(0f, 0f, 0f, 0f, 0f)),
        Clear(floatArrayOf(-1f, 0f, 1.5f, 3f, 2.5f)),
        Bass(floatArrayOf(5f, 3f, 0f, 0f, .5f)),
        Cinema(floatArrayOf(3f, 1f, 0f, 1.5f, 3f)),
    }

    private val cutoffs = floatArrayOf(150f, 600f, 2500f, 7000f, 20000f)

    private fun b(k: String, d: Boolean) = runCatching { k.getBoolean(d) }.getOrDefault(d)

    val normalize = MutableStateFlow(b(K_NORM, true))
    val spatial = MutableStateFlow(b(K_SPATIAL, true))
    val night = MutableStateFlow(b(K_NIGHT, false))
    val gapless = MutableStateFlow(b(K_GAPLESS, true))
    val smartFade = MutableStateFlow(b(K_SMART, true))
    val mode = MutableStateFlow(runCatching { Mode.valueOf(K_MODE.getString().ifEmpty { "Normal" }) }.getOrDefault(Mode.Normal))

    /** Gemessene Lautheit der aktuellen Datei (für die Anzeige „vorher/nachher“), null = unbekannt. */
    val currentLufs = MutableStateFlow<Float?>(null)

    private var player: ExoPlayer? = null
    private var dp: DynamicsProcessing? = null
    private var virt: android.media.audiofx.Virtualizer? = null
    private var session = 0
    private var appContext: Context? = null
    private var currentPath: String? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    fun attributes(): AudioAttributes =
        AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setSpatializationBehavior(if (spatial.value) C.SPATIALIZATION_BEHAVIOR_AUTO else C.SPATIALIZATION_BEHAVIOR_NEVER)
            .build()

    /** Hat das Gerät einen System-Raumklang (Android 12L+, z. B. Dolby Atmos bei Samsung)? */
    fun systemSpatializer(context: Context): Boolean =
        Build.VERSION.SDK_INT >= 32 &&
            runCatching {
                    val s = (context.getSystemService(Context.AUDIO_SERVICE) as AudioManager).spatializer
                    s.immersiveAudioLevel != android.media.Spatializer.SPATIALIZER_IMMERSIVE_LEVEL_NONE && s.isAvailable
                }
                .getOrDefault(false)

    fun attach(context: Context, p: ExoPlayer, sessionId: Int) {
        appContext = context.applicationContext
        player = p
        session = sessionId
        release()
        if (Build.VERSION.SDK_INT >= 28)
            dp = runCatching {
                    val cfg =
                        DynamicsProcessing.Config.Builder(DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION, 2, true, 5, true, 1, false, 0, true).build()
                    DynamicsProcessing(0, sessionId, cfg)
                }
                .getOrNull()
        apply()
    }

    fun release() {
        runCatching { dp?.release() }
        runCatching { virt?.release() }
        dp = null
        virt = null
    }

    /** Neuer Titel im Dienst: Verstärkung aus der Messung setzen (oder messen). */
    fun onTrack(path: String?) {
        currentPath = path
        currentLufs.value = path?.let { NjLoudness.get(it) }
        apply()
        if (path != null && normalize.value && NjLoudness.get(path) == null && NjLoudness.canMeasure(path)) {
            val ctx = appContext ?: return
            scope.launch {
                val v = withContext(Dispatchers.IO) { NjLoudness.measure(ctx, path) }
                if (v != null && currentPath == path) {
                    currentLufs.value = v
                    apply()
                }
            }
        }
    }

    /** Verstärkung in dB für eine gemessene Lautheit (begrenzt, damit nichts verzerrt). */
    fun gainFor(lufs: Float?): Float = if (lufs == null) 0f else (TARGET_LUFS - lufs).coerceIn(-12f, 8f)

    fun apply() {
        val d = dp
        if (d != null) runCatching {
            val known = currentPath?.let { NjLoudness.get(it) }
            val norm = normalize.value
            d.setInputGainAllChannelsTo(if (norm) gainFor(known) else 0f)
            // Vor-EQ: Klangbild
            val m = mode.value.db
            for (i in 0 until 5) d.setPreEqBandAllChannelsTo(i, DynamicsProcessing.EqBand(true, cutoffs[i], m[i]))
            // Kompressor: Nachtmodus stark, Streams/ungemessen sanft, sonst neutral
            val band =
                when {
                    night.value -> DynamicsProcessing.MbcBand(true, 20000f, 5f, 200f, 4f, -32f, 6f, -90f, 1f, 0f, 7f)
                    norm && known == null -> DynamicsProcessing.MbcBand(true, 20000f, 10f, 300f, 2f, -22f, 8f, -90f, 1f, 0f, 3f)
                    else -> DynamicsProcessing.MbcBand(true, 20000f, 10f, 300f, 1f, 0f, 0f, -90f, 1f, 0f, 0f)
                }
            d.setMbcBandAllChannelsTo(0, band)
            d.setLimiterAllChannelsTo(DynamicsProcessing.Limiter(true, norm || night.value || mode.value != Mode.Normal, 0, 1f, 60f, 10f, if (night.value) -3f else -1f, 0f))
            d.enabled = norm || night.value || mode.value != Mode.Normal
        }
        // Raumklang: System-Spatializer über die Audio-Attribute; ohne ihn der Virtualizer
        val ctx = appContext
        player?.let { p -> runCatching { p.setAudioAttributes(attributes(), true) } }
        val wantVirt = (spatial.value && ctx != null && !systemSpatializer(ctx)) || mode.value == Mode.Cinema
        if (wantVirt && session != 0) {
            if (virt == null) virt = runCatching { android.media.audiofx.Virtualizer(0, session) }.getOrNull()
            runCatching {
                virt?.setStrength(if (mode.value == Mode.Cinema) 1000 else 700)
                virt?.enabled = true
            }
        } else runCatching { virt?.enabled = false }
    }

    fun setNormalize(v: Boolean) { normalize.value = v; K_NORM.updateBoolean(v); onTrack(currentPath) }
    fun setSpatial(v: Boolean) { spatial.value = v; K_SPATIAL.updateBoolean(v); apply() }
    fun setNight(v: Boolean) { night.value = v; K_NIGHT.updateBoolean(v); apply() }
    fun setGapless(v: Boolean) { gapless.value = v; K_GAPLESS.updateBoolean(v) }
    fun setSmartFade(v: Boolean) { smartFade.value = v; K_SMART.updateBoolean(v) }
    fun setMode(m: Mode) { mode.value = m; K_MODE.updateString(m.name); apply() }
}

/** Gemessene Lautheit je Datei (filesDir/nj_loudness.json). */
object NjLoudness {
    private val json = Json { ignoreUnknownKeys = true }
    @Volatile private var map: MutableMap<String, Float>? = null
    private val lock = Mutex()

    private fun file() = File(App.context.filesDir, "nj_loudness.json")

    private fun all(): MutableMap<String, Float> =
        map ?: runCatching { json.decodeFromString<Map<String, Float>>(file().readText()).toMutableMap() }.getOrDefault(mutableMapOf()).also { map = it }

    fun get(path: String): Float? = runCatching { synchronized(this) { all()[path] } }.getOrNull()

    fun canMeasure(path: String) = !NjStream.isStream(path) && !path.startsWith("content://") && File(path).exists()

    /** „    I:         -9.8 LUFS“ aus der ebur128-Zusammenfassung. */
    fun parse(lines: List<String>): Float? =
        lines.asReversed().firstNotNullOfOrNull { Regex("""^\s*I:\s*(-?\d+(?:\.\d+)?)\s*LUFS""").find(it)?.groupValues?.get(1)?.toFloatOrNull() }
            ?.takeIf { it > -70f }

    suspend fun measure(context: Context, path: String): Float? =
        lock.withLock {
            get(path)?.let { return it }
            val lines = mutableListOf<String>()
            val ok = NjFfmpeg.run(context, listOf("-i", path, "-vn", "-sn", "-af", "ebur128=framelog=quiet", "-f", "null", "-"), 0L, lines)
            val v = if (ok) parse(lines) else null
            if (v != null) synchronized(this) {
                all()[path] = v
                runCatching { file().writeText(json.encodeToString(all().toMap())) }
            }
            v
        }
}
