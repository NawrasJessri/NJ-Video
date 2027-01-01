package com.junkfood.seal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.glass.GlassPageTitle
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.junkfood.seal.ui.page.nj.NjDownloadsPage
import com.junkfood.seal.ui.page.nj.NjGreeting
import com.junkfood.seal.ui.page.nj.NjHomePage
import com.junkfood.seal.ui.page.nj.NjLibrary
import com.junkfood.seal.ui.page.nj.NjLibraryPage
import com.junkfood.seal.ui.page.nj.NjMotion
import com.junkfood.seal.ui.page.nj.NjNawrasNote
import com.junkfood.seal.ui.page.nj.NjProfileCard
import com.junkfood.seal.ui.page.nj.NjSmartTile
import com.junkfood.seal.ui.page.nj.NjToolPills
import com.junkfood.seal.ui.page.nj.NjToolsPage
import com.junkfood.seal.ui.page.nj.NjTrack
import com.junkfood.seal.ui.page.nj.NjWeather
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Sichtprüfung vor jedem Release (Skill „verify“): Hauptseiten arabisch/deutsch × hell/dunkel × kleines/großes Handy.
 * Bilder und Bericht: app/build/nj-shots/verify/. Der Test schlägt fehl bei abgeschnittenem oder überlappendem Text,
 * falscher Schreibrichtung und Scrollen auf Seiten, die laut Nutzer ohne Scrollen passen sollen.
 * Höhen ohne Statusleiste (32 dp): klein = 360×640, groß = Galaxy S26 Ultra 384×832.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = NjTestApp::class, sdk = [34])
class NjVerifyShotTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private val url = "https://www.youtube.com/watch?v=Kd8xYz"

    /** Neue oder geänderte Seite? Hier ergänzen: Name, Tab der Leiste, darf scrollen (klein/groß), Inhalt. */
    private class Page(val name: String, val tab: String?, val scrollSmall: Boolean, val scrollLarge: Boolean, val body: @Composable (androidx.compose.ui.unit.Dp) -> Unit)

    private fun njPost() =
        com.junkfood.seal.ui.page.nj.NjPostMedia.Post("Instagram", "nawrasjessri", (1..5).map { com.junkfood.seal.ui.page.nj.NjPostMedia.Item("https://c/$it", "", it == 4) })

    private fun pages(ar: Boolean): List<Page> {
        val dl = NjVerifyCheck.downloader()
        val vm = DownloadDialogViewModel(dl)
        return listOf(
            Page("home", Route.HOME, false, false) { NjHomePage(vm, {}, it, downloader = dl, initialText = "", hostDialogs = false) },
            Page("homelink", Route.HOME, false, false) { NjHomePage(vm, {}, it, downloader = dl, initialText = url, hostDialogs = false) },
            Page("tools", Route.NJ_TOOLS, true, false) { NjToolsPage(bottomPadding = it, onOpenRoute = {}) },
            Page("files", Route.NJ_DOWNLOADS, true, false) { NjDownloadsPage(bottomPadding = it, onOpenHistory = {}, downloader = dl) },
            Page("music", Route.NJ_LIBRARY, true, true) { NjLibraryPage(bottomPadding = it, onOpenPlayer = { _, _ -> }) },
            // die echte Einstellungsseite braucht MMKV – aus denselben Bausteinen nachgebaut
            Page("settings", Route.NJ_SETTINGS, true, false) {
                Column(Modifier.fillMaxSize().padding(horizontal = 18.dp).padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassPageTitle(stringResource(R.string.nj_tab_settings))
                    NjNawrasNote(showUpdate = false)
                    NjToolPills(
                        listOf(R.string.nj_cat_download, R.string.nj_cat_sound, R.string.nj_cat_look, R.string.nj_cat_quick, R.string.nj_cat_privacy, R.string.nj_cat_storage, R.string.nj_cat_updates, R.string.nj_cat_about)
                            .map { t -> NjSmartTile(Icons.Outlined.Info, GlassTint.Blue, t, t) {} }
                    )
                    NjProfileCard(false, slim = true) {}
                }
            },
            // 4.23.0: „إعلان من نورس“ (Bild ist im Test nicht ladbar → ohne Bild)
            Page("announce", null, false, false) {
                val a = com.junkfood.seal.ui.page.nj.NjAnnounce.parse(
                    // Ankündigung kann live „off“ sein – die Gestaltung wird trotzdem geprüft
                    java.io.File(System.getProperty("user.dir"), "../ann.json").readText()
                        .replace(Regex("\"status\"\\s*:\\s*\"off\""), "\"status\": \"all\""),
                    if (ar) "ar" else "de", "2026-12-26", "", true,
                )!!.copy(image = "")
                Box(Modifier.fillMaxSize().background(Color(0xFF2A3446)), contentAlignment = androidx.compose.ui.Alignment.BottomCenter) {
                    com.junkfood.seal.ui.page.nj.NjAnnounceContent(a) {}
                }
            },
            // 4.28.0: Bilder eines Beitrags auswählen
            Page("postpick", null, true, true) {
                com.junkfood.seal.ui.page.nj.NjPostPickScreen("", {}, preview = njPost(), previewPicked = setOf(0, 1, 3))
            },
            Page("postdone", null, false, false) {
                com.junkfood.seal.ui.page.nj.NjPostPickScreen("", {}, preview = njPost(),
                    previewSaving = com.junkfood.seal.ui.page.nj.NjPostMedia.Saving(3, 1, 4, true, listOf("content://1", "content://2", "/v/1.mp4")))
            },
            Page("sharepost", null, false, false) {
                Box(Modifier.fillMaxSize().background(Color(0xFFDDE1E8))) {
                    NjShareSheetUi(
                        info = NjShareInfo("instagram.com", "instagram.com", null, "720p"),
                        startInstant = false, last = "video", showPin = false, onPick = {}, onAdvanced = {}, onDismiss = {}, frozen = true, onPhotos = {},
                    )
                }
            },
            Page("share", null, false, false) {
                Box(Modifier.fillMaxSize().background(Color(0xFFDDE1E8))) {
                    NjShareSheetUi(
                        info = NjShareInfo(if (ar) "رحلة إلى حلب القديمة" else "Reise nach Aleppo", "youtube.com", null, "1080p"),
                        startInstant = false, last = "video", showPin = true, onPick = {}, onAdvanced = {}, onDismiss = {}, frozen = true,
                    )
                }
            },
        )
    }

    private fun verify(lang: String, small: Boolean) {
        val ar = lang == "ar"
        NjMotion.forcedReduced = true
        NjGreeting.forcedName = if (ar) "نورس" else "Nawras"
        NjWeather.forced = NjVerifyCheck.weather(ar)
        NjLibrary.setForTest((1..7).map { NjTrack("/m$it.mp3", "Lied $it", "") })
        val list = pages(ar)
        val step = mutableIntStateOf(0)
        rule.setContent {
            key(step.intValue) {
                val p = list[step.intValue / 2]
                NjVerifyCheck.Frame(dark = step.intValue % 2 == 1, tab = p.tab) { p.body(it) }
            }
        }
        rule.mainClock.autoAdvance = false
        val size = if (small) "small" else "large"
        val report = mutableListOf<String>()
        val errors = mutableListOf<String>()
        for (i in 0 until list.size * 2) {
            val p = list[i / 2]
            rule.runOnUiThread { step.intValue = i }
            NjVerifyCheck.settle(rule)
            val name = "${lang}_${size}_${p.name}_${if (i % 2 == 1) "dark" else "light"}"
            NjVerifyCheck.save(rule, "verify", name)
            val r = NjVerifyCheck.check(rule, ar, allowed = listOf(url, "Lied "))
            val problems = r.problems + if (r.scrollDp > 0 && !(if (small) p.scrollSmall else p.scrollLarge)) listOf("SCROLLT ${r.scrollDp} dp") else emptyList()
            report += "$name  scroll=${r.scrollDp}dp" + problems.joinToString("") { "\n    ✗ $it" } + r.small.distinct().joinToString("") { "\n    · Tippfläche $it" }
            errors += problems.map { "$name: $it" }
        }
        File(NjVerifyCheck.dir("verify"), "report_${lang}_$size.txt").writeText(report.joinToString("\n"))
        assertTrue("Sichtprüfung:\n" + errors.joinToString("\n"), errors.isEmpty())
    }

    @Test @Config(qualifiers = "ar-ldrtl-w360dp-h608dp-xxhdpi") fun arabicSmall() = verify("ar", true)
    @Test @Config(qualifiers = "ar-ldrtl-w384dp-h800dp-xxhdpi") fun arabicLarge() = verify("ar", false)
    @Test @Config(qualifiers = "de-w360dp-h608dp-xxhdpi") fun germanSmall() = verify("de", true)
    @Test @Config(qualifiers = "de-w384dp-h800dp-xxhdpi") fun germanLarge() = verify("de", false)
}
