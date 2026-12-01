package com.junkfood.seal.ui.page.nj

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.RemoteViews
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.junkfood.seal.MainActivity
import com.junkfood.seal.R
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import java.util.concurrent.TimeUnit

/** Automatisches Speichern neuer WhatsApp-Status und Aktualisierung des Status-Widgets. */
object NjStatusAuto {
    private const val KEY = "nj_status_autosave"
    private const val WORK = "nj_status_auto"

    fun enabled() = runCatching { KEY.getBoolean() }.getOrDefault(false)

    fun set(context: Context, on: Boolean) {
        KEY.updateBoolean(on)
        schedule(context)
    }

    /** Alle 15 Minuten prüfen (Minimum von Android), solange Auto-Speichern an ist oder ein Widget existiert. */
    fun schedule(context: Context) {
        val wm = WorkManager.getInstance(context)
        if (enabled() || NjStatusWidgetProvider.hasWidgets(context))
            wm.enqueueUniquePeriodicWork(
                WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<NjStatusWorker>(15, TimeUnit.MINUTES).build(),
            )
        else wm.cancelUniqueWork(WORK)
    }

    fun runNow(context: Context, saveAll: Boolean = false) {
        WorkManager.getInstance(context)
            .enqueueUniqueWork(
                WORK + "_now",
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<NjStatusWorker>().setInputData(workDataOf("saveAll" to saveAll)).build(),
            )
    }

    private const val LOG = "nj_status_log"

    /** Letzter Lauf im Hintergrund: Zeit|gefunden|gespeichert|Fehler */
    fun log(time: Long, found: Int, saved: Int, error: String) =
        runCatching { com.junkfood.seal.util.PreferenceUtil.run { LOG.updateString("$time|$found|$saved|${error.take(120)}") } }

    data class LastRun(val time: Long, val found: Int, val saved: Int, val error: String)

    fun lastRun(): LastRun? =
        runCatching {
                com.junkfood.seal.util.PreferenceUtil.run { LOG.getString() }.split('|', limit = 4).takeIf { it.size == 4 }?.let {
                    LastRun(it[0].toLong(), it[1].toInt(), it[2].toInt(), it[3])
                }
            }
            .getOrNull()

    /** Darf die App im Hintergrund arbeiten (Akku-Optimierung aus)? */
    fun batteryOk(context: Context): Boolean =
        runCatching { (context.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager).isIgnoringBatteryOptimizations(context.packageName) }
            .getOrDefault(true)

    fun requestBattery(context: Context) {
        runCatching {
            context.startActivity(
                Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, android.net.Uri.parse("package:" + context.packageName))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    /** Alle aktuellen Status aus den freigegebenen Ordnern (neueste zuerst). */
    fun current(context: Context): List<NjStatusItem> =
        NjStatusSource.entries.flatMap { s -> NjStatuses.treeUri(context, s)?.let { NjStatuses.list(context, it) } ?: emptyList() }
            .sortedByDescending { it.modified }
}

class NjStatusWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        var saved = 0
        var found = 0
        var error = ""
        try {
            val withAccess = NjStatusSource.entries.filter { NjStatuses.treeUri(ctx, it) != null }
            if (withAccess.isEmpty()) error = "no_access"
            val items = NjStatusAuto.current(ctx)
            found = items.size
            if (NjStatusAuto.enabled() || inputData.getBoolean("saveAll", false))
                items.filterNot { NjStatuses.isSaved(it) }.forEach { if (NjStatuses.save(ctx, it) != null) saved++ }
            runCatching { NjStatusWidgetProvider.render(ctx, items) }
        } catch (t: Throwable) {
            error = t.javaClass.simpleName + ": " + (t.message ?: "")
        }
        NjStatusAuto.log(System.currentTimeMillis(), found, saved, error)
        return Result.success()
    }
}

/** Widget „WhatsApp-Status“: die drei neuesten Status, Anzahl der ungespeicherten und „Alle speichern“. */
class NjStatusWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        render(context, null)
        NjStatusAuto.schedule(context)
        NjStatusAuto.runNow(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_SAVE_ALL) {
            android.widget.Toast.makeText(context.applicationContext, R.string.nj_ws_saving, android.widget.Toast.LENGTH_SHORT).show()
            NjStatusAuto.runNow(context, saveAll = true)
        }
    }

    override fun onDisabled(context: Context) = NjStatusAuto.schedule(context)

    companion object {
        const val ACTION_SAVE_ALL = "com.nawrasjessri.njvideo.STATUS_SAVE_ALL"
        const val EXTRA_OPEN_STATUS = "nj_open_status"

        fun hasWidgets(context: Context) =
            runCatching {
                    AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, NjStatusWidgetProvider::class.java)).isNotEmpty()
                }
                .getOrDefault(false)

        private fun thumb(context: Context, item: NjStatusItem): Bitmap? =
            runCatching {
                    if (item.isVideo) NjStatuses.videoThumb(context, item.uri).first
                    else
                        context.contentResolver.openInputStream(item.uri)?.use {
                            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 4 })
                        }
                }
                .getOrNull()
                ?.let { b ->
                    // klein halten (Widget-Grenze für Bitmaps)
                    val w = 240
                    Bitmap.createScaledBitmap(b, w, (w * b.height / b.width.coerceAtLeast(1)).coerceIn(120, 420), true)
                }

        fun render(context: Context, items: List<NjStatusItem>?) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, NjStatusWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val views = RemoteViews(context.packageName, R.layout.nj_widget_status)
            val open =
                PendingIntent.getActivity(
                    context,
                    21,
                    Intent(context, MainActivity::class.java)
                        .putExtra(EXTRA_OPEN_STATUS, true)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            val save =
                PendingIntent.getBroadcast(
                    context,
                    22,
                    Intent(context, NjStatusWidgetProvider::class.java).setAction(ACTION_SAVE_ALL),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            views.setOnClickPendingIntent(R.id.nj_ws_open, open)
            listOf(R.id.nj_ws_t1, R.id.nj_ws_t2, R.id.nj_ws_t3).forEach { views.setOnClickPendingIntent(it, open) }
            views.setOnClickPendingIntent(R.id.nj_ws_save, save)
            if (items != null) {
                val unsaved = items.count { !NjStatuses.isSaved(it) }
                views.setTextViewText(R.id.nj_ws_count, if (items.isEmpty()) "" else context.getString(R.string.nj_ws_new, unsaved))
                listOf(R.id.nj_ws_t1, R.id.nj_ws_t2, R.id.nj_ws_t3).forEachIndexed { i, id ->
                    val b = items.getOrNull(i)?.let { thumb(context, it) }
                    if (b != null) views.setImageViewBitmap(id, b) else views.setImageViewResource(id, android.R.color.transparent)
                }
            }
            manager.updateAppWidget(ids, views)
        }
    }
}
