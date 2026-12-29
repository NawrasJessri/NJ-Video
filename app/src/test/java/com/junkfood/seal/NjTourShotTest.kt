package com.junkfood.seal

import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import com.junkfood.seal.ui.common.LocalDarkTheme
import com.junkfood.seal.ui.page.nj.NjOnboarding
import com.junkfood.seal.ui.page.nj.NjOnboardingScreen
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.util.DarkThemePreference
import java.io.File
import java.io.FileOutputStream
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 4.10: Bebilderte Tour – jede Seite hell/dunkel, große Schrift, Update-Variante. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = NjTestApp::class, sdk = [34], qualifiers = "ar-ldrtl-w360dp-h780dp-xxhdpi")
class NjTourShotTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun save(name: String) {
        repeat(4) {
            rule.mainClock.advanceTimeBy(400)
            rule.waitForIdle()
        }
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        val dir = File(System.getProperty("user.dir"), "build/nj-shots/tour").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun run(prefix: String) {
        val dark = mutableStateOf(true)
        val scale = mutableFloatStateOf(1f)
        val upd = mutableStateOf(false)
        val k = mutableIntStateOf(0)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(
                LocalDarkTheme provides DarkThemePreference(if (dark.value) DarkThemePreference.ON else DarkThemePreference.OFF),
                LocalDensity provides Density(d.density, scale.floatValue),
            ) {
                SealTheme(darkTheme = dark.value) {
                    key(k.intValue) { NjOnboardingScreen(whatsNewVersion = if (upd.value) "4.10.0" else null) {} }
                }
            }
        }
        fun shot(page: Int, dk: Boolean, fs: Float, u: Boolean, name: String) {
            rule.runOnUiThread {
                NjOnboarding.forcedPage = page
                dark.value = dk; scale.floatValue = fs; upd.value = u; k.intValue++
            }
            save("${prefix}_$name")
        }
        for (p in 0..10) shot(p, true, 1f, false, "p${p}_dark")
        for (p in 0..10) shot(p, false, 1f, false, "p${p}_light")
        for (p in listOf(0, 1, 3, 7, 8, 10)) shot(p, true, 1.3f, false, "p${p}_big")
        shot(0, true, 1f, true, "update_dark")
        shot(0, false, 1.3f, true, "update_big_light")
        NjOnboarding.forcedPage = null
    }

    @Test fun arabic() = run("ar")

    /** 4.10.1: kleiner Bildschirm – alles muss ohne Scrollen passen. */
    @Test @Config(qualifiers = "ar-ldrtl-w360dp-h640dp-xxhdpi") fun arabicSmall() = run("ar_small")

    @Test @Config(qualifiers = "de-w360dp-h780dp-xxhdpi") fun german() = run("de")

    @Test @Config(qualifiers = "en-w360dp-h780dp-xxhdpi") fun english() = run("en")
}
