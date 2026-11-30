package com.junkfood.seal.ui.page.nj

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.App
import com.junkfood.seal.MainActivity
import com.junkfood.seal.R
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassIcon
import com.junkfood.seal.ui.glass.GlassPageTitle
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassPrimaryButton
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.PreferenceUtil.updateString
import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import okio.source

/**
 * Verbindung Handy ↔ PC (NJ Video für Windows) im eigenen WLAN:
 * Kopplung per QR-Code (njvideo://pair…) oder 4-stelligem Code (UDP-Suche), dann HTTP mit Token.
 */
object NjPcLink {
    const val UDP_PORT = 47801
    private const val HOST = "nj_pc_host"
    private const val PORT = "nj_pc_port"
    private const val TOKEN = "nj_pc_token"
    private const val NAME = "nj_pc_name"
    private const val CODE = "nj_pc_code"

    data class Pc(val host: String, val port: Int, val token: String, val name: String, val code: String = "") {
        val base get() = "http://$host:$port"
    }

    data class RemoteFile(val id: String, val name: String, val size: Long)

    private fun load(): Pc? =
        runCatching {
                val h = HOST.getString()
                if (h.isEmpty()) null else Pc(h, PORT.getInt(47800), TOKEN.getString(), NAME.getString(), CODE.getString())
            }
            .getOrNull()

    private val state = MutableStateFlow(load())
    val pc = state.asStateFlow()

    fun save(p: Pc) {
        HOST.updateString(p.host)
        PORT.updateInt(p.port)
        TOKEN.updateString(p.token)
        NAME.updateString(p.name)
        CODE.updateString(p.code)
        state.value = p
    }

    fun unpair() {
        HOST.updateString("")
        TOKEN.updateString("")
        state.value = null
    }

    private val client by lazy {
        OkHttpClient.Builder().connectTimeout(4, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).writeTimeout(120, TimeUnit.SECONDS).build()
    }

    private fun req(p: Pc, path: String) = Request.Builder().url(p.base + path).header("X-NJ-Token", p.token)

    /** Sucht den PC mit dem 4-stelligen Code per UDP-Broadcast. */
    suspend fun discover(code: String): Pc? =
        withContext(Dispatchers.IO) {
            runCatching {
                    DatagramSocket().use { s ->
                        s.broadcast = true
                        s.soTimeout = 1500
                        val msg = "NJVIDEO?$code".toByteArray()
                        repeat(3) {
                            s.send(DatagramPacket(msg, msg.size, InetAddress.getByName("255.255.255.255"), UDP_PORT))
                            val buf = ByteArray(1024)
                            val pkt = DatagramPacket(buf, buf.size)
                            val got = runCatching { s.receive(pkt) }.isSuccess
                            if (got) {
                                val txt = String(pkt.data, 0, pkt.length)
                                if (txt.startsWith("NJVIDEO!")) {
                                    val o = Json.parseToJsonElement(txt.removePrefix("NJVIDEO!")).jsonObject
                                    return@runCatching Pc(
                                        pkt.address.hostAddress ?: return@runCatching null,
                                        o["port"]!!.jsonPrimitive.content.toInt(),
                                        o["token"]!!.jsonPrimitive.content,
                                        o["name"]?.jsonPrimitive?.content ?: "PC",
                                        code,
                                    )
                                }
                            }
                        }
                        null
                    }
                }
                .getOrNull()
        }

    /** Falls der PC eine neue Adresse hat: mit gespeichertem Code neu suchen. */
    suspend fun reconnect(): Boolean {
        val p = state.value ?: return false
        if (ping(p)) return true
        if (p.code.isEmpty()) return false
        val found = discover(p.code) ?: return false
        save(found)
        return ping(found)
    }

    suspend fun ping(p: Pc): Boolean =
        withContext(Dispatchers.IO) {
            runCatching { client.newCall(req(p, "/api/info").build()).execute().use { it.isSuccessful } }.getOrDefault(false)
        }

    /** Datei an den PC senden; [progress] 0..1. */
    suspend fun send(file: File, progress: (Float) -> Unit): Boolean =
        withContext(Dispatchers.IO) {
            if (!reconnect()) return@withContext false
            val p = state.value ?: return@withContext false
            val body =
                object : RequestBody() {
                    override fun contentType() = "application/octet-stream".toMediaType()

                    override fun contentLength() = file.length()

                    override fun writeTo(sink: BufferedSink) {
                        file.source().use { src ->
                            var sent = 0L
                            val total = file.length().coerceAtLeast(1)
                            while (true) {
                                val n = src.read(sink.buffer, 64 * 1024)
                                if (n < 0) break
                                sent += n
                                sink.flush()
                                progress(sent.toFloat() / total)
                            }
                        }
                    }
                }
            val name = URLEncoder.encode(file.name, "UTF-8")
            runCatching { client.newCall(req(p, "/api/upload?name=$name").post(body).build()).execute().use { it.isSuccessful } }.getOrDefault(false)
        }

    suspend fun files(): List<RemoteFile>? =
        withContext(Dispatchers.IO) {
            val p = state.value ?: return@withContext null
            runCatching {
                    client.newCall(req(p, "/api/files").build()).execute().use { r ->
                        if (!r.isSuccessful) return@use null
                        Json.parseToJsonElement(r.body!!.string()).jsonArray.map {
                            val o = it.jsonObject
                            RemoteFile(o["id"]!!.jsonPrimitive.content, o["name"]!!.jsonPrimitive.content, o["size"]!!.jsonPrimitive.long)
                        }
                    }
                }
                .getOrNull()
        }

    suspend fun download(context: Context, f: RemoteFile, progress: (Float) -> Unit): File? =
        withContext(Dispatchers.IO) {
            val p = state.value ?: return@withContext null
            runCatching {
                    val dir = File(App.videoDownloadDir, "Vom PC").apply { mkdirs() }
                    val clean = f.name.replace(Regex("[\\\\/:*?\"<>|]"), "_")
                    var out = File(dir, clean)
                    var i = 2
                    while (out.exists()) out = File(dir, clean.substringBeforeLast('.') + " ($i)." + clean.substringAfterLast('.', "bin")).also { i++ }
                    client.newCall(req(p, "/api/file/${f.id}").build()).execute().use { r ->
                        if (!r.isSuccessful) return@runCatching null
                        val total = r.body!!.contentLength().takeIf { it > 0 } ?: f.size
                        r.body!!.byteStream().use { input ->
                            out.outputStream().use { o ->
                                val buf = ByteArray(64 * 1024)
                                var done = 0L
                                while (true) {
                                    val n = input.read(buf)
                                    if (n < 0) break
                                    o.write(buf, 0, n)
                                    done += n
                                    progress(done.toFloat() / total.coerceAtLeast(1))
                                }
                            }
                        }
                    }
                    MediaScannerConnection.scanFile(context, arrayOf(out.absolutePath), null, null)
                    out
                }
                .getOrNull()
        }

    /** njvideo://pair?h=…&p=…&k=…&n=… */
    fun fromUri(uri: Uri): Pc? =
        runCatching {
                Pc(uri.getQueryParameter("h")!!, uri.getQueryParameter("p")!!.toInt(), uri.getQueryParameter("k")!!, uri.getQueryParameter("n") ?: "PC", uri.getQueryParameter("c") ?: "")
            }
            .getOrNull()
}

/** Öffnet sich über den QR-Code (njvideo://pair…) und speichert die Kopplung. */
class NjPairActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pc = intent?.data?.let { NjPcLink.fromUri(it) }
        if (pc != null) {
            NjPcLink.save(pc)
            Toast.makeText(applicationContext, getString(R.string.nj_pc_paired, pc.name), Toast.LENGTH_LONG).show()
        }
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        finish()
    }
}

/** Bottom-Sheet-Inhalt: Datei an den PC senden. */
@Composable
fun NjSendToPcSheet(path: String, title: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val pc by NjPcLink.pc.collectAsStateWithLifecycle()
    var progress by remember { mutableStateOf(0f) }
    var result by remember { mutableStateOf<Boolean?>(null) }
    var running by remember { mutableStateOf(false) }
    LaunchedEffect(pc) {
        if (pc != null && result == null && !running) {
            running = true
            result = NjPcLink.send(File(path)) { progress = it }
            running = false
        }
    }
    NjToolSheetFrame(stringResource(R.string.nj_tool_to_pc), Icons.Outlined.Send, GlassTint.Blue, running, onDismiss) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val p = pc
        when {
            p == null -> {
                NjResult(false, stringResource(R.string.nj_pc_not_paired))
                Text(stringResource(R.string.nj_pc_pair_how), color = LocalGlassColors.current.inkSoft, fontSize = 13.sp)
            }
            running -> {
                Text(stringResource(R.string.nj_pc_sending, p.name), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                GlassProgressBar(if (progress > 0) progress else -1f)
                Text("${(progress * 100).toInt()} %", color = LocalGlassColors.current.inkSoft, fontSize = 13.sp)
            }
            result == true -> {
                NjResult(true, stringResource(R.string.nj_pc_sent, p.name))
                GlassPrimaryButton(stringResource(R.string.nj_done), Modifier.fillMaxWidth()) { onDismiss() }
            }
            result == false -> {
                NjResult(false, stringResource(R.string.nj_pc_send_fail, p.name))
                GlassPrimaryButton(stringResource(R.string.nj_retry), Modifier.fillMaxWidth(), tint = GlassTint.Blue) { result = null; running = false }
            }
        }
    }
}

/** Seite „Handy & PC“ (aus den Einstellungen). */
@Composable
fun NjPcLinkPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val c = LocalGlassColors.current
    val scope = rememberCoroutineScope()
    val pc by NjPcLink.pc.collectAsStateWithLifecycle()
    var online by remember { mutableStateOf<Boolean?>(null) }
    var code by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var searchFailed by remember { mutableStateOf(false) }
    var files by remember { mutableStateOf<List<NjPcLink.RemoteFile>?>(null) }
    val progress = remember { mutableStateMapOf<String, Float>() }
    var refresh by remember { mutableStateOf(0) }

    LaunchedEffect(pc, refresh) {
        val p = pc ?: return@LaunchedEffect
        online = null
        online = NjPcLink.reconnect()
        files = if (online == true) NjPcLink.files() else null
    }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), tint = c.ink) }
            GlassPageTitle(stringResource(R.string.nj_pc_title), Modifier.weight(1f))
            IconButton(onClick = { refresh++ }) { Icon(Icons.Outlined.Refresh, stringResource(R.string.nj_refresh), tint = c.inkSoft) }
        }
        val p = pc
        if (p != null)
            GlassCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassIcon(Icons.Outlined.Computer, GlassTint.Blue)
                    Column(Modifier.weight(1f)) {
                        Text(p.name, color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                        Text(
                            stringResource(when (online) { true -> R.string.nj_pc_online; false -> R.string.nj_pc_offline; null -> R.string.nj_pc_checking }),
                            color = c.inkSoft, fontSize = 12.sp,
                        )
                    }
                    Box(Modifier.size(12.dp).clip(CircleShape).background(when (online) { true -> GlassTint.Green.c2; false -> GlassTint.Rose.c2; null -> c.chip }))
                    IconButton(onClick = { NjPcLink.unpair(); files = null }) { Icon(Icons.Outlined.LinkOff, stringResource(R.string.nj_pc_unpair), tint = c.inkSoft) }
                }
            }

        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(if (p == null) R.string.nj_pc_first else R.string.nj_pc_other), color = c.inkSoft, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                Text(stringResource(R.string.nj_pc_pair_how), color = c.ink, fontSize = 14.sp, textAlign = TextAlign.Center, lineHeight = 21.sp)
                GlassIcon(Icons.Outlined.QrCodeScanner, GlassTint.Navy, size = 60.dp)
                Text(stringResource(R.string.nj_pc_or_code), color = c.inkSoft, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.filter(Char::isDigit).take(4); searchFailed = false },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, letterSpacing = 10.sp, color = c.ink),
                    modifier = Modifier.fillMaxWidth(0.6f),
                    placeholder = { Text("• • • •", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
                )
                if (searchFailed) Text(stringResource(R.string.nj_pc_not_found), color = GlassTint.Rose.c2, fontSize = 12.5.sp, textAlign = TextAlign.Center)
                GlassPrimaryButton(
                    stringResource(if (searching) R.string.nj_pc_searching else R.string.nj_pc_connect),
                    Modifier.fillMaxWidth(), tint = GlassTint.Blue,
                ) {
                    if (code.length == 4 && !searching) scope.launch {
                        searching = true
                        val found = NjPcLink.discover(code)
                        searching = false
                        if (found != null) {
                            NjPcLink.save(found)
                            code = ""
                            Toast.makeText(context, context.getString(R.string.nj_pc_paired, found.name), Toast.LENGTH_LONG).show()
                        } else searchFailed = true
                    }
                }
                Text(stringResource(R.string.nj_pc_privacy), color = c.inkSoft, fontSize = 11.5.sp, textAlign = TextAlign.Center)
            }
        }

        if (p != null) {
            Text(stringResource(R.string.nj_pc_from_pc), color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            val list = files
            when {
                online == false -> Text(stringResource(R.string.nj_pc_offline_hint), color = c.inkSoft, fontSize = 13.sp)
                list == null -> Text(stringResource(R.string.nj_pc_checking), color = c.inkSoft, fontSize = 13.sp)
                list.isEmpty() -> Text(stringResource(R.string.nj_pc_no_files), color = c.inkSoft, fontSize = 13.sp)
                else -> list.forEach { f ->
                    GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(f.name, color = c.ink, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(formatSize(f.size), color = c.inkSoft, fontSize = 11.5.sp)
                                progress[f.id]?.let { if (it < 1f) GlassProgressBar(it) }
                            }
                            val pr = progress[f.id]
                            Box(
                                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
                                    .background(if (pr == 1f) GlassTint.Green.c2 else GlassPalette.Teal)
                                    .clickable(enabled = pr == null) {
                                        progress[f.id] = 0f
                                        scope.launch {
                                            val out = NjPcLink.download(context, f) { v -> progress[f.id] = v.coerceAtMost(0.99f) }
                                            if (out != null) {
                                                progress[f.id] = 1f
                                                Toast.makeText(context, context.getString(R.string.nj_pc_downloaded), Toast.LENGTH_SHORT).show()
                                            } else progress.remove(f.id)
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Outlined.Download, null, tint = Color.White) }
                        }
                    }
                }
            }
        }
    }
}
