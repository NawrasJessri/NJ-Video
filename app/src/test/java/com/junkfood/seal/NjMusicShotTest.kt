package com.junkfood.seal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.ui.page.nj.NjLibrary
import com.junkfood.seal.ui.page.nj.NjLibraryPage
import com.junkfood.seal.ui.page.nj.NjLyrics
import com.junkfood.seal.ui.page.nj.NjMiniPlayer
import com.junkfood.seal.ui.page.nj.NjMusic
import com.junkfood.seal.ui.page.nj.NjMusicDebug
import com.junkfood.seal.ui.page.nj.NjMusicPlayerPage
import com.junkfood.seal.ui.page.nj.NjPlayerWidget
import com.junkfood.seal.ui.page.nj.NjPlaylists
import com.junkfood.seal.ui.page.nj.NjTrack
import com.junkfood.seal.ui.page.nj.NjTrackMeta
import com.junkfood.seal.ui.page.nj.karaokeText
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 3.6.0 Musik: Liedtext-Auswertung und Vorschaubilder (Player 1أ, Karaoke ج, Fahrmodus, قوائمي, Widget 5أ). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = NjTestApp::class, sdk = [34], qualifiers = "ar-ldrtl-w400dp-h860dp-xxhdpi")
class NjMusicShotTest {
    private val path = "/sdcard/Music/demo.mp3"
    private val lrc = """
        [00:00.00] ♪
        [00:04.10] على ضوء القمر نمشي
        [00:08.30] والطريق يغني معنا
        [00:12.50] كل خطوة حلم صغير
        [00:16.70] نكتبه بأيدينا
        [00:20.90] ونرجع للبيت مع الفجر
        [00:25.10] والقلب يضحك من جديد
        [00:29.30] نغني سوا للنجوم
        [00:33.50] والليل يسمع ويغني
    """.trimIndent()

    private fun cover(): Bitmap {
        val b = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, 400f, 400f, 0xFFB46BE8.toInt(), 0xFFE0426B.toInt(), Shader.TileMode.CLAMP) })
        c.drawCircle(200f, 200f, 120f, Paint().apply { color = 0x55FFFFFF })
        c.drawCircle(200f, 200f, 30f, Paint().apply { color = 0xFF2A1745.toInt() })
        return b
    }

    @Before
    fun setup() {
        App.context = ApplicationProvider.getApplicationContext()
        NjMusicDebug.offline = true
        NjLyrics.save(path, lrc)
        NjTrackMeta.put(path, NjTrackMeta.Info("أغنية تجريبية", "فنان تجريبي", 214_000, cover()))
        NjMusic.now.value = NjMusic.Now(path, "أغنية تجريبية", "فنان تجريبي")
        NjMusic.playing.value = true
        NjMusic.requested = path
    }

    @Test
    fun parsing() {
        val l = NjLyrics.parse(lrc)!!
        assertTrue(l.synced)
        assertEquals(9, l.lines.size)
        assertEquals(12_500, l.lines[3].t)
        assertEquals(3, l.indexAt(13_000))
        assertEquals(-1, l.indexAt(-500))
        val multi = NjLyrics.parse("[00:01.00][00:05.5]Hallo\n[ar:Test]\n[00:03.123]Welt")!!
        assertEquals(listOf(1000L, 3123L, 5500L), multi.lines.map { it.t })
        val plain = NjLyrics.parse("Zeile eins\nZeile zwei")!!
        assertTrue(!plain.synced)
        assertEquals("على ضوء", karaokeText("على ضوء القمر نمشي", .3f).spanStyles.first().let { karaokeText("على ضوء القمر نمشي", .3f).text.substring(it.start, it.end) })
        assertEquals("Queen" to "Bohemian Rhapsody", NjTrackMeta.split("Queen - Bohemian Rhapsody (Official Video)", "x"))
    }

    private fun shoot(name: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        ActivityScenario.launch(ComponentActivity::class.java).use { sc ->
            sc.onActivity { a ->
                a.setContentView(ComposeView(a).apply {
                    setContent { CompositionLocalProvider(LocalGlassColors provides GlassPalette.Dark) { content() } }
                })
            }
            repeat(6) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(400))
            }
            sc.onActivity { a ->
                val v = a.window.decorView
                val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
                v.draw(Canvas(bmp))
                File("build/nj-shots").apply { mkdirs() }.resolve("$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    @Test
    fun player() {
        NjMusicDebug.pos = 13_200
        shoot("music_player") { NjMusicPlayerPage(path, "أغنية تجريبية") {} }
    }

    @Test
    fun karaoke() {
        NjMusicDebug.pos = 14_600
        NjMusicDebug.karaoke = true
        try {
            shoot("music_karaoke") { NjMusicPlayerPage(path, "أغنية تجريبية") {} }
        } finally {
            NjMusicDebug.karaoke = false
        }
    }

    @Test
    fun drive() {
        NjMusicDebug.pos = 13_200
        NjMusicDebug.drive = true
        try {
            shoot("music_drive") { NjMusicPlayerPage(path, "أغنية تجريبية") {} }
        } finally {
            NjMusicDebug.drive = false
        }
    }

    @Test
    fun library() {
        NjLibrary.setForTest(
            listOf(NjTrack(path, "أغنية تجريبية", "فنان تجريبي"), NjTrack("/b.mp3", "درس ألماني A2", "قناة تعليمية"), NjTrack("/c.mp3", "بودكاست الصباح", ""))
        )
        NjPlaylists.load()
        if (NjPlaylists.all.value.isEmpty()) {
            NjPlaylists.create("السيارة 🚗", listOf(path, "/b.mp3"))
            NjPlaylists.create("دروس", listOf("/b.mp3"))
            NjPlaylists.create("هدوء المساء", listOf(path, "/c.mp3", "/b.mp3"))
        }
        shoot("music_library") {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF101A2E), Color(0xFF1A1438), Color(0xFF0B2A33))))) {
                NjLibraryPage(bottomPadding = 170.dp, onOpenPlayer = { _, _ -> })
                Column(Modifier.align(Alignment.BottomCenter)) { NjMiniPlayer(onOpen = { _, _ -> }) }
            }
        }
    }

    @Test
    fun widget() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val rv = NjPlayerWidget.views(ctx, NjPlayerWidget.State("أغنية تجريبية", "فنان تجريبي", cover(), true, "كل خطوة حلم صغير", "نكتبه بأيدينا", true))
        val v = rv.apply(ctx, FrameLayout(ctx))
        val d = ctx.resources.displayMetrics.density
        val w = (340 * d).toInt()
        val h = (190 * d).toInt()
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(android.graphics.Color.TRANSPARENT)
        v.draw(Canvas(bmp))
        File("build/nj-shots").apply { mkdirs() }.resolve("widget_player.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun matchManual() = shoot("match_manual") {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF14213D), Color(0xFF0B1020)))).padding(16.dp)) {
            Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                com.junkfood.seal.ui.page.nj.MatchManual("Anghami", onRetry = {}) {}
            }
        }
    }
}
