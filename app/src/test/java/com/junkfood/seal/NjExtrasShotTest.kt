package com.junkfood.seal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import com.junkfood.seal.ui.page.nj.NjGreetingBar
import com.junkfood.seal.ui.page.nj.NjNotif
import com.junkfood.seal.ui.page.nj.NjOccasion
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 3.4.0: Vorschau Glas-Benachrichtigung und Begrüßung/Anlässe. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = NjTestApp::class, sdk = [34], qualifiers = "ar-w400dp-h860dp-xxhdpi")
class NjExtrasShotTest {
    private fun save(v: View, name: String) {
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        File("build/nj-shots").apply { mkdirs() }.resolve(name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun parse() {
        val i = NjNotif.parse("[download]  23.5% of ~  45.67MiB at    2.34MiB/s ETA 00:15 (frag 3/10)")
        assertEquals("2.34 MB/s", i.speed)
        assertEquals("15", i.eta)
        assertEquals("45.67 MB", i.size)
    }

    @Test
    fun notification() {
        ActivityScenario.launch(ComponentActivity::class.java).use { sc ->
            sc.onActivity { a ->
                val rv = NjNotif.views(a, "درس ألماني A2 – الأفعال المنفصلة", 64, "[download]  64.0% of 120.5MiB at 3.1MiB/s ETA 00:41")
                val frame = android.widget.FrameLayout(a).apply { setBackgroundColor(0xFF1B1F2A.toInt()); setPadding(24, 24, 24, 24) }
                frame.addView(rv.apply(a, frame))
                a.setContentView(frame)
            }
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            sc.onActivity { a -> val f = (a.findViewById<android.view.ViewGroup>(android.R.id.content)).getChildAt(0); save(f, "notif_glass.png") }
        }
    }

    @Test
    fun greetings() {
        val list = listOf(null, NjOccasion.Ramadan, NjOccasion.EidFitr, NjOccasion.EidAdha, NjOccasion.NewYear)
        ActivityScenario.launch(ComponentActivity::class.java).use { sc ->
            sc.onActivity { a ->
                a.setContentView(ComposeView(a).apply {
                    setContent {
                        Column(Modifier.background(Color(0xFF16203A)).padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            list.forEach { o -> NjOccasion.forced = o; NjGreetingBar() }
                        }
                    }
                })
            }
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            sc.onActivity { a -> save(a.window.decorView, "greetings.png") }
            NjOccasion.forced = null
        }
    }
}
