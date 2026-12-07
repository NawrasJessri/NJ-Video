package com.junkfood.seal.ui.page.nj

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.PreferenceUtil.updateString
import com.junkfood.seal.util.ToastUtil
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch

/**
 * Anonyme Nutzungszählung (3.1.0) – nur nach Zustimmung.
 * Es wird KEINE Kennung gesendet: Das Gerät erhöht nur einmal pro Tag/Monat/Version einen Zähler
 * (z. B. „d-20261203“, „m-202612“, „v-3.1.0“, „l-ar-202612“). Auswertung: docs/stats.html.
 */
object NjStats {
    const val NS = "njvideo-nawras"
    const val BASE = "https://abacus.jasoncameron.dev"
    private const val CHOICE = "nj_stats_choice" // 0 = nicht gefragt, 1 = ja, 2 = nein
    private const val SENT = "nj_stats_sent" // bereits gezählte Schlüssel (|-getrennt, nur die letzten)

    fun choice() = CHOICE.getInt(0)
    fun enabled() = choice() == 1
    fun setEnabled(on: Boolean) {
        CHOICE.updateInt(if (on) 1 else 2)
        if (on) ping()
    }

    private fun utc(pattern: String) = SimpleDateFormat(pattern, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date())

    /** Einmal pro App-Start aufrufen; zählt jeden Schlüssel höchstens einmal pro Gerät. */
    @OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
    fun ping() {
        if (!enabled()) return
        val lang = runCatching { NjAppLanguage.tag() }.getOrDefault("").take(2).ifEmpty { Locale.getDefault().language.take(2) }.ifEmpty { "xx" }.lowercase()
        GlobalScope.launch(Dispatchers.IO) {
            runCatching {
                val day = utc("yyyyMMdd")
                val month = utc("yyyyMM")
                val version = App.packageInfo.versionName.toString().filter { it.isLetterOrDigit() || it == '.' || it == '-' }
                val sent = SENT.getString("").split('|').filter { it.isNotEmpty() }.toMutableList()
                val keys = listOf("install", "d-$day", "m-$month", "v-$version", "l-$lang-$month")
                keys.filterNot { it in sent }.forEach { key ->
                    if (hit(key)) sent += key
                }
                SENT.updateString(sent.takeLast(60).let { l -> if ("install" in sent && "install" !in l) listOf("install") + l else l }.joinToString("|"))
            }
        }
    }

    private fun hit(key: String): Boolean =
        runCatching {
            val c = URL("$BASE/hit/$NS/$key").openConnection() as HttpURLConnection
            c.connectTimeout = 8000
            c.readTimeout = 8000
            c.setRequestProperty("User-Agent", "NJVideo")
            val ok = c.responseCode in 200..299
            c.inputStream.close()
            c.disconnect()
            ok
        }.getOrDefault(false)
}

/** Einmalige Frage nach der anonymen Zählung. */
@Composable
fun NjStatsAskDialog(onDone: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        icon = { Text("📊", fontSize = 34.sp) },
        title = { Text(stringResource(R.string.nj_stats_ask_title), textAlign = TextAlign.Center) },
        text = { Text(stringResource(R.string.nj_stats_ask_text), lineHeight = 21.sp) },
        confirmButton = {
            TextButton(onClick = { NjStats.setEnabled(true); onDone() }) { Text(stringResource(R.string.nj_stats_yes), fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = { NjStats.setEnabled(false); onDone() }) { Text(stringResource(R.string.nj_stats_no)) } },
    )
}

/** „App teilen“: QR-Code zur Webseite + Teilen-Text (WhatsApp usw.). */
object NjShareApp {
    const val SITE = "https://nawrasjessri.github.io/NJ-Video/"

    fun share(context: Context) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, context.getString(R.string.nj_share_app_text, SITE))
        }
        context.startActivity(Intent.createChooser(send, context.getString(R.string.nj_share_app)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        // 3.4.0: Abzeichen „Botschafter“
        if (NjBadge.onShared()) ToastUtil.makeToast(context.getString(R.string.nj_badge_earned))
    }
}

@Composable
fun NjShareAppDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.nj_share_app), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Image(
                    painterResource(R.drawable.nj_qr_site),
                    null,
                    Modifier.size(220.dp).clip(RoundedCornerShape(18.dp)).background(Color.White).padding(6.dp),
                )
                Text(stringResource(R.string.nj_share_qr_hint), textAlign = TextAlign.Center, fontSize = 13.sp)
                Text(NjShareApp.SITE, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = com.junkfood.seal.ui.glass.GlassPalette.Teal)
            }
        },
        confirmButton = {
            TextButton(onClick = { NjShareApp.share(context); onDismiss() }) { Text("📤 " + stringResource(R.string.nj_share_app_send), fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = {
                clipboard.setText(AnnotatedString(NjShareApp.SITE))
                ToastUtil.makeToast(context.getString(R.string.nj_share_copied))
            }) { Text(stringResource(R.string.nj_share_copy)) }
        },
    )
}
