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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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
import com.junkfood.seal.ui.page.nj.NjPlay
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
    private val lrcAr = """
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
    private val lrc = NjShotLang.t(lrcAr, """
        [00:00.00] ♪
        [00:04.10] Im Mondlicht gehen wir
        [00:08.30] die Straße singt mit uns
        [00:12.50] jeder Schritt ein kleiner Traum
        [00:16.70] den wir selber schreiben
        [00:20.90] heim im ersten Morgenlicht
        [00:25.10] und das Herz lacht wieder
        [00:29.30] wir singen für die Sterne
        [00:33.50] und die Nacht singt mit
    """.trimIndent(), """
        [00:00.00] ♪
        [00:04.10] We walk in the moonlight
        [00:08.30] the road is singing with us
        [00:12.50] every step a little dream
        [00:16.70] we write it with our hands
        [00:20.90] home again at dawn
        [00:25.10] and the heart laughs once more
        [00:29.30] we sing to the stars
        [00:33.50] and the night sings along
    """.trimIndent())
    private val song = NjShotLang.t("أغنية تجريبية", "Demo-Lied", "Demo song")
    private val artist = NjShotLang.t("فنان تجريبي", "Demo-Künstler", "Demo artist")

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
        NjShotLang.apply()
        App.context = ApplicationProvider.getApplicationContext()
        NjMusicDebug.offline = true
        NjLyrics.save(path, lrc)
        NjTrackMeta.put(path, NjTrackMeta.Info(song, artist, 214_000, cover()))
        NjMusic.now.value = NjMusic.Now(path, song, artist)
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
                File("build/nj-shots").apply { mkdirs() }.resolve(NjShotLang.n("$name.png")).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    @Test
    fun player() {
        NjMusicDebug.pos = 13_200
        NjPlaylists.load()
        if (!com.junkfood.seal.ui.page.nj.NjFavSongs.isFav(path)) com.junkfood.seal.ui.page.nj.NjFavSongs.toggle(path)
        com.junkfood.seal.ui.page.nj.NjSleep.start(30)
        try {
            shoot("music_player") { NjMusicPlayerPage(path, song) {} }
        } finally {
            com.junkfood.seal.ui.page.nj.NjSleep.cancel()
        }
    }

    @Test
    fun karaoke() {
        NjMusicDebug.pos = 14_600
        NjMusicDebug.karaoke = true
        try {
            shoot("music_karaoke") { NjMusicPlayerPage(path, song) {} }
        } finally {
            NjMusicDebug.karaoke = false
        }
    }

    @Test
    fun drive() {
        NjMusicDebug.pos = 13_200
        NjMusicDebug.drive = true
        try {
            shoot("music_drive") { NjMusicPlayerPage(path, song) {} }
        } finally {
            NjMusicDebug.drive = false
        }
    }

    @Test
    @Config(qualifiers = "ar-ldrtl-w330dp-h680dp-xxhdpi", fontScale = 1.3f)
    fun libraryLarge() = library()

    @Test
    fun library() {
        NjLibrary.setForTest(
            listOf(NjTrack(path, song, artist), NjTrack("/b.mp3", NjShotLang.t("درس ألماني A2", "Deutsch A2 – Lektion 5", "German A2 – lesson 5"), NjShotLang.t("قناة تعليمية", "Lernkanal", "Learning channel")), NjTrack("/c.mp3", NjShotLang.t("بودكاست الصباح", "Morgen-Podcast", "Morning podcast"), ""))
        )
        com.junkfood.seal.ui.page.nj.NjPlays.setForTest(mapOf(path to com.junkfood.seal.ui.page.nj.NjPlay(5, System.currentTimeMillis()), "/b.mp3" to com.junkfood.seal.ui.page.nj.NjPlay(2, System.currentTimeMillis())))
        NjPlaylists.load()
        if (NjPlaylists.all.value.none { it.id != com.junkfood.seal.ui.page.nj.NjFavSongs.ID }) {
            NjPlaylists.create(NjShotLang.t("السيارة 🚗", "Auto 🚗", "Car 🚗"), listOf(path, "/b.mp3"))
            NjPlaylists.create(NjShotLang.t("دروس", "Lernen", "Lessons"), listOf("/b.mp3"))
            NjPlaylists.create(NjShotLang.t("هدوء المساء", "Ruhiger Abend", "Calm evening"), listOf(path, "/c.mp3", "/b.mp3"))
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

    @Test
    fun sleepFadeSmart() {
        val S = com.junkfood.seal.ui.page.nj.NjSleep
        S.start(1, now = 0)
        assertEquals(1f, S.factor(now = 30_000))
        assertEquals(.5f, S.factor(now = 54_000)!!, .01f)
        assertEquals(null, S.factor(now = 60_001))
        assertEquals(1, S.minutesLeft(now = 1))
        S.startEndOfTrack()
        assertEquals(0L, S.endAt.value)
        assertTrue(S.endOfTrack.value)
        S.cancel()
        assertTrue(!S.active)

        val F = com.junkfood.seal.ui.page.nj.NjFade
        assertEquals(1f, F.factor(1000, 200_000, 0))
        assertEquals(1f, F.factor(100_000, 200_000, 6))
        assertTrue(F.factor(500, 200_000, 6) < .1f)
        assertTrue(F.factor(199_500, 200_000, 6) < .1f)
        assertEquals(1f, F.factor(1000, 10_000, 6)) // sehr kurze Stücke nicht ausblenden

        val Sm = com.junkfood.seal.ui.page.nj.NjSmart
        val now = 100L * 86_400_000
        val lib = (1..20).map { NjTrack("/$it.mp3", "t$it") }
        val plays = mapOf("/3.mp3" to NjPlay(4, now - 1000), "/5.mp3" to NjPlay(9, now - 2000), "/7.mp3" to NjPlay(1, now), "/15.mp3" to NjPlay(3, now - 40L * 86_400_000))
        assertEquals(listOf("/5.mp3", "/3.mp3", "/15.mp3"), Sm.tracks(com.junkfood.seal.ui.page.nj.NjSmart.Kind.MOST, lib, plays, now).map { it.path })
        assertEquals("/1.mp3", Sm.tracks(com.junkfood.seal.ui.page.nj.NjSmart.Kind.NEW, lib, plays, now).first().path)
        val old = Sm.tracks(com.junkfood.seal.ui.page.nj.NjSmart.Kind.FORGOTTEN, lib, plays, now).map { it.path }
        assertTrue("/15.mp3" in old)
        assertTrue("/3.mp3" !in old && "/1.mp3" !in old)
    }

    @Test
    fun clipPicker() = shoot("clip_picker") {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF14213D), Color(0xFF0B1020)))).padding(16.dp)) {
            var a by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("0:45") }
            var b by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("2:10") }
            com.junkfood.seal.ui.page.nj.NjClipPicker("https://youtu.be/x", a, b, { a = it }, { b = it }, preview = 245 to null)
        }
    }
}
