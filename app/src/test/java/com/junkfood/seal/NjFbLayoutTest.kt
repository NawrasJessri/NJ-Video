package com.junkfood.seal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.webkit.WebView
import androidx.test.core.app.ActivityScenario
import com.junkfood.seal.ui.page.nj.NjFbStoriesActivity
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 3.3.3: Der Browser für Facebook-Stories muss sofort eine echte Höhe haben (vorher 0 → grauer Bildschirm). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = NjTestApp::class, sdk = [34], qualifiers = "ar-w400dp-h860dp-xxhdpi")
class NjFbLayoutTest {
    @Test
    fun webViewHasHeight() {
        NjShotLang.apply()
        ActivityScenario.launch(NjFbStoriesActivity::class.java).use { sc ->
            sc.onActivity { a ->
                val root = a.window.decorView
                fun find(v: android.view.View): WebView? = when (v) {
                    is WebView -> v
                    is android.view.ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it)) }
                    else -> null
                }
                val web = find(root)!!
                // Robolectric misst WebView nicht (Schatten-Klasse) → Platz prüfen, der für den Browser bleibt
                val parent = web.parent as android.view.ViewGroup
                val lp = web.layoutParams as android.widget.LinearLayout.LayoutParams
                val bars = (0 until parent.childCount).map { parent.getChildAt(it) }.filter { it !== web }.sumOf { it.height }
                val free = parent.height - bars
                println("Browser-Platz $free von ${parent.height}")
                assertTrue("Gewicht", lp.weight == 1f && lp.height == 0)
                assertTrue("Platz $free", free > parent.height / 2)
                val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
                root.draw(Canvas(bmp))
                File("build/nj-shots").apply { mkdirs() }.resolve(NjShotLang.n("fb_stories.png")).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    @Test
    fun instagramIntro() {
        val i = android.content.Intent(androidx.test.core.app.ApplicationProvider.getApplicationContext(), NjFbStoriesActivity::class.java)
            .putExtra(NjFbStoriesActivity.EXTRA_IG, true)
        ActivityScenario.launch<NjFbStoriesActivity>(i).use { sc ->
            sc.onActivity { a ->
                val root = a.window.decorView
                val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
                root.draw(Canvas(bmp))
                File("build/nj-shots").apply { mkdirs() }.resolve("ig_intro.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }
}
