package com.junkfood.seal

import androidx.compose.material.icons.outlined.LibraryMusic
import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Info
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.HomeRepairService
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.ui.common.LocalDarkTheme
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.glass.GlassBackground
import com.junkfood.seal.ui.glass.GlassBottomBar
import com.junkfood.seal.ui.glass.GlassNavItem
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.junkfood.seal.ui.page.nj.NjDownloadsPage
import com.junkfood.seal.ui.page.nj.NjHomePage
import com.junkfood.seal.ui.page.nj.NjQuality
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.util.DarkThemePreference
import com.junkfood.seal.util.DownloadUtil
import java.io.File
import java.io.FileOutputStream
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Erzeugt Bildschirmfotos der neuen Glas-Seiten (nur für die Entwicklung). Ausführen mit:
 * ./gradlew testGenericDebugUnitTest --tests "*NjScreenshotTest*" -Pnj.shots
 */
/** 4.8.0: Textprüfung vor jedem Release – Hauptseiten bei Schrift 1.0/1.3/1.6 (ar + de), abgeschnittene Texte → build/nj-shots/text-audit-<lang>.txt */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = NjTestApp::class, sdk = [34], qualifiers = "w400dp-h1500dp-xxhdpi")
class NjTextAuditTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Composable
    private fun Frame(dark: Boolean, tab: String, content: @Composable () -> Unit) {
        val base = androidx.compose.ui.platform.LocalContext.current
        val ctx = androidx.compose.runtime.remember(base) { ReleaseNameContext(base) }
        CompositionLocalProvider(
            androidx.compose.ui.platform.LocalContext provides ctx,
            LocalDarkTheme provides
                DarkThemePreference(if (dark) DarkThemePreference.ON else DarkThemePreference.OFF)
        ) {
            SealTheme(darkTheme = dark) {
                GlassBackground {
                    content()
                    GlassBottomBar(
                        items =
                            listOf(
                                GlassNavItem(Route.HOME, stringResource(R.string.nj_tab_home), Icons.Outlined.Home),
                                GlassNavItem(Route.NJ_DOWNLOADS, stringResource(R.string.nj_tab_myfiles), Icons.Outlined.Folder),
                                GlassNavItem(Route.NJ_TOOLS, stringResource(R.string.nj_tab_tools), Icons.Outlined.HomeRepairService),
                                GlassNavItem(Route.NJ_LIBRARY, stringResource(R.string.nj_tile_music), Icons.Outlined.Headphones),
                                GlassNavItem(Route.NJ_SETTINGS, stringResource(R.string.nj_tab_settings), Icons.Outlined.Settings),
                            ),
                        currentRoute = tab,
                        modifier = Modifier.align(Alignment.BottomCenter),
                        onSelect = {},
                    )
                }
            }
        }
    }

    private fun save(name: String) {
        repeat(3) {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }
        rule.runOnUiThread {
            val v = rule.activity.window.decorView
            v.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(v.width, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(v.height, android.view.View.MeasureSpec.EXACTLY),
            )
            v.layout(0, 0, v.width, v.height)
        }
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        val dir = File(System.getProperty("user.dir"), "build/nj-shots").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun audit(lang: String) {
        val page = androidx.compose.runtime.mutableIntStateOf(0)
        val scale = androidx.compose.runtime.mutableFloatStateOf(1f)
        val dl = object : DownloaderV2 {
            private val m = mutableStateMapOf<Task, Task.State>()
            override fun getTaskStateMap(): SnapshotStateMap<Task, Task.State> = m
            override fun cancel(task: Task) = true
            override fun restart(task: Task) {}
            override fun enqueue(task: Task) {}
            override fun enqueue(task: Task, state: Task.State) {}
            override fun remove(task: Task) = true
        }
        val vm = DownloadDialogViewModel(dl)
        com.junkfood.seal.ui.page.nj.NjWeather.forced = com.junkfood.seal.ui.page.nj.NjWeather.Wx(
            temp = 5, code = 61, day = true, max = 10, min = 3, city = if (lang == "ar") "كوبلنز" else "Koblenz", time = 0L,
            hours = listOf(15 to 9, 16 to 8, 17 to 7, 18 to 6, 19 to 5).map { (h, t) -> com.junkfood.seal.ui.page.nj.NjWeather.Hour(h, t, 61, h < 17) })
        rule.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, scale.floatValue)) {
            Box(Modifier.fillMaxSize()) {
                when (page.intValue) {
                    0 -> Frame(false, Route.HOME) {
                        NjHomePage(dialogViewModel = vm, onOpenDownloads = {}, bottomPadding = 100.dp, downloader = dl, initialText = "https://www.youtube.com/watch?v=Kd8xYz", hostDialogs = false)
                    }
                    1 -> Frame(false, Route.NJ_SETTINGS) {
                        // Übersicht aus denselben Bausteinen wie NjSettingsPage (die Seite selbst braucht MMKV)
                        androidx.compose.foundation.layout.Column(
                            Modifier.fillMaxSize().padding(horizontal = 18.dp).padding(top = 30.dp),
                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
                        ) {
                            com.junkfood.seal.ui.glass.GlassPageTitle(stringResource(R.string.nj_tab_settings))
                            com.junkfood.seal.ui.page.nj.NjProfileCard(false)
                            com.junkfood.seal.ui.page.nj.NjSettingsSearch("", {}) {}
                            val nav: (Int) -> Unit = {}
                            com.junkfood.seal.ui.page.nj.NjSetCard {
                                com.junkfood.seal.ui.page.nj.NjCatRow(Icons.Outlined.Download, com.junkfood.seal.ui.glass.GlassTint.Blue, R.string.nj_cat_download, stringResource(R.string.nj_sum_wifi) + " · " + stringResource(R.string.nj_sum_folders), nav)
                                com.junkfood.seal.ui.page.nj.NjCatRow(Icons.Outlined.Headphones, com.junkfood.seal.ui.glass.GlassTint.Gold, R.string.nj_cat_sound, stringResource(R.string.nj_sum_clear) + " · " + stringResource(R.string.nj_sum_gapless), nav)
                                com.junkfood.seal.ui.page.nj.NjCatRow(Icons.Outlined.Palette, com.junkfood.seal.ui.glass.GlassTint.Rose, R.string.nj_cat_look, "العربية · " + stringResource(R.string.follow_system), nav)
                                com.junkfood.seal.ui.page.nj.NjCatRow(Icons.Outlined.Bolt, com.junkfood.seal.ui.glass.GlassTint.Teal, R.string.nj_cat_quick, stringResource(R.string.nj_sum_quick), nav)
                            }
                            com.junkfood.seal.ui.page.nj.NjSetCard {
                                com.junkfood.seal.ui.page.nj.NjCatRow(Icons.Outlined.Lock, com.junkfood.seal.ui.glass.GlassTint.Violet, R.string.nj_cat_privacy, stringResource(R.string.nj_sum_lock_on), nav)
                                com.junkfood.seal.ui.page.nj.NjCatRow(Icons.Outlined.Storage, com.junkfood.seal.ui.glass.GlassTint.Green, R.string.nj_cat_storage, stringResource(R.string.nj_sum_free, "12.4"), nav)
                                com.junkfood.seal.ui.page.nj.NjCatRow(Icons.Outlined.SystemUpdate, com.junkfood.seal.ui.glass.GlassTint.Navy, R.string.nj_cat_updates, "v4.3.0 · " + stringResource(R.string.nj_sum_uptodate), nav)
                                com.junkfood.seal.ui.page.nj.NjCatRow(Icons.Outlined.Info, com.junkfood.seal.ui.glass.GlassTint.Slate, R.string.nj_cat_about, stringResource(R.string.nj_sum_about), nav)
                            }
                        }
                    }
                    2 -> Frame(false, Route.NJ_TOOLS) {
                        com.junkfood.seal.ui.page.nj.NjToolsPage(bottomPadding = 100.dp, onOpenRoute = {})
                    }
                    else -> {}
                }
            }
            }
        }
        rule.mainClock.autoAdvance = false
        val found = linkedSetOf<String>()
        for (s in listOf(1f, 1.3f, 1.6f)) for ((i, name) in listOf("home", "settings", "tools").withIndex()) {
            rule.runOnUiThread { scale.floatValue = s; page.intValue = i }
            rule.mainClock.advanceTimeBy(1500)
            repeat(3) { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
            val nodes = rule.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes()
            for (n in nodes) {
                val out = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                runCatching { n.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action?.invoke(out) }
                val r = out.firstOrNull() ?: continue
                val why = buildList {
                    // didOverflowWidth meldet unter Robolectric fast alles – nicht aussagekräftig
                    if (r.didOverflowHeight) add("H")
                    if ((0 until r.lineCount).any { r.isLineEllipsized(it) }) add("…")
                    val w = n.size.width; if (w > 0 && (0 until r.lineCount).any { r.getLineRight(it) - r.getLineLeft(it) > w + 2 }) add(">")
                }
                if (why.isNotEmpty()) found += "$name ×$s [${why.joinToString("")}] " + r.layoutInput.text.text.replace("\n", " ")
            }
            if (s == 1.6f) save("audit_${lang}_$name")
        }
        val dir = File(System.getProperty("user.dir"), "build/nj-shots").apply { mkdirs() }
        File(dir, "text-audit-$lang.txt").writeText(found.joinToString("\n"))
    }

    @Test @Config(qualifiers = "+ar-ldrtl") fun arabic() = audit("ar")

    @Test @Config(qualifiers = "+de") fun german() = audit("de")
}
