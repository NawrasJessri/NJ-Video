package com.junkfood.seal

import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.page.nj.NjLessons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NjLessonsTest {
    private fun v(id: Int, t: String, a: String = "Kanal") = DownloadedVideoInfo(id, t, a, "u$id", "", "/d/$id.mp4")

    @Test
    fun detectAndGroup() {
        assertTrue(NjLessons.isLesson(v(1, "الدرس 3 - الأفعال")))
        assertTrue(NjLessons.isLesson(v(1, "Deutsch A1 Lektion 4")))
        assertFalse(NjLessons.isLesson(v(1, "Fairuz – Kifak inta")))
        assertFalse(NjLessons.isLesson(v(1, "Mercedes CLA12 review")))
        val all = listOf(v(1, "Lektion 2"), v(2, "Lektion 1"), v(3, "Lektion 3"), v(4, "Song", "X"))
        val done = setOf("/d/2.mp4")
        val c = NjLessons.courses(all) { it in done }.single()
        assertEquals(listOf(2, 1, 3), c.lessons.map { it.id })
        assertEquals(1, c.done)
        assertEquals(1, c.next?.id)
    }
}
