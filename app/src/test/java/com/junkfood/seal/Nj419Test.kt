package com.junkfood.seal

import com.junkfood.seal.ui.page.nj.NjMusicSkip
import com.junkfood.seal.ui.page.nj.NjSongSwap
import com.junkfood.seal.ui.page.nj.NjSongText
import com.junkfood.seal.ui.page.nj.NjSponsor
import com.junkfood.seal.ui.page.nj.NjTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 4.19.0: Liedangaben, Lied statt Clip, Nicht-Musik überspringen. */
@RunWith(RobolectricTestRunner::class)
@Config(application = NjTestApp::class, sdk = [34])
class Nj419Test {
    @Test
    fun cleanAndSplit() {
        assertEquals("Fairuz" to "Kifak Inta", NjSongText.split("Fairuz - Kifak Inta | فيروز كيفك انت", "FairuzVEVO"))
        assertEquals("Layali El Sham", NjSongText.split("Layali El Sham (Official Video) 4K HD", "Firqat Al Nour Official").second)
        assertEquals("Firqat Al Nour", NjSongText.split("Layali El Sham (Official Video) 4K HD", "Firqat Al Nour Official").first)
        assertEquals("Ya Habibi - Remix" , NjSongText.clean("【Lyrics】Ya Habibi - Remix !!!"))
        assertEquals("عمرو دياب" to "يتعلموا", NjSongText.split("عمرو دياب - يتعلموا | فيديو كليب حصري", "Amr Diab"))
        // AC/DC und Bindestriche im Wort bleiben
        assertEquals("AC/DC" to "Back In Black", NjSongText.split("AC/DC - Back In Black (Official Music Video)", "acdcVEVO"))
        assertEquals("Artist", NjSongText.cleanChannel("Artist - Topic"))
        assertEquals("NJ" to "Ya Habibi (Remix 2026)", NjSongText.split("【Lyrics】Ya Habibi - Remix 2026 !!!", "NJ"))
        assertEquals("ليالي الشام", NjSongText.norm("لَيالِي الشّام"))
        assertEquals(NjSongText.norm("أغنية"), NjSongText.norm("اغنيه"))
    }

    @Test
    fun clipDetection() {
        assertTrue(NjSongSwap.isClip("Amr Diab - Yetalmo (Official Music Video)", "Amr Diab", "Youtube"))
        assertTrue(NjSongSwap.isClip("عمرو دياب - يتعلموا فيديو كليب", "Amr Diab", "Youtube"))
        assertTrue(NjSongSwap.isClip("Song | MV", "X", "Youtube"))
        assertFalse(NjSongSwap.isClip("Yetalmo", "Amr Diab - Topic", "Youtube"))
        assertFalse(NjSongSwap.isClip("Deutsch A2 – Trennbare Verben", "NJ", "Youtube"))
        assertFalse(NjSongSwap.isClip("Song (Official Video)", "X", "Vimeo"))
        assertFalse(NjSongSwap.isClip("Eclipse of the heart", "X", "Youtube"))
    }

    @Test
    fun pickSong() {
        val hits =
            listOf(
                NjSongSwap.Hit("u1", "Amr Diab - Yetalmo (Official Music Video)", "Amr Diab", 300),
                NjSongSwap.Hit("u2", "Yetalmo (Live)", "Some Fan - Topic", 250),
                NjSongSwap.Hit("u3", "Yetalmo", "Amr Diab - Topic", 238),
                NjSongSwap.Hit("u4", "Yetalmo (Remix)", "Amr Diab - Topic", 400),
            )
        assertEquals("u3", NjSongSwap.pick("Amr Diab - Yetalmo (Official Music Video)", "Amr Diab", 312, hits)?.url)
        // anderer Titel → nichts
        assertNull(NjSongSwap.pick("Amr Diab - Habibi (Official Video)", "Amr Diab", 312, hits))
        // viel zu kurz → nichts
        assertNull(NjSongSwap.pick("Amr Diab - Yetalmo (Official Video)", "Amr Diab", 600, hits.filter { it.url == "u3" }))
        assertTrue(NjSongSwap.query("Amr Diab - Yetalmo (Official Music Video)", "Amr Diab").contains("Yetalmo"))
    }

    @Test
    fun tagsAndTidy() {
        val a = NjTags.args("/m/a.mp3", "/c/c.jpg", "/m/.t.mp3", NjTags.Tags("T", "A", "B"))
        assertTrue(a.containsAll(listOf("-map", "1:v", "attached_pic", "title=T", "artist=A", "album=B")))
        assertTrue(a.contains("-id3v2_version"))
        val o = NjTags.args("/m/a.opus", "/c/c.jpg", "/m/.t.opus", NjTags.Tags("T", "A", ""))
        assertFalse(o.contains("1:v"))
        assertNotNull(NjTags.messy("Fairuz - Kifak Inta (Official Video) HD", "FairuzVEVO"))
        assertNull(NjTags.messy("Kifak Inta", "Fairuz"))
    }

    @Test
    fun skipKind() {
        val d = 300_000L
        assertEquals(NjMusicSkip.Kind.Intro, NjMusicSkip.kind(NjSponsor.Seg(0, 34_000, d, "music_offtopic"), d))
        assertEquals(NjMusicSkip.Kind.Outro, NjMusicSkip.kind(NjSponsor.Seg(280_000, 300_000, d, "music_offtopic"), d))
        assertEquals(NjMusicSkip.Kind.Part, NjMusicSkip.kind(NjSponsor.Seg(100_000, 120_000, d, "music_offtopic"), d))
    }
}
