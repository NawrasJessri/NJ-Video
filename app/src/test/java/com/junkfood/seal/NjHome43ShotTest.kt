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
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = NjTestApp::class, sdk = [34], qualifiers = "w400dp-h1500dp-xxhdpi")
class NjHome43ShotTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Composable
    private fun Frame(dark: Boolean, tab: String, easy: Boolean = false, content: @Composable () -> Unit) {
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
                            ).filter { !easy || it.route in listOf(Route.HOME, Route.NJ_DOWNLOADS, Route.NJ_SETTINGS) },
                        currentRoute = tab,
                        large = easy,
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

    private fun njWx(code: Int, city: String) =
        com.junkfood.seal.ui.page.nj.NjWeather.Wx(
            temp = if (code == 1) 8 else 5, code = code, day = true, max = 10, min = 3, city = city, time = 0L,
            hours = listOf(15 to 9, 16 to 8, 17 to 7, 18 to 6, 19 to 5).map { (h, t) -> com.junkfood.seal.ui.page.nj.NjWeather.Hour(h, t, if (code == 61 && h >= 17) (if (h == 17) 3 else 2) else code, h < 17) },
        )

    private fun shots(prefix: String) {
        val page = androidx.compose.runtime.mutableIntStateOf(0)
        val dark = androidx.compose.runtime.mutableStateOf(false)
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
        rule.setContent {
            Box(Modifier.fillMaxSize()) {
                when (page.intValue) {
                    0 -> Frame(dark.value, Route.HOME) {
                        NjHomePage(dialogViewModel = vm, onOpenDownloads = {}, bottomPadding = 100.dp, downloader = dl, initialText = "https://www.youtube.com/watch?v=Kd8xYz", hostDialogs = false)
                    }
                    1 -> Frame(dark.value, Route.NJ_SETTINGS) {
                        // Übersicht aus denselben Bausteinen wie NjSettingsPage (die Seite selbst braucht MMKV)
                        androidx.compose.foundation.layout.Column(
                            Modifier.fillMaxSize().padding(horizontal = 18.dp).padding(top = 30.dp),
                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
                        ) {
                            com.junkfood.seal.ui.glass.GlassPageTitle(stringResource(R.string.nj_tab_settings))
                            com.junkfood.seal.ui.page.nj.NjProfileCard(false) {}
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
                    2 -> Frame(dark.value, Route.NJ_TOOLS) {
                        com.junkfood.seal.ui.page.nj.NjToolsPage(bottomPadding = 100.dp, onOpenRoute = {})
                    }
                    else -> {}
                }
            }
        }
        rule.mainClock.autoAdvance = false
        for (d in listOf(false, true)) {
            val mode = if (d) "dark" else "light"
            for ((i, name) in listOf("home45", "settings45", "tools45").withIndex()) {
                rule.runOnUiThread {
                    com.junkfood.seal.ui.page.nj.NjMotion.forcedReduced = true
                    com.junkfood.seal.ui.page.nj.NjWeather.forced = njWx(if (d) 61 else 1, if (prefix == "ar") "كوبلنز" else "Koblenz")
                    dark.value = d
                    page.intValue = i
                }
                rule.mainClock.advanceTimeBy(1500)
                save("${prefix}_${name}_$mode")
            }
        }
    }

    @Test @Config(qualifiers = "+ar-ldrtl") fun arabic() = shots("ar")

    /** 4.9.1: Entwürfe der kleineren Himmelskarte (أ kompakt, ب mittel) bei Schrift 1,0 und 1,3. */
    // 4.9.3: schmales Handy (360 dp) wie beim Nutzer – Karte darf mit großer Schrift nicht wachsen
    @Test @Config(qualifiers = "ar-ldrtl-w360dp-h1500dp-xxhdpi")
    fun skyDrafts() {
        val scale = androidx.compose.runtime.mutableFloatStateOf(1f)
        val dark = androidx.compose.runtime.mutableStateOf(true)
        val key = androidx.compose.runtime.mutableIntStateOf(0)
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
        com.junkfood.seal.ui.page.nj.NjMotion.forcedReduced = true
        rule.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, scale.floatValue)) {
                androidx.compose.runtime.key(key.intValue) {
                    Frame(dark.value, Route.HOME) {
                        NjHomePage(dialogViewModel = vm, onOpenDownloads = {}, bottomPadding = 100.dp, downloader = dl, initialText = "", hostDialogs = false)
                    }
                }
            }
        }
        rule.mainClock.autoAdvance = false
        for (st in listOf("a")) for (fs in listOf(1f, 1.3f)) for (dk in listOf(true, false)) {
            rule.runOnUiThread {
                com.junkfood.seal.ui.page.nj.NjSkyPrefs.forcedStyle = st
                com.junkfood.seal.ui.page.nj.NjGreeting.forcedName = "نورس"
                com.junkfood.seal.ui.page.nj.NjWeather.forced = njWx(if (dk) 3 else 61, "Zell (Mosel)")
                scale.floatValue = fs; dark.value = dk; key.intValue++
            }
            rule.mainClock.advanceTimeBy(1500)
            save("sky_${st}_${(fs * 100).toInt()}_${if (dk) "dark" else "light"}")
        }
        com.junkfood.seal.ui.page.nj.NjSkyPrefs.forcedStyle = null
        com.junkfood.seal.ui.page.nj.NjGreeting.forcedName = null
    }

    @Test @Config(qualifiers = "+de") fun german() = shots("de")

    @Test @Config(qualifiers = "+en") fun english() = shots("en")

    /** 4.12.0: echte Handyhöhe (360×740) mit Link – alles bis „تنزيل الآن“ + Downloads ohne Scrollen? */
    @Test @Config(qualifiers = "ar-ldrtl-w360dp-h740dp-xxhdpi")
    fun fold412() {
        val scale = androidx.compose.runtime.mutableFloatStateOf(1f)
        val dark = androidx.compose.runtime.mutableStateOf(false)
        val link = androidx.compose.runtime.mutableStateOf("")
        val key = androidx.compose.runtime.mutableIntStateOf(0)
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
        com.junkfood.seal.ui.page.nj.NjMotion.forcedReduced = true
        rule.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, scale.floatValue)) {
                androidx.compose.runtime.key(key.intValue) {
                    Frame(dark.value, Route.HOME) {
                        NjHomePage(dialogViewModel = vm, onOpenDownloads = {}, bottomPadding = 100.dp, downloader = dl, initialText = link.value, hostDialogs = false)
                    }
                }
            }
        }
        rule.mainClock.autoAdvance = false
        for (l in listOf("", "https://www.youtube.com/watch?v=Kd8xYz")) for (fs in listOf(1f, 1.3f)) for (dk in listOf(false, true)) {
            rule.runOnUiThread {
                com.junkfood.seal.ui.page.nj.NjGreeting.forcedName = "نورس"
                com.junkfood.seal.ui.page.nj.NjWeather.forced = njWx(if (dk) 3 else 61, "كوبلنز")
                scale.floatValue = fs; dark.value = dk; link.value = l; key.intValue++
            }
            rule.mainClock.advanceTimeBy(1500)
            save("fold_${if (l.isEmpty()) "empty" else "link"}_${(fs * 100).toInt()}_${if (dk) "dark" else "light"}")
        }
    }

    /** 4.13.0: Werkzeuge, Einstellungen, ملفاتي auf echter Handyhöhe (360×740), Schrift 1,0/1,3. */
    @Test @Config(qualifiers = "ar-ldrtl-w360dp-h740dp-xxhdpi")
    fun fold413() {
        val scale = androidx.compose.runtime.mutableFloatStateOf(1f)
        val dark = androidx.compose.runtime.mutableStateOf(false)
        val page = androidx.compose.runtime.mutableIntStateOf(0)
        val key = androidx.compose.runtime.mutableIntStateOf(0)
        val dl = object : DownloaderV2 {
            private val m = mutableStateMapOf<Task, Task.State>()
            override fun getTaskStateMap(): SnapshotStateMap<Task, Task.State> = m
            override fun cancel(task: Task) = true
            override fun restart(task: Task) {}
            override fun enqueue(task: Task) {}
            override fun enqueue(task: Task, state: Task.State) {}
            override fun remove(task: Task) = true
        }
        com.junkfood.seal.ui.page.nj.NjMotion.forcedReduced = true
        rule.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, scale.floatValue)) {
                androidx.compose.runtime.key(key.intValue) {
                    when (page.intValue) {
                        0 -> Frame(dark.value, Route.NJ_TOOLS) { com.junkfood.seal.ui.page.nj.NjToolsPage(bottomPadding = 100.dp, onOpenRoute = {}) }
                        1 -> Frame(dark.value, Route.NJ_SETTINGS) {
                            androidx.compose.foundation.layout.Column(
                                Modifier.fillMaxSize().padding(horizontal = 18.dp).padding(top = 34.dp),
                                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                            ) {
                                com.junkfood.seal.ui.glass.GlassPageTitle(stringResource(R.string.nj_tab_settings))
                                com.junkfood.seal.ui.page.nj.NjProfileCard(false) {}
                                val nav: (Int) -> Unit = {}
                                com.junkfood.seal.ui.page.nj.NjSetCard {
                                    com.junkfood.seal.ui.page.nj.NjCatRow(Icons.Outlined.Download, com.junkfood.seal.ui.glass.GlassTint.Blue, R.string.nj_cat_download, stringResource(R.string.nj_sum_wifi) + " · " + stringResource(R.string.nj_sum_folders), nav)
                                    com.junkfood.seal.ui.page.nj.NjCatRow(Icons.Outlined.Headphones, com.junkfood.seal.ui.glass.GlassTint.Gold, R.string.nj_cat_sound, stringResource(R.string.nj_sum_clear) + " · " + stringResource(R.string.nj_sum_gapless), nav)
                                    com.junkfood.seal.ui.page.nj.NjCatRow(Icons.Outlined.Palette, com.junkfood.seal.ui.glass.GlassTint.Rose, R.string.nj_cat_look, "العربية · " + stringResource(R.string.follow_system), nav)
                                    com.junkfood.seal.ui.page.nj.NjCatRow(Icons.Outlined.Bolt, com.junkfood.seal.ui.glass.GlassTint.Teal, R.string.nj_cat_quick, stringResource(R.string.nj_sum_quick), nav)
                                    com.junkfood.seal.ui.page.nj.NjCatRow(Icons.Outlined.Lock, com.junkfood.seal.ui.glass.GlassTint.Violet, R.string.nj_cat_privacy, stringResource(R.string.nj_sum_lock_on), nav)
                                    com.junkfood.seal.ui.page.nj.NjCatRow(Icons.Outlined.Storage, com.junkfood.seal.ui.glass.GlassTint.Green, R.string.nj_cat_storage, stringResource(R.string.nj_sum_free, "12.4"), nav)
                                    com.junkfood.seal.ui.page.nj.NjCatRow(Icons.Outlined.SystemUpdate, com.junkfood.seal.ui.glass.GlassTint.Navy, R.string.nj_cat_updates, "v4.13.0 · " + stringResource(R.string.nj_sum_uptodate), nav)
                                    com.junkfood.seal.ui.page.nj.NjCatRow(Icons.Outlined.Info, com.junkfood.seal.ui.glass.GlassTint.Slate, R.string.nj_cat_about, stringResource(R.string.nj_sum_about), nav)
                                }
                            }
                        }
                        else -> Frame(dark.value, Route.NJ_DOWNLOADS) {
                            NjDownloadsPage(bottomPadding = 100.dp, onOpenHistory = {}, downloader = dl)
                        }
                    }
                }
            }
        }
        rule.mainClock.autoAdvance = false
        for (pg in 0..2) for (fs in listOf(1f, 1.3f)) {
            rule.runOnUiThread { page.intValue = pg; scale.floatValue = fs; dark.value = fs > 1.1f; key.intValue++ }
            rule.mainClock.advanceTimeBy(1500)
            save("fold_${listOf("tools", "settings", "files")[pg]}_${(fs * 100).toInt()}")
        }
    }

    /** Website-Handybilder (docs/assets/s_link|s_downloads|s_home*.jpg) im aktuellen Aussehen. */
    private fun siteShots(lang: String, tall: Boolean) {
        val base = DownloadUtil.DownloadPreferences.EMPTY
        fun t(url: String, audio: Boolean, q: NjQuality = NjQuality.Q720) =
            Task(url = url, preferences = base.copy(extractAudio = audio, videoResolution = q.code))
        fun vs(title: String) = Task.ViewState(title = title, uploader = "YouTube")
        val sampleMap = mapOf(
            t("https://youtu.be/a", false) to Task.State(Task.DownloadState.Running(taskId = "a", progress = .65f, progressText = "4.2 MiB/s"), null, vs("Deutsch A2 – Trennbare Verben")),
            t("https://youtu.be/b", true) to Task.State(Task.DownloadState.Canceled(Task.RestartableAction.Download, .3f), null, vs("Morgenrezitation")),
            t("https://youtu.be/c", false, NjQuality.Q1080) to Task.State(Task.DownloadState.Completed("/x.mp4"), null, vs("Ausflug Koblenz")),
        )
        val list = object : DownloaderV2 {
            private val m = mutableStateMapOf<Task, Task.State>().apply { putAll(sampleMap) }
            override fun getTaskStateMap(): SnapshotStateMap<Task, Task.State> = m
            override fun cancel(task: Task) = true
            override fun restart(task: Task) {}
            override fun enqueue(task: Task) {}
            override fun enqueue(task: Task, state: Task.State) {}
            override fun remove(task: Task) = true
        }
        val empty = object : DownloaderV2 {
            private val m = mutableStateMapOf<Task, Task.State>()
            override fun getTaskStateMap(): SnapshotStateMap<Task, Task.State> = m
            override fun cancel(task: Task) = true
            override fun restart(task: Task) {}
            override fun enqueue(task: Task) {}
            override fun enqueue(task: Task, state: Task.State) {}
            override fun remove(task: Task) = true
        }
        val vm = DownloadDialogViewModel(empty)
        val page = androidx.compose.runtime.mutableIntStateOf(if (tall) 2 else 0)
        com.junkfood.seal.ui.page.nj.NjMotion.forcedReduced = true
        com.junkfood.seal.ui.page.nj.NjGreeting.forcedName = if (lang == "ar") "نورس" else "Nawras"
        com.junkfood.seal.ui.page.nj.NjWeather.forced = njWx(1, if (lang == "ar") "كوبلنز" else "Koblenz")
        rule.setContent {
            androidx.compose.runtime.key(page.intValue) {
                when (page.intValue) {
                    0 -> Frame(false, Route.HOME) {
                        NjHomePage(dialogViewModel = vm, onOpenDownloads = {}, bottomPadding = 100.dp, downloader = empty, initialText = "https://www.youtube.com/watch?v=Kd8xYz", hostDialogs = false)
                    }
                    1 -> Frame(true, Route.NJ_DOWNLOADS) { NjDownloadsPage(bottomPadding = 100.dp, onOpenHistory = {}, downloader = list) }
                    else -> Frame(true, Route.HOME) {
                        NjHomePage(dialogViewModel = vm, onOpenDownloads = {}, bottomPadding = 100.dp, downloader = empty, initialText = "https://www.youtube.com/watch?v=Kd8xYz", hostDialogs = false)
                    }
                }
            }
        }
        rule.mainClock.autoAdvance = false
        val pages = if (tall) listOf(2 to "home") else listOf(0 to "link", 1 to "downloads")
        for ((pg, name) in pages) {
            rule.runOnUiThread { page.intValue = pg }
            rule.mainClock.advanceTimeBy(1500)
            save("site_${name}_$lang")
        }
    }

    @Test @Config(qualifiers = "ar-ldrtl-w360dp-h774dp-xxhdpi") fun siteAr() = siteShots("ar", false)
    @Test @Config(qualifiers = "de-w360dp-h774dp-xxhdpi") fun siteDe() = siteShots("de", false)
    @Test @Config(qualifiers = "en-w360dp-h774dp-xxhdpi") fun siteEn() = siteShots("en", false)
    @Test @Config(qualifiers = "ar-ldrtl-w360dp-h774dp-xxhdpi") fun siteHomeAr() = siteShots("ar", true)

    /** 4.13.1: Werkzeuge wie auf dem Gerät des Nutzers (schmal, große Anzeige) – kein Umbruch mitten im Wort. */
    private fun toolsAt(tag: String) {
        val scale = androidx.compose.runtime.mutableFloatStateOf(1f)
        com.junkfood.seal.ui.page.nj.NjMotion.forcedReduced = true
        rule.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, scale.floatValue)) {
                Frame(true, Route.NJ_TOOLS) { com.junkfood.seal.ui.page.nj.NjToolsPage(bottomPadding = 100.dp, onOpenRoute = {}) }
            }
        }
        rule.mainClock.autoAdvance = false
        for (f in listOf(1f, 1.15f, 1.3f)) {
            rule.runOnUiThread { scale.floatValue = f }
            rule.mainClock.advanceTimeBy(1200)
            save("tools4131_${tag}_${(f * 100).toInt()}")
        }
    }
    @Test @Config(qualifiers = "ar-ldrtl-w360dp-h740dp-xxhdpi") fun tools4131a() = toolsAt("360")
    @Test @Config(qualifiers = "ar-ldrtl-w320dp-h700dp-xxhdpi") fun tools4131b() = toolsAt("320")

    /** 4.14.0: Werkzeuge + قوائمي wie auf dem Gerät des Nutzers (große Anzeige) – ohne Löcher, möglichst ohne Scrollen. */
    private fun pages414(tag: String) {
        com.junkfood.seal.ui.page.nj.NjLibrary.setForTest((1..7).map { com.junkfood.seal.ui.page.nj.NjTrack("/m$it.mp3", "Lied $it", "") })
        val scale = androidx.compose.runtime.mutableFloatStateOf(1f)
        val page = androidx.compose.runtime.mutableIntStateOf(0)
        com.junkfood.seal.ui.page.nj.NjMotion.forcedReduced = true
        rule.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, scale.floatValue)) {
                androidx.compose.runtime.key(page.intValue) {
                    when (page.intValue) {
                        0 -> Frame(true, Route.NJ_TOOLS) { com.junkfood.seal.ui.page.nj.NjToolsPage(bottomPadding = 100.dp, onOpenRoute = {}) }
                        1 -> Frame(true, Route.NJ_LIBRARY) { com.junkfood.seal.ui.page.nj.NjLibraryPage(bottomPadding = 100.dp, onOpenPlayer = { _, _ -> }) }
                        2 -> Frame(true, Route.NJ_SETTINGS) {
                            androidx.compose.foundation.layout.Column(
                                Modifier.fillMaxSize().padding(horizontal = 18.dp).padding(top = 34.dp),
                                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                            ) {
                                com.junkfood.seal.ui.glass.GlassPageTitle(stringResource(R.string.nj_tab_settings))
                                com.junkfood.seal.ui.page.nj.NjNawrasNote(showUpdate = false)
                                val g = com.junkfood.seal.ui.glass.GlassTint.Blue
                                com.junkfood.seal.ui.page.nj.NjToolPills(listOf(R.string.nj_cat_download, R.string.nj_cat_sound, R.string.nj_cat_look, R.string.nj_cat_quick, R.string.nj_cat_privacy, R.string.nj_cat_storage, R.string.nj_cat_updates, R.string.nj_cat_about)
                                    .map { com.junkfood.seal.ui.page.nj.NjSmartTile(Icons.Outlined.Info, g, it, it) {} })
                                com.junkfood.seal.ui.page.nj.NjProfileCard(false, slim = true) {}
                            }
                        }
                        else -> Frame(true, Route.NJ_DOWNLOADS) { NjDownloadsPage(bottomPadding = 100.dp, onOpenHistory = {}, downloader = object : DownloaderV2 {
                            private val m = mutableStateMapOf<Task, Task.State>()
                            override fun getTaskStateMap(): SnapshotStateMap<Task, Task.State> = m
                            override fun cancel(task: Task) = true
                            override fun restart(task: Task) {}
                            override fun enqueue(task: Task) {}
                            override fun enqueue(task: Task, state: Task.State) {}
                            override fun remove(task: Task) = true
                        }) }
                    }
                }
            }
        }
        rule.mainClock.autoAdvance = false
        for (pg in 0..3) for (f in listOf(1f, 1.15f, 1.3f)) {
            rule.runOnUiThread { page.intValue = pg; scale.floatValue = f }
            rule.mainClock.advanceTimeBy(1500)
            save("p414_${listOf("tools", "music", "settings", "files")[pg]}_${tag}_${(f * 100).toInt()}")
        }
    }

    /** 4.20.0: Bereiche der Einstellungen als Kacheln (Entwurf „أ“) – nachgebaut (die echte Seite braucht MMKV). */
    private fun cats420(tag: String) {
        val scale = androidx.compose.runtime.mutableFloatStateOf(1f)
        val pg = androidx.compose.runtime.mutableIntStateOf(0)
        com.junkfood.seal.ui.page.nj.NjMotion.forcedReduced = true
        val dl = listOf(
            R.string.nj_wifi_only to false, R.string.nj_where_title to null, R.string.nj_fmt_audio to null, R.string.nj_fmt_video to null,
            R.string.nj_sponsor to true, R.string.nj_names_channel to false, R.string.nj_clean_share to true, R.string.nj_notify_done to true,
            R.string.nj_auto_folders to true, R.string.nj_subfolders to false, R.string.nj_clean_audio to true, R.string.nj_numbering to false,
            R.string.nj_auto_resume to true, R.string.nj_subtitles to false, R.string.nj_translate to false, R.string.nj_data_saver to false, R.string.nj_watch_lang to true,
        )
        val snd = listOf(R.string.nj_snd_title to null, R.string.nj_eq to null, R.string.nj_boost to true, R.string.nj_prayer_duck to false,
            R.string.nj_song_setting to true, R.string.nj_ms_setting to true, R.string.nj_bg_setting to true)
        rule.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, scale.floatValue)) {
                Frame(pg.intValue % 2 == 1, Route.NJ_SETTINGS) {
                    androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().padding(horizontal = 18.dp).padding(top = 30.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                        val list = if (pg.intValue < 2) dl else snd
                        com.junkfood.seal.ui.page.nj.NjCatHeader(if (pg.intValue < 2) R.string.nj_cat_download else R.string.nj_cat_sound) {}
                        com.junkfood.seal.ui.page.nj.NjSetCard {
                            list.forEachIndexed { i, (t, on) ->
                                com.junkfood.seal.ui.glass.GlassRow(Icons.Outlined.Info, listOf(com.junkfood.seal.ui.glass.GlassTint.Blue, com.junkfood.seal.ui.glass.GlassTint.Gold, com.junkfood.seal.ui.glass.GlassTint.Violet, com.junkfood.seal.ui.glass.GlassTint.Teal)[i % 4],
                                    stringResource(t), subtitle = "x", value = if (on == null) "MP3" else null, checked = on) {}
                            }
                        }
                    }
                }
            }
        }
        rule.mainClock.autoAdvance = false
        for (p in 0..3) for (f in listOf(1f, 1.3f)) {
            rule.runOnUiThread { pg.intValue = p; scale.floatValue = f }
            rule.mainClock.advanceTimeBy(1500)
            save("c420_${listOf("dl_light", "dl_dark", "snd_light", "snd_dark")[p]}_${tag}_${(f * 100).toInt()}")
        }
    }
    @Test @Config(qualifiers = "ar-ldrtl-w360dp-h740dp-xxhdpi") fun cats420ar() = cats420("ar")
    @Test @Config(qualifiers = "de-w360dp-h740dp-xxhdpi") fun cats420de() = cats420("de")
    @Test @Config(qualifiers = "fr-w360dp-h740dp-xxhdpi") fun cats420fr() = cats420("fr")
    @Test @Config(qualifiers = "uk-w360dp-h740dp-xxhdpi") fun cats420uk() = cats420("uk")
    @Test @Config(qualifiers = "es-w360dp-h740dp-xxhdpi") fun cats420es() = cats420("es")
    @Test @Config(qualifiers = "fr-w360dp-h774dp-xxhdpi") fun siteFr() = siteShots("fr", false)
    @Test @Config(qualifiers = "uk-w360dp-h774dp-xxhdpi") fun siteUk() = siteShots("uk", false)
    @Test @Config(qualifiers = "ar-ldrtl-w360dp-h740dp-xxhdpi") fun p414a() = pages414("360")
    @Test @Config(qualifiers = "ar-ldrtl-w330dp-h680dp-xxhdpi") fun p414b() = pages414("330")

    /** 4.15.0: „كلمة من نورس“ auf der Startseite (ganze Höhe) – hell/dunkel, Schrift 1,0/1,3, Zustände der Update-Suche. */
    private fun note415(lang: String) {
        val scale = androidx.compose.runtime.mutableFloatStateOf(1f)
        val dark = androidx.compose.runtime.mutableStateOf(false)
        val key = androidx.compose.runtime.mutableIntStateOf(0)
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
        com.junkfood.seal.ui.page.nj.NjMotion.forcedReduced = true
        rule.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, scale.floatValue)) {
                androidx.compose.runtime.key(key.intValue) {
                    Frame(dark.value, Route.HOME) {
                        NjHomePage(dialogViewModel = vm, onOpenDownloads = {}, bottomPadding = 100.dp, downloader = dl, initialText = "", hostDialogs = false)
                    }
                }
            }
        }
        rule.mainClock.autoAdvance = false
        val states = listOf(com.junkfood.seal.ui.page.nj.NjNote.Check.Idle, com.junkfood.seal.ui.page.nj.NjNote.Check.Latest, com.junkfood.seal.ui.page.nj.NjNote.Check.Failed)
        var n = 0
        for (fs in listOf(1f, 1.3f)) for (dk in listOf(false, true)) {
            rule.runOnUiThread {
                com.junkfood.seal.ui.page.nj.NjGreeting.forcedName = if (lang == "ar") "نورس" else "Nawras"
                com.junkfood.seal.ui.page.nj.NjWeather.forced = njWx(if (dk) 3 else 61, "Koblenz")
                com.junkfood.seal.ui.page.nj.NjNote.forcedIndex = n * 5
                com.junkfood.seal.ui.page.nj.NjNote.forcedCheck = states[n % states.size]
                scale.floatValue = fs; dark.value = dk; key.intValue++
            }
            n++
            rule.mainClock.advanceTimeBy(1500)
            save("note415_${lang}_${(fs * 100).toInt()}_${if (dk) "dark" else "light"}")
        }
        com.junkfood.seal.ui.page.nj.NjNote.forcedIndex = null
        com.junkfood.seal.ui.page.nj.NjNote.forcedCheck = null
    }

    @Test @Config(qualifiers = "ar-ldrtl-w360dp-h1100dp-xxhdpi") fun note415ar() = note415("ar")
    @Test @Config(qualifiers = "de-w360dp-h1100dp-xxhdpi") fun note415de() = note415("de")

    /** 4.16.0: Worte mit ♡/❤, Anlass-Worte (Ramadan), „Was ist neu“ in der Profilkarte, Dialog „كلماتي المحفوظة“. */
    @Test @Config(qualifiers = "ar-ldrtl-w360dp-h740dp-xxhdpi")
    fun note416() {
        val mode = androidx.compose.runtime.mutableIntStateOf(0)
        val dark = androidx.compose.runtime.mutableStateOf(true)
        rule.setContent {
            androidx.compose.runtime.key(mode.intValue, dark.value) {
                Frame(dark.value, Route.NJ_SETTINGS) {
                    androidx.compose.foundation.layout.Column(
                        Modifier.fillMaxSize().padding(horizontal = 18.dp).padding(top = 34.dp),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                    ) {
                        com.junkfood.seal.ui.glass.GlassPageTitle(stringResource(R.string.nj_tab_settings))
                        com.junkfood.seal.ui.page.nj.NjNawrasNote(showUpdate = false)
                        val g = com.junkfood.seal.ui.glass.GlassTint.Blue
                        com.junkfood.seal.ui.page.nj.NjToolPills(listOf(R.string.nj_cat_download, R.string.nj_cat_sound, R.string.nj_cat_look, R.string.nj_cat_quick, R.string.nj_cat_privacy, R.string.nj_cat_storage, R.string.nj_cat_updates, R.string.nj_cat_about)
                            .map { com.junkfood.seal.ui.page.nj.NjSmartTile(Icons.Outlined.Info, g, it, it) {} })
                        com.junkfood.seal.ui.page.nj.NjProfileCard(false, slim = true) {}
                    }
                }
            }
        }
        rule.mainClock.autoAdvance = false
        val N = com.junkfood.seal.ui.page.nj.NjNote
        for ((m, dk) in listOf(0 to true, 0 to false, 1 to true, 2 to true)) {
            rule.runOnUiThread {
                N.forcedIndex = 4
                N.forcedFavs = if (m == 0) setOf("n:4", "n:9", "n:14") else setOf("n:2", "ramadan:0")
                N.forcedShowSaved = m == 2
                com.junkfood.seal.ui.page.nj.NjOccasion.forced = if (m == 1) com.junkfood.seal.ui.page.nj.NjOccasion.Ramadan else null
                dark.value = dk; mode.intValue = m * 10 + (if (dk) 1 else 0)
            }
            rule.mainClock.advanceTimeBy(1500)
            save("note416_${listOf("fav", "ramadan", "saved")[m]}_${if (dk) "dark" else "light"}")
        }
        N.forcedIndex = null; N.forcedFavs = null; N.forcedShowSaved = false
        com.junkfood.seal.ui.page.nj.NjOccasion.forced = null
    }
    /** 4.16.0: einfacher Modus (Entwurf „أ“) – Startseite und Einstellungen ohne Scrollen, Schrift 1,0/1,3. */
    @Test @Config(qualifiers = "ar-ldrtl-w360dp-h740dp-xxhdpi") fun easyAr() = easy("ar")
    @Test @Config(qualifiers = "de-w360dp-h740dp-xxhdpi") fun easyDe() = easy("de")

    private fun easy(lang: String) {
        val scale = androidx.compose.runtime.mutableFloatStateOf(1f)
        val dark = androidx.compose.runtime.mutableStateOf(false)
        val page = androidx.compose.runtime.mutableIntStateOf(0)
        val key = androidx.compose.runtime.mutableIntStateOf(0)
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
        com.junkfood.seal.ui.page.nj.NjMotion.forcedReduced = true
        com.junkfood.seal.ui.page.nj.NjEasy.forced = true
        com.junkfood.seal.ui.page.nj.NjEasy.on.value = true
        rule.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, scale.floatValue)) {
                androidx.compose.runtime.key(key.intValue) {
                    if (page.intValue == 0)
                        Frame(dark.value, Route.HOME, easy = true) {
                            NjHomePage(dialogViewModel = vm, onOpenDownloads = {}, bottomPadding = 100.dp, downloader = dl, hostDialogs = false)
                        }
                    else
                        Frame(dark.value, Route.NJ_SETTINGS, easy = true) {
                            androidx.compose.foundation.layout.Column(
                                Modifier.fillMaxSize().padding(horizontal = 18.dp).padding(top = 34.dp),
                                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                            ) {
                                com.junkfood.seal.ui.glass.GlassPageTitle(stringResource(R.string.nj_tab_settings))
                                com.junkfood.seal.ui.page.nj.NjEasyExit {}
                                com.junkfood.seal.ui.page.nj.NjProfileCard(false) {}
                                val g = com.junkfood.seal.ui.glass.GlassTint.Blue
                                com.junkfood.seal.ui.page.nj.NjToolPills(listOf(R.string.nj_cat_download, R.string.nj_cat_sound, R.string.nj_cat_look, R.string.nj_cat_quick, R.string.nj_cat_privacy, R.string.nj_cat_storage, R.string.nj_cat_updates, R.string.nj_cat_about)
                                    .map { com.junkfood.seal.ui.page.nj.NjSmartTile(Icons.Outlined.Info, g, it, it) {} })
                            }
                        }
                }
            }
        }
        rule.mainClock.autoAdvance = false
        for (pg in listOf(0, 1)) for (fs in listOf(1f, 1.3f)) for (dk in listOf(false, true)) {
            if (pg == 1 && dk) continue
            rule.runOnUiThread {
                com.junkfood.seal.ui.page.nj.NjGreeting.forcedName = if (lang == "ar") "نورس" else "Nawras"
                scale.floatValue = fs; dark.value = dk; page.intValue = pg; key.intValue++
            }
            rule.mainClock.advanceTimeBy(1500)
            save("easy_${lang}_${if (pg == 0) "home" else "settings"}_${(fs * 100).toInt()}_${if (dk) "dark" else "light"}")
        }
        com.junkfood.seal.ui.page.nj.NjEasy.forced = null
        com.junkfood.seal.ui.page.nj.NjEasy.on.value = false
    }

    /** 4.16.0: Wort als Bild (Entwurf „أ · ليلي ذهبي“), 1080×1920. */
    @Test @Config(qualifiers = "ar-ldrtl-w360dp-h740dp-xxhdpi") fun shareCardAr() = shareCard("ar")
    @Test @Config(qualifiers = "de-w360dp-h740dp-xxhdpi") fun shareCardDe() = shareCard("de")

    private fun shareCard(lang: String) {
        val ctx = rule.activity
        val msgs = ctx.resources.getStringArray(R.array.nj_note_msgs)
        val sign = ctx.getString(R.string.nj_note_sign)
        val dir = File(System.getProperty("user.dir"), "build/nj-shots").apply { mkdirs() }
        for (i in listOf(0, 16, 45)) {
            val bmp = com.junkfood.seal.ui.page.nj.NjNoteCard.render(ctx, msgs[i], sign)
            FileOutputStream(File(dir, "share_${lang}_$i.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
