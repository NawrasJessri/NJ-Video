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

/** 4.17.0: Vorschau – Beitragstext (ب), Browser-Startseite (أ), Player-Werkzeuge (أ). Schrift 1,0/1,3, hell/dunkel. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = NjTestApp::class, sdk = [34], qualifiers = "w360dp-h740dp-xxhdpi")
class Nj417ShotTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun save(name: String) {
        repeat(3) { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        val dir = File(System.getProperty("user.dir"), "build/nj-shots/417").apply { mkdirs() }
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
            save("${lang}_${listOf("caption", "browser", "player")[p]}_${if (dk) "dark" else "light"}_${(s * 10).toInt()}")
        }
    }

    @Composable
    private fun Pages(page: Int) {
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val ar = ctx.resources.configuration.locales[0].language == "ar"
        when (page) {
            0 -> {
                val text = if (ar) "وصفة الكبة الحلبية كما تعملها جدتي 😍 جرّبوها وقولولي رأيكم!\n#كبة #مطبخ_حلبي #وصفات #حلب"
                else "Omas Kibbeh-Rezept aus Aleppo 😍 Probiert es aus!\n#kibbeh #aleppo #rezepte #kochen"
                val cap = NjCaption.Cap(text, NjCaption.hashtags(text, null), "Teta", "@teta_kitchen", "Instagram", "")
                Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { NjCaptionContent("/x.mp4", cap) }
            }
            1 -> NjBrowserHome(onOpen = {}, onClose = {})
            else -> Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(26.dp)).background(Color(0xFF1B2C48))) {
                    Box(Modifier.align(Alignment.TopStart).padding(10.dp).clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = .4f)).padding(horizontal = 8.dp, vertical = 4.dp)) { Text("🔒", fontSize = 18.sp) }
                    NjSponsorPill(
                        androidx.compose.ui.res.stringResource(R.string.nj_sb_skipped, "0:45"),
                        androidx.compose.ui.res.stringResource(R.string.nj_sb_undo),
                        {},
                        Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp),
                    )
                }
                NjPlayChips(true, {}, {})
                NjSponsorMarks(listOf(NjSponsor.Seg(120_000, 165_000, 0, "sponsor")), 600_000)
                NjPlayToolsCard(silence = true, onSilence = {}, sponsor = true, sponsorCount = 2, youtube = true, onSponsor = {}, onLock = {})
            }
        }
    }

    @Test @Config(qualifiers = "ar-ldrtl-w360dp-h740dp-xxhdpi") fun shotsAr() = run("ar") { Pages(it) }
    @Test @Config(qualifiers = "de-w360dp-h740dp-xxhdpi") fun shotsDe() = run("de") { Pages(it) }
}
