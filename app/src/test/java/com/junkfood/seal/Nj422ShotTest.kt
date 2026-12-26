package com.junkfood.seal

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.junkfood.seal.ui.page.nj.NjAnnounce
import com.junkfood.seal.ui.page.nj.NjAnnounceContent
import com.junkfood.seal.ui.theme.SealTheme
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 4.22.0: „إعلان من نورس“ (Entwurf „أ“) – Vorschau + Regeln für ann.json. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = NjTestApp::class, sdk = [34], qualifiers = "w360dp-h740dp-xxhdpi")
class Nj422ShotTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun save(name: String) {
        repeat(3) { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        val dir = File(System.getProperty("user.dir"), "build/nj-shots/422").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val json = File(System.getProperty("user.dir"), "../ann.json").readText()

    private fun run(lang: String) {
        val ann = NjAnnounce.parse(json.replace("\"off\"", "\"test\""), lang, "2026-12-25", "", true)!!
        val scale = androidx.compose.runtime.mutableFloatStateOf(1f)
        rule.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, scale.floatValue)) {
                SealTheme(darkTheme = true) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF2A3446)), contentAlignment = Alignment.BottomCenter) {
                        NjAnnounceContent(ann) {}
                    }
                }
            }
        }
        for (s in listOf(1f, 1.3f)) {
            rule.runOnUiThread { scale.floatValue = s }
            save("${lang}_${(s * 10).toInt()}")
        }
    }

    @Test @Config(qualifiers = "ar-ldrtl-w360dp-h740dp-xxhdpi") fun shotsAr() = run("ar")
    @Test @Config(qualifiers = "de-w360dp-h740dp-xxhdpi") fun shotsDe() = run("de")
    @Test @Config(qualifiers = "uk-w330dp-h700dp-xxhdpi") fun shotsUk() = run("uk")

    @Test
    fun rules() {
        val j = """{"id":"a1","status":"all","until":"2027-01-31","title":{"ar":"عنوان","en":"Title"},"body":"نص","button":{"en":"Go"},"url":"https://example.org","image":"http://x/y.jpg"}"""
        val a = NjAnnounce.parse(j, "de", "2026-12-25", "", false)
        assertNotNull(a)
        assertEquals("Title", a!!.title) // de fehlt → en
        assertEquals("نص", a.body) // einfacher Text gilt für alle Sprachen
        assertEquals("", a.image) // nur https
        assertEquals("عنوان", NjAnnounce.parse(j, "ar", "2026-12-25", "", false)!!.title)
        assertNull(NjAnnounce.parse(j, "ar", "2026-12-25", "a1", false)) // schon gesehen
        val j2 = j.replace("\"status\":\"all\"", "\"status\":\"all\",\"times\":2")
        assertNotNull(NjAnnounce.parse(j2, "ar", "2026-12-25", "a1#1", false)) // erst einmal gezeigt
        assertNull(NjAnnounce.parse(j2, "ar", "2026-12-25", "a1#2", false)) // zweimal → fertig
        assertNotNull(NjAnnounce.parse(j2, "ar", "2026-12-25", "b9#2", false)) // andere Ankündigung
        assertEquals(1, NjAnnounce.shownCount("a1", "a1"))
        assertNotNull(NjAnnounce.parse(j, "ar", "2026-12-25", "a1", true)) // Testmodus zeigt immer
        assertNull(NjAnnounce.parse(j, "ar", "2027-02-01", "", false)) // abgelaufen
        val t = j.replace("\"all\"", "\"test\"")
        assertNull(NjAnnounce.parse(t, "ar", "2026-12-25", "", false))
        assertNotNull(NjAnnounce.parse(t, "ar", "2026-12-25", "", true))
        assertNull(NjAnnounce.parse(j.replace("\"all\"", "\"off\""), "ar", "2026-12-25", "", true))
        assertNull(NjAnnounce.parse("kaputt", "ar", "2026-12-25", "", true))
        assertEquals("", NjAnnounce.parse(j.replace("https://example.org", "javascript:alert(1)"), "ar", "2026-12-25", "", false)!!.url)
    }

    @Test
    fun siteFileParses() {
        // die echte Datei im Hauptordner muss immer gültig sein
        org.json.JSONObject(json)
    }
}
