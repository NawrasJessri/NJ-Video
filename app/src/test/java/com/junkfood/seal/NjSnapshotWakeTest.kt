package com.junkfood.seal

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshotFlow
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Widget-Kaltstart: keine Compose-Oberfläche → niemand sendet Snapshot-Benachrichtigungen.
 * Der Download-Planer (snapshotFlow in DownloaderV2) bekäme spätere Änderungen nie mit.
 */
@OptIn(DelicateCoroutinesApi::class)
class NjSnapshotWakeTest {
    @Test
    fun changesReachCollectorWithoutUi() {
        val map = mutableStateMapOf<String, Int>()
        val seen = CopyOnWriteArrayList<Int?>()
        val job = GlobalScope.launch(Dispatchers.Default) { snapshotFlow { map["a"] }.collect { seen += it } }
        Thread.sleep(300)
        map["a"] = 1
        Thread.sleep(800)
        assertFalse("ohne Weckdienst kommt nichts an: $seen", 1 in seen)

        com.junkfood.seal.download.NjSnapshotWake.start()
        map["a"] = 2
        Thread.sleep(800)
        job.cancel()
        assertTrue("mit Weckdienst kommt die Änderung an: $seen", 2 in seen)
    }
}
