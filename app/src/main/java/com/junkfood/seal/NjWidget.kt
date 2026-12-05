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

/** Widget „Einfügen & Laden“ mit beiden Tasten (Video und Audio). */
class NjWidgetProvider : NjBaseWidgetProvider(R.layout.nj_widget)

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
