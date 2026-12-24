package com.junkfood.seal.ui.page.nj

/**
 * 4.18.0 (Entwurf „أ“): TikTok ohne Wasserzeichen.
 * yt-dlp kennzeichnet die Kopie mit Wasserzeichen („download_addr“, format_note „watermarked“);
 * wir schließen sie aus und nehmen nur bei fehlender Alternative trotzdem das Beste.
 */
object NjTikTok {
    private val hosts = listOf("tiktok.com", "vm.tiktok.", "vt.tiktok.", "tiktokv.com")

    fun isTikTok(url: String?) = url != null && hosts.any { url.contains(it, ignoreCase = true) }

    const val CLEAN_FORMAT = "b[format_note!*=watermark][format_id!*=download]/bv*[format_note!*=watermark]+ba/b"

    fun apply(req: com.yausername.youtubedl_android.YoutubeDLRequest, url: String, audio: Boolean, ownFormat: Boolean) {
        if (!audio && !ownFormat && isTikTok(url)) req.addOption("-f", CLEAN_FORMAT)
    }
}

/**
 * 4.18.0 (Entwurf „ب“): zwei Direktziele im Teilen-Menü des Systems – „NJ · فيديو“ und „NJ · صوت“.
 * Antippen → NjShareVideo/AudioActivity lädt sofort, ohne die App zu öffnen.
 */
object NjDirectShare {
    const val CAT_VIDEO = "com.nawrasjessri.njvideo.NJ_SHARE_VIDEO"
    const val CAT_AUDIO = "com.nawrasjessri.njvideo.NJ_SHARE_AUDIO"

    fun publish(context: android.content.Context) {
        if (android.os.Build.VERSION.SDK_INT < 29) return
        fun one(id: String, label: Int, cat: String, cls: Class<*>, audio: Boolean) {
            val sc =
                androidx.core.content.pm.ShortcutInfoCompat.Builder(context, id)
                    .setShortLabel(context.getString(label))
                    .setLongLabel(context.getString(label))
                    .setIcon(androidx.core.graphics.drawable.IconCompat.createWithAdaptiveBitmap(icon(audio)))
                    .setIntent(android.content.Intent(context, cls).setAction(android.content.Intent.ACTION_VIEW))
                    .setCategories(setOf(cat))
                    .setLongLived(true)
                    .setRank(if (audio) 1 else 0)
                    .build()
            androidx.core.content.pm.ShortcutManagerCompat.pushDynamicShortcut(context, sc)
        }
        one("nj_ds_video", com.junkfood.seal.R.string.nj_ds_video, CAT_VIDEO, com.junkfood.seal.NjShareVideoActivity::class.java, false)
        one("nj_ds_audio", com.junkfood.seal.R.string.nj_ds_audio, CAT_AUDIO, com.junkfood.seal.NjShareAudioActivity::class.java, true)
    }

    /** 4.21.0: Nutzung melden – ohne diese Meldung stuft Android die Direktziele im Teilen-Menü nach unten. */
    fun reportUsed(context: android.content.Context, audio: Boolean) {
        runCatching { androidx.core.content.pm.ShortcutManagerCompat.reportShortcutUsed(context, if (audio) "nj_ds_audio" else "nj_ds_video") }
    }

    /** Goldener Kreis mit „NJ“ und kleinem Zeichen (adaptiv: Inhalt im sicheren Innenbereich). */
    internal fun icon(audio: Boolean): android.graphics.Bitmap {
        val s = 216
        val bmp = android.graphics.Bitmap.createBitmap(s, s, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        p.shader = android.graphics.LinearGradient(0f, 0f, s.toFloat(), s.toFloat(), 0xFFF6D488.toInt(), 0xFFC9962E.toInt(), android.graphics.Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, s.toFloat(), s.toFloat(), p)
        p.shader = null
        p.color = 0xFF0B1526.toInt()
        p.textAlign = android.graphics.Paint.Align.CENTER
        p.typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        p.textSize = 52f
        c.drawText("NJ", s / 2f, s / 2f - 2f, p)
        // Zeichen: Dreieck (Video) bzw. Note als Kreis + Hals (Audio)
        val y = s / 2f + 30f
        if (!audio) {
            val path = android.graphics.Path().apply { moveTo(s / 2f - 13f, y - 16f); lineTo(s / 2f + 17f, y); lineTo(s / 2f - 13f, y + 16f); close() }
            c.drawPath(path, p)
        } else {
            c.drawCircle(s / 2f - 6f, y + 9f, 9f, p)
            c.drawRect(s / 2f + 1f, y - 18f, s / 2f + 5f, y + 9f, p)
            c.drawRect(s / 2f + 1f, y - 18f, s / 2f + 15f, y - 13f, p)
        }
        return bmp
    }
}

/**
 * 4.18.0 (Entwurf „أ“): Downloads, die beim Ausschalten/Neustart liefen, nach dem Start automatisch fortsetzen.
 * DownloaderV2 sichert die Liste ohnehin; hier merken wir, welche unterbrochen (nicht vom Nutzer abgebrochen) wurden.
 */
object NjBootResume {
    private const val KEY = "nj_resume_ids"
    private const val NOTIF = 41_801
    const val ACTION_PAUSE = "com.junkfood.seal.NJ_RESUME_PAUSE"

    fun enabled() = runCatching { com.junkfood.seal.util.PreferenceUtil.run { "nj_resume_on".getBoolean(true) } }.getOrDefault(true)

    /** Vom Wiederherstellen der Sicherung: diese Aufgaben liefen noch. */
    fun markInterrupted(ids: Collection<String>) {
        if (ids.isEmpty()) return
        runCatching { com.junkfood.seal.util.PreferenceUtil.run { KEY.updateString(ids.joinToString(",")) } }
    }

    fun pending(): Set<String> =
        runCatching { com.junkfood.seal.util.PreferenceUtil.run { KEY.getString("") } }.getOrDefault("").split(',').filter { it.isNotBlank() }.toSet()

    fun clear() = runCatching { com.junkfood.seal.util.PreferenceUtil.run { KEY.updateString("") } }

    fun scheduleAfterBoot(context: android.content.Context) {
        if (!enabled()) return
        androidx.work.WorkManager.getInstance(context)
            .enqueueUniqueWork(
                "nj_resume",
                androidx.work.ExistingWorkPolicy.REPLACE,
                androidx.work.OneTimeWorkRequestBuilder<NjResumeWorker>()
                    .setInitialDelay(20, java.util.concurrent.TimeUnit.SECONDS)
                    .setConstraints(androidx.work.Constraints.Builder().setRequiredNetworkType(androidx.work.NetworkType.CONNECTED).build())
                    .build(),
            )
    }

    private fun downloader() = org.koin.java.KoinJavaComponent.get<com.junkfood.seal.download.DownloaderV2>(com.junkfood.seal.download.DownloaderV2::class.java)

    /** Startet die unterbrochenen Aufgaben neu. Ergebnis: deren IDs. */
    fun resume(): List<String> {
        val ids = pending()
        if (ids.isEmpty()) return emptyList()
        val dl = downloader()
        val todo = dl.getTaskStateMap().filter { (t, st) -> t.id in ids && st.downloadState is com.junkfood.seal.download.Task.DownloadState.Canceled }.keys
        todo.forEach { runCatching { dl.restart(it) } }
        clear()
        return todo.map { it.id }
    }

    fun pause(ids: Collection<String>) {
        val dl = downloader()
        ids.forEach { runCatching { dl.cancel(it) } }
        markInterrupted(ids)
        androidx.core.app.NotificationManagerCompat.from(com.junkfood.seal.App.context).cancel(NOTIF)
    }

    /** Fortschritt aller fortgesetzten Aufgaben (0..1) oder null, wenn alle fertig/abgebrochen sind. */
    fun progress(ids: Collection<String>): Float? {
        val states = downloader().getTaskStateMap().filter { it.key.id in ids }.values.map { it.downloadState }
        val active = states.filter {
            it is com.junkfood.seal.download.Task.DownloadState.Running || it is com.junkfood.seal.download.Task.DownloadState.FetchingInfo ||
                it == com.junkfood.seal.download.Task.DownloadState.Idle || it == com.junkfood.seal.download.Task.DownloadState.ReadyWithInfo
        }
        if (active.isEmpty()) return null
        return states.map {
            when (it) {
                is com.junkfood.seal.download.Task.DownloadState.Running -> it.progress.coerceIn(0f, 1f)
                is com.junkfood.seal.download.Task.DownloadState.Completed -> 1f
                else -> 0f
            }
        }.average().toFloat()
    }

    fun notify(context: android.content.Context, ids: List<String>, progress: Float?) {
        val ok = android.os.Build.VERSION.SDK_INT < 33 ||
            androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!ok) return
        val nm = androidx.core.app.NotificationManagerCompat.from(context)
        if (progress == null) {
            nm.cancel(NOTIF)
            return
        }
        val flags = android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
        val open = android.app.PendingIntent.getActivity(
            context, NOTIF,
            android.content.Intent(context, com.junkfood.seal.MainActivity::class.java).putExtra("nj_open_downloads", true).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
            flags,
        )
        val pause = android.app.PendingIntent.getBroadcast(
            context, NOTIF,
            android.content.Intent(context, NjResumeReceiver::class.java).setAction(ACTION_PAUSE).putExtra("ids", ids.toTypedArray()),
            flags,
        )
        val n = androidx.core.app.NotificationCompat.Builder(context, "download_notification")
            .setSmallIcon(com.junkfood.seal.R.drawable.ic_stat_seal)
            .setContentTitle(context.getString(com.junkfood.seal.R.string.nj_resume_title, ids.size))
            .setContentText(context.getString(com.junkfood.seal.R.string.nj_resume_body))
            .setStyle(androidx.core.app.NotificationCompat.BigTextStyle().bigText(context.getString(com.junkfood.seal.R.string.nj_resume_body)))
            .setProgress(100, (progress * 100).toInt(), progress == 0f)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setContentIntent(open)
            .addAction(0, context.getString(com.junkfood.seal.R.string.nj_resume_pause), pause)
            .addAction(0, context.getString(com.junkfood.seal.R.string.nj_resume_show), open)
            .build()
        nm.notify(NOTIF, n)
    }
}

class NjResumeWorker(context: android.content.Context, params: androidx.work.WorkerParameters) : androidx.work.CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        // DownloaderV2 lädt beim ersten Zugriff seine Sicherung – kurz warten, bis sie in der Liste ist
        kotlinx.coroutines.delay(1500)
        val ids = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { NjBootResume.resume() }
        if (ids.isEmpty()) return Result.success()
        var t = 0
        while (t < 540) {
            val p = NjBootResume.progress(ids)
            NjBootResume.notify(applicationContext, ids, p)
            if (p == null) break
            kotlinx.coroutines.delay(3000)
            t += 3
        }
        return Result.success()
    }
}

class NjResumeReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: android.content.Context, intent: android.content.Intent) {
        when (intent.action) {
            android.content.Intent.ACTION_BOOT_COMPLETED, "android.intent.action.QUICKBOOT_POWERON" -> NjBootResume.scheduleAfterBoot(context)
            NjBootResume.ACTION_PAUSE -> NjBootResume.pause(intent.getStringArrayExtra("ids")?.toList().orEmpty())
        }
    }
}
