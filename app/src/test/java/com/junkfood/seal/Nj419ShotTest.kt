package com.junkfood.seal

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.junkfood.seal.ui.common.LocalDarkTheme
import com.junkfood.seal.ui.glass.GlassBackground
import com.junkfood.seal.ui.page.nj.NjBrowserHome
import com.junkfood.seal.ui.page.nj.NjCaption
import com.junkfood.seal.ui.page.nj.NjCaptionContent
import com.junkfood.seal.ui.page.nj.NjPlayChips
import com.junkfood.seal.ui.page.nj.NjPlayToolsCard
import com.junkfood.seal.ui.page.nj.NjSponsor
import com.junkfood.seal.ui.page.nj.NjSponsorMarks
import com.junkfood.seal.ui.page.nj.NjSponsorPill
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.util.DarkThemePreference
import java.io.File
import java.io.FileOutputStream
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 4.19.0: Vorschau – Liedangaben (أ), Namen ordnen (ج), Player mit bewegtem Hintergrund + Überspringen (أ). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = NjTestApp::class, sdk = [34], qualifiers = "w360dp-h740dp-xxhdpi")
class Nj419ShotTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun save(name: String) {
        repeat(3) { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        val dir = File(System.getProperty("user.dir"), "build/nj-shots/419").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun run(lang: String, body: @Composable (page: Int) -> Unit) {
        val scale = androidx.compose.runtime.mutableFloatStateOf(1f)
        val dark = androidx.compose.runtime.mutableStateOf(false)
        val page = androidx.compose.runtime.mutableIntStateOf(0)
        rule.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, scale.floatValue),
                LocalDarkTheme provides DarkThemePreference(if (dark.value) DarkThemePreference.ON else DarkThemePreference.OFF),
            ) {
                SealTheme(darkTheme = dark.value) { GlassBackground { body(page.intValue) } }
            }
        }
        rule.mainClock.autoAdvance = false
        for (p in 0..2) for (dk in listOf(false, true)) for (s in listOf(1f, 1.3f)) {
            rule.runOnUiThread { page.intValue = p; dark.value = dk; scale.floatValue = s }
            rule.mainClock.advanceTimeBy(800)
            save("${lang}_${listOf("tags", "tidy", "player")[p]}_${if (dk) "dark" else "light"}_${(s * 10).toInt()}")
        }
    }

    @Composable
    private fun Pages(page: Int) {
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val ar = ctx.resources.configuration.locales[0].language == "ar"
        val cover = androidx.compose.runtime.remember {
            Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
                val c = android.graphics.Canvas(this)
                c.drawColor(android.graphics.Color.rgb(107, 63, 209))
                val p = android.graphics.Paint().apply { color = android.graphics.Color.rgb(255, 179, 107) }
                c.drawCircle(20f, 20f, 13f, p)
                p.color = android.graphics.Color.rgb(255, 95, 126)
                c.drawCircle(44f, 42f, 17f, p)
            }
        }
        when (page) {
            0 -> com.junkfood.seal.ui.page.nj.NjTagSheet(
                "/x/a.mp3", "", "", cover, {},
                preview = if (ar) listOf("Layali El Sham (Official Video) 4K", "فرقة النور", "أغاني الحنين", "ليالي الشام · فرقة النور")
                else listOf("Layali El Sham (Official Video) 4K", "Firqat Al Nour", "Lieder der Sehnsucht", "Layali El Sham · Firqat Al Nour"),
            )
            1 -> com.junkfood.seal.ui.page.nj.NjTidySheet(
                {}, {},
                preview = listOf(
                    com.junkfood.seal.ui.page.nj.NjTags.Messy("a", "Layali El Sham (Official Video) 4K HD", "Firqat Al Nour", "Layali El Sham"),
                    com.junkfood.seal.ui.page.nj.NjTags.Messy("b", "【Lyrics】Ya Habibi - Remix 2026 !!!", "", "Ya Habibi (Remix 2026)"),
                    com.junkfood.seal.ui.page.nj.NjTags.Messy("c", "Fairuz - Kifak Inta | فيروز كيفك انت", "Fairuz", "Kifak Inta"),
                ),
            )
            else -> Box(Modifier.fillMaxSize()) {
                val d = 312_000L
                val seg = NjSponsor.Seg(0, 34_000, d, "music_offtopic")
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    com.junkfood.seal.ui.page.nj.NjMusicSkip.skipped.value = com.junkfood.seal.ui.page.nj.NjMusicSkip.Skipped(seg, "p", System.currentTimeMillis())
                }
                com.junkfood.seal.ui.page.nj.NjCoverBackground(cover, Color(0xFF8A3F9C), playing = false, modifier = Modifier.fillMaxSize())
                Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.padding(top = 40.dp, start = 30.dp, end = 30.dp).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(22.dp))) {
                        androidx.compose.foundation.Image(cover.asImageBitmap(), null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                    Text(if (ar) "ليالي الشام" else "Layali El Sham", color = Color.White, fontSize = 19.sp)
                    com.junkfood.seal.ui.page.nj.NjSkipToast("p", d)
                    com.junkfood.seal.ui.page.nj.NjSkipMarks(listOf(seg, NjSponsor.Seg(290_000, d, d, "music_offtopic")), d)
                    Box(Modifier.fillMaxWidth().padding(top = 2.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(.3f)).padding(2.dp))
                }
            }
        }
    }

    @Test @Config(qualifiers = "ar-ldrtl-w360dp-h740dp-xxhdpi") fun shotsAr() = run("ar") { Pages(it) }
    @Test @Config(qualifiers = "de-w360dp-h740dp-xxhdpi") fun shotsDe() = run("de") { Pages(it) }
}
