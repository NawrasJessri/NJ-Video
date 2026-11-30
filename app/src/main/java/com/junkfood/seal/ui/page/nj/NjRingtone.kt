package com.junkfood.seal.ui.page.nj

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.glass.GlassChoice
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassPrimaryButton
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class NjToneType(val ringtoneType: Int, val dir: String, val flag: String, val label: Int, val emoji: String) {
    Ringtone(RingtoneManager.TYPE_RINGTONE, Environment.DIRECTORY_RINGTONES, MediaStore.Audio.Media.IS_RINGTONE, R.string.nj_tone_ring, "📞"),
    Alarm(RingtoneManager.TYPE_ALARM, Environment.DIRECTORY_ALARMS, MediaStore.Audio.Media.IS_ALARM, R.string.nj_tone_alarm, "⏰"),
    Notification(RingtoneManager.TYPE_NOTIFICATION, Environment.DIRECTORY_NOTIFICATIONS, MediaStore.Audio.Media.IS_NOTIFICATION, R.string.nj_tone_notif, "💬"),
}

/** Legt die MP3-Datei als Klingelton/Wecker/Benachrichtigung ab und gibt deren Uri zurück. */
private fun publishTone(context: Context, file: File, title: String, type: NjToneType): Uri? {
    val name = title.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(60)
    return if (Build.VERSION.SDK_INT >= 29) {
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, "$name.mp3")
            put(MediaStore.Audio.Media.TITLE, name)
            put(MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg")
            put(MediaStore.Audio.Media.RELATIVE_PATH, type.dir + "/NJ Video")
            put(type.flag, true)
        }
        val uri = context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        context.contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
        uri
    } else {
        @Suppress("DEPRECATION")
        val dir = File(Environment.getExternalStoragePublicDirectory(type.dir), "NJ Video").apply { mkdirs() }
        val out = File(dir, "$name.mp3")
        file.copyTo(out, overwrite = true)
        val values = ContentValues().apply {
            @Suppress("DEPRECATION") put(MediaStore.MediaColumns.DATA, out.absolutePath)
            put(MediaStore.Audio.Media.TITLE, name)
            put(MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg")
            put(type.flag, true)
        }
        @Suppress("DEPRECATION")
        context.contentResolver.insert(MediaStore.Audio.Media.getContentUriForPath(out.absolutePath)!!, values)
    }
}

private sealed interface ToneState {
    data object Idle : ToneState
    data class Running(val p: Float) : ToneState
    data class Done(val text: String) : ToneState
    data class Failed(val text: String) : ToneState
}

@Composable
fun NjRingtoneSheet(info: DownloadedVideoInfo, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val scope = rememberCoroutineScope()
    val total = remember { NjFfmpeg.durationMs(info.videoPath).coerceAtLeast(1000L) }
    val maxLen = 40_000f
    var range by remember { mutableStateOf(0f..minOf(total.toFloat(), 30_000f)) }
    var type by remember { mutableStateOf(NjToneType.Ringtone) }
    var fade by remember { mutableStateOf(true) }
    var forContact by remember { mutableStateOf(false) }
    var wave by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var state by remember { mutableStateOf<ToneState>(ToneState.Idle) }
    var previewing by remember { mutableStateOf(false) }
    val player = remember { ExoPlayer.Builder(context).build() }
    DisposableEffect(Unit) { onDispose { player.release() } }

    // echte Wellenform mit FFmpeg
    LaunchedEffect(Unit) {
        val png = File(context.cacheDir, "nj_wave.png")
        val ok = NjFfmpeg.run(
            context,
            listOf("-i", info.videoPath, "-filter_complex", "aformat=channel_layouts=mono,showwavespic=s=900x160:colors=#D9A441", "-frames:v", "1", png.absolutePath),
            0,
        )
        if (ok) wave = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(png.absolutePath) }
    }
    LaunchedEffect(previewing) {
        if (previewing) {
            val end = range.endInclusive.toLong()
            while (previewing && player.currentPosition < end) delay(150)
            player.pause()
            previewing = false
        }
    }

    fun preview() {
        if (previewing) { player.pause(); previewing = false; return }
        player.setMediaItem(MediaItem.fromUri(Uri.fromFile(File(info.videoPath))))
        player.prepare()
        player.seekTo(range.start.toLong())
        player.play()
        previewing = true
    }

    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    val contactPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { contact ->
            val tone = pendingUri
            if (contact != null && tone != null) {
                val ok = runCatching {
                    context.contentResolver.update(contact, ContentValues().apply { put(ContactsContract.Contacts.CUSTOM_RINGTONE, tone.toString()) }, null, null) > 0
                }.getOrDefault(false)
                state = if (ok) ToneState.Done(context.getString(R.string.nj_tone_contact_done)) else ToneState.Failed(context.getString(R.string.nj_tone_contact_fail))
            }
        }
    val contactPerm =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
            if (res.values.all { it }) contactPicker.launch(null)
            else state = ToneState.Failed(context.getString(R.string.nj_tone_contact_fail))
        }

    fun start() {
        val s = range.start.toLong()
        val d = (range.endInclusive - range.start).toLong().coerceAtLeast(1000)
        scope.launch {
            state = ToneState.Running(0f)
            val tmp = File(context.cacheDir, "nj_tone.mp3").apply { delete() }
            val af = if (fade) listOf("-af", "afade=t=in:st=0:d=0.4,afade=t=out:st=${NjFfmpeg.seconds((d - 2000).coerceAtLeast(0))}:d=2") else emptyList()
            val ok = NjFfmpeg.run(
                context,
                listOf("-ss", NjFfmpeg.seconds(s), "-t", NjFfmpeg.seconds(d), "-i", info.videoPath, "-vn", "-map", "0:a:0") + af +
                    listOf("-c:a", "libmp3lame", "-q:a", "2", tmp.absolutePath),
                d,
            ) { state = ToneState.Running(it) }
            if (!ok) { state = ToneState.Failed(context.getString(R.string.nj_tool_failed)); return@launch }
            val uri = withContext(Dispatchers.IO) { runCatching { publishTone(context, tmp, info.videoTitle, type) }.getOrNull() }
            if (uri == null) { state = ToneState.Failed(context.getString(R.string.nj_tool_failed)); return@launch }
            pendingUri = uri
            if (forContact) {
                val perms = arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS)
                if (perms.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }) contactPicker.launch(null)
                else contactPerm.launch(perms)
                state = ToneState.Done(context.getString(R.string.nj_tone_pick_contact))
                return@launch
            }
            if (Build.VERSION.SDK_INT >= 23 && !Settings.System.canWrite(context)) {
                state = ToneState.Failed(context.getString(R.string.nj_tone_need_perm))
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + context.packageName)))
                }
                return@launch
            }
            val set = runCatching { RingtoneManager.setActualDefaultRingtoneUri(context, type.ringtoneType, uri) }.isSuccess
            state = if (set) ToneState.Done(context.getString(R.string.nj_tone_done, context.getString(type.label)))
                else ToneState.Failed(context.getString(R.string.nj_tone_saved_only))
        }
    }

    NjToolSheetFrame(stringResource(R.string.nj_tool_ringtone), Icons.Outlined.NotificationsActive, GlassTint.Gold, state is ToneState.Running, onDismiss) {
        Text(info.videoTitle, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(stringResource(R.string.nj_tone_hint), color = c.inkSoft, fontSize = 12.sp)
        Box(Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(16.dp)).background(c.chip)) {
            wave?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize().padding(horizontal = 6.dp), contentScale = ContentScale.FillBounds) }
            RangeSlider(
                value = range,
                onValueChange = { r ->
                    var a = r.start
                    var b = r.endInclusive
                    if (b - a > maxLen) { if (a != range.start) b = a + maxLen else a = b - maxLen }
                    range = a.coerceAtLeast(0f)..b.coerceAtMost(total.toFloat())
                },
                valueRange = 0f..total.toFloat(),
                modifier = Modifier.fillMaxSize(),
                colors = SliderDefaults.colors(thumbColor = GlassPalette.Navy, activeTrackColor = GlassPalette.Gold.copy(alpha = .35f), inactiveTrackColor = Color.Transparent),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                stringResource(R.string.nj_trim_from, fmtTime(range.start.toLong())),
                stringResource(R.string.nj_trim_length, fmtTime((range.endInclusive - range.start).toLong())),
                stringResource(R.string.nj_trim_to, fmtTime(range.endInclusive.toLong())),
            ).forEach {
                Text(it, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(c.chip).padding(vertical = 5.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                (if (previewing) "■ " else "▶ ") + stringResource(R.string.nj_tone_listen),
                color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(GlassPalette.Teal).clickable { preview() }.padding(vertical = 10.dp),
            )
            Text(
                stringResource(R.string.nj_tone_fade) + if (fade) " ✓" else "",
                color = if (fade) c.ink else c.inkSoft, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(c.chip).clickable { fade = !fade }.padding(vertical = 10.dp),
            )
        }
        Text(stringResource(R.string.nj_tone_make_it), color = c.inkSoft, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NjToneType.entries.forEach { t ->
                GlassChoice(t.emoji, stringResource(t.label), type == t, Modifier.weight(1f)) { type = t; if (t != NjToneType.Ringtone) forContact = false }
            }
        }
        if (type == NjToneType.Ringtone)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.chip).clickable { forContact = !forContact }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.nj_tone_contact), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(stringResource(R.string.nj_tone_contact_hint), color = c.inkSoft, fontSize = 11.5.sp)
                }
                androidx.compose.material3.Switch(checked = forContact, onCheckedChange = { forContact = it })
            }
        when (val s = state) {
            ToneState.Idle -> GlassPrimaryButton(
                stringResource(if (forContact) R.string.nj_tone_set_contact else R.string.nj_tone_set, stringResource(type.label)),
                Modifier.fillMaxWidth(), tint = GlassTint.Gold,
            ) { start() }
            is ToneState.Running -> { Text(stringResource(R.string.nj_tool_working), fontSize = 14.sp, fontWeight = FontWeight.Bold); GlassProgressBar(if (s.p > 0) s.p else -1f) }
            is ToneState.Done -> {
                NjResult(true, s.text)
                GlassPrimaryButton(stringResource(R.string.nj_done), Modifier.fillMaxWidth()) { onDismiss() }
            }
            is ToneState.Failed -> {
                NjResult(false, s.text)
                GlassPrimaryButton(stringResource(R.string.nj_retry), Modifier.fillMaxWidth(), tint = GlassTint.Gold) { state = ToneState.Idle; start() }
            }
        }
    }
}
