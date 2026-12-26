package com.junkfood.seal

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.HomeRepairService
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.ui.common.LocalDarkTheme
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.glass.GlassBackground
import com.junkfood.seal.ui.glass.GlassBottomBar
import com.junkfood.seal.ui.glass.GlassNavItem
import com.junkfood.seal.ui.page.nj.NjWeather
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.util.DarkThemePreference
import java.io.File
import java.io.FileOutputStream

/** Gemeinsame Bausteine der Sichtprüfung (Skill „verify“): Rahmen wie in AppEntry, Bilder, automatische Prüfungen. */
internal object NjVerifyCheck {
    /** Gestennavigation eines echten Handys – die Testumgebung kennt keine Systemleisten. */
    val NAV = 24.dp

    fun downloader(map: Map<Task, Task.State> = emptyMap()) =
        object : DownloaderV2 {
            private val m = mutableStateMapOf<Task, Task.State>().apply { putAll(map) }
            override fun getTaskStateMap() = m
            override fun cancel(task: Task) = true
            override fun restart(task: Task) {}
            override fun enqueue(task: Task) {}
            override fun enqueue(task: Task, state: Task.State) {}
            override fun remove(task: Task) = true
        }

    fun weather(ar: Boolean) =
        NjWeather.Wx(
            temp = 5, code = 61, day = true, max = 10, min = 3, city = if (ar) "كوبلنز" else "Koblenz", time = 0L,
            hours = listOf(15 to 9, 16 to 8, 17 to 7, 18 to 6, 19 to 5).map { (h, t) -> NjWeather.Hour(h, t, if (h >= 17) 3 else 61, h < 17) },
        )

    /** Rahmen mit unterer Leiste; [content] bekommt denselben unteren Abstand wie in AppEntry (Leistenhöhe + 20 dp, mind. 100). */
    @Composable
    fun Frame(dark: Boolean, tab: String?, scale: Float = 1f, content: @Composable (Dp) -> Unit) {
        val base = LocalContext.current
        val ctx = remember(base) { ReleaseNameContext(base) }
        val d = LocalDensity.current
        CompositionLocalProvider(
            LocalContext provides ctx,
            LocalDensity provides Density(d.density, scale),
            LocalDarkTheme provides DarkThemePreference(if (dark) DarkThemePreference.ON else DarkThemePreference.OFF),
        ) {
            SealTheme(darkTheme = dark) {
                GlassBackground {
                    var bar by remember { mutableIntStateOf(0) }
                    content(maxOf(100.dp, with(LocalDensity.current) { bar.toDp() } + 20.dp))
                    if (tab != null)
                        Box(Modifier.align(Alignment.BottomCenter).onSizeChanged { bar = it.height }.padding(bottom = NAV)) {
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
                                onSelect = {},
                            )
                        }
                }
            }
        }
    }

    fun save(rule: AndroidComposeTestRule<*, out ComponentActivity>, folder: String, name: String) {
        val view = rule.activity.window.decorView
        rule.runOnUiThread {
            view.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(view.width, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(view.height, android.view.View.MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, view.width, view.height)
        }
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        FileOutputStream(File(dir(folder), "$name.jpg")).use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        bmp.recycle()
    }

    /** Wie auf dem Gerät: nach jedem Bild wird neu gemessen – sonst bleiben NjAutoText und Verdichtung auf halbem Weg stehen. */
    fun settle(rule: AndroidComposeTestRule<*, out ComponentActivity>) {
        repeat(45) { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
        rule.mainClock.advanceTimeBy(1200)
        repeat(4) { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
    }

    fun dir(folder: String) = File(System.getProperty("user.dir"), "build/nj-shots/$folder").apply { mkdirs() }

    class Result(val problems: List<String>, val scrollDp: Int, val small: List<String>)

    /**
     * Prüft die aktuelle Seite: abgeschnittener Text, überlappende Texte, Schreibrichtung, Scrollen, kleine Tippflächen.
     * [allowed]: Inhalte des Nutzers (Titel, Links), die mit „…“ enden dürfen.
     */
    fun check(rule: AndroidComposeTestRule<*, out ComponentActivity>, rtl: Boolean, allowed: List<String> = emptyList()): Result {
        val density = rule.density.density
        fun all(m: SemanticsMatcher) = rule.onAllNodes(m, useUnmergedTree = true).fetchSemanticsNodes()
        val problems = linkedSetOf<String>()
        val scroll =
            all(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
                .maxOfOrNull { it.config[SemanticsProperties.VerticalScrollAxisRange].maxValue() } ?: 0f
        val texts = mutableListOf<Triple<SemanticsNode, String, Rect>>()
        for (n in all(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult))) {
            val out = mutableListOf<TextLayoutResult>()
            runCatching { n.config[SemanticsActions.GetTextLayoutResult].action?.invoke(out) }
            val r = out.firstOrNull() ?: continue
            val text = r.layoutInput.text.text.replace("\n", " ")
            if (text.isBlank()) continue
            val editable = n.config.getOrNull(SemanticsActions.SetText) != null
            if (!editable && allowed.none { text.contains(it) }) {
                val last = r.lineCount - 1
                val why = buildList {
                    if ((0..last).any { r.isLineEllipsized(it) }) add("…")
                    if (r.getLineEnd(last, visibleEnd = true) < text.trimEnd().length) add("fehlt")
                    if (r.didOverflowHeight) add("Höhe")
                }
                if (why.isNotEmpty()) problems += "ABGESCHNITTEN [${why.joinToString(",")}] $text"
            }
            if (!editable) texts += Triple(n, text, n.boundsInRoot)
            if (rtl != (n.layoutInfo.layoutDirection == LayoutDirection.Rtl)) problems += "RICHTUNG $text"
        }
        // Überlappung: sichtbare Texte dürfen sich nicht überdecken (bei scrollbaren Seiten liegt Inhalt absichtlich unter der Leiste)
        val home = rule.activity.getString(R.string.nj_tab_home)
        val settings = rule.activity.getString(R.string.nj_tab_settings)
        val barTop = texts.filter { it.second == home }.maxOfOrNull { it.third.top }
        for (i in texts.indices) for (j in i + 1 until texts.size) {
            val (_, ta, a) = texts[i]
            val (_, tb, b) = texts[j]
            if (a.isEmpty || b.isEmpty) continue
            if (scroll > 0 && barTop != null && maxOf(a.bottom, b.bottom) > barTop) continue
            val x = a.intersect(b)
            if (x.width > 4 * density && x.height > 4 * density) problems += "ÜBERLAPPT „$ta“ ↔ „$tb“"
        }
        // Leiste: „Start“ steht im Arabischen rechts, sonst links
        val h = texts.lastOrNull { it.second == home && it.third.top == barTop }
        val s = texts.lastOrNull { it.second == settings && it.third.top > (rule.activity.window.decorView.height / 2) }
        if (h != null && s != null && rtl != (h.third.left > s.third.left)) problems += "RICHTUNG untere Leiste"
        val small =
            all(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))
                .filter { !it.boundsInRoot.isEmpty }
                .mapNotNull { n ->
                    val hDp = (n.size.height / density).toInt()
                    if (hDp >= 48) null
                    else "$hDp dp: " + (label(n) ?: "?")
                }
        return Result(problems.toList(), (scroll / density).toInt(), small)
    }

    private fun label(n: SemanticsNode): String? =
        n.config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text
            ?: n.config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull()
            ?: n.children.firstNotNullOfOrNull { label(it) }
}
