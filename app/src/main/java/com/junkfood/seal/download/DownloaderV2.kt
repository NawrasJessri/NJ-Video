package com.junkfood.seal.download

import android.app.PendingIntent
import android.content.Context
import android.util.Log
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateMap
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.download.Task.DownloadState
import com.junkfood.seal.download.Task.DownloadState.Canceled
import com.junkfood.seal.download.Task.DownloadState.Completed
import com.junkfood.seal.download.Task.DownloadState.Error
import com.junkfood.seal.download.Task.DownloadState.FetchingInfo
import com.junkfood.seal.download.Task.DownloadState.Idle
import com.junkfood.seal.download.Task.DownloadState.ReadyWithInfo
import com.junkfood.seal.download.Task.DownloadState.Running
import com.junkfood.seal.download.Task.RestartableAction.Download
import com.junkfood.seal.download.Task.RestartableAction.FetchInfo
import com.junkfood.seal.download.Task.TypeInfo
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.NotificationUtil
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.VideoInfo
import com.yausername.youtubedl_android.YoutubeDL
import kotlin.collections.component1
import kotlin.collections.component2
import kotlin.collections.set
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent

private const val TAG = "DownloaderV2"

private const val MAX_CONCURRENCY = 3

interface DownloaderV2 {
    fun getTaskStateMap(): SnapshotStateMap<Task, Task.State>

    fun cancel(task: Task): Boolean

    fun cancel(taskId: String): Boolean {
        return getTaskStateMap().keys.find { it.id == taskId }?.let { cancel(it) } ?: false
    }

    fun restart(task: Task)

    /** Enqueue a [Task] with an empty [Task.State] */
    fun enqueue(task: Task)

    fun enqueue(task: Task, state: Task.State)

    fun enqueue(taskWithState: TaskFactory.TaskWithState) {
        val (task, state) = taskWithState
        enqueue(task, state)
    }

    fun remove(task: Task): Boolean
}

internal object FakeDownloaderV2 : DownloaderV2 {
    override fun getTaskStateMap(): SnapshotStateMap<Task, Task.State> {
        return mutableStateMapOf()
    }

    override fun cancel(task: Task): Boolean {
        return false
    }

    override fun restart(task: Task) {}

    override fun enqueue(task: Task) {}

    override fun enqueue(task: Task, state: Task.State) {}

    override fun remove(task: Task): Boolean {
        return true
    }
}

/**
 * TODO:
 *     - Notification
 *     - Custom commands
 *     - States for ViewModels
 */
@OptIn(FlowPreview::class)
class DownloaderV2Impl(private val appContext: Context) : DownloaderV2, KoinComponent {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val taskStateMap = mutableStateMapOf<Task, Task.State>()
    private val snapshotFlow = snapshotFlow { taskStateMap.toMap() }

    init {
        // 3.6.1: Ohne Compose-Oberfläche (Start über Widget/Teilen) Snapshot-Änderungen selbst melden,
        // sonst bleibt der Download nach dem Lesen der Infos stehen.
        NjSnapshotWake.start()
        scope.launch(Dispatchers.Default) {
            snapshotFlow
                .onEach { doYourWork() }
                .map { it.countRunning() }
                .distinctUntilChanged()
                .collect { if (it > 0) App.startService() else App.stopService() }
        }

        scope.launch(Dispatchers.IO) {
            // don't write before we read
            enqueueFromBackup()

            snapshotFlow
                .map { it.filter { it.value.downloadState !is Completed } }
                .distinctUntilChanged()
                .collect {
                    it.forEach { Log.d(TAG, it.value.viewState.title) }
                    PreferenceUtil.encodeTaskListBackup(it)
                }
        }
    }

    private fun enqueueFromBackup() {
        val taskList =
            PreferenceUtil.decodeTaskListBackup()
                .filter { it.value.downloadState !is Completed }
                .mapValues { (_, state) ->
                    val preState = state.downloadState
                    val downloadState =
                        when (preState) {
                            is FetchingInfo,
                            Idle -> {
                                Canceled(action = FetchInfo)
                            }
                            is Running -> {
                                Canceled(action = Download, progress = preState.progress)
                            }

                            ReadyWithInfo -> {
                                Canceled(action = Download, progress = null)
                            }
                            else -> {
                                preState
                            }
                        }
                    state.copy(downloadState = downloadState)
                }
        // 4.18.0: unterbrochene (nicht vom Nutzer abgebrochene) Aufgaben merken → nach dem Neustart fortsetzen
        runCatching {
            com.junkfood.seal.ui.page.nj.NjBootResume.markInterrupted(
                PreferenceUtil.decodeTaskListBackup().filter { (_, st) ->
                    st.downloadState.let { it is Running || it is FetchingInfo || it == Idle || it == ReadyWithInfo }
                }.keys.map { it.id }
            )
        }
        taskList.forEach(::enqueue)
    }

    private fun Map<Task, Task.State>.countRunning(): Int = count { (_, state) ->
        state.downloadState is Running || state.downloadState is FetchingInfo
    }

    override fun getTaskStateMap(): SnapshotStateMap<Task, Task.State> {
        return taskStateMap
    }

    /** 4.2.0: zweimal schnell auf „Laden“ getippt → nur ein Download (gleicher Link + gleiche Einstellungen). */
    private val recent = mutableMapOf<String, Long>()

    internal fun isDuplicateTap(task: Task, now: Long = System.currentTimeMillis()): Boolean {
        val key = task.id
        synchronized(recent) {
            recent.entries.removeAll { now - it.value > 4000 }
            if (recent.containsKey(key)) return true
            recent[key] = now
        }
        return taskStateMap.any { (t, st) ->
            t.id == task.id &&
                (st.downloadState is Idle || st.downloadState is Running || st.downloadState is FetchingInfo || st.downloadState is ReadyWithInfo)
        }
    }

    override fun enqueue(task0: Task) {
        // 4.9.0: Tracking-Anhänge (si, fbclid, igsh …) vor dem Laden entfernen
        val clean = com.junkfood.seal.ui.page.nj.NjLinkClean.clean(task0.url)
        val task = if (clean != task0.url && task0.type == TypeInfo.URL) Task(url = clean, type = task0.type, preferences = task0.preferences) else task0
        if (isDuplicateTap(task)) return
        // 4.9.0 (ي): derselbe Link lädt schon (auch mit anderen Einstellungen) → nicht doppelt laden
        if (task.type == TypeInfo.URL && taskStateMap.any { (t, st) ->
                t.type == TypeInfo.URL && t.url == task.url &&
                    (st.downloadState is Idle || st.downloadState is Running || st.downloadState is FetchingInfo || st.downloadState is ReadyWithInfo)
            }) {
            com.junkfood.seal.util.ToastUtil.makeToast(App.context.getString(R.string.nj_dup_running))
            return
        }
        com.junkfood.seal.ui.page.nj.NjStorage.warnOnce()
        taskStateMap +=
            task to Task.State(Idle, null, Task.ViewState(url = task.url, title = task.url))
    }

    override fun enqueue(task: Task, state: Task.State) {
        taskStateMap += task to state
    }

    /**
     * Noted the caller is responsible for stopping the [task] before removing it
     *
     * @return true if the task was removed
     */
    override fun remove(task: Task): Boolean {
        if (taskStateMap.contains(task)) {
            taskStateMap.remove(task)
            return true
        }
        return false
    }

    override fun cancel(task: Task): Boolean = task.cancelImpl()

    override fun restart(task: Task) {
        task.restartImpl()
    }

    private var Task.state: Task.State
        get() = taskStateMap[this]!!
        set(value) {
            taskStateMap[this] = value
        }

    private var Task.downloadState: DownloadState
        get() = state.downloadState
        set(value) {
            val prevState = state
            taskStateMap[this] = prevState.copy(downloadState = value)
        }

    private var Task.info: VideoInfo?
        get() = state.videoInfo
        set(value) {
            val prevState = state
            taskStateMap[this] = prevState.copy(videoInfo = value)
        }

    private var Task.viewState: Task.ViewState
        get() = state.viewState
        set(value) {
            val prevState = state
            taskStateMap[this] = prevState.copy(viewState = value)
        }

    private val Task.notificationId: Int
        get() = id.hashCode()

    /** 4.3.2: Rettung für Instagram/Threads/Telegram (NjRescue). true = Datei gespeichert, Aufgabe abgeschlossen. */
    private suspend fun Task.njRescue(): Boolean {
        if (!com.junkfood.seal.ui.page.nj.NjRescue.handles(url)) return false
        val saved =
            try {
                com.junkfood.seal.ui.page.nj.NjRescue.download(appContext, url, preferences.extractAudio)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                Log.w("NjRescue", "rescue failed", e)
                null
            } ?: return false
        viewState = viewState.copy(title = saved.title, uploader = saved.site, extractorKey = saved.site)
        downloadState = Completed(saved.path)
        runCatching { com.junkfood.seal.NjWidgetState.done(appContext, id, saved.path, saved.title) }
        runCatching { com.junkfood.seal.ui.page.nj.NjQuick.onCompleted(appContext, url, saved.path, saved.title) }
        NotificationUtil.finishNotification(
            notificationId,
            title = saved.title,
            text = appContext.getString(R.string.download_finish_notification),
            intent = FileUtil.createIntentForOpeningFile(saved.path)?.let { PendingIntent.getActivity(appContext, 0, it, PendingIntent.FLAG_IMMUTABLE) },
        )
        return true
    }

    /** Processes pending tasks, prioritizing downloads. */
    private fun doYourWork() {
        if (taskStateMap.countRunning() >= MAX_CONCURRENCY) return

        // 4.25.0: vom Nutzer verschobene Reihenfolge zuerst, sonst wie bisher (Downloads vor Infoabruf)
        taskStateMap.entries
            .filter { (_, state) -> state.downloadState == ReadyWithInfo || state.downloadState == Idle }
            .sortedWith(
                compareBy<Map.Entry<Task, Task.State>>(
                    { com.junkfood.seal.ui.page.nj.NjQueueOrder.rank(it.key.id) },
                    { it.value.downloadState },
                )
            )
            .firstOrNull()
            ?.let { (task, state) ->
                when (state.downloadState) {
                    Idle -> task.prepare()
                    ReadyWithInfo -> task.download()
                    else -> {
                        throw IllegalStateException()
                    }
                }
            }
    }

    private fun Task.prepare() {
        check(downloadState == Idle)
        if (type is TypeInfo.CustomCommand) {
            execute()
        } else {
            fetchInfo()
        }
    }

    private fun Task.fetchInfo() {
        check(downloadState == Idle)
        val task = this
        val taskInfo = task.type
        val playlistIndex = if (taskInfo is TypeInfo.Playlist) taskInfo.index else null
        scope
            .launch(Dispatchers.Default) {
                DownloadUtil.fetchVideoInfoFromUrl(
                        url = url,
                        playlistIndex = playlistIndex,
                        preferences = preferences,
                        taskKey = id,
                    )
                    .onSuccess {
                        info = it
                        downloadState = ReadyWithInfo
                        viewState = Task.ViewState.fromVideoInfo(it)
                    }
                    .onFailure { throwable ->
                        if (throwable is YoutubeDL.CanceledException) {
                            return@onFailure
                        }
                        // 4.3.2: Instagram/Threads selbst laden, wenn yt-dlp scheitert
                        if (task.njRescue()) return@onFailure
                        task.downloadState = Error(throwable = com.junkfood.seal.ui.page.nj.NjRescue.explain(url, throwable), action = FetchInfo)
                        com.junkfood.seal.ui.page.nj.NjSmartDl.onFailure(id, throwable) { task.restartImpl() }
                        NotificationUtil.notifyError(
                            title = viewState.title,
                            textId = R.string.download_error_msg,
                            notificationId = notificationId,
                            report = throwable.stackTraceToString(),
                        )
                    }
            }
            .also { job -> downloadState = FetchingInfo(job = job, taskId = id) }
    }

    private fun Task.download() {
        check(downloadState == ReadyWithInfo && info != null)
        if (type is TypeInfo.CustomCommand) {
            execute()
            return
        }
        scope
            .launch(Dispatchers.Default) {
                DownloadUtil.downloadVideo(
                        videoInfo = info,
                        taskId = id,
                        downloadPreferences = preferences,
                        progressCallback = { progressPercentage, _, text ->
                            val progress = progressPercentage / 100f
                            when (val preState = downloadState) {
                                is Running -> {
                                    downloadState =
                                        preState.copy(progress = progress, progressText = text)
                                    NotificationUtil.notifyProgress(
                                        notificationId = notificationId,
                                        progress = progressPercentage.toInt(),
                                        text = text,
                                        title = viewState.title,
                                        taskId = id,
                                    )
                                    runCatching { com.junkfood.seal.NjWidgetState.progress(appContext, id, viewState.title, progressPercentage.toInt()) }
                                }
                                else -> {}
                            }
                        },
                    )
                    .onSuccess { pathList ->
                        downloadState = Completed(pathList.firstOrNull())
                        runCatching { com.junkfood.seal.NjWidgetState.done(appContext, id, pathList.firstOrNull(), viewState.title) }
                        runCatching {
                            com.junkfood.seal.ui.page.nj.NjQuick.onCompleted(appContext, url, pathList.firstOrNull(), viewState.title)
                        }

                        // 4.19.0: Liedfassung statt Clip geladen?
                        val njSwap = com.junkfood.seal.ui.page.nj.NjSongSwap.taken(id)?.takeIf { pathList.isNotEmpty() }
                        njSwap?.let { com.junkfood.seal.ui.page.nj.NjSongSwap.markDone(url) }
                        val text =
                            if (njSwap != null) appContext.getString(R.string.nj_song_done)
                            else if (pathList.isNotEmpty() && com.junkfood.seal.ui.page.nj.NjWatchLang.made(id)) appContext.getString(R.string.nj_wl_done)
                            else appContext.getString(
                                if (pathList.isEmpty()) R.string.status_completed
                                // 4.18.0: TikTok ohne Wasserzeichen
                                else if (!preferences.extractAudio && com.junkfood.seal.ui.page.nj.NjTikTok.isTikTok(url)) R.string.nj_tt_done
                                else R.string.download_finish_notification
                            )
                        FileUtil.createIntentForOpeningFile(pathList.firstOrNull()).run {
                            NotificationUtil.finishNotification(
                                notificationId,
                                title = viewState.title,
                                text = text,
                                intent =
                                    if (this != null)
                                        PendingIntent.getActivity(
                                            appContext,
                                            0,
                                            this,
                                            PendingIntent.FLAG_IMMUTABLE,
                                        )
                                    else null,
                                actions =
                                    if (njSwap != null) com.junkfood.seal.ui.page.nj.NjQuick.songActions(appContext, pathList.first(), url, notificationId)
                                    else pathList.firstOrNull()?.let {
                                        runCatching { com.junkfood.seal.ui.page.nj.NjQuick.completionActions(appContext, it, notificationId) }.getOrNull()
                                    } ?: emptyList(),
                            )
                        }
                    }
                    .onFailure { throwable ->
                        runCatching { com.junkfood.seal.NjWidgetState.stopped(appContext, id) }
                        if (throwable is YoutubeDL.CanceledException) {
                            return@onFailure
                        }
                        if (njRescue()) return@onFailure
                        downloadState = Error(throwable = com.junkfood.seal.ui.page.nj.NjRescue.explain(url, throwable), action = Download)
                        com.junkfood.seal.ui.page.nj.NjSmartDl.onFailure(id, throwable) { restartImpl() }
                        NotificationUtil.notifyError(
                            title = viewState.title,
                            textId = R.string.fetch_info_error_msg,
                            notificationId = notificationId,
                            report = throwable.stackTraceToString(),
                        )
                    }
            }
            .also { job -> downloadState = Running(job = job, taskId = id) }
    }

    private fun Task.cancelImpl(): Boolean {
        runCatching { com.junkfood.seal.NjWidgetState.stopped(appContext, id) }
        when (val preState = downloadState) {
            is DownloadState.Cancelable -> {
                val res = YoutubeDL.destroyProcessById(preState.taskId)
                if (res) {
                    preState.job.cancel()
                    val progress = if (preState is Running) preState.progress else null
                    NotificationUtil.cancelNotification(notificationId)
                    downloadState =
                        DownloadState.Canceled(action = preState.action, progress = progress)
                }
                return res
            }
            Idle -> {
                downloadState = DownloadState.Canceled(action = FetchInfo)
            }
            ReadyWithInfo -> {
                downloadState = DownloadState.Canceled(action = Download)
            }

            else -> {
                return false
            }
        }
        return true
    }

    private fun Task.restartImpl() {
        when (val preState = downloadState) {
            is DownloadState.Restartable -> {
                downloadState =
                    when (preState.action) {
                        Download -> ReadyWithInfo
                        FetchInfo -> Idle
                    }
            }
            else -> {
                throw IllegalStateException()
            }
        }
    }

    /**
     * Execute a custom command task
     *
     * @see Task.TypeInfo.CustomCommand
     */
    private fun Task.execute() {
        check(downloadState == Idle)
        check(type is TypeInfo.CustomCommand)
        val template = type.template
        scope
            .launch {
                DownloadUtil.executeCustomCommandTask(url, id, template, preferences) {
                        progressPercentage,
                        _,
                        text ->
                        val progress = progressPercentage / 100f
                        when (val preState = downloadState) {
                            is Running -> {
                                downloadState =
                                    preState.copy(progress = progress, progressText = text)
                                NotificationUtil.makeNotificationForCustomCommand(
                                    notificationId = notificationId,
                                    taskId = id,
                                    progress = progressPercentage.toInt(),
                                    templateName = template.name,
                                    taskUrl = url,
                                    text = text,
                                )
                            }
                            else -> {}
                        }
                    }
                    .onFailure { throwable ->
                        if (throwable is YoutubeDL.CanceledException) {
                            return@onFailure
                        }
                        downloadState = Error(throwable = throwable, action = Download)
                        com.junkfood.seal.ui.page.nj.NjSmartDl.onFailure(id, throwable) { restartImpl() }
                        NotificationUtil.notifyError(
                            title = viewState.title,
                            textId = R.string.fetch_info_error_msg,
                            notificationId = notificationId,
                            report = throwable.stackTraceToString(),
                        )
                    }
                    .onSuccess {
                        downloadState = Completed(null)

                        val text = appContext.getString(R.string.status_completed)

                        NotificationUtil.finishNotification(
                            notificationId = notificationId,
                            title = viewState.title,
                            text = text,
                            intent = null,
                        )
                    }
            }
            .also { downloadState = Running(job = it, taskId = id) }
    }
}

/**
 * Wie Composes GlobalSnapshotManager, aber unabhängig von einer Oberfläche: meldet Schreibvorgänge im
 * globalen Snapshot, damit `snapshotFlow`-Beobachter (Download-Planer) auch ohne offene App reagieren.
 */
object NjSnapshotWake {
    private val started = java.util.concurrent.atomic.AtomicBoolean(false)
    private val pending = java.util.concurrent.atomic.AtomicBoolean(false)
    // 4.25.0: Absturz-Fix (IndexOutOfBounds in Transition.calculateTotalDurationNanos): die Meldung lief auf einem
    // Hintergrund-Thread und kreuzte sich mit laufenden Animationen auf dem Haupt-Thread. Wie Composes eigener
    // GlobalSnapshotManager jetzt nur noch auf dem Haupt-Thread – der existiert auch ohne offene Oberfläche.
    private val main: ((Runnable) -> Unit) by lazy {
        val looper = runCatching { android.os.Looper.getMainLooper() }.getOrNull()
        if (looper != null) android.os.Handler(looper).let { h -> { r: Runnable -> h.post(r); Unit } }
        else { r: Runnable -> CoroutineScope(Dispatchers.Default).launch { r.run() }; Unit } // nur reine JVM-Tests
    }

    fun start() {
        if (!started.compareAndSet(false, true)) return
        androidx.compose.runtime.snapshots.Snapshot.registerGlobalWriteObserver {
            if (pending.compareAndSet(false, true)) {
                main(Runnable {
                    pending.set(false)
                    try {
                        androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
                    } catch (e: IndexOutOfBoundsException) {
                        Log.w(TAG, "snapshot notify", e)
                    }
                })
            }
        }
    }
}
