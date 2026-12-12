package com.junkfood.seal.ui.page.nj

import android.content.Context
import android.media.MediaMetadataRetriever
import android.util.Log
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Führt das mitgelieferte FFmpeg (aus youtubedl-android) direkt aus. Wird für Schneiden, Sticker, GIF,
 * Tonverbesserung und Sprachnachrichten genutzt. Das Original wird nie verändert.
 */
object NjFfmpeg {
    private const val TAG = "NjFfmpeg"

    private fun binary(context: Context) = File(context.applicationInfo.nativeLibraryDir, "libffmpeg.so")

    private fun libraryPath(context: Context): String {
        val base = File(context.noBackupFilesDir, "youtubedl-android/packages")
        return listOf("python", "ffmpeg", "aria2c").joinToString(":") { File(base, "$it/usr/lib").absolutePath }
    }

    fun durationMs(path: String): Long =
        runCatching {
                MediaMetadataRetriever().run {
                    setDataSource(path)
                    val d = extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    release()
                    d
                }
            }
            .getOrDefault(0L)

    /**
     * Startet FFmpeg mit [args] (ohne Programmnamen). [totalMs] dient der Fortschrittsanzeige.
     * Gibt true zurück, wenn FFmpeg erfolgreich beendet wurde. Abbrechen über Coroutine-Abbruch.
     */
    suspend fun run(
        context: Context,
        args: List<String>,
        totalMs: Long,
        lines: MutableList<String>? = null,
        onProgress: (Float) -> Unit = {},
    ): Boolean =
        withContext(Dispatchers.IO) {
            val cmd = listOf(binary(context).absolutePath, "-hide_banner", "-nostdin", "-y") + args
            Log.d(TAG, cmd.joinToString(" "))
            val pb = ProcessBuilder(cmd).redirectErrorStream(true)
            pb.environment()["LD_LIBRARY_PATH"] = libraryPath(context)
            val process = runCatching { pb.start() }.getOrElse {
                Log.e(TAG, "start failed", it)
                return@withContext false
            }
            val timeRe = Regex("time=(\\d+):(\\d+):(\\d+)\\.(\\d+)")
            val tail = ArrayDeque<String>()
            // Bei Abbruch der Coroutine den Prozess beenden (das blockierende Lesen endet dann)
            val watcher = launch {
                try {
                    kotlinx.coroutines.awaitCancellation()
                } finally {
                    process.destroy()
                }
            }
            try {
                process.inputStream.bufferedReader().use { reader ->
                    val buf = StringBuilder()
                    while (true) {
                        if (!currentCoroutineContext().isActive) break
                        val ch = reader.read()
                        if (ch < 0) break
                        if (ch == '\r'.code || ch == '\n'.code) {
                            val line = buf.toString()
                            buf.clear()
                            if (line.isBlank()) continue
                            lines?.add(line)
                            tail.addLast(line)
                            if (tail.size > 12) tail.removeFirst()
                            timeRe.find(line)?.let { m ->
                                val (h, mi, s, cs) = m.destructured
                                val ms = (h.toLong() * 3600 + mi.toLong() * 60 + s.toLong()) * 1000 + cs.padEnd(2, '0').take(2).toLong() * 10
                                if (totalMs > 0) onProgress((ms.toFloat() / totalMs).coerceIn(0f, 1f))
                            }
                        } else buf.append(ch.toChar())
                    }
                }
                if (!currentCoroutineContext().isActive) {
                    process.destroy()
                    return@withContext false
                }
                val code = process.waitFor()
                if (code != 0) Log.e(TAG, "exit $code\n" + tail.joinToString("\n"))
                code == 0
            } catch (e: Exception) {
                Log.e(TAG, "failed", e)
                process.destroy()
                false
            } finally {
                watcher.cancel()
                if (process.isAlive) process.destroy()
            }
        }

    fun seconds(ms: Long): String = String.format(java.util.Locale.US, "%.3f", ms / 1000.0)
}
