package com.junkfood.seal

import com.junkfood.seal.ui.page.nj.CUT_JS
import com.junkfood.seal.ui.page.nj.FIT_JS
import com.junkfood.seal.ui.page.nj.NEXT_JS
import com.junkfood.seal.ui.page.nj.njStoryOwner
import com.junkfood.seal.util.findURLsFromString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 4.3.1: Story-Browser (Besitzer, Skripte) und mehrere kopierte Links. */
class Nj431Test {
    @Test
    fun storyOwner() {
        assertEquals("1000123", njStoryOwner("https://www.facebook.com/stories/1000123/UzpfSVNDOjE=/?view_single=false"))
        assertEquals("nawras", njStoryOwner("https://www.instagram.com/stories/nawras/3412/"))
        assertNull(njStoryOwner("https://www.facebook.com/stories/"))
        assertNull(njStoryOwner("https://m.facebook.com/stories"))
        assertNull(njStoryOwner("https://www.instagram.com/stories/highlights/123/"))
        assertNull(njStoryOwner(null))
    }

    @Test
    fun scriptsAreSelfContained() {
        listOf(FIT_JS, CUT_JS, NEXT_JS).forEach { js ->
            assertTrue(js.trim().startsWith("(function(){"))
            assertTrue(js.trim().endsWith("})()") || js.trim().endsWith("})();"))
            assertFalse("Kotlin-Vorlage im Skript", js.contains("\${"))
        }
        // Die Liste wird nur auf /stories/ umgebaut, nicht in der Story-Ansicht
        assertTrue(FIT_JS.contains("/^\\/stories\\/?$/"))
    }

    @Test
    fun severalCopiedLinks() {
        val clip = "Schau mal https://youtu.be/abc und https://www.facebook.com/watch?v=12 sowie https://youtu.be/abc"
        assertEquals(2, findURLsFromString(clip).distinct().size)
    }
}
