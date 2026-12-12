package com.junkfood.seal.ui.page.nj

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.DownloadUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Sekunden → „1:05“ bzw. „1:02:03“. */
fun clipTime(sec: Int): String {
    val s = sec.coerceAtLeast(0)
    return if (s >= 3600) "%d:%02d:%02d".format(java.util.Locale.US, s / 3600, s / 60 % 60, s % 60)
    else "%d:%02d".format(java.util.Locale.US, s / 60, s % 60)
}

/**
 * 3.7.0 „Abschnitt vor dem Laden wählen“: Vorschaubild, Bereichsregler über die ganze Länge,
 * ±5-Sekunden-Tasten und Eingabe von Hand. Für Video **und** Audio.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NjClipPicker(url: String, from: String, to: String, onFrom: (String) -> Unit, onTo: (String) -> Unit, preview: Pair<Int, String?>? = null) {
    val c = LocalGlassColors.current
    var duration by remember(url) { mutableStateOf(preview?.first ?: 0) }
    var thumb by remember(url) { mutableStateOf(preview?.second) }
    var loading by remember(url) { mutableStateOf(preview == null) }
    LaunchedEffect(url) {
        if (preview != null) return@LaunchedEffect
        val info = withContext(Dispatchers.IO) { runCatching { DownloadUtil.fetchVideoInfoFromUrl(url).getOrNull() }.getOrNull() }
        duration = info?.duration?.toInt() ?: 0
        thumb = info?.thumbnail
        loading = false
    }
    LaunchedEffect(duration) { if (duration > 0 && parseTime(to) == null) onTo(clipTime(duration)) }

    val start = parseTime(from) ?: 0
    val end = parseTime(to) ?: duration
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Vorschau mit markiertem Abschnitt
        Box(Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(listOf(GlassTint.Rose.c1, GlassTint.Violet.c2)))) {
            if (!thumb.isNullOrEmpty()) AsyncImageImpl(model = thumb, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(.65f)))))
            if (loading)
                Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    Text("  " + stringResource(R.string.nj_clip_loading), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            if (duration > 0 && end > start)
                Text(
                    "✂️ " + stringResource(R.string.nj_clip_length, clipTime(end - start)),
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
                )
        }
        // Regler (immer links → rechts wie die Zeitleiste)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            if (duration > 0) {
                RangeSlider(
                    value = start.coerceIn(0, duration).toFloat()..end.coerceIn(0, duration).toFloat().coerceAtLeast(start.toFloat()),
                    onValueChange = { r ->
                        onFrom(clipTime(r.start.toInt()))
                        onTo(clipTime(r.endInclusive.toInt()))
                    },
                    valueRange = 0f..duration.toFloat(),
                    colors = SliderDefaults.colors(thumbColor = GlassPalette.Gold, activeTrackColor = GlassTint.Rose.c1, inactiveTrackColor = c.chip),
                )
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                    Text("0:00", color = c.inkSoft, fontSize = 11.sp, modifier = Modifier.weight(1f))
                    Text(clipTime(duration), color = c.inkSoft, fontSize = 11.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TimeBox(stringResource(R.string.nj_clip_from), from, onFrom, Modifier.weight(1f)) { d ->
                    val hi = (end - 1).coerceAtLeast(0)
                    onFrom(clipTime((start + d).coerceIn(0, hi)))
                }
                TimeBox(stringResource(R.string.nj_clip_to), to, onTo, Modifier.weight(1f)) { d ->
                    val max = if (duration > 0) duration else Int.MAX_VALUE
                    val lo = (start + 1).coerceAtMost(max)
                    onTo(clipTime((end + d).coerceIn(lo, max)))
                }
            }
        }
    }
}

@Composable
private fun TimeBox(label: String, value: String, onValue: (String) -> Unit, modifier: Modifier, nudge: (Int) -> Unit) {
    val c = LocalGlassColors.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = { onValue(it.filter { ch -> ch.isDigit() || ch == ':' }.take(8)) },
            label = { Text(label) },
            placeholder = { Text("1:30") },
            singleLine = true,
            isError = value.isNotEmpty() && parseTime(value) == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = TextStyle(color = c.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, textDirection = TextDirection.Ltr, textAlign = TextAlign.Center),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(-5, +5).forEach { d ->
                Text(
                    (if (d > 0) "+" else "−") + "5",
                    color = c.ink,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(c.chip).border(1.dp, c.stroke, RoundedCornerShape(12.dp)).clickable { nudge(d) }.padding(vertical = 8.dp),
                )
            }
        }
    }
}
