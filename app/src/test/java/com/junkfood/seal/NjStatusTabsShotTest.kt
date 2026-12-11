package com.junkfood.seal

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.ui.page.nj.NjStatusPage
import com.junkfood.seal.ui.page.nj.NjStatusTabs
import com.junkfood.seal.ui.page.nj.NjStorySitePanel
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 3.4.1: Vorschau der neuen Status-Mappen (Entwurf „ج“). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = NjTestApp::class, sdk = [34], qualifiers = "ar-w400dp-h860dp-xxhdpi")
class NjStatusTabsShotTest {
    private val darkBg = Brush.linearGradient(listOf(Color(0xFF101A2E), Color(0xFF1A1438), Color(0xFF0B2A33)))
    private val lightBg = Brush.linearGradient(listOf(Color(0xFFE3ECFA), Color(0xFFF3E9DA), Color(0xFFCDEDE6)))

    private fun shot(name: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        NjShotLang.apply()
        ActivityScenario.launch(ComponentActivity::class.java).use { sc ->
            sc.onActivity { a -> a.setContentView(ComposeView(a).apply { setContent(content) }) }
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            sc.onActivity { a ->
                val v = a.window.decorView
                val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
                v.draw(Canvas(bmp))
                File("build/nj-shots").apply { mkdirs() }.resolve(NjShotLang.n(name)).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    @Test
    fun page() = shot("status_tabs_page.png") {
        CompositionLocalProvider(LocalGlassColors provides GlassPalette.Dark) {
            Box(Modifier.fillMaxSize().background(darkBg)) { NjStatusPage(bottomPadding = 90.dp) }
        }
    }

    @Test
    fun tabs() = shot("status_tabs_all.png") {
        Column(Modifier.fillMaxSize()) {
            listOf(true to darkBg, false to lightBg).forEach { (dark, bg) ->
                CompositionLocalProvider(LocalGlassColors provides if (dark) GlassPalette.Dark else GlassPalette.Light) {
                    Column(Modifier.background(bg).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        (0..3).forEach { NjStatusTabs(it) {} }
                    }
                }
            }
        }
    }

    @Test
    fun panels() = shot("status_tabs_panels.png") {
        Row(Modifier.fillMaxSize()) {
            listOf(true to darkBg, false to lightBg).forEachIndexed { i, (dark, bg) ->
                CompositionLocalProvider(LocalGlassColors provides if (dark) GlassPalette.Dark else GlassPalette.Light) {
                    Column(Modifier.width(200.dp).fillMaxSize().background(bg).padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        NjStatusTabs(if (i == 0) 2 else 1) {}
                        NjStorySitePanel(instagram = i == 0, hasItems = false)
                    }
                }
            }
        }
    }

    @Test
    fun instagram() = shot("status_tabs_instagram.png") {
        CompositionLocalProvider(LocalGlassColors provides GlassPalette.Dark) {
            Column(Modifier.fillMaxSize().background(darkBg).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                NjStatusTabs(2) {}
                NjStorySitePanel(instagram = true, hasItems = false)
            }
        }
    }
}
