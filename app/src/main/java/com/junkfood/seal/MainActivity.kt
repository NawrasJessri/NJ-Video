package com.junkfood.seal

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import com.junkfood.seal.App.Companion.context
import com.junkfood.seal.ui.common.LocalDarkTheme
import com.junkfood.seal.ui.common.SettingsProvider
import com.junkfood.seal.ui.page.AppEntry
import com.junkfood.seal.ui.page.nj.NjBus
import com.junkfood.seal.ui.page.nj.NjLock
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.matchUrlFromSharedText
import com.junkfood.seal.util.setLanguage
import kotlinx.coroutines.runBlocking
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.compose.KoinContext

class MainActivity : AppCompatActivity() {
    private val dialogViewModel: DownloadDialogViewModel by viewModel()

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT < 33) {
            runBlocking { setLanguage(PreferenceUtil.getLocaleFromPreference()) }
        }
        enableEdgeToEdge()

        context = this.baseContext
        if (savedInstanceState == null) {
            intent?.getSharedURL()?.let { NjBus.sharedUrl.value = it }
            if (intent?.getBooleanExtra("nj_open_status", false) == true) NjBus.openStatus.value = true
            intent?.let(::njExtras)
            runCatching { NjBubbleService.restore(this) }
        }
        setContent {
            KoinContext {
                val windowSizeClass = calculateWindowSizeClass(this)
                SettingsProvider(windowWidthSizeClass = windowSizeClass.widthSizeClass) {
                    SealTheme(
                        darkTheme = LocalDarkTheme.current.isDarkTheme(),
                        isHighContrastModeEnabled = LocalDarkTheme.current.isHighContrastModeEnabled,
                    ) {
                        AppEntry(dialogViewModel = dialogViewModel)
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        NjLock.onBackground()
        com.junkfood.seal.ui.page.nj.NjNetGuard.foreground = false
    }

    override fun onStart() {
        super.onStart()
        NjLock.onForeground()
        com.junkfood.seal.ui.page.nj.NjNetGuard.foreground = true
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra("nj_open_status", false)) NjBus.openStatus.value = true
        njExtras(intent)
        val url = intent.getSharedURL()
        if (url != null) {
            NjBus.sharedUrl.value = url
        }
    }

    /** Knöpfe aus der Fertig-Benachrichtigung (3.2.0) */
    private fun njExtras(intent: Intent) {
        if (intent.getBooleanExtra("nj_open_downloads", false)) NjBus.openDownloads.value = true
        intent.getStringExtra("nj_split_path")?.let { NjBus.splitPath.value = it }
        if (intent.getBooleanExtra(com.junkfood.seal.ui.page.nj.NjMusicService.EXTRA_OPEN_MUSIC, false)) NjBus.openMusic.value = true
        intent.removeExtra(com.junkfood.seal.ui.page.nj.NjMusicService.EXTRA_OPEN_MUSIC)
        intent.getStringExtra("nj_play_path")?.let { NjBus.playerItem.value = it to java.io.File(it).nameWithoutExtension }
        if (intent.getBooleanExtra(com.junkfood.seal.ui.page.nj.NjUpdate.EXTRA_INSTALL, false)) {
            intent.removeExtra(com.junkfood.seal.ui.page.nj.NjUpdate.EXTRA_INSTALL)
            com.junkfood.seal.ui.page.nj.NjUpdate.clearNotification(this)
            com.junkfood.seal.ui.page.nj.NjUpdate.install(this)
        }
        intent.removeExtra("nj_open_downloads")
        intent.removeExtra("nj_split_path")
        intent.removeExtra("nj_play_path")
    }

    private fun Intent.getSharedURL(): String? {
        val intent = this

        return when (intent.action) {
            Intent.ACTION_VIEW -> {
                intent.dataString
            }

            Intent.ACTION_SEND -> {
                intent.getStringExtra(Intent.EXTRA_TEXT)?.let { sharedContent ->
                    intent.removeExtra(Intent.EXTRA_TEXT)
                    matchUrlFromSharedText(sharedContent).also { matchedUrl ->
                        if (sharedUrlCached != matchedUrl) {
                            sharedUrlCached = matchedUrl
                        }
                    }
                }
            }

            else -> {
                null
            }
        }
    }

    companion object {
        private const val TAG = "MainActivity"
        private var sharedUrlCached = ""
    }
}
