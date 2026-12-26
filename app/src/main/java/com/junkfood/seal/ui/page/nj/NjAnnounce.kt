package com.junkfood.seal.ui.page.nj

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.junkfood.seal.R
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateString
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/**
 * 4.22.0 – „إعلان من نورس“ (Entwurf „أ“, Lautsprecher-Blatt von unten).
 * Inhalt kommt aus einer kleinen Datei auf der Website (`ann.json` im Hauptordner von GitHub Pages),
 * damit ein neuer Hinweis **ohne neue App-Version** erscheint. Kein Konto, keine Kennung, kein Tracking:
 * die App lädt nur die öffentliche Datei.
 *
 * status: "off" = nichts, "test" = nur Geräte im Testmodus (jedes Öffnen), "all" = alle, je Gerät einmal (pro id).
 * Testmodus: 7× auf die Unterschrift in „كلمة من نورس“ tippen.
 */
object NjAnnounce {
    const val URL = "https://nawrasjessri.github.io/NJ-Video/ann.json"
    private const val URL2 = "https://raw.githubusercontent.com/NawrasJessri/NJ-Video/main/ann.json"
    private const val SEEN = "nj_ann_seen"
    private const val TEST = "nj_ann_test"

    data class Ann(
        val id: String,
        val status: String,
        val title: String,
        val body: String,
        val button: String,
        val url: String,
        val image: String,
    )

    /** Das Blatt, das gerade gezeigt werden soll (null = keins). */
    val current = MutableStateFlow<Ann?>(null)

    fun testMode(): Boolean = runCatching { TEST.getBoolean(false) }.getOrDefault(false)

    fun toggleTest(context: Context, scope: kotlinx.coroutines.CoroutineScope) {
        val on = !testMode()
        runCatching { TEST.updateBoolean(on) }
        Toast.makeText(context, if (on) R.string.nj_ann_test_on else R.string.nj_ann_test_off, Toast.LENGTH_LONG).show()
        if (on) scope.launch { check(context) }
    }

    private val client by lazy {
        OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS).readTimeout(10, TimeUnit.SECONDS).build()
    }

    private fun fetch(url: String): String? = runCatching {
        client.newCall(Request.Builder().url("$url?t=${System.currentTimeMillis() / 60_000}").build()).execute().use {
            if (it.isSuccessful) it.body?.string() else null
        }
    }.getOrNull()

    /** Sprache der App → en → ar → erster Eintrag. Ein einfacher Text gilt für alle Sprachen. */
    fun pick(obj: JSONObject, key: String, lang: String): String {
        obj.optJSONObject(key)?.let { m ->
            for (l in listOf(lang, "en", "ar")) m.optString(l).takeIf { it.isNotBlank() }?.let { return it }
            val keys = m.keys()
            while (keys.hasNext()) m.optString(keys.next()).takeIf { it.isNotBlank() }?.let { return it }
            return ""
        }
        return obj.optString(key).trim()
    }

    /** Liest die Datei; liefert die Anzeige oder null (aus, abgelaufen, schon gesehen …). */
    fun parse(json: String, lang: String, today: String, seen: String, test: Boolean): Ann? = runCatching {
        val o = JSONObject(json)
        val id = o.optString("id").trim()
        val status = o.optString("status", "off").trim().lowercase()
        if (id.isEmpty()) return null
        val until = o.optString("until").trim()
        if (until.isNotEmpty() && today > until) return null
        val show = when (status) {
            "all" -> test || seen != id
            "test" -> test
            else -> false
        }
        if (!show) return null
        val url = o.optString("url").trim().takeIf { it.startsWith("https://") || it.startsWith("http://") }.orEmpty()
        val image = o.optString("image").trim().takeIf { it.startsWith("https://") }.orEmpty()
        val title = pick(o, "title", lang)
        val body = pick(o, "body", lang)
        if (title.isBlank() && body.isBlank()) return null
        Ann(id, status, title, body, pick(o, "button", lang), url, image)
    }.getOrNull()

    suspend fun check(context: Context) {
        val json = withContext(Dispatchers.IO) { fetch(URL) ?: fetch(URL2) } ?: return
        val lang = runCatching { NjAppLanguage.tag() }.getOrDefault("").ifEmpty { java.util.Locale.getDefault().language }
        val today = java.time.LocalDate.now().toString()
        val ann = parse(json, lang, today, runCatching { SEEN.getString("") }.getOrDefault(""), testMode())
        if (ann != null) current.value = ann
    }

    /** Schließen oder Knopf: bei „all“ nie wieder zeigen (im Testmodus kommt er beim nächsten Öffnen wieder). */
    fun done(ann: Ann) {
        if (ann.status == "all" && !testMode()) runCatching { SEEN.updateString(ann.id) }
        current.value = null
    }

    fun open(context: Context, ann: Ann) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ann.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

private val AnnNavy = Color(0xFF13284A)
private val AnnDeep = Color(0xFF0B1526)
private val AnnGold = Color(0xFFF2C66D)
private val AnnGoldLight = Color(0xFFF8DC98)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NjAnnounceSheet(ann: NjAnnounce.Ann, onDone: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDone,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = AnnDeep,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
    ) { NjAnnounceContent(ann, onDone) }
}

@Composable
fun NjAnnounceContent(ann: NjAnnounce.Ann, onDone: () -> Unit) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(AnnNavy, AnnDeep)))
            .border(1.dp, Brush.verticalGradient(listOf(AnnGold.copy(alpha = .45f), Color.Transparent)), RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
            .heightIn(max = 680.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.align(Alignment.CenterHorizontally).size(width = 42.dp, height = 4.dp).clip(CircleShape).background(Color.White.copy(alpha = .28f)))
        if (ann.image.isNotEmpty())
            AsyncImage(
                model = ann.image, contentDescription = null, contentScale = ContentScale.Fit,
                // eigenes Seitenverhältnis (quadratisch/hoch), nie beschneiden – Plakate enthalten Text
                modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp).clip(RoundedCornerShape(20.dp))
                    .border(1.dp, Color.White.copy(alpha = .12f), RoundedCornerShape(20.dp)),
            )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "📢 " + stringResource(R.string.nj_ann_tag), color = AnnDeep, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.clip(CircleShape).background(Brush.horizontalGradient(listOf(AnnGoldLight, AnnGold))).padding(horizontal = 12.dp, vertical = 3.dp),
            )
            if (ann.status == "test")
                Text(
                    stringResource(R.string.nj_ann_test_badge), color = AnnGold, fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(CircleShape).border(1.dp, AnnGold.copy(alpha = .6f), CircleShape).padding(horizontal = 12.dp, vertical = 2.dp),
                )
        }
        if (ann.title.isNotBlank())
            Text(ann.title, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 29.sp)
        if (ann.body.isNotBlank())
            Text(ann.body, color = Color(0xFFC9D6EA), fontSize = 15.sp, lineHeight = 23.sp)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (ann.url.isNotEmpty())
                Text(
                    ann.button.ifBlank { stringResource(R.string.nj_ann_more) }, color = AnnDeep, fontSize = 15.5.sp, fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center, maxLines = 2,
                    modifier = Modifier.weight(1f).clip(CircleShape).background(Brush.horizontalGradient(listOf(AnnGoldLight, AnnGold)))
                        .clickable { NjAnnounce.open(context, ann); onDone() }.padding(vertical = 12.dp, horizontal = 10.dp),
                )
            Text(
                stringResource(R.string.nj_ann_close), color = Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center, maxLines = 2,
                modifier = Modifier.weight(1f).clip(CircleShape).background(Color.White.copy(alpha = .08f))
                    .border(1.dp, Color.White.copy(alpha = .16f), CircleShape)
                    .clickable { onDone() }.padding(vertical = 12.dp, horizontal = 10.dp),
            )
        }
        Row(
            Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Image(
                painterResource(R.drawable.nj_share_face), null, contentScale = ContentScale.Crop,
                modifier = Modifier.size(28.dp).clip(CircleShape).border(1.5.dp, AnnGold, CircleShape),
            )
            Text(
                stringResource(R.string.nj_ann_from, stringResource(R.string.nj_name).replace(' ', '\u00A0')),
                color = Color.White.copy(alpha = .7f), fontSize = 12.5.sp,
            )
        }
    }
}
