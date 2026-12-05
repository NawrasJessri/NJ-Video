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

/** Rendert die Widgets (3.3.1 „Liquid Glass“) nach app/build/nj-shots/widget_*.png (transparent, für Vorschau auf Hintergrund). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = NjTestApp::class, sdk = [34], qualifiers = "ar-w400dp-h860dp-xxhdpi")
class NjWidgetShotTest {
    private fun shot(name: String, layout: Int, wDp: Int, hDp: Int, prepare: (android.widget.RemoteViews) -> Unit = {}) {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val rv = android.widget.RemoteViews(ctx.packageName, layout)
        prepare(rv)
        val v = rv.apply(ctx, FrameLayout(ctx))
        val d = ctx.resources.displayMetrics.density
        val w = (wDp * d).toInt(); val h = (hDp * d).toInt()
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.TRANSPARENT)
        v.draw(Canvas(bmp))
        File("build/nj-shots").apply { mkdirs() }.resolve("$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun full(name: String, prepare: (android.widget.RemoteViews) -> Unit = {}) = shot(name, R.layout.nj_widget, 180, 180, prepare)

    private fun running(it: android.widget.RemoteViews) {
        it.setViewVisibility(R.id.nj_widget_idle, View.GONE)
        it.setViewVisibility(R.id.nj_widget_run, View.VISIBLE)
        it.setTextViewText(R.id.nj_widget_hint, "رحلة إلى الجبال")
        it.setProgressBar(R.id.nj_widget_bar, 100, 64, false)
        it.setTextViewText(R.id.nj_widget_percent, RuntimeEnvironment.getApplication().getString(R.string.nj_wg_percent, 64))
    }

    private fun single(name: String, icon: Int, label: Int, run: Boolean = false) = shot(name, R.layout.nj_wg_single, 84, 84) {
        it.setImageViewResource(R.id.nj_widget_icon, icon)
        val app = RuntimeEnvironment.getApplication()
        if (run) {
            it.setViewVisibility(R.id.nj_widget_bar, View.VISIBLE)
            it.setProgressBar(R.id.nj_widget_bar, 100, 64, false)
            it.setTextViewText(R.id.nj_widget_label, app.getString(R.string.nj_wg_percent, 64))
        } else it.setTextViewText(R.id.nj_widget_label, app.getString(label))
    }

    @Test fun idle() = full("widget_idle_light")
    @Test @Config(qualifiers = "ar-w400dp-h860dp-night-xxhdpi") fun idleNight() = full("widget_idle_dark")
    @Test fun progress() = full("widget_progress_light") { running(it) }
    @Test fun audioMode() = full("widget_audio_light") {
        it.setInt(R.id.nj_widget_seg_video, "setBackgroundResource", 0)
        it.setInt(R.id.nj_widget_seg_audio, "setBackgroundResource", R.drawable.nj_wg_seg_on)
        it.setTextColor(R.id.nj_widget_seg_video, 0xD9FFFFFF.toInt())
        it.setTextColor(R.id.nj_widget_seg_audio, 0xFF10203A.toInt())
    }
    @Test @Config(qualifiers = "de-w400dp-h860dp-xxhdpi") fun german() = full("widget_de_light")
    @Test fun video() = single("widget_s_video", R.drawable.nj_wg_ic_video, R.string.nj_wg_video)
    @Test fun audio() = single("widget_s_audio", R.drawable.nj_wg_ic_audio, R.string.nj_wg_audio)
    @Test fun status() = single("widget_s_status", R.drawable.nj_wg_ic_status, R.string.nj_wg_status)
    @Test fun videoRun() = single("widget_s_run", R.drawable.nj_wg_ic_video, R.string.nj_wg_video, run = true)
}
