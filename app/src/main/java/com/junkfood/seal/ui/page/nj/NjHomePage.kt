package com.junkfood.seal.ui.page.nj

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.PlaylistPlay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.outlined.SignalCellularAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.core.content.ContextCompat
import com.junkfood.seal.ui.glass.GlassRow
import com.junkfood.seal.util.NOTIFICATION
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.ui.component.NjAvatar
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassChoice
import com.junkfood.seal.ui.glass.GlassDot
import com.junkfood.seal.ui.glass.GlassIcon
import com.junkfood.seal.ui.glass.GlassBigButton
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassPrimaryButton
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.junkfood.seal.util.ToastUtil
import com.junkfood.seal.util.findURLsFromString
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NjHomePage(
    dialogViewModel: DownloadDialogViewModel,
    onOpenDownloads: () -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp,
    downloader: DownloaderV2 = koinInject(),
    initialText: String = "",
    hostDialogs: Boolean = true,
    onOpenRoute: (String) -> Unit = {},
) {
    val c = LocalGlassColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val windowInfo = LocalWindowInfo.current
    val scope = rememberCoroutineScope()

    // 4.9.0 (س): letzter Link kommt zurück, auch nach dem Schließen der App
    var text by rememberSaveable { mutableStateOf(initialText.ifEmpty { NjLastLink.get() }) }
    LaunchedEffect(text) {
        kotlinx.coroutines.delay(500)
        NjLastLink.set(text)
    }
    // 4.2.0: „Kluges Zurück“ – erst das Eingabefeld leeren, dann erst die App verlassen
    androidx.activity.compose.BackHandler(enabled = text.isNotEmpty()) { text = "" }
    var searchNow by remember { mutableStateOf(0) }
    var clipboardUrl by remember { mutableStateOf<String?>(null) }
    var dismissedClip by rememberSaveable { mutableStateOf("") }
    var showQuality by remember { mutableStateOf(false) }
    var sheetAudio by remember { mutableStateOf(false) }
    var fromShare by remember { mutableStateOf(false) }
    var pendingCellular by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingWhere by remember { mutableStateOf<(() -> Unit)?>(null) }
    var dupAsk by remember { mutableStateOf<Pair<com.junkfood.seal.database.objects.DownloadedVideoInfo, () -> Unit>?>(null) }
    val notifLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    /** Prüft „Nur über WLAN“ und fragt einmalig nach der Benachrichtigungs-Erlaubnis. */
    fun guarded(action: () -> Unit) {
        if (
            Build.VERSION.SDK_INT >= 33 &&
                NOTIFICATION.getBoolean() &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        // 4.9.0: beim ersten Download einmal fragen, wo gespeichert wird
        if (!NjSaveWhere.asked()) {
            pendingWhere = action
            return
        }
        if (PreferenceUtil.isNetworkAvailableForDownload()) action()
        else pendingCellular = action
    }

    val release by NjBus.availableRelease.collectAsState()
    val sharedUrl by NjBus.sharedUrl.collectAsState()

    // Link aus „Teilen“ übernehmen
    LaunchedEffect(sharedUrl) {
        sharedUrl?.let {
            text = it
            fromShare = true
            NjBus.sharedUrl.value = null
        }
    }

    // Kopierten Link automatisch erkennen, sobald die App im Vordergrund ist
    LaunchedEffect(Unit) {
        snapshotFlow { windowInfo.isWindowFocused }
            .filter { it }
            .collect {
                val clip = runCatching { clipboard.getText()?.text }.getOrNull().orEmpty()
                // 4.3.1: mehrere kopierte Links auf einmal übernehmen
                val found = findURLsFromString(clip).distinct().filter { !text.contains(it) }
                clipboardUrl =
                    found.takeIf { it.isNotEmpty() }?.joinToString("\n")?.takeIf { it != dismissedClip }
            }
    }

    val urls = remember(text) { findURLsFromString(text) }

    fun requireUrls(): List<String>? {
        if (urls.isEmpty()) {
            ToastUtil.makeToast(context.getString(R.string.nj_no_link))
            return null
        }
        return urls
    }

    // Startseite ohne Scrollen (Entwürfe a/b/c, siehe NjHomeFit): passt es nicht, eine Stufe dichter
    val fit = NjHomeFit.mode()
    val scroll = rememberScrollState()
    val conf = androidx.compose.ui.platform.LocalConfiguration.current
    val dens = androidx.compose.ui.platform.LocalDensity.current
    val imeOpen by androidx.compose.runtime.rememberUpdatedState(androidx.compose.foundation.layout.WindowInsets.ime.getBottom(dens) > 0)
    var viewport by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var level by remember(fit, conf.screenWidthDp, conf.screenHeightDp, dens.fontScale, urls.isEmpty()) {
        androidx.compose.runtime.mutableIntStateOf(NjHomeFit.start(fit))
    }
    if (fit.isNotEmpty())
        LaunchedEffect(level, scroll.maxValue) {
            // zwei Bilder warten: maxValue gehört sonst noch zur vorigen Stufe
            repeat(2) { androidx.compose.runtime.withFrameNanos {} }
            if (!imeOpen && scroll.maxValue in 1 until Int.MAX_VALUE && level < NjHomeFit.MAX) level++
        }
    Column(
        modifier =
            Modifier.fillMaxSize()
                .statusBarsPadding()
                .onSizeChanged { viewport = it.height }
                .verticalScroll(scroll)
                .then(if (fit == "c") Modifier.heightIn(min = with(dens) { viewport.toDp() }) else Modifier)
                .padding(horizontal = 18.dp)
                .padding(top = if (level >= 1) 6.dp else 10.dp, bottom = bottomPadding + if (fit.isEmpty()) 12.dp else 0.dp),
        verticalArrangement = Arrangement.spacedBy(if (level >= 5) 6.dp else if (level >= 1) 8.dp else if (urls.isEmpty()) 14.dp else 10.dp),
    ) {
        // 4.16.0: einfacher Modus (Entwurf „أ“) – nur Feld, zwei große Tasten und „ملفاتي“; Dialoge unten bleiben
        val easy by NjEasy.on.collectAsState()
        if (NjEasy.forced ?: easy) {
            fun easyUrls(): List<String>? {
                val list = urls.ifEmpty {
                    findURLsFromString(runCatching { clipboard.getText()?.text }.getOrNull().orEmpty()).distinct().also { found ->
                        if (found.isNotEmpty()) text = found.joinToString("\n")
                    }
                }
                if (list.isEmpty()) {
                    ToastUtil.makeToast(context.getString(R.string.nj_no_link))
                    return null
                }
                return list
            }
            NjEasyHome(
                text = text,
                onText = { text = it; fromShare = false },
                onPaste = { text = clipboard.getText()?.text.orEmpty(); clipboardUrl = null },
                onVideo = {
                    easyUrls()?.let { list ->
                        if (list.any(::isPlaylistUrl)) { sheetAudio = false; showQuality = true; return@let }
                        guarded {
                            NjDownloads.enqueueVideo(downloader, list, NjQuality.last(), rememberQuality = false)
                            ToastUtil.makeToast(context.getString(R.string.nj_added_to_queue))
                            text = ""
                            onOpenDownloads()
                        }
                    }
                },
                onAudio = {
                    easyUrls()?.let { list ->
                        if (list.any(::isPlaylistUrl)) { sheetAudio = true; showQuality = true; return@let }
                        guarded {
                            NjDownloads.enqueueAudio(downloader, list)
                            ToastUtil.makeToast(context.getString(R.string.nj_added_to_queue))
                            text = ""
                            onOpenDownloads()
                        }
                    }
                },
                onFiles = onOpenDownloads,
            )
            return@Column
        }
        // 4.6.0 (Entwurf „أ · بطاقة السماء“): Begrüßung oben – Foto, Tageszeit-Himmel, kluge Chips
        NjSkyCard(
            downloader = downloader,
            clipboardUrl = clipboardUrl,
            onPasteClip = {
                clipboardUrl?.let { text = it }
                fromShare = false
                clipboardUrl = null
            },
            onDismissClip = {
                dismissedClip = clipboardUrl.orEmpty()
                clipboardUrl = null
            },
            onOpenDownloads = onOpenDownloads,
            onOpenRoute = onOpenRoute,
            // 4.12.0: mit Link wird der Himmel zur schmalen Leiste (Entwurf „ب“ des Nutzers)
            collapsed = urls.isNotEmpty(),
            dense = level,
        )

        // 3.4.0: Begrüßung + Anlass – seit 4.5.0 weiter unten (Signature Edition: Link einfügen zuerst)

        // 4.9.0: goldene Update-Karte – ist die neue Version schon vorgeladen: „ثبّت الآن بضغطة زر“
        val readyRel by NjUpdate.ready.collectAsState()
        val updProgress by NjUpdate.progress.collectAsState()
        AnimatedVisibility(
            visible = release != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            NjUpdateCard(
                name = release?.name.orEmpty(),
                ready = readyRel != null,
                notes = release?.body.orEmpty(),
                progress = updProgress,
                onInstall = {
                    // 4.15.0: ein Tipp – laden mit Fortschritt in der Karte, dann installieren (kein Dialog)
                    if (readyRel != null) NjUpdate.install(context)
                    else release?.let { NjUpdate.downloadAndInstall(context, it) }
                },
            )
        }

        // Entwurf c: freier Platz liegt über dem Linkfeld, damit Feld und Tasten in der Daumenzone sitzen
        if (fit == "c" && text.isEmpty()) Spacer(Modifier.weight(1f))

        // Großes Link-Feld
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(if (level >= 5) 5.dp else if (level >= 1) 8.dp else if (urls.isEmpty()) 12.dp else 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 4.12.0: Überschrift nur noch bei geteiltem Link – das Feld selbst sagt „الصق رابطاً أو ابحث“
                if (fromShare)
                Text(
                    stringResource(R.string.nj_link_from_share),
                    color = c.inkSoft,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(c.glassStrong)
                        .border(1.dp, c.stroke, RoundedCornerShape(18.dp))
                        .padding(start = 8.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassIcon(Icons.Outlined.Link, GlassTint.Blue, size = 36.dp)
                    TextField(
                        value = text,
                        onValueChange = {
                            text = it
                            fromShare = false
                        },
                        modifier = Modifier.weight(1f),
                        placeholder = {
                            // verkleinert sich statt „Link einfügen oder suc…“ (Sichtprüfung 12/2026)
                            NjAutoText(stringResource(R.string.nj_paste_or_search), c.inkSoft, 15.sp, fontWeight = FontWeight.Normal, minSize = 11.sp, fallbackLines = 2)
                        },
                        textStyle =
                            TextStyle(
                                color = c.ink,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                textDirection = if (urls.isEmpty() && text.isNotEmpty()) TextDirection.Content else TextDirection.Ltr,
                            ),
                        maxLines = if (urls.isEmpty()) 3 else 2,
                        keyboardOptions =
                            KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Search),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { searchNow++ }),
                        colors =
                            TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                cursorColor = GlassPalette.Gold,
                            ),
                    )
                    if (text.isNotEmpty())
                        IconButton(onClick = { text = "" }) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.clear), tint = c.inkSoft)
                        }
                    else {
                        // 4.20.0: „أين زر نسخ الرابط؟“
                        NjCopyHelpButton()
                        IconButton(
                            onClick = {
                                text = clipboard.getText()?.text.orEmpty()
                                clipboardUrl = null
                            }
                        ) {
                            Icon(
                                Icons.Outlined.ContentPaste,
                                stringResource(R.string.paste),
                                tint = c.inkSoft,
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = false, // 4.6.0: als goldener Chip in der Himmelskarte
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(GlassPalette.Teal.copy(alpha = .2f))
                            .clickable {
                                clipboardUrl?.let { text = it }
                                fromShare = false
                                clipboardUrl = null
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GlassDot(GlassPalette.Teal)
                        Column(Modifier.weight(1f)) {
                            val clipCount = clipboardUrl.orEmpty().lines().count { it.isNotBlank() }
                            Text(
                                if (clipCount > 1) stringResource(R.string.nj_clipboard_found_many, clipCount)
                                else stringResource(R.string.nj_clipboard_found),
                                color = c.ink,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                clipboardUrl.orEmpty().lines().first() + if (clipCount > 1) "  (+${clipCount - 1})" else "",
                                color = c.inkSoft,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(textDirection = TextDirection.Ltr),
                            )
                        }
                        Icon(
                            Icons.Rounded.Close,
                            null,
                            tint = c.inkSoft,
                            modifier =
                                Modifier.size(20.dp).clickable {
                                    dismissedClip = clipboardUrl.orEmpty()
                                    clipboardUrl = null
                                },
                        )
                    }
                }
                if (urls.size > 1)
                    Text(
                        stringResource(R.string.nj_links_count, urls.size),
                        color = GlassPalette.Teal,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
            }
        }

        // 3.5.0: Suchen und laden ohne Link (Entwurf أ)
        val isQuery = NjSearch.isQuery(text, urls.isNotEmpty())
        var searchHits by remember { mutableStateOf<List<NjSearch.Hit>>(emptyList()) }
        var searchLoading by remember { mutableStateOf(false) }
        var searchError by remember { mutableStateOf(false) }
        LaunchedEffect(text, searchNow) {
            if (!NjSearch.isQuery(text, urls.isNotEmpty())) { searchHits = emptyList(); searchError = false; return@LaunchedEffect }
            kotlinx.coroutines.delay(if (searchNow > 0) 0 else 900)
            searchLoading = true
            searchError = false
            val q = text
            val r = withContext(Dispatchers.IO) { runCatching { NjSearch.search(q) } }
            searchLoading = false
            searchHits = r.getOrDefault(emptyList())
            searchError = r.isFailure
            if (r.isSuccess && searchHits.isNotEmpty()) NjSearch.remember(q)
        }
        if (isQuery || searchLoading)
            NjSearchResults(
                loading = searchLoading,
                error = searchError,
                hits = searchHits,
                onVideo = { h ->
                    text = h.url
                    sheetAudio = false
                    showQuality = true
                },
                onAudio = { h ->
                    guarded {
                        NjDownloads.enqueueAudio(downloader, listOf(h.url))
                        ToastUtil.makeToast(context.getString(R.string.nj_added_to_queue))
                        text = ""
                    }
                },
            )
        else if (text.isEmpty())
            NjRecentSearches { text = it }

        // Ein klarer Download-Weg (3.1.0): Mit Link → ein Vorschlag + eine Taste, sonst Video/Audio
        val smart = NjSmartLink.of(urls)
        if (smart == NjSmartLink.Match) {
            // 3.6.0: Spotify/Anghami/Apple Music … → passende öffentliche Version finden
            NjMatchCard(urls.first(), downloader) {
                text = ""
                onOpenDownloads()
            }
        } else if (smart == NjSmartLink.FbStory || smart == NjSmartLink.IgStory || smart == NjSmartLink.PinBoard) {
            // 3.3.0: Facebook-Stories → eingebauter Browser
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(GlassPalette.Teal.copy(alpha = .20f), GlassPalette.Gold.copy(alpha = .12f))))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(smart.emoji, fontSize = 26.sp)
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(smart.title), color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                        Text(stringResource(smart.sub), color = c.inkSoft, fontSize = 11.5.sp)
                    }
                }
                if (smart == NjSmartLink.PinBoard)
                    GlassPrimaryButton(smart.emoji + "  " + stringResource(R.string.nj_pin_open), Modifier.fillMaxWidth(), tint = GlassTint.Gold) {
                        NjPinActivity.open(context, urls.first())
                    }
                else
                GlassPrimaryButton(smart.emoji + "  " + stringResource(R.string.nj_fb_open), Modifier.fillMaxWidth(), tint = GlassTint.Gold) {
                    NjFbStoriesActivity.open(context, urls.first())
                }
            }
        } else if (smart != null) {
            // 3.4.0: Gewohnheit pro Webseite (meist Audio/Video) als Vorschlag
            val habit = remember(urls) { if (smart == NjSmartLink.Playlist) null else runCatching { urls.firstOrNull()?.let { NjHabits.prefersAudio(it) } }.getOrNull() }
            var audioPick by remember(smart, habit) { mutableStateOf(habit ?: (smart == NjSmartLink.Audio)) }
            var showLater by remember { mutableStateOf(false) }
            val metered = remember(urls) { runCatching { NjDataSaver.active(context) }.getOrDefault(false) }
            // runCatching: Vorschau/Tests ohne MMKV
            val q = remember(urls) { runCatching { NjDataSaver.quality(context) }.getOrDefault(NjQuality.Q720) }
            val subs = remember(urls) { runCatching { NJ_SUBTITLES.getBoolean() }.getOrDefault(false) }
            val summary =
                when {
                    smart == NjSmartLink.Playlist -> stringResource(R.string.nj_dl_sum_playlist)
                    audioPick -> stringResource(R.string.nj_dl_sum_audio)
                    else -> stringResource(R.string.nj_dl_sum_video, q.label) +
                        if (subs) stringResource(R.string.nj_dl_sum_sub) else ""
                }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(GlassPalette.Teal.copy(alpha = .20f), GlassPalette.Gold.copy(alpha = .12f))))
                    .padding(if (level >= 2) 8.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(if (level >= 2) 5.dp else 8.dp),
            ) {
                // 4.12.0: Kopf in einer Zeile (Titel – Hinweis), nur noch bei Listen – sonst sagt der Umschalter alles
                if (smart == NjSmartLink.Playlist)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(smart.emoji, fontSize = 20.sp)
                    val hTitle = stringResource(smart.title)
                    val hSub = stringResource(smart.sub)
                    Text(
                        androidx.compose.ui.text.buildAnnotatedString {
                            pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = c.ink)); append(hTitle); pop()
                            pushStyle(androidx.compose.ui.text.SpanStyle(fontSize = 11.5.sp, color = c.inkSoft)); append("  –  $hSub"); pop()
                        },
                        modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (smart != NjSmartLink.Playlist)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(false to ("🎬 " + stringResource(R.string.nj_video)), true to ("🎵 " + stringResource(R.string.nj_audio))).forEach { (isAudio, label) ->
                            val sel = audioPick == isAudio
                            Text(
                                label,
                                color = if (sel) Color.White else c.ink,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                                    .background(if (sel) (if (isAudio) GlassPalette.Gold else GlassPalette.Teal) else c.chip)
                                    .clickable { audioPick = isAudio }
                                    .padding(vertical = 9.dp),
                            )
                        }
                    }
                // 4.12.0 (Entwurf „ب“ + Schalter aus „أ“): alle Zusatzwege als eine Reihe kleiner Chips
                var preset by remember(audioPick) { mutableStateOf(false) }
                var showPage by remember { mutableStateOf(false) }
                val single = smart != NjSmartLink.Playlist && urls.size == 1
                if (smart != NjSmartLink.Playlist)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        NjOptChip(
                            (if (preset) "✓ " else "") + stringResource(if (audioPick) R.string.nj_preset_listen else R.string.nj_preset_whatsapp),
                            selected = preset, selColor = if (audioPick) GlassPalette.Gold else Color(0xFF25A24A),
                        ) { preset = !preset }
                        if (single) NjOptChip("▶ " + stringResource(R.string.nj_listen_first), textColor = Color(0xFFB07A10)) { njListen(context, urls.first(), "") }
                        NjOptChip("⏰ " + stringResource(R.string.nj_later_btn)) { if (requireUrls() != null) showLater = true }
                        // Startseite ohne Scrollen: „تنزيل متقدّم“ rückt in die Chip-Reihe
                        if (level >= 3)
                            NjOptChip("⚙ " + stringResource(R.string.nj_advanced_download)) {
                                dialogViewModel.postAction(DownloadDialogViewModel.Action.ShowSheet(urls.ifEmpty { null }))
                            }
                        if (single && NjPageVideos.offerFor(urls.first()))
                            NjOptChip("🔎 " + stringResource(R.string.nj_page_videos)) { showPage = true }
                    }
                if (preset)
                    Text(stringResource(if (audioPick) R.string.nj_preset_listen_desc else R.string.nj_preset_whatsapp_desc), color = c.inkSoft, fontSize = 12.sp)
                if (habit != null && habit == audioPick)
                    Text("🧠 " + stringResource(if (habit) R.string.nj_habit_audio else R.string.nj_habit_video), color = c.inkSoft, fontSize = 12.sp)
                if (metered && !audioPick && smart != NjSmartLink.Playlist && level < 5)
                    Text("📶 " + stringResource(R.string.nj_net_mobile_hint, q.label), color = c.inkSoft, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (showPage)
                    NjPageVideosDialog(urls.first(), audioPick, onDismiss = { showPage = false }) { picked ->
                        showPage = false
                        guarded {
                            if (audioPick) NjDownloads.enqueueAudio(downloader, picked)
                            else NjDownloads.enqueueVideo(downloader, picked, q, subs, rememberQuality = false)
                            ToastUtil.makeToast(context.getString(R.string.nj_added_to_queue))
                            text = ""
                            onOpenDownloads()
                        }
                    }
                if (showLater)
                    NjLaterDialog(onDismiss = { showLater = false }) { mode ->
                        showLater = false
                        val list = requireUrls() ?: return@NjLaterDialog
                        NjLater.add(context, list, audioPick, NjQuality.last(), mode)
                        ToastUtil.makeToast(context.getString(if (mode == NjLater.MODE_WIFI) R.string.nj_later_added_wifi else R.string.nj_later_added_night))
                        text = ""
                    }
                // Zusammenfassung + „تغيير“ in einer Zeile
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("✔ $summary", color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text(
                        "⚙ " + stringResource(R.string.nj_dl_change),
                        color = GlassPalette.Teal,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable {
                            if (requireUrls() != null) {
                                sheetAudio = audioPick && smart != NjSmartLink.Playlist
                                showQuality = true
                            }
                        }.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                GlassPrimaryButton(
                    "⬇  " + stringResource(R.string.nj_dl_now),
                    Modifier.fillMaxWidth(),
                    tint = if (audioPick) GlassTint.Gold else GlassTint.Teal,
                ) {
                    val list = requireUrls() ?: return@GlassPrimaryButton
                    if (smart == NjSmartLink.Playlist) {
                        sheetAudio = false
                        showQuality = true
                        return@GlassPrimaryButton
                    }
                    val go = {
                        guarded {
                            when {
                                audioPick && preset -> NjDownloads.enqueueListen(downloader, list)
                                audioPick -> NjDownloads.enqueueAudio(downloader, list)
                                preset -> NjDownloads.enqueueWhatsApp(downloader, list)
                                else -> NjDownloads.enqueueVideo(downloader, list, q, subs, rememberQuality = false)
                            }
                            ToastUtil.makeToast(context.getString(R.string.nj_added_to_queue))
                            text = ""
                        }
                    }
                    // „Schon geladen?“ (3.2.0)
                    scope.launch {
                        val d = runCatching { NjQuick.alreadyDownloaded(list) }.getOrDefault(emptyList())
                        if (d.isNotEmpty()) dupAsk = d.first() to go else go()
                    }
                }
            }
        } else
        // Zwei große Tasten (noch kein Link)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            GlassBigButton(
                text = stringResource(R.string.nj_video),
                subText = "MP4",
                icon = Icons.Outlined.Videocam,
                tint = GlassTint.Blue,
                modifier = Modifier.weight(1f),
            ) {
                if (requireUrls() != null) {
                    sheetAudio = false
                    showQuality = true
                }
            }
            GlassBigButton(
                text = stringResource(R.string.nj_audio),
                subText = "MP3",
                icon = Icons.Outlined.MusicNote,
                tint = GlassTint.Gold,
                modifier = Modifier.weight(1f),
            ) {
                requireUrls()?.let {
                    if (it.any(::isPlaylistUrl)) {
                        sheetAudio = true
                        showQuality = true
                        return@let
                    }
                    guarded {
                        NjDownloads.enqueueAudio(downloader, it)
                        ToastUtil.makeToast(context.getString(R.string.nj_added_to_queue))
                        text = ""
                        onOpenDownloads()
                    }
                }
            }
        }

        // Bilder aus Beiträgen (Instagram, Facebook …)
        if (urls.any(NjImages::looksLikeImagePost)) {
            var imgBusy by remember { mutableStateOf(false) }
            com.junkfood.seal.ui.glass.GlassPrimaryButton(
                stringResource(if (imgBusy) R.string.nj_img_loading else R.string.nj_img_download),
                Modifier.fillMaxWidth(),
                tint = GlassTint.Teal,
                icon = Icons.Outlined.Image,
            ) {
                if (imgBusy) return@GlassPrimaryButton
                imgBusy = true
                scope.launch {
                    var n = 0
                    urls.filter(NjImages::looksLikeImagePost).forEach { n += NjImages.download(context, it) }
                    imgBusy = false
                    ToastUtil.makeToast(if (n > 0) context.getString(R.string.nj_img_saved, n) else context.getString(R.string.nj_img_none))
                }
            }
        }

        // 4.3.0: erweiterter Download (früher unter „Weitere Optionen“) als kleiner Link
        val advancedInChips =
            level >= 3 && smart != null &&
                smart !in listOf(NjSmartLink.Match, NjSmartLink.FbStory, NjSmartLink.IgStory, NjSmartLink.PinBoard, NjSmartLink.Playlist)
        if (!advancedInChips) Text(
            "⚙  " + stringResource(R.string.nj_advanced_download),
            color = c.inkSoft,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(12.dp))
                .clickable { dialogViewModel.postAction(DownloadDialogViewModel.Action.ShowSheet(urls.ifEmpty { null })) }
                // Entwürfe a–c: volle 48 dp Tippfläche
                .then(if (fit.isEmpty()) Modifier else Modifier.heightIn(min = 48.dp).wrapContentHeight())
                .padding(horizontal = 12.dp, vertical = 4.dp),
        )

        // 4.13.1: Bereich „التنزيلات“ auf Wunsch des Nutzers entfernt – eigener Tab ملفاتي/Downloads;
        // laufende Downloads zeigen Himmelskarte (Chip) und schwebende Kapsel. Nicht wieder einfügen.
        NjStorageCard { onOpenRoute(com.junkfood.seal.ui.common.Route.NJ_CLEAN) }

        // 4.15.1: „كلمة من نورس“ auf Wunsch des Nutzers in die Einstellungen verschoben – Startseite ohne Scrollen, nicht zurückholen

        // 4.10.1: Abkürzungen auf Wunsch des Nutzers entfernt – alle Werkzeuge im Tab „الأدوات“

        // 4.3.0: „لك“ – Begrüßung, Willkommen zurück, Wochenrückblick, Lied des Tages
        if (level < 5) NjPersonalCards(slim = level >= 1)
        if (fit.isEmpty()) Spacer(Modifier.height(4.dp))
    }

    // Qualitätsauswahl vor dem Video-Download
    if (showQuality) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val dataSaver = remember { NjDataSaver.active(context) }
        var quality by remember { mutableStateOf(NjDataSaver.quality(context)) }
        var subtitles by remember { mutableStateOf(NJ_SUBTITLES.getBoolean()) }
        var clipOn by remember { mutableStateOf(false) }
        val hasPlaylist = urls.any(::isPlaylistUrl)
        var wholePlaylist by remember { mutableStateOf(hasPlaylist) }
        var clipFrom by remember { mutableStateOf("0:00") }
        var clipTo by remember { mutableStateOf("") }
        val clipStart = parseTime(clipFrom)
        val clipEnd = parseTime(clipTo)
        val clipValid = !clipOn || (clipStart != null && clipEnd != null && clipEnd > clipStart)
        ModalBottomSheet(
            onDismissRequest = { showQuality = false },
            sheetState = sheetState,
            containerColor = c.glassStrong,
            shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GlassIcon(
                        if (sheetAudio) Icons.Outlined.MusicNote else Icons.Outlined.Videocam,
                        if (sheetAudio) GlassTint.Gold else GlassTint.Blue,
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(if (sheetAudio) R.string.nj_audio else R.string.nj_quality),
                            color = c.ink,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            urls.firstOrNull().orEmpty() +
                                if (urls.size > 1) "  (+${urls.size - 1})" else "",
                            color = c.inkSoft,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(textDirection = TextDirection.Ltr),
                        )
                    }
                }
                if (hasPlaylist)
                    GlassRow(
                        icon = Icons.Outlined.PlaylistPlay,
                        tint = GlassTint.Teal,
                        title = stringResource(R.string.nj_whole_playlist),
                        subtitle = stringResource(R.string.nj_whole_playlist_desc),
                        checked = wholePlaylist,
                        modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(c.chip),
                    ) {
                        wholePlaylist = !wholePlaylist
                    }
                if (!sheetAudio && dataSaver)
                    Text("📶 " + stringResource(R.string.nj_data_saver_hint), color = GlassPalette.Teal, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                if (!sheetAudio) NjQuality.entries.chunked(3).forEach { rowQ -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowQ.forEach { q ->
                        GlassChoice(
                            title = q.label,
                            subtitle =
                                stringResource(
                                    when (q) {
                                        NjQuality.Q360 -> R.string.nj_q_small
                                        NjQuality.Q480 -> R.string.nj_q_saver
                                        NjQuality.Q720 -> R.string.nj_q_good
                                        NjQuality.Q1080 -> R.string.nj_q_best
                                        NjQuality.Q1440 -> R.string.nj_q_2k
                                        NjQuality.Q2160 -> R.string.nj_q_4k
                                    }
                                ),
                            selected = quality == q,
                            modifier = Modifier.weight(1f),
                        ) {
                            quality = q
                        }
                    }
                } }
                if (!sheetAudio) GlassRow(
                    icon = Icons.Outlined.ClosedCaption,
                    tint = GlassTint.Violet,
                    title = stringResource(R.string.nj_subtitles),
                    subtitle = stringResource(R.string.nj_subtitles_desc),
                    checked = subtitles,
                    modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(c.chip),
                ) {
                    subtitles = !subtitles
                }
                if (!(hasPlaylist && wholePlaylist)) GlassRow(
                    icon = Icons.Outlined.ContentCut,
                    tint = GlassTint.Rose,
                    title = stringResource(R.string.nj_clip),
                    subtitle = stringResource(R.string.nj_clip_desc),
                    checked = clipOn,
                    modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(c.chip),
                ) {
                    clipOn = !clipOn
                }
                AnimatedVisibility(visible = clipOn && !(hasPlaylist && wholePlaylist)) {
                    // mehrere Links: gleicher Abschnitt für alle, ohne Längen-Abfrage
                    NjClipPicker(urls.first(), clipFrom, clipTo, onFrom = { clipFrom = it }, onTo = { clipTo = it }, preview = if (urls.size > 1) 0 to null else null)
                }
                GlassPrimaryButton(
                    text = stringResource(R.string.nj_start_download),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (!clipValid && !(hasPlaylist && wholePlaylist)) {
                        ToastUtil.makeToast(context.getString(R.string.nj_clip_invalid))
                        return@GlassPrimaryButton
                    }
                    val clip =
                        if (clipOn && !(hasPlaylist && wholePlaylist))
                            com.junkfood.seal.util.VideoClip(clipStart!!, clipEnd!!)
                        else null
                    val audioMode = sheetAudio
                    val playlistMode = hasPlaylist && wholePlaylist
                    val list = urls
                    val start = {
                        val singles = if (playlistMode) list.filterNot(::isPlaylistUrl) else list
                        if (singles.isNotEmpty()) {
                            if (audioMode) NjDownloads.enqueueAudio(downloader, singles, clip)
                            else NjDownloads.enqueueVideo(downloader, singles, quality, subtitles, clip, rememberQuality = !(dataSaver && quality == NjQuality.Q360))
                        }
                        if (playlistMode) {
                            val prefs =
                                if (audioMode) NjDownloads.audioPreferences()
                                else NjDownloads.videoPreferences(quality, subtitles)
                            list.filter(::isPlaylistUrl).forEach { pl ->
                                scope.launch(Dispatchers.IO) {
                                    NjDownloads.enqueuePlaylist(downloader, pl, prefs)
                                        .onSuccess { n ->
                                            ToastUtil.makeToastSuspend(
                                                context.getString(R.string.nj_playlist_added, n)
                                            )
                                        }
                                        .onFailure {
                                            ToastUtil.makeToastSuspend(
                                                context.getString(R.string.nj_playlist_failed)
                                            )
                                        }
                                }
                            }
                        } else ToastUtil.makeToast(context.getString(R.string.nj_added_to_queue))
                        text = ""
                        onOpenDownloads()
                    }
                    scope
                        .launch { sheetState.hide() }
                        .invokeOnCompletion {
                            showQuality = false
                            guarded(start)
                        }
                }
            }
        }
    }

    dupAsk?.let { (info, go) ->
        AlertDialog(
            onDismissRequest = { dupAsk = null },
            icon = { Text("🧠", fontSize = 30.sp) },
            title = { Text(stringResource(R.string.nj_dup_title)) },
            text = { Text(stringResource(R.string.nj_dup_text, info.videoTitle)) },
            confirmButton = {
                TextButton(onClick = {
                    dupAsk = null
                    text = ""
                    NjBus.playerItem.value = info.videoPath to info.videoTitle
                }) { Text("▶ " + stringResource(R.string.nj_dup_open), fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { dupAsk = null; go() }) { Text(stringResource(R.string.nj_dup_again)) } },
        )
    }

    // Hinweis bei „Nur über WLAN“, wenn gerade mobile Daten genutzt werden
    pendingWhere?.let { action ->
        NjSaveWhereDialog(onDismiss = { pendingWhere = null }) {
            pendingWhere = null
            if (PreferenceUtil.isNetworkAvailableForDownload()) action() else pendingCellular = action
        }
    }
    pendingCellular?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingCellular = null },
            icon = { Icon(Icons.Outlined.SignalCellularAlt, null) },
            title = { Text(stringResource(R.string.nj_no_wifi_title)) },
            text = { Text(stringResource(R.string.nj_no_wifi_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingCellular = null
                        action()
                    }
                ) {
                    Text(stringResource(R.string.nj_download_anyway))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingCellular = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    // Bestehende erweiterte Download-Dialoge (alle Formate, Playlist, Befehle)
    if (hostDialogs) NjDialogHost(dialogViewModel = dialogViewModel)
}

/** Erkennt die Art eines Links und schlägt den passenden Weg vor. */
enum class NjSmartLink(val emoji: String, val title: Int, val sub: Int) {
    Playlist("📃", R.string.nj_smart_playlist, R.string.nj_smart_playlist_sub),
    Audio("🎵", R.string.nj_smart_audio, R.string.nj_smart_audio_sub),
    Short("📱", R.string.nj_smart_short, R.string.nj_smart_short_sub),
    Post("🖼️", R.string.nj_smart_post, R.string.nj_smart_post_sub),
    FbStory("📖", R.string.nj_smart_fbstory, R.string.nj_smart_fbstory_sub),
    IgStory("📸", R.string.nj_smart_igstory, R.string.nj_smart_fbstory_sub),
    PinBoard("📌", R.string.nj_pin_board, R.string.nj_pin_board_sub),
    Match("🎯", R.string.nj_match_title, R.string.nj_match_note),
    Video("🎬", R.string.nj_smart_video, R.string.nj_smart_video_sub);

    companion object {
        private val audioHosts = listOf("soundcloud.com", "anghami.com", "mixcloud.com", "audiomack.com", "bandcamp.com", "music.youtube.com", "podcasts.")
        private val shortHints = listOf("/shorts/", "tiktok.com", "/reel/", "/reels/", "fb.watch", "/stories/", "likee", "snapchat.com/spotlight")

        fun of(urls: List<String>): NjSmartLink? {
            val u = urls.firstOrNull() ?: return null
            return when {
                NjMatch.isMatchLink(u) -> Match
                urls.any(::isPlaylistUrl) -> Playlist
                u.contains("facebook.com/stories", ignoreCase = true) || u.contains("facebook.com/story.php", ignoreCase = true) -> FbStory
                u.contains("instagram.com/stories/", ignoreCase = true) -> IgStory
                NjPinterest.isBoard(u) -> PinBoard
                audioHosts.any { u.contains(it, ignoreCase = true) } -> Audio
                shortHints.any { u.contains(it, ignoreCase = true) } -> Short
                NjImages.looksLikeImagePost(u) -> Post
                else -> Video
            }
        }
    }
}


/** 3.4.0: Auswahl „Später laden“ – im WLAN oder heute Nacht. */
@Composable
fun NjLaterDialog(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("⏰ " + stringResource(R.string.nj_later_title), fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.nj_later_desc), fontSize = 13.sp)
                GlassPrimaryButton("📶  " + stringResource(R.string.nj_later_wifi), Modifier.fillMaxWidth(), tint = GlassTint.Teal) { onPick(NjLater.MODE_WIFI) }
                GlassPrimaryButton("🌙  " + stringResource(R.string.nj_later_night), Modifier.fillMaxWidth(), tint = GlassTint.Violet) { onPick(NjLater.MODE_NIGHT) }
            }
        },
        confirmButton = {},
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** 4.12.0: kleiner Options-Chip in der Download-Karte. */
@Composable
private fun NjOptChip(
    text: String,
    selected: Boolean = false,
    selColor: Color = GlassPalette.Teal,
    textColor: Color? = null,
    onClick: () -> Unit,
) {
    val c = LocalGlassColors.current
    Text(
        text,
        color = if (selected) Color.White else textColor ?: c.ink,
        fontWeight = FontWeight.Bold,
        fontSize = 12.5.sp,
        maxLines = 2,
        modifier = Modifier.clip(RoundedCornerShape(14.dp))
            .background(if (selected) selColor else c.chip)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
    )
}
