package com.junkfood.seal

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.glass.GlassBackground
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.ui.glass.rememberGlassColors
import com.junkfood.seal.ui.page.nj.NjDupContent
import com.junkfood.seal.ui.page.nj.NjEmptyState
import com.junkfood.seal.ui.page.nj.NjReorderColumn
import com.junkfood.seal.ui.page.nj.NjRollingText
import com.junkfood.seal.ui.page.nj.NjSplash
import com.junkfood.seal.ui.page.nj.NjSplashState
import com.junkfood.seal.ui.page.nj.NjTint
import com.junkfood.seal.ui.theme.SealTheme
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 4.25.0 „الحركة الحية“: leerer Zustand, Blatt „نزّلته من قبل“, Warteschlange, rollende Ziffern, Startbild. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = NjTestApp::class, sdk = [34])
class Nj425LiveShotTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun save(name: String, frames: Int = 60) {
        repeat(frames) { rule.mainClock.advanceTimeByFrame() }
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        val dir = File(System.getProperty("user.dir"), "build/nj-shots/425").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val info = DownloadedVideoInfo(1, "رحلة إلى جبال الألب – فيلم وثائقي قصير", "NJ", "https://x.y/v", "", "/nonexistent/video.mp4")

    private fun page(tag: String) {
        val scale = androidx.compose.runtime.mutableFloatStateOf(1f)
        val dark = androidx.compose.runtime.mutableStateOf(true)
        val pct = androidx.compose.runtime.mutableIntStateOf(37)
        rule.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, scale.floatValue)) {
                SealTheme(darkTheme = dark.value) {
                    CompositionLocalProvider(LocalGlassColors provides rememberGlassColors()) {
                        GlassBackground(Modifier.fillMaxSize()) {
                            Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                NjEmptyState(Icons.Rounded.Download, GlassTint.Blue, "مكتبتك تنتظر أول فيديو",
                                    "الصق رابطًا في الشاشة الرئيسية واضغط «فيديو» أو «صوت».", "الذهاب إلى الرئيسية", {})
                                GlassCard(Modifier.fillMaxWidth()) { Box(Modifier.padding(top = 10.dp)) { NjDupContent(info, {}, {}) } }
                                NjReorderColumn(listOf("أغنية الصباح", "درس الألمانية 12"), key = { it }, onMove = {}) { t, _ ->
                                    GlassCard(Modifier.fillMaxWidth()) {
                                        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            androidx.compose.material3.Text("⠿", color = rememberGlassColors().inkSoft)
                                            androidx.compose.material3.Text(t, color = rememberGlassColors().ink, modifier = Modifier.weight(1f))
                                            NjRollingText("${pct.intValue}%", Color(0xFFF2C66D), 14.sp, FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        for (dk in listOf(true, false)) for (s in listOf(1f, 1.3f)) {
            rule.runOnUiThread { dark.value = dk; scale.floatValue = s; pct.intValue = if (s > 1f) 58 else 37 }
            save("${tag}_${if (dk) "dark" else "light"}_${(s * 10).toInt()}")
        }
    }

    @Test @Config(qualifiers = "ar-ldrtl-w360dp-h740dp-xxhdpi") fun pageAr() = page("ar")
    @Test @Config(qualifiers = "ar-ldrtl-w330dp-h700dp-xxhdpi") fun pageAr330() = page("ar330")
    @Test @Config(qualifiers = "de-w330dp-h700dp-xxhdpi") fun pageDe330() = page("de330")

    @Test @Config(qualifiers = "ar-ldrtl-w360dp-h740dp-xxhdpi")
    fun splash() {
        NjSplashState.shown = false
        rule.mainClock.autoAdvance = false
        rule.setContent { SealTheme(darkTheme = true) { NjSplash() } }
        save("splash_a", 12)   // Ring schließt sich
        save("splash_b", 18)   // Titel und Signatur
    }

    @Test fun tintPicksColorfulPixel() {
        val b = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        b.eraseColor(android.graphics.Color.rgb(30, 30, 30))
        for (x in 0..3) for (y in 0..7) b.setPixel(x, y, android.graphics.Color.rgb(220, 40, 40))
        val c = NjTint.of(b)
        assertNotNull(c)
        assertTrue("rot erwartet: $c", c!!.red > c.green && c.red > c.blue)
    }
}
