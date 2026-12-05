package com.junkfood.seal.ui.page.nj

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import com.junkfood.seal.MainActivity
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.PreferenceUtil.updateString
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import org.koin.java.KoinJavaComponent

/**
 * Schnelle Wege (3.2.0): „Schon geladen?“, Aktionen in der Fertig-Benachrichtigung,
 * „Für Status“ (laden → automatisch in Status-Teile schneiden) und Akku-Schutz.
 */
object NjQuick {
    private const val STATUS_URLS = "nj_quick_status_urls"
    const val STATUS_SECS = "nj_quick_status_secs"
    private const val CHANNEL = "nj_quick"

    /** Links merken, die nach dem Download automatisch in Status-Teile geschnitten werden. */
    fun markForStatus(urls: List<String>) {
        val cur = STATUS_URLS.getString("").split('\n').filter { it.isNotBlank() }
        STATUS_URLS.updateString((cur + urls).takeLast(30).joinToString("\n"))
    }

    private fun takeStatus(url: String): Boolean {
        val cur = STATUS_URLS.getString("").split('\n').filter { it.isNotBlank() }
        if (url !in cur) return false
        STATUS_URLS.updateString((cur - url).joinToString("\n"))
        return true
    }

    private fun norm(u: String) = u.trim().removeSuffix("/").substringBefore("&si=").substringBefore("?si=")
        .replace("://m.", "://").replace("://www.", "://").replace("youtu.be/", "youtube.com/watch?v=")

    fun sameUrl(a: String, b: String) = norm(a) == norm(b)

    /** Bereits geladene Einträge (Datei noch vorhanden) zu den Links. */
    suspend fun alreadyDownloaded(urls: List<String>): List<DownloadedVideoInfo> {
        val wanted = urls.map(::norm).toSet()
        return runCatching { DatabaseUtil.getHistoryList() }.getOrDefault(emptyList())
            .filter { norm(it.videoUrl) in wanted && File(it.videoPath).exists() }
            .distinctBy { it.videoUrl }
    }

    suspend fun infoForPath(path: String): DownloadedVideoInfo? =
        runCatching { DatabaseUtil.getHistoryList() }.getOrDefault(emptyList()).lastOrNull { it.videoPath == path }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= 26)
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.nj_quick_channel), NotificationManager.IMPORTANCE_DEFAULT)
            )
    }

    private fun actionIntent(context: Context, code: Int, action: String, paths: List<String>): PendingIntent =
        PendingIntent.getActivity(
            context,
            code,
            Intent(context, NjNotifyActionActivity::class.java)
                .putExtra(NjNotifyActionActivity.EXTRA_ACTION, action)
                .putStringArrayListExtra(NjNotifyActionActivity.EXTRA_PATHS, ArrayList(paths))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    /** Knöpfe für die Fertig-Benachrichtigung: WhatsApp · Für Status · Abspielen. */
    fun completionActions(context: Context, path: String, notificationId: Int): List<NotificationCompat.Action> {
        val base = notificationId * 10
        val list = mutableListOf(
            NotificationCompat.Action(0, context.getString(R.string.nj_n_whatsapp), actionIntent(context, base + 1, NjNotifyActionActivity.WA, listOf(path))),
        )
        if (isVideoPath(path))
            list += NotificationCompat.Action(0, context.getString(R.string.nj_n_status), actionIntent(context, base + 2, NjNotifyActionActivity.SPLIT, listOf(path)))
        list += NotificationCompat.Action(0, context.getString(R.string.nj_n_play), actionIntent(context, base + 3, NjNotifyActionActivity.PLAY, listOf(path)))
        return list
    }

    /** Nach jedem erfolgreichen Download aufrufen. */
    @OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
    fun onCompleted(context: Context, url: String, path: String?, title: String) {
        if (path == null || !takeStatus(url) || !isVideoPath(path)) return
        GlobalScope.launch(Dispatchers.IO) {
            val secs = STATUS_SECS.getInt(60).takeIf { it in listOf(30, 60, 90) } ?: 60
            val res = NjStatusSplit.run(context, path, title, secs)
            ensureChannel(context)
            val id = (System.currentTimeMillis() % 100000).toInt() + 7000
            val b = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_seal)
                .setAutoCancel(true)
                .setContentTitle(title)
            if (res != null) {
                val paths = res.second.map { it.absolutePath }
                b.setContentText(context.getString(R.string.nj_n_status_ready, paths.size))
                    .setContentIntent(actionIntent(context, id * 10 + 4, NjNotifyActionActivity.WA, paths))
                    .addAction(0, context.getString(R.string.nj_send_all_wa), actionIntent(context, id * 10 + 5, NjNotifyActionActivity.WA, paths))
            } else b.setContentText(context.getString(R.string.nj_tool_failed))
            runCatching { NotificationManagerCompatHolder.notify(context, id, b.build()) }
        }
    }

    private object NotificationManagerCompatHolder {
        @android.annotation.SuppressLint("MissingPermission")
        fun notify(context: Context, id: Int, n: android.app.Notification) =
            androidx.core.app.NotificationManagerCompat.from(context).notify(id, n)
    }
}

/** Unsichtbare Aktivität für die Knöpfe der Benachrichtigung (Android erlaubt keine Trampoline über Broadcasts). */
class NjNotifyActionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val paths = intent.getStringArrayListExtra(EXTRA_PATHS).orEmpty().filter { File(it).exists() }
        runCatching {
            when (intent.getStringExtra(EXTRA_ACTION)) {
                WA -> njShareMany(this, paths, whatsapp = true)
                SPLIT -> paths.firstOrNull()?.let {
                    startActivity(Intent(this, MainActivity::class.java).putExtra(EXTRA_SPLIT_PATH, it).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
                }
                PLAY -> paths.firstOrNull()?.let {
                    startActivity(Intent(this, MainActivity::class.java).putExtra(EXTRA_PLAY_PATH, it).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
                }
            }
        }
        finish()
        @Suppress("DEPRECATION") overridePendingTransition(0, 0)
    }

    companion object {
        const val EXTRA_ACTION = "nj_n_action"
        const val EXTRA_PATHS = "nj_n_paths"
        const val EXTRA_SPLIT_PATH = "nj_split_path"
        const val EXTRA_PLAY_PATH = "nj_play_path"
        const val WA = "wa"
        const val SPLIT = "split"
        const val PLAY = "play"
    }
}

/**
 * Akku-Schutz: Bei niedrigem Akku (Android-Meldung „Akku schwach“, ca. 15 %) ohne Ladegerät
 * werden laufende Downloads pausiert und beim Anschließen des Ladegeräts fortgesetzt.
 */
object NjBatteryGuard {
    private const val ON = "nj_battery_guard"
    private val paused = mutableSetOf<Task>()

    fun enabled() = runCatching { ON.getBoolean(true) }.getOrDefault(true)
    fun setEnabled(v: Boolean) = ON.updateBoolean(v)

    fun register(context: Context) {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_LOW)
            addAction(Intent.ACTION_BATTERY_OKAY)
            addAction(Intent.ACTION_POWER_CONNECTED)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                runCatching {
                    val downloader = KoinJavaComponent.get<DownloaderV2>(DownloaderV2::class.java)
                    when (i.action) {
                        Intent.ACTION_BATTERY_LOW -> if (enabled() && !charging(c)) {
                            val running = downloader.getTaskStateMap().filter { (_, s) ->
                                s.downloadState is Task.DownloadState.Running || s.downloadState is Task.DownloadState.FetchingInfo
                            }.keys
                            running.forEach { if (downloader.cancel(it)) paused += it }
                            if (running.isNotEmpty())
                                android.widget.Toast.makeText(c, R.string.nj_battery_paused, android.widget.Toast.LENGTH_LONG).show()
                        }
                        Intent.ACTION_POWER_CONNECTED, Intent.ACTION_BATTERY_OKAY -> {
                            if (paused.isNotEmpty()) {
                                paused.toList().forEach { downloader.restart(it) }
                                paused.clear()
                                android.widget.Toast.makeText(c, R.string.nj_battery_resumed, android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }
        }
        if (Build.VERSION.SDK_INT >= 33) context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else context.registerReceiver(receiver, filter)
    }

    private fun charging(c: Context): Boolean =
        (c.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager)?.isCharging ?: false
}
