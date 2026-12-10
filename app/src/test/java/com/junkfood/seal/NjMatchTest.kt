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

    // ---------- 3.6.3 ----------
    @Test
    fun titleSplitting() {
        assertEquals("Kifak Inta" to "Fairuz", NjMatch.splitTitle("Kifak Inta by Fairuz on Apple Music"))
        assertEquals("كيفك إنت" to "فيروز", NjMatch.splitTitle("استمع إلى كيفك إنت من فيروز على أنغامي"))
        assertEquals("Ya Lili" to "Balti", NjMatch.splitTitle("Ya Lili - Single by Balti | Apple Music"))
        assertEquals("Tamally Maak" to "", NjMatch.splitTitle("Tamally Maak | Anghami"))
        assertEquals(NjMatch.Song("كيفك إنت", "فيروز"), NjMatch.songFromText("فيروز - كيفك إنت"))
        assertEquals(NjMatch.Song("فيروز كيفك انت", ""), NjMatch.songFromText(" فيروز كيفك انت "))
    }

    @Test
    fun appleTrackInsideAlbum() {
        val url = "https://music.apple.com/de/album/x/123?i=456"
        assertEquals("456", NjMatch.trackId(url))
        val ld = Json.parseToJsonElement("""{"@type":"MusicAlbum","name":"Album","byArtist":{"name":"Amr Diab"},"image":"https://c/a.jpg",
          "tracks":[{"@type":"MusicRecording","name":"Eih","url":"https://music.apple.com/de/album/x/123?i=455","duration":"PT3M"},
                    {"@type":"MusicRecording","name":"Tamally Maak","url":"https://music.apple.com/de/album/x/123?i=456","duration":"PT4M2S"}]}""")
        val src = NjMatch.parseLd(listOf(ld), "Apple Music", "456")!!
        assertEquals(false, src.isList)
        assertEquals("Tamally Maak", src.songs.single().title)
        assertEquals("Amr Diab", src.songs.single().artist)
        assertEquals(242_000L, src.songs.single().durationMs)
        assertEquals("https://c/a.jpg", src.cover)
    }

    @Test
    fun ogFallback() {
        val html = """<html><head><meta property="og:title" content="Tamally Maak - Single by Amr Diab on Apple Music">
            <meta property="og:image" content="https://c/x.jpg"><meta property="music:duration" content="242"></head></html>"""
        val s = NjMatch.genericFrom(html, "Apple Music")!!
        assertEquals("Tamally Maak", s.songs.single().title)
        assertEquals("Amr Diab", s.songs.single().artist)
        assertEquals(242_000L, s.songs.single().durationMs)
        // nur der Dienstname (leere App-Seite) → nicht verwertbar
        assertEquals(null, NjMatch.genericFrom("<title>Anghami</title>", "Anghami"))
        val t = NjMatch.genericFrom("<html><title>Ya Rayah by Dahmane El Harrachi | Anghami</title></html>", "Anghami")!!
        assertEquals("Ya Rayah" to "Dahmane El Harrachi", t.songs.single().title to t.songs.single().artist)
    }

    @Test
    fun squareCoverArgument() {
        // genau so lokal mit yt-dlp + FFmpeg geprüft (1280×720 → 720×720)
        assertEquals(
            "ThumbnailsConvertor+FFmpeg_o:-c:v mjpeg -vf crop=\"'if(gt(ih,iw),iw,ih)':'if(gt(iw,ih),ih,iw)'\"",
            com.junkfood.seal.ui.page.nj.NjSmartDl.SQUARE_COVER,
        )
    }
}
