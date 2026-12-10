package com.junkfood.seal

import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.junkfood.seal.ui.common.LocalDarkTheme
import com.junkfood.seal.ui.page.nj.NjMatch
import com.junkfood.seal.ui.page.nj.NjSearch
import com.junkfood.seal.ui.page.nj.NjSongId
import com.junkfood.seal.ui.page.nj.NjSongIdPage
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

/** 4.1.0: Vorschau „Was ist das für ein Lied?“ – Start, Zuhören, Treffer (hell/dunkel). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = NjTestApp::class, sdk = [34], qualifiers = "w400dp-h860dp-xxhdpi")
class NjSongIdShotTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun save(name: String) {
        repeat(4) {
            rule.mainClock.advanceTimeBy(400)
            rule.waitForIdle()
        }
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        val dir = File(System.getProperty("user.dir"), "build/nj-shots").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun shots(prefix: String) {
        val ar = prefix == "ar"
        NjSongId.history.value =
            listOf(
                NjSongId.Found(if (ar) "كيفك إنت" else "Kifak Inta", if (ar) "فيروز" else "Fairuz"),
                NjSongId.Found("Bella Ciao", "Manu Pilas"),
                NjSongId.Found(if (ar) "على بالي" else "Ala Bali", if (ar) "شيرين" else "Sherine"),
            )
        val hit = NjSongId.Outcome.Hit(NjSongId.Found(if (ar) "كيفك إنت" else "Kifak Inta", if (ar) "فيروز" else "Fairuz", "Kifak Inta", null, 312_000, "https://lis.tn/x"))
        val cands = listOf(NjMatch.Candidate(NjSearch.Hit("https://youtu.be/x", if (ar) "فيروز - كيفك إنت" else "Fairuz - Kifak Inta", "Fairuz", 312, null), 94))
        val state = mutableIntStateOf(0)
        val dark = mutableStateOf(false)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalDarkTheme provides DarkThemePreference(if (dark.value) DarkThemePreference.ON else DarkThemePreference.OFF)) {
                SealTheme(darkTheme = dark.value) {
                    when (state.intValue) {
                        0 -> NjSongIdPage(onBack = {})
                        1 -> NjSongIdPage(onBack = {}, previewListening = true)
                        else -> NjSongIdPage(onBack = {}, preview = hit, previewCands = cands)
                    }
                }
            }
        }
        for ((s, d, n) in listOf(Triple(0, false, "start_light"), Triple(1, true, "listen_dark"), Triple(2, false, "hit_light"), Triple(2, true, "hit_dark"))) {
            state.intValue = s
            dark.value = d
            save("sid_${prefix}_$n")
        }
    }

    @Test @Config(qualifiers = "+ar-ldrtl") fun arabic() = shots("ar")

    @Test @Config(qualifiers = "+de") fun german() = shots("de")
}
