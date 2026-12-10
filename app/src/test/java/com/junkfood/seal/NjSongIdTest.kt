package com.junkfood.seal

import com.junkfood.seal.ui.page.nj.NjSongId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 4.1.0: Auswertung der AudD-Antworten und lokaler Verlauf. */
class NjSongIdTest {
    @Test
    fun parsesHitWithSpotifyCover() {
        val body =
            """{"status":"success","result":{"artist":"Fairuz","title":"Kifak Inta","album":"Kifak Inta","release_date":"1991-01-01",
              "timecode":"01:12","song_link":"https://lis.tn/abc",
              "spotify":{"duration_ms":312000,"album":{"images":[{"url":"https://i.scdn.co/image/big","height":640}]},
                         "external_urls":{"spotify":"https://open.spotify.com/track/1"}},
              "deezer":{"duration":312,"album":{"cover_xl":"https://e-cdns/xl.jpg"}}}}"""
        val o = NjSongId.parse(body, now = 5)
        assertTrue(o is NjSongId.Outcome.Hit)
        val f = (o as NjSongId.Outcome.Hit).found
        assertEquals("Kifak Inta", f.title)
        assertEquals("Fairuz", f.artist)
        assertEquals("https://i.scdn.co/image/big", f.cover)
        assertEquals(312_000L, f.durationMs)
        assertEquals("https://lis.tn/abc", f.link)
        assertEquals(5L, f.at)
    }

    @Test
    fun appleArtworkAndDeezerFallbacks() {
        val apple =
            """{"status":"success","result":{"artist":"A","title":"T","apple_music":{"durationInMillis":1000,
               "artwork":{"url":"https://is1.mzstatic.com/{w}x{h}bb.jpg"},"url":"https://music.apple.com/x"}}}"""
        val f = (NjSongId.parse(apple) as NjSongId.Outcome.Hit).found
        assertEquals("https://is1.mzstatic.com/600x600bb.jpg", f.cover)
        assertEquals(1000L, f.durationMs)
        assertEquals("https://music.apple.com/x", f.link)

        val deezer = """{"status":"success","result":{"artist":"A","title":"T","deezer":{"duration":200,"link":"https://deezer.com/t/1","album":{"cover_big":"https://d/big.jpg"}}}}"""
        val d = (NjSongId.parse(deezer) as NjSongId.Outcome.Hit).found
        assertEquals("https://d/big.jpg", d.cover)
        assertEquals(200_000L, d.durationMs)
        assertEquals("https://deezer.com/t/1", d.link)
    }

    @Test
    fun notFoundAndErrors() {
        assertEquals(NjSongId.Outcome.NotFound, NjSongId.parse("""{"status":"success","result":null}"""))
        val e = NjSongId.parse("""{"status":"error","error":{"error_code":901,"error_message":"Recognition failed: authorization failed: no api_token passed and the limit was reached."}}""")
        assertEquals(901, (e as NjSongId.Outcome.Error).code)
        assertEquals(-2, (NjSongId.parse("<html>") as NjSongId.Outcome.Error).code)
    }

    @Test
    fun historyRoundTrip() {
        val list = listOf(NjSongId.Found("T1", "A1", "Al", "https://c", 1000, "https://l", 7), NjSongId.Found("T2", "A2"))
        assertEquals(list, NjSongId.decode(NjSongId.encode(list)))
        assertEquals(emptyList<NjSongId.Found>(), NjSongId.decode("kaputt"))
    }
}
