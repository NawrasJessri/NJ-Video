package com.junkfood.seal

import com.junkfood.seal.ui.page.nj.NjShortcutPrefs
import com.junkfood.seal.ui.page.nj.NjSkyPhase
import com.junkfood.seal.ui.page.nj.NjTitle
import org.junit.Assert.assertEquals
import org.junit.Test

/** 4.6.0: Himmelskarte (Tageszeit), saubere Titel, wählbare Abkürzungen. */
class Nj460Test {
    @Test
    fun cleanTitles() {
        assertEquals("Mein Video · Seite", NjTitle.clean("540K views · 12K reactions | Mein Video | Seite"))
        assertEquals("قصة جميلة", NjTitle.clean("1.2M مشاهدة · قصة جميلة"))
        assertEquals("Aghyad - Hobbek", NjTitle.clean("Aghyad - Hobbek"))
        assertEquals("Top 10 | Best songs", NjTitle.clean("Top 10 | Best songs"))
        assertEquals("540K views", NjTitle.clean("540K views"))
    }

    @Test
    fun skyPhase() {
        assertEquals(NjSkyPhase.Dawn, NjSkyPhase.of(6))
        assertEquals(NjSkyPhase.Day, NjSkyPhase.of(12))
        assertEquals(NjSkyPhase.Sunset, NjSkyPhase.of(18))
        assertEquals(NjSkyPhase.Night, NjSkyPhase.of(23))
        assertEquals(NjSkyPhase.Night, NjSkyPhase.of(2))
    }

    @Test
    fun shortcuts() {
        assertEquals(NjShortcutPrefs.DEFAULT, NjShortcutPrefs.parse(""))
        assertEquals(listOf("music", "vault"), NjShortcutPrefs.parse("music,bogus,vault,music"))
        assertEquals(4, NjShortcutPrefs.parse("status,stories,ig,match,studio").size)
    }
}
