package com.junkfood.seal

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.ui.glass.GlassBackground
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.ui.glass.NjDayTone
import com.junkfood.seal.ui.glass.rememberGlassColors
import com.junkfood.seal.ui.page.nj.NjCinema
import com.junkfood.seal.ui.page.nj.NjCinemaBackdrop
import com.junkfood.seal.ui.page.nj.NjSeekPreview
import com.junkfood.seal.ui.theme.SealTheme
import java.io.File
import java.io.FileOutputStream
import org.junit.After
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 4.26.0: Kinomodus, Vorschau auf der Zeitleiste, Tagesfarben des Hintergrunds, Überschriften in Plex. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = NjTestApp::class, sdk = [34])
class Nj426CinemaShotTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @After fun reset() { NjDayTone.fixedHour = null }

    private fun save(name: String) {
        repeat(150) { rule.mainClock.advanceTimeByFrame() }
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        val dir = File(System.getProperty("user.dir"), "build/nj-shots/426").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun scene(): Bitmap {
        val b = Bitmap.createBitmap(160, 90, Bitmap.Config.ARGB_8888)
        for (x in 0 until 160) for (y in 0 until 90) {
            val t = x / 160f
            val sky = android.graphics.Color.rgb(247 - (60 * t).toInt(), 163 - (90 * t).toInt(), 92 + (40 * t).toInt())
            b.setPixel(x, y, if (y > 60 - (x % 50) / 3) android.graphics.Color.rgb(43, 27, 61) else sky)
        }
        return b
    }

    @Test @Config(qualifiers = "ar-ldrtl-w330dp-h700dp-xxhdpi")
    fun cinema() {
        val frame = scene()
        val cols = NjCinema.colors(frame)
        rule.setContent {
            SealTheme(darkTheme = false) {
                CompositionLocalProvider(LocalGlassColors provides GlassPalette.Dark) {
                    Box(Modifier.fillMaxSize()) {
                        NjCinemaBackdrop(cols, 1f)
                        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text("رحلة إلى جبال الألب", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            androidx.compose.foundation.Image(
                                frame.asImageBitmap(), null,
                                Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(26.dp)),
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            )
                            Box(Modifier.padding(top = 90.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                NjSeekPreview(frame.asImageBitmap(), "02:47")
                            }
                            GlassCard(Modifier.fillMaxWidth(), strong = true) {
                                androidx.compose.material3.Slider(.55f, {}, Modifier.padding(10.dp))
                            }
                        }
                    }
                }
            }
        }
        save("cinema_ar330")
    }

    private fun tones(tag: String) {
        val hour = androidx.compose.runtime.mutableFloatStateOf(6.5f)
        val dark = androidx.compose.runtime.mutableStateOf(false)
        val scale = androidx.compose.runtime.mutableFloatStateOf(1.3f)
        rule.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, scale.floatValue)) {
                SealTheme(darkTheme = dark.value) {
                    androidx.compose.runtime.key(hour.floatValue, dark.value) {
                        NjDayTone.fixedHour = hour.floatValue
                        GlassBackground(Modifier.fillMaxSize()) {
                            val c = rememberGlassColors()
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                GlassCard(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(16.dp)) {
                                        Text("صباح الخير يا نورس · Guten Morgen", color = c.ink, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                                        Text("مكتبتك تنتظر أول فيديو", color = c.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                        Text("فكرة وتطوير · نورس جسري", color = GlassPalette.Gold, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                        Text("الصق رابطًا في الشاشة الرئيسية واضغط «فيديو» أو «صوت».", color = c.inkSoft, fontSize = 13.sp)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    listOf("فيديو", "صوت", "Einstellungen").forEach {
                                        GlassCard(Modifier.weight(1f)) {
                                            Text(it, color = c.ink, fontWeight = FontWeight.Bold, modifier = Modifier.padding(12.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        for (dk in listOf(false, true)) for (h in listOf(6.5f, 12f, 18.5f, 23f)) {
            rule.runOnUiThread { dark.value = dk; hour.floatValue = h }
            save("${tag}_${if (dk) "dark" else "light"}_h${(h * 10).toInt()}")
        }
    }

    @Test @Config(qualifiers = "ar-ldrtl-w330dp-h700dp-xxhdpi") fun tonesAr330() = tones("tone_ar330")

    @Test fun dayToneDiffersAcrossDay() {
        val dawn = NjDayTone.at(6.5f, false).first
        val noon = NjDayTone.at(12f, false).first
        val night = NjDayTone.at(23f, true).first
        assertNotEquals(dawn, noon)
        assertTrue("Fajr wärmer als Mittag", dawn.red > noon.red && dawn.blue < noon.blue)
        assertTrue("Nacht dunkel", night.red < .2f && night.green < .2f)
        // weicher Übergang: kleine Zeitschritte → kleine Farbschritte
        val a = NjDayTone.at(17.5f, false).first
        val b = NjDayTone.at(17.6f, false).first
        assertTrue(kotlin.math.abs(a.red - b.red) < .05f)
    }

    @Test fun cinemaColorsFollowThirds() {
        val b = Bitmap.createBitmap(30, 10, Bitmap.Config.ARGB_8888)
        for (x in 0 until 30) for (y in 0 until 10)
            b.setPixel(x, y, when { x < 10 -> android.graphics.Color.RED; x < 20 -> android.graphics.Color.GREEN; else -> android.graphics.Color.BLUE })
        val c = NjCinema.colors(b)!!
        assertTrue(c[0].red > c[0].blue && c[1].green > c[1].red && c[2].blue > c[2].red)
    }
}
