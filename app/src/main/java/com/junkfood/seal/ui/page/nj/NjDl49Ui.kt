package com.junkfood.seal.ui.page.nj

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Environment
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassPageTitle
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.AUDIO_DIRECTORY
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateString
import com.junkfood.seal.util.ToastUtil
import com.junkfood.seal.util.VIDEO_DIRECTORY
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ───────────────────────── Papierkorb ─────────────────────────

@Composable
fun NjTrashPage(onBack: () -> Unit) {
    val c = LocalGlassColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tick by remember { mutableStateOf(0) }
    var items by remember { mutableStateOf<List<NjTrash.Item>>(emptyList()) }
    LaunchedEffect(tick) { items = withContext(Dispatchers.IO) { NjTrash.list(context).sortedByDescending { it.deletedAt } } }
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), tint = c.ink) }
                GlassPageTitle(stringResource(R.string.nj_trash), Modifier.weight(1f))
            }
            Text(stringResource(R.string.nj_trash_desc, NjTrash.DAYS), color = c.inkSoft, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 6.dp))
        }
        if (items.isEmpty())
            item { NjEmptyState(Icons.Outlined.DeleteOutline, com.junkfood.seal.ui.glass.GlassTint.Teal, stringResource(R.string.nj_trash_empty), null) }
        items(items, key = { it.file.absolutePath }) { it0 ->
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(it0.info.videoTitle, color = c.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        formatSize(it0.file.length()) + " · " + stringResource(R.string.nj_trash_days_left, it0.daysLeft),
                        color = c.inkSoft, fontSize = 12.sp,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            scope.launch {
                                val ok = NjTrash.restore(context, it0)
                                ToastUtil.makeToast(context.getString(if (ok) R.string.nj_trash_restored else R.string.nj_trash_restore_fail))
                                tick++
                            }
                        }) { Text("↩ " + stringResource(R.string.nj_trash_restore), color = GlassPalette.Teal, fontWeight = FontWeight.Bold) }
                        TextButton(onClick = { scope.launch { NjTrash.deleteForever(context, it0); tick++ } }) {
                            Text(stringResource(R.string.nj_trash_delete_now), color = Color(0xFFE0426B))
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────── Wo gespeichert? / Speicherort ─────────────────────────

/** Speicherort beim ersten Download wählen – danach nie wieder fragen, bis man ihn ändert. */
object NjSaveWhere {
    private const val KEY = "nj_save_where" // "" = noch nicht gefragt, nj, gallery, custom
    const val NJ = "nj"
    const val GALLERY = "gallery"
    const val CUSTOM = "custom"

    fun current(): String =
        runCatching { KEY.getString("").ifEmpty { if (PreferenceUtil.containsKey(VIDEO_DIRECTORY)) CUSTOM else "" } }.getOrDefault(NJ)

    fun asked(): Boolean = current().isNotEmpty()

    fun choose(where: String) {
        runCatching {
            when (where) {
                GALLERY -> {
                    val movies = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "NJ Video").apply { mkdirs() }
                    val music = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "NJ Video").apply { mkdirs() }
                    PreferenceUtil.encodeString(VIDEO_DIRECTORY, movies.absolutePath)
                    PreferenceUtil.encodeString(AUDIO_DIRECTORY, music.absolutePath)
                }
                NJ -> {
                    com.tencent.mmkv.MMKV.defaultMMKV().removeValuesForKeys(arrayOf(VIDEO_DIRECTORY, AUDIO_DIRECTORY))
                }
            }
            KEY.updateString(where)
            App.applyNjFolders()
        }
    }

    /** Nach „اختر مجلداً“ (Ordnerauswahl des Systems). */
    fun chooseCustom(uri: android.net.Uri) {
        runCatching {
            App.updateDownloadDir(uri, com.junkfood.seal.ui.page.settings.directory.Directory.VIDEO)
            App.updateDownloadDir(uri, com.junkfood.seal.ui.page.settings.directory.Directory.AUDIO)
            KEY.updateString(CUSTOM)
        }
    }

    fun label(context: Context): String =
        when (current()) {
            GALLERY -> context.getString(R.string.nj_where_gallery)
            CUSTOM -> readable(context, File(App.videoDownloadDir))
            else -> context.getString(R.string.nj_where_nj)
        }

    /** „الذاكرة الداخلية › Download › NJ Video“ statt /storage/emulated/0/… */
    fun readable(context: Context, f: File): String {
        val root = Environment.getExternalStorageDirectory().absolutePath
        val p = f.absolutePath
        return if (p.startsWith(root)) (listOf(context.getString(R.string.nj_where_internal)) + p.removePrefix(root).trim('/').split('/').filter { it.isNotEmpty() }).joinToString(" › ")
        else p
    }

    /** Ordner in der Dateien-App öffnen (wenn das Gerät es erlaubt). */
    fun openFolder(context: Context, dir: File): Boolean {
        val root = Environment.getExternalStorageDirectory().absolutePath
        if (!dir.absolutePath.startsWith(root)) return false
        val rel = dir.absolutePath.removePrefix(root).trim('/')
        val uri = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:$rel")
        val tries =
            listOf(
                Intent(Intent.ACTION_VIEW).setDataAndType(uri, DocumentsContract.Document.MIME_TYPE_DIR),
                Intent(Intent.ACTION_VIEW).setDataAndType(uri, "resource/folder"),
            )
        return tries.any { i ->
            runCatching { context.startActivity(i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
        }
    }
}

@Composable
fun NjSaveWhereDialog(onDismiss: () -> Unit, onDone: () -> Unit) {
    val c = LocalGlassColors.current
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) {
                NjSaveWhere.chooseCustom(uri)
                onDone()
            }
        }
    val now = NjSaveWhere.current()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("📁  " + stringResource(R.string.nj_where_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.nj_where_sub), color = c.inkSoft, fontSize = 13.sp)
                @Composable
                fun opt(emoji: String, title: Int, sub: Int, key: String, onClick: () -> Unit) {
                    val sel = now == key
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(if (sel) GlassPalette.Gold.copy(alpha = .16f) else c.glassStrong)
                            .border(1.dp, if (sel) GlassPalette.Gold else c.stroke, RoundedCornerShape(16.dp))
                            .clickable(onClick = onClick).padding(12.dp),
                    ) {
                        Text("$emoji  " + stringResource(title), color = c.ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(stringResource(sub), color = c.inkSoft, fontSize = 12.5.sp)
                    }
                }
                opt("🖼", R.string.nj_where_gallery, R.string.nj_where_gallery_sub, NjSaveWhere.GALLERY) { NjSaveWhere.choose(NjSaveWhere.GALLERY); onDone() }
                opt("📂", R.string.nj_where_nj, R.string.nj_where_nj_sub, NjSaveWhere.NJ) { NjSaveWhere.choose(NjSaveWhere.NJ); onDone() }
                opt("🗂", R.string.nj_where_custom, R.string.nj_where_custom_sub, NjSaveWhere.CUSTOM) { picker.launch(null) }
                Text(stringResource(R.string.nj_where_once), color = c.inkSoft, fontSize = 12.sp)
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** „أين حُفظ؟“ nach dem Download: lesbarer Ort, Ordner öffnen, Ort ändern. */
@Composable
fun NjWhereDialog(path: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var change by remember { mutableStateOf(false) }
    val f = File(path)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("📂  " + stringResource(R.string.nj_where_saved)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(f.name, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(NjSaveWhere.readable(context, f.parentFile ?: f), fontSize = 14.sp)
                TextButton(onClick = { change = true }) { Text("⚙ " + stringResource(R.string.nj_where_change)) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val ok = NjSaveWhere.openFolder(context, f.parentFile ?: f)
                if (!ok) FileUtil.createIntentForOpeningFile(path)?.let { runCatching { context.startActivity(it) } }
                onDismiss()
            }) { Text(stringResource(R.string.nj_where_open)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
    if (change) NjSaveWhereDialog(onDismiss = { change = false }) {
        change = false
        ToastUtil.makeToast(context.getString(R.string.nj_where_changed, NjSaveWhere.label(context)))
    }
}

// ───────────────────────── Ein Fenster für alle Fehler ─────────────────────────

@Composable
fun NjErrorsDialog(downloader: DownloaderV2, onDismiss: () -> Unit) {
    val c = LocalGlassColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val failed = downloader.getTaskStateMap().entries.filter { it.value.downloadState is Task.DownloadState.Error }
    val groups = failed.groupBy { NjError.of((it.value.downloadState as Task.DownloadState.Error).throwable) }
    if (failed.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }
    fun retryAll() {
        failed.forEach { (t, _) -> runCatching { downloader.restart(t) } }
        ToastUtil.makeToast(context.getString(R.string.nj_sky_retried, failed.size))
        onDismiss()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("⚠️  " + stringResource(R.string.nj_errs_title, failed.size)) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(groups.entries.toList(), key = { it.key.name }) { (err, list) ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFFE0426B).copy(alpha = .10f)).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("${list.size} × " + stringResource(err.reason), color = Color(0xFFE0426B), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("💡 " + stringResource(err.fix), color = c.ink, fontSize = 13.sp)
                        list.take(3).forEach { (t, st) ->
                            Text("• " + st.viewState.title.ifEmpty { t.url }, color = c.inkSoft, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (err != NjError.Network && err != NjError.Storage)
                            Text(
                                "🌐 " + stringResource(R.string.nj_web_open),
                                color = GlassPalette.Teal, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { NjWebActivity.open(context, list.first().key.url) }.padding(vertical = 4.dp),
                            )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                if (groups.keys.any { it.canUpdateTool }) {
                    busy = true
                    scope.launch {
                        withContext(Dispatchers.IO) { runCatching { com.junkfood.seal.util.UpdateUtil.updateYtDlp() } }
                        busy = false
                        retryAll()
                    }
                } else retryAll()
            }) { Text(if (busy) "⏳ " + stringResource(R.string.nj_err_updating) else "🔄 " + stringResource(R.string.nj_errs_retry_all)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

// ───────────────────────── WLAN → mobile Daten ─────────────────────────

/** 4.9.0: Wechsel vom WLAN zu mobilen Daten während eines Downloads → fragen (im Hintergrund: anhalten bis WLAN). */
object NjNetGuard {
    /** Anzahl laufender Downloads, wenn gefragt werden soll (0 = nichts). */
    val ask = MutableStateFlow(0)
    @Volatile private var lastUnmetered: Boolean? = null
    @Volatile var allowedThisSession = false
    @Volatile var foreground = false

    fun register(context: Context, downloader: () -> DownloaderV2) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        runCatching {
            cm.registerDefaultNetworkCallback(
                object : ConnectivityManager.NetworkCallback() {
                    override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                        val unmetered = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
                        val was = lastUnmetered
                        lastUnmetered = unmetered
                        if (was == true && !unmetered) onMetered(context, downloader())
                    }
                }
            )
        }
    }

    private fun running(d: DownloaderV2) =
        d.getTaskStateMap().entries.filter { (_, st) -> st.downloadState is Task.DownloadState.Running || st.downloadState is Task.DownloadState.FetchingInfo }

    private fun onMetered(context: Context, d: DownloaderV2) {
        if (allowedThisSession || com.junkfood.seal.util.CELLULAR_DOWNLOAD.getBoolean()) return
        val r = running(d)
        if (r.isEmpty()) return
        if (foreground) ask.value = r.size else pauseUntilWifi(context, d)
    }

    /** Laufende Downloads anhalten und in die WLAN-Warteliste legen (geht automatisch weiter). */
    fun pauseUntilWifi(context: Context, d: DownloaderV2) {
        val r = running(d)
        r.forEach { (t, _) -> runCatching { d.cancel(t) } }
        r.groupBy { it.key.preferences.extractAudio }.forEach { (audio, list) ->
            NjLater.add(context, list.map { it.key.url }, audio, NjQuality.entries.firstOrNull { it.code == list.first().key.preferences.videoResolution } ?: NjQuality.Q720, NjLater.MODE_WIFI)
        }
        r.forEach { (t, _) -> runCatching { d.remove(t) } }
        ToastUtil.makeToast(context.getString(R.string.nj_net_paused))
        ask.value = 0
    }
}

@Composable
fun NjNetGuardDialog(downloader: DownloaderV2) {
    val context = LocalContext.current
    val n by NjNetGuard.ask.collectAsState()
    if (n <= 0) return
    AlertDialog(
        onDismissRequest = {},
        title = { Text("📶  " + stringResource(R.string.nj_net_title)) },
        text = { Text(stringResource(R.string.nj_net_body, n)) },
        confirmButton = {
            TextButton(onClick = { NjNetGuard.allowedThisSession = true; NjNetGuard.ask.value = 0 }) { Text(stringResource(R.string.nj_net_continue)) }
        },
        dismissButton = { TextButton(onClick = { NjNetGuard.pauseUntilWifi(context, downloader) }) { Text(stringResource(R.string.nj_net_wait)) } },
    )
}
