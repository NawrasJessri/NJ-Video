package com.junkfood.seal

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.junkfood.seal.ui.common.LocalDarkTheme
import com.junkfood.seal.ui.glass.GlassBackground
import com.junkfood.seal.ui.page.nj.NjBrowserHome
import com.junkfood.seal.ui.page.nj.NjCaption
import com.junkfood.seal.ui.page.nj.NjCaptionContent
import com.junkfood.seal.ui.page.nj.NjPlayChips
import com.junkfood.seal.ui.page.nj.NjPlayToolsCard
import com.junkfood.seal.ui.page.nj.NjSponsor
import com.junkfood.seal.ui.page.nj.NjSponsorMarks
import com.junkfood.seal.ui.page.nj.NjSponsorPill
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

/** 4.18.0: Vorschau – Größe nach Ziel (ج), Pinterest-Galerie (ب). Schrift 1,0/1,3, hell/dunkel. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = NjTestApp::class, sdk = [34], qualifiers = "w360dp-h740dp-xxhdpi")
class Nj418ShotTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun save(name: String) {
        repeat(3) { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        val dir = File(System.getProperty("user.dir"), "build/nj-shots/418").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun run(lang: String, body: @Composable (page: Int) -> Unit) {
        val scale = androidx.compose.runtime.mutableFloatStateOf(1f)
        val dark = androidx.compose.runtime.mutableStateOf(false)
        val page = androidx.compose.runtime.mutableIntStateOf(0)
        rule.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, scale.floatValue),
                LocalDarkTheme provides DarkThemePreference(if (dark.value) DarkThemePreference.ON else DarkThemePreference.OFF),
            ) {
                SealTheme(darkTheme = dark.value) { GlassBackground { body(page.intValue) } }
            }
        }
        rule.mainClock.autoAdvance = false
        for (p in 0..1) for (dk in listOf(false, true)) for (s in listOf(1f, 1.3f)) {
            rule.runOnUiThread { page.intValue = p; dark.value = dk; scale.floatValue = s }
            rule.mainClock.advanceTimeBy(800)
            save("${lang}_${listOf("compress", "pinboard")[p]}_${if (dk) "dark" else "light"}_${(s * 10).toInt()}")
        }
    }

    @Composable
    private fun Pages(page: Int) {
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val ar = ctx.resources.configuration.locales[0].language == "ar"
        when (page) {
            0 -> {
                val info = com.junkfood.seal.database.objects.DownloadedVideoInfo(
                    0, if (ar) "رحلة إلى حلب القديمة – الأسواق والقلعة" else "Reise nach Aleppo – Altstadt und Zitadelle", "NJ", "", "", "/x/video.mp4",
                )
                com.junkfood.seal.ui.page.nj.NjCompressDialog(info, {}, preview = Triple(148L * 1024 * 1024, 4 * 60_000L, 1080))
            }
            else -> CompositionLocalProvider(androidx.compose.ui.platform.LocalInspectionMode provides true) {
                val pins = (1..18).map { com.junkfood.seal.ui.page.nj.NjPinterest.Pin("$it", "t", "i", if (it % 5 == 0) "v.mp4" else null, false) }
                com.junkfood.seal.ui.page.nj.NjPinBoardScreen(
                    "", {},
                    preview = com.junkfood.seal.ui.page.nj.NjPinterest.Board("1", if (ar) "أفكار لغرفة الجلوس" else "Wohnzimmer-Ideen", "nawras", pins),
                )
            }
        }
    }

    @Test @Config(qualifiers = "ar-ldrtl-w360dp-h740dp-xxhdpi") fun shotsAr() = run("ar") { Pages(it) }
    @Test @Config(qualifiers = "de-w360dp-h740dp-xxhdpi") fun shotsDe() = run("de") { Pages(it) }
}
