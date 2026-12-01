package com.junkfood.seal

import com.junkfood.seal.ui.page.nj.NjCompressLevel
import com.junkfood.seal.ui.page.nj.njCompressEstimate
import com.junkfood.seal.ui.page.nj.njCompressFitsWhatsApp
import com.junkfood.seal.ui.page.nj.njCompressTarget
import com.junkfood.seal.ui.page.nj.njSplitPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NjToolsMathTest {
    @Test
    fun splitPlan_equalParts_noTinyRest() {
        // 2:05 bei 60 s → 3 Teile à ~41,7 s statt 60 + 60 + 5
        val plan = njSplitPlan(125_000, 60_000)
        assertEquals(3, plan.size)
        assertTrue(plan.all { it.second in 41_000..42_000 })
        assertEquals(125_000L, plan.sumOf { it.second })
        assertEquals(0L, plan.first().first)
    }

    @Test
    fun splitPlan_shortVideo_onePart() {
        assertEquals(listOf(0L to 45_000L), njSplitPlan(45_000, 60_000))
    }

    @Test
    fun compress_whatsapp_fitsUnder16MB() {
        for (minutes in listOf(1, 3, 6)) {
            val ms = minutes * 60_000L
            assertTrue("$minutes min", njCompressEstimate(NjCompressLevel.WhatsApp, ms) < 16L * 1024 * 1024)
            assertTrue(njCompressFitsWhatsApp(ms))
        }
        // 10 Minuten passen nicht – die App zeigt dann einen Hinweis auf „Für Status“
        assertTrue(!njCompressFitsWhatsApp(10 * 60_000L))
        // kurzes Video → höhere Auflösung, langes → kleinere
        assertEquals(720, njCompressTarget(NjCompressLevel.WhatsApp, 60_000).first)
        assertEquals(360, njCompressTarget(NjCompressLevel.WhatsApp, 10 * 60_000).first)
    }
}
