package com.junkfood.seal.ui.page.nj

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.NjAvatar
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassPageTitle
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassRow
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors

/** „Über die App“: Foto, Name, Rolle und Versionsnummer. */
@Composable
fun NjAboutPage(onBack: () -> Unit, onCheckUpdate: () -> Unit, onOpenLicenses: () -> Unit) {
    val c = LocalGlassColors.current
    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), tint = c.ink)
            }
            GlassPageTitle(stringResource(R.string.nj_about))
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 28.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                NjAvatar(size = 132.dp, modifier = Modifier.border(4.dp, GlassPalette.Gold, CircleShape))
                val name = stringResource(R.string.nj_name)
                Text(name, color = c.ink, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 8.dp))
                if (name != "Nawras Jessri")
                    Text("Nawras Jessri", color = c.inkSoft, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.nj_about_dev), color = c.inkSoft, fontSize = 14.sp, textAlign = TextAlign.Center)
                Text(
                    "NJ Video · v${App.packageInfo.versionName}",
                    color = c.ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier =
                        Modifier.padding(top = 8.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.5.dp, GlassPalette.Gold, RoundedCornerShape(14.dp))
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                )
                Text(
                    stringResource(R.string.nj_about_text),
                    color = c.inkSoft,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.nj_disclaimer_title),
                    color = c.ink,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(stringResource(R.string.nj_disclaimer_text), color = c.inkSoft, fontSize = 13.5.sp)
                NjDisclaimer.acceptedAt()?.let {
                    Text(stringResource(R.string.nj_consent_date, it), color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.nj_privacy_title), color = c.ink, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                Text(stringResource(R.string.nj_privacy_text), color = c.inkSoft, fontSize = 13.5.sp)
            }
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(6.dp)) {
                GlassRow(
                    icon = Icons.Outlined.SystemUpdate,
                    tint = GlassTint.Gold,
                    title = stringResource(R.string.nj_check_update),
                    subtitle = stringResource(R.string.nj_check_update_desc),
                    onClick = onCheckUpdate,
                )
                val uri = androidx.compose.ui.platform.LocalUriHandler.current
                GlassRow(
                    icon = Icons.Outlined.Computer,
                    tint = GlassTint.Blue,
                    title = stringResource(R.string.nj_windows),
                    subtitle = stringResource(R.string.nj_windows_desc),
                ) {
                    uri.openUri("https://github.com/NawrasJessri/NJ-Video/releases/download/windows/NJ-Video-Setup.exe")
                }
                val ctx = androidx.compose.ui.platform.LocalContext.current
                GlassRow(
                    icon = Icons.Outlined.BugReport,
                    tint = GlassTint.Rose,
                    title = stringResource(R.string.nj_report_title),
                    subtitle = stringResource(R.string.nj_report_desc),
                ) {
                    NjReport.share(ctx)
                }
                GlassRow(
                    icon = Icons.Outlined.PrivacyTip,
                    tint = GlassTint.Teal,
                    title = stringResource(R.string.nj_privacy),
                    subtitle = stringResource(R.string.nj_privacy_desc),
                ) {
                    val lang = NjAppLanguage.tag().ifEmpty { java.util.Locale.getDefault().language }
                    runCatching {
                        ctx.startActivity(
                            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://nawrasjessri.github.io/NJ-Video/privacy.html?lang=$lang"))
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }
                GlassRow(
                    icon = Icons.Outlined.Gavel,
                    tint = GlassTint.Slate,
                    title = stringResource(R.string.nj_licenses),
                    subtitle = stringResource(R.string.nj_licenses_desc),
                    onClick = onOpenLicenses,
                )
            }
        }
    }
}
