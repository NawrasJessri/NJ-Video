package com.junkfood.seal.ui.page.nj

import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.ToastUtil
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Verschlüsselte Tresor-Sicherung (3.1.0): eine Datei *.njvault mit allen Tresor-Dateien.
 * Format: "NJV1" | alg(1) | iter(4) | salt(16) | iv(16) | prüfwert(32) | AES-256-CTR(ZIP)
 * Schlüssel per PBKDF2 aus dem Passwort; Prüfwert = HMAC, damit ein falsches Passwort sofort erkannt wird.
 */
object NjVaultBackup {
    private const val MAGIC = "NJV1"
    private const val ITER = 120_000
    private val json = Json { ignoreUnknownKeys = true }

    class WrongPassword : Exception()
    class BadFile : Exception()

    private fun derive(password: String, salt: ByteArray, alg: Int, iter: Int): Pair<ByteArray, ByteArray> {
        val name = if (alg == 2) "PBKDF2WithHmacSHA256" else "PBKDF2WithHmacSHA1"
        val bytes = SecretKeyFactory.getInstance(name).generateSecret(PBEKeySpec(password.toCharArray(), salt, iter, 512)).encoded
        return bytes.copyOfRange(0, 32) to bytes.copyOfRange(32, 64)
    }

    private fun verifier(macKey: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256").run {
            init(SecretKeySpec(macKey, "HmacSHA256"))
            doFinal("nj-vault-verify".toByteArray())
        }

    private fun cipher(mode: Int, key: ByteArray, iv: ByteArray) =
        Cipher.getInstance("AES/CTR/NoPadding").apply { init(mode, SecretKeySpec(key, "AES"), IvParameterSpec(iv)) }

    fun suggestedName(): String = "NJ-Tresor-" + SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) + ".njvault"

    /** Schreibt alle Tresor-Dateien verschlüsselt nach [out]; gibt die Anzahl zurück. */
    fun backup(context: Context, out: OutputStream, password: String): Int {
        val entries = NjVault.list(context)
        val alg = if (Build.VERSION.SDK_INT >= 26) 2 else 1
        val rnd = SecureRandom()
        val salt = ByteArray(16).also(rnd::nextBytes)
        val iv = ByteArray(16).also(rnd::nextBytes)
        val (encKey, macKey) = derive(password, salt, alg, ITER)
        DataOutputStream(out).apply {
            write(MAGIC.toByteArray())
            writeByte(alg)
            writeInt(ITER)
            write(salt)
            write(iv)
            write(verifier(macKey))
            flush()
        }
        val cos = CipherOutputStream(out, cipher(Cipher.ENCRYPT_MODE, encKey, iv))
        ZipOutputStream(cos).use { zip ->
            zip.setLevel(Deflater.NO_COMPRESSION)
            zip.putNextEntry(ZipEntry("index.json"))
            zip.write(json.encodeToString(entries).toByteArray())
            zip.closeEntry()
            entries.forEach { e ->
                zip.putNextEntry(ZipEntry("files/" + e.id))
                NjVault.file(context, e).inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return entries.size
    }

    /** Liest eine Sicherung und fügt fehlende Dateien dem Tresor hinzu; gibt die Anzahl zurück. */
    fun restore(context: Context, input: InputStream, password: String): Int {
        val din = DataInputStream(input)
        val magic = ByteArray(4).also { din.readFully(it) }
        if (String(magic) != MAGIC) throw BadFile()
        val alg = din.readUnsignedByte()
        val iter = din.readInt()
        if (iter !in 1000..10_000_000) throw BadFile()
        val salt = ByteArray(16).also { din.readFully(it) }
        val iv = ByteArray(16).also { din.readFully(it) }
        val check = ByteArray(32).also { din.readFully(it) }
        val (encKey, macKey) = derive(password, salt, alg, iter)
        if (!MessageDigest.isEqual(check, verifier(macKey))) throw WrongPassword()
        val dir = NjVault.dir(context)
        val existing = NjVault.list(context)
        var index: List<NjVault.Entry> = emptyList()
        val written = mutableMapOf<String, File>()
        ZipInputStream(CipherInputStream(din, cipher(Cipher.DECRYPT_MODE, encKey, iv))).use { zip ->
            while (true) {
                val z = zip.nextEntry ?: break
                when {
                    z.name == "index.json" -> index = json.decodeFromString(zip.readBytes().decodeToString())
                    z.name.startsWith("files/") -> {
                        val id = z.name.removePrefix("files/").filter { it.isLetterOrDigit() || it == '_' }
                        if (id.isEmpty()) continue
                        val tmp = File(dir, "restore_$id.part")
                        tmp.outputStream().use { zip.copyTo(it) }
                        written[id] = tmp
                    }
                }
            }
        }
        var added = 0
        val merged = existing.toMutableList()
        index.forEach { e ->
            val tmp = written.remove(e.id) ?: return@forEach
            val dup = existing.any { it.name == e.name && it.size == e.size }
            if (dup) { tmp.delete(); return@forEach }
            val newId = if (File(dir, e.id).exists()) System.currentTimeMillis().toString() + "_" + added + "_r" else e.id
            if (tmp.renameTo(File(dir, newId))) {
                merged += e.copy(id = newId)
                added++
            } else tmp.delete()
        }
        written.values.forEach { it.delete() }
        NjVault.saveIndex(context, merged)
        return added
    }
}

/** Karte im Tresor: Warnhinweis + „Sicherung speichern“ / „Sicherung wiederherstellen“. */
@Composable
fun NjVaultBackupCard(onRestored: () -> Unit) {
    val c = LocalGlassColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf<Int?>(null) }
    var ask by remember { mutableStateOf<Pair<Boolean, Uri>?>(null) } // (isBackup, uri)

    val createLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) ask = true to uri
    }
    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) ask = false to uri
    }

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(GlassPalette.Gold.copy(alpha = .14f)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("⚠ " + stringResource(R.string.nj_vb_warning), color = c.ink, fontSize = 12.5.sp, lineHeight = 18.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                    "💾 " + stringResource(R.string.nj_vb_backup) to { createLauncher.launch(NjVaultBackup.suggestedName()) },
                    "📥 " + stringResource(R.string.nj_vb_restore) to { openLauncher.launch(arrayOf("*/*")) },
                )
                .forEach { (label, action) ->
                    Text(
                        label,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(GlassPalette.Navy)
                            .clickable(enabled = busy == null) { action() }.padding(vertical = 10.dp),
                    )
                }
        }
        busy?.let { Text("⏳ " + stringResource(it), color = GlassPalette.Teal, fontSize = 12.5.sp, fontWeight = FontWeight.Bold) }
    }

    ask?.let { (isBackup, uri) ->
        var pw by remember { mutableStateOf("") }
        var pw2 by remember { mutableStateOf("") }
        val ok = if (isBackup) pw.length >= 6 && pw == pw2 else pw.isNotEmpty()
        AlertDialog(
            onDismissRequest = { ask = null },
            title = { Text(stringResource(if (isBackup) R.string.nj_vb_backup else R.string.nj_vb_restore)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(if (isBackup) R.string.nj_vb_pw_hint else R.string.nj_vb_pw_restore_hint), fontSize = 13.sp)
                    OutlinedTextField(
                        pw, { pw = it }, label = { Text(stringResource(R.string.nj_vb_password)) }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    )
                    if (isBackup)
                        OutlinedTextField(
                            pw2, { pw2 = it }, label = { Text(stringResource(R.string.nj_vb_password2)) }, singleLine = true,
                            isError = pw2.isNotEmpty() && pw2 != pw,
                            visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        )
                }
            },
            confirmButton = {
                TextButton(enabled = ok, onClick = {
                    val password = pw
                    ask = null
                    busy = if (isBackup) R.string.nj_vb_working_backup else R.string.nj_vb_working_restore
                    scope.launch {
                        val msg = withContext(Dispatchers.IO) {
                            runCatching {
                                if (isBackup)
                                    context.contentResolver.openOutputStream(uri)!!.use { o -> NjVaultBackup.backup(context, o.buffered(1 shl 16), password).also { o.flush() } }
                                        .let { context.getString(R.string.nj_vb_done_backup, it) }
                                else
                                    context.contentResolver.openInputStream(uri)!!.use { i -> NjVaultBackup.restore(context, i.buffered(1 shl 16), password) }
                                        .let { context.getString(R.string.nj_vb_done_restore, it) }
                            }.getOrElse {
                                context.getString(
                                    when (it) {
                                        is NjVaultBackup.WrongPassword -> R.string.nj_vb_wrong_pw
                                        is NjVaultBackup.BadFile -> R.string.nj_vb_bad_file
                                        else -> R.string.nj_tool_failed
                                    }
                                )
                            }
                        }
                        busy = null
                        ToastUtil.makeToast(msg)
                        if (!isBackup) onRestored()
                    }
                }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { ask = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
