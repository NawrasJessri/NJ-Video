package com.junkfood.seal.ui.page.nj

import android.content.Context
import android.content.Intent
import android.os.Build
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import org.koin.java.KoinJavaComponent

/**
 * 4.0 „Problem melden“: stellt eine Nachricht mit App-/Geräteangaben und den letzten Fehlern zusammen.
 * Nichts wird automatisch gesendet – der Nutzer teilt sie selbst (WhatsApp, E-Mail …).
 */
object NjReport {
    fun text(context: Context, extra: String = ""): String = buildString {
        appendLine("NJ Video – " + context.getString(R.string.nj_report_title))
        appendLine("————————————")
        append(runCatching { App.getVersionReport() }.getOrDefault(""))
        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("Language: ${java.util.Locale.getDefault().toLanguageTag()}")
        val errors =
            runCatching {
                    KoinJavaComponent.get<DownloaderV2>(DownloaderV2::class.java)
                        .getTaskStateMap()
                        .values
                        .mapNotNull { st -> (st.downloadState as? Task.DownloadState.Error)?.let { st.viewState.title to it.throwable } }
                        .takeLast(3)
                }
                .getOrDefault(emptyList())
        if (errors.isNotEmpty()) {
            appendLine()
            appendLine("Last errors:")
            errors.forEach { (title, th) ->
                appendLine("• $title")
                appendLine((th.message ?: th.toString()).take(600))
            }
        }
        if (extra.isNotBlank()) {
            appendLine()
            appendLine(extra.take(4000))
        }
        appendLine()
        appendLine(context.getString(R.string.nj_report_describe))
    }

    fun share(context: Context, extra: String = "") {
        val send =
            Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, "NJ Video – " + context.getString(R.string.nj_report_title))
                .putExtra(Intent.EXTRA_TEXT, text(context, extra))
        context.startActivity(Intent.createChooser(send, context.getString(R.string.nj_report_title)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
