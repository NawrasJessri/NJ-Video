package com.junkfood.seal

import com.junkfood.seal.ui.page.nj.NjFormats
import com.junkfood.seal.ui.page.nj.NjRescueLadder
import com.junkfood.seal.ui.page.nj.NjWaChat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = NjTestApp::class, sdk = [34])
class Nj411Test {
    @Test
    fun waNumbers() {
        assertEquals("4917612345678", NjWaChat.normalize("0176 1234 5678", "DE"))
        assertEquals("4917612345678", NjWaChat.normalize("+49 176 123-45678", "DE"))
        assertEquals("963944123456", NjWaChat.normalize("00963 944 123 456", "DE"))
        assertEquals("963944123456", NjWaChat.normalize("٠٩٤٤١٢٣٤٥٦", "SY"))
        assertEquals("963944123456", NjWaChat.normalize("۰۹۴۴۱۲۳۴۵۶", "SY"))
        assertNull(NjWaChat.normalize("123", "DE"))
        assertNull(NjWaChat.normalize("", "DE"))
    }

    @Test
    fun rescueLadder() {
        assertEquals(NjRescueLadder.Fix.Forbidden, NjRescueLadder.next("t1", "ERROR: HTTP Error 403: Forbidden"))
        assertNull(NjRescueLadder.next("t1", "ERROR: HTTP Error 403: Forbidden")) // nur einmal pro Aufgabe
        assertEquals(NjRescueLadder.Fix.Tls, NjRescueLadder.next("t1", "SSL: UNSAFE_LEGACY_RENEGOTIATION_DISABLED"))
        assertEquals(NjRescueLadder.Fix.Wait, NjRescueLadder.next("t2", "HTTP Error 429: Too Many Requests"))
        assertEquals(NjRescueLadder.Fix.NoRemux, NjRescueLadder.next("t3", "ERROR: Postprocessing: Conversion failed!"))
        assertEquals(NjRescueLadder.Fix.Ipv4, NjRescueLadder.next("t4", "Read timed out"))
        assertNull(NjRescueLadder.next("t5", "Unsupported URL"))
    }

    @Test
    fun formatDefaults() {
        assertEquals("mp3", NjFormats.audio())
        assertEquals("mp4", NjFormats.video())
        assertEquals("FLAC", NjFormats.label("flac"))
        assertNull(NjFormats.label("orig"))
    }
}
