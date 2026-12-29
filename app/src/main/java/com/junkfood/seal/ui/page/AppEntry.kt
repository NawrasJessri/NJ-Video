package com.junkfood.seal.ui.page

import android.webkit.CookieManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import dev.chrisbanes.haze.hazeSource
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navigation
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.HomeRepairService
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarOutline
import com.junkfood.seal.App
import com.junkfood.seal.ui.glass.GlassBackground
import com.junkfood.seal.ui.glass.blockTouches
import com.junkfood.seal.ui.glass.GlassBottomBar
import com.junkfood.seal.ui.glass.GlassNavItem
import com.junkfood.seal.ui.page.nj.NjBus
import com.junkfood.seal.ui.page.nj.NjDownloadsPage
import com.junkfood.seal.ui.page.nj.NjFavoritesPage
import com.junkfood.seal.ui.page.nj.NjHomePage
import com.junkfood.seal.ui.page.nj.NjAboutPage
import com.junkfood.seal.ui.page.nj.NjKids
import com.junkfood.seal.ui.page.nj.NjDisclaimer
import com.junkfood.seal.ui.page.nj.NjWhatsNew
import androidx.compose.foundation.verticalScroll
import com.junkfood.seal.ui.page.nj.NjKidsPage
import com.junkfood.seal.ui.page.nj.NjKidsTimeUp
import com.junkfood.seal.ui.page.nj.NjLock
import com.junkfood.seal.ui.page.nj.NjLockScreen
import com.junkfood.seal.ui.page.nj.NjStoragePage
import com.junkfood.seal.ui.page.nj.njCheckForUpdate
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.remember
import com.junkfood.seal.ui.page.nj.NjHistoryPage
import com.junkfood.seal.ui.page.nj.NjPlayerPage
import com.junkfood.seal.ui.page.nj.NjSettingsPage
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.common.LocalWindowWidthState
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.common.animatedComposable
import com.junkfood.seal.ui.common.animatedComposableZoom
import com.junkfood.seal.ui.common.animatedComposableVariant
import com.junkfood.seal.ui.common.arg
import com.junkfood.seal.ui.common.id
import com.junkfood.seal.ui.common.slideInVerticallyComposable
import com.junkfood.seal.ui.page.command.TaskListPage
import com.junkfood.seal.ui.page.command.TaskLogPage
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.junkfood.seal.ui.page.downloadv2.DownloadPageV2
import com.junkfood.seal.ui.page.settings.SettingsPage
import com.junkfood.seal.ui.page.settings.about.AboutPage
import com.junkfood.seal.ui.page.settings.about.CreditsPage
import com.junkfood.seal.ui.page.settings.about.SponsorsPage
import com.junkfood.seal.ui.page.settings.about.UpdatePage
import com.junkfood.seal.ui.page.settings.appearance.AppearancePreferences
import com.junkfood.seal.ui.page.settings.appearance.DarkThemePreferences
import com.junkfood.seal.ui.page.settings.appearance.LanguagePage
import com.junkfood.seal.ui.page.settings.command.TemplateEditPage
import com.junkfood.seal.ui.page.settings.command.TemplateListPage
import com.junkfood.seal.ui.page.settings.directory.DownloadDirectoryPreferences
import com.junkfood.seal.ui.page.settings.format.DownloadFormatPreferences
import com.junkfood.seal.ui.page.settings.format.SubtitlePreference
import com.junkfood.seal.ui.page.settings.general.GeneralDownloadPreferences
import com.junkfood.seal.ui.page.settings.interaction.InteractionPreferencePage
import com.junkfood.seal.ui.page.settings.network.CookieProfilePage
import com.junkfood.seal.ui.page.settings.network.CookiesViewModel
import com.junkfood.seal.ui.page.settings.network.NetworkPreferences
import com.junkfood.seal.ui.page.settings.network.WebViewPage
import com.junkfood.seal.ui.page.settings.troubleshooting.TroubleShootingPage
import com.junkfood.seal.ui.page.videolist.VideoListPage
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

private const val TAG = "HomeEntry"

private val TopDestinations =
    listOf(Route.HOME, Route.NJ_DOWNLOADS, Route.NJ_TOOLS, Route.NJ_LIBRARY, Route.NJ_SETTINGS)

@Composable
fun AppEntry(dialogViewModel: DownloadDialogViewModel) {

    val navController = rememberNavController()
    val context = LocalContext.current
    val sheetState by dialogViewModel.sheetStateFlow.collectAsStateWithLifecycle()
    val cookiesViewModel: CookiesViewModel = koinViewModel()


    val onNavigateBack: () -> Unit = {
        with(navController) {
            if (currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) {
                popBackStack()
            }
        }
    }

    val sheetValue by dialogViewModel.sheetValueFlow.collectAsStateWithLifecycle()
    if (
        sheetState is DownloadDialogViewModel.SheetState.Configure &&
            sheetValue == DownloadDialogViewModel.SheetValue.Expanded
    ) {
        if (navController.currentDestination?.route != Route.HOME) {
            navController.popBackStack(route = Route.HOME, inclusive = false, saveState = true)
        }
    }

    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    var currentTopDestination by rememberSaveable { mutableStateOf(currentRoute) }

    LaunchedEffect(currentRoute) {
        if (currentRoute in TopDestinations) {
            currentTopDestination = currentRoute
        }
    }

    val sharedUrl by NjBus.sharedUrl.collectAsStateWithLifecycle()
    LaunchedEffect(sharedUrl) {
        if (sharedUrl != null && navController.currentDestination?.route != Route.HOME) {
            navController.navigate(Route.HOME) {
                launchSingleTop = true
                popUpTo(Route.HOME)
            }
        }
    }

    val navItems =
        listOf(
            GlassNavItem(Route.HOME, stringResource(R.string.nj_tab_home), Icons.Outlined.Home),
            GlassNavItem(
                Route.NJ_DOWNLOADS,
                stringResource(R.string.nj_tab_myfiles),
                Icons.Outlined.Folder,
            ),
            GlassNavItem(
                Route.NJ_TOOLS,
                stringResource(R.string.nj_tab_tools),
                Icons.Outlined.HomeRepairService,
            ),
            GlassNavItem(
                Route.NJ_LIBRARY,
                stringResource(R.string.nj_tile_music),
                Icons.Outlined.Headphones,
            ),
            GlassNavItem(
                Route.NJ_SETTINGS,
                stringResource(R.string.nj_tab_settings),
                Icons.Outlined.Settings,
            ),
        )
    // 4.16.0: einfacher Modus – nur Start · ملفاتي · Einstellungen, größer
    val easyMode by com.junkfood.seal.ui.page.nj.NjEasy.on.collectAsStateWithLifecycle()
    val barItems = if (easyMode) navItems.filter { it.route in listOf(Route.HOME, Route.NJ_DOWNLOADS, Route.NJ_SETTINGS) } else navItems
    val showBar = currentRoute == null || navItems.any { it.route == currentRoute }
    val musicNow by com.junkfood.seal.ui.page.nj.NjMusic.now.collectAsStateWithLifecycle()
    val showMini = showBar && musicNow != null
    // 4.5.2: Abstand nach der echten Höhe der schwebenden Leiste (inkl. Navigationsleiste des Systems,
    // großer Schrift und Mini-Player) – vorher fest 100 dp, letzte Zeilen lagen unter der Leiste.
    val barDensity = androidx.compose.ui.platform.LocalDensity.current
    var barHeightPx by remember { mutableStateOf(0) }
    val measuredBar = with(barDensity) { barHeightPx.toDp() }
    val barPadding = maxOf(if (showMini) 166.dp else 100.dp, measuredBar + 20.dp)

    val navigateTab: (String) -> Unit = { route ->
        if (currentRoute != route) {
            navController.navigate(route) {
                launchSingleTop = true
                popUpTo(route = Route.HOME)
            }
        }
    }

    val scope = rememberCoroutineScope()
    val openStatus by NjBus.openStatus.collectAsStateWithLifecycle()
    LaunchedEffect(openStatus) {
        if (openStatus) {
            navController.navigate(Route.NJ_STATUS) { launchSingleTop = true }
            NjBus.openStatus.value = false
        }
    }
    val openDownloads by NjBus.openDownloads.collectAsStateWithLifecycle()
    LaunchedEffect(openDownloads) {
        if (openDownloads) {
            navigateTab(Route.NJ_DOWNLOADS)
            NjBus.openDownloads.value = false
        }
    }
    LaunchedEffect(Unit) { com.junkfood.seal.ui.page.nj.NjStatusAuto.schedule(context) }
    val openPlayer: (String, String) -> Unit = { path, title ->
        NjBus.playerItem.value = path to title
        navController.navigate(Route.NJ_PLAYER) { launchSingleTop = true }
    }
    // 3.6.0 Musik: Verbindung zum Dienst (zeigt den Mini-Player beim Weiterhören)
    LaunchedEffect(Unit) { com.junkfood.seal.ui.page.nj.NjMusic.with(context) }
    // 4.25.0: Player auch von Startseite, Blatt „نزّلته من قبل“ und Benachrichtigung öffnen
    val playRequest by NjBus.playRequest.collectAsStateWithLifecycle()
    LaunchedEffect(playRequest) {
        if (playRequest > NjBus.playHandled) {
            NjBus.playHandled = playRequest
            if (navController.currentDestination?.route != Route.NJ_PLAYER)
                navController.navigate(Route.NJ_PLAYER) { launchSingleTop = true }
        }
    }
    val openMusic by NjBus.openMusic.collectAsStateWithLifecycle()
    LaunchedEffect(openMusic) {
        if (openMusic) {
            NjBus.openMusic.value = false
            com.junkfood.seal.ui.page.nj.NjMusic.with(context) { c ->
                c.currentMediaItem?.let { openPlayer(it.mediaId, it.mediaMetadata.title?.toString().orEmpty()) }
            }
        }
    }

    val hazeState = remember { dev.chrisbanes.haze.HazeState() }
    GlassBackground {
      androidx.compose.runtime.CompositionLocalProvider(com.junkfood.seal.ui.page.nj.LocalNjHaze provides hazeState) {
      // 4.25.0: gemeinsame Übergänge (Vorschaubild → Player) + Quelle für den echten Glas-Weichzeichner
      @OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
      androidx.compose.animation.SharedTransitionLayout(Modifier.align(Alignment.Center).fillMaxSize().then(Modifier.hazeSource(hazeState))) {
      androidx.compose.runtime.CompositionLocalProvider(com.junkfood.seal.ui.page.nj.LocalNjShared provides this) {
        NavHost(
            modifier = Modifier.fillMaxSize(),
            navController = navController,
            startDestination = Route.HOME,
        ) {
            animatedComposable(Route.HOME) {
                NjHomePage(
                    dialogViewModel = dialogViewModel,
                    onOpenDownloads = { navigateTab(Route.NJ_DOWNLOADS) },
                    bottomPadding = barPadding,
                    onOpenRoute = { navController.navigate(it) { launchSingleTop = true } },
                )
            }
            animatedComposable(Route.NJ_DOWNLOADS) {
                NjDownloadsPage(
                    bottomPadding = barPadding,
                    onOpenHistory = { navController.navigate(Route.NJ_HISTORY) },
                    onOpenFavorites = { navController.navigate(Route.NJ_FAVORITES) { launchSingleTop = true } },
                    onPlay = openPlayer,
                    onOpenTrash = { navController.navigate(Route.NJ_TRASH) { launchSingleTop = true } },
                    onGoHome = { navigateTab(Route.HOME) },
                )
            }
            animatedComposable(Route.NJ_TRASH) { com.junkfood.seal.ui.page.nj.NjTrashPage(onBack = onNavigateBack) }
            animatedComposable(Route.NJ_STATUS) {
                com.junkfood.seal.ui.page.nj.NjStatusPage(bottomPadding = 24.dp, onBack = onNavigateBack)
            }
            animatedComposable(Route.NJ_TOOLS) {
                com.junkfood.seal.ui.page.nj.NjToolsPage(bottomPadding = barPadding, onOpenRoute = { navController.navigate(it) { launchSingleTop = true } })
            }
            animatedComposable(Route.NJ_LIBRARY) {
                com.junkfood.seal.ui.page.nj.NjLibraryPage(bottomPadding = barPadding, onOpenPlayer = openPlayer)
            }
            animatedComposable(Route.NJ_VAULT) { com.junkfood.seal.ui.page.nj.NjVaultPage(onBack = onNavigateBack) }
            animatedComposable(Route.NJ_CLEAN) { com.junkfood.seal.ui.page.nj.NjCleanPage(onBack = onNavigateBack) }
            animatedComposable(Route.NJ_FAVORITES) {
                NjFavoritesPage(
                    bottomPadding = 24.dp,
                    onPlay = { openPlayer(it.videoPath, it.videoTitle) },
                    onBack = onNavigateBack,
                )
            }
            animatedComposable(Route.NJ_STORAGE) {
                NjStoragePage(
                    onBack = onNavigateBack,
                    onPlay = { openPlayer(it.videoPath, it.videoTitle) },
                )
            }
            animatedComposable(Route.NJ_ABOUT) {
                NjAboutPage(
                    onBack = onNavigateBack,
                    onCheckUpdate = { njCheckForUpdate(context, scope) },
                    onOpenLicenses = { navController.navigate(Route.ABOUT) },
                )
            }
            animatedComposable(Route.NJ_SETTINGS) {
                NjSettingsPage(
                    bottomPadding = barPadding,
                    onOpenAllSettings = { navController.navigate(Route.SETTINGS_PAGE) },
                    onOpenAbout = { navController.navigate(Route.NJ_ABOUT) },
                    onOpenStorage = { navController.navigate(Route.NJ_STORAGE) },
                    onOpenVault = { navController.navigate(Route.NJ_VAULT) },
                    onOpenClean = { navController.navigate(Route.NJ_CLEAN) },
                    onOpenRoute = { navController.navigate(it) },
                )
            }
            animatedComposable(Route.NJ_HISTORY) {
                NjHistoryPage(
                    onBack = onNavigateBack,
                    onPlay = { openPlayer(it.videoPath, it.videoTitle) },
                    onOpenClassic = { navController.navigate(Route.DOWNLOADS) },
                )
            }
            animatedComposableZoom(Route.NJ_PLAYER) {
                val item by NjBus.playerItem.collectAsStateWithLifecycle()
                item?.let { (path, title) ->
                    NjPlayerPage(path = path, title = title, onBack = onNavigateBack)
                }
            }
            animatedComposable(Route.CLASSIC_HOME) {
                DownloadPageV2(dialogViewModel = dialogViewModel, onMenuOpen = onNavigateBack)
            }
            animatedComposable(Route.DOWNLOADS) { com.junkfood.seal.ui.glass.NjSealSkin { VideoListPage { onNavigateBack() } } }
            animatedComposableVariant(Route.TASK_LIST) {
                TaskListPage(
                    onNavigateBack = onNavigateBack,
                    onNavigateToDetail = { navController.navigate(Route.TASK_LOG id it) },
                )
            }
            slideInVerticallyComposable(
                Route.TASK_LOG arg Route.TASK_HASHCODE,
                arguments = listOf(navArgument(Route.TASK_HASHCODE) { type = NavType.IntType }),
            ) {
                TaskLogPage(
                    onNavigateBack = onNavigateBack,
                    taskHashCode = it.arguments?.getInt(Route.TASK_HASHCODE) ?: -1,
                )
            }

            settingsGraph(
                onNavigateBack = onNavigateBack,
                onNavigateTo = { route ->
                    navController.navigate(route = route) { launchSingleTop = true }
                },
                cookiesViewModel = cookiesViewModel,
            )
        }
      }
      }
      }

        AnimatedVisibility(
            visible = showBar,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            Column(modifier = Modifier.onSizeChanged { barHeightPx = it.height }) {
                if (showMini) com.junkfood.seal.ui.page.nj.NjMiniPlayer(onOpen = openPlayer)
                androidx.compose.runtime.CompositionLocalProvider(com.junkfood.seal.ui.page.nj.LocalNjHaze provides hazeState) { GlassBottomBar(items = barItems, currentRoute = currentRoute, large = easyMode, onSelect = navigateTab) }
            }
        }

        // 4.9.0: schwebende Download-Kapsel (nicht auf der Downloads-Seite selbst und nicht im Player)
        com.junkfood.seal.ui.page.nj.NjDownloadCapsule(
            downloader = org.koin.compose.koinInject(),
            visibleHere = currentRoute != Route.NJ_DOWNLOADS && currentRoute != Route.NJ_PLAYER,
            onOpenDownloads = { navigateTab(Route.NJ_DOWNLOADS) },
            onPlay = openPlayer,
            modifier = Modifier.align(Alignment.TopCenter),
        )
        AppUpdater()
        YtdlpUpdater()
        // 4.2.0: Kluges Zurück – auf der Startseite zweimal tippen zum Verlassen
        val ctxBack = androidx.compose.ui.platform.LocalContext.current
        var lastBack by remember { mutableStateOf(0L) }
        BackHandler(enabled = currentRoute == Route.HOME) {
            val now = System.currentTimeMillis()
            if (now - lastBack < 2000) (ctxBack as? android.app.Activity)?.moveTaskToBack(true)
            else {
                lastBack = now
                android.widget.Toast.makeText(ctxBack, R.string.nj_back_again, android.widget.Toast.LENGTH_SHORT).show()
            }
        }
        // 4.2.0: kurze Startanimation (nur beim Kaltstart, unter 1 s)
        com.junkfood.seal.ui.page.nj.NjSplash()

        // Kindermodus: eigene, einfache Oberfläche ohne Einstellungen
        val kids by NjKids.enabled.collectAsStateWithLifecycle()
        if (kids) {
            var kidsPlayer by remember { mutableStateOf<Pair<String, String>?>(null) }
            var timeUp by remember { mutableStateOf(NjKids.isTimeUp()) }
            LaunchedEffect(Unit) {
                while (true) {
                    timeUp = NjKids.isTimeUp()
                    kotlinx.coroutines.delay(10_000)
                }
            }
            GlassBackground(Modifier.blockTouches()) {
                val item = kidsPlayer
                if (timeUp)
                    NjKidsTimeUp(
                        onContinue = {
                            NjKids.resetTimer()
                            timeUp = false
                        },
                        onExit = { NjKids.set(false) },
                    )
                else if (item == null)
                    NjKidsPage(
                        onPlay = { kidsPlayer = it.videoPath to it.videoTitle },
                        onExit = { NjKids.set(false) },
                    )
                else {
                    BackHandler { kidsPlayer = null }
                    NjPlayerPage(path = item.first, title = item.second, onBack = { kidsPlayer = null })
                }
            }
        }

        // Nutzungsbedingungen beim ersten Start bestätigen
        val disclaimerOk by NjDisclaimer.accepted.collectAsStateWithLifecycle()
        if (!disclaimerOk) {
            BackHandler {}
            com.junkfood.seal.ui.page.nj.NjInAppLanguage {
                com.junkfood.seal.ui.page.nj.NjConsentScreen(onAccept = {
                    // 4.0: Erstinstallation → Einführung statt „Was ist neu“
                    NjWhatsNew.markSeen(App.packageInfo.versionName.toString())
                    com.junkfood.seal.ui.page.nj.NjOnboarding.pending.value = true
                    NjDisclaimer.accept()
                })
            }
        }

        val onboarding by com.junkfood.seal.ui.page.nj.NjOnboarding.pending.collectAsStateWithLifecycle()
        if (disclaimerOk && onboarding) {
            BackHandler { com.junkfood.seal.ui.page.nj.NjOnboarding.done() }
            com.junkfood.seal.ui.page.nj.NjInAppLanguage {
                com.junkfood.seal.ui.page.nj.NjOnboardingScreen(onDone = { com.junkfood.seal.ui.page.nj.NjOnboarding.done() })
            }
        }

        // „Was ist neu“ einmal nach jedem Update (nicht im Kindermodus und nicht über der Sperre)
        val currentVersion = App.packageInfo.versionName.toString()
        // erst nach der Zustimmung zu den Bedingungen prüfen (sonst würde die Seite nie erscheinen)
        var showWhatsNew by remember(disclaimerOk) { mutableStateOf(disclaimerOk && NjWhatsNew.shouldShow(currentVersion)) }
        val unlockedNow by NjLock.isUnlocked.collectAsStateWithLifecycle()
        // 4.16.0: „✨ ما الجديد“ in der Profilkarte öffnet die Seite erneut
        val askWhatsNew by com.junkfood.seal.ui.page.nj.NjBus.showWhatsNew.collectAsStateWithLifecycle()
        LaunchedEffect(askWhatsNew) {
            if (askWhatsNew) { showWhatsNew = true; com.junkfood.seal.ui.page.nj.NjBus.showWhatsNew.value = false }
        }
        // kurz warten, bis Android die gewählte App-Sprache angewendet hat
        var settled by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            kotlinx.coroutines.delay(900)
            com.junkfood.seal.ui.page.nj.NjAppLanguage.tag()
            settled = true
        }
        // 4.9.0: WLAN → mobile Daten während eines Downloads
        com.junkfood.seal.ui.page.nj.NjNetGuardDialog(org.koin.compose.koinInject())
        if (
            settled && showWhatsNew && disclaimerOk && !kids && (!NjLock.lockEnabled() || unlockedNow)
        ) {
            BackHandler {
                NjWhatsNew.markSeen(currentVersion)
                showWhatsNew = false
            }
            com.junkfood.seal.ui.page.nj.NjInAppLanguage {
            // 4.10: statt des Dialogs die bebilderte Tour mit „Neu in Version …“ vorneweg
            com.junkfood.seal.ui.page.nj.NjOnboardingScreen(whatsNewVersion = currentVersion) {
                NjWhatsNew.markSeen(currentVersion)
                showWhatsNew = false
                navigateTab(Route.HOME)
            }
            }
        }

        // 4.20.0 (Entwurf „ج“): einmaliger Gruß in der neuen Handysprache (fr/es/uk)
        var langWelcome by remember(disclaimerOk) { mutableStateOf(disclaimerOk && com.junkfood.seal.ui.page.nj.NjLangWelcome.shouldShow()) }
        if (settled && langWelcome && !showWhatsNew && !onboarding)
            com.junkfood.seal.ui.page.nj.NjLangWelcomeSheet {
                com.junkfood.seal.ui.page.nj.NjLangWelcome.done()
                langWelcome = false
            }

        // 4.22.0: „إعلان من نورس“ – kleine Datei auf der Website, einmal je Gerät (Testmodus: jedes Öffnen)
        LaunchedEffect(disclaimerOk) { if (disclaimerOk && !kids) com.junkfood.seal.ui.page.nj.NjAnnounce.check(context) }
        val ann by com.junkfood.seal.ui.page.nj.NjAnnounce.current.collectAsStateWithLifecycle()
        ann?.let { a ->
            if (settled && disclaimerOk && !kids && !showWhatsNew && !onboarding && !langWelcome && (!NjLock.lockEnabled() || unlockedNow))
                com.junkfood.seal.ui.page.nj.NjAnnounceSheet(a) { com.junkfood.seal.ui.page.nj.NjAnnounce.done(a) }
        }

        // Anonyme Zählung (3.1.0): einmal fragen – nicht in derselben Sitzung wie „Was ist neu“
        val hadWhatsNew = remember(disclaimerOk) { showWhatsNew || com.junkfood.seal.ui.page.nj.NjOnboarding.pending.value }
        var askStats by remember { mutableStateOf(com.junkfood.seal.ui.page.nj.NjStats.choice() == 0) }
        LaunchedEffect(Unit) { com.junkfood.seal.ui.page.nj.NjStats.ping() }
        if (askStats && settled && disclaimerOk && !hadWhatsNew && !showWhatsNew && !kids && (!NjLock.lockEnabled() || unlockedNow))
            com.junkfood.seal.ui.page.nj.NjInAppLanguage {
                com.junkfood.seal.ui.page.nj.NjStatsAskDialog(onDone = { askStats = false })
            }

        // „Für Status“ aus der Benachrichtigung (3.2.0)
        val splitPath by NjBus.splitPath.collectAsStateWithLifecycle()
        splitPath?.let { p ->
            val info by androidx.compose.runtime.produceState<com.junkfood.seal.database.objects.DownloadedVideoInfo?>(null, p) {
                value = com.junkfood.seal.ui.page.nj.NjQuick.infoForPath(p)
                    ?: com.junkfood.seal.database.objects.DownloadedVideoInfo(0, java.io.File(p).nameWithoutExtension, "", "", "", p)
            }
            info?.let { i ->
                com.junkfood.seal.ui.page.nj.NjInAppLanguage {
                    com.junkfood.seal.ui.page.nj.NjSplitSheet(i, onDismiss = { NjBus.splitPath.value = null })
                }
            }
        }

        // Sperre per PIN oder Fingerabdruck
        val unlocked by NjLock.isUnlocked.collectAsStateWithLifecycle()
        if (NjLock.lockEnabled() && !unlocked) {
            BackHandler {}
            NjLockScreen(onUnlocked = { NjLock.unlock() })
        }
    }
}

fun NavGraphBuilder.settingsGraph(
    onNavigateBack: () -> Unit,
    onNavigateTo: (route: String) -> Unit,
    cookiesViewModel: CookiesViewModel,
) {
    navigation(startDestination = Route.SETTINGS_PAGE, route = Route.SETTINGS) {
        glassComposable(Route.DOWNLOAD_DIRECTORY) {
            DownloadDirectoryPreferences(onNavigateBack)
        }
        glassComposable(Route.SETTINGS_PAGE) {
            SettingsPage(onNavigateBack = onNavigateBack, onNavigateTo = onNavigateTo)
        }
        glassComposable(Route.GENERAL_DOWNLOAD_PREFERENCES) {
            GeneralDownloadPreferences(onNavigateBack = { onNavigateBack() }) {
                onNavigateTo(Route.TEMPLATE)
            }
        }
        glassComposable(Route.DOWNLOAD_FORMAT) {
            DownloadFormatPreferences(onNavigateBack = onNavigateBack) {
                onNavigateTo(Route.SUBTITLE_PREFERENCES)
            }
        }
        glassComposable(Route.SUBTITLE_PREFERENCES) { SubtitlePreference { onNavigateBack() } }
        glassComposable(Route.ABOUT) {
            AboutPage(
                onNavigateBack = onNavigateBack,
                onNavigateToCreditsPage = { onNavigateTo(Route.CREDITS) },
                onNavigateToUpdatePage = { onNavigateTo(Route.AUTO_UPDATE) },
                onNavigateToDonatePage = { onNavigateTo(Route.DONATE) },
            )
        }
        glassComposable(Route.DONATE) { SponsorsPage(onNavigateBack) }
        glassComposable(Route.CREDITS) { CreditsPage(onNavigateBack) }
        glassComposable(Route.AUTO_UPDATE) { UpdatePage(onNavigateBack) }
        glassComposable(Route.APPEARANCE) {
            AppearancePreferences(onNavigateBack = onNavigateBack, onNavigateTo = onNavigateTo)
        }
        glassComposable(Route.INTERACTION) { InteractionPreferencePage(onBack = onNavigateBack) }
        glassComposable(Route.LANGUAGES) { LanguagePage { onNavigateBack() } }
        glassComposable(Route.DOWNLOAD_DIRECTORY) {
            DownloadDirectoryPreferences { onNavigateBack() }
        }
        glassComposable(Route.TEMPLATE) {
            TemplateListPage(onNavigateBack = onNavigateBack) {
                onNavigateTo(Route.TEMPLATE_EDIT id it)
            }
        }
        glassComposable(
            Route.TEMPLATE_EDIT arg Route.TEMPLATE_ID,
            arguments = listOf(navArgument(Route.TEMPLATE_ID) { type = NavType.IntType }),
        ) {
            TemplateEditPage(onNavigateBack, it.arguments?.getInt(Route.TEMPLATE_ID) ?: -1)
        }
        glassComposable(Route.DARK_THEME) { DarkThemePreferences { onNavigateBack() } }
        glassComposable(Route.NETWORK_PREFERENCES) {
            NetworkPreferences(
                navigateToCookieProfilePage = { onNavigateTo(Route.COOKIE_PROFILE) }
            ) {
                onNavigateBack()
            }
        }
        glassComposable(Route.COOKIE_PROFILE) {
            CookieProfilePage(
                cookiesViewModel = cookiesViewModel,
                navigateToCookieGeneratorPage = { onNavigateTo(Route.COOKIE_GENERATOR_WEBVIEW) },
            ) {
                onNavigateBack()
            }
        }
        animatedComposable(Route.COOKIE_GENERATOR_WEBVIEW) {
            WebViewPage(cookiesViewModel = cookiesViewModel) {
                onNavigateBack()
                CookieManager.getInstance().flush()
            }
        }
        glassComposable(Route.TROUBLESHOOTING) {
            TroubleShootingPage(onNavigateTo = onNavigateTo, onBack = onNavigateBack)
        }
    }
}

/** 4.0: Seal-Seiten im Glas-Design (Hintergrund + durchsichtige Flächen). */
private fun NavGraphBuilder.glassComposable(
    route: String,
    arguments: List<androidx.navigation.NamedNavArgument> = emptyList(),
    content: @Composable androidx.compose.animation.AnimatedVisibilityScope.(androidx.navigation.NavBackStackEntry) -> Unit,
) = animatedComposable(route, arguments) { entry -> com.junkfood.seal.ui.glass.NjSealSkin { content(entry) } }
