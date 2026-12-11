package com.junkfood.seal

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.SignalCellularAlt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.junkfood.seal.ui.common.LocalDarkTheme
import com.junkfood.seal.ui.glass.GlassBackground
import com.junkfood.seal.ui.glass.NjSealSkin
import com.junkfood.seal.ui.page.nj.NjOnboardingScreen
import com.junkfood.seal.ui.page.nj.NjSettingsSearch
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

/** 4.0: Einführung, Einstellungssuche und Seal-Seiten im Glas-Design (hell/dunkel, große Schrift). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = NjTestApp::class, sdk = [34], qualifiers = "w400dp-h860dp-xxhdpi")
class NjPolishShotTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun save(name: String) {
        repeat(4) {
            rule.mainClock.advanceTimeBy(400)
            rule.waitForIdle()
        }
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        val dir = File(System.getProperty("user.dir"), "build/nj-shots").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun shots(prefix: String) {
        val page = mutableIntStateOf(0)
        val dark = mutableStateOf(false)
        val big = mutableStateOf(false)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(
                LocalDarkTheme provides DarkThemePreference(if (dark.value) DarkThemePreference.ON else DarkThemePreference.OFF),
                LocalDensity provides Density(d.density, if (big.value) 1.6f else 1f),
            ) {
                SealTheme(darkTheme = dark.value) { Page(page.intValue) }
            }
        }
        val list =
            listOf(
                Triple(0, false, "onboarding_light"),
                Triple(0, true, "onboarding_dark"),
                Triple(1, false, "search_light"),
                Triple(2, false, "seal_settings_light"),
                Triple(2, true, "seal_settings_dark"),
                Triple(4, true, "recap"),
                Triple(5, false, "course"),
                            )
        for ((p, dk, n) in list) {
            page.intValue = p
            dark.value = dk
            big.value = false
            save("${prefix}_$n")
        }
        page.intValue = 0
        dark.value = false
        big.value = true
        save("${prefix}_onboarding_bigfont")
    }

    @Composable
    private fun Page(p: Int) {
        when (p) {
            0 -> NjOnboardingScreen(onDone = {})
            1 ->
                GlassBackground {
                    Column(Modifier.fillMaxSize().statusBarsPadding().padding(18.dp)) {
                        NjSettingsSearch(when (java.util.Locale.getDefault().language) { "ar" -> "ترجم"; "de" -> "über"; else -> "about" }, {}, {})
                    }
                }
            2 -> NjSealSkin { SealLike() }
            4 -> com.junkfood.seal.ui.page.nj.NjRecapPage(onBack = {}, preview = com.junkfood.seal.ui.page.nj.NjRecap.Data(2026, 148, 263, 9_400_000_000, "YouTube", "Fairuz – Kifak inta", 41, 1290, 11))
            5 ->
                GlassBackground {
                    Column(Modifier.fillMaxSize().statusBarsPadding().padding(18.dp)) {
                        fun v(id: Int, t: String) = com.junkfood.seal.database.objects.DownloadedVideoInfo(id, t, "Deutsch mit Rieke", "u", "", "/d/$id.mp4")
                        val c = com.junkfood.seal.ui.page.nj.NjLessons.courses(List(12) { v(it, "Lektion ${it + 1} – A1") }) { it.removePrefix("/d/").removeSuffix(".mp4").toInt() < 4 }.first()
                        com.junkfood.seal.ui.page.nj.NjCourseCard(c) {}
                    }
                }
            else -> NjSealSkin { SealLike() }
        }
    }

    /** Nachbau einer Seal-Einstellungsseite aus denselben Bausteinen (Seal-Seiten brauchen MMKV, das hier nicht läuft). */
    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @Composable
    private fun SealLike() {
        val sb = androidx.compose.material3.TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
        androidx.compose.material3.Scaffold(
            topBar = {
                androidx.compose.material3.LargeTopAppBar(
                    title = { androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.network)) },
                    navigationIcon = { com.junkfood.seal.ui.component.BackButton {} },
                    scrollBehavior = sb,
                )
            }
        ) { pad ->
            Column(Modifier.padding(pad)) {
                com.junkfood.seal.ui.component.PreferenceSubtitle(androidx.compose.ui.res.stringResource(R.string.general_settings))
                com.junkfood.seal.ui.component.PreferenceSwitch(
                    title = androidx.compose.ui.res.stringResource(R.string.embed_thumbnail),
                    description = androidx.compose.ui.res.stringResource(R.string.embed_thumbnail_desc),
                    icon = androidx.compose.material.icons.Icons.Outlined.Image,
                    isChecked = true,
                )
                com.junkfood.seal.ui.component.PreferenceItem(
                    title = androidx.compose.ui.res.stringResource(R.string.format),
                    description = androidx.compose.ui.res.stringResource(R.string.format_settings_desc),
                    icon = androidx.compose.material.icons.Icons.Outlined.VideoFile,
                )
                com.junkfood.seal.ui.component.PreferenceItem(
                    title = androidx.compose.ui.res.stringResource(R.string.saved_urls),
                    description = androidx.compose.ui.res.stringResource(R.string.add_new_url),
                    icon = androidx.compose.material.icons.Icons.Outlined.Link,
                )
                com.junkfood.seal.ui.component.PreferenceSwitch(
                    title = androidx.compose.ui.res.stringResource(R.string.network),
                    description = androidx.compose.ui.res.stringResource(R.string.network_settings_desc),
                    icon = androidx.compose.material.icons.Icons.Outlined.SignalCellularAlt,
                    isChecked = false,
                )
            }
        }
    }

    @Test @Config(qualifiers = "+ar-ldrtl") fun arabic() = shots("p_ar")

    @Test @Config(qualifiers = "+de") fun german() = shots("p_de")

    @Test @Config(qualifiers = "+en") fun english() = shots("p_en")
}
