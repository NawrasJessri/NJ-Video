package com.junkfood.seal

import com.junkfood.seal.ui.page.nj.NjPostMedia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 4.28.0: Bilder eines Beitrags auswählen. */
class NjPostMediaTest {
    @Test
    fun onlyPostsWithPictures() {
        listOf(
            "https://www.instagram.com/p/Dgsn_1oB8r7/?igsh=x", "https://instagram.com/someone/p/C9xyz/", "https://www.facebook.com/share/p/1AbC/",
            "https://www.facebook.com/photo/?fbid=1", "https://m.facebook.com/nawras008/posts/123", "https://www.threads.com/@nj/post/C1abc",
            "https://x.com/nj/status/12345", "https://www.tiktok.com/@nj/photo/123",
        ).forEach { assertTrue(it, NjPostMedia.canPick(it)) }
        listOf(
            "https://www.instagram.com/reel/C9xyz/", "https://www.instagram.com/stories/nj/1", "https://www.facebook.com/watch/?v=1", "https://www.facebook.com/reel/1",
            "https://www.facebook.com/nj/videos/1", "https://www.facebook.com/share/v/1AbC/", "https://www.facebook.com/", "https://www.tiktok.com/@nj/video/123",
            "https://www.youtube.com/watch?v=1", "https://evil.com/?u=instagram.com/p/x", "https://x.com/nj",
        ).forEach { assertFalse(it, NjPostMedia.canPick(it)) }
    }

    @Test
    fun carouselKeepsOrderAndMixesPhotoAndVideo() {
        val api = """{"items":[{"code":"X","image_versions2":{"candidates":[{"url":"https://c/cover.jpg"}]},"carousel_media":[
            {"image_versions2":{"candidates":[{"url":"https://c/1.jpg?big=1"},{"url":"https://c/1s.jpg"}]}},
            {"image_versions2":{"candidates":[{"url":"https://c/2.jpg"}]},"video_versions":[{"url":"https:\/\/c\/2.mp4"}]},
            {"image_versions2":{"candidates":[{"url":"https://c/3.jpg"}]}}]}]}"""
        assertEquals(
            listOf(
                NjPostMedia.Item("https://c/1.jpg?big=1", "https://c/1.jpg?big=1", false),
                NjPostMedia.Item("https://c/2.mp4", "https://c/2.jpg", true),
                NjPostMedia.Item("https://c/3.jpg", "https://c/3.jpg", false),
            ),
            NjPostMedia.parseInstagram(api),
        )
    }

    @Test
    fun graphQlAndSinglePicture() {
        val g = """{"data":{"xdt_shortcode_media":{"display_url":"https://c/0.jpg","edge_sidecar_to_children":{"edges":[
            {"node":{"display_url":"https://c/a.jpg","is_video":false}},{"node":{"display_url":"https://c/b.jpg","is_video":true,"video_url":"https://c/b.mp4"}}]}}}}"""
        assertEquals(listOf(false, true), NjPostMedia.parseInstagram(g)!!.map { it.isVideo })
        assertEquals(1, NjPostMedia.parseInstagram("""{"items":[{"image_versions2":{"candidates":[{"url":"https://c/1.jpg"}]},"carousel_media":null}]}""")!!.size)
        assertNull(NjPostMedia.parseInstagram("<html>login</html>"))
        assertNull(NjPostMedia.parseInstagram("""{"message":"login_required","status":"fail"}"""))
    }

    @Test
    fun imageTypeFromContent() {
        assertEquals("jpg", NjPostMedia.imageExt(byteArrayOf(-1, -40, -1, 0, 0, 0)))
        assertNull(NjPostMedia.imageExt("<!doctype html><html>".toByteArray()))
    }
}
