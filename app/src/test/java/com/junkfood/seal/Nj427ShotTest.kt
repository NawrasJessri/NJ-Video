package com.junkfood.seal

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.ui.component.NjAvatar
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.page.nj.NjCoverBackground
import com.junkfood.seal.ui.page.nj.njBreathHalo
import com.junkfood.seal.ui.theme.SealTheme
import java.io.File
import java.io.FileOutputStream
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 4.27.0: saubere kleine Profilbilder (Entwurf 4ب) und Kinolicht in der Musikseite (Entwurf 5). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = NjTestApp::class, sdk = [34])
class Nj427ShotTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun save(name: String) {
        repeat(120) { rule.mainClock.advanceTimeByFrame() }
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        val dir = File(System.getProperty("user.dir"), "build/nj-shots/427").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun cover(): Bitmap {
        val b = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
        for (x in 0 until 120) for (y in 0 until 120) {
            val c = when { x < 40 -> android.graphics.Color.rgb(230, 110, 60); x < 80 -> android.graphics.Color.rgb(150, 50, 160); else -> android.graphics.Color.rgb(40, 170, 170) }
            b.setPixel(x, y, c)
        }
        return b
    }

    @Test
    @Config(qualifiers = "ar-ldrtl-w330dp-h720dp-xxhdpi")
    fun musicAr330() {
        rule.activity.resources.configuration.fontScale = 1.3f
        val cov = cover()
        rule.mainClock.autoAdvance = false
        rule.setContent {
            SealTheme(darkTheme = true) {
                Box(Modifier.fillMaxSize()) {
                    NjCoverBackground(cov, Color(0xFF8A3F9C), playing = true, modifier = Modifier.fillMaxSize())
                    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(Modifier.padding(top = 30.dp, start = 30.dp, end = 30.dp).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(22.dp))) {
                            Image(cov.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.njBreathHalo(true, 1.25f)) { Box(Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF96329F))) }
                            Text("  ليالي الشام", color = Color.White, fontSize = 19.sp)
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 30.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(54.dp).clip(CircleShape).background(Color.White.copy(.15f)))
                            Box(Modifier.njBreathHalo(true)) { Box(Modifier.size(74.dp).clip(CircleShape).background(Color(0xFFF2C66D))) }
                            Box(Modifier.size(54.dp).clip(CircleShape).background(Color.White.copy(.15f)))
                        }
                    }
                }
            }
        }
        save("music_ar330")
    }

    @Test
    @Config(qualifiers = "ar-ldrtl-w460dp-h300dp-xxhdpi")
    fun avatars() {
        rule.setContent {
            SealTheme(darkTheme = true) {
                Row(Modifier.fillMaxSize().background(Color(0xFF0F2A4A)).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(32, 44, 46, 76, 132).forEach { NjAvatar(size = it.dp, modifier = Modifier.border(2.dp, GlassPalette.Gold, CircleShape)) }
                }
            }
        }
        save("avatars")
    }
}
