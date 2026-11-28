package com.junkfood.seal

import android.app.Activity
import android.app.PendingIntent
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

/** Widget auf dem Startbildschirm: „Video“ oder „Audio“ lädt den kopierten Link sofort. */
class NjWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.nj_widget)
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

/**
 * Unsichtbare Aktivität: Android erlaubt das Lesen der Zwischenablage nur einer App im
 * Vordergrund. Sie liest den Link, reiht den Download ein und schließt sich sofort wieder.
 */
class NjPasteActivity : Activity() {
    private var handled = false

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus || handled) return
        handled = true
        val clip =
            runCatching {
                    (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager)
                        .primaryClip
                        ?.getItemAt(0)
                        ?.coerceToText(this)
                        ?.toString()
                }
                .getOrNull()
                .orEmpty()
        val urls = findURLsFromString(clip)
        when {
            urls.isEmpty() -> toast(R.string.nj_widget_no_link)
            !PreferenceUtil.isNetworkAvailableForDownload() -> toast(R.string.nj_widget_no_wifi)
            else -> {
                val downloader = KoinJavaComponent.get<DownloaderV2>(DownloaderV2::class.java)
                if (intent.getStringExtra(EXTRA_MODE) == MODE_AUDIO)
                    NjDownloads.enqueueAudio(downloader, urls)
                else
                    NjDownloads.enqueueVideo(downloader, urls, NjQuality.last(), NJ_SUBTITLES.getBoolean())
                toast(R.string.nj_added_to_queue)
            }
        }
        finish()
        @Suppress("DEPRECATION") overridePendingTransition(0, 0)
    }

    private fun toast(id: Int) = Toast.makeText(applicationContext, id, Toast.LENGTH_SHORT).show()

    companion object {
        const val EXTRA_MODE = "nj_mode"
        const val MODE_VIDEO = "video"
        const val MODE_AUDIO = "audio"
    }
}
