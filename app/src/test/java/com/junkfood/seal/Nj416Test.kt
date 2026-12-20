package com.junkfood.seal

import com.junkfood.seal.ui.page.nj.NjNote
import com.junkfood.seal.ui.page.nj.NjOccasion
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Test

/** 4.16.0: Wortgruppe nach Anlass, Wochentag und Tageszeit. */
class Nj416Test {
    private fun at(y: Int, m: Int, d: Int, h: Int) = Calendar.getInstance().apply { clear(); set(y, m - 1, d, h, 0) }

    @Test
    fun sets() {
        // Dienstag 15.12.2026
        assertEquals("morning", NjNote.setFor(at(2026, 12, 15, 8), "may2", null))
        assertEquals("n", NjNote.setFor(at(2026, 12, 15, 14), "may2", null))
        assertEquals("evening", NjNote.setFor(at(2026, 12, 15, 21), "may2", null))
        assertEquals("n", NjNote.setFor(at(2026, 12, 15, 2), "may2", null))
        // Freitag 18.12.2026
        assertEquals("friday", NjNote.setFor(at(2026, 12, 18, 8), "may2", null))
        assertEquals("winter", NjNote.setFor(at(2026, 12, 22, 12), "may2", null))
        assertEquals("summer", NjNote.setFor(at(2027, 6, 21, 12), "may2", null))
        assertEquals("school", NjNote.setFor(at(2027, 9, 3, 12), "may2", null))
        // Muttertag: 2. Sonntag im Mai 2027 = 9. Mai; arabisch 21. März
        assertEquals("mother", NjNote.setFor(at(2027, 5, 9, 12), "may2", null))
        assertEquals("n", NjNote.setFor(at(2027, 5, 2, 12), "may2", null))
        assertEquals("mother", NjNote.setFor(at(2027, 3, 21, 12), "03-21", null))
        assertEquals("n", NjNote.setFor(at(2027, 3, 21, 12), "may2", null))
        // Anlässe gehen vor
        assertEquals("eid_fitr", NjNote.setFor(at(2027, 3, 18, 12), "may2", NjOccasion.EidFitr))
        assertEquals("new_year", NjNote.setFor(at(2027, 1, 1, 8), "may2", NjOccasion.NewYear))
    }
}
