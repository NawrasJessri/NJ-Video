package com.junkfood.seal

import com.junkfood.seal.ui.page.nj.NjLinkClean
import com.junkfood.seal.ui.page.nj.NjNames
import com.junkfood.seal.ui.page.nj.NjWeather
import com.junkfood.seal.ui.page.nj.NjWebActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = NjTestApp::class, sdk = [34])
class Nj490Test {
    @Test
    fun cleanLinks() {
        assertEquals("https://youtu.be/abc", NjLinkClean.clean("https://youtu.be/abc?si=XyZ123"))
        assertEquals("https://www.youtube.com/watch?v=abc&t=42", NjLinkClean.clean("https://www.youtube.com/watch?v=abc&feature=share&t=42&utm_source=wa"))
        assertEquals("https://www.instagram.com/reel/C1/", NjLinkClean.clean("https://www.instagram.com/reel/C1/?igsh=MTZ4"))
        assertEquals("https://www.facebook.com/watch/?v=9", NjLinkClean.clean("https://www.facebook.com/watch/?v=9&fbclid=IwAR0&mibextid=Nif5oz"))
        assertEquals("https://x.com/a/status/1", NjLinkClean.clean("https://x.com/a/status/1?s=20&t=abc"))
        assertEquals("https://example.com/v.mp4#x", NjLinkClean.clean("https://example.com/v.mp4?utm_medium=x#x"))
        assertEquals("https://example.com/p?id=1", NjLinkClean.clean("https://example.com/p?id=1"))
        assertEquals("not a url", NjLinkClean.clean("not a url"))
    }

    @Test
    fun names() {
        assertEquals("%(channel,uploader,extractor_key)s – ", NjNames.prefix("%(title).200B.%(ext)s", enabled = true))
        assertEquals("", NjNames.prefix("%(title).200B.%(ext)s", enabled = false))
        assertEquals("", NjNames.prefix("%(uploader)s - %(title)s.%(ext)s", enabled = true))
    }

    private fun wx(code: Int, temp: Int, hours: List<Pair<Int, Int>>, max: Int = 10) =
        NjWeather.Wx(temp, code, true, max, 0, "", 0L, hours.mapIndexed { i, (c, t) -> NjWeather.Hour(14 + i, t, c, true) })

    @Test
    fun hints() {
        assertEquals(NjWeather.Hint(NjWeather.HintKind.RainStops, 16), NjWeather.hint(wx(61, 8, listOf(61 to 8, 61 to 8, 3 to 7))))
        assertEquals(NjWeather.HintKind.RainAllDay, NjWeather.hint(wx(61, 8, listOf(61 to 8, 63 to 8)))!!.kind)
        assertEquals(NjWeather.Hint(NjWeather.HintKind.RainStarts, 15), NjWeather.hint(wx(1, 8, listOf(1 to 8, 61 to 8))))
        assertEquals(NjWeather.Hint(NjWeather.HintKind.Frost, 15), NjWeather.hint(wx(1, 2, listOf(1 to 1, 1 to -1))))
        assertEquals(NjWeather.HintKind.Hot, NjWeather.hint(wx(1, 31, listOf(1 to 32), max = 33))!!.kind)
        assertNull(NjWeather.hint(wx(1, 12, listOf(1 to 12, 2 to 11))))
    }

    @Test
    fun browserPick() {
        val json = """{"v":[{"s":"https://cdn/a.mp4","p":false,"w":640},{"s":"https://cdn/b.mp4","p":true,"w":320}],"ov":"","u":"https://site/p"}"""
        assertEquals("https://cdn/b.mp4", NjWebActivity.pick(json, emptyList(), "https://site/p"))
        assertEquals("https://cdn/x.m3u8", NjWebActivity.pick("""{"v":[],"ov":"","u":"https://site/p"}""", listOf("https://cdn/1.mp4", "https://cdn/x.m3u8"), "https://site/p"))
        assertEquals("https://site/p", NjWebActivity.pick(null, emptyList(), "https://site/p"))
    }
}
