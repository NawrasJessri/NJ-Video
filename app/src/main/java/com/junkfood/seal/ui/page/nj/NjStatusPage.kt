package com.junkfood.seal.ui.page.nj

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassIcon
import com.junkfood.seal.ui.glass.GlassPageTitle
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassPrimaryButton
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateString
import com.junkfood.seal.util.ToastUtil
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Quelle der Status: WhatsApp oder WhatsApp Business (oder bereits gespeicherte). */
enum class NjStatusSource(val pkg: String, val legacy: String, val modern: String, val key: String) {
    WhatsApp("com.whatsapp", "WhatsApp/Media/.Statuses", "Android/media/com.whatsapp/WhatsApp/Media/.Statuses", "nj_status_uri_wa"),
    Business(
        "com.whatsapp.w4b",
        "WhatsApp Business/Media/.Statuses",
        "Android/media/com.whatsapp.w4b/WhatsApp Business/Media/.Statuses",
        "nj_status_uri_w4b",
    ),
}

data class NjStatusItem(val name: String, val uri: Uri, val isVideo: Boolean, val modified: Long)

object NjStatuses {
    fun savedDir() = File(App.videoDownloadDir, "WhatsApp Status").apply { mkdirs() }

    fun installed(context: Context, s: NjStatusSource) = runCatching { context.packageManager.getPackageInfo(s.pkg, 0) }.isSuccess

    fun initialUri(s: NjStatusSource): Uri {
        val path = if (Build.VERSION.SDK_INT >= 30) s.modern else s.legacy
        return DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:$path")
    }

    fun treeUri(context: Context, s: NjStatusSource): Uri? {
        val str = runCatching { s.key.getString() }.getOrDefault("")
        if (str.isEmpty()) return null
        val uri = Uri.parse(str)
        val granted = context.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }
        return uri.takeIf { granted }
    }

    fun grant(context: Context, s: NjStatusSource, uri: Uri) {
        runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        s.key.updateString(uri.toString())
    }

    private val media = setOf("jpg", "jpeg", "png", "webp", "mp4", "3gp", "gif")

    /**
     * 4.10.1: Wurde ein übergeordneter Ordner gewählt (z. B. „Android/media/com.whatsapp“ oder „WhatsApp“),
     * den Ordner „.Statuses“ darin suchen – nur entlang der bekannten WhatsApp-Pfade, nie den ganzen Speicher.
     */
    private val waPath = setOf("Android", "media", "com.whatsapp", "com.whatsapp.w4b", "WhatsApp", "WhatsApp Business", "Media")

    fun statusDir(context: Context, tree: Uri): DocumentFile? {
        val root = DocumentFile.fromTreeUri(context, tree) ?: return null
        if (root.name == ".Statuses") return root
        var level = listOf(root)
        repeat(5) {
            val next = mutableListOf<DocumentFile>()
            for (d in level) for (f in runCatching { d.listFiles() }.getOrDefault(emptyArray())) {
                if (!f.isDirectory) continue
                if (f.name == ".Statuses") return f
                if (f.name in waPath) next += f
            }
            if (next.isEmpty()) return root
            level = next
        }
        return root
    }

    fun list(context: Context, tree: Uri): List<NjStatusItem> =
        runCatching {
                statusDir(context, tree)?.listFiles().orEmpty().mapNotNull { f ->
                    val name = f.name ?: return@mapNotNull null
                    val ext = name.substringAfterLast('.', "").lowercase()
                    if (!f.isFile || ext !in media) return@mapNotNull null
                    NjStatusItem(name, f.uri, ext == "mp4" || ext == "3gp", f.lastModified())
                }
            }
            .getOrDefault(emptyList())
            .sortedByDescending { it.modified }

    fun saved(): List<NjStatusItem> =
        listOf(savedDir(), fallbackDir(true), fallbackDir(false)).flatMap { d -> d.listFiles().orEmpty().toList() }
            .filter { it.isFile && it.extension.lowercase() in media }.distinctBy { it.name }.map {
            NjStatusItem(it.name, Uri.fromFile(it), it.extension.lowercase() in setOf("mp4", "3gp"), it.lastModified())
        }.sortedByDescending { it.modified }

    /** 3.4.1: gespeicherte Facebook-/Instagram-Storys (Videos im Ordner, Fotos in Pictures/NJ Video). */
    fun stories(context: Context, site: String): List<NjStatusItem> {
        val vids = File(App.videoDownloadDir, site).listFiles().orEmpty().filter { it.isFile && it.extension.lowercase() in media }.map {
            NjStatusItem(it.name, Uri.fromFile(it), it.extension.lowercase() in setOf("mp4", "3gp"), it.lastModified())
        }
        val pics = runCatching {
            val out = mutableListOf<NjStatusItem>()
            val col = android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            context.contentResolver.query(
                col,
                arrayOf(android.provider.MediaStore.Images.Media._ID, android.provider.MediaStore.Images.Media.DISPLAY_NAME, android.provider.MediaStore.Images.Media.DATE_MODIFIED),
                "${android.provider.MediaStore.Images.Media.DISPLAY_NAME} LIKE ?", arrayOf("$site Story %"), null,
            )?.use { cur ->
                while (cur.moveToNext()) {
                    out += NjStatusItem(cur.getString(1), android.content.ContentUris.withAppendedId(col, cur.getLong(0)), false, cur.getLong(2) * 1000)
                }
            }
            out
        }.getOrDefault(emptyList())
        return (vids + pics).sortedByDescending { it.modified }
    }

    /** Alles Gespeicherte: WhatsApp-Status + Facebook-/Instagram-Storys. */
    fun allSaved(context: Context): List<NjStatusItem> =
        (saved() + stories(context, "Facebook") + stories(context, "Instagram")).sortedByDescending { it.modified }

    /** 4.10.1: Ersatzordner, falls der Download-Ordner nicht beschreibbar ist (eigener Ordner/SD-Karte). */
    private fun fallbackDir(isVideo: Boolean) =
        File(
            Environment.getExternalStoragePublicDirectory(if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES),
            "NJ Video/WhatsApp Status",
        )

    private fun savedFile(item: NjStatusItem): File? =
        listOf(File(savedDir(), item.name), File(fallbackDir(item.isVideo), item.name)).firstOrNull { it.exists() && it.length() > 0 }

    fun isSaved(item: NjStatusItem) = savedFile(item) != null

    private fun copyTo(context: Context, item: NjStatusItem, out: File): File? =
        runCatching {
                out.parentFile?.mkdirs()
                val ok = context.contentResolver.openInputStream(item.uri)?.use { input -> out.outputStream().use { input.copyTo(it) } } != null
                if (!ok || out.length() == 0L) { out.delete(); return null }
                MediaScannerConnection.scanFile(context, arrayOf(out.absolutePath), null, null)
                out
            }
            .onFailure { out.delete() }
            .getOrNull()

    /** 4.10.1: gibt null zurück, wenn nichts gespeichert wurde (vorher meldete die Seite trotzdem „gespeichert“). */
    fun save(context: Context, item: NjStatusItem): File? =
        savedFile(item)
            ?: copyTo(context, item, File(savedDir(), item.name))
            ?: copyTo(context, item, File(fallbackDir(item.isVideo), item.name))
            ?: saveViaMediaStore(context, item)

    /** Letzter Weg (Android 10+): über MediaStore – braucht keine Schreibrechte auf Ordner. */
    private fun saveViaMediaStore(context: Context, item: NjStatusItem): File? {
        if (Build.VERSION.SDK_INT < 29) return null
        return runCatching {
                val resolver = context.contentResolver
                val col =
                    if (item.isVideo) android.provider.MediaStore.Video.Media.getContentUri(android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    else android.provider.MediaStore.Images.Media.getContentUri(android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val rel = (if (item.isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES) + "/NJ Video/WhatsApp Status"
                val values = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, item.name)
                    put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, rel)
                }
                val dest = resolver.insert(col, values) ?: return null
                val ok = resolver.openInputStream(item.uri)?.use { i -> resolver.openOutputStream(dest)?.use { o -> i.copyTo(o) } } != null
                if (!ok) { resolver.delete(dest, null, null); return null }
                File(fallbackDir(item.isVideo), item.name)
            }
            .getOrNull()
    }

    /** Datei zum Teilen: gespeicherte Kopie (wird bei Bedarf angelegt). */
    fun shareFile(context: Context, item: NjStatusItem): String? =
        if (item.uri.scheme == "file") item.uri.path else save(context, item)?.absolutePath

    fun videoThumb(context: Context, uri: Uri): Pair<Bitmap?, Long> =
        runCatching {
                MediaMetadataRetriever().run {
                    setDataSource(context, uri)
                    val d = extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    val b =
                        if (Build.VERSION.SDK_INT >= 27) getScaledFrameAtTime(500_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 320, 480)
                        else getFrameAtTime(500_000)
                    release()
                    b to d
                }
            }
            .getOrDefault(null to 0L)
}

@Composable
fun NjStatusPage(bottomPadding: androidx.compose.ui.unit.Dp, onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val scope = rememberCoroutineScope()
    // 3.4.1: 0 = WhatsApp (inkl. Business), 1 = Facebook, 2 = Instagram, 3 = gespeichert
    var tab by remember { mutableIntStateOf(0) }
    var refresh by remember { mutableIntStateOf(0) }
    var savedTick by remember { mutableIntStateOf(0) }
    var preview by remember { mutableStateOf<NjStatusItem?>(null) }
    // WhatsApp und WhatsApp Business zusammen in einer Liste (keine eigene Business-Mappe mehr)
    val installedSources = remember { NjStatusSource.entries.filter { NjStatuses.installed(context, it) } }
    val trees = remember(tab, refresh) { installedSources.associateWith { NjStatuses.treeUri(context, it) } }
    val needAccess = if (tab == 0) installedSources.firstOrNull { trees[it] == null } else null
    val tree = if (tab == 0) trees.values.firstOrNull { it != null } else null
    val source = if (tab == 0) needAccess ?: installedSources.firstOrNull() else null
    var pickFor by remember { mutableStateOf<NjStatusSource?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        refresh++
        runCatching { NjStatusAuto.runNow(context) }
    }

    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            val s = pickFor
            if (uri != null && s != null) {
                NjStatuses.grant(context, s, uri)
                scope.launch {
                    // 4.10.1: „.Statuses“ wird auch in übergeordneten Ordnern gefunden – Hinweis nur, wenn er fehlt
                    val found = withContext(Dispatchers.IO) { NjStatuses.statusDir(context, uri)?.name == ".Statuses" }
                    if (!found) ToastUtil.makeToast(R.string.nj_status_wrong_folder)
                    refresh++
                }
            }
        }

    val items by
        produceState(emptyList<NjStatusItem>(), tab, tree, refresh, savedTick) {
            value = withContext(Dispatchers.IO) {
                when (tab) {
                    0 -> trees.values.filterNotNull().flatMap { NjStatuses.list(context, it) }.distinctBy { it.name }.sortedByDescending { it.modified }
                    1 -> NjStatuses.stories(context, "Facebook")
                    2 -> NjStatuses.stories(context, "Instagram")
                    else -> NjStatuses.allSaved(context)
                }
            }
        }
    var kind by remember { mutableIntStateOf(0) } // 0 = alle, 1 = Fotos, 2 = Videos
    val photos = items.count { !it.isVideo }
    val videos = items.size - photos
    val shown = when (kind) { 1 -> items.filter { !it.isVideo }; 2 -> items.filter { it.isVideo }; else -> items }
    val unsaved = if (tab != 0) 0 else shown.count { !NjStatuses.isSaved(it) }.also { savedTick.let { } }

    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = bottomPadding + 70.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(span = { GridItemSpan(3) }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (onBack != null)
                        androidx.compose.material3.IconButton(onClick = onBack) {
                            androidx.compose.material3.Icon(
                                Icons.AutoMirrored.Outlined.ArrowBack,
                                stringResource(R.string.back),
                                tint = c.ink,
                            )
                        }
                    GlassIcon(Icons.Outlined.ChatBubbleOutline, GlassTint.Green)
                    Column(Modifier.weight(1f)) {
                        GlassPageTitle(stringResource(R.string.nj_status_page))
                        if (items.isNotEmpty())
                            Text(
                                if (tab != 0) stringResource(R.string.nj_status_saved_count, items.size)
                                else stringResource(R.string.nj_status_count, items.size),
                                color = c.inkSoft, fontSize = 12.sp,
                            )
                    }
                    IconButton(onClick = { refresh++ }) { Icon(Icons.Outlined.Refresh, stringResource(R.string.nj_refresh), tint = c.inkSoft) }
                }
            }
            item(span = { GridItemSpan(3) }) { NjStatusTabs(tab) { tab = it; kind = 0 } }
            if (tab == 1 || tab == 2)
                item(span = { GridItemSpan(3) }) { NjStorySitePanel(instagram = tab == 2, hasItems = items.isNotEmpty()) }
            if (tab == 0 && tree != null)
                item(span = { GridItemSpan(3) }) {
                    var auto by remember { mutableStateOf(NjStatusAuto.enabled()) }
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.chip)
                            .clickable { auto = !auto; NjStatusAuto.set(context, auto); if (auto) NjStatusAuto.runNow(context) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.nj_status_auto), color = c.ink, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                            Text(stringResource(R.string.nj_status_auto_hint), color = c.inkSoft, fontSize = 11.sp)
                            if (auto) {
                                val last = remember(refresh, savedTick) { NjStatusAuto.lastRun() }
                                Text(
                                    when {
                                        last == null -> stringResource(R.string.nj_status_auto_never)
                                        last.error == "no_access" -> stringResource(R.string.nj_status_auto_noaccess)
                                        last.error.isNotEmpty() -> stringResource(R.string.nj_status_auto_error, last.error)
                                        else -> stringResource(
                                            R.string.nj_status_auto_last,
                                            java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(last.time)),
                                            last.found, last.saved,
                                        )
                                    },
                                    color = if (last?.error?.isNotEmpty() == true) GlassTint.Rose.c2 else GlassTint.Green.c2,
                                    fontSize = 11.5.sp, fontWeight = FontWeight.Bold,
                                )
                                if (!NjStatusAuto.batteryOk(context))
                                    Text(
                                        "🔋 " + stringResource(R.string.nj_status_auto_battery),
                                        color = GlassPalette.Gold, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(10.dp)).background(c.chip)
                                            .clickable { NjStatusAuto.requestBattery(context) }.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                            }
                        }
                        androidx.compose.material3.Switch(
                            checked = auto,
                            onCheckedChange = { auto = it; NjStatusAuto.set(context, it); if (it) NjStatusAuto.runNow(context) },
                            colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = GlassTint.Green.c2, checkedThumbColor = Color.White),
                        )
                    }
                }
            if (items.isNotEmpty())
                item(span = { GridItemSpan(3) }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            stringResource(R.string.nj_all) + "  " + items.size,
                            "🖼️ " + stringResource(R.string.nj_status_photos) + "  " + photos,
                            "🎬 " + stringResource(R.string.nj_status_videos) + "  " + videos,
                        ).forEachIndexed { i, label ->
                            val sel = kind == i
                            Text(
                                label,
                                color = if (sel) Color.White else c.ink,
                                fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp, textAlign = TextAlign.Center, maxLines = 1,
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                    .background(if (sel) GlassTint.Green.c2 else c.chip)
                                    .clickable { kind = i }.padding(vertical = 7.dp),
                            )
                        }
                    }
                }
            if (tab == 0 && installedSources.isEmpty())
                item(span = { GridItemSpan(3) }) { InfoCard(stringResource(R.string.nj_status_not_installed), null, null) }
            else if (tab == 0 && tree == null && needAccess != null)
                item(span = { GridItemSpan(3) }) {
                    InfoCard(stringResource(R.string.nj_status_access_desc), stringResource(R.string.nj_status_access_btn)) {
                        pickFor = needAccess; picker.launch(NjStatuses.initialUri(needAccess))
                    }
                }
            else if (tab == 0 && needAccess != null)
                // WhatsApp Business zusätzlich installiert → dezenter Hinweis statt eigener Mappe
                item(span = { GridItemSpan(3) }) {
                    Text(
                        "➕ " + stringResource(R.string.nj_status_add_w4b),
                        color = GlassTint.Green.c2, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.chip)
                            .clickable { pickFor = needAccess; picker.launch(NjStatuses.initialUri(needAccess)) }.padding(vertical = 8.dp),
                    )
                }
            if (items.isEmpty() && (tab == 3 || (tab == 0 && tree != null)))
                item(span = { GridItemSpan(3) }) {
                    InfoCard(
                        stringResource(if (tab == 3) R.string.nj_status_saved_empty else R.string.nj_status_empty),
                        if (tab == 3) null else stringResource(R.string.nj_status_change_folder),
                    ) { source?.let { pickFor = it; picker.launch(NjStatuses.initialUri(it)) } }
                }
            items(shown, key = { it.uri.toString() }) { item ->
                StatusTile(item, saved = tab != 0 || NjStatuses.isSaved(item), savedTick = savedTick, onOpen = { preview = item }) {
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { NjStatuses.save(context, item) } != null
                        savedTick++
                        ToastUtil.makeToast(if (ok) R.string.nj_status_saved_toast else R.string.nj_status_save_failed)
                    }
                }
            }
            if (items.isNotEmpty())
                item(span = { GridItemSpan(3) }) {
                    Text(
                        stringResource(R.string.nj_status_hint),
                        color = c.inkSoft, fontSize = 11.5.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    )
                }
        }

        if (unsaved > 0)
            GlassPrimaryButton(
                stringResource(R.string.nj_status_save_all, unsaved),
                Modifier.align(Alignment.BottomCenter).padding(bottom = bottomPadding + 6.dp),
                tint = GlassTint.Green,
                icon = Icons.Outlined.Download,
            ) {
                scope.launch {
                    val n = withContext(Dispatchers.IO) { shown.filterNot { NjStatuses.isSaved(it) }.count { NjStatuses.save(context, it) != null } }
                    savedTick++
                    if (n == 0) ToastUtil.makeToast(R.string.nj_status_save_failed)
                    else ToastUtil.makeToast(context.getString(R.string.nj_status_saved_n, n))
                }
            }
    }

    preview?.let { item ->
        StatusPreview(
            item = item,
            onDismiss = { preview = null },
            onSave = {
                scope.launch {
                    val ok = withContext(Dispatchers.IO) { NjStatuses.save(context, item) } != null
                    savedTick++
                    ToastUtil.makeToast(if (ok) R.string.nj_status_saved_toast else R.string.nj_status_save_failed)
                }
            },
            onVault = {
                scope.launch {
                    if (!NjLock.hasPin()) { ToastUtil.makeToast(R.string.nj_vault_need_pin); return@launch }
                    val ok = withContext(Dispatchers.IO) {
                        val tmp = java.io.File(context.cacheDir, item.name)
                        runCatching { context.contentResolver.openInputStream(item.uri)?.use { i -> tmp.outputStream().use { i.copyTo(it) } } }
                        NjVault.add(context, tmp).also { tmp.delete() }
                    }
                    ToastUtil.makeToast(if (ok) R.string.nj_vault_moved else R.string.nj_tool_failed)
                }
            },
            onShare = { wa ->
                scope.launch {
                    val path = withContext(Dispatchers.IO) { NjStatuses.shareFile(context, item) } ?: return@launch
                    savedTick++
                    njShare(context, path, whatsapp = wa)
                }
            },
        )
    }
}

@Composable
private fun InfoCard(text: String, button: String?, onClick: (() -> Unit)?) {
    val c = LocalGlassColors.current
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            GlassIcon(Icons.Outlined.FolderOpen, GlassTint.Green, size = 56.dp)
            Text(text, color = c.ink, fontSize = 14.sp, textAlign = TextAlign.Center, lineHeight = 21.sp)
            if (button != null && onClick != null) GlassPrimaryButton(button, Modifier.fillMaxWidth(), tint = GlassTint.Green, onClick = onClick)
        }
    }
}

@Composable
private fun StatusTile(item: NjStatusItem, saved: Boolean, savedTick: Int, onOpen: () -> Unit, onSave: () -> Unit) {
    val context = LocalContext.current
    val thumb by
        produceState<Pair<Bitmap?, Long>>(null to 0L, item.uri) {
            if (item.isVideo) value = withContext(Dispatchers.IO) { NjStatuses.videoThumb(context, item.uri) }
        }
    Box(
        Modifier.aspectRatio(9f / 14f).clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF355C9A), GlassPalette.Navy)))
            .clickable(onClick = onOpen)
    ) {
        if (item.isVideo) thumb.first?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        else AsyncImageImpl(model = item.uri, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (item.isVideo) {
            Icon(Icons.Outlined.PlayArrow, null, tint = Color.White.copy(alpha = .9f), modifier = Modifier.align(Alignment.Center).size(30.dp))
            if (thumb.second > 0)
                Text(
                    fmtTime(thumb.second), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp).clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = .35f)).padding(horizontal = 6.dp, vertical = 1.dp),
                )
        }
        val isSaved = saved || (savedTick >= 0 && NjStatuses.isSaved(item))
        Box(
            Modifier.align(Alignment.BottomEnd).padding(6.dp).size(30.dp).clip(RoundedCornerShape(10.dp))
                .background(if (isSaved) GlassTint.Green.c2 else Color.White.copy(alpha = .88f))
                .clickable(enabled = !isSaved, onClick = onSave),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (isSaved) Icons.Outlined.Check else Icons.Outlined.Download,
                stringResource(R.string.nj_save),
                tint = if (isSaved) Color.White else GlassPalette.Navy,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun StatusPreview(item: NjStatusItem, onDismiss: () -> Unit, onSave: () -> Unit, onShare: (whatsapp: Boolean) -> Unit, onVault: () -> Unit) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (item.isVideo) {
                val player = remember {
                    ExoPlayer.Builder(context).build().apply {
                        setMediaItem(MediaItem.fromUri(item.uri))
                        repeatMode = Player.REPEAT_MODE_ONE
                        prepare()
                        play()
                    }
                }
                DisposableEffect(Unit) { onDispose { player.release() } }
                AndroidView(factory = { PlayerView(it).apply { this.player = player } }, modifier = Modifier.fillMaxSize())
            } else AsyncImageImpl(model = item.uri, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)

            IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp)) {
                Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = Color.White)
            }
            IconButton(onClick = onVault, modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(8.dp)) {
                Icon(androidx.compose.material.icons.Icons.Outlined.Lock, stringResource(R.string.nj_tool_vault), tint = Color.White)
            }
            Row(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GlassPrimaryButton(stringResource(R.string.nj_save), Modifier.weight(1f), tint = GlassTint.Green, icon = Icons.Outlined.Download, stacked = true, onClick = onSave)
                GlassPrimaryButton(stringResource(R.string.share), Modifier.weight(1f), tint = GlassTint.Violet, icon = Icons.Outlined.Share, stacked = true) { onShare(false) }
                GlassPrimaryButton(stringResource(R.string.nj_status_repost), Modifier.weight(1f), tint = GlassTint.Teal, icon = androidx.compose.material.icons.Icons.Outlined.Repeat, stacked = true) { onShare(true) }
            }

        }
    }
}

/** 4.10.1/4.11.0: „Warum erscheinen keine Status?“ – Prüfung Schritt für Schritt (Einstellungen → Über). */
object NjStatusDiag {
    data class Line(val state: Int, val text: String) // 1 = gut, 0 = Hinweis, -1 = Problem

    fun run(context: Context): List<Line> {
        val r = context.resources
        val out = mutableListOf<Line>()
        val installed = NjStatusSource.entries.filter { NjStatuses.installed(context, it) }
        if (installed.isEmpty()) {
            out += Line(-1, r.getString(R.string.nj_diag_not_installed))
            return out
        }
        installed.forEach { s ->
            val name = if (s == NjStatusSource.Business) "WhatsApp Business" else "WhatsApp"
            out += Line(1, r.getString(R.string.nj_diag_installed, name))
            val tree = NjStatuses.treeUri(context, s)
            if (tree == null) {
                out += Line(-1, r.getString(R.string.nj_diag_no_access, name))
                return@forEach
            }
            out += Line(1, r.getString(R.string.nj_diag_access, name))
            val dir = runCatching { NjStatuses.statusDir(context, tree) }.getOrNull()
            if (dir?.name != ".Statuses") {
                out += Line(-1, r.getString(R.string.nj_diag_wrong_folder, dir?.name ?: "?"))
                return@forEach
            }
            out += Line(1, r.getString(R.string.nj_diag_folder_ok))
            val n = NjStatuses.list(context, tree).size
            out += if (n > 0) Line(1, r.getString(R.string.nj_diag_files, n)) else Line(0, r.getString(R.string.nj_diag_empty))
        }
        val probe = File(NjStatuses.savedDir(), ".nj_probe")
        val writable = runCatching { probe.writeText("ok"); probe.delete(); true }.getOrDefault(false)
        out += if (writable) Line(1, r.getString(R.string.nj_diag_save_ok)) else Line(0, r.getString(R.string.nj_diag_save_fallback))
        out += Line(0, "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        return out
    }
}

@Composable
fun NjStatusDiagDialog(onDismiss: () -> Unit, onOpenStatus: () -> Unit) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val lines by produceState<List<NjStatusDiag.Line>?>(null) { value = withContext(Dispatchers.IO) { NjStatusDiag.run(context) } }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.nj_diag_title), fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val l = lines
                if (l == null) Text(stringResource(R.string.nj_diag_running), color = c.inkSoft)
                else l.forEach { line ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(when (line.state) { 1 -> "✅"; 0 -> "ℹ️"; else -> "❌" }, fontSize = 14.sp)
                        Text(line.text, color = c.ink, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { onDismiss(); onOpenStatus() }) {
                Text(stringResource(R.string.nj_diag_open), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = {
                val text = lines.orEmpty().joinToString("\n") { (if (it.state == 1) "✅ " else if (it.state == 0) "ℹ️ " else "❌ ") + it.text }
                val cm = context.getSystemService(android.content.ClipboardManager::class.java)
                cm?.setPrimaryClip(android.content.ClipData.newPlainText("NJ Video", text))
                ToastUtil.makeToast(R.string.nj_diag_copied)
            }) { Text(stringResource(R.string.nj_diag_copy)) }
        },
    )
}
