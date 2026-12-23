package com.junkfood.seal

import com.junkfood.seal.ui.page.nj.NjCaption
import com.junkfood.seal.ui.page.nj.NjSites
import com.junkfood.seal.ui.page.nj.NjSponsor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 4.17.0: Beitragstext, SponsorBlock, schnelle Webseiten. */
@RunWith(RobolectricTestRunner::class)
@Config(application = NjTestApp::class, sdk = [34])
class Nj417Test {
    @Test
    fun hashtags() {
        val t = "وصفة الكبة الحلبية 😍 جرّبوها!\n#كبة #مطبخ_حلبي #وصفات #كبة"
        assertEquals(listOf("#كبة", "#مطبخ_حلبي", "#وصفات"), NjCaption.hashtags(t, null))
        // YouTube: Schlagwörter als #Wort, wenn der Text keine Hashtags hat
        assertEquals(listOf("#Deutsch_lernen", "#A1"), NjCaption.hashtags("Lektion 1", listOf("Deutsch lernen", "A1", "")))
        val cap = NjCaption.Cap(t, NjCaption.hashtags(t, null), "Teta", "@teta", "Instagram", "")
        assertEquals("وصفة الكبة الحلبية 😍 جرّبوها!", NjCaption.body(cap))
        assertEquals(t, NjCaption.all(cap))
        val yt = NjCaption.Cap("Lektion 1", listOf("#A1"), "NJ", "", "Youtube", "")
        assertEquals("Lektion 1\n\n#A1", NjCaption.all(yt))
    }

    @Test
    fun handles() {
        assertEquals("@teta_kitchen", NjCaption.handleOf("teta_kitchen", "123456", "Teta Kitchen"))
        assertEquals("@njvideo", NjCaption.handleOf("NJ Video Kanal", "@njvideo", "NJ"))
        assertEquals("NJ Video", NjCaption.handleOf("NJ Video Kanal", "UCabc", "NJ Video"))
    }

    @Test
    fun sponsor() {
        assertEquals("dQw4w9WgXcQ", NjSponsor.videoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=3"))
        assertEquals("dQw4w9WgXcQ", NjSponsor.videoId("https://youtu.be/dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", NjSponsor.videoId("https://youtube.com/shorts/dQw4w9WgXcQ?si=x"))
        assertNull(NjSponsor.videoId("https://vimeo.com/123"))
        assertEquals(4, NjSponsor.prefix("abc").length)
        val json =
            """[{"videoID":"other","segments":[]},{"videoID":"dQw4w9WgXcQ","segments":[
              {"segment":[10.5,40.0],"category":"sponsor","actionType":"skip","videoDuration":212.0},
              {"segment":[100.0,100.4],"category":"sponsor","actionType":"skip","videoDuration":212.0},
              {"segment":[150.0,160.0],"category":"selfpromo","actionType":"mute","videoDuration":212.0}]}]"""
        val segs = NjSponsor.parse(json, "dQw4w9WgXcQ")
        assertEquals(1, segs.size)
        assertEquals(10_500L, segs[0].start)
        assertEquals(40_000L, segs[0].end)
        // Datei gleich lang → nutzbar; gekürzt (SponsorBlock beim Laden entfernt) → nicht
        assertEquals(1, NjSponsor.usable(segs, 212_600).size)
        assertTrue(NjSponsor.usable(segs, 182_000).isEmpty())
        assertEquals(segs[0], NjSponsor.hit(segs, 12_000, emptySet()))
        assertNull(NjSponsor.hit(segs, 12_000, setOf(10_500L)))
        assertNull(NjSponsor.hit(segs, 5_000, emptySet()))
    }

    @Test
    fun sites() {
        assertEquals("https://example.com", NjSites.toUrl("example.com"))
        assertEquals("https://m.youtube.com/x", NjSites.toUrl(" https://m.youtube.com/x "))
        assertTrue(NjSites.toUrl("German lesson A1").startsWith("https://duckduckgo.com/?q=German"))
        assertEquals("youtube.com", NjSites.host("https://m.youtube.com/watch?v=1"))
        assertEquals(7, NjSites.defaults.size) // + eigener Platz = 8 → 4×2 ohne Lücke
    }
}
