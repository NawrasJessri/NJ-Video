package com.junkfood.seal.ui.page.nj

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassIcon
import com.junkfood.seal.ui.glass.GlassPageTitle
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassPrimaryButton
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.ToastUtil
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Private Tresor: Dateien liegen im app-eigenen Speicher (für Galerie und andere Apps unsichtbar)
 * und werden nur nach PIN oder Fingerabdruck angezeigt.
 */
object NjVault {
    @Serializable
    data class Entry(val id: String, val name: String, val origPath: String, val kind: String, val size: Long, val added: Long)

    private val json = Json { ignoreUnknownKeys = true }

    fun dir(context: Context) = File(context.filesDir, "vault").apply { mkdirs() }

    private fun index(context: Context) = File(dir(context), "index.json")

    fun list(context: Context): List<Entry> =
        runCatching { json.decodeFromString<List<Entry>>(index(context).readText()) }.getOrDefault(emptyList()).filter { file(context, it).exists() }

    private fun save(context: Context, list: List<Entry>) = index(context).writeText(json.encodeToString(list))

    internal fun saveIndex(context: Context, list: List<Entry>) = save(context, list)

    fun file(context: Context, e: Entry) = File(dir(context), e.id)

    fun kindOf(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when {
            ext in setOf("jpg", "jpeg", "png", "webp", "gif", "heic") -> "image"
            isAudioFile(name) || ext in setOf("ogg") -> "audio"
            else -> "video"
        }
    }

    /** Verschiebt eine Datei in den Tresor (Original wird entfernt). */
    fun add(context: Context, src: File, info: DownloadedVideoInfo? = null, keepOriginal: Boolean = false): Boolean =
        runCatching {
                val id = System.currentTimeMillis().toString() + "_" + src.name.hashCode().toUInt()
                val dst = File(dir(context), id)
                src.inputStream().use { i -> dst.outputStream().use { i.copyTo(it) } }
                if (dst.length() != src.length()) {
                    dst.delete()
                    return false
                }
                val e = Entry(id, src.name, src.absolutePath, kindOf(src.name), dst.length(), System.currentTimeMillis())
                save(context, list(context) + e)
                if (!keepOriginal) {
                    src.delete()
                    MediaScannerConnection.scanFile(context, arrayOf(src.absolutePath), null, null)
                    if (info != null) kotlinx.coroutines.runBlocking { DatabaseUtil.deleteInfoList(listOf(info), deleteFile = false) }
                }
                true
            }
            .getOrDefault(false)

    /** Holt die Datei zurück an ihren alten Ort (oder nach „NJ Video/Aus dem Tresor“). */
    fun restore(context: Context, e: Entry): File? =
        runCatching {
                var target = File(e.origPath)
                if (target.parentFile?.let { it.exists() || it.mkdirs() } != true || target.exists())
                    target = File(File(App.videoDownloadDir, "Aus dem Tresor").apply { mkdirs() }, e.name)
                var i = 2
                while (target.exists()) target = File(target.parentFile, target.nameWithoutExtension.substringBefore(" (") + " ($i)." + target.extension).also { i++ }
                file(context, e).inputStream().use { inp -> target.outputStream().use { inp.copyTo(it) } }
                file(context, e).delete()
                save(context, list(context).filterNot { it.id == e.id })
                MediaScannerConnection.scanFile(context, arrayOf(target.absolutePath), null, null)
                target
            }
            .getOrNull()

    fun delete(context: Context, e: Entry) {
        file(context, e).delete()
        save(context, list(context).filterNot { it.id == e.id })
    }

    /** Teilen über eine temporäre Kopie im Cache (mit ursprünglichem Namen). */
    fun share(context: Context, e: Entry) {
        runCatching {
            val tmp = File(File(context.cacheDir, "vault_share").apply { deleteRecursively(); mkdirs() }, e.name)
            file(context, e).copyTo(tmp, overwrite = true)
            val uri = FileProvider.getUriForFile(context, context.packageName + ".provider", tmp)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = context.contentResolver.getType(uri) ?: "*/*"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(send, context.getString(R.string.share)))
        }
    }
}

/** Werkzeug „In den Tresor“ (aus dem Werkzeug-Menü). */
@Composable
fun NjMoveToVaultDialog(info: DownloadedVideoInfo, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var needPin by remember { mutableStateOf(!NjLock.hasPin()) }
    if (needPin) {
        NjSetPinDialog(onDismiss = onDismiss, onPinSet = { needPin = false })
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { GlassIcon(Icons.Outlined.Lock, GlassTint.Navy, size = 48.dp) },
        title = { Text(stringResource(R.string.nj_vault_move_title)) },
        text = { Text(stringResource(R.string.nj_vault_move_desc, info.videoTitle)) },
        confirmButton = {
            TextButton(onClick = {
                scope.launch {
                    val ok = withContext(Dispatchers.IO) { NjVault.add(context, File(info.videoPath), info) }
                    ToastUtil.makeToast(context.getString(if (ok) R.string.nj_vault_moved else R.string.nj_tool_failed))
                    onDismiss()
                }
            }) { Text(stringResource(R.string.nj_vault_move)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Seite „Privater Tresor“: erst entsperren, dann Inhalte. Sperrt sich beim Verlassen automatisch. */
@Composable
fun NjVaultPage(onBack: () -> Unit) {
    val context = LocalContext.current
    var unlocked by remember { mutableStateOf(false) }
    var needPin by remember { mutableStateOf(!NjLock.hasPin()) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { unlocked = false }
    DisposableEffect(Unit) { onDispose { unlocked = false } }
    if (needPin) {
        NjSetPinDialog(onDismiss = onBack, onPinSet = { needPin = false; unlocked = true })
        return
    }
    if (!unlocked) {
        BackHandler { onBack() }
        NjLockScreen(onUnlocked = { unlocked = true }, forceBiometric = true)
        return
    }
    NjVaultContent(onBack)
}

@Composable
private fun NjVaultContent(onBack: () -> Unit) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val scope = rememberCoroutineScope()
    var tick by remember { mutableIntStateOf(0) }
    var filter by remember { mutableStateOf("") }
    var open by remember { mutableStateOf<NjVault.Entry?>(null) }
    var confirmDelete by remember { mutableStateOf<NjVault.Entry?>(null) }
    val all by produceState(emptyList<NjVault.Entry>(), tick) { value = withContext(Dispatchers.IO) { NjVault.list(context).sortedByDescending { it.added } } }
    val list = if (filter.isEmpty()) all else all.filter { it.kind == filter }

    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(span = { GridItemSpan(3) }) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), tint = c.ink) }
                GlassIcon(Icons.Outlined.Lock, GlassTint.Navy)
                Column(Modifier.weight(1f)) {
                    GlassPageTitle(stringResource(R.string.nj_vault))
                    Text(stringResource(R.string.nj_vault_count, all.size, formatSize(all.sumOf { it.size })), color = c.inkSoft, fontSize = 12.sp)
                }
            }
        }
        item(span = { GridItemSpan(3) }) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("" to R.string.nj_all, "video" to R.string.nj_video, "image" to R.string.nj_status_photos, "audio" to R.string.nj_audio).forEach { (k, l) ->
                    val sel = filter == k
                    Text(
                        stringResource(l), color = if (sel) Color.White else c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp,
                        textAlign = TextAlign.Center, maxLines = 1,
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (sel) GlassPalette.Navy else c.chip)
                            .clickable { filter = k }.padding(vertical = 9.dp),
                    )
                }
            }
        }
        item(span = { GridItemSpan(3) }) { NjVaultBackupCard(onRestored = { tick++ }) }
        if (list.isEmpty())
            item(span = { GridItemSpan(3) }) {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.nj_vault_empty), color = c.inkSoft, fontSize = 14.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(24.dp), lineHeight = 21.sp)
                }
            }
        items(list, key = { it.id }) { e ->
            val thumb by produceState<Bitmap?>(null, e.id) {
                if (e.kind == "video") value = withContext(Dispatchers.IO) {
                    runCatching {
                        android.media.MediaMetadataRetriever().run {
                            setDataSource(NjVault.file(context, e).absolutePath)
                            val b = getFrameAtTime(1_000_000)
                            release()
                            b
                        }
                    }.getOrNull()
                }
            }
            Box(
                Modifier.aspectRatio(1f).clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(if (e.kind == "audio") listOf(GlassTint.Gold.c1, GlassTint.Gold.c2) else listOf(Color(0xFF355C9A), GlassPalette.Navy)))
                    .clickable { open = e },
                contentAlignment = Alignment.Center,
            ) {
                when (e.kind) {
                    "image" -> AsyncImageImpl(model = NjVault.file(context, e), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    "video" -> {
                        thumb?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                        Icon(Icons.Outlined.PlayArrow, null, tint = Color.White.copy(alpha = .9f), modifier = Modifier.size(28.dp))
                    }
                    else -> Icon(Icons.Outlined.MusicNote, null, tint = Color.White, modifier = Modifier.size(30.dp))
                }
                Text(
                    e.name, color = Color.White, fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = .35f)).padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }

    open?.let { e ->
        Dialog(onDismissRequest = { open = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                if (e.kind == "image")
                    AsyncImageImpl(model = NjVault.file(context, e), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                else {
                    val player = remember {
                        ExoPlayer.Builder(context).build().apply {
                            setMediaItem(MediaItem.fromUri(Uri.fromFile(NjVault.file(context, e))))
                            prepare()
                            play()
                        }
                    }
                    DisposableEffect(Unit) { onDispose { player.release() } }
                    AndroidView(factory = { PlayerView(it).apply { this.player = player } }, modifier = Modifier.fillMaxSize())
                }
                IconButton(onClick = { open = null }, modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp)) {
                    Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = Color.White)
                }
                Row(
                    Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GlassPrimaryButton(stringResource(R.string.nj_vault_restore), Modifier.weight(1f), tint = GlassTint.Teal, icon = Icons.Outlined.Unarchive) {
                        scope.launch {
                            val f = withContext(Dispatchers.IO) { NjVault.restore(context, e) }
                            ToastUtil.makeToast(if (f != null) context.getString(R.string.nj_vault_restored) else context.getString(R.string.nj_tool_failed))
                            open = null
                            tick++
                        }
                    }
                    GlassPrimaryButton(stringResource(R.string.share), Modifier.weight(1f), tint = GlassTint.Violet, icon = Icons.Outlined.Share) { NjVault.share(context, e) }
                    GlassPrimaryButton(stringResource(R.string.delete), Modifier.weight(1f), tint = GlassTint.Rose, icon = Icons.Outlined.DeleteForever) { confirmDelete = e }
                }
            }
        }
    }
    confirmDelete?.let { e ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(stringResource(R.string.nj_vault_delete_title)) },
            text = { Text(e.name) },
            confirmButton = {
                TextButton(onClick = {
                    NjVault.delete(context, e)
                    confirmDelete = null
                    open = null
                    tick++
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
