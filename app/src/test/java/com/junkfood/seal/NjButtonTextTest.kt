package com.junkfood.seal

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Share
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import com.junkfood.seal.ui.glass.GlassPrimaryButton
import com.junkfood.seal.ui.glass.GlassTint
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 3.3.5: Knopftexte dürfen bei großer Systemschrift nicht in einzelne Buchstaben zerbrechen (Status-Ansicht). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = NjTestApp::class, sdk = [34], qualifiers = "ar-w360dp-h300dp-xxhdpi")
class NjButtonTextTest {
    @Test
    fun bigFontButtons() {
        org.robolectric.RuntimeEnvironment.setFontScale(1.6f)
        ActivityScenario.launch(ComponentActivity::class.java).use { sc ->
            sc.onActivity { a ->
                a.setContentView(ComposeView(a).apply {
                    setContent {
                        Row(Modifier.background(Color(0xFF222222)).padding(16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassPrimaryButton(a.getString(R.string.nj_save), Modifier.weight(1f), tint = GlassTint.Green, icon = Icons.Outlined.Download, stacked = true) {}
                            GlassPrimaryButton(a.getString(R.string.share), Modifier.weight(1f), tint = GlassTint.Violet, icon = Icons.Outlined.Share, stacked = true) {}
                            GlassPrimaryButton(a.getString(R.string.nj_status_repost), Modifier.weight(1f), tint = GlassTint.Teal, icon = Icons.Outlined.Repeat, stacked = true) {}
                        }
                    }
                })
            }
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            sc.onActivity { a ->
                val root = a.window.decorView
                val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
                root.draw(Canvas(bmp))
                File("build/nj-shots").apply { mkdirs() }.resolve("buttons_bigfont.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }
}
