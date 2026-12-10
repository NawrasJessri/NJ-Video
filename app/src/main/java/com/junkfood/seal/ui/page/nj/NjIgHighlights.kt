package com.junkfood.seal.ui.page.nj

import android.content.Context
import android.webkit.CookieManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.util.DatabaseUtil
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * 3.6.0 – Instagram (Entwurf 4أ): Story-Kreise „Heute“ + Highlights eines Kontos, darunter das Raster,
 * „Alle speichern“. Nutzt die Anmeldung aus dem eingebauten Browser (Cookies bleiben auf dem Handy).
 */
object NjIg {
    data class Profile(val id: String, val username: String, val name: String, val pic: String?)

    data class Reel(val id: String, val title: String, val cover: String?, val count: Int)

    data class Item(val id: String, val video: String?, val image: String?, val takenAt: Long) {
        val isVideo get() = video != null
    }

    private const val APP_ID = "936619743392459"
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val client by lazy { OkHttpClient.Builder().connectTimeout(12, TimeUnit.SECONDS).readTimeout(40, TimeUnit.SECONDS).build() }

    private val reserved = setOf("explore", "reels", "reel", "p", "accounts", "direct", "stories", "tv", "about", "developer", "legal", "api", "web", "challenge")

    /** Benutzername aus einer Instagram-Adresse (Profil- oder Story-Seite). */
    fun usernameFrom(url: String?): String? {
        url ?: return null
        val segs = runCatching { android.net.Uri.parse(url).pathSegments }.getOrNull()?.filter { it.isNotBlank() } ?: return null
        if (segs.isEmpty()) return null
        if (segs[0] == "stories" && segs.size >= 2 && segs[1] != "highlights") return segs[1]
        return segs[0].takeIf { it !in reserved && Regex("[A-Za-z0-9._]{1,30}").matches(it) }
    }

    private fun cookie(): String = CookieManager.getInstance().getCookie("https://www.instagram.com").orEmpty()

    private fun csrf(): String = Regex("""csrftoken=([^;]+)""").find(cookie())?.groupValues?.get(1).orEmpty()

    private fun api(path: String, referer: String): JsonObject? {
        val req =
            Request.Builder()
                .url("https://www.instagram.com/api/v1/$path")
                .header("User-Agent", NjFbLogin.UA)
                .header("X-IG-App-ID", APP_ID)
                .header("X-Requested-With", "XMLHttpRequest")
                .header("X-CSRFToken", csrf())
                .header("Referer", referer)
                .header("Cookie", cookie())
                .build()
        client.newCall(req).execute().use { r ->
            if (!r.isSuccessful) return null
            return json.parseToJsonElement(r.body.string()) as? JsonObject
        }
    }

    fun profile(username: String): Profile? {
        val u = (api("users/web_profile_info/?username=$username", "https://www.instagram.com/$username/")?.get("data") as? JsonObject)?.get("user") as? JsonObject ?: return null
        return Profile(u.s("id") ?: return null, u.s("username") ?: username, u.s("full_name").orEmpty(), u.s("profile_pic_url_hd") ?: u.s("profile_pic_url"))
    }

    fun highlights(p: Profile): List<Reel> {
        val tray = api("highlights/${p.id}/highlights_tray/", "https://www.instagram.com/${p.username}/")?.get("tray") as? JsonArray ?: return emptyList()
        return tray.mapNotNull { e ->
            val o = e as? JsonObject ?: return@mapNotNull null
            val cover = ((o["cover_media"] as? JsonObject)?.get("cropped_image_version") as? JsonObject)?.s("url")
            Reel(o.s("id") ?: return@mapNotNull null, o.s("title").orEmpty(), cover, (o["media_count"] as? JsonPrimitive)?.intOrNull ?: 0)
        }
    }

    /** Einträge einer Story („Heute“ = Benutzer-ID) oder eines Highlights („highlight:…“). */
    fun items(reelId: String, username: String): List<Item> {
        val root = api("feed/reels_media/?reel_ids=${android.net.Uri.encode(reelId)}", "https://www.instagram.com/$username/") ?: return emptyList()
        val reel =
            ((root["reels"] as? JsonObject)?.get(reelId) as? JsonObject)
                ?: (root["reels_media"] as? JsonArray)?.firstOrNull() as? JsonObject
                ?: return emptyList()
        return parseItems(reel)
    }

    fun parseItems(reel: JsonObject): List<Item> =
        (reel["items"] as? JsonArray)?.mapNotNull { e ->
            val o = e as? JsonObject ?: return@mapNotNull null
            val video = (o["video_versions"] as? JsonArray)?.mapNotNull { it as? JsonObject }?.maxByOrNull { ((it["width"] as? JsonPrimitive)?.intOrNull ?: 0) }?.s("url")
            val image = ((o["image_versions2"] as? JsonObject)?.get("candidates") as? JsonArray)?.mapNotNull { it as? JsonObject }?.maxByOrNull { ((it["width"] as? JsonPrimitive)?.intOrNull ?: 0) }?.s("url")
            Item(o.s("pk") ?: o.s("id") ?: return@mapNotNull null, video, image, (o["taken_at"] as? JsonPrimitive)?.longOrNull ?: 0)
        }.orEmpty()

    private fun JsonObject.s(k: String): String? = (this[k] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

    private fun fetch(url: String, to: File): Boolean =
        runCatching {
                val req = Request.Builder().url(url).header("User-Agent", NjFbLogin.UA).header("Referer", "https://www.instagram.com/").build()
                client.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) return false
                    r.body.byteStream().use { input -> to.outputStream().use { input.copyTo(it) } }
                }
                to.length() > 5_000
            }
            .getOrDefault(false)

    /** Speichert einen Eintrag: Video nach NJ Video/Video/Instagram, Bild in die Galerie. */
    fun save(context: Context, item: Item, username: String, label: String): Boolean {
        val stamp = java.text.SimpleDateFormat("yyyy-MM-dd HH.mm", java.util.Locale.US).format(java.util.Date((if (item.takenAt > 0) item.takenAt else System.currentTimeMillis() / 1000) * 1000))
        val name = NjSmartDl.safe("Instagram $username $label $stamp ${item.id.takeLast(5)}")
        if (item.video != null) {
            val dir = File(App.videoDownloadDir, "Instagram").apply { mkdirs() }
            val out = File(dir, "$name.mp4")
            if (out.exists() && out.length() > 5_000) return true
            if (!fetch(item.video, out)) {
                out.delete()
                return false
            }
            android.media.MediaScannerConnection.scanFile(context, arrayOf(out.absolutePath), null, null)
            runCatching {
                kotlinx.coroutines.runBlocking {
                    DatabaseUtil.insertInfo(
                        DownloadedVideoInfo(0, name, "@$username", "https://www.instagram.com/$username/", item.image.orEmpty(), out.absolutePath, "Instagram")
                    )
                }
            }
            return true
        }
        val img = item.image ?: return false
        val tmp = File(context.cacheDir, "nj_ig.img")
        if (!fetch(img, tmp)) return false
        val bytes = tmp.readBytes().also { tmp.delete() }
        val ext = if (bytes.size > 12 && String(bytes, 8, 4) == "WEBP") "webp" else if (bytes[0] == 0x89.toByte()) "png" else "jpg"
        return NjImages.saveImage(context, bytes, name, ext) != null
    }
}

private val Navy = Color(0xFF0B1D36)
private val Gold = Color(0xFFF6CF72)
private val IgRing = Brush.linearGradient(listOf(Color(0xFFFEDA75), Color(0xFFFA7E1E), Color(0xFFD62976), Color(0xFF962FBF), Color(0xFF4F5BD5)))

/** Ganze Seite über dem Browser: Konto, Kreise (Heute + Highlights), Raster, „Alle speichern“. */
@Composable
fun NjIgProfileSheet(initialUser: String?, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var user by remember { mutableStateOf(initialUser.orEmpty()) }
    var asked by remember { mutableStateOf(initialUser) }
    var profile by remember { mutableStateOf<NjIg.Profile?>(null) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var reels by remember { mutableStateOf<List<NjIg.Reel>>(emptyList()) }
    var selected by remember { mutableStateOf<String?>(null) }
    var items by remember { mutableStateOf<List<NjIg.Item>?>(null) }
    var todayCount by remember { mutableIntStateOf(-1) }
    var saving by remember { mutableStateOf(false) }
    var savedMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(asked) {
        val name = asked?.trim()?.removePrefix("@") ?: return@LaunchedEffect
        if (name.isEmpty()) return@LaunchedEffect
        loading = true
        failed = false
        val p = withContext(Dispatchers.IO) { runCatching { NjIg.profile(name) }.getOrNull() }
        profile = p
        if (p == null) {
            failed = true
            loading = false
            return@LaunchedEffect
        }
        val today = withContext(Dispatchers.IO) { runCatching { NjIg.items(p.id, p.username) }.getOrDefault(emptyList()) }
        todayCount = today.size
        reels = withContext(Dispatchers.IO) { runCatching { NjIg.highlights(p) }.getOrDefault(emptyList()) }
        selected = p.id
        items = today
        loading = false
    }

    fun select(id: String) {
        val p = profile ?: return
        selected = id
        items = null
        scope.launch { items = withContext(Dispatchers.IO) { runCatching { NjIg.items(id, p.username) }.getOrDefault(emptyList()) } }
    }

    fun label(): String = profile?.let { p -> if (selected == p.id) "Story" else reels.firstOrNull { it.id == selected }?.title.orEmpty() }.orEmpty()

    fun saveAll(list: List<NjIg.Item>) {
        val p = profile ?: return
        saving = true
        savedMsg = null
        scope.launch {
            val lbl = label()
            val ok = withContext(Dispatchers.IO) { list.count { runCatching { NjIg.save(context, it, p.username, lbl) }.getOrDefault(false) } }
            saving = false
            savedMsg = context.getString(R.string.nj_ig_saved_n, ok, list.size)
        }
    }

    Column(Modifier.fillMaxSize().background(Navy)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("✕", color = Color.White, fontSize = 20.sp, modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(8.dp))
            Text("⭐ " + stringResource(R.string.nj_ig_hl_title), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, modifier = Modifier.weight(1f).padding(start = 6.dp))
        }
        // Konto eingeben
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                user,
                { user = it },
                singleLine = true,
                placeholder = { Text("@username", color = Color.White.copy(.5f)) },
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { asked = user + "​".repeat((0..0).random()) ; asked = user }),
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Gold, unfocusedBorderColor = Color.White.copy(.3f), cursorColor = Gold),
            )
            Text(
                stringResource(R.string.nj_ig_hl_show),
                color = Navy,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(start = 8.dp).clip(RoundedCornerShape(16.dp)).background(Gold).clickable { asked = user }.padding(horizontal = 14.dp, vertical = 12.dp),
            )
        }
        when {
            loading ->
                Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Gold) }
            failed ->
                Text(stringResource(R.string.nj_ig_hl_failed), color = Color(0xFFFFB4A8), fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(20.dp))
            profile == null ->
                Text(stringResource(R.string.nj_ig_hl_hint), color = Color.White.copy(.75f), fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(20.dp))
            else -> {
                val p = profile!!
                // Kopf: Bild mit Ring, Name, Zählung
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Circle(p.pic, 58, true)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text("@" + p.username, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                        Text(stringResource(R.string.nj_ig_hl_counts, todayCount.coerceAtLeast(0), reels.size), color = Color.White.copy(.7f), fontSize = 12.5.sp)
                    }
                    Text("📸", fontSize = 22.sp)
                }
                // Kreise: Heute + Highlights
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (todayCount > 0) Bubble(p.pic, stringResource(R.string.nj_ig_hl_today), selected == p.id) { select(p.id) }
                    reels.forEach { r -> Bubble(r.cover, r.title, selected == r.id) { select(r.id) } }
                }
                val list = items
                Box(Modifier.weight(1f).fillMaxWidth().padding(top = 10.dp)) {
                    when {
                        list == null -> CircularProgressIndicator(color = Gold, modifier = Modifier.align(Alignment.Center))
                        list.isEmpty() -> Text(stringResource(R.string.nj_ig_hl_empty), color = Color.White.copy(.7f), modifier = Modifier.align(Alignment.Center).padding(20.dp), textAlign = TextAlign.Center)
                        else ->
                            LazyVerticalGrid(GridCells.Fixed(3), contentPadding = PaddingValues(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                itemsIndexed(list) { _, it ->
                                    Box(Modifier.fillMaxWidth().aspectRatio(9f / 16f).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(.08f)).clickable(enabled = !saving) { saveAll(listOf(it)) }) {
                                        if (it.image != null) AsyncImageImpl(model = it.image, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                        if (it.isVideo) Text("▶", color = Color.White, fontSize = 14.sp, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).clip(CircleShape).background(Color.Black.copy(.45f)).padding(horizontal = 7.dp, vertical = 3.dp))
                                        Text("⬇", color = Navy, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).clip(CircleShape).background(Gold).padding(horizontal = 7.dp, vertical = 3.dp))
                                    }
                                }
                            }
                    }
                }
                Column(Modifier.fillMaxWidth().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    savedMsg?.let { Text(it, color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(bottom = 8.dp)) }
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(Brush.linearGradient(listOf(Gold, Color(0xFFD48A1C))))
                            .clickable(enabled = !saving && !list.isNullOrEmpty()) { list?.let { saveAll(it) } }
                            .padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (saving) CircularProgressIndicator(Modifier.size(20.dp), color = Navy, strokeWidth = 2.dp)
                        Text(
                            "  ⬇ " + stringResource(R.string.nj_ig_hl_save_all, list?.size ?: 0),
                            color = Navy,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Circle(url: String?, size: Int, ring: Boolean) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(if (ring) IgRing else Brush.linearGradient(listOf(Color.White.copy(.3f), Color.White.copy(.1f)))).padding(3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxSize().clip(CircleShape).background(Navy).padding(2.dp)) {
            Box(Modifier.fillMaxSize().clip(CircleShape).background(Color.White.copy(.12f))) {
                if (!url.isNullOrEmpty()) AsyncImageImpl(model = url, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
    }
}

@Composable
private fun Bubble(url: String?, title: String, selected: Boolean, onClick: () -> Unit) {
    Column(Modifier.width(72.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.border(if (selected) 2.dp else 0.dp, if (selected) Gold else Color.Transparent, CircleShape).padding(2.dp)) { Circle(url, 60, true) }
        Text(title, color = if (selected) Gold else Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
    }
}

