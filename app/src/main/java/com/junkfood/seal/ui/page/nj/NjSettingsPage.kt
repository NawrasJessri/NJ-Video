package com.junkfood.seal.ui.page.nj

import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Schedule
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FolderSpecial
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DataSaverOn
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.runtime.collectAsState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.sp
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.ui.common.LocalDarkTheme
import com.junkfood.seal.util.CELLULAR_DOWNLOAD
import com.junkfood.seal.util.DarkThemePreference
import com.junkfood.seal.util.NOTIFICATION
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.setLanguage
import java.util.Locale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoMode
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.SettingsSuggest
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.BubbleChart
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassPageTitle
import com.junkfood.seal.ui.glass.GlassRow
import com.junkfood.seal.ui.glass.GlassSectionTitle
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.ToastUtil
import com.junkfood.seal.util.UpdateUtil
import com.junkfood.seal.util.YT_DLP_AUTO_UPDATE
import com.junkfood.seal.util.YT_DLP_VERSION
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.glass.GlassPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun NjSettingsPage(
    bottomPadding: Dp,
    onOpenAllSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenStorage: () -> Unit = {},
    onOpenVault: () -> Unit = {},
    onOpenClean: () -> Unit = {},
    onOpenRoute: (String) -> Unit = {},
    initialCat: Int = 0,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var ytdlpAuto by remember { mutableStateOf(YT_DLP_AUTO_UPDATE.getBoolean()) }
    var ytdlpVersion by remember { mutableStateOf(YT_DLP_VERSION.getString()) }
    var busy by remember { mutableStateOf(false) }
    var wifiOnly by remember { mutableStateOf(!CELLULAR_DOWNLOAD.getBoolean()) }
    var notify by remember { mutableStateOf(NOTIFICATION.getBoolean()) }
    var autoFolders by remember { mutableStateOf(NJ_AUTO_FOLDERS.getBoolean(true)) }
    var subFolders by remember { mutableStateOf(NjSmartDl.subfolders()) }
    var bgHelp by remember { mutableStateOf(false) }
    var subtitles by remember { mutableStateOf(NJ_SUBTITLES.getBoolean()) }
    var showLang by remember { mutableStateOf(false) }
    var showTheme by remember { mutableStateOf(false) }
    var currentLang by remember {
        mutableStateOf(AppCompatDelegate.getApplicationLocales()[0]?.language ?: "")
    }
    val darkValue = LocalDarkTheme.current.darkThemeValue
    val activity = context as? androidx.fragment.app.FragmentActivity
    val bioAvailable = remember { biometricAvailable(activity) }
    var lockOn by remember { mutableStateOf(NjLock.lockEnabled()) }
    var bioOn by remember { mutableStateOf(NJ_LOCK_BIOMETRIC.getBoolean()) }
    val kidsOn by NjKids.enabled.collectAsState()
    var pinThen by remember { mutableStateOf<(() -> Unit)?>(null) }
    var kidsTimer by remember { mutableStateOf(NjKids.timerMinutes) }
    var showTimer by remember { mutableStateOf(false) }
    var showShareApp by remember { mutableStateOf(false) }
    var statsOn by remember { mutableStateOf(NjStats.enabled()) }
    var bubbleOn by remember { mutableStateOf(com.junkfood.seal.NjBubbleService.enabled()) }
    var qbarOn by remember { mutableStateOf(NjQuickBar.enabled()) }
    val qbarPerm = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { NjQuickBar.show(context) }
    var batteryOn by remember { mutableStateOf(NjBatteryGuard.enabled()) }
    // Nach Rückkehr aus der Android-Einstellung „Über anderen Apps“: Blase starten
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        if (bubbleOn && com.junkfood.seal.NjBubbleService.canDraw(context)) com.junkfood.seal.NjBubbleService.setEnabled(context, true)
    }
    val exportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            uri ?: return@rememberLauncherForActivityResult
            scope.launch {
                val r = withContext(Dispatchers.IO) { runCatching { NjBackup.export(context, uri) } }
                ToastUtil.makeToast(
                    r.fold({ context.getString(R.string.nj_backup_saved, it) }, { context.getString(R.string.nj_backup_failed) })
                )
            }
        }
    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri ?: return@rememberLauncherForActivityResult
            scope.launch {
                val r = withContext(Dispatchers.IO) { runCatching { NjBackup.import(context, uri) } }
                kidsTimer = NjKids.timerMinutes
                ToastUtil.makeToast(
                    r.fold({ context.getString(R.string.nj_backup_restored, it) }, { context.getString(R.string.nj_backup_failed) })
                )
            }
        }

    // 4.0: Suche + Sprung zum Abschnitt
    val scroll = rememberScrollState()
    var query by remember { mutableStateOf("") }
    // 4.3.0: gewählter Bereich (0 = Übersicht)
    var cat by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initialCat) }
    var askName by remember { mutableStateOf(false) }
    val release by NjBus.availableRelease.collectAsState()
    androidx.activity.compose.BackHandler(enabled = cat != 0) { cat = 0 }
    LaunchedEffect(cat) { scroll.scrollTo(0) }
    Column(
        modifier =
            Modifier.fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(scroll)
                .padding(horizontal = 18.dp)
                .padding(top = 10.dp, bottom = bottomPadding + 12.dp),
        verticalArrangement = Arrangement.spacedBy(if (cat == 0) 10.dp else 12.dp),
    ) {
        if (cat == 0) {
            // 4.13.0: Suche als Lupe neben dem Titel – das Feld erscheint erst nach Antippen (weniger Scrollen)
            var searchOpen by remember { mutableStateOf(false) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassPageTitle(stringResource(R.string.nj_tab_settings), Modifier.weight(1f))
                androidx.compose.material3.IconButton(onClick = { searchOpen = !searchOpen; if (!searchOpen) query = "" }) {
                    androidx.compose.material3.Icon(
                        if (searchOpen) Icons.Outlined.Close else Icons.Outlined.Search,
                        stringResource(R.string.nj_settings_search), tint = LocalGlassColors.current.ink,
                    )
                }
            }
            // 4.3.0 (Entwurf أ): Profilkarte, Suche, 8 Bereiche mit Zustandszeile
            // 4.13.0: Update-Suche steckt jetzt in der Profilkarte (ein Tipp; vorgeladen → direkt installieren)
            val readyRel by NjUpdate.ready.collectAsState()
            // 4.15.1: Ergebnis der Suche direkt in der Taste (kein Toast/Dialog), Update lädt mit Prozent und installiert
            val updProgress by NjUpdate.progress.collectAsState()
            var updCheck by remember { mutableStateOf(NjNote.Check.Idle) }
            val updLabel = when {
                updProgress != null -> if (updProgress!! > 100) stringResource(R.string.nj_upd_installing) else "${updProgress}%"
                readyRel != null -> null
                release != null -> stringResource(R.string.nj_upd_get)
                updCheck == NjNote.Check.Checking -> stringResource(R.string.nj_note_checking)
                updCheck == NjNote.Check.Latest -> stringResource(R.string.nj_note_latest)
                updCheck == NjNote.Check.Failed -> stringResource(R.string.nj_note_failed)
                else -> null
            }
            // 4.16.0: einfacher Modus – große Taste zurück, ganz oben
            val easyOn by NjEasy.on.collectAsState()
            if (easyOn) NjEasyExit { NjEasy.set(false) }
            // 4.20.1 (Wunsch des Nutzers): „كلمة من نورس“ oben, Update-Leiste unten – alles ohne Scrollen
            if (query.isBlank() && !searchOpen) NjNawrasNote(showUpdate = false)
            if (searchOpen || query.isNotEmpty())
            NjSettingsSearch(query, { query = it }) { e ->
                query = ""
                searchOpen = false
                if (e.route != null) onOpenRoute(e.route) else cat = e.section
            }
            if (query.isBlank()) {
                // 4.14.1: Bereiche als Glasleisten in zwei Spalten (wie الأدوات) – alles ohne Scrollen; Zustand steht auf der Bereichsseite
                val open: (Int) -> Unit = { cat = it }
                NjToolPills(
                    listOf(
                        NjSmartTile(Icons.Outlined.Download, GlassTint.Blue, R.string.nj_cat_download, R.string.nj_cat_download) { open(R.string.nj_cat_download) },
                        NjSmartTile(Icons.Outlined.Headphones, GlassTint.Gold, R.string.nj_cat_sound, R.string.nj_cat_sound) { open(R.string.nj_cat_sound) },
                        NjSmartTile(Icons.Outlined.Palette, GlassTint.Rose, R.string.nj_cat_look, R.string.nj_cat_look) { open(R.string.nj_cat_look) },
                        NjSmartTile(Icons.Outlined.Bolt, GlassTint.Teal, R.string.nj_cat_quick, R.string.nj_cat_quick) { open(R.string.nj_cat_quick) },
                        NjSmartTile(Icons.Outlined.Lock, GlassTint.Violet, R.string.nj_cat_privacy, R.string.nj_cat_privacy) { open(R.string.nj_cat_privacy) },
                        NjSmartTile(Icons.Outlined.Storage, GlassTint.Green, R.string.nj_cat_storage, R.string.nj_cat_storage) { open(R.string.nj_cat_storage) },
                        NjSmartTile(Icons.Outlined.SystemUpdate, GlassTint.Navy, R.string.nj_cat_updates, R.string.nj_cat_updates) { open(R.string.nj_cat_updates) },
                        NjSmartTile(Icons.Outlined.Info, GlassTint.Slate, R.string.nj_cat_about, R.string.nj_cat_about) { open(R.string.nj_cat_about) },
                    )
                )
                NjProfileCard(release != null, readyToInstall = readyRel != null, label = updLabel, slim = true) {
                    val rel = release
                    when {
                        updProgress != null || updCheck == NjNote.Check.Checking -> Unit
                        readyRel != null -> NjUpdate.install(context)
                        rel != null -> NjUpdate.downloadAndInstall(context, rel)
                        updCheck == NjNote.Check.Failed -> com.junkfood.seal.util.UpdateUtil.openInBrowser(context)
                        else -> {
                            updCheck = NjNote.Check.Checking
                            scope.launch {
                                val r = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { com.junkfood.seal.util.UpdateUtil.checkForUpdate(context) } }
                                r.onSuccess { f -> if (f != null) { NjBus.availableRelease.value = f; updCheck = NjNote.Check.Found } else updCheck = NjNote.Check.Latest }
                                    .onFailure { updCheck = NjNote.Check.Failed }
                            }
                        }
                    }
                }
            }
        } else {
            NjCatHeader(cat) { cat = 0 }
            when (cat) {
                R.string.nj_cat_download -> NjSetCard {
                GlassRow(
                    icon = Icons.Outlined.Wifi,
                    tint = GlassTint.Teal,
                    title = stringResource(R.string.nj_wifi_only),
                    subtitle = stringResource(R.string.nj_wifi_only_desc),
                    checked = wifiOnly,
                ) {
                    wifiOnly = !wifiOnly
                    CELLULAR_DOWNLOAD.updateBoolean(!wifiOnly)
                }
                // 4.9.0: Speicherort, Werbung überspringen, klarere Namen, sauberes Teilen
                var whereDlg by remember { mutableStateOf(false) }
                var whereLabel by remember { mutableStateOf(NjSaveWhere.label(context)) }
                GlassRow(
                    icon = Icons.Outlined.FolderOpen,
                    tint = GlassTint.Gold,
                    title = stringResource(R.string.nj_where_title),
                    subtitle = whereLabel,
                ) { whereDlg = true }
                if (whereDlg) NjSaveWhereDialog(onDismiss = { whereDlg = false }) { whereDlg = false; whereLabel = NjSaveWhere.label(context) }
                // 4.11.0: Formate für Audio und Video
                var fmtDlg by remember { mutableStateOf<Boolean?>(null) }
                var fmtTick by remember { mutableStateOf(0) }
                GlassRow(
                    icon = Icons.Outlined.LibraryMusic,
                    tint = GlassTint.Violet,
                    title = stringResource(R.string.nj_fmt_audio),
                    subtitle = remember(fmtTick) { NjFormats.audio().uppercase() },
                ) { fmtDlg = true }
                GlassRow(
                    icon = Icons.Outlined.Movie,
                    tint = GlassTint.Blue,
                    title = stringResource(R.string.nj_fmt_video),
                    subtitle = NjFormats.label(remember(fmtTick) { NjFormats.video() }) ?: stringResource(R.string.nj_fmt_orig),
                ) { fmtDlg = false }
                fmtDlg?.let { a -> NjFormatDialog(a, onDismiss = { fmtDlg = null }) { fmtDlg = null; fmtTick++ } }
                // 4.28.0: aus „كل الإعدادات › عام“ hierher – viele wunderten sich über ein zweites Bild neben dem Video
                var thumbFile by remember { mutableStateOf(com.junkfood.seal.util.THUMBNAIL.getBoolean()) }
                GlassRow(
                    icon = Icons.Outlined.Image,
                    tint = GlassTint.Teal,
                    title = stringResource(R.string.nj_thumb_file),
                    subtitle = stringResource(R.string.nj_thumb_file_desc),
                    checked = thumbFile,
                ) {
                    thumbFile = !thumbFile
                    com.junkfood.seal.util.THUMBNAIL.updateBoolean(thumbFile)
                }
                var sponsor by remember { mutableStateOf(com.junkfood.seal.util.SPONSORBLOCK.getBoolean()) }
                GlassRow(
                    icon = Icons.Outlined.FastForward,
                    tint = GlassTint.Rose,
                    title = stringResource(R.string.nj_sponsor),
                    subtitle = stringResource(R.string.nj_sponsor_desc),
                    checked = sponsor,
                ) {
                    sponsor = !sponsor
                    com.junkfood.seal.util.SPONSORBLOCK.updateBoolean(sponsor)
                }
                var chanFirst by remember { mutableStateOf(NjNames.channelFirst()) }
                GlassRow(
                    icon = Icons.Outlined.DriveFileRenameOutline,
                    tint = GlassTint.Blue,
                    title = stringResource(R.string.nj_names_channel),
                    subtitle = stringResource(R.string.nj_names_channel_desc),
                    checked = chanFirst,
                ) {
                    chanFirst = !chanFirst
                    NjNames.set(chanFirst)
                }
                var cleanShare by remember { mutableStateOf(NjCleanShare.enabled()) }
                GlassRow(
                    icon = Icons.Outlined.Share,
                    tint = GlassTint.Violet,
                    title = stringResource(R.string.nj_clean_share),
                    subtitle = stringResource(R.string.nj_clean_share_desc),
                    checked = cleanShare,
                ) {
                    cleanShare = !cleanShare
                    NjCleanShare.set(cleanShare)
                }
                GlassRow(
                    icon = Icons.Outlined.NotificationsActive,
                    tint = GlassTint.Gold,
                    title = stringResource(R.string.nj_notify_done),
                    checked = notify,
                ) {
                    notify = !notify
                    NOTIFICATION.updateBoolean(notify)
                }
                GlassRow(
                    icon = Icons.Outlined.FolderSpecial,
                    tint = GlassTint.Navy,
                    title = stringResource(R.string.nj_auto_folders),
                    subtitle = App.videoDownloadDir.substringAfterLast("Download/").ifEmpty { App.videoDownloadDir },
                    checked = autoFolders,
                ) {
                    autoFolders = !autoFolders
                    NJ_AUTO_FOLDERS.updateBoolean(autoFolders)
                    App.applyNjFolders()
                }
                GlassRow(
                    icon = Icons.Outlined.FolderSpecial,
                    tint = GlassTint.Gold,
                    title = stringResource(R.string.nj_subfolders),
                    subtitle = stringResource(R.string.nj_subfolders_desc),
                    checked = subFolders,
                ) {
                    subFolders = !subFolders
                    NJ_SMART_SUBFOLDERS.updateBoolean(subFolders)
                }
                // 3.5.0: Smarter laden
                var cleanAudio by remember { mutableStateOf(NjSmartDl.cleanAudio()) }
                var numbering by remember { mutableStateOf(NjSmartDl.numbering()) }
                var autoResume by remember { mutableStateOf(NjSmartDl.autoResume()) }
                GlassRow(
                    icon = Icons.Outlined.LibraryMusic,
                    tint = GlassTint.Violet,
                    title = stringResource(R.string.nj_clean_audio),
                    subtitle = stringResource(R.string.nj_clean_audio_desc),
                    checked = cleanAudio,
                ) {
                    cleanAudio = !cleanAudio
                    NJ_CLEAN_AUDIO.updateBoolean(cleanAudio)
                }
                GlassRow(
                    icon = Icons.Outlined.FormatListNumbered,
                    tint = GlassTint.Blue,
                    title = stringResource(R.string.nj_numbering),
                    subtitle = stringResource(R.string.nj_numbering_desc),
                    checked = numbering,
                ) {
                    numbering = !numbering
                    NJ_NUMBERING.updateBoolean(numbering)
                }
                GlassRow(
                    icon = Icons.Outlined.Replay,
                    tint = GlassTint.Teal,
                    title = stringResource(R.string.nj_auto_resume),
                    subtitle = stringResource(R.string.nj_auto_resume_desc),
                    checked = autoResume,
                ) {
                    autoResume = !autoResume
                    NJ_AUTO_RESUME.updateBoolean(autoResume)
                }
                GlassRow(
                    icon = Icons.Outlined.ClosedCaption,
                    tint = GlassTint.Rose,
                    title = stringResource(R.string.nj_subtitles),
                    subtitle = stringResource(R.string.nj_subtitles_desc),
                    checked = subtitles,
                ) {
                    subtitles = !subtitles
                    NJ_SUBTITLES.updateBoolean(subtitles)
                }
                var translate by remember { mutableStateOf(NjSubs.translate()) }
                var subLang by remember { mutableStateOf(NjSubs.language()) }
                var showSubLang by remember { mutableStateOf(false) }
                GlassRow(
                    icon = Icons.Outlined.Translate,
                    tint = GlassTint.Violet,
                    title = stringResource(R.string.nj_translate),
                    subtitle = stringResource(R.string.nj_translate_desc),
                    checked = translate,
                ) {
                    translate = !translate
                    NjSubs.setTranslate(translate)
                }
                if (translate)
                    GlassRow(
                        icon = Icons.Outlined.Language,
                        tint = GlassTint.Blue,
                        title = stringResource(R.string.nj_translate_lang),
                        value = when (subLang) { "de" -> "Deutsch"; "ar,de" -> "العربية + Deutsch"; "en" -> "English"; else -> "العربية" },
                    ) { showSubLang = true }
                if (showSubLang)
                    NjChoiceDialog(
                        title = stringResource(R.string.nj_translate_lang),
                        options = listOf("ar" to "العربية", "de" to "Deutsch", "ar,de" to "العربية + Deutsch", "en" to "English"),
                        selected = subLang,
                        onDismiss = { showSubLang = false },
                    ) {
                        showSubLang = false
                        subLang = it
                        NjSubs.setLanguage(it)
                    }
                // 4.20.0: „شاهد بلغتك“
                var watchLang by remember { mutableStateOf(NjWatchLang.enabled()) }
                GlassRow(
                    icon = Icons.Outlined.Translate,
                    tint = GlassTint.Teal,
                    title = stringResource(R.string.nj_watch_lang),
                    subtitle = stringResource(R.string.nj_watch_lang_desc),
                    checked = watchLang,
                ) {
                    watchLang = !watchLang
                    NjWatchLang.set(watchLang)
                }
                // 4.21.0: Teilen-Blatt – sofort mit der letzten Wahl
                var ssInstant by remember { mutableStateOf(com.junkfood.seal.NjSharePrefs.instant()) }
                GlassRow(
                    icon = Icons.Outlined.Bolt,
                    tint = GlassTint.Gold,
                    title = stringResource(R.string.nj_ss_setting),
                    subtitle = stringResource(R.string.nj_ss_setting_desc),
                    checked = ssInstant,
                ) {
                    ssInstant = !ssInstant
                    com.junkfood.seal.NjSharePrefs.setInstant(ssInstant)
                }
                var saver by remember { mutableStateOf(NjDataSaver.enabled()) }
                GlassRow(
                    icon = Icons.Outlined.DataSaverOn,
                    tint = GlassTint.Teal,
                    title = stringResource(R.string.nj_data_saver),
                    subtitle = stringResource(R.string.nj_data_saver_desc),
                    checked = saver,
                ) {
                    saver = !saver
                    NjDataSaver.set(saver)
                }
                }
                R.string.nj_cat_sound -> NjSetCard {
                NjSoundRows()
                // 4.19.0: Musik
                var songSwap by remember { mutableStateOf(NjSongSwap.enabled()) }
                GlassRow(
                    icon = Icons.Outlined.LibraryMusic,
                    tint = GlassTint.Gold,
                    title = stringResource(R.string.nj_song_setting),
                    subtitle = stringResource(R.string.nj_song_setting_desc),
                    checked = songSwap,
                ) {
                    songSwap = !songSwap
                    NjSongSwap.set(songSwap)
                }
                var musicSkip by remember { mutableStateOf(NjMusicSkip.enabled()) }
                GlassRow(
                    icon = Icons.Outlined.FastForward,
                    tint = GlassTint.Violet,
                    title = stringResource(R.string.nj_ms_setting),
                    subtitle = stringResource(R.string.nj_ms_setting_desc),
                    checked = musicSkip,
                ) {
                    musicSkip = !musicSkip
                    NjMusicSkip.set(musicSkip)
                }
                var coverMotion by remember { mutableStateOf(NjCoverMotion.enabled()) }
                GlassRow(
                    icon = Icons.Outlined.LibraryMusic,
                    tint = GlassTint.Rose,
                    title = stringResource(R.string.nj_bg_setting),
                    subtitle = stringResource(R.string.nj_bg_setting_desc),
                    checked = coverMotion,
                ) {
                    coverMotion = !coverMotion
                    NjCoverMotion.set(coverMotion)
                }
                }
                R.string.nj_cat_look -> NjSetCard {
                // 4.16.0: einfacher Modus (für ältere Menschen)
                val easyOn by NjEasy.on.collectAsState()
                GlassRow(
                    icon = Icons.Outlined.Visibility,
                    tint = GlassTint.Gold,
                    title = stringResource(R.string.nj_easy_title),
                    subtitle = stringResource(R.string.nj_easy_desc),
                    checked = easyOn,
                    onClick = { NjEasy.set(!easyOn) },
                )
                GlassRow(
                    icon = Icons.Outlined.Language,
                    tint = GlassTint.Blue,
                    title = stringResource(R.string.nj_language),
                    value = languageLabel(currentLang),
                ) {
                    showLang = true
                }
                GlassRow(
                    icon = Icons.Outlined.DarkMode,
                    tint = GlassTint.Violet,
                    title = stringResource(R.string.nj_dark_mode),
                    value = themeLabel(darkValue),
                ) {
                    showTheme = true
                }
                GlassRow(
                    icon = Icons.Outlined.Badge,
                    tint = GlassTint.Gold,
                    title = stringResource(R.string.nj_greet_name_title),
                    value = NjGreeting.name().ifEmpty { "✏️" },
                ) { askName = true }
                var occOn by remember { mutableStateOf(NjOccasion.enabled()) }
                GlassRow(
                    icon = Icons.Outlined.Celebration,
                    tint = GlassTint.Gold,
                    title = stringResource(R.string.nj_occ_setting),
                    subtitle = stringResource(R.string.nj_occ_setting_desc),
                    checked = occOn,
                    onClick = { occOn = !occOn; NjOccasion.setEnabled(occOn) },
                )
                var wxOn by remember { mutableStateOf(NjWeather.state() == "on") }
                GlassRow(
                    icon = Icons.Outlined.WbSunny,
                    tint = GlassTint.Gold,
                    title = stringResource(R.string.nj_wx_setting),
                    subtitle = stringResource(R.string.nj_wx_setting_desc),
                    checked = wxOn,
                    onClick = { wxOn = !wxOn; NjWeather.setState(if (wxOn) "on" else "off"); NjWeather.scheduleAlert(context, replace = true) },
                )
                if (wxOn) {
                    var alertOn by remember { mutableStateOf(NjWeather.alertState() == "on") }
                    var alertMin by remember { mutableStateOf(NjWeather.alertMinutes()) }
                    GlassRow(
                        icon = Icons.Outlined.NotificationsActive,
                        tint = GlassTint.Gold,
                        title = stringResource(R.string.nj_wxa_setting),
                        subtitle = stringResource(R.string.nj_wxa_setting_desc),
                        checked = alertOn,
                        onClick = { alertOn = !alertOn; NjWeather.setAlert(context, alertOn) },
                    )
                    if (alertOn)
                        GlassRow(
                            icon = Icons.Outlined.Schedule,
                            tint = GlassTint.Gold,
                            title = stringResource(R.string.nj_wxa_time),
                            value = njAlertTime(alertMin),
                        ) {
                            val all = NjWeather.ALERT_TIMES
                            alertMin = all[(all.indexOf(alertMin) + 1).mod(all.size)]
                            NjWeather.setAlertMinutes(context, alertMin)
                        }
                }
                }
                R.string.nj_cat_quick -> NjSetCard {
                GlassRow(
                    icon = Icons.Outlined.BubbleChart,
                    tint = GlassTint.Teal,
                    title = stringResource(R.string.nj_bubble_title),
                    subtitle = stringResource(if (bubbleOn && !com.junkfood.seal.NjBubbleService.canDraw(context)) R.string.nj_bubble_need_perm else R.string.nj_bubble_desc),
                    checked = bubbleOn,
                    onClick = {
                        if (!bubbleOn && !com.junkfood.seal.NjBubbleService.canDraw(context)) {
                            bubbleOn = true
                            com.junkfood.seal.NjBubbleService.setEnabled(context, true)
                            com.junkfood.seal.NjBubbleService.requestPermission(context)
                        } else {
                            bubbleOn = !bubbleOn
                            com.junkfood.seal.NjBubbleService.setEnabled(context, bubbleOn)
                        }
                    },
                )
                // 4.9.1: feste Benachrichtigung „فيديو · صوت · للحالة“ (Vorschlag 1)
                GlassRow(
                    icon = Icons.Outlined.NotificationsActive,
                    tint = GlassTint.Gold,
                    title = stringResource(R.string.nj_qbar_set_title),
                    subtitle = stringResource(R.string.nj_qbar_set_desc),
                    checked = qbarOn,
                    onClick = {
                        qbarOn = !qbarOn
                        NjQuickBar.setEnabled(context, qbarOn)
                        if (qbarOn && android.os.Build.VERSION.SDK_INT >= 33 &&
                            androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                            qbarPerm.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    },
                )
                GlassRow(
                    icon = Icons.Outlined.BatterySaver,
                    tint = GlassTint.Green,
                    title = stringResource(R.string.nj_battery_title),
                    subtitle = stringResource(R.string.nj_battery_desc),
                    checked = batteryOn,
                    onClick = {
                        batteryOn = !batteryOn
                        NjBatteryGuard.setEnabled(batteryOn)
                    },
                )
                // 4.2.0: Hintergrund-Hilfe je Hersteller (Xiaomi, Huawei, Oppo …)
                GlassRow(
                    icon = Icons.Outlined.BatterySaver,
                    tint = GlassTint.Teal,
                    title = stringResource(R.string.nj_bg_title),
                    subtitle = stringResource(R.string.nj_bg_desc, NjBackgroundHelp.brandName()),
                    onClick = { bgHelp = true },
                )
                Text(
                    "💡 " + stringResource(R.string.nj_quick_tips),
                    color = LocalGlassColors.current.inkSoft,
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
                }
                R.string.nj_cat_privacy -> NjSetCard {
                GlassRow(
                    icon = Icons.Outlined.ChildCare,
                    tint = GlassTint.Green,
                    title = stringResource(R.string.nj_kids_title),
                    subtitle = stringResource(R.string.nj_kids_desc),
                    checked = kidsOn,
                ) {
                    val enable = { NjKids.set(true) }
                    if (!kidsOn) {
                        if (NjLock.hasPin()) enable() else pinThen = enable
                    }
                }
                GlassRow(
                    icon = Icons.Outlined.Lock,
                    tint = GlassTint.Rose,
                    title = stringResource(R.string.nj_lock),
                    subtitle = stringResource(R.string.nj_lock_desc),
                    checked = lockOn,
                ) {
                    if (lockOn) {
                        lockOn = false
                        NjLock.setLockEnabled(false)
                    } else {
                        val enable = {
                            lockOn = true
                            NjLock.setLockEnabled(true)
                            NjLock.unlock()
                        }
                        if (NjLock.hasPin()) enable() else pinThen = enable
                    }
                }
                if (bioAvailable)
                    GlassRow(
                        icon = Icons.Outlined.Fingerprint,
                        tint = GlassTint.Teal,
                        title = stringResource(R.string.nj_fingerprint),
                        checked = bioOn,
                    ) {
                        bioOn = !bioOn
                        NJ_LOCK_BIOMETRIC.updateBoolean(bioOn)
                    }
                if (NjLock.hasPin() || lockOn)
                    GlassRow(
                        icon = Icons.Outlined.Password,
                        tint = GlassTint.Slate,
                        title = stringResource(R.string.nj_change_pin),
                    ) {
                        pinThen = {}
                    }
                GlassRow(
                    icon = Icons.Outlined.Timer,
                    tint = GlassTint.Violet,
                    title = stringResource(R.string.nj_kids_timer),
                    subtitle = stringResource(R.string.nj_kids_timer_desc),
                    value = if (kidsTimer == 0) stringResource(R.string.nj_off) else stringResource(R.string.nj_minutes, kidsTimer),
                ) {
                    showTimer = true
                }
                GlassRow(
                    icon = Icons.Outlined.Lock,
                    tint = GlassTint.Navy,
                    title = stringResource(R.string.nj_vault),
                    subtitle = stringResource(R.string.nj_vault_desc),
                    onClick = onOpenVault,
                )
                GlassRow(
                    icon = Icons.Outlined.QueryStats,
                    tint = GlassTint.Teal,
                    title = stringResource(R.string.nj_stats_title),
                    subtitle = stringResource(R.string.nj_stats_desc),
                    checked = statsOn,
                    onClick = {
                        statsOn = !statsOn
                        NjStats.setEnabled(statsOn)
                    },
                )
                }
                R.string.nj_cat_storage -> NjSetCard {
                GlassRow(
                    icon = Icons.Outlined.Storage,
                    tint = GlassTint.Blue,
                    title = stringResource(R.string.nj_storage),
                    subtitle = stringResource(R.string.nj_storage_desc),
                    onClick = onOpenStorage,
                )
                GlassRow(
                    icon = Icons.Outlined.CleaningServices,
                    tint = GlassTint.Teal,
                    title = stringResource(R.string.nj_clean),
                    subtitle = stringResource(R.string.nj_clean_desc),
                    onClick = onOpenClean,
                )
                GlassRow(
                    icon = Icons.Outlined.Upload,
                    tint = GlassTint.Teal,
                    title = stringResource(R.string.nj_backup_export),
                    subtitle = stringResource(R.string.nj_backup_export_desc),
                ) {
                    exportLauncher.launch("NJ-Video-Sicherung.json")
                }
                GlassRow(
                    icon = Icons.Outlined.Download,
                    tint = GlassTint.Blue,
                    title = stringResource(R.string.nj_backup_import),
                    subtitle = stringResource(R.string.nj_backup_import_desc),
                ) {
                    importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                }
                }
                R.string.nj_cat_updates -> NjSetCard {
                GlassRow(
                    icon = Icons.Outlined.SystemUpdate,
                    tint = GlassTint.Gold,
                    title = stringResource(R.string.nj_check_update),
                    subtitle = stringResource(R.string.nj_check_update_desc),
                    value = "v" + App.packageInfo.versionName,
                ) {
                    if (busy) return@GlassRow
                    busy = true
                    scope.launch {
                        val result =
                            withContext(Dispatchers.IO) {
                                runCatching { UpdateUtil.checkForUpdate() }
                            }
                        busy = false
                        njShowUpdateResult(context, result)
                    }
                }
                GlassRow(
                    icon = Icons.Outlined.AutoMode,
                    tint = GlassTint.Teal,
                    title = stringResource(R.string.nj_ytdlp_auto),
                    subtitle = stringResource(R.string.nj_ytdlp_auto_desc),
                    checked = ytdlpAuto,
                ) {
                    ytdlpAuto = !ytdlpAuto
                    YT_DLP_AUTO_UPDATE.updateBoolean(ytdlpAuto)
                    runCatching { NjAutoUpdate.schedule(context) }
                }
                GlassRow(
                    icon = Icons.Outlined.Sync,
                    tint = GlassTint.Blue,
                    title = stringResource(R.string.nj_ytdlp_now),
                    subtitle =
                        if (busy) stringResource(R.string.nj_status_running_short)
                        else ytdlpVersion.ifEmpty { "yt-dlp" },
                ) {
                    if (busy) return@GlassRow
                    busy = true
                    scope.launch {
                        val ok =
                            withContext(Dispatchers.IO) {
                                runCatching { UpdateUtil.updateYtDlp() }.isSuccess
                            }
                        busy = false
                        ytdlpVersion = YT_DLP_VERSION.getString()
                        ToastUtil.makeToast(
                            context.getString(
                                if (ok) R.string.nj_ytdlp_updated else R.string.nj_ytdlp_failed
                            )
                        )
                    }
                }
                }
                R.string.nj_cat_about -> NjSetCard {
                GlassRow(
                    icon = androidx.compose.material.icons.Icons.Outlined.Celebration,
                    tint = GlassTint.Gold,
                    title = stringResource(R.string.nj_tour_again),
                    subtitle = stringResource(R.string.nj_tour_again_desc),
                ) { NjOnboarding.pending.value = true }
                GlassRow(
                    icon = Icons.Outlined.Share,
                    tint = GlassTint.Violet,
                    title = stringResource(R.string.nj_share_app) + if (NjBadge.earned()) "  🏅" else "",
                    subtitle =
                        if (NjBadge.earned()) stringResource(R.string.nj_badge_have)
                        else stringResource(R.string.nj_share_app_desc) + " · " + stringResource(R.string.nj_badge_progress, NjBadge.count(), NjBadge.GOAL),
                    onClick = { showShareApp = true },
                )
                GlassRow(
                    icon = Icons.Outlined.BugReport,
                    tint = GlassTint.Rose,
                    title = stringResource(R.string.nj_report_title),
                    subtitle = stringResource(R.string.nj_report_desc),
                ) { NjReport.share(context) }
                // 4.11.0: Prüfung „Warum erscheinen keine Status?“ (Wunsch des Nutzers: nur hier in den Einstellungen)
                var diag by remember { mutableStateOf(false) }
                GlassRow(
                    icon = Icons.Outlined.Search,
                    tint = GlassTint.Green,
                    title = stringResource(R.string.nj_diag_title),
                    subtitle = stringResource(R.string.nj_diag_desc),
                ) { diag = true }
                if (diag) NjStatusDiagDialog(onDismiss = { diag = false }) { onOpenRoute(com.junkfood.seal.ui.common.Route.NJ_STATUS) }
                GlassRow(
                    icon = Icons.Outlined.SettingsSuggest,
                    tint = GlassTint.Navy,
                    title = stringResource(R.string.nj_all_settings),
                    subtitle = stringResource(R.string.nj_all_settings_desc),
                    onClick = onOpenAllSettings,
                )
                GlassRow(
                    icon = Icons.Outlined.Info,
                    tint = GlassTint.Slate,
                    title = stringResource(R.string.nj_about),
                    onClick = onOpenAbout,
                )
                }
            }
        }
    }

    if (askName) NjNameDialog(onDismiss = { askName = false }) { askName = false }
    if (showShareApp) NjShareAppDialog(onDismiss = { showShareApp = false })
    pinThen?.let { then ->
        NjSetPinDialog(onDismiss = { pinThen = null }) {
            pinThen = null
            then()
            ToastUtil.makeToast(context.getString(R.string.nj_pin_saved))
        }
    }
    if (showTimer)
        NjChoiceDialog(
            title = stringResource(R.string.nj_kids_timer),
            options = listOf(0, 15, 30, 45, 60, 90).map {
                it to if (it == 0) stringResource(R.string.nj_off) else stringResource(R.string.nj_minutes, it)
            },
            selected = kidsTimer,
            onDismiss = { showTimer = false },
        ) {
            showTimer = false
            kidsTimer = it
            NjKids.timerMinutes = it
            NjKids.resetTimer()
        }
    if (bgHelp) NjBackgroundHelpDialog { bgHelp = false }
    if (showLang)
        // 4.20.0 (Entwurf „أ“): Sprachkarten mit Gruß, sechs Sprachen
        NjLanguageSheet(currentLang, onDismiss = { showLang = false }) {
            showLang = false
            currentLang = it
            njApplyLanguage(it)
        }
    if (showTheme)
        NjChoiceDialog(
            title = stringResource(R.string.nj_dark_mode),
            options =
                listOf(
                    DarkThemePreference.FOLLOW_SYSTEM to stringResource(R.string.follow_system),
                    DarkThemePreference.OFF to stringResource(R.string.nj_theme_light),
                    DarkThemePreference.ON to stringResource(R.string.nj_theme_dark),
                ),
            selected = darkValue,
            onDismiss = { showTheme = false },
        ) {
            showTheme = false
            PreferenceUtil.modifyDarkThemePreference(darkThemeValue = it)
        }
}

@Composable
private fun languageLabel(code: String) =
    when (code) {
        "ar" -> "العربية"
        "de" -> "Deutsch"
        "en" -> "English"
        "fr" -> "Français"
        "es" -> "Español"
        "uk" -> "Українська"
        "" -> stringResource(R.string.follow_system)
        else -> code
    }

@Composable
private fun themeLabel(v: Int) =
    when (v) {
        DarkThemePreference.ON -> stringResource(R.string.nj_theme_dark)
        DarkThemePreference.OFF -> stringResource(R.string.nj_theme_light)
        else -> stringResource(R.string.follow_system)
    }

/** Einfache Auswahl mit Optionsfeldern. */
@Composable
fun <T> NjChoiceDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onDismiss: () -> Unit,
    onSelect: (T) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(value) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = value == selected, onClick = { onSelect(value) })
                        Text(label, fontSize = 17.sp)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** 4.0: Suchindex der Einstellungen (Titel, Beschreibung, Abschnitt; Seal-Seiten mit Route). */
internal data class NjSetEntry(val title: Int, val desc: Int, val section: Int, val route: String? = null)

internal val njSettingsIndex =
    listOf(
        NjSetEntry(R.string.nj_easy_title, R.string.nj_easy_desc, R.string.nj_cat_look),
        NjSetEntry(R.string.nj_language, 0, R.string.nj_cat_look),
        NjSetEntry(R.string.nj_dark_mode, 0, R.string.nj_cat_look),
        NjSetEntry(R.string.nj_wifi_only, R.string.nj_wifi_only_desc, R.string.nj_cat_download),
        NjSetEntry(R.string.nj_notify_done, 0, R.string.nj_cat_download),
        NjSetEntry(R.string.nj_auto_folders, 0, R.string.nj_cat_download),
        NjSetEntry(R.string.nj_clean_audio, R.string.nj_clean_audio_desc, R.string.nj_cat_download),
        NjSetEntry(R.string.nj_watch_lang, R.string.nj_watch_lang_desc, R.string.nj_cat_download),
        NjSetEntry(R.string.nj_song_setting, R.string.nj_song_setting_desc, R.string.nj_cat_sound),
        NjSetEntry(R.string.nj_ms_setting, R.string.nj_ms_setting_desc, R.string.nj_cat_sound),
        NjSetEntry(R.string.nj_bg_setting, R.string.nj_bg_setting_desc, R.string.nj_cat_sound),
        NjSetEntry(R.string.nj_numbering, R.string.nj_numbering_desc, R.string.nj_cat_download),
        NjSetEntry(R.string.nj_auto_resume, R.string.nj_auto_resume_desc, R.string.nj_cat_download),
        NjSetEntry(R.string.nj_subtitles, R.string.nj_subtitles_desc, R.string.nj_cat_download),
        NjSetEntry(R.string.nj_translate, R.string.nj_translate_desc, R.string.nj_cat_download),
        NjSetEntry(R.string.nj_translate_lang, 0, R.string.nj_cat_download),
        NjSetEntry(R.string.nj_bubble_title, R.string.nj_bubble_desc, R.string.nj_cat_quick),
        NjSetEntry(R.string.nj_qbar_set_title, R.string.nj_qbar_set_desc, R.string.nj_cat_quick),
        NjSetEntry(R.string.nj_battery_title, R.string.nj_battery_desc, R.string.nj_cat_quick),
        NjSetEntry(R.string.nj_check_update, R.string.nj_check_update_desc, R.string.nj_cat_updates),
        NjSetEntry(R.string.nj_ytdlp_auto, R.string.nj_ytdlp_auto_desc, R.string.nj_cat_updates),
        NjSetEntry(R.string.nj_ytdlp_now, 0, R.string.nj_cat_updates),
        NjSetEntry(R.string.nj_kids_title, R.string.nj_kids_desc, R.string.nj_cat_privacy),
        NjSetEntry(R.string.nj_lock, R.string.nj_lock_desc, R.string.nj_cat_privacy),
        NjSetEntry(R.string.nj_fingerprint, 0, R.string.nj_cat_privacy),
        NjSetEntry(R.string.nj_change_pin, 0, R.string.nj_cat_privacy),
        NjSetEntry(R.string.nj_kids_timer, R.string.nj_kids_timer_desc, R.string.nj_cat_privacy),
        NjSetEntry(R.string.nj_backup_export, R.string.nj_backup_export_desc, R.string.nj_cat_storage),
        NjSetEntry(R.string.nj_backup_import, R.string.nj_backup_import_desc, R.string.nj_cat_storage),
        NjSetEntry(R.string.nj_vault, R.string.nj_vault_desc, R.string.nj_cat_privacy),
        NjSetEntry(R.string.nj_clean, R.string.nj_clean_desc, R.string.nj_cat_storage),
        NjSetEntry(R.string.nj_where_title, 0, R.string.nj_cat_download),
        NjSetEntry(R.string.nj_thumb_file, R.string.nj_thumb_file_desc, R.string.nj_cat_download),
        NjSetEntry(R.string.nj_sponsor, R.string.nj_sponsor_desc, R.string.nj_cat_download),
        NjSetEntry(R.string.nj_names_channel, R.string.nj_names_channel_desc, R.string.nj_cat_download),
        NjSetEntry(R.string.nj_clean_share, R.string.nj_clean_share_desc, R.string.nj_cat_download),
        NjSetEntry(R.string.nj_storage, R.string.nj_storage_desc, R.string.nj_cat_storage),
        NjSetEntry(R.string.nj_all_settings, R.string.nj_all_settings_desc, R.string.nj_cat_about),
        NjSetEntry(R.string.nj_share_app, 0, R.string.nj_cat_about),
        NjSetEntry(R.string.nj_occ_setting, R.string.nj_occ_setting_desc, R.string.nj_cat_look),
        NjSetEntry(R.string.nj_stats_title, R.string.nj_stats_desc, R.string.nj_cat_privacy),
        NjSetEntry(R.string.nj_about, 0, R.string.nj_cat_about),
        NjSetEntry(R.string.nj_snd_title, R.string.nj_snd_sub, R.string.nj_cat_sound),
        NjSetEntry(R.string.nj_eq, R.string.nj_eq_desc, R.string.nj_cat_sound),
        NjSetEntry(R.string.nj_boost, 0, R.string.nj_cat_sound),
        NjSetEntry(R.string.nj_prayer_duck, R.string.nj_prayer_duck_sub, R.string.nj_cat_sound),
        NjSetEntry(R.string.nj_greet_name_title, 0, R.string.nj_cat_look),
        NjSetEntry(R.string.nj_report_title, R.string.nj_report_desc, R.string.nj_cat_about),
        NjSetEntry(R.string.nj_tour_again, R.string.nj_tour_again_desc, R.string.nj_cat_about),
        NjSetEntry(R.string.nj_diag_title, R.string.nj_diag_desc, R.string.nj_cat_about),
        NjSetEntry(R.string.nj_fmt_audio, 0, R.string.nj_cat_download),
        NjSetEntry(R.string.nj_fmt_video, 0, R.string.nj_cat_download),
        NjSetEntry(R.string.general_settings, R.string.general_settings_desc, R.string.nj_all_settings, Route.GENERAL_DOWNLOAD_PREFERENCES),
        NjSetEntry(R.string.download_directory, R.string.download_directory_desc, R.string.nj_all_settings, Route.DOWNLOAD_DIRECTORY),
        NjSetEntry(R.string.format, R.string.format_settings_desc, R.string.nj_all_settings, Route.DOWNLOAD_FORMAT),
        NjSetEntry(R.string.network, R.string.network_settings_desc, R.string.nj_all_settings, Route.NETWORK_PREFERENCES),
        NjSetEntry(R.string.custom_command, R.string.custom_command_desc, R.string.nj_all_settings, Route.TEMPLATE),
        NjSetEntry(R.string.look_and_feel, R.string.display_settings, R.string.nj_all_settings, Route.APPEARANCE),
        NjSetEntry(R.string.interface_and_interaction, R.string.settings_before_download, R.string.nj_all_settings, Route.INTERACTION),
        NjSetEntry(R.string.trouble_shooting, R.string.trouble_shooting_desc, R.string.nj_all_settings, Route.TROUBLESHOOTING),
        NjSetEntry(R.string.subtitle, 0, R.string.nj_all_settings, Route.SUBTITLE_PREFERENCES),
        NjSetEntry(R.string.cookies, 0, R.string.nj_all_settings, Route.COOKIE_PROFILE)
    )

/** Suchfeld; bei Eingabe erscheint eine Trefferliste (Titel + Abschnitt). */
@Composable
internal fun NjSettingsSearch(query: String, onQuery: (String) -> Unit, onPick: (NjSetEntry) -> Unit) {
    val c = LocalGlassColors.current
    val context = LocalContext.current
    GlassCard(Modifier.fillMaxWidth(), shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp)) {
        androidx.compose.foundation.layout.Row(
            Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            androidx.compose.material3.Icon(Icons.Outlined.Search, null, tint = c.inkSoft)
            androidx.compose.foundation.text.BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(color = c.ink, fontSize = 15.sp),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(GlassPalette.Gold),
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 12.dp),
                decorationBox = { inner ->
                    if (query.isEmpty()) Text(stringResource(R.string.nj_settings_search), color = c.inkSoft, fontSize = 15.sp)
                    inner()
                },
            )
            if (query.isNotEmpty())
                androidx.compose.material3.IconButton(onClick = { onQuery("") }) {
                    androidx.compose.material3.Icon(Icons.Outlined.Close, null, tint = c.inkSoft)
                }
        }
    }
    if (query.isBlank()) return
    val q = query.trim().lowercase()
    val hits =
        njSettingsIndex.filter { e ->
            val t = context.getString(e.title).lowercase()
            val d = if (e.desc != 0) context.getString(e.desc).lowercase() else ""
            t.contains(q) || d.contains(q)
        }
    GlassCard(Modifier.fillMaxWidth(), strong = true) {
        Column(Modifier.padding(6.dp)) {
            if (hits.isEmpty())
                Text(stringResource(R.string.nj_settings_none), color = c.inkSoft, fontSize = 14.sp, modifier = Modifier.padding(14.dp))
            hits.take(12).forEach { e ->
                GlassRow(
                    icon = if (e.route != null) Icons.Outlined.Tune else Icons.Outlined.Search,
                    tint = if (e.route != null) GlassTint.Slate else GlassTint.Gold,
                    title = stringResource(e.title),
                    subtitle = stringResource(e.section),
                ) {
                    onPick(e)
                }
            }
        }
    }
}
