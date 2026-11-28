package com.junkfood.seal.ui.page.nj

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
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var ytdlpAuto by remember { mutableStateOf(YT_DLP_AUTO_UPDATE.getBoolean()) }
    var ytdlpVersion by remember { mutableStateOf(YT_DLP_VERSION.getString()) }
    var busy by remember { mutableStateOf(false) }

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

        GlassSectionTitle(stringResource(R.string.nj_section_more))
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(6.dp)) {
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
                    title = stringResource(R.string.about),
                    onClick = onOpenAbout,
                )
            }
        }
    }
}
