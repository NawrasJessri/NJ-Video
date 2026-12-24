package com.junkfood.seal

import android.app.Activity
import android.app.PendingIntent
import kotlinx.coroutines.launch
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.Toast
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.ui.page.nj.NJ_SUBTITLES
import com.junkfood.seal.ui.page.nj.NjDownloads
import com.junkfood.seal.ui.page.nj.NjQuality
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.findURLsFromString
import org.koin.java.KoinJavaComponent

/** 3.3.1 „Liquid Glass“: Einzel-Widgets 1×1 (Video, Audio, Status) – Antippen = kopierten Link laden. */
abstract class NjSingleWidgetProvider(val kind: String) : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = NjWidgetState.buildSingle(context, kind)
        ids.forEach { manager.updateAppWidget(it, views) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == Intent.ACTION_LOCALE_CHANGED) NjWidgetState.push(context)
    }
}

/** Widget nur für Video. */
class NjVideoWidgetProvider : NjSingleWidgetProvider(NjPasteActivity.MODE_VIDEO)

/** Widget nur für Audio (MP3). */
class NjAudioWidgetProvider : NjSingleWidgetProvider(NjPasteActivity.MODE_AUDIO)

/** Widget nur für Status (laden + für WhatsApp-Status schneiden). */
class NjStatusPasteWidgetProvider : NjSingleWidgetProvider(NjPasteActivity.MODE_STATUS)

/** 3.3.1 „Liquid Glass“ 2×2: Umschalter Video|Audio, „Einfügen & laden“, Fortschrittsring mit Anzeigen/Abbrechen. */
class NjWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = NjWidgetState.build(context)
        ids.forEach { manager.updateAppWidget(it, views) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            Intent.ACTION_LOCALE_CHANGED -> NjWidgetState.push(context)
            NjWidgetState.ACTION_MODE -> {
                val m = if (intent.getStringExtra(NjPasteActivity.EXTRA_MODE) == NjPasteActivity.MODE_AUDIO) NjPasteActivity.MODE_AUDIO else NjPasteActivity.MODE_VIDEO
                PreferenceUtil.encodeString(NjWidgetState.PREF_MODE, m)
                NjWidgetState.push(context)
            }
            NjWidgetState.ACTION_CANCEL -> {
                intent.getStringExtra(NjWidgetState.EXTRA_ID)?.let { id ->
                    runCatching { KoinJavaComponent.get<DownloaderV2>(DownloaderV2::class.java).cancel(id) }
                    NjWidgetState.stopped(context, id)
                }
            }
        }
    }
}

/**
 * Zustand der Widgets: laufende Downloads (im Speicher) und der letzte fertige Download
 * (in den Einstellungen). Updates sind auf ~1 pro Sekunde gedrosselt.
 */
object NjWidgetState {
    const val ACTION_MODE = "com.nawrasjessri.njvideo.WIDGET_MODE"
    const val ACTION_CANCEL = "com.nawrasjessri.njvideo.WIDGET_CANCEL"
    const val EXTRA_ID = "nj_task_id"
    const val PREF_MODE = "nj_wg_mode"
    private data class Run(val title: String, val percent: Int)
    private val running = java.util.concurrent.ConcurrentHashMap<String, Run>()
    @Volatile private var lastPush = 0L
    private const val LAST_PATH = "nj_wg_last_path"
    private const val LAST_TITLE = "nj_wg_last_title"

    fun progress(context: Context, id: String, title: String, percent: Int) {
        running[id] = Run(title, percent.coerceIn(0, 100))
        val now = System.currentTimeMillis()
        if (now - lastPush > 1000) { lastPush = now; push(context) }
    }

    fun done(context: Context, id: String, path: String?, title: String) {
        running.remove(id)
        if (path != null && java.io.File(path).exists()) {
            PreferenceUtil.encodeString(LAST_PATH, path)
            PreferenceUtil.encodeString(LAST_TITLE, title)
        }
        push(context)
    }

    fun stopped(context: Context, id: String) {
        if (running.remove(id) != null) push(context)
    }

    private val singles = listOf(
        NjVideoWidgetProvider::class.java to NjPasteActivity.MODE_VIDEO,
        NjAudioWidgetProvider::class.java to NjPasteActivity.MODE_AUDIO,
        NjStatusPasteWidgetProvider::class.java to NjPasteActivity.MODE_STATUS,
    )

    fun push(context: Context) {
        runCatching {
            val m = AppWidgetManager.getInstance(context)
            val ids = m.getAppWidgetIds(android.content.ComponentName(context, NjWidgetProvider::class.java))
            if (ids.isNotEmpty()) { val v = build(context); ids.forEach { m.updateAppWidget(it, v) } }
            singles.forEach { (cls, kind) ->
                val sIds = m.getAppWidgetIds(android.content.ComponentName(context, cls))
                if (sIds.isNotEmpty()) { val v = buildSingle(context, kind); sIds.forEach { m.updateAppWidget(it, v) } }
            }
        }
    }

    private fun paste(context: Context, mode: String, code: Int): PendingIntent =
        PendingIntent.getActivity(
            context, code,
            Intent(context, NjPasteActivity::class.java)
                .putExtra(NjPasteActivity.EXTRA_MODE, mode)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun broadcast(context: Context, action: String, code: Int, extra: (Intent) -> Unit): PendingIntent =
        PendingIntent.getBroadcast(
            context, code,
            Intent(context, NjWidgetProvider::class.java).setAction(action).also(extra),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    /** Texte in der App-Sprache (falls in NJ Video gewählt), sonst in der Gerätesprache. */
    fun localized(context: Context): Context {
        val locale = runCatching {
            if (android.os.Build.VERSION.SDK_INT >= 33)
                context.getSystemService(android.app.LocaleManager::class.java)?.applicationLocales?.get(0)
            else @Suppress("DEPRECATION") PreferenceUtil.getLocaleFromPreference()
        }.getOrNull() ?: return context
        val cfg = android.content.res.Configuration(context.resources.configuration)
        cfg.setLocale(locale)
        cfg.setLayoutDirection(locale)
        return context.createConfigurationContext(cfg)
    }

    private fun mode(): String =
        runCatching { with(PreferenceUtil) { PREF_MODE.getString(NjPasteActivity.MODE_VIDEO) } }.getOrDefault(NjPasteActivity.MODE_VIDEO)

    fun build(context: Context): RemoteViews {
        val l = localized(context)
        val v = RemoteViews(context.packageName, R.layout.nj_widget)
        val audio = mode() == NjPasteActivity.MODE_AUDIO
        v.setTextViewText(R.id.nj_widget_seg_video, l.getString(R.string.nj_wg_video))
        v.setTextViewText(R.id.nj_widget_seg_audio, l.getString(R.string.nj_wg_audio))
        v.setInt(R.id.nj_widget_seg_video, "setBackgroundResource", if (audio) 0 else R.drawable.nj_wg_seg_on)
        v.setInt(R.id.nj_widget_seg_audio, "setBackgroundResource", if (audio) R.drawable.nj_wg_seg_on else 0)
        v.setTextColor(R.id.nj_widget_seg_video, if (audio) 0xD9FFFFFF.toInt() else 0xFF10203A.toInt())
        v.setTextColor(R.id.nj_widget_seg_audio, if (audio) 0xFF10203A.toInt() else 0xD9FFFFFF.toInt())
        v.setOnClickPendingIntent(R.id.nj_widget_seg_video,
            broadcast(context, ACTION_MODE, 11) { it.putExtra(NjPasteActivity.EXTRA_MODE, NjPasteActivity.MODE_VIDEO) })
        v.setOnClickPendingIntent(R.id.nj_widget_seg_audio,
            broadcast(context, ACTION_MODE, 12) { it.putExtra(NjPasteActivity.EXTRA_MODE, NjPasteActivity.MODE_AUDIO) })
        v.setTextViewText(R.id.nj_widget_go_text, l.getString(R.string.nj_wg_go))
        v.setOnClickPendingIntent(R.id.nj_widget_go,
            paste(context, if (audio) NjPasteActivity.MODE_AUDIO else NjPasteActivity.MODE_VIDEO, 1))
        v.setTextViewText(R.id.nj_widget_view, l.getString(R.string.nj_wg_view))
        v.setTextViewText(R.id.nj_widget_cancel, l.getString(R.string.nj_wg_cancel))
        v.setOnClickPendingIntent(R.id.nj_widget_view,
            PendingIntent.getActivity(context, 4,
                Intent(context, MainActivity::class.java).putExtra("nj_open_downloads", true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        val runs = running.entries.toList()
        if (runs.isNotEmpty()) {
            val (id, r) = runs.first().let { it.key to it.value }
            v.setViewVisibility(R.id.nj_widget_idle, android.view.View.GONE)
            v.setViewVisibility(R.id.nj_widget_run, android.view.View.VISIBLE)
            v.setTextViewText(R.id.nj_widget_hint, r.title + if (runs.size > 1) " (+" + (runs.size - 1) + ")" else "")
            v.setProgressBar(R.id.nj_widget_bar, 100, r.percent, false)
            v.setTextViewText(R.id.nj_widget_percent, l.getString(R.string.nj_wg_percent, r.percent))
            v.setOnClickPendingIntent(R.id.nj_widget_cancel, broadcast(context, ACTION_CANCEL, 13) { it.putExtra(EXTRA_ID, id) })
        } else {
            v.setViewVisibility(R.id.nj_widget_run, android.view.View.GONE)
            v.setViewVisibility(R.id.nj_widget_idle, android.view.View.VISIBLE)
            // 4.8.0: statt des Hinweises das Wetter (wenn eingeschaltet und bekannt)
            v.setTextViewText(R.id.nj_widget_hint, com.junkfood.seal.ui.page.nj.NjWeather.widgetLine(l) ?: l.getString(R.string.nj_wg_hint))
        }
        return v
    }

    fun buildSingle(context: Context, kind: String): RemoteViews {
        val l = localized(context)
        val v = RemoteViews(context.packageName, R.layout.nj_wg_single)
        val (icon, label, code) = when (kind) {
            NjPasteActivity.MODE_AUDIO -> Triple(R.drawable.nj_wg_ic_audio, R.string.nj_wg_audio, 22)
            NjPasteActivity.MODE_STATUS -> Triple(R.drawable.nj_wg_ic_status, R.string.nj_wg_status, 23)
            else -> Triple(R.drawable.nj_wg_ic_video, R.string.nj_wg_video, 21)
        }
        v.setImageViewResource(R.id.nj_widget_icon, icon)
        v.setOnClickPendingIntent(R.id.nj_widget_single, paste(context, kind, code))
        val r = running.values.firstOrNull()
        if (r != null) {
            v.setViewVisibility(R.id.nj_widget_bar, android.view.View.VISIBLE)
            v.setProgressBar(R.id.nj_widget_bar, 100, r.percent, false)
            v.setTextViewText(R.id.nj_widget_label, l.getString(R.string.nj_wg_percent, r.percent))
        } else {
            v.setViewVisibility(R.id.nj_widget_bar, android.view.View.GONE)
            v.setTextViewText(R.id.nj_widget_label, l.getString(label))
        }
        return v
    }
}

/**
 * Unsichtbare Aktivität: Android erlaubt das Lesen der Zwischenablage nur einer App im
 * Vordergrund. Sie liest den Link, reiht den Download ein und schließt sich sofort wieder.
 */
open class NjPasteActivity : Activity() {
    /** Feste Art für die Teilen-Ziele (3.2.0); sonst aus dem Intent. */
    protected open val fixedMode: String? = null

    private fun mode() = fixedMode ?: intent.getStringExtra(EXTRA_MODE) ?: MODE_VIDEO

    /** Text aus „Teilen“ – dann wird die Zwischenablage nicht gebraucht. */
    private fun sharedText(): String? =
        if (intent?.action == android.content.Intent.ACTION_SEND) intent.getStringExtra(android.content.Intent.EXTRA_TEXT) else null

    private var handled = false
    private var retries = 0

    private val handler = android.os.Handler(android.os.Looper.getMainLooper())

    private fun readClip(): String =
        runCatching {
                (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager)
                    .primaryClip
                    ?.getItemAt(0)
                    ?.coerceToText(this)
                    ?.toString()
            }
            .getOrNull()
            .orEmpty()

    override fun onResume() {
        super.onResume()
        if (!handled && sharedText() != null) {
            process()
            return
        }
        // Falls das Fenster den Fokus verzögert bekommt: nach kurzer Zeit trotzdem versuchen
        handler.postDelayed({ if (!handled && hasWindowFocus()) process() }, 350)
        handler.postDelayed({ if (!handled) process() }, 1500)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && !handled) process()
    }

    private fun process() {
        if (handled) return
        handled = true
        var clip = sharedText() ?: readClip()
        if (clip.isBlank()) {
            // Android gibt die Zwischenablage manchmal erst einen Augenblick später frei
            handled = false
            if (retries++ < 3) {
                handler.postDelayed({ process() }, 250)
                return
            }
            handled = true
            clip = readClip()
        }
        val urls = findURLsFromString(clip)
        when {
            urls.isEmpty() -> {
                toast(R.string.nj_widget_no_link)
                close()
            }
            !PreferenceUtil.isNetworkAvailableForDownload() -> {
                toast(R.string.nj_widget_no_wifi)
                close()
            }
            // 3.6.0: Spotify/Anghami … → in der App abgleichen (Auswahl der passenden Version)
            com.junkfood.seal.ui.page.nj.NjMatch.isMatchLink(urls.first()) -> {
                startActivity(
                    Intent(this, MainActivity::class.java)
                        .setAction(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, urls.first())
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                )
                close()
            }
            else -> {
                val ctx = applicationContext
                val mode = mode()
                val shared = sharedText() != null
                kotlinx.coroutines.MainScope().launch {
                    startDownloads(ctx, urls, mode, shared)
                    close()
                }
            }
        }
    }

    private fun close() {
        finish()
        @Suppress("DEPRECATION") overridePendingTransition(0, 0)
    }

    private fun toast(id: Int) = Toast.makeText(applicationContext, id, Toast.LENGTH_SHORT).show()

    companion object {
        const val EXTRA_MODE = "nj_mode"
        const val MODE_VIDEO = "video"
        const val MODE_AUDIO = "audio"
        const val MODE_STATUS = "status"

        /**
         * Reiht die Links ein (mit „Schon geladen?“-Prüfung), zeigt die Bestätigung und wartet, bis der
         * Download-Dienst läuft (3.4.2: Android 12+ verbietet den Start aus dem Hintergrund). Seit 4.21.0 auch
         * vom Teilen-Blatt genutzt. Gibt true zurück, wenn etwas Neues gestartet wurde.
         */
        suspend fun startDownloads(ctx: android.content.Context, urls: List<String>, mode: String, shared: Boolean): Boolean {
            // „Schon geladen?“ – Daten sparen (3.2.0)
            val dup = runCatching { com.junkfood.seal.ui.page.nj.NjQuick.alreadyDownloaded(urls) }.getOrDefault(emptyList())
            val dupUrls = dup.map { it.videoUrl }.toSet()
            val fresh = urls.filter { u -> dup.none { d -> com.junkfood.seal.ui.page.nj.NjQuick.sameUrl(d.videoUrl, u) } }
            if (fresh.isEmpty()) {
                Toast.makeText(ctx, ctx.getString(R.string.nj_dup_quick, dup.first().videoTitle), Toast.LENGTH_LONG).show()
            } else {
                val downloader = KoinJavaComponent.get<DownloaderV2>(DownloaderV2::class.java)
                when (mode) {
                    MODE_AUDIO -> NjDownloads.enqueueAudio(downloader, fresh)
                    else -> {
                        if (mode == MODE_STATUS) com.junkfood.seal.ui.page.nj.NjQuick.markForStatus(fresh)
                        NjDownloads.enqueueVideo(downloader, fresh, com.junkfood.seal.ui.page.nj.NjDataSaver.quality(ctx), NJ_SUBTITLES.getBoolean(), rememberQuality = !com.junkfood.seal.ui.page.nj.NjDataSaver.active(ctx))
                    }
                }
                // 4.21.0: Nutzung melden – Android stellt die Direktziele dann weiter oben im Teilen-Menü dar
                com.junkfood.seal.ui.page.nj.NjDirectShare.reportUsed(ctx, audio = mode == MODE_AUDIO)
                Toast.makeText(
                    ctx,
                    when {
                        mode == MODE_STATUS -> R.string.nj_quick_status_queued
                        // 4.18.0: aus dem Teilen-Menü – klare Bestätigung ohne die App zu öffnen
                        shared && mode == MODE_AUDIO -> R.string.nj_ds_started_audio
                        shared -> R.string.nj_ds_started_video
                        else -> R.string.nj_added_to_queue
                    },
                    Toast.LENGTH_SHORT,
                ).show()
            }
            if (dupUrls.isNotEmpty() && fresh.isNotEmpty()) Toast.makeText(ctx, R.string.nj_dup_some_skipped, Toast.LENGTH_SHORT).show()
            // 3.4.2: Erst schließen, wenn der Download-Dienst läuft.
            if (fresh.isNotEmpty()) {
                App.startService()
                var waited = 0
                while (!App.isServiceRunning && waited < 3000) { kotlinx.coroutines.delay(100); waited += 100 }
            }
            return fresh.isNotEmpty()
        }
    }
}

/** Teilen-Ziele mit einem Tipp (3.2.0): „NJ · Video“, „NJ · Audio MP3“, „NJ · Für WhatsApp-Status“. */
class NjShareVideoActivity : NjPasteActivity() {
    override val fixedMode: String? = MODE_VIDEO
}

class NjShareAudioActivity : NjPasteActivity() {
    override val fixedMode: String? = MODE_AUDIO
}

class NjShareStatusActivity : NjPasteActivity() {
    override val fixedMode: String? = MODE_STATUS
}

/** Kachel in den Schnelleinstellungen: lädt den kopierten Link als Video herunter. */
class NjTileService : android.service.quicksettings.TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            state = android.service.quicksettings.Tile.STATE_INACTIVE
            label = getString(R.string.nj_tile_label)
            if (android.os.Build.VERSION.SDK_INT >= 29) subtitle = getString(R.string.nj_tile_sub)
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val intent =
            android.content.Intent(this, NjPasteActivity::class.java)
                .putExtra(NjPasteActivity.EXTRA_MODE, NjPasteActivity.MODE_VIDEO)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        if (android.os.Build.VERSION.SDK_INT >= 34) {
            val pi =
                android.app.PendingIntent.getActivity(
                    this,
                    7,
                    intent,
                    android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
                )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }
}

/**
 * 4.11.0: Text markieren (in jeder App) → Menü „نزّل بـ NJ Video“. Öffnet die App mit dem Link
 * (Download-Karte mit Video/Audio-Auswahl) – kein Kopieren nötig.
 */
class NjProcessTextActivity : Activity() {
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        val text = intent?.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString().orEmpty()
        val urls = findURLsFromString(text)
        if (urls.isEmpty()) {
            Toast.makeText(applicationContext, R.string.nj_widget_no_link, Toast.LENGTH_SHORT).show()
        } else {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .setAction(Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, urls.joinToString("\n"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        }
        finish()
        @Suppress("DEPRECATION") overridePendingTransition(0, 0)
    }
}
