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
import androidx.compose.foundation.layout.width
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NjNawrasNote(modifier: Modifier = Modifier, showUpdate: Boolean = true) {
    val c = LocalGlassColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val msgs = stringArrayResource(R.array.nj_note_msgs)
    var shift by remember { mutableIntStateOf(0) }
    val idx = ((NjNote.forcedIndex ?: NjNote.indexFor(msgs.size)) + shift).mod(msgs.size.coerceAtLeast(1))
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
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 11.dp, bottom = 9.dp), verticalArrangement = Arrangement.spacedBy(if (showUpdate) 8.dp else 4.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                NjAvatar(size = if (showUpdate) 46.dp else 40.dp, modifier = Modifier.border(2.dp, Brush.linearGradient(listOf(Color(0xFFF8DC98), gold)), CircleShape))
                Box(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    // 4.15.2: ohne Überschrift „كلمة من نورس“ (Nutzer: der Name steht schon in der Unterschrift) – nur ein feines Anführungszeichen
                    Text("❝", color = gold, fontSize = 18.sp, lineHeight = 18.sp, fontWeight = FontWeight.ExtraBold)
                    AnimatedContent(idx, transitionSpec = { fadeIn(tween(420)) togetherWith fadeOut(tween(220)) }, label = "note") { i ->
                        Text(msgs.getOrElse(i) { "" }, color = c.ink, fontSize = if (showUpdate) 14.5.sp else 14.sp, lineHeight = if (showUpdate) 22.sp else 20.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            Text(
                stringResource(R.string.nj_note_sign), color = gold, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.End).padding(end = 4.dp),
            )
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
}
