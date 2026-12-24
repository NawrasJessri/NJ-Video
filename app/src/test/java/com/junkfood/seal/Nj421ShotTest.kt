package com.junkfood.seal

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.junkfood.seal.ui.theme.SealTheme
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 4.21.0: Teilen-Blatt (أ) und Sofort-Leiste (ج) – Schrift 1,0/1,3, schmal. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = NjTestApp::class, sdk = [34], qualifiers = "w360dp-h740dp-xxhdpi")
class Nj421ShotTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun save(name: String) {
        repeat(3) { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        val dir = File(System.getProperty("user.dir"), "build/nj-shots/421").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun run(lang: String) {
        val scale = androidx.compose.runtime.mutableFloatStateOf(1f)
        val page = androidx.compose.runtime.mutableIntStateOf(0)
        rule.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val ar = ctx.resources.configuration.locales[0].language == "ar"
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, scale.floatValue)) {
                SealTheme(darkTheme = true) {
                    // Hintergrund = fremde App (hell), darüber das Blatt
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFEDEFF3), Color(0xFFD5DAE3))))) {
                        key(page.intValue) {
                            NjShareSheetUi(
                                info = NjShareInfo(
                                    title = if (ar) "رحلة إلى حلب القديمة – الأسواق والقلعة" else "Reise nach Aleppo – Altstadt und Zitadelle",
                                    host = "youtube.com",
                                    thumb = null,
                                    quality = "1080p",
                                ),
                                startInstant = page.intValue == 1,
                                last = "video",
                                showPin = page.intValue == 0,
                                onPick = {},
                                onAdvanced = {},
                                onDismiss = {},
                                frozen = true,
                            )
                        }
                    }
                }
            }
        }
        rule.mainClock.autoAdvance = false
        for (p in 0..1) for (s in listOf(1f, 1.3f)) {
            rule.runOnUiThread { page.intValue = p; scale.floatValue = s }
            rule.mainClock.advanceTimeBy(900)
            save("${lang}_${listOf("sheet", "pill")[p]}_${(s * 10).toInt()}")
        }
    }

    @Test @Config(qualifiers = "ar-ldrtl-w360dp-h740dp-xxhdpi") fun shotsAr() = run("ar")
    @Test @Config(qualifiers = "de-w360dp-h740dp-xxhdpi") fun shotsDe() = run("de")
    @Test @Config(qualifiers = "uk-w330dp-h700dp-xxhdpi") fun shotsUk() = run("uk")
    @Test @Config(qualifiers = "fr-w330dp-h700dp-xxhdpi") fun shotsFr() = run("fr")
    @Test @Config(qualifiers = "es-w330dp-h700dp-xxhdpi") fun shotsEs() = run("es")

    @Test
    fun helpers() {
        assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg", NjSharePrefs.thumbFor("https://youtu.be/dQw4w9WgXcQ?si=abc"))
        assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg", NjSharePrefs.thumbFor("https://www.youtube.com/shorts/dQw4w9WgXcQ"))
        assertNull(NjSharePrefs.thumbFor("https://www.instagram.com/reel/abc/"))
        assertEquals("instagram.com", NjSharePrefs.hostOf("https://www.instagram.com/reel/abc/"))
        val u = "https://youtu.be/dQw4w9WgXcQ"
        assertEquals("Mein Lied", NjSharePrefs.titleOf("Mein Lied $u", null, listOf(u)))
        assertEquals("Titel", NjSharePrefs.titleOf(u, "Titel", listOf(u)))
        assertEquals("youtu.be", NjSharePrefs.titleOf(u, u, listOf(u)))
    }
}
