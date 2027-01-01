package com.junkfood.seal.ui.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R

/** Rundes Profilbild von Nawras Jessri. */
@Composable
fun NjAvatar(modifier: Modifier = Modifier, size: Dp = 44.dp) {
    Image(
        // 4.27.0 (Entwurf 4ب): kleine Größen zeigen nur Gesicht und Schultern mit ruhigem Hintergrund
        // (Schrift und Band des Vollbilds sind dort unlesbar); ab 80 dp das vollständige Foto.
        painter = painterResource(id = if (size < 80.dp) R.drawable.nj_profile_small else R.drawable.nj_profile),
        contentDescription = stringResource(R.string.nj_author),
        modifier = modifier.size(size).clip(CircleShape),
    )
}

/** Foto + App-Name + "von Nawras Jessri". */
@Composable
fun NjBrandHeader(modifier: Modifier = Modifier, avatarSize: Dp = 44.dp) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        NjAvatar(size = avatarSize)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
                text = stringResource(R.string.nj_author),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
