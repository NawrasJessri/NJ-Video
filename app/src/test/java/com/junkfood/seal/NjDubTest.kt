package com.junkfood.seal

import com.junkfood.seal.ui.page.nj.NjDub
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NjDubTest {
    @Test
    fun rollingYoutubeCaptionsAreDeduplicated() {
        val vtt = """
            WEBVTT
            Kind: captions
            Language: ar

            00:00:01.000 --> 00:00:03.000 align:start position:0%
            مرحبا<00:00:01.500><c> بكم</c>

            00:00:03.000 --> 00:00:03.010
            مرحبا بكم

            00:00:03.010 --> 00:00:05.000
            مرحبا بكم
            في هذا الدرس.

            00:00:09.000 --> 00:00:11.500
            [موسيقى] السؤال الأول؟
        """.trimIndent()
        val cues = NjDub.parse(vtt)
        assertEquals(2, cues.size)
        assertEquals("مرحبا بكم في هذا الدرس.", cues[0].text)
        assertEquals(1000L, cues[0].start)
        assertEquals("السؤال الأول؟", cues[1].text)
    }

    @Test
    fun srtIsParsed() {
        val srt = "1\n00:00:00,500 --> 00:00:02,000\nHallo zusammen.\n\n2\n01:00:00,000 --> 01:00:02,000\nEnde!\n"
        val cues = NjDub.parse(srt)
        assertEquals(2, cues.size)
        assertTrue(cues[1].start == 3_600_000L)
    }
}
