package com.junkfood.seal.ui.page

import androidx.compose.runtime.collectAsState
import com.junkfood.seal.ui.page.nj.NjBus

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.junkfood.seal.R
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.ToastUtil
import com.junkfood.seal.util.UpdateUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AppUpdater() {

    val context = LocalContext.current

    var showUpdateDialog by rememberSaveable { mutableStateOf(false) }
    var currentDownloadStatus by remember {
        mutableStateOf(UpdateUtil.DownloadStatus.NotYet as UpdateUtil.DownloadStatus)
    }
    val scope = rememberCoroutineScope()
    var updateJob by remember { mutableStateOf<Job?>(null) }
    var release by remember { mutableStateOf(UpdateUtil.Release()) }
    val settings =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            UpdateUtil.installLatestApk()
        }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { result ->
            if (result) {
                UpdateUtil.installLatestApk()
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    if (!context.packageManager.canRequestPackageInstalls())
                        settings.launch(
                            Intent(
                                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:${context.packageName}"),
                            )
                        )
                    else UpdateUtil.installLatestApk()
                }
            }
        }

    LaunchedEffect(Unit) {
        // Hinweis auf neue Version: immer prüfen (sofern Netz verfügbar);
        // den Dialog nur automatisch öffnen, wenn „Automatisch aktualisieren“ aktiv ist.
        if (!PreferenceUtil.isNetworkAvailableForDownload() || com.junkfood.seal.App.isFDroidBuild())
            return@LaunchedEffect
        withContext(Dispatchers.IO) {
            runCatching {
                    UpdateUtil.checkForUpdate()?.let {
                        release = it
                        NjBus.availableRelease.value = it
                        if (PreferenceUtil.isAutoUpdateEnabled()) showUpdateDialog = true
                    }
                }
                .onFailure { it.printStackTrace() }
        }
    }

    val startUpdate: () -> Unit = {
                updateJob =
                    scope.launch(Dispatchers.IO) {
                        runCatching {
                                UpdateUtil.downloadApk(release = release).collect { downloadStatus
                                    ->
                                    currentDownloadStatus = downloadStatus
                                    if (downloadStatus is UpdateUtil.DownloadStatus.Finished) {
                                        launcher.launch(
                                            Manifest.permission.REQUEST_INSTALL_PACKAGES
                                        )
                                    }
                                }
                            }
                            .onFailure {
                                it.printStackTrace()
                                currentDownloadStatus = UpdateUtil.DownloadStatus.NotYet
                                ToastUtil.makeToastSuspend(
                                    context.getString(R.string.app_update_failed)
                                )
                                return@launch
                            }
                    }
    }

    val requestDialog by NjBus.showUpdateDialog.collectAsState()
    LaunchedEffect(requestDialog) {
        if (requestDialog) {
            NjBus.availableRelease.value?.let {
                release = it
                showUpdateDialog = true
                // Ein Tipp auf den Hinweis: Download startet sofort, danach Installation
                if (NjBus.oneTapUpdate.value && updateJob?.isActive != true) startUpdate()
            }
            NjBus.oneTapUpdate.value = false
            NjBus.showUpdateDialog.value = false
        }
    }

    if (showUpdateDialog) {
        UpdateDialogImpl(
            onDismissRequest = {
                showUpdateDialog = false
                updateJob?.cancel()
            },
            title = release.name.toString(),
            onConfirmUpdate = startUpdate,
            releaseNote = release.body.toString(),
            downloadStatus = currentDownloadStatus,
        )
    }
}
