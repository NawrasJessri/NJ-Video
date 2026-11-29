package com.junkfood.seal.ui.page.nj

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.NjAvatar
import com.junkfood.seal.ui.glass.GlassIcon
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassTint

/** Zeigt nach einem Update einmal, was neu, geändert oder behoben wurde – mit Gruß des Entwicklers. */
@Composable
fun NjWhatsNewDialog(version: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { GlassIcon(Icons.Outlined.AutoAwesome, GlassTint.Gold, size = 52.dp) },
        title = { Text(stringResource(R.string.nj_whats_new_title, version), fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(
                Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(stringResource(R.string.nj_whats_new_body), fontSize = 16.sp, lineHeight = 26.sp)
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    NjAvatar(size = 48.dp, modifier = Modifier.border(2.dp, GlassPalette.Gold, CircleShape))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.nj_whats_new_greeting), fontSize = 15.sp, fontStyle = FontStyle.Italic)
                        Text(stringResource(R.string.nj_name), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.nj_whats_new_ok)) } },
    )
}
