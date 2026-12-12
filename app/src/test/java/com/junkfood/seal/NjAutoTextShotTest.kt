package com.junkfood.seal

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.ui.page.nj.NjAutoText
import com.junkfood.seal.ui.theme.SealTheme
import java.io.File
import java.io.FileOutputStream
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 4.7.2: lange Begrüßung („مساء الخير يا نورس“) darf rechts nicht abgeschnitten werden. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = NjTestApp::class, sdk = [34], qualifiers = "+ar-ldrtl-w400dp-h600dp-xxhdpi")
class NjAutoTextShotTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Test
    fun longGreeting() {
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                SealTheme(darkTheme = true) {
                    Column(Modifier.background(Color(0xFF13284A)).padding(16.dp)) {
                        for (w in listOf(120, 150, 175, 200, 260))
                            NjAutoText("مساء الخير يا نورس", Color.White, 22.sp, Modifier.width(w.dp).background(Color(0x33FFFFFF)).padding(vertical = 4.dp), minSize = 15.sp, fallbackLines = 2)
                        NjAutoText("الاستوديو", Color.White, 13.sp, Modifier.width(50.dp).background(Color(0x33FFFFFF)), minSize = 9.sp)
                    }
                }
            }
        }
        repeat(10) { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        val dir = File(System.getProperty("user.dir"), "build/nj-shots").apply { mkdirs() }
        FileOutputStream(File(dir, "autotext.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
