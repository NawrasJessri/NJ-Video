package com.junkfood.seal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Rendert das Haupt-Widget (3.3.1, runder Knopf) hell/dunkel nach app/build/nj-shots/widget_*.png. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = NjTestApp::class, sdk = [34], qualifiers = "ar-w400dp-h860dp-xxhdpi")
class NjWidgetShotTest {
    private fun shot(name: String, prepare: (android.widget.RemoteViews) -> Unit = {}) {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val rv = android.widget.RemoteViews(ctx.packageName, R.layout.nj_widget)
        prepare(rv)
        val parent = FrameLayout(ctx)
        val v = rv.apply(ctx, parent)
        val d = ctx.resources.displayMetrics.density
        val w = (180 * d).toInt(); val h = (190 * d).toInt()
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w + 60, h + 60, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(120, 140, 170))
        c.translate(30f, 30f)
        v.draw(c)
        File("build/nj-shots").apply { mkdirs() }.resolve("$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun running(it: android.widget.RemoteViews) {
        it.setViewVisibility(R.id.nj_widget_dl_idle, View.GONE)
        it.setViewVisibility(R.id.nj_widget_dl_run, View.VISIBLE)
        it.setProgressBar(R.id.nj_widget_bar, 100, 64, false)
        it.setTextViewText(R.id.nj_widget_percent, RuntimeEnvironment.getApplication().getString(R.string.nj_wg_percent, 64))
    }

    @Test
    fun widgetIdle() = shot("widget_idle_light")

    @Test
    @Config(qualifiers = "ar-w400dp-h860dp-night-xxhdpi")
    fun widgetIdleNight() = shot("widget_idle_dark")

    @Test
    fun widgetProgress() = shot("widget_progress_light") { running(it) }

    @Test
    @Config(qualifiers = "ar-w400dp-h860dp-night-xxhdpi")
    fun widgetProgressNight() = shot("widget_progress_dark") { running(it) }

    @Test
    @Config(qualifiers = "de-w400dp-h860dp-xxhdpi")
    fun widgetGerman() = shot("widget_de_light")

    @Test
    @Config(qualifiers = "en-w400dp-h860dp-night-xxhdpi")
    fun widgetEnglish() = shot("widget_en_dark") { running(it) }
}
