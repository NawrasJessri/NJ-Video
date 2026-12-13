package com.junkfood.seal.ui.page.nj

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.junkfood.seal.MainActivity
import com.junkfood.seal.NjPasteActivity
import com.junkfood.seal.R
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.updateBoolean

/**
 * 4.9.1 (Vorschlag 1 des Nutzers): feste, leise Benachrichtigung mit „🎬 فيديو · 🎵 صوت · 📱 للحالة“.
 * Link kopieren → Benachrichtigung herunterziehen → Knopf → NjPasteActivity liest die Zwischenablage im Vordergrund
 * (Android erlaubt kein Lesen im Hintergrund) und lädt sofort.
 */
object NjQuickBar {
    private const val ON = "nj_quick_bar"
    private const val CHANNEL = "nj_quickbar"
    const val ID = 7700

    fun enabled() = runCatching { ON.getBoolean(false) }.getOrDefault(false)

    fun setEnabled(context: Context, on: Boolean) {
        ON.updateBoolean(on)
        if (on) show(context) else hide(context)
    }

    /** Beim App-Start und täglich (Worker) erneut zeigen – falls weggewischt oder nach Neustart. */
    fun restore(context: Context) {
        if (enabled()) show(context)
    }

    private fun intent(context: Context, code: Int, mode: String): PendingIntent =
        PendingIntent.getActivity(
            context, 7700 + code,
            Intent(context, NjPasteActivity::class.java)
                .putExtra(NjPasteActivity.EXTRA_MODE, mode)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    fun show(context: Context) {
        runCatching {
            if (Build.VERSION.SDK_INT >= 26)
                context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                    NotificationChannel(CHANNEL, context.getString(R.string.nj_qbar_channel), NotificationManager.IMPORTANCE_LOW)
                        .apply { setShowBadge(false) }
                )
            val open = PendingIntent.getActivity(
                context, 7699, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val n = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_seal)
                .setContentTitle(context.getString(R.string.nj_qbar_title))
                .setContentText(context.getString(R.string.nj_qbar_text))
                .setContentIntent(open)
                .setOngoing(true)
                .setSilent(true)
                .setShowWhen(false)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .addAction(0, "🎬 " + context.getString(R.string.nj_video), intent(context, 1, NjPasteActivity.MODE_VIDEO))
                .addAction(0, "🎵 " + context.getString(R.string.nj_audio), intent(context, 2, NjPasteActivity.MODE_AUDIO))
                .addAction(0, "📱 " + context.getString(R.string.nj_qbar_status), intent(context, 3, NjPasteActivity.MODE_STATUS))
                .build()
            NotificationManagerCompat.from(context).notify(ID, n)
        }
    }

    fun hide(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(ID) }
    }
}
