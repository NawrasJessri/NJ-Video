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

/** Gemeinsame Logik der drei Widgets: Tasten öffnen die unsichtbare Einfüge-Aktivität. */
abstract class NjBaseWidgetProvider(private val layout: Int) : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(context.packageName, layout)
        views.setOnClickPendingIntent(R.id.nj_widget_video, pending(context, NjPasteActivity.MODE_VIDEO, 1))
        views.setOnClickPendingIntent(R.id.nj_widget_audio, pending(context, NjPasteActivity.MODE_AUDIO, 2))
        ids.forEach { manager.updateAppWidget(it, views) }
    }

    private fun pending(context: Context, mode: String, code: Int): PendingIntent =
        PendingIntent.getActivity(
            context,
            code,
            Intent(context, NjPasteActivity::class.java)
                .putExtra(NjPasteActivity.EXTRA_MODE, mode)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}

/** 3.3.1: Glas-Widget 2×2 – Video, Audio, Status, Meine Downloads (mit Fortschrittsring). */
class NjWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = NjWidgetState.build(context)
        ids.forEach { manager.updateAppWidget(it, views) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        // Gerätesprache geändert → Texte neu setzen
        if (intent.action == Intent.ACTION_LOCALE_CHANGED) NjWidgetState.push(context)
    }
}

/**
 * Zustand des Haupt-Widgets: laufende Downloads (im Speicher) und der letzte fertige Download
 * (in den Einstellungen). Updates sind auf ~1 pro Sekunde gedrosselt.
 */
object NjWidgetState {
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

    fun push(context: Context) {
        runCatching {
            val m = AppWidgetManager.getInstance(context)
            val ids = m.getAppWidgetIds(android.content.ComponentName(context, NjWidgetProvider::class.java))
            if (ids.isNotEmpty()) { val v = build(context); ids.forEach { m.updateAppWidget(it, v) } }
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

    /** Texte in der App-Sprache (falls in NJ Video gewählt), sonst in der Gerätesprache. */
    private fun localized(context: Context): Context {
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

    fun build(context: Context): RemoteViews {
        val l = localized(context)
        val v = RemoteViews(context.packageName, R.layout.nj_widget)
        v.setOnClickPendingIntent(R.id.nj_widget_video, paste(context, NjPasteActivity.MODE_VIDEO, 1))
        v.setOnClickPendingIntent(R.id.nj_widget_audio, paste(context, NjPasteActivity.MODE_AUDIO, 2))
        v.setOnClickPendingIntent(R.id.nj_widget_status, paste(context, NjPasteActivity.MODE_STATUS, 3))
        v.setOnClickPendingIntent(
            R.id.nj_widget_dl,
            PendingIntent.getActivity(context, 4,
                Intent(context, MainActivity::class.java).putExtra("nj_open_downloads", true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
        )
        val tap = l.getString(R.string.nj_wg_tap)
        v.setTextViewText(R.id.nj_widget_hint, l.getString(R.string.nj_wg_hint))
        v.setTextViewText(R.id.nj_widget_video_label, l.getString(R.string.nj_wg_video))
        v.setTextViewText(R.id.nj_widget_audio_label, l.getString(R.string.nj_wg_audio))
        v.setTextViewText(R.id.nj_widget_status_label, l.getString(R.string.nj_wg_status))
        listOf(R.id.nj_widget_video_sub, R.id.nj_widget_audio_sub, R.id.nj_widget_status_sub).forEach { v.setTextViewText(it, tap) }
        v.setTextViewText(R.id.nj_widget_dl_label, l.getString(R.string.nj_wg_mine))
        v.setTextViewText(R.id.nj_widget_dl_sub, l.getString(R.string.nj_wg_open))
        val runs = running.values.toList()
        if (runs.isNotEmpty()) {
            val r = runs.first()
            v.setViewVisibility(R.id.nj_widget_dl_idle, android.view.View.GONE)
            v.setViewVisibility(R.id.nj_widget_dl_run, android.view.View.VISIBLE)
            v.setProgressBar(R.id.nj_widget_bar, 100, r.percent, false)
            v.setTextViewText(R.id.nj_widget_percent, l.getString(R.string.nj_wg_percent, r.percent))
            v.setTextViewText(R.id.nj_widget_running,
                l.getString(R.string.nj_wg_running) + if (runs.size > 1) " +" + (runs.size - 1) else "")
        } else {
            v.setViewVisibility(R.id.nj_widget_dl_run, android.view.View.GONE)
            v.setViewVisibility(R.id.nj_widget_dl_idle, android.view.View.VISIBLE)
        }
        return v
    }
}

/** Widget nur für Video. */
class NjVideoWidgetProvider : NjBaseWidgetProvider(R.layout.nj_widget_video)

/** Widget nur für Audio (MP3). */
class NjAudioWidgetProvider : NjBaseWidgetProvider(R.layout.nj_widget_audio)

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
            else -> {
                // „Schon geladen?“ – Daten sparen (3.2.0)
                val ctx = applicationContext
                val mode = mode()
                kotlinx.coroutines.MainScope().launch {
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
                        Toast.makeText(ctx, if (mode == MODE_STATUS) R.string.nj_quick_status_queued else R.string.nj_added_to_queue, Toast.LENGTH_SHORT).show()
                    }
                    if (dupUrls.isNotEmpty() && fresh.isNotEmpty()) Toast.makeText(ctx, R.string.nj_dup_some_skipped, Toast.LENGTH_SHORT).show()
                }
                close()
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
