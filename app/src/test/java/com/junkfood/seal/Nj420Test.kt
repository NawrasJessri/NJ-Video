package com.junkfood.seal

import com.junkfood.seal.ui.page.nj.NjNote
import com.junkfood.seal.ui.page.nj.NjWatchLang
import com.junkfood.seal.util.SubtitleFormat
import com.junkfood.seal.util.VideoInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

/** 4.20.0: „شاهد بلغتك“, neue Sprachen, Muttertag je Land. */
@RunWith(RobolectricTestRunner::class)
@Config(application = NjTestApp::class, sdk = [34])
class Nj420Test {
    private val sub = listOf(SubtitleFormat(ext = "vtt", url = "https://x"))
    private fun info(lang: String?, vararg auto: String) =
        VideoInfo(language = lang, automaticCaptions = auto.associateWith { sub })

    private val yt = "https://www.youtube.com/watch?v=abc"

    @Test
    fun pickSubtitleLanguage() {
        // Englisches Video, App Arabisch → arabische Übersetzung
        assertEquals("ar", NjWatchLang.pick(info("en", "en-orig", "en", "ar", "de"), yt, audio = false, already = false, app = "ar"))
        // Sprache unbekannt → aus „-orig“ erkennen
        assertEquals("de", NjWatchLang.pick(info(null, "es-orig", "es", "de"), yt, false, false, app = "de"))
        // Gleiche Sprache → nichts
        assertNull(NjWatchLang.pick(info("ar", "ar-orig", "ar", "en"), yt, false, false, app = "ar"))
        // Nur Audio, schon Untertitel gewählt, anderer Dienst → nichts
        assertNull(NjWatchLang.pick(info("en", "ar"), yt, audio = true, already = false, app = "ar"))
        assertNull(NjWatchLang.pick(info("en", "ar"), yt, audio = false, already = true, app = "ar"))
        assertNull(NjWatchLang.pick(info("en", "ar"), "https://vimeo.com/123", false, false, app = "ar"))
        assertNull(NjWatchLang.pick(info("en", "ar"), "https://notyoutube.com.evil/x", false, false, app = "ar"))
        // Regionale Spur („uk-UA“) wird genommen, „-orig“ nie
        assertEquals("uk-UA", NjWatchLang.pick(info("en", "uk-UA"), "https://youtu.be/abc", false, false, app = "uk"))
        // Keine passende Spur → nichts
        assertNull(NjWatchLang.pick(info("en", "en-orig", "fr"), yt, false, false, app = "ar"))
    }

    @Test
    fun retryWithoutSubtitleOnlyForSubtitleErrors() {
        assertFalse(NjWatchLang.onFailure("unknown-task", "ERROR: Unable to download video subtitles"))
        assertFalse(NjWatchLang.made("unknown-task"))
    }

    @Test
    fun languageNames() {
        assertEquals("Français", NjWatchLang.name("fr"))
        assertEquals("Español", NjWatchLang.name("es"))
        assertEquals("Українська", NjWatchLang.name("uk"))
    }

    @Test
    fun motherDayRules() {
        fun day(y: Int, m: Int, d: Int) = Calendar.getInstance().apply { clear(); set(y, m, d) }
        // Frankreich: letzter Sonntag im Mai (2027: 30. Mai)
        assertTrue(NjNote.isMotherDay(day(2027, Calendar.MAY, 30), "mayL"))
        assertFalse(NjNote.isMotherDay(day(2027, Calendar.MAY, 23), "mayL"))
        // Spanien: erster Sonntag im Mai (2027: 2. Mai)
        assertTrue(NjNote.isMotherDay(day(2027, Calendar.MAY, 2), "may1"))
        // Ukraine/Deutschland: zweiter Sonntag (2027: 9. Mai)
        assertTrue(NjNote.isMotherDay(day(2027, Calendar.MAY, 9), "may2"))
        assertTrue(NjNote.isMotherDay(day(2027, Calendar.MARCH, 21), "03-21"))
    }
}
