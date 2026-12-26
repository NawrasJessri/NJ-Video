package com.junkfood.seal

import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.junkfood.seal.download.Task
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.junkfood.seal.ui.page.nj.NjDaySong
import com.junkfood.seal.ui.page.nj.NjGreeting
import com.junkfood.seal.ui.page.nj.NjHomeFit
import com.junkfood.seal.ui.page.nj.NjHomePage
import com.junkfood.seal.ui.page.nj.NjMotion
import com.junkfood.seal.ui.page.nj.NjTrack
import com.junkfood.seal.ui.page.nj.NjWeather
import com.junkfood.seal.util.DownloadUtil
import java.io.File
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Startseite ohne Scrollen: heutiger Stand („now“) und Entwürfe a/b/c auf S26 Ultra, kleinem Handy und großer Anzeige. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = NjTestApp::class, sdk = [34])
class NjHomeFitShotTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @After fun reset() { NjHomeFit.forced = null; NjDaySong.forced = null }

    private class Case(val mode: String, val state: String, val scale: Float)

    private fun run(lang: String, size: String) {
        val ar = lang == "ar"
        NjMotion.forcedReduced = true
        NjGreeting.forcedName = if (ar) "نورس" else "Nawras"
        NjWeather.forced = NjVerifyCheck.weather(ar)
        val idle = NjVerifyCheck.downloader()
        val busy = NjVerifyCheck.downloader(mapOf(
            Task(url = "https://youtu.be/a", preferences = DownloadUtil.DownloadPreferences.EMPTY) to
                Task.State(Task.DownloadState.Running(taskId = "a", progress = .65f, progressText = "4.2 MiB/s"), null, Task.ViewState(title = "Deutsch A2", uploader = "YouTube"))
        ))
        val vm = DownloadDialogViewModel(idle)
        val cases = listOf("", "a", "b", "c").flatMap { m -> listOf("empty", "song", "busy", "link").flatMap { s -> listOf(1f, 1.3f).map { Case(m, s, it) } } }
        val step = mutableIntStateOf(0)
        rule.setContent {
            key(step.intValue) {
                val k = cases[step.intValue]
                NjVerifyCheck.Frame(dark = k.scale > 1f, tab = Route.HOME, scale = k.scale) {
                    NjHomePage(vm, {}, it, downloader = if (k.state == "busy") busy else idle,
                        initialText = if (k.state == "link") "https://www.youtube.com/watch?v=Kd8xYz" else "", hostDialogs = false)
                }
            }
        }
        rule.mainClock.autoAdvance = false
        val lines = mutableListOf<String>()
        val errors = mutableListOf<String>()
        cases.forEachIndexed { i, k ->
            rule.runOnUiThread {
                NjHomeFit.forced = k.mode.ifEmpty { null }
                NjDaySong.forced = if (k.state == "song") NjTrack("/m.mp3", "Nassam Alayna El Hawa", "Fairuz") else null
                step.intValue = if (i == 0) cases.size - 1 else 0
            }
            rule.mainClock.advanceTimeByFrame()
            rule.runOnUiThread { step.intValue = i }
            NjVerifyCheck.settle(rule)
            val name = "${k.mode.ifEmpty { "now" }}_${k.state}_${size}_${lang}_${(k.scale * 10).toInt()}"
            NjVerifyCheck.save(rule, "homefit", name)
            val r = NjVerifyCheck.check(rule, ar, allowed = listOf("youtube.com/watch", "Nassam"))
            lines += listOf(name, r.scrollDp, r.problems.joinToString(" | "), r.small.distinct().joinToString(" | ")).joinToString("\t")
            if (k.mode.isNotEmpty()) {
                // Ziel des Nutzers: ohne Scrollen auf S26 Ultra und kleinem Handy. Große Schrift (1,3) auf kleinem Handy steht nur im Bericht.
                if (r.scrollDp > 0 && (k.scale == 1f || size == "s26u")) errors += "$name: SCROLLT ${r.scrollDp} dp"
                errors += r.problems.map { "$name: $it" }
            }
        }
        File(NjVerifyCheck.dir("homefit"), "report_${lang}_$size.tsv").writeText(lines.joinToString("\n") + "\n")
        assertTrue("Startseite:\n" + errors.joinToString("\n"), errors.isEmpty())
    }

    // Höhen ohne Statusleiste (32 dp)
    @Test @Config(qualifiers = "ar-ldrtl-w384dp-h800dp-xxhdpi") fun s26Ar() = run("ar", "s26u")
    @Test @Config(qualifiers = "de-w384dp-h800dp-xxhdpi") fun s26De() = run("de", "s26u")
    @Test @Config(qualifiers = "ar-ldrtl-w360dp-h608dp-xxhdpi") fun smallAr() = run("ar", "small")
    @Test @Config(qualifiers = "de-w360dp-h608dp-xxhdpi") fun smallDe() = run("de", "small")
    // S26 Ultra mit großer Anzeigegröße (so prüft der Nutzer)
    @Test @Config(qualifiers = "ar-ldrtl-w330dp-h682dp-xxhdpi") fun zoomAr() = run("ar", "zoom")
    @Test @Config(qualifiers = "de-w330dp-h682dp-xxhdpi") fun zoomDe() = run("de", "zoom")
}
