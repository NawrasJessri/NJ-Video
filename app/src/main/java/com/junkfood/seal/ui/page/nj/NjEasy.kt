package com.junkfood.seal.ui.page.nj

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * 4.16.0 – „الوضع السهل“ (Entwurf „أ“ vom Nutzer, für ältere Menschen): Begrüßung, großes Link-Feld,
 * zwei große Tasten (Video / nur Ton), „ملفاتي“; untere Leiste nur Start · ملفاتي · Einstellungen.
 * Ein- und Ausschalten unter Einstellungen → المظهر; solange aktiv, oben in den Einstellungen eine große Taste zurück.
 */
object NjEasy {
    private const val KEY = "nj_easy_mode"

    /** Für Vorschau-Tests. */
    @Volatile var forced: Boolean? = null

    val on = MutableStateFlow(runCatching { KEY.getBoolean(false) }.getOrDefault(false))

    fun isOn(): Boolean = forced ?: on.value

    fun set(v: Boolean) {
        runCatching { KEY.updateBoolean(v) }
        on.value = v
    }
}

@Composable
private fun EasyButton(text: String, gradient: List<Color>, ink: Color, onClick: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        Modifier.fillMaxWidth().heightIn(min = 84.dp).clip(shape)
            .background(Brush.linearGradient(gradient))
            .border(1.dp, Color.White.copy(alpha = .35f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = ink, fontSize = 25.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
    }
}

@Composable
fun NjEasyHome(
    text: String,
    onText: (String) -> Unit,
    onPaste: () -> Unit,
    onVideo: () -> Unit,
    onAudio: () -> Unit,
    onFiles: () -> Unit,
) {
    val c = LocalGlassColors.current
    val (greet, emoji) = NjGreeting.partOfDay()
    val name = NjGreeting.name()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            stringResource(greet) + (if (name.isNotEmpty()) "، $name" else "") + " $emoji",
            color = c.ink, fontSize = 27.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(top = 6.dp),
        )
        // großes Link-Feld
        val shape = RoundedCornerShape(22.dp)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 72.dp).clip(shape).background(c.glassStrong).border(1.dp, c.stroke, shape)
                .padding(start = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextField(
                value = text,
                onValueChange = onText,
                modifier = Modifier.weight(1f),
                placeholder = { Text("🔗 " + stringResource(R.string.nj_easy_paste_here), color = c.inkSoft, fontSize = 19.sp) },
                textStyle = TextStyle(color = c.ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, textDirection = TextDirection.Ltr),
                maxLines = 2,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = GlassPalette.Gold,
                ),
            )
            if (text.isNotEmpty())
                IconButton(onClick = { onText("") }) { Icon(Icons.Rounded.Close, stringResource(R.string.clear), tint = c.inkSoft, modifier = Modifier.size(28.dp)) }
            else
                IconButton(onClick = onPaste) { Icon(Icons.Outlined.ContentPaste, stringResource(R.string.paste), tint = c.inkSoft, modifier = Modifier.size(28.dp)) }
        }
        EasyButton("🎬  " + stringResource(R.string.nj_easy_video), listOf(Color(0xFFF8DC98), Color(0xFFF2C66D)), GlassPalette.Navy, onVideo)
        EasyButton("🎵  " + stringResource(R.string.nj_easy_audio), listOf(Color(0xFFBFE6E1), Color(0xFF7CC7BD)), GlassPalette.Navy, onAudio)
        EasyButton("📂  " + stringResource(R.string.nj_tab_myfiles), listOf(c.glassStrong, c.glassStrong), c.ink, onFiles)
        Text(
            stringResource(R.string.nj_easy_hint),
            color = c.inkSoft, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        )
    }
}

/** Große Taste oben in den Einstellungen, solange der einfache Modus an ist. */
@Composable
fun NjEasyExit(onExit: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFFF8DC98), Color(0xFFF2C66D))))
            .clickable(onClick = onExit)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("👓  " + stringResource(R.string.nj_easy_exit), color = GlassPalette.Navy, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
        Text(stringResource(R.string.nj_easy_exit_desc), color = GlassPalette.Navy.copy(alpha = .75f), fontSize = 14.sp, textAlign = TextAlign.Center)
    }
}
