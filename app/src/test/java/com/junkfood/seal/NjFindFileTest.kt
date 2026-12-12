package com.junkfood.seal

import com.junkfood.seal.util.FileUtil
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Test

/** 4.1.1: Datei nach dem Download wiederfinden, auch wenn „sauberes MP3“ den Titel gekürzt hat. */
class NjFindFileTest {
    @Test
    fun findsRenamedMp3() {
        val dir = Files.createTempDirectory("njdl").toFile()
        File(dir, "Altes Lied.mp3").writeText("x")
        val before = FileUtil.snapshot(dir.absolutePath)
        File(dir, "Best of Amr Diab.mp3").writeText("x")
        File(dir, "Best of Amr Diab.jpg").writeText("x")
        File(dir, "Anderes.webm.part").writeText("x")
        // Suche nach dem Originaltitel findet nichts …
        val byTitle = dir.walkTopDown().filter { it.isFile && it.absolutePath.contains("Best of Amr Diab | عمرو دياب") }.toList()
        assertEquals(0, byTitle.size)
        // … der Ersatz findet die neue MP3 (ohne Vorschaubild und Teil-Datei)
        val found = FileUtil.newFilesPostDownload(dir.absolutePath, before, "Best of Amr Diab | عمرو دياب")
        assertEquals(listOf(File(dir, "Best of Amr Diab.mp3").absolutePath), found)
        dir.deleteRecursively()
    }

    @Test
    fun prefersMatchingNameWhenSeveralNew() {
        val dir = Files.createTempDirectory("njdl").toFile()
        val before = FileUtil.snapshot(dir.absolutePath)
        File(dir, "Fairuz - Kifak Inta.mp3").writeText("x")
        File(dir, "Anderer Download.mp4").writeText("x")
        val found = FileUtil.newFilesPostDownload(dir.absolutePath, before, "Fairuz - Kifak Inta (Official Video)")
        assertEquals(listOf(File(dir, "Fairuz - Kifak Inta.mp3").absolutePath), found)
        dir.deleteRecursively()
    }
}
