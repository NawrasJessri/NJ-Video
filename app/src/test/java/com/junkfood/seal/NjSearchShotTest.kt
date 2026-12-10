package com.junkfood.seal

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.ui.page.nj.NjSearch
import com.junkfood.seal.ui.page.nj.NjSearchResults
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 3.5.0: Suchen ohne Link – Auswertung der yt-dlp-Antwort und Vorschau (Entwurf أ). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = NjTestApp::class, sdk = [34], qualifiers = "ar-w400dp-h860dp-xxhdpi")
class NjSearchShotTest {
    @Test
    fun parse() {
        val out = """{"_type":"playlist","entries":[{"id":"abc123","url":"https://www.youtube.com/watch?v=abc123","title":"درس ألماني A2","channel":"قناة","duration":768.0},{"id":"x2","title":"Zwei","uploader":"U","duration":null}]}"""
        val hits = NjSearch.parse(out)
        assertEquals(2, hits.size)
        assertEquals("https://www.youtube.com/watch?v=abc123", hits[0].url)
        assertEquals("12:48", NjSearch.time(hits[0].duration))
        assertEquals("https://www.youtube.com/watch?v=x2", hits[1].url)
        assertEquals("U", hits[1].channel)
        assertEquals("1:02:05", NjSearch.time(3725))
        assertEquals(0, NjSearch.parse("not json").size)
    }

    @Test
    fun results() {
        val hits = listOf(
            NjSearch.Hit("u1", "درس ألماني A2 – الأفعال المنفصلة", "قناة تعليمية", 768, null),
            NjSearch.Hit("u2", "قواعد A2 خلال 20 دقيقة", "قناة", 1205, null),
            NjSearch.Hit("u3", "محادثة عند الطبيب – A2", "قناة", 511, null),
        )
        ActivityScenario.launch(ComponentActivity::class.java).use { sc ->
            sc.onActivity { a ->
                a.setContentView(ComposeView(a).apply {
                    setContent {
                        CompositionLocalProvider(LocalGlassColors provides GlassPalette.Dark) {
                            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF101A2E), Color(0xFF1A1438), Color(0xFF0B2A33)))).padding(16.dp)) {
                                NjSearchResults(false, false, hits, {}, {})
                            }
                        }
                    }
                })
            }
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            sc.onActivity { a ->
                val v = a.window.decorView
                val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
                v.draw(Canvas(bmp))
                File("build/nj-shots").apply { mkdirs() }.resolve("search_results.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }
}
