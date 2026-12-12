package com.junkfood.seal

import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.common.LocalDarkTheme
import com.junkfood.seal.ui.glass.GlassBackground
import com.junkfood.seal.ui.page.nj.NjHistoryPage
import com.junkfood.seal.ui.page.nj.NjHistoryPrefs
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

/** 4.4.0: Vorschau des Download-Verlaufs als Raster und Liste (build/nj-shots, Dateien mit history im Namen). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = NjTestApp::class, sdk = [34], qualifiers = "w400dp-h860dp-xxhdpi")
class NjHistoryShotTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private val items =
        listOf(
            DownloadedVideoInfo(1, "Deutsch lernen A1 – Lektion 4: Einkaufen", "Deutsch mit Marija", "u", "", "/x/1.mp4"),
            DownloadedVideoInfo(2, "فيروز – نسّم علينا الهوى", "Fairuz", "u", "", "/x/2.mp3"),
            DownloadedVideoInfo(3, "Rheinland-Pfalz von oben – 4K Drohne", "SWR", "u", "", "/x/3.mp4"),
            DownloadedVideoInfo(4, "وصفة كبة حلبية بالفرن", "مطبخ الشام", "u", "", "/x/4.mp4"),
            DownloadedVideoInfo(5, "Podcast: Integration im Alltag", "Radio", "u", "", "/x/5.mp3"),
            DownloadedVideoInfo(6, "Telegram @Marodeutsch 2026-12-12", "Marodeutsch", "u", "", "/x/6.mp4"),
        )

    private fun save(name: String) {
        repeat(3) {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        val dir = File(System.getProperty("user.dir"), "build/nj-shots").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun shots(prefix: String, grid: Boolean, dark: Boolean) {
        NjHistoryPrefs.setGrid(grid)
        rule.setContent {
            CompositionLocalProvider(
                LocalDarkTheme provides DarkThemePreference(if (dark) DarkThemePreference.ON else DarkThemePreference.OFF)
            ) {
                SealTheme(darkTheme = dark) {
                    GlassBackground { NjHistoryPage(onBack = {}, onPlay = {}, onOpenClassic = {}, trailing = {}, initial = items) }
                }
            }
        }
        save("${prefix}_history_${if (grid) "grid" else "list"}_${if (dark) "dark" else "light"}")
    }

    @Test @Config(qualifiers = "+ar-ldrtl") fun arGrid() = shots("ar", true, false)

    @Test @Config(qualifiers = "+ar-ldrtl") fun arGridDark() = shots("ar", true, true)

    @Test @Config(qualifiers = "+ar-ldrtl") fun arList() = shots("ar", false, false)

    @Test @Config(qualifiers = "+de") fun deGrid() = shots("de", true, false)
}
