package com.junkfood.seal.ui.page.nj

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.outlined.Share
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.BuildConfig
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.NjAvatar
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.UpdateUtil
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 4.15.0 – „كلمة من نورس“ (Wunsch des Nutzers): eine feine, täglich wechselnde Botschaft an den Nutzer
 * mit Foto und Unterschrift. Antippen zeigt die nächste. Darunter Version + Update-Suche mit einem Klick,
 * Ergebnis direkt in der Karte (kein Toast/Dialog).
 */
object NjNote {
    /** Jeden Tag eine andere Botschaft, über das Jahr gleichmäßig verteilt. */
    fun indexFor(size: Int, cal: Calendar = Calendar.getInstance()): Int =
        if (size <= 0) 0 else ((cal.get(Calendar.YEAR) * 367 + cal.get(Calendar.DAY_OF_YEAR)) % size)

    /** Für Vorschau-Tests. */
    @Volatile var forcedIndex: Int? = null
    @Volatile var forcedCheck: Check? = null

    enum class Check { Idle, Checking, Latest, Found, Failed }

    // 4.16.0: gemerkte Worte (Schlüssel „n:5“ bzw. „ramadan:1“ – sprachunabhängig)
    private fun prefs() = com.junkfood.seal.App.context.getSharedPreferences("nj_note", android.content.Context.MODE_PRIVATE)
    fun favs(): Set<String> = runCatching { prefs().getStringSet("favs", emptySet())!!.toSet() }.getOrDefault(emptySet())
    fun toggle(key: String) = runCatching {
        val now = favs().toMutableSet().apply { if (!add(key)) remove(key) }
        prefs().edit().putStringSet("favs", now).apply()
    }
    @Volatile var forcedFavs: Set<String>? = null
    @Volatile var forcedShowSaved = false

    /** 4.16.0: an Ramadan, Eid und Neujahr eigene Worte (folgt dem Schalter für Anlässe). */
    fun occasionKey(o: NjOccasion?): String? = when (o) {
        NjOccasion.Ramadan -> "ramadan"; NjOccasion.EidFitr -> "eid_fitr"; NjOccasion.EidAdha -> "eid_adha"; NjOccasion.NewYear -> "new_year"; null -> null
    }

    @Volatile var forcedSet: String? = null

    /**
     * 4.16.0 (Wunsch des Nutzers): welche Wortgruppe heute/jetzt gilt.
     * Anlässe (Eid, Neujahr, letzte zehn Nächte, Ramadan) > Muttertag > Schulbeginn (1.–7. Sept.) >
     * Winter-/Sommeranfang (21.–23.) > Freitag > Morgen (5–10 Uhr) / Abend (ab 18 Uhr) > tägliche Worte.
     * [motherDay]: „03-21“ (arabisch) oder „may2“ (2. Sonntag im Mai), „mayL“ (letzter Sonntag im Mai) – aus `nj_note_mother_day` je Sprache.
     */
    fun setFor(cal: Calendar, motherDay: String, occasion: NjOccasion? = NjOccasion.current(cal)): String {
        forcedSet?.let { return it }
        if (occasion == NjOccasion.Ramadan && hijriDay(cal) >= 21) return "last10"
        occasionKey(occasion)?.let { return it }
        val m = cal.get(Calendar.MONTH)
        val d = cal.get(Calendar.DAY_OF_MONTH)
        if (isMotherDay(cal, motherDay)) return "mother"
        if (m == Calendar.SEPTEMBER && d <= 7) return "school"
        if (m == Calendar.DECEMBER && d in 21..23) return "winter"
        if (m == Calendar.JUNE && d in 21..23) return "summer"
        if (cal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) return "friday"
        val h = cal.get(Calendar.HOUR_OF_DAY)
        if (h in 5..10) return "morning"
        if (h >= 18) return "evening"
        return "n"
    }

    fun isMotherDay(cal: Calendar, rule: String): Boolean {
        val m = cal.get(Calendar.MONTH)
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return when {
            rule == "mayL" -> m == Calendar.MAY && cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY && d + 7 > 31
            rule.startsWith("may") -> m == Calendar.MAY && cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY && (d - 1) / 7 + 1 == (rule.drop(3).toIntOrNull() ?: 2)
            Regex("""\d{2}-\d{2}""").matches(rule) -> m + 1 == rule.take(2).toInt() && d == rule.takeLast(2).toInt()
            else -> false
        }
    }

    private fun hijriDay(cal: Calendar): Int = runCatching {
        val h = android.icu.util.IslamicCalendar()
        h.calculationType = android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
        h.timeInMillis = cal.timeInMillis
        h.get(android.icu.util.Calendar.DAY_OF_MONTH)
    }.getOrDefault(0)
}

@Composable
private fun noteArrays(): Map<String, Array<String>> = mapOf(
    "n" to stringArrayResource(R.array.nj_note_msgs),
    "ramadan" to stringArrayResource(R.array.nj_note_occ_ramadan),
    "eid_fitr" to stringArrayResource(R.array.nj_note_occ_eid_fitr),
    "eid_adha" to stringArrayResource(R.array.nj_note_occ_eid_adha),
    "new_year" to stringArrayResource(R.array.nj_note_occ_new_year),
    "last10" to stringArrayResource(R.array.nj_note_occ_last10),
    "friday" to stringArrayResource(R.array.nj_note_occ_friday),
    "mother" to stringArrayResource(R.array.nj_note_occ_mother),
    "school" to stringArrayResource(R.array.nj_note_occ_school),
    "winter" to stringArrayResource(R.array.nj_note_occ_winter),
    "summer" to stringArrayResource(R.array.nj_note_occ_summer),
    "morning" to stringArrayResource(R.array.nj_note_morning),
    "evening" to stringArrayResource(R.array.nj_note_evening),
)

private fun textFor(arrays: Map<String, Array<String>>, key: String): String? {
    val (a, i) = key.split(':').let { (it.getOrNull(0) ?: "") to (it.getOrNull(1)?.toIntOrNull() ?: -1) }
    return arrays[a]?.getOrNull(i)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NjNawrasNote(modifier: Modifier = Modifier, showUpdate: Boolean = true) {
    val c = LocalGlassColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val arrays = noteArrays()
    val motherDay = stringResource(R.string.nj_note_mother_day)
    val set = remember(motherDay) { NjNote.setFor(Calendar.getInstance(), motherDay) }
    val msgs = arrays[set] ?: arrays.getValue("n")
    var shift by remember { mutableIntStateOf(0) }
    val idx = ((NjNote.forcedIndex ?: NjNote.indexFor(msgs.size)) + shift).mod(msgs.size.coerceAtLeast(1))
    val key = "$set:$idx"
    var favs by remember { mutableStateOf(NjNote.forcedFavs ?: NjNote.favs()) }
    var showSaved by remember { mutableStateOf(NjNote.forcedShowSaved) }
    var check by remember { mutableStateOf(NjNote.forcedCheck ?: NjNote.Check.Idle) }
    val release by NjBus.availableRelease.collectAsState()
    val progress by NjUpdate.progress.collectAsState()
    val gold = GlassPalette.Gold
    val shape = RoundedCornerShape(24.dp)

    Box(
        modifier.fillMaxWidth().clip(shape)
            .background(
                Brush.linearGradient(
                    if (c.isDark) listOf(Color(0xFF13284A), Color(0xFF0B1526))
                    else listOf(Color(0xFFFFF8E8), Color(0xFFFFFFFF).copy(alpha = .85f))
                )
            )
            .border(1.dp, Brush.linearGradient(listOf(gold.copy(alpha = .75f), gold.copy(alpha = .12f), gold.copy(alpha = .5f))), shape)
            .clickable { shift++ }
    ) {
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = if (showUpdate) 11.dp else 8.dp, bottom = if (showUpdate) 9.dp else 4.dp), verticalArrangement = Arrangement.spacedBy(if (showUpdate) 8.dp else 2.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                NjAvatar(size = if (showUpdate) 46.dp else 36.dp, modifier = Modifier.border(2.dp, Brush.linearGradient(listOf(Color(0xFFF8DC98), gold)), CircleShape))
                Box(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    // 4.15.2: ohne Überschrift „كلمة من نورس“ (Nutzer: der Name steht schon in der Unterschrift) – nur ein feines Anführungszeichen
                    // 4.20.1: kompakt – Anführungszeichen in derselben Zeile wie der Text (eine Zeile weniger)
                    if (showUpdate) Text("❝", color = gold, fontSize = 18.sp, lineHeight = 18.sp, fontWeight = FontWeight.ExtraBold)
                    AnimatedContent(idx, transitionSpec = { fadeIn(tween(420)) togetherWith fadeOut(tween(220)) }, label = "note") { i ->
                        // 4.20.0 (Plan 2): in den Einstellungen schlanker – höchstens drei Zeilen, damit die Seite ohne Scrollen passt
                        val m = msgs.getOrElse(i) { "" }
                        Text(if (showUpdate) androidx.compose.ui.text.AnnotatedString(m) else androidx.compose.ui.text.buildAnnotatedString {
                                pushStyle(androidx.compose.ui.text.SpanStyle(color = gold, fontWeight = FontWeight.ExtraBold)); append("❝ "); pop(); append(m)
                            }, color = c.ink, fontSize = if (showUpdate) 14.5.sp else 13.5.sp, lineHeight = if (showUpdate) 22.sp else 19.sp, fontWeight = FontWeight.Medium,
                            maxLines = if (showUpdate) Int.MAX_VALUE else 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                }
            }
            // 4.16.0: ♡ merken + Zahl der gemerkten Worte – in derselben Zeile wie die Unterschrift (keine zusätzliche Höhe)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val fav = key in favs
                Text(
                    if (fav) "❤" else "♡", color = if (fav) Color(0xFFE0426B) else gold, fontSize = 18.sp, lineHeight = 18.sp,
                    modifier = Modifier.clip(CircleShape).clickable { NjNote.toggle(key); favs = NjNote.forcedFavs ?: NjNote.favs() }.padding(horizontal = 8.dp, vertical = 2.dp),
                )
                if (favs.isNotEmpty())
                    Text(
                        "${favs.size}", color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(c.chip).clickable { showSaved = true }
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                // 4.16.0: als Bild teilen (Entwurf „أ · ليلي ذهبي“)
                val signText = stringResource(R.string.nj_note_sign)
                val shareMsg = msgs.getOrElse(idx) { "" }
                androidx.compose.material3.Icon(
                    androidx.compose.material.icons.Icons.Outlined.Share,
                    stringResource(R.string.nj_note_share),
                    tint = gold,
                    modifier = Modifier.clip(CircleShape).clickable {
                        if (shareMsg.isNotBlank()) scope.launch { NjNoteCard.share(context, shareMsg, signText) }
                    }.padding(6.dp).size(18.dp),
                )
                Box(Modifier.weight(1f))
                // 4.22.0: 7× tippen = Testmodus für „إعلان من نورس“ (nur dieses Gerät)
                var signTaps by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
                Text(
                    stringResource(R.string.nj_note_sign), color = gold, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(
                        interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                    ) {
                        signTaps++
                        if (signTaps >= 7) { signTaps = 0; NjAnnounce.toggleTest(context, scope) }
                    }.padding(end = 4.dp),
                )
            }
            if (showUpdate) {
            // feine Trennlinie
            Box(Modifier.fillMaxWidth().height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, gold.copy(alpha = .35f), Color.Transparent))))
            // FlowRow: bei großer Schrift rutscht die Taste in die nächste Zeile statt die Version zu quetschen
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "NJ Video " + BuildConfig.VERSION_NAME.substringBefore('-'),
                    color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                    modifier = Modifier.padding(end = 8.dp),
                )
                val rel = release
                val (label, strong) = when {
                    progress != null -> (if (progress!! > 100) stringResource(R.string.nj_upd_installing)
                        else stringResource(R.string.nj_upd_downloading, progress!!)) to true
                    rel != null || check == NjNote.Check.Found -> stringResource(R.string.nj_note_found, rel?.name ?: "") to true
                    check == NjNote.Check.Checking -> stringResource(R.string.nj_note_checking) to false
                    check == NjNote.Check.Latest -> stringResource(R.string.nj_note_latest) to false
                    check == NjNote.Check.Failed -> stringResource(R.string.nj_note_failed) to false
                    else -> "↻  " + stringResource(R.string.nj_note_check) to false
                }
                Text(
                    label,
                    color = if (strong) GlassPalette.Navy else if (check == NjNote.Check.Latest) GlassPalette.Teal else c.ink,
                    fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 2,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp))
                        .background(if (strong) Brush.linearGradient(listOf(Color(0xFFF8DC98), Color(0xFFF2C66D))) else Brush.linearGradient(listOf(c.chip, c.chip)))
                        .clickable {
                            when {
                                progress != null -> Unit
                                rel != null -> NjUpdate.downloadAndInstall(context, rel)
                                check == NjNote.Check.Checking -> Unit
                                check == NjNote.Check.Failed -> UpdateUtil.openInBrowser(context)
                                else -> {
                                    check = NjNote.Check.Checking
                                    scope.launch {
                                        val r = withContext(Dispatchers.IO) { runCatching { UpdateUtil.checkForUpdate(context) } }
                                        r.onSuccess { found ->
                                            if (found != null) { NjBus.availableRelease.value = found; check = NjNote.Check.Found }
                                            else check = NjNote.Check.Latest
                                        }.onFailure { check = NjNote.Check.Failed }
                                    }
                                }
                            }
                        }
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                )
            }
            }
        }
    }
    if (showSaved) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showSaved = false },
            title = { Text("❤  " + stringResource(R.string.nj_note_saved)) },
            text = {
                Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val items = favs.mapNotNull { k -> textFor(arrays, k)?.let { k to it } }
                    if (items.isEmpty()) Text(stringResource(R.string.nj_note_saved_empty), color = c.inkSoft)
                    items.forEach { (k, t) ->
                        Row(verticalAlignment = Alignment.Top) {
                            Text("❝ $t", fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.weight(1f))
                            Text("✕", color = c.inkSoft, modifier = Modifier.clip(CircleShape).clickable { NjNote.toggle(k); favs = NjNote.favs() }.padding(8.dp))
                        }
                    }
                    Text(stringResource(R.string.nj_note_sign), color = gold, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.End))
                }
            },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { showSaved = false }) { Text(stringResource(R.string.close)) } },
        )
    }
}
