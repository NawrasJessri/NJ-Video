package com.junkfood.seal.ui.page.nj

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.junkfood.seal.MainActivity
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateString
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Ein Download, der auf WLAN wartet. */
data class NjWifiItem(val url: String, val audio: Boolean, val quality: Int, val subtitles: Boolean)

/**
 * Warteschlange „Bei WLAN laden“: Downloads werden bei mobilen Daten gespeichert und starten, sobald ein
 * WLAN (nicht getaktetes Netz) da ist. Android erlaubt Apps im Hintergrund nicht immer, selbst Downloads
 * zu starten – deshalb meldet sich NJ Video per Benachrichtigung, und beim Öffnen der App geht es sofort los.
 */
object NjWifiQueue {
    private const val KEY = "nj_wifi_queue"
    private const val WORK = "nj_wifi_queue"
    private const val CHANNEL = "nj_wifi_queue"
    private const val NOTIFICATION_ID = 4711

    /** Anzahl wartender Downloads (für die Anzeige). */
    val count = MutableStateFlow(0)

    fun items(): List<NjWifiItem> =
        runCatching {
                val arr = JSONArray(KEY.getString("[]"))
                (0 until arr.length()).map { i ->
                    arr.getJSONObject(i).run {
                        NjWifiItem(getString("url"), optBoolean("audio"), optInt("quality", NjQuality.Q720.code), optBoolean("subtitles"))
                    }
                }
            }
            .getOrDefault(emptyList())

    private fun save(list: List<NjWifiItem>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("url", it.url).put("audio", it.audio).put("quality", it.quality).put("subtitles", it.subtitles))
        }
        KEY.updateString(arr.toString())
        count.value = list.size
    }

    fun refresh() {
        count.value = items().size
    }

    fun add(context: Context, urls: List<String>, audio: Boolean, quality: NjQuality, subtitles: Boolean) {
        val known = items()
        val new = urls.filter { u -> known.none { it.url == u && it.audio == audio } }
            .map { NjWifiItem(it, audio, quality.code, subtitles) }
        save(known + new)
        schedule(context)
    }

    fun clear(context: Context) {
        save(emptyList())
        WorkManager.getInstance(context).cancelUniqueWork(WORK)
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    /** Startet alle wartenden Downloads (z. B. „Jetzt laden“ oder beim Öffnen der App im WLAN). */
    fun startAll(context: Context, downloader: DownloaderV2): Int {
        val list = items()
        if (list.isEmpty()) return 0
        list.groupBy { Triple(it.audio, it.quality, it.subtitles) }.forEach { (key, group) ->
            val urls = group.map { it.url }
            if (key.first) NjDownloads.enqueueAudio(downloader, urls)
            else
                NjDownloads.enqueueVideo(
                    downloader,
                    urls,
                    NjQuality.entries.firstOrNull { it.code == key.second } ?: NjQuality.Q720,
                    key.third,
                    rememberQuality = false,
                )
        }
        clear(context)
        return list.size
    }

    /** Beim Öffnen der App: im WLAN automatisch starten. */
    fun resumeIfOnWifi(context: Context, downloader: DownloaderV2): Int =
        if (items().isNotEmpty() && !NjDataSaver.metered(context)) startAll(context, downloader) else 0.also { refresh() }

    private fun schedule(context: Context) {
        val request =
            OneTimeWorkRequestBuilder<NjWifiWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build())
                .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE, request)
    }

    internal fun notifyReady(context: Context, n: Int) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.nj_wifi_channel), NotificationManager.IMPORTANCE_DEFAULT)
            )
        val open =
            PendingIntent.getActivity(
                context,
                47,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        val notification =
            NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_seal)
                .setContentTitle(context.getString(R.string.nj_wifi_ready_title))
                .setContentText(context.resources.getQuantityString(R.plurals.nj_wifi_ready_text, n, n))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification) }
    }
}

/** Läuft, sobald WLAN verfügbar ist, und meldet die wartenden Downloads. */
class NjWifiWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val n = NjWifiQueue.items().size
        if (n > 0) NjWifiQueue.notifyReady(applicationContext, n)
        return Result.success()
    }
}
