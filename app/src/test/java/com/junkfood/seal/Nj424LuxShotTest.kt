package com.junkfood.seal

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.junkfood.seal.ui.glass.GlassBackground
import com.junkfood.seal.ui.glass.GlassBigButton
import com.junkfood.seal.ui.glass.GlassBottomBar
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassNavItem
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.ui.glass.rememberGlassColors
import com.junkfood.seal.ui.page.downloadv2.VideoCardV2
import com.junkfood.seal.ui.page.nj.NjCheckBurst
import com.junkfood.seal.ui.theme.SealTheme
import java.io.File
import java.io.FileOutputStream
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 4.24.0 „اللمسة الفاخرة“: Leiste, Glas, Haken, Skelett – hell/dunkel, Schrift 1,0/1,3. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = NjTestApp::class, sdk = [34])
class Nj424LuxShotTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun save(name: String) {
        repeat(40) { rule.mainClock.advanceTimeByFrame() }
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        val dir = File(System.getProperty("user.dir"), "build/nj-shots/424").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun run(tag: String) {
        val scale = androidx.compose.runtime.mutableFloatStateOf(1f)
        val dark = androidx.compose.runtime.mutableStateOf(true)
        rule.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, scale.floatValue)) {
                SealTheme(darkTheme = dark.value) {
                    CompositionLocalProvider(LocalGlassColors provides rememberGlassColors()) {
                        GlassBackground(Modifier.fillMaxSize()) {
                            Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    GlassBigButton("فيديو", "MP4", Icons.Outlined.Home, GlassTint.Blue, Modifier.weight(1f)) {}
                                    GlassBigButton("صوت", "MP3", Icons.Outlined.Headphones, GlassTint.Gold, Modifier.weight(1f)) {}
                                }
                                GlassCard(Modifier.fillMaxWidth(), onClick = {}) {
                                    Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        NjCheckBurst(Modifier.size(30.dp))
                                        Text("تم الحفظ في ملفاتي", color = rememberGlassColors().ink)
                                    }
                                }
                                VideoCardV2(Modifier.fillMaxWidth(), thumbnailModel = null, title = "", uploader = "", onButtonClick = {})
                                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                                GlassBottomBar(
                                    items = listOf(
                                        GlassNavItem("h", "الرئيسية", Icons.Outlined.Home),
                                        GlassNavItem("f", "ملفاتي", Icons.Outlined.Folder),
                                        GlassNavItem("t", "الأدوات", Icons.Outlined.Build),
                                        GlassNavItem("m", "موسيقاي", Icons.Outlined.Headphones),
                                        GlassNavItem("s", "الإعدادات", Icons.Outlined.Settings),
                                    ),
                                    currentRoute = "f",
                                ) {}
                            }
                        }
                    }
                }
            }
        }
        for (dk in listOf(true, false)) for (s in listOf(1f, 1.3f)) {
            rule.runOnUiThread { dark.value = dk; scale.floatValue = s }
            save("${tag}_${if (dk) "dark" else "light"}_${(s * 10).toInt()}")
        }
    }

    @Test @Config(qualifiers = "ar-ldrtl-w360dp-h740dp-xxhdpi") fun shotsAr() = run("ar")
    @Test @Config(qualifiers = "ar-ldrtl-w330dp-h700dp-xxhdpi") fun shotsAr330() = run("ar330")
}
