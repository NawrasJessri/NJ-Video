package com.junkfood.seal

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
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
@Config(application = NjTestApp::class, sdk = [34], qualifiers = "w400dp-h860dp-xxhdpi")
class NjScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private class SampleDownloader(map: Map<Task, Task.State>) : DownloaderV2 {
        private val m = mutableStateMapOf<Task, Task.State>().apply { putAll(map) }

        override fun getTaskStateMap(): SnapshotStateMap<Task, Task.State> = m

        override fun cancel(task: Task) = true

        override fun restart(task: Task) {}

        override fun enqueue(task: Task) {}

        override fun enqueue(task: Task, state: Task.State) {}

        override fun remove(task: Task) = true
    }

    private fun sample(): SampleDownloader {
        val base = DownloadUtil.DownloadPreferences.EMPTY
        fun t(url: String, audio: Boolean, q: NjQuality = NjQuality.Q720) =
            Task(
                url = url,
                preferences = base.copy(extractAudio = audio, videoResolution = q.code),
            )
        fun vs(title: String) = Task.ViewState(title = title, uploader = "YouTube")
        return SampleDownloader(
            mapOf(
                t("https://youtu.be/a", false) to
                    Task.State(
                        Task.DownloadState.Running(taskId = "a", progress = .65f, progressText = "4.2 MiB/s"),
                        null,
                        vs("Deutsch A2 – Trennbare Verben"),
                    ),
                t("https://youtu.be/b", true) to
                    Task.State(Task.DownloadState.Canceled(Task.RestartableAction.Download, .3f), null, vs("Morgenrezitation")),
                t("https://youtu.be/c", false, NjQuality.Q1080) to
                    Task.State(Task.DownloadState.Completed("/x.mp4"), null, vs("Ausflug Koblenz")),
            )
        )
    }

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
                                GlassNavItem(Route.NJ_DOWNLOADS, stringResource(R.string.nj_tab_downloads), Icons.Outlined.Download),
                                GlassNavItem(Route.NJ_STATUS, stringResource(R.string.nj_tab_status), Icons.Outlined.ChatBubbleOutline),
                                GlassNavItem(Route.NJ_LIBRARY, stringResource(R.string.nj_tab_library), Icons.AutoMirrored.Outlined.LibraryBooks),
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

    private fun shots(prefix: String) {
        val page = androidx.compose.runtime.mutableIntStateOf(0)
        val dark = androidx.compose.runtime.mutableStateOf(false)
        val home = sample()
        val vm = DownloadDialogViewModel(home)
        val list = sample()
        rule.setContent {
            Box(Modifier.fillMaxSize()) {
                when (page.intValue) {
                    0 -> Frame(dark.value, Route.HOME) {
                        NjHomePage(
                            dialogViewModel = vm,
                            onOpenDownloads = {},
                            bottomPadding = 100.dp,
                            downloader = home,
                            initialText = "https://www.youtube.com/watch?v=Kd8xYz",
                            hostDialogs = false,
                        )
                    }
                    1 -> Frame(dark.value, Route.NJ_DOWNLOADS) {
                        NjDownloadsPage(bottomPadding = 100.dp, onOpenHistory = {}, downloader = list)
                    }
                    2 -> Frame(dark.value, Route.NJ_STATUS) {
                        com.junkfood.seal.ui.page.nj.NjStatusPage(bottomPadding = 100.dp)
                    }
                    3 -> CompositionLocalProvider(
                        LocalDarkTheme provides
                            DarkThemePreference(if (dark.value) DarkThemePreference.ON else DarkThemePreference.OFF)
                    ) {
                        SealTheme(darkTheme = dark.value) { com.junkfood.seal.ui.page.nj.NjConsentScreen(onAccept = {}) }
                    }
                    4 -> CompositionLocalProvider(
                        LocalDarkTheme provides
                            DarkThemePreference(if (dark.value) DarkThemePreference.ON else DarkThemePreference.OFF)
                    ) {
                        SealTheme(darkTheme = dark.value) { com.junkfood.seal.ui.page.nj.NjWhatsNewDialog(version = "2.7.1", onTry = {}, onDismiss = {}) }
                    }
                    5 -> Frame(dark.value, Route.NJ_LIBRARY) {
                        com.junkfood.seal.ui.page.nj.NjLibraryPage(
                            bottomPadding = 100.dp,
                            onOpenFavorites = {},
                            history = listOf(
                                com.junkfood.seal.database.objects.DownloadedVideoInfo(4, "قصة الأرنب الصغير", "", "", "", "/x/s.mp3"),
                                com.junkfood.seal.database.objects.DownloadedVideoInfo(3, "أنشودة الصباح", "", "", "", "/x/n.mp3"),
                                com.junkfood.seal.database.objects.DownloadedVideoInfo(2, "Deutsch A2 – Trennbare Verben", "", "", "", "/x/l.m4a"),
                                com.junkfood.seal.database.objects.DownloadedVideoInfo(1, "سورة الكهف", "", "", "", "/x/q.mp3"),
                            ),
                        )
                    }
                    6 -> Frame(dark.value, Route.NJ_SETTINGS) {
                        com.junkfood.seal.ui.page.nj.NjPcLinkPage(onBack = {})
                    }
                    else -> {}
                }
            }
        }
        rule.mainClock.autoAdvance = false
        for (d in listOf(false, true)) {
            val mode = if (d) "dark" else "light"
            for ((i, name) in listOf("home", "downloads", "status", "consent", "whatsnew", "library", "pclink").withIndex()) {
                rule.runOnUiThread {
                    dark.value = d
                    page.intValue = i
                }
                rule.mainClock.advanceTimeBy(1500)
                save("${prefix}_${name}_$mode")
            }
        }
    }

    @Test @Config(qualifiers = "+ar-ldrtl") fun arabic() = shots("ar")

    @Test @Config(qualifiers = "+de") fun german() = shots("de")

}

class NjTestApp : Application() {
    init {
        if (org.koin.core.context.GlobalContext.getOrNull() == null)
            org.koin.core.context.startKoin {
                modules(
                    org.koin.dsl.module {
                        single<DownloaderV2> { com.junkfood.seal.download.FakeDownloaderV2 }
                    }
                )
            }
    }
}

/** Zeigt in Screenshots „NJ Video“ statt des Debug-Namens. */
@Suppress("DEPRECATION")
private class ReleaseNameContext(base: android.content.Context) : android.content.ContextWrapper(base) {
    private val res =
        object : android.content.res.Resources(base.resources.assets, base.resources.displayMetrics, base.resources.configuration) {
            override fun getString(id: Int): String =
                if (id == R.string.app_name) "NJ Video" else super.getString(id)

            override fun getText(id: Int): CharSequence =
                if (id == R.string.app_name) "NJ Video" else super.getText(id)
        }

    override fun getResources(): android.content.res.Resources = res
}
