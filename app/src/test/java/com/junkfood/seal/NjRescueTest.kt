package com.junkfood.seal

import com.junkfood.seal.ui.page.nj.NjRescue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NjRescueTest {
    @Test
    fun links() {
        assertTrue(NjRescue.handles("https://www.threads.com/share/BAVb8UWbGv"))
        assertTrue(NjRescue.handles("https://www.threads.net/@nj/post/C1abc"))
        assertTrue(NjRescue.handles("https://www.instagram.com/p/Dgsn_1oB8r7/?igsh=x"))
        assertFalse(NjRescue.handles("https://www.youtube.com/watch?v=1"))
        assertFalse(NjRescue.handles("https://evil.com/?u=instagram.com/p/x"))
        assertEquals("Dgsn_1oB8r7", NjRescue.igCode("https://www.instagram.com/p/Dgsn_1oB8r7/?igsh=x"))
        assertEquals("C9xyz", NjRescue.igCode("https://instagram.com/reel/C9xyz/"))
        assertEquals("C9xyz", NjRescue.igCode("https://www.instagram.com/someone/p/C9xyz/"))
        assertEquals("1", NjRescue.igMediaId("B"))
        assertEquals("64", NjRescue.igMediaId("BA"))
        assertEquals("63", NjRescue.igMediaId("_"))
    }

    @Test
    fun parsesApiJson() {
        val json = """{"items":[{"code":"X","user":{"username":"nawras.j"},"image_versions2":{"candidates":[{"width":1080,"url":"https://scontent.cdninstagram.com/a.jpg?x=1"}]},"video_versions":[{"type":101,"width":720,"url":"https:\/\/scontent.cdninstagram.com\/v.mp4?a=1&b=2","id":"1"},{"type":102,"url":"https://scontent.cdninstagram.com/v2.mp4"}]}]}"""
        val f = NjRescue.parse(json)
        assertEquals(listOf("https://scontent.cdninstagram.com/v.mp4?a=1&b=2"), f.videos)
        assertEquals("nawras.j", f.author)
        assertEquals(1, f.images.size)
    }

    @Test
    fun parsesDoubleEscapedEmbed() {
        val html = """<script>window.x={\"contextJSON\":\"{\\\"video_url\\\":\\\"https:\\\/\\\/scontent.cdninstagram.com\\\/e.mp4?q=1\\\\u0026r=2\\\"}\"}</script>"""
        val f = NjRescue.parse(html)
        assertEquals(listOf("https://scontent.cdninstagram.com/e.mp4?q=1&r=2"), f.videos)
    }

    @Test
    fun imagesAndCookies() {
        val f = NjRescue.parse("""{"display_url":"https://x.com/1.jpg","display_url":"https://x.com/2.jpg","video_versions":null}""")
        assertTrue(f.videos.isEmpty())
        assertEquals(2, f.images.size)
        val c = NjRescue.netscape("sessionid=abc; csrftoken=def", ".instagram.com")
        assertTrue(c.contains(".instagram.com\tTRUE\t/\tTRUE\t"))
        assertTrue(c.contains("\tsessionid\tabc"))
        assertTrue(c.contains("\tcsrftoken\tdef"))
    }
}
