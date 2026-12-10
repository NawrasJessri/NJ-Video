package com.junkfood.seal.ui.page.nj

import androidx.compose.material.icons.outlined.Celebration
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.LibraryMusic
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
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var ytdlpAuto by remember { mutableStateOf(YT_DLP_AUTO_UPDATE.getBoolean()) }
    var ytdlpVersion by remember { mutableStateOf(YT_DLP_VERSION.getString()) }
    var busy by remember { mutableStateOf(false) }
    var wifiOnly by remember { mutableStateOf(!CELLULAR_DOWNLOAD.getBoolean()) }
    var notify by remember { mutableStateOf(NOTIFICATION.getBoolean()) }
    var autoFolders by remember { mutableStateOf(NJ_AUTO_FOLDERS.getBoolean(true)) }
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

    Column(
        modifier =
            Modifier.fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(top = 10.dp, bottom = bottomPadding + 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlassPageTitle(stringResource(R.string.nj_tab_settings))

        GlassSectionTitle(stringResource(R.string.nj_section_look))
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(6.dp)) {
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
            }
        }

        GlassSectionTitle(stringResource(R.string.nj_section_downloads))
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(6.dp)) {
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
        }

        GlassSectionTitle(stringResource(R.string.nj_section_quick))
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(6.dp)) {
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
                Text(
                    "💡 " + stringResource(R.string.nj_quick_tips),
                    color = LocalGlassColors.current.inkSoft,
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        GlassSectionTitle(stringResource(R.string.nj_section_updates))
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(6.dp)) {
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
                        val release =
                            withContext(Dispatchers.IO) {
                                runCatching { UpdateUtil.checkForUpdate() }.getOrNull()
                            }
                        busy = false
                        if (release != null) {
                            NjBus.availableRelease.value = release
                            NjBus.showUpdateDialog.value = true
                        } else ToastUtil.makeToast(context.getString(R.string.nj_up_to_date))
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
        }

        GlassSectionTitle(stringResource(R.string.nj_section_family))
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(6.dp)) {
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
            }
        }

        GlassSectionTitle(stringResource(R.string.nj_section_backup))
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(6.dp)) {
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
        }

        GlassSectionTitle(stringResource(R.string.nj_section_more))
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(6.dp)) {
                GlassRow(
                    icon = Icons.Outlined.Lock,
                    tint = GlassTint.Navy,
                    title = stringResource(R.string.nj_vault),
                    subtitle = stringResource(R.string.nj_vault_desc),
                    onClick = onOpenVault,
                )
                GlassRow(
                    icon = Icons.Outlined.CleaningServices,
                    tint = GlassTint.Teal,
                    title = stringResource(R.string.nj_clean),
                    subtitle = stringResource(R.string.nj_clean_desc),
                    onClick = onOpenClean,
                )
                GlassRow(
                    icon = Icons.Outlined.Storage,
                    tint = GlassTint.Blue,
                    title = stringResource(R.string.nj_storage),
                    subtitle = stringResource(R.string.nj_storage_desc),
                    onClick = onOpenStorage,
                )
                GlassRow(
                    icon = Icons.Outlined.SettingsSuggest,
                    tint = GlassTint.Navy,
                    title = stringResource(R.string.nj_all_settings),
                    subtitle = stringResource(R.string.nj_all_settings_desc),
                    onClick = onOpenAllSettings,
                )
                GlassRow(
                    icon = Icons.Outlined.Share,
                    tint = GlassTint.Violet,
                    title = stringResource(R.string.nj_share_app) + if (NjBadge.earned()) "  🏅" else "",
                    subtitle =
                        if (NjBadge.earned()) stringResource(R.string.nj_badge_have)
                        else stringResource(R.string.nj_share_app_desc) + " · " + stringResource(R.string.nj_badge_progress, NjBadge.count(), NjBadge.GOAL),
                    onClick = { showShareApp = true },
                )
                var occOn by remember { mutableStateOf(NjOccasion.enabled()) }
                GlassRow(
                    icon = Icons.Outlined.Celebration,
                    tint = GlassTint.Gold,
                    title = stringResource(R.string.nj_occ_setting),
                    subtitle = stringResource(R.string.nj_occ_setting_desc),
                    checked = occOn,
                    onClick = { occOn = !occOn; NjOccasion.setEnabled(occOn) },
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
                GlassRow(
                    icon = Icons.Outlined.Info,
                    tint = GlassTint.Slate,
                    title = stringResource(R.string.nj_about),
                    onClick = onOpenAbout,
                )
            }
        }
    }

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
    if (showLang)
        NjChoiceDialog(
            title = stringResource(R.string.nj_language),
            options = listOf("" to stringResource(R.string.follow_system), "ar" to "العربية", "de" to "Deutsch", "en" to "English"),
            selected = currentLang,
            onDismiss = { showLang = false },
        ) {
            showLang = false
            currentLang = it
            NjAppLanguage.set(it)
            setLanguage(if (it.isEmpty()) null else Locale(it))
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
