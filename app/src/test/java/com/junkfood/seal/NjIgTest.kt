package com.junkfood.seal

import com.junkfood.seal.ui.page.nj.NjIg
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 3.6.0 Instagram-Highlights: Kontoname aus Adressen, Auswertung der Story-Einträge. */
@RunWith(RobolectricTestRunner::class)
@Config(application = NjTestApp::class, sdk = [34])
class NjIgTest {
    @Test
    fun usernames() {
        assertEquals("nasa", NjIg.usernameFrom("https://www.instagram.com/nasa/"))
        assertEquals("some.user_1", NjIg.usernameFrom("https://www.instagram.com/stories/some.user_1/3412345678901234567/?igsh=x"))
        assertNull(NjIg.usernameFrom("https://www.instagram.com/stories/highlights/1789/"))
        assertNull(NjIg.usernameFrom("https://www.instagram.com/"))
        assertNull(NjIg.usernameFrom("https://www.instagram.com/reels/abc/"))
        assertNull(NjIg.usernameFrom("https://www.instagram.com/p/Cx1/"))
    }

    @Test
    fun items() {
        val reel = Json.parseToJsonElement(
            """{"id":"highlight:1","items":[
              {"pk":"111","taken_at":1700000000,"media_type":1,"image_versions2":{"candidates":[{"url":"https://x/small.jpg","width":320},{"url":"https://x/big.jpg","width":1080}]}},
              {"pk":"222","taken_at":1700000100,"media_type":2,"image_versions2":{"candidates":[{"url":"https://x/cover.jpg","width":720}]},"video_versions":[{"url":"https://x/low.mp4","width":480},{"url":"https://x/hd.mp4","width":720}]}
            ]}"""
        ) as JsonObject
        val items = NjIg.parseItems(reel)
        assertEquals(2, items.size)
        assertEquals("https://x/big.jpg", items[0].image)
        assertTrue(!items[0].isVideo)
        assertEquals("https://x/hd.mp4", items[1].video)
        assertEquals(1700000100L, items[1].takenAt)
    }
}
