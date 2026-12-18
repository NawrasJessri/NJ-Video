package com.junkfood.seal.ui.page.nj

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.PreferenceUtil.updateString
import java.util.Calendar

/** 3.4.0: Persönliche Begrüßung je nach Tageszeit (optional mit Vornamen). */
object NjGreeting {
    private const val NAME = "nj_user_name"

    /** Nur für Vorschau-Tests. */
    var forcedName: String? = null

    fun name(): String = forcedName ?: runCatching { NAME.getString("") }.getOrDefault("").trim()

    fun setName(n: String) = NAME.updateString(n.trim().take(24))

    /** 4.2.0: Name des Nutzers in Benachrichtigungen („Nawras، تم التنزيل“). */
    fun personal(context: android.content.Context, text: String?): String? {
        val n = name()
        if (text.isNullOrBlank() || n.isEmpty()) return text
        return context.getString(com.junkfood.seal.R.string.nj_notif_named, n, text)
    }

    /** Text-Ressource für die Tageszeit: 5–11 Morgen, 11–17 Tag, 17–22 Abend, sonst Nacht. */
    fun partOfDay(hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): Pair<Int, String> =
        when (hour) {
            in 5..10 -> R.string.nj_greet_morning to "☀️"
            in 11..16 -> R.string.nj_greet_day to "🌤️"
            in 17..21 -> R.string.nj_greet_evening to "🌆"
            else -> R.string.nj_greet_night to "🌙"
        }
}

/** 3.4.0: Besondere Anlässe – Ramadan, Eid al-Fitr, Eid al-Adha, Jahreswechsel (abschaltbar). */
enum class NjOccasion(val text: Int, val emoji: String, val c1: Color, val c2: Color) {
    Ramadan(R.string.nj_occ_ramadan, "🌙✨🏮", Color(0xFF6A4FE0), Color(0xFFD9A441)),
    EidFitr(R.string.nj_occ_eid_fitr, "🎉🌙🎈", Color(0xFF2BB3A9), Color(0xFFF6CF72)),
    EidAdha(R.string.nj_occ_eid_adha, "🐑🕋✨", Color(0xFF25A24A), Color(0xFFF6CF72)),
    NewYear(R.string.nj_occ_new_year, "🎆✨🥂", Color(0xFF1F5FD1), Color(0xFFE0426B));

    companion object {
        private const val KEY = "nj_occasion_theme"

        fun enabled() = runCatching { KEY.getBoolean(true) }.getOrDefault(true)

        fun setEnabled(on: Boolean) = KEY.updateBoolean(on)

        /** Testhilfe/Vorschau: fester Anlass. */
        var forced: NjOccasion? = null

        fun current(now: Calendar = Calendar.getInstance()): NjOccasion? {
            forced?.let { return it }
            if (!enabled()) return null
            val m = now.get(Calendar.MONTH)
            val d = now.get(Calendar.DAY_OF_MONTH)
            if ((m == Calendar.DECEMBER && d == 31) || (m == Calendar.JANUARY && d <= 2)) return NewYear
            return runCatching {
                val h = android.icu.util.IslamicCalendar()
                h.calculationType = android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
                h.timeInMillis = now.timeInMillis
                val hm = h.get(android.icu.util.Calendar.MONTH)
                val hd = h.get(android.icu.util.Calendar.DAY_OF_MONTH)
                when {
                    hm == android.icu.util.IslamicCalendar.RAMADAN -> Ramadan
                    hm == android.icu.util.IslamicCalendar.SHAWWAL && hd <= 3 -> EidFitr
                    hm == android.icu.util.IslamicCalendar.DHU_AL_HIJJAH && hd in 9..13 -> EidAdha
                    else -> null
                }
            }.getOrNull()
        }
    }
}

/** 3.4.0: Abzeichen „Botschafter“ nach 3× „NJ Video teilen“. */
object NjBadge {
    private const val KEY = "nj_share_count"
    const val GOAL = 3

    fun count() = runCatching { KEY.getInt(0) }.getOrDefault(0)

    fun earned() = count() >= GOAL

    /** @return true, wenn das Abzeichen gerade eben erreicht wurde */
    fun onShared(): Boolean {
        val before = count()
        KEY.updateInt(before + 1)
        return before + 1 == GOAL
    }
}

/** Begrüßungszeile oben auf der Startseite – zum Antippen: Namen eintragen. Bei Anlässen ein festliches Band. */
@Composable
fun NjGreetingBar(modifier: Modifier = Modifier) {
    val c = LocalGlassColors.current
    var name by remember { mutableStateOf(NjGreeting.name()) }
    var ask by remember { mutableStateOf(false) }
    val occasion = remember { NjOccasion.current() }
    val (res, emoji) = remember { NjGreeting.partOfDay() }
    val hello = stringResource(res) + (if (name.isNotEmpty()) stringResource(R.string.nj_greet_name, name) else "") + " " + emoji

    if (occasion != null)
        Box(
            modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(occasion.c1, occasion.c2)))
                .clickable { ask = true }
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(occasion.emoji, fontSize = 24.sp)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(occasion.text), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Text(hello, color = Color.White.copy(alpha = .9f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    else
        Row(
            modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { ask = true }.padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(hello, color = c.ink, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            if (name.isEmpty()) Text("✏️ " + stringResource(R.string.nj_greet_add_name), color = GlassPalette.Teal, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }

    if (ask) NjNameDialog(onDismiss = { ask = false }) { name = NjGreeting.name(); ask = false }
}

/** Namen für Begrüßung/Profil eintragen (Startseite und Einstellungen). */
@Composable
fun NjNameDialog(onDismiss: () -> Unit, onSaved: () -> Unit) {
    var input by remember { mutableStateOf(NjGreeting.name()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.nj_greet_name_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.nj_greet_name_desc), fontSize = 13.sp)
                OutlinedTextField(value = input, onValueChange = { input = it.take(24) }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = { NjGreeting.setName(input); onSaved() }) { Text(stringResource(R.string.nj_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** 3.4.0: Fortschritts-Benachrichtigung im Glas-Stil. */
object NjNotif {
    private val speedRx = Regex("""at\s+~?\s*([\d.]+\s*[KMG]?i?B/s)""")
    private val etaRx = Regex("""ETA\s+([\d:]+)""")
    private val sizeRx = Regex("""of\s+~?\s*([\d.]+\s*[KMG]?i?B)""")

    data class Info(val speed: String?, val eta: String?, val size: String?)

    fun parse(text: String?): Info {
        val t = text.orEmpty()
        fun clean(s: String?) = s?.replace("iB", "B")?.replace(Regex("""\s+"""), "")?.replace(Regex("""^([\d.]+)"""), "$1 ")?.trim()
        return Info(clean(speedRx.find(t)?.groupValues?.get(1)), etaRx.find(t)?.groupValues?.get(1)?.removePrefix("00:"), clean(sizeRx.find(t)?.groupValues?.get(1)))
    }

    fun views(context: android.content.Context, title: String, progress: Int, text: String?): android.widget.RemoteViews {
        val v = android.widget.RemoteViews(context.packageName, R.layout.nj_notif_progress)
        val info = parse(text)
        v.setTextViewText(R.id.nj_n_title, title)
        v.setTextViewText(R.id.nj_n_percent, if (progress > 0) "$progress%" else "…")
        val parts = buildList {
            info.speed?.let { add("⚡ $it") }
            info.eta?.let { add("⏱ $it") }
            info.size?.let { add("📦 $it") }
        }
        v.setTextViewText(R.id.nj_n_info, if (parts.isEmpty()) context.getString(R.string.nj_n_preparing) else parts.joinToString("  ·  "))
        v.setProgressBar(R.id.nj_n_bar, 100, progress.coerceIn(0, 100), progress <= 0)
        return v
    }
}

/** 4.11.0: Android 16 „Live Updates“ – Download-Fortschritt als Chip neben der Uhr (ProgressStyle). */
object NjLiveNotif {
    @androidx.annotation.RequiresApi(36)
    fun build(
        context: android.content.Context,
        channel: String,
        title: String,
        progress: Int,
        text: String?,
        cancel: android.app.PendingIntent?,
    ): android.app.Notification {
        val info = NjNotif.parse(text)
        val gold = android.graphics.Color.parseColor("#F2C66D")
        val style = android.app.Notification.ProgressStyle()
            .setStyledByProgress(true)
            .setProgressSegments(listOf(android.app.Notification.ProgressStyle.Segment(100).setColor(gold)))
            .setProgressIndeterminate(progress <= 0)
            .setProgress(progress.coerceIn(0, 100))
        val line = listOfNotNull(info.speed?.let { "⚡ $it" }, info.eta?.let { "⏱ $it" }, info.size?.let { "📦 $it" })
            .joinToString("  ·  ").ifEmpty { context.getString(com.junkfood.seal.R.string.nj_n_preparing) }
        val open = android.app.PendingIntent.getActivity(
            context, 4110,
            android.content.Intent(context, com.junkfood.seal.MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return android.app.Notification.Builder(context, channel)
            .setSmallIcon(com.junkfood.seal.R.drawable.ic_stat_seal)
            .setContentTitle(title)
            .setContentText(line)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setStyle(style)
            .setShortCriticalText(if (progress > 0) "$progress%" else "NJ")
            .setFlag(android.app.Notification.FLAG_PROMOTED_ONGOING, true)
            .apply {
                extras.putBoolean("android.requestPromotedOngoing", true)
                cancel?.let {
                    addAction(android.app.Notification.Action.Builder(
                        android.graphics.drawable.Icon.createWithResource(context, com.junkfood.seal.R.drawable.outline_cancel_24),
                        context.getString(com.junkfood.seal.R.string.cancel), it,
                    ).build())
                }
            }
            .build()
    }
}
