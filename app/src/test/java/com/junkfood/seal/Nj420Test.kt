package com.junkfood.seal

import com.junkfood.seal.ui.page.nj.NjBackgroundHelp
import com.junkfood.seal.ui.page.nj.NjDaySong
import com.junkfood.seal.ui.page.nj.NjLoudness
import com.junkfood.seal.ui.page.nj.NjPlay
import com.junkfood.seal.ui.page.nj.NjPrayer
import com.junkfood.seal.ui.page.nj.NjRadio
import com.junkfood.seal.ui.page.nj.NjSmartDl
import com.junkfood.seal.ui.page.nj.NjStream
import com.junkfood.seal.ui.page.nj.NjTrack
import com.junkfood.seal.ui.page.nj.NjVideoBoost
import com.junkfood.seal.ui.page.nj.NjWeekly
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 4.2.0: Hören vor dem Laden, Radio, Lautheit, Ordner, Gebetszeiten, Persönliches. */
@RunWith(RobolectricTestRunner::class)
@Config(application = NjTestApp::class, sdk = [34])
class Nj420Test {
    @Test
    fun streamResolve() {
        val r = NjStream.parseResolved("""{"url":"https://rr1.googlevideo.com/a.m4a","http_headers":{"User-Agent":"UA","Accept":"*/*"}}""")
        assertNotNull(r)
        assertEquals("https://rr1.googlevideo.com/a.m4a", r!!.url)
        assertEquals("UA", r.headers["User-Agent"])
        val r2 = NjStream.parseResolved("""{"requested_formats":[{"url":"https://x/v"},{"url":"https://x/a"}]}""")
        assertEquals("https://x/v", r2!!.url)
        assertNull(NjStream.parseResolved("not json"))
        val t = NjStream.track("https://youtu.be/abc", "Song", "Artist", "")
        assertTrue(NjStream.isStream(t.path))
        assertEquals("https://youtu.be/abc", NjStream.pageUrl(t.path))
    }

    @Test
    fun radio() {
        assertEquals("dQw4w9WgXcQ", NjRadio.videoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=RD"))
        assertEquals("dQw4w9WgXcQ", NjRadio.videoId("https://youtu.be/dQw4w9WgXcQ?si=x"))
        val out = """{"entries":[{"id":"seed1","title":"A - B","duration":200},
            {"id":"n1","title":"Fairuz - Kifak Inta","duration":240},
            {"id":"long","title":"Mix 3h","duration":10800},
            {"id":"n2","title":"Song","channel":"Singer","duration":180}]}"""
        val list = NjRadio.parse(out, "seed1")
        assertEquals(2, list.size)
        assertTrue(list[0].path.endsWith("v=n1"))
        assertEquals("https://i.ytimg.com/vi/n2/hqdefault.jpg", list[1].cover)
    }

    @Test
    fun loudness() {
        val lines = listOf("[Parsed_ebur128_0] Summary:", "  Integrated loudness:", "    I:         -19.4 LUFS", "    Threshold: -29.6 LUFS")
        assertEquals(-19.4f, NjLoudness.parse(lines)!!, 0.01f)
        assertNull(NjLoudness.parse(listOf("    I:         -70.0 LUFS")))
        assertEquals(0, NjVideoBoost.gainMb(-12f))
        assertEquals(400, NjVideoBoost.gainMb(-20f))
        assertEquals(1200, NjVideoBoost.gainMb(-40f))
        assertEquals(0, NjVideoBoost.gainMb(null))
    }

    @Test
    fun folders() {
        assertEquals("Fairuz", NjSmartDl.subfolder(true, "Fairuz - Kifak Inta (Official Video)", "Fairuz VEVO", "Youtube", "%(title)s.%(ext)s", true))
        assertEquals("Adele", NjSmartDl.subfolder(true, "Hello", "Adele - Topic", "Youtube", "%(title)s.%(ext)s", true))
        assertEquals("Youtube", NjSmartDl.subfolder(false, "Clip", "x", "YoutubeTab", "%(title)s.%(ext)s", true))
        assertNull(NjSmartDl.subfolder(false, "Clip", "x", "Youtube", "%(uploader)s/%(title)s.%(ext)s", true))
        assertNull(NjSmartDl.subfolder(true, "Clip", "x", "Youtube", "%(title)s", false))
        assertEquals(NjBackgroundHelp.Brand.Xiaomi, NjBackgroundHelp.brand("redmi"))
        assertEquals(NjBackgroundHelp.Brand.Huawei, NjBackgroundHelp.brand("honor"))
        assertEquals(NjBackgroundHelp.Brand.Other, NjBackgroundHelp.brand("google"))
    }

    @Test
    fun prayerTimes() {
        val tz = TimeZone.getTimeZone("Europe/Berlin")
        val cal = Calendar.getInstance(tz).apply { set(2026, Calendar.MARCH, 20, 12, 0, 0) }
        val (lat, lon) = NjPrayer.location(tz)
        val t = NjPrayer.times(cal, lat, lon)
        // Mainz, 20.03.2026 (MEZ): Dhuhr ≈ 12:35, Maghrib ≈ 18:35, Fajr ≈ 05:00
        assertTrue("dhuhr ${t[1]}", t[1]!! in (12 * 60 + 25)..(12 * 60 + 45))
        assertTrue("maghrib ${t[3]}", t[3]!! in (18 * 60 + 20)..(18 * 60 + 50))
        assertTrue("fajr ${t[0]}", t[0]!! in (4 * 60 + 40)..(5 * 60 + 25))
        assertTrue("asr ${t[2]}", t[2]!! in (15 * 60 + 30)..(16 * 60 + 10))
        assertEquals(1f, NjPrayer.factorAt(600f, listOf(700)), 0.001f)
        assertEquals(.2f, NjPrayer.factorAt(702f, listOf(700)), 0.001f)
        assertTrue(NjPrayer.factorAt(704.5f, listOf(700)) in .2f..1f)
    }

    @Test
    fun personal() {
        val lib = listOf(NjTrack("/a.mp3", "A"), NjTrack("/b.mp3", "B"), NjTrack("/c.mp3", "C"))
        val plays = mapOf("/b.mp3" to NjPlay(count = 5, last = 1))
        assertEquals("/b.mp3", NjDaySong.pick(lib, plays, 2026100)!!.path)
        assertEquals(NjDaySong.pick(lib, emptyMap(), 5), NjDaySong.pick(lib, emptyMap(), 5))
        assertNull(NjDaySong.pick(emptyList(), plays))
        val now = 10L * NjWeekly.WEEK
        val s = NjWeekly.summarize(
            mapOf("/a.mp3" to NjPlay(3, now - 1000), "/b.mp3" to NjPlay(9, now - 2 * NjWeekly.WEEK)),
            mapOf("/a.mp3" to "Song A"), listOf(now - 5000, now - 3 * NjWeekly.WEEK), now,
        )
        assertEquals(1, s.songs)
        assertEquals(3, s.plays)
        assertEquals("Song A", s.top)
        assertEquals(1, s.downloads)
        // 4.3.0: Beitragstitel sind keine Lieder, Titel werden bereinigt
        val fb = NjTrack("/f.mp3", "1.2M views · 36K reactions | Funny clip")
        assertEquals(false, NjDaySong.isSong(fb))
        assertEquals(false, NjDaySong.isSong(NjTrack("/g.mp3", "فيديو رائع 500 مشاهدة")))
        assertNull(NjDaySong.pick(listOf(fb), emptyMap()))
        assertEquals("Fairuz - Nassam Alayna", NjDaySong.clean("Fairuz - Nassam Alayna (Official Video) | Rotana"))
        assertEquals("Song", NjDaySong.pick(listOf(fb, NjTrack("/s.mp3", "Song [Lyrics]")), emptyMap())!!.title)
    }
}
