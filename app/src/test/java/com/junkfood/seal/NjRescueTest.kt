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

    @Test
    fun telegram() {
        assertTrue(NjRescue.handles("https://t.me/Marodeutsch/10794"))
        assertEquals("Marodeutsch" to "10794", NjRescue.tgPost("https://t.me/Marodeutsch/10794"))
        assertEquals("Marodeutsch" to "10794", NjRescue.tgPost("https://t.me/s/Marodeutsch/10794?single"))
        assertEquals(null, NjRescue.tgPost("https://t.me/c/1234567/89"))
        assertEquals(null, NjRescue.tgPost("https://t.me/Marodeutsch"))
        val html =
            """<div class="tgme_widget_message_photo_wrap blured" style="width:800px;background-image:url('https://cdn4.telesco.pe/file/p1.jpg')"></div>""" +
                """<video src="https://cdn4.telesco.pe/file/v1.mp4?token=a&amp;b=2" class="tgme_widget_message_video js-message_video" width="100%"></video>""" +
                """<audio src="https://cdn4.telesco.pe/file/voice.ogg" class="tgme_widget_message_voice js-message_voice"></audio>"""
        val f = NjRescue.parseTelegram(html)
        assertEquals(listOf("https://cdn4.telesco.pe/file/v1.mp4?token=a&b=2", "https://cdn4.telesco.pe/file/voice.ogg"), f.videos)
        assertEquals(listOf("https://cdn4.telesco.pe/file/p1.jpg"), f.images)
        assertTrue(NjRescue.tgTooBig("""<div class="message_media_not_supported">Media is too big</div>"""))
        // private Links bekommen eine verständliche Erklärung
        val e = NjRescue.explain("https://t.me/c/1234567/89", RuntimeException("x"))
        assertEquals(NjRescue.TG_MARK, e.message)
        val keep = RuntimeException("y")
        assertTrue(NjRescue.explain("https://youtube.com/watch?v=1", keep) === keep)
    }

    @Test
    fun sniffsAudio() {
        val f = java.io.File.createTempFile("njsniff", ".bin")
        f.writeBytes("OggS".toByteArray() + ByteArray(20))
        assertEquals("ogg", NjRescue.sniffAudio(f))
        f.writeBytes("ID3".toByteArray() + ByteArray(20))
        assertEquals("mp3", NjRescue.sniffAudio(f))
        f.writeBytes(byteArrayOf(0, 0, 0, 0x18) + "ftypmp42".toByteArray() + ByteArray(20))
        assertEquals(null, NjRescue.sniffAudio(f))
        f.delete()
    }

    @Test
    fun sorting() {
        fun i(id: Int, t: String, p: String) =
            com.junkfood.seal.database.objects.DownloadedVideoInfo(id, t, "a", "u", "", p)
        val l = listOf(i(1, "beta", "/1"), i(2, "Alpha", "/2"), i(3, "gamma", "/3"))
        assertEquals(listOf(3, 2, 1), com.junkfood.seal.ui.page.nj.NjSort.apply(l, com.junkfood.seal.ui.page.nj.NjSort.Newest).map { it.id })
        assertEquals(listOf(1, 2, 3), com.junkfood.seal.ui.page.nj.NjSort.apply(l, com.junkfood.seal.ui.page.nj.NjSort.Oldest).map { it.id })
        assertEquals(listOf(2, 1, 3), com.junkfood.seal.ui.page.nj.NjSort.apply(l, com.junkfood.seal.ui.page.nj.NjSort.Name).map { it.id })
        val sizes = mapOf("/1" to 5L, "/2" to 50L, "/3" to 1L)
        assertEquals(listOf(2, 1, 3), com.junkfood.seal.ui.page.nj.NjSort.apply(l, com.junkfood.seal.ui.page.nj.NjSort.Largest, size = { sizes[it]!! }).map { it.id })
        val plays = mapOf("/1" to 9, "/2" to 0, "/3" to 2)
        assertEquals(listOf(1, 3, 2), com.junkfood.seal.ui.page.nj.NjSort.apply(l, com.junkfood.seal.ui.page.nj.NjSort.MostPlayed, plays = { plays[it]!! }).map { it.id })
        assertEquals("3:07", com.junkfood.seal.ui.page.nj.NjLocalThumb.format(187_000))
        assertEquals("1:02:05", com.junkfood.seal.ui.page.nj.NjLocalThumb.format(3_725_000))
    }
}
