package com.junkfood.seal

import com.junkfood.seal.ui.page.nj.NjFbMedia
import com.junkfood.seal.ui.page.nj.NjFbMedia.Kind
import org.junit.Assert.assertEquals
import org.junit.Test

class NjFbMediaTest {
    private val v = "https://video-fra3-1.xx.fbcdn.net/o1/v/t2/f2/m69/abc.mp4?efg=x&bytestart=0&byteend=9999&_nc_ht=x"

    @Test
    fun cleanRemovesByteRanges() {
        assertEquals("https://video-fra3-1.xx.fbcdn.net/o1/v/t2/f2/m69/abc.mp4?efg=x&_nc_ht=x", NjFbMedia.clean(v))
        assertEquals("https://a.fbcdn.net/x.mp4?_nc=1", NjFbMedia.clean("https://a.fbcdn.net/x.mp4?bytestart=5&_nc=1"))
    }

    @Test
    fun classifyByTag() {
        assertEquals(Kind.Audio, NjFbMedia.classify(v, "dash_ln_heaac_vbr3_audio"))
        assertEquals(Kind.Video, NjFbMedia.classify(v, "dash_vp9_720p"))
        assertEquals(Kind.Progressive, NjFbMedia.classify(v, "xpv_progressive"))
        assertEquals(Kind.Image, NjFbMedia.classify("https://scontent.fbcdn.net/v/t39/p.jpg?x=1", ""))
        assertEquals(Kind.None, NjFbMedia.classify("https://evil.example/fbcdn.net/x.mp4", ""))
    }

    @Test
    fun pickPrefersVisibleVideoThenDashPair() {
        val now = 100_000L
        val seen = listOf(
            NjFbMedia.Media("https://a.fbcdn.net/v.mp4", Kind.Video, now - 1000),
            NjFbMedia.Media("https://a.fbcdn.net/a.mp4", Kind.Audio, now - 900),
        )
        assertEquals("https://x.fbcdn.net/p.mp4", NjFbMedia.pick("https://x.fbcdn.net/p.mp4?bytestart=1", null, seen, now).single().url)
        assertEquals(2, NjFbMedia.pick("blob:https://m.facebook.com/1", null, seen, now).size)
        assertEquals(Kind.Image, NjFbMedia.pick("", "https://s.fbcdn.net/i.jpg", emptyList(), now).single().kind)
        assertEquals(0, NjFbMedia.pick(null, null, seen, now + 60_000).size)
    }
}
