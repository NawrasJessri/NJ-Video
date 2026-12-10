package com.junkfood.seal

import com.junkfood.seal.ui.page.nj.NjMatch
import com.junkfood.seal.ui.page.nj.NjSearch
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 3.6.0 „Abgleichen & laden“: Erkennung, schema.org-Auswertung, Trefferquote. */
@RunWith(RobolectricTestRunner::class)
@Config(application = NjTestApp::class, sdk = [34])
class NjMatchTest {
    @Test
    fun services() {
        assertEquals("Spotify", NjMatch.service("https://open.spotify.com/intl-de/track/4cOdK2wGLETKBW3PvgPWqT?si=x"))
        assertEquals("Anghami", NjMatch.service("https://play.anghami.com/song/1234"))
        assertEquals("Apple Music", NjMatch.service("https://music.apple.com/de/album/x/123?i=456"))
        assertEquals("Deezer", NjMatch.service("https://www.deezer.com/de/track/3135556"))
        assertEquals(null, NjMatch.service("https://www.youtube.com/watch?v=abc"))
        assertEquals(198_000L, NjMatch.iso("PT3M18S"))
        assertEquals(3_723_500L, NjMatch.iso("PT1H2M3.5S"))
    }

    @Test
    fun jsonLd() {
        val json = Json { isLenient = true }
        val song = json.parseToJsonElement("""{"@context":"http://schema.org","@type":"MusicComposition","name":"Shape of You","audio":{"@type":"MusicRecording","name":"Shape of You","byArtist":[{"@type":"MusicGroup","name":"Ed Sheeran"}],"duration":"PT3M54S"}}""")
        val s = NjMatch.parseLd(listOf(song), "Apple Music")!!
        assertEquals("Shape of You", s.songs.single().title)
        assertEquals("Ed Sheeran", s.songs.single().artist)
        assertEquals(234_000L, s.songs.single().durationMs)
        val album = json.parseToJsonElement("""{"@type":"MusicAlbum","name":"Best of","byArtist":{"name":"فيروز"},"tracks":[{"@type":"MusicRecording","name":"نسّم علينا الهوى","duration":"PT4M10S"},{"@type":"MusicRecording","name":"كيفك إنت","duration":"PT5M"}]}""")
        val a = NjMatch.parseLd(listOf(album), "Anghami")!!
        assertTrue(a.isList)
        assertEquals(2, a.songs.size)
        assertEquals("فيروز", a.songs[1].artist)
    }

    @Test
    fun scoring() {
        val song = NjMatch.Song("كيفك إنت", "فيروز", 300_000)
        val official = NjSearch.Hit("u1", "فيروز - كيفك انت | Fairuz - Kifak Inta", "Fairuz - Topic", 301, null)
        val live = NjSearch.Hit("u2", "فيروز - كيفك إنت (حفلة مباشر) live", "fan", 380, null)
        val other = NjSearch.Hit("u3", "أغنية أخرى تماماً", "x", 200, null)
        val so = NjMatch.score(song, official)
        val sl = NjMatch.score(song, live)
        val sx = NjMatch.score(song, other)
        assertTrue("official $so > live $sl", so > sl)
        assertTrue("live $sl > other $sx", sl > sx)
        assertTrue("official high: $so", so >= 85)
        assertTrue("other low: $sx", sx < 40)
        assertEquals("فيروز - كيفك إنت", NjMatch.query(song))
    }

    /** Android (ICU) kennt den Schalter (?U) nicht → Absturz beim Laden (3.6.1, Anghami-Link). */
    @Test
    fun noJavaOnlyRegexFlags() {
        val bad = java.io.File("src/main/java").walkTopDown()
            .filter { it.extension == "kt" }
            .filter { it.readText().contains("(?U)") }
            .map { it.name }.toList()
        assertTrue("(?U) wird auf Android nicht unterstützt: $bad", bad.isEmpty())
    }

    @Test
    fun variantPenaltyStillWorks() {
        val song = NjMatch.Song("كيفك إنت", "فيروز", 240_000)
        val live = NjSearch.Hit("https://y/1", "فيروز - كيفك إنت (حفلة مباشر)", "Fairuz", 240, null)
        val plain = NjSearch.Hit("https://y/2", "فيروز - كيفك إنت", "Fairuz", 240, null)
        assertTrue(NjMatch.score(song, plain) > NjMatch.score(song, live))
    }
}
