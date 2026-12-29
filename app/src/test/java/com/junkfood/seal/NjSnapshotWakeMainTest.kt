package com.junkfood.seal

import android.os.Looper
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshotFlow
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** 4.25.0: Snapshot-Meldungen laufen auf dem Haupt-Thread (Absturz IndexOutOfBounds in Transition behoben). */
@OptIn(DelicateCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = NjTestApp::class, sdk = [34])
class NjSnapshotWakeMainTest {
    @Test
    fun notifiesOnMainThread() {
        val map = mutableStateMapOf<String, Int>()
        val seen = CopyOnWriteArrayList<Int?>()
        val threads = CopyOnWriteArrayList<Thread>()
        androidx.compose.runtime.snapshots.Snapshot.registerApplyObserver { _, _ -> threads += Thread.currentThread() }
        val job = GlobalScope.launch(Dispatchers.Default) { snapshotFlow { map["a"] }.collect { seen += it } }
        Thread.sleep(300)
        com.junkfood.seal.download.NjSnapshotWake.start()
        map["a"] = 7
        Thread.sleep(200)
        shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(500)
        job.cancel()
        assertTrue("Änderung kommt an: $seen", 7 in seen)
        assertTrue("Meldungen kamen: $threads", threads.isNotEmpty())
        threads.forEach { assertEquals(Looper.getMainLooper().thread, it) }
    }
}
