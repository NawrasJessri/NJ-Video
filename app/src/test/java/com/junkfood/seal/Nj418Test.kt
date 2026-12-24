package com.junkfood.seal

import com.junkfood.seal.ui.page.nj.NjDirectShare
import com.junkfood.seal.ui.page.nj.NjPinterest
import com.junkfood.seal.ui.page.nj.NjSizeTarget
import com.junkfood.seal.ui.page.nj.NjTikTok
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 4.18.0: Größe nach Ziel, Pinterest-Pinnwand, TikTok ohne Wasserzeichen, Teilen-Ziele. */
@RunWith(RobolectricTestRunner::class)
@Config(application = NjTestApp::class, sdk = [34])
class Nj418Test {
    private val MB = NjSizeTarget.MB

    @Test
    fun sizePlan() {
        // 3 Minuten 1080p (120 MB) → 25 MB: gut 1 Mbit/s → 480p, mittlere Qualität
        val mail = NjSizeTarget.plan(180_000, 120 * MB, 1080, 25 * MB)
        assertTrue(mail.possible)
        assertFalse(mail.alreadySmaller)
        assertEquals(480, mail.height)
        assertEquals(NjSizeTarget.Quality.Medium, mail.quality)
        // gesamte Bitrate bleibt unter dem Ziel
        assertTrue((mail.videoBps + NjSizeTarget.AUDIO_BPS) * 180.0 / 8 < 25 * MB)
        // kurzes Video, großes Ziel → volle Höhe, aber nie höher als die Quelle
        assertEquals(720, NjSizeTarget.plan(20_000, 30 * MB, 720, 25 * MB).height)
        // bereits kleiner
        assertTrue(NjSizeTarget.plan(60_000, 10 * MB, 720, 16 * MB).alreadySmaller)
        // 1 Stunde in 5 MB: nicht machbar
        assertFalse(NjSizeTarget.plan(3_600_000, 900 * MB, 1080, 5 * MB).possible)
        assertEquals(50 * MB, NjSizeTarget.half(100 * MB))
        assertEquals(2 * MB, NjSizeTarget.half(MB))
    }

    @Test
    fun pinterestUrls() {
        assertEquals("nawras" to "rezepte", NjPinterest.boardPath("https://www.pinterest.com/nawras/rezepte/"))
        assertEquals("nawras" to "wohnen ideen", NjPinterest.boardPath("https://de.pinterest.com/nawras/wohnen%20ideen/?invite=1"))
        assertEquals("a" to "b", NjPinterest.boardPath("https://pinterest.co.uk/a/b/section1/"))
        assertNull(NjPinterest.boardPath("https://www.pinterest.com/pin/123456789/"))
        assertNull(NjPinterest.boardPath("https://www.pinterest.com/search/pins/?q=cake"))
        assertNull(NjPinterest.boardPath("https://www.pinterest.com/nawras/"))
        assertNull(NjPinterest.boardPath("https://www.pinterest.com/nawras/_saved/"))
        assertNull(NjPinterest.boardPath("https://www.youtube.com/a/b/"))
        assertTrue(NjPinterest.isBoard("https://www.pinterest.de/nawras/rezepte"))
    }

    @Test
    fun pinterestFeed() {
        val json =
            JSONObject(
                """
            {"resource_response":{"bookmark":"Y2JVSG","data":[
              {"type":"pin","id":"1","images":{"236x":{"url":"https://i.pinimg.com/236x/a.jpg"},"orig":{"url":"https://i.pinimg.com/originals/a.jpg"}}},
              {"type":"pin","id":"2","images":{"236x":{"url":"https://i.pinimg.com/236x/b.jpg"}},
               "videos":{"video_list":{"V_HLSV4":{"url":"https://v.pinimg.com/b.m3u8"},"V_720P":{"url":"https://v.pinimg.com/b720.mp4","width":720},"V_EXP3":{"url":"https://v.pinimg.com/b3.mp4","width":360}}}},
              {"type":"pin","id":"3","images":{"orig":{"url":"https://i.pinimg.com/originals/c.jpg"}},
               "story_pin_data":{"pages":[{"blocks":[{"video":{"video_list":{"V_HLSV3_MOBILE":{"url":"https://v.pinimg.com/c.m3u8"}}}}]}]}},
              {"type":"story","id":"9"},
              {"type":"pin","id":"4"}
            ]}}
            """
            )
        val (pins, next) = NjPinterest.parseFeed(json)
        assertEquals("Y2JVSG", next)
        assertEquals(listOf("1", "2", "3"), pins.map { it.id })
        assertEquals("https://i.pinimg.com/originals/a.jpg", pins[0].image)
        assertFalse(pins[0].isVideo)
        assertEquals("https://v.pinimg.com/b720.mp4", pins[1].video)
        assertTrue(pins[1].isVideo)
        // nur HLS → yt-dlp übernimmt
        assertNull(pins[2].video)
        assertTrue(pins[2].needsYtdlp)
        // Ende
        assertNull(NjPinterest.parseFeed(JSONObject("""{"resource_response":{"bookmark":"-end-","data":[]}}""")).second)
        assertEquals("Mein Board ", NjPinterest.safeName("Mein/Board?").let { it + " " }.replace("  ", " "))
    }

    @Test
    fun tiktok() {
        assertTrue(NjTikTok.isTikTok("https://www.tiktok.com/@nj/video/7300000000000000000"))
        assertTrue(NjTikTok.isTikTok("https://vm.tiktok.com/ZMabc/"))
        assertFalse(NjTikTok.isTikTok("https://www.youtube.com/watch?v=x"))
        assertTrue(NjTikTok.CLEAN_FORMAT.contains("watermark"))
    }

    @Test
    fun directShareIcon() {
        val b = NjDirectShare.icon(false)
        assertEquals(216, b.width)
        NjDirectShare.icon(true)
    }
}
