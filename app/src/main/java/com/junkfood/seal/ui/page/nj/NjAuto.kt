package com.junkfood.seal.ui.page.nj

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getLong
import com.junkfood.seal.util.PreferenceUtil.updateLong
import com.junkfood.seal.util.UpdateUtil
import com.junkfood.seal.util.YT_DLP_AUTO_UPDATE
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 3.4.0: Download-Werkzeug (yt-dlp) bleibt von selbst aktuell.
 * - einmal täglich im Hintergrund, nur im WLAN (WorkManager)
 * - scheitert ein Download, weil das Werkzeug veraltet ist, wird es aktualisiert und der Download einmal neu gestartet
 */
object NjAutoUpdate {
    private const val WORK = "nj_ytdlp_daily"
    private const val LAST = "nj_ytdlp_auto_last"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val healed = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    fun enabled() = runCatching { YT_DLP_AUTO_UPDATE.getBoolean() }.getOrDefault(true)

    fun schedule(context: Context) {
        val wm = WorkManager.getInstance(context)
        if (!enabled()) {
            wm.cancelUniqueWork(WORK)
            return
        }
        wm.enqueueUniquePeriodicWork(
            WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<NjYtdlpWorker>(1, TimeUnit.DAYS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).setRequiresBatteryNotLow(true).build())
                .build(),
        )
    }

    private const val APP_VER = "nj_ytdlp_app_ver"

    /**
     * 4.3.1: Erster Start nach einem App-Update → yt-dlp sofort still prüfen/aktualisieren (jedes Netz),
     * damit der erste Download nach dem Update nicht an einem veralteten Werkzeug scheitert.
     */
    fun afterAppUpdate(context: Context) {
        if (!enabled()) return
        val code = runCatching {
            val pi = context.packageManager.getPackageInfo(context.packageName, 0)
            if (android.os.Build.VERSION.SDK_INT >= 28) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
        }.getOrNull() ?: return
        val last = APP_VER.getLong(0L)
        if (last == code) return
        scope.launch {
            // 0 = Erstinstallation: auch dann prüfen; erst nach erfolgreichem Lauf merken
            if (updateNow(force = true)) APP_VER.updateLong(code)
        }
    }

    /** Aktualisiert höchstens einmal pro Stunde (mehrere Fehler gleichzeitig → ein Update). */
    suspend fun updateNow(force: Boolean = false): Boolean = mutex.withLock {
        val now = System.currentTimeMillis()
        if (!force && now - LAST.getLong(0L) < TimeUnit.HOURS.toMillis(1)) return@withLock true
        val ok = runCatching { UpdateUtil.updateYtDlp() }.isSuccess
        if (ok) LAST.updateLong(now)
        ok
    }

    /**
     * Nach einem Fehler aufrufen. Liegt es vermutlich am veralteten Werkzeug, wird es aktualisiert und [restart]
     * einmal pro Aufgabe ausgeführt.
     */
    fun heal(taskId: String, throwable: Throwable, restart: () -> Unit) {
        if (!enabled()) return
        val err = NjError.of(throwable)
        if (err != NjError.Outdated && err != NjError.Bot && err != NjError.Unknown && err != NjError.Unsupported) return
        if (!healed.add(taskId)) return
        scope.launch {
            if (updateNow()) runCatching { restart() }
        }
    }
}

class NjYtdlpWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        // 4.9.0: neue App-Version im WLAN vorladen und mit „ثبّت“ melden
        runCatching { NjUpdate.backgroundCheck(applicationContext) }
        runCatching { NjQuickBar.restore(applicationContext) }
        if (!NjAutoUpdate.enabled()) return Result.success()
        NjAutoUpdate.updateNow(force = true)
        return Result.success()
    }
}

/** 3.4.0: „Später laden“ – Links warten auf WLAN oder auf die Nacht (ab 23 Uhr) und starten dann von selbst. */
object NjLater {
    private const val KEY = "nj_later_queue"
    const val MODE_WIFI = "wifi"
    const val MODE_NIGHT = "night"

    data class Item(val url: String, val audio: Boolean, val quality: Int, val mode: String, val added: Long)

    val items = kotlinx.coroutines.flow.MutableStateFlow<List<Item>>(emptyList())

    private fun load(): List<Item> = runCatching {
        val arr = org.json.JSONArray(com.junkfood.seal.util.PreferenceUtil.run { KEY.getString("[]") })
        (0 until arr.length()).map { i ->
            arr.getJSONObject(i).run { Item(getString("u"), optBoolean("a"), optInt("q", 4), optString("m", MODE_WIFI), optLong("t")) }
        }
    }.getOrDefault(emptyList())

    private fun save(list: List<Item>) {
        val arr = org.json.JSONArray()
        list.forEach { arr.put(org.json.JSONObject().put("u", it.url).put("a", it.audio).put("q", it.quality).put("m", it.mode).put("t", it.added)) }
        com.junkfood.seal.util.PreferenceUtil.run { KEY.updateString(arr.toString()) }
        items.value = list
    }

    fun refresh() { items.value = load() }

    fun add(context: Context, urls: List<String>, audio: Boolean, quality: NjQuality, mode: String) {
        val now = System.currentTimeMillis()
        val cur = load().filterNot { i -> urls.any { NjQuick.sameUrl(i.url, it) } }
        save(cur + urls.map { Item(it, audio, quality.code, mode, now) })
        schedule(context)
    }

    fun remove(item: Item) = save(load().filterNot { it.url == item.url && it.added == item.added })

    /** Sofort laden (Knopf in der Liste). */
    fun startNow(item: Item) {
        remove(item)
        start(listOf(item))
    }

    private fun start(list: List<Item>) {
        val downloader = org.koin.java.KoinJavaComponent.get<com.junkfood.seal.download.DownloaderV2>(com.junkfood.seal.download.DownloaderV2::class.java)
        list.forEach { i ->
            if (i.audio) NjDownloads.enqueueAudio(downloader, listOf(i.url))
            else NjDownloads.enqueueVideo(downloader, listOf(i.url), NjQuality.entries.firstOrNull { it.code == i.quality } ?: NjQuality.Q720, rememberQuality = false)
        }
    }

    fun schedule(context: Context) {
        refresh()
        val wm = WorkManager.getInstance(context)
        val list = items.value
        fun work(mode: String, delayMs: Long, net: NetworkType) {
            val name = "nj_later_$mode"
            if (list.none { it.mode == mode }) { wm.cancelUniqueWork(name); return }
            wm.enqueueUniqueWork(
                name,
                androidx.work.ExistingWorkPolicy.REPLACE,
                androidx.work.OneTimeWorkRequestBuilder<NjLaterWorker>()
                    .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                    .setInputData(androidx.work.workDataOf("mode" to mode))
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(net).build())
                    .build(),
            )
        }
        work(MODE_WIFI, 0, NetworkType.UNMETERED)
        work(MODE_NIGHT, delayToNight(), NetworkType.CONNECTED)
    }

    /** Zeit bis 23:00 (läuft es schon nach 23 Uhr oder vor 6 Uhr → sofort). */
    fun delayToNight(now: java.util.Calendar = java.util.Calendar.getInstance()): Long {
        val h = now.get(java.util.Calendar.HOUR_OF_DAY)
        if (h >= 23 || h < 6) return 0
        val t = (now.clone() as java.util.Calendar).apply {
            set(java.util.Calendar.HOUR_OF_DAY, 23); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }
        return t.timeInMillis - now.timeInMillis
    }

    /** Vom Worker: alle Einträge dieser Art starten. */
    fun runMode(context: Context, mode: String): Int {
        val all = load()
        val due = all.filter { it.mode == mode }
        if (due.isEmpty()) return 0
        save(all - due.toSet())
        start(due)
        runCatching {
            val nm = androidx.core.app.NotificationManagerCompat.from(context)
            val n = androidx.core.app.NotificationCompat.Builder(context, "download_notification")
                .setSmallIcon(com.junkfood.seal.R.drawable.ic_stat_seal)
                .setContentTitle(context.getString(com.junkfood.seal.R.string.nj_later_started, due.size))
                .setAutoCancel(true)
                .build()
            if (androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED || android.os.Build.VERSION.SDK_INT < 33)
                nm.notify(7311, n)
        }
        return due.size
    }
}

class NjLaterWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val mode = inputData.getString("mode") ?: return Result.success()
        val n = kotlinx.coroutines.withContext(Dispatchers.Main) { NjLater.runMode(applicationContext, mode) }
        // 3.4.2: Prozess am Leben halten, solange geladen wird (höchstens ~9 Minuten Arbeitszeit)
        if (n > 0) {
            val downloader = org.koin.java.KoinJavaComponent.get<com.junkfood.seal.download.DownloaderV2>(com.junkfood.seal.download.DownloaderV2::class.java)
            fun busy() = downloader.getTaskStateMap().values.any {
                val st = it.downloadState
                st is com.junkfood.seal.download.Task.DownloadState.Running || st is com.junkfood.seal.download.Task.DownloadState.FetchingInfo ||
                    st == com.junkfood.seal.download.Task.DownloadState.Idle || st == com.junkfood.seal.download.Task.DownloadState.ReadyWithInfo
            }
            var t = 0
            kotlinx.coroutines.delay(2000)
            while (busy() && t < 530) { kotlinx.coroutines.delay(5000); t += 5 }
        }
        return Result.success()
    }
}

/** 3.4.0: Merkt sich pro Webseite, ob meist Video oder Audio geladen wird, und schlägt das beim nächsten Link vor. */
object NjHabits {
    private const val KEY = "nj_habits"

    fun host(url: String): String = runCatching {
        java.net.URI(url.trim()).host.orEmpty().lowercase().removePrefix("www.").removePrefix("m.").removePrefix("music.")
            .let { if (it == "youtu.be") "youtube.com" else it }
    }.getOrDefault("")

    private fun map(): org.json.JSONObject = runCatching { org.json.JSONObject(com.junkfood.seal.util.PreferenceUtil.run { KEY.getString("{}") }) }.getOrDefault(org.json.JSONObject())

    fun record(urls: List<String>, audio: Boolean) = runCatching {
        val m = map()
        urls.map(::host).filter { it.isNotEmpty() }.distinct().forEach { h ->
            val o = m.optJSONObject(h) ?: org.json.JSONObject()
            o.put(if (audio) "a" else "v", o.optInt(if (audio) "a" else "v") + 1)
            m.put(h, o)
        }
        com.junkfood.seal.util.PreferenceUtil.run { KEY.updateString(m.toString()) }
    }

    /** true = meist Audio (mind. 3 Downloads, ≥ 70 % Audio) – null = keine klare Gewohnheit. */
    fun prefersAudio(url: String): Boolean? = runCatching {
        val o = map().optJSONObject(host(url)) ?: return@runCatching null
        val a = o.optInt("a"); val v = o.optInt("v")
        when {
            a + v < 3 -> null
            a >= (a + v) * 0.7 -> true
            v >= (a + v) * 0.7 -> false
            else -> null
        }
    }.getOrNull()
}

/** 4.2.0: yt-dlp-Update absichern – bei kaputter neuer Version (Netzabbruch) die vorherige wiederherstellen. */
object NjYtdlpGuard {
    private fun current(context: Context): java.io.File? =
        java.io.File(context.noBackupFilesDir, "youtubedl-android").takeIf { it.exists() }
            ?.walkTopDown()?.maxDepth(4)?.firstOrNull { it.isFile && it.name == "yt-dlp" }

    fun backup(context: Context): java.io.File? =
        runCatching {
                val f = current(context) ?: return null
                val b = java.io.File(context.filesDir, "nj_ytdlp_backup")
                f.copyTo(b, overwrite = true)
                b
            }
            .getOrNull()

    /** Startet yt-dlp noch? (`--version`) */
    fun works(): Boolean =
        runCatching {
                val r = com.yausername.youtubedl_android.YoutubeDLRequest(emptyList<String>())
                r.addOption("--version")
                com.yausername.youtubedl_android.YoutubeDL.getInstance().execute(r, "nj_version_check").out.trim().matches(Regex("""\d{4}\.\d{2}\.\d{2}.*"""))
            }
            .getOrDefault(false)

    fun restoreIfBroken(context: Context, backup: java.io.File?) {
        backup ?: return
        if (works()) return
        runCatching { current(context)?.let { backup.copyTo(it, overwrite = true) } }
    }
}
