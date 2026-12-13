package com.junkfood.seal.ui.page.nj

import android.app.Activity
import android.content.ContentUris
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassPageTitle
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassPrimaryButton
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.DatabaseUtil
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Intelligentes Aufräumen: Duplikate, Reste, große und alte Dateien, Verlaufseinträge ohne Datei. */
object NjClean {
    enum class Cat { Duplicates, Temp, Large, Old, Orphans }

    data class Item(val file: File?, val size: Long, val label: String, val info: DownloadedVideoInfo? = null, val keep: Boolean = false)

    data class Result(val items: Map<Cat, List<Item>>) {
        fun size(c: Cat) = items[c].orEmpty().filterNot { it.keep }.sumOf { it.size }
    }

    private val tempExt = setOf("part", "ytdl", "temp", "tmp", "nj-part")
    private const val LARGE = 300L * 1024 * 1024
    private const val OLD_MS = 90L * 24 * 3600 * 1000

    private fun roots(context: Context): List<File> =
        listOfNotNull(
            runCatching { File(App.videoDownloadDir) }.getOrNull(),
            runCatching { File(App.audioDownloadDir) }.getOrNull(),
        ).flatMap { listOfNotNull(it, it.parentFile?.takeIf { p -> p.name.contains("NJ", true) || p.name.contains("Seal", true) }) }
            .distinctBy { it.absolutePath }

    private fun walk(root: File): Sequence<File> = root.walkTopDown().maxDepth(4).filter { it.isFile }

    private fun fingerprint(f: File): String? =
        runCatching {
                val md = MessageDigest.getInstance("SHA-1")
                RandomAccessFile(f, "r").use { r ->
                    val buf = ByteArray(64 * 1024)
                    val n1 = r.read(buf)
                    if (n1 > 0) md.update(buf, 0, n1)
                    if (r.length() > buf.size * 2) {
                        r.seek(r.length() - buf.size)
                        val n2 = r.read(buf)
                        if (n2 > 0) md.update(buf, 0, n2)
                    }
                }
                md.update(f.length().toString().toByteArray())
                md.digest().joinToString("") { "%02x".format(it) }
            }
            .getOrNull()

    suspend fun scan(context: Context): Result =
        withContext(Dispatchers.IO) {
            val files = roots(context).flatMap { walk(it).toList() }.distinctBy { it.absolutePath }
            // 4.9.0: geschützte Dateien („احمِ من الحذف“) nie vorschlagen
            val media = files.filterNot { it.extension.lowercase() in tempExt || it.name.startsWith(".") || NjProtect.isProtected(it.absolutePath) }
            // Duplikate: gleiche Größe → Fingerabdruck
            val dups = mutableListOf<Item>()
            media.filter { it.length() > 50_000 }.groupBy { it.length() }.values.filter { it.size > 1 }.forEach { same ->
                same.groupBy { fingerprint(it) }.filterKeys { it != null }.values.filter { it.size > 1 }.forEach { g ->
                    val newest = g.maxBy { it.lastModified() }
                    g.sortedByDescending { it.lastModified() }.forEach { f -> dups += Item(f, f.length(), f.name, keep = f == newest) }
                }
            }
            val temp = files.filter { it.extension.lowercase() in tempExt || it.name.contains(".part-Frag") || it.name.endsWith(".ytdl") }
                .map { Item(it, it.length(), it.name) } +
                listOfNotNull(context.cacheDir, context.externalCacheDir).flatMap { d ->
                    d.listFiles().orEmpty().filter { it.name != "image_cache" }.map { Item(it, it.walkTopDown().filter(File::isFile).sumOf(File::length), it.name) }
                }.filter { it.size > 0 }
            val dupFiles = dups.mapNotNull { it.file }.toSet()
            val large = media.filter { it.length() >= LARGE && it !in dupFiles }.sortedByDescending { it.length() }.map { Item(it, it.length(), it.name) }
            val now = System.currentTimeMillis()
            val old = media.filter { now - it.lastModified() > OLD_MS && it !in dupFiles && it.length() < LARGE }
                .sortedBy { it.lastModified() }.map { Item(it, it.length(), it.name) }
            val history = runCatching { DatabaseUtil.getDownloadHistoryFlow().first() }.getOrDefault(emptyList())
            val orphans = history.filter { it.videoPath.isNotEmpty() && !it.videoPath.startsWith("content:") && !File(it.videoPath).exists() }
                .map { Item(null, 0, it.videoTitle, info = it) }
            Result(mapOf(Cat.Duplicates to dups, Cat.Temp to temp, Cat.Large to large, Cat.Old to old, Cat.Orphans to orphans))
        }

    /** MediaStore-Adresse einer Datei (für den Papierkorb ab Android 11). */
    fun mediaUri(context: Context, f: File): Uri? =
        runCatching {
                val col = MediaStore.Files.getContentUri("external")
                context.contentResolver.query(col, arrayOf(MediaStore.MediaColumns._ID), "${MediaStore.MediaColumns.DATA}=?", arrayOf(f.absolutePath), null)?.use { c ->
                    if (c.moveToFirst()) ContentUris.withAppendedId(col, c.getLong(0)) else null
                }
            }
            .getOrNull()
}

@Composable
fun NjCleanPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val scope = rememberCoroutineScope()
    var result by remember { mutableStateOf<NjClean.Result?>(null) }
    var scanTick by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var freed by remember { mutableStateOf<Long?>(null) }
    var useTrash by remember { mutableStateOf(Build.VERSION.SDK_INT >= 30) }
    val selected = remember { mutableStateMapOf(NjClean.Cat.Duplicates to true, NjClean.Cat.Temp to true, NjClean.Cat.Large to false, NjClean.Cat.Old to false, NjClean.Cat.Orphans to true) }
    val expanded = remember { mutableStateMapOf<NjClean.Cat, Boolean>() }

    LaunchedEffect(scanTick) {
        result = null
        result = NjClean.scan(context)
    }

    val trashLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        busy = false
        scanTick++
    }

    fun clean() {
        val r = result ?: return
        busy = true
        scope.launch {
            val items = NjClean.Cat.entries.filter { selected[it] == true }.flatMap { r.items[it].orEmpty() }.filterNot { it.keep }
            val total = items.sumOf { it.size }
            val files = items.mapNotNull { it.file }
            withContext(Dispatchers.IO) {
                items.mapNotNull { it.info }.takeIf { it.isNotEmpty() }?.let { DatabaseUtil.deleteInfoList(it, deleteFile = false) }
            }
            val cacheFiles = files.filter { it.absolutePath.startsWith(context.cacheDir.absolutePath) || context.externalCacheDir?.let { d -> it.absolutePath.startsWith(d.absolutePath) } == true }
            val userFiles = files - cacheFiles.toSet()
            withContext(Dispatchers.IO) { cacheFiles.forEach { it.deleteRecursively() } }
            freed = total
            if (useTrash && Build.VERSION.SDK_INT >= 30 && userFiles.isNotEmpty()) {
                val uris = withContext(Dispatchers.IO) { userFiles.mapNotNull { NjClean.mediaUri(context, it) } }
                val notIndexed = withContext(Dispatchers.IO) { userFiles.filter { NjClean.mediaUri(context, it) == null } }
                withContext(Dispatchers.IO) { notIndexed.forEach { it.delete() } }
                if (uris.isNotEmpty()) {
                    val pi = MediaStore.createTrashRequest(context.contentResolver, uris, true)
                    trashLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
                    return@launch
                }
            } else withContext(Dispatchers.IO) {
                userFiles.forEach { it.delete() }
                MediaScannerConnection.scanFile(context, userFiles.map { it.absolutePath }.toTypedArray(), null, null)
            }
            busy = false
            scanTick++
        }
    }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), tint = c.ink) }
            GlassPageTitle(stringResource(R.string.nj_clean), Modifier.weight(1f))
        }
        val r = result
        val possible = r?.let { res -> NjClean.Cat.entries.filter { selected[it] == true }.sumOf { res.size(it) } } ?: 0L
        val all = r?.let { res -> NjClean.Cat.entries.sumOf { res.size(it) } } ?: 0L
        GlassCard(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                val frac = if (all > 0) possible.toFloat() / all else 0f
                Canvas(Modifier.size(170.dp)) {
                    val sw = 14.dp.toPx()
                    drawArc(Color(0x407F8CA0), 0f, 360f, false, topLeft = Offset(sw / 2, sw / 2), size = Size(size.width - sw, size.height - sw), style = Stroke(sw))
                    drawArc(
                        Brush.sweepGradient(listOf(GlassTint.Teal.c1, GlassPalette.Gold, GlassTint.Teal.c1)),
                        -90f, 360f * frac.coerceIn(0.02f, 1f), false,
                        topLeft = Offset(sw / 2, sw / 2), size = Size(size.width - sw, size.height - sw), style = Stroke(sw, cap = StrokeCap.Round),
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (r == null) "…" else formatSize(possible), color = c.ink, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                    Text(stringResource(if (r == null) R.string.nj_clean_scanning else R.string.nj_clean_possible), color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        freed?.let { f ->
            if (!busy) Text(stringResource(R.string.nj_clean_done, formatSize(f)), color = GlassTint.Green.c2, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        if (r != null) {
            NjClean.Cat.entries.forEach { cat ->
                val items = r.items[cat].orEmpty()
                val count = items.count { !it.keep }
                val (title, hint) = when (cat) {
                    NjClean.Cat.Duplicates -> R.string.nj_clean_dup to R.string.nj_clean_dup_hint
                    NjClean.Cat.Temp -> R.string.nj_clean_temp to R.string.nj_clean_temp_hint
                    NjClean.Cat.Large -> R.string.nj_clean_large to R.string.nj_clean_large_hint
                    NjClean.Cat.Old -> R.string.nj_clean_old to R.string.nj_clean_old_hint
                    NjClean.Cat.Orphans -> R.string.nj_clean_orphans to R.string.nj_clean_orphans_hint
                }
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.chip).animateContentSize()) {
                    Row(
                        Modifier.fillMaxWidth().clickable(enabled = count > 0) { selected[cat] = selected[cat] != true }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val on = selected[cat] == true && count > 0
                        Box(
                            Modifier.size(24.dp).clip(RoundedCornerShape(8.dp)).background(if (on) GlassPalette.Teal else Color.Transparent)
                                .border(2.dp, if (on) GlassPalette.Teal else c.inkSoft, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center,
                        ) { if (on) Icon(Icons.Outlined.Check, null, tint = Color.White, modifier = Modifier.size(16.dp)) }
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(title), color = c.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(stringResource(hint, count), color = c.inkSoft, fontSize = 11.5.sp)
                        }
                        Text(if (cat == NjClean.Cat.Orphans) "$count" else formatSize(r.size(cat)), color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                        if (count > 0)
                            IconButton(onClick = { expanded[cat] = expanded[cat] != true }) {
                                Icon(Icons.Outlined.KeyboardArrowDown, null, tint = c.inkSoft)
                            }
                    }
                    if (expanded[cat] == true)
                        Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items.take(40).forEach { it ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        if (it.keep) stringResource(R.string.nj_clean_keep) else stringResource(R.string.nj_clean_remove),
                                        color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (it.keep) GlassTint.Green.c2 else GlassTint.Rose.c2).padding(horizontal = 6.dp, vertical = 1.dp),
                                    )
                                    Text(it.label, color = c.ink, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    if (it.size > 0) Text(formatSize(it.size), color = c.inkSoft, fontSize = 11.sp)
                                }
                            }
                        }
                }
            }
            if (Build.VERSION.SDK_INT >= 30)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.chip).clickable { useTrash = !useTrash }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.nj_clean_trash), color = c.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(stringResource(R.string.nj_clean_trash_hint), color = c.inkSoft, fontSize = 11.5.sp)
                    }
                    Switch(checked = useTrash, onCheckedChange = { useTrash = it }, colors = SwitchDefaults.colors(checkedTrackColor = GlassPalette.Teal, checkedThumbColor = Color.White))
                }
            GlassPrimaryButton(
                if (busy) stringResource(R.string.nj_tool_working) else stringResource(R.string.nj_clean_go, formatSize(possible)),
                Modifier.fillMaxWidth(),
                tint = GlassTint.Teal,
                icon = Icons.Outlined.CleaningServices,
            ) { if (!busy && possible + (if (selected[NjClean.Cat.Orphans] == true) 1 else 0) > 0) clean() }
        }
    }
}
