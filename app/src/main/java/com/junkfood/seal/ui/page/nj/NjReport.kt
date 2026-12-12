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
        // 4.2.0: dauerhaftes Fehlerprotokoll (letzte 20, bleibt auch nach Neustart)
        val log = runCatching { NjErrorLog.text() }.getOrDefault("")
        if (log.isNotBlank()) {
            appendLine()
            appendLine("Error log:")
            appendLine(log.take(6000))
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

/** 4.2.0: Letzte 20 Fehler (Zeit, Link, Meldung) in filesDir/nj_errors.txt – für „Problem melden“. */
object NjErrorLog {
    private const val MAX = 20
    private fun file() = java.io.File(App.context.filesDir, "nj_errors.txt")

    @Synchronized
    fun add(where: String, t: Throwable) {
        runCatching {
            val time = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(java.util.Date())
            val msg = (t.message ?: t.toString()).lines().filter { it.isNotBlank() }.takeLast(4).joinToString(" | ").take(400)
            val entry = "[$time] ${where.take(160)}\n  $msg"
            val old = if (file().exists()) file().readText().split("\n\n").filter { it.isNotBlank() } else emptyList()
            file().writeText((old + entry).takeLast(MAX).joinToString("\n\n"))
        }
    }

    fun text(): String = runCatching { if (file().exists()) file().readText() else "" }.getOrDefault("")

    fun clear() = runCatching { file().delete() }
}
