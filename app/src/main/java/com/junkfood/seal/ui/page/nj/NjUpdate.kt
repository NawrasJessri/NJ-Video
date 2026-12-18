package com.junkfood.seal.ui.page.nj

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.util.ToastUtil
import com.junkfood.seal.util.UpdateUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 4.9.0 – Einfach aktualisieren: die neue Version wird im WLAN still vorgeladen. Danach zeigt die Startseite
 * „✨ الإصدار … جاهز – ثبّت الآن بضغطة زر“, und eine Benachrichtigung bietet „ثبّت“ an. Klappt etwas nicht,
 * bleibt der feste Download-Link als Ersatzweg.
 */
object NjUpdate {
    private const val CHANNEL = "nj_update"
    private const val NOTIF_ID = 7600
    const val EXTRA_INSTALL = "nj_install_update"

    /** Release, deren APK schon fertig auf dem Gerät liegt. */
    val ready = MutableStateFlow<UpdateUtil.Release?>(null)

    private fun unmetered(context: Context): Boolean =
        runCatching {
                val cm = context.getSystemService(android.net.ConnectivityManager::class.java)
                !cm.isActiveNetworkMetered && cm.activeNetwork != null
            }
            .getOrDefault(false)

    /** Lädt die APK leise vor (nur im WLAN). true = fertig zum Installieren. */
    suspend fun prefetch(context: Context, release: UpdateUtil.Release, notify: Boolean = true): Boolean =
        withContext(Dispatchers.IO) {
            if (ready.value?.name == release.name) return@withContext true
            if (!unmetered(context)) return@withContext false
            val ok =
                runCatching {
                        UpdateUtil.downloadApk(context, release).first { it is UpdateUtil.DownloadStatus.Finished }
                        true
                    }
                    .getOrDefault(false)
            if (ok) {
                ready.value = release
                if (notify) notifyReady(context, release)
            }
            ok
        }

    /** 4.15.0: Fortschritt des Ladens direkt in der goldenen Karte (null = nicht aktiv, 0..100, 101 = Installation öffnet). */
    val progress = MutableStateFlow<Int?>(null)

    /**
     * 4.15.0: Ein Tipp in der Karte genügt – laden mit Prozentanzeige, danach sofort installieren, ohne Dialog.
     * Klappt das Laden nicht, öffnet sich der feste APK-Link im Browser.
     */
    private val appScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.Main)

    fun downloadAndInstall(context: Context, release: UpdateUtil.Release) {
        if (ready.value?.name == release.name) { install(context); return }
        if (progress.value != null) return
        progress.value = 0
        appScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    UpdateUtil.downloadApk(context, release).collect { st ->
                        if (st is UpdateUtil.DownloadStatus.Progress) progress.value = st.percent.coerceIn(0, 100)
                    }
                    true
                }.getOrDefault(false)
            }
            if (ok) {
                ready.value = release
                progress.value = 101
                install(context)
                kotlinx.coroutines.delay(2500)
            } else {
                ToastUtil.makeToast(context.getString(R.string.nj_update_check_failed))
                UpdateUtil.openInBrowser(context)
            }
            progress.value = null
        }
    }

    /** Täglich aus dem Hintergrund (Worker): neue Version suchen und vorladen. */
    suspend fun backgroundCheck(context: Context) {
        if (App.isFDroidBuild()) return
        val r = runCatching { UpdateUtil.checkForUpdate(context) }.getOrNull() ?: return
        NjBus.availableRelease.value = r
        prefetch(context, r)
    }

    /** Ein Tipp: installieren (Erlaubnis „Unbekannte Apps“ bei Bedarf zuerst). */
    fun install(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            ToastUtil.makeToast(R.string.nj_update_allow_install)
            val ok = runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }.isSuccess
            if (ok) return
        }
        runCatching { UpdateUtil.installLatestApk(context) }.onFailure { UpdateUtil.openInBrowser(context) }
    }

    private fun notifyReady(context: Context, release: UpdateUtil.Release) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val nm = context.getSystemService(android.app.NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(android.app.NotificationChannel(CHANNEL, context.getString(R.string.nj_upd_channel), android.app.NotificationManager.IMPORTANCE_DEFAULT))
        val open = (context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return).putExtra(EXTRA_INSTALL, true)
        val pi = android.app.PendingIntent.getActivity(context, 7601, open, android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT)
        val n = androidx.core.app.NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_seal)
            .setContentTitle(context.getString(R.string.nj_upd_ready_title, release.name.orEmpty()))
            .setContentText(context.getString(R.string.nj_upd_ready_text))
            .setContentIntent(pi)
            .addAction(0, context.getString(R.string.nj_upd_install), pi)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(NOTIF_ID, n) }
    }

    fun clearNotification(context: Context) {
        runCatching { context.getSystemService(android.app.NotificationManager::class.java)?.cancel(NOTIF_ID) }
    }
}

/** Goldene Karte oben auf der Startseite. */
@androidx.compose.runtime.Composable
fun NjUpdateCard(name: String, ready: Boolean, notes: String, progress: Int? = null, onInstall: () -> Unit) {
    var showNotes by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp)
    androidx.compose.foundation.layout.Column(
        androidx.compose.ui.Modifier.fillMaxWidth().clip(shape)
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(androidx.compose.ui.graphics.Color(0xFFF8DC98), androidx.compose.ui.graphics.Color(0xFFF2C66D), androidx.compose.ui.graphics.Color(0xFFE0A94A))))
            .clickable(onClick = onInstall)
            .padding(14.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
    ) {
        val navy = com.junkfood.seal.ui.glass.GlassPalette.Navy
        androidx.compose.material3.Text(
            "✨ " + androidx.compose.ui.res.stringResource(if (ready) R.string.nj_upd_card_ready else R.string.nj_upd_card, name),
            color = navy, fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold, lineHeight = 21.sp,
        )
        if (progress != null) {
            // 4.15.0: Laden direkt in der Karte – Balken + Prozent, kein Dialog
            androidx.compose.material3.Text(
                if (progress > 100) androidx.compose.ui.res.stringResource(R.string.nj_upd_installing)
                else androidx.compose.ui.res.stringResource(R.string.nj_upd_downloading, progress),
                color = navy, fontSize = 13.5.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            )
            val p by androidx.compose.animation.core.animateFloatAsState((progress.coerceAtMost(100)) / 100f, label = "upd")
            androidx.compose.foundation.layout.Box(
                androidx.compose.ui.Modifier.fillMaxWidth().height(8.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp))
                    .background(navy.copy(alpha = .18f))
            ) {
                androidx.compose.foundation.layout.Box(
                    androidx.compose.ui.Modifier.fillMaxWidth(p.coerceIn(0.02f, 1f)).height(8.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp)).background(navy)
                )
            }
        } else
        androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
            androidx.compose.material3.Text(
                androidx.compose.ui.res.stringResource(if (ready) R.string.nj_upd_install_now else R.string.nj_upd_get),
                color = androidx.compose.ui.graphics.Color.White, fontSize = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                modifier = androidx.compose.ui.Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp)).background(navy)
                    .clickable(onClick = onInstall).padding(horizontal = 14.dp, vertical = 7.dp),
            )
            if (notes.isNotBlank())
                androidx.compose.material3.Text(
                    androidx.compose.ui.res.stringResource(R.string.nj_upd_whats_in),
                    color = navy, fontSize = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    modifier = androidx.compose.ui.Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                        .clickable { showNotes = true }.padding(horizontal = 10.dp, vertical = 7.dp),
                )
        }
    }
    if (showNotes)
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showNotes = false },
            title = { androidx.compose.material3.Text("✨ $name") },
            text = {
                androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                    androidx.compose.material3.Text(notes.replace(Regex("""(?m)^#+\s*"""), "").replace("**", ""), fontSize = 14.sp)
                }
            },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { showNotes = false; onInstall() }) { androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(if (ready) R.string.nj_upd_install_now else R.string.nj_upd_get)) } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { showNotes = false }) { androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.close)) } },
        )
}
