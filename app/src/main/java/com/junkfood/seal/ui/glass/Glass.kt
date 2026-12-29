package com.junkfood.seal.ui.glass

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.common.LocalDarkTheme

/** Farbwerte des Glas-Designs (abgeleitet vom App-Icon: Marineblau + Gold). */
@Immutable
data class GlassColors(
    val isDark: Boolean,
    val bg1: Color,
    val bg2: Color,
    val bg3: Color,
    val glass: Color,
    val glassStrong: Color,
    val stroke: Color,
    val ink: Color,
    val inkSoft: Color,
    val chip: Color,
    val shadow: Color,
)

object GlassPalette {
    val Navy = Color(0xFF0F2A4A)
    val Gold = Color(0xFFD9A441)
    val Teal = Color(0xFF2BB3A9)

    val Light =
        GlassColors(
            isDark = false,
            bg1 = Color(0xFFDBE9FF),
            bg2 = Color(0xFFF7E7D2),
            bg3 = Color(0xFFCFEEE9),
            glass = Color.White.copy(alpha = .70f),
            glassStrong = Color.White.copy(alpha = .86f),
            stroke = Color.White.copy(alpha = .80f),
            ink = Color(0xFF12223B),
            inkSoft = Color(0xFF475569),
            chip = Color(0xFF0F2A4A).copy(alpha = .07f),
            shadow = Color(0xFF0F2A4A).copy(alpha = .22f),
        )

    /** 4.5.0 „Signature Dark“ (Entwurf أ): tiefes Marineblau + Champagner-Gold, ohne Violett. */
    val Dark =
        GlassColors(
            isDark = true,
            bg1 = Color(0xFF0B1526),
            bg2 = Color(0xFF13284A),
            bg3 = Color(0xFF0A1A2E),
            glass = Color(0xFF14243A).copy(alpha = .82f),
            glassStrong = Color(0xFF1A2C46).copy(alpha = .96f),
            stroke = Color.White.copy(alpha = .10f),
            ink = Color(0xFFF1F4FA),
            inkSoft = Color(0xFFA9B6CC),
            chip = Color.White.copy(alpha = .07f),
            shadow = Color.Black.copy(alpha = .55f),
        )
}

/** Farbverläufe für die Glas-Icons – alle Icons nutzen dieselbe Form und Größe. */
enum class GlassTint(val c1: Color, val c2: Color) {
    Blue(Color(0xFF5AA9FF), Color(0xFF1F5FD1)),
    Gold(Color(0xFFF6CF72), Color(0xFFD48A1C)),
    Teal(Color(0xFF48D6C5), Color(0xFF128A86)),
    Rose(Color(0xFFFF8FA8), Color(0xFFE0426B)),
    Violet(Color(0xFFB49BFF), Color(0xFF6A4FE0)),
    Navy(Color(0xFF4C74A8), Color(0xFF0F2A4A)),
    Green(Color(0xFF7BE08F), Color(0xFF25A24A)),
    Slate(Color(0xFFA3B0C4), Color(0xFF5C6B84)),
}

val LocalGlassColors = staticCompositionLocalOf { GlassPalette.Light }

@Composable
fun rememberGlassColors(): GlassColors {
    val dark = LocalDarkTheme.current.isDarkTheme()
    return if (dark) GlassPalette.Dark else GlassPalette.Light
}

/** Weicher Farbverlauf mit zwei unscharfen Farbflecken – Grundlage aller Glas-Seiten. */
@Composable
fun GlassBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val colors = rememberGlassColors()
    // 4.26.0 (Entwurf د): Hintergrund atmet mit der Tageszeit – nur die Verlaufsfarben, Karten/Texte bleiben gleich
    val hour = rememberNjHour()
    val (t1, t2) = NjDayTone.at(hour, colors.isDark)
    val k = if (colors.isDark) .42f else .5f
    val bg1 by androidx.compose.animation.animateColorAsState(androidx.compose.ui.graphics.lerp(colors.bg1, t1, k), androidx.compose.animation.core.tween(2400), label = "bg1")
    val bg2 by androidx.compose.animation.animateColorAsState(androidx.compose.ui.graphics.lerp(colors.bg2, t2, k * .8f), androidx.compose.animation.core.tween(2400), label = "bg2")
    CompositionLocalProvider(
        LocalGlassColors provides colors,
        LocalTextStyle provides LocalTextStyle.current.copy(lineHeight = TextUnit.Unspecified),
    ) {
        Box(
            modifier =
                modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            0f to bg1,
                            0.55f to bg2,
                            1f to colors.bg3,
                            start = Offset.Zero,
                            end = Offset(900f, 2200f),
                        )
                    )
        ) {
            val goldAlpha = if (colors.isDark) .22f else .45f
            val tealAlpha = if (colors.isDark) .25f else .35f
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r1 = size.minDimension * .75f
                drawCircle(
                    brush =
                        Brush.radialGradient(
                            listOf(Color(0xFFF3CF7A).copy(alpha = goldAlpha), Color.Transparent),
                            center = Offset(size.width * .95f, size.height * .02f),
                            radius = r1,
                        ),
                    radius = r1,
                    center = Offset(size.width * .95f, size.height * .02f),
                )
                val r2 = size.minDimension * .85f
                drawCircle(
                    brush =
                        Brush.radialGradient(
                            listOf(GlassPalette.Teal.copy(alpha = tealAlpha), Color.Transparent),
                            center = Offset(0f, size.height * .78f),
                            radius = r2,
                        ),
                    radius = r2,
                    center = Offset(0f, size.height * .78f),
                )
            }
            content()
        }
    }
}

/** Halbtransparente Glas-Karte mit heller Kante und weichem Schatten. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    strong: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalGlassColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by
        animateFloatAsState(
            if (pressed) .97f else 1f,
            spring(dampingRatio = Spring.DampingRatioMediumBouncy),
            label = "cardScale",
        )
    val view = LocalView.current
    Column(
        modifier =
            modifier
                .scale(scale)
                .shadow(14.dp, shape, ambientColor = c.shadow, spotColor = c.shadow)
                .clip(shape)
                .background(if (strong) c.glassStrong else c.glass)
                .njGlassSheen(c.isDark)
                .then(if (c.isDark) Modifier.border(1.dp, GlassGoldHairline, shape) else Modifier.border(1.dp, c.stroke, shape))
                .then(if (onClick != null || onLongClick != null) Modifier.njPressGlow(interaction) else Modifier)
                .then(
                    if (onLongClick != null)
                        Modifier.combinedClickable(
                            interactionSource = interaction,
                            indication = null,
                            onLongClick = {
                                view.slightHapticFeedback()
                                onLongClick()
                            },
                        ) {
                            view.slightHapticFeedback()
                            onClick?.invoke()
                        }
                    else if (onClick != null)
                        Modifier.clickable(interactionSource = interaction, indication = null) {
                            view.slightHapticFeedback()
                            onClick()
                        }
                    else Modifier
                ),
        content = content,
    )
}

/** Einheitliches Glas-Icon: abgerundetes Quadrat mit Farbverlauf, Glanzkante und weißem Symbol. */
@Composable
fun GlassIcon(
    icon: ImageVector,
    tint: GlassTint,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    contentDescription: String? = null,
) {
    val shape = RoundedCornerShape(size * 0.32f)
    Box(
        modifier =
            modifier
                .size(size)
                .shadow(6.dp, shape, ambientColor = tint.c2, spotColor = tint.c2)
                .clip(shape)
                .background(Brush.linearGradient(listOf(tint.c1, tint.c2)))
                .border(1.dp, Color.White.copy(alpha = .55f), shape),
        contentAlignment = Alignment.Center,
    ) {
        // Glanz in der oberen Hälfte
        Box(
            Modifier.align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(size / 2)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = .45f), Color.White.copy(alpha = 0f))
                    )
                )
        )
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(size * 0.5f),
        )
    }
}

/** Haupttaste Video / Audio – 4.9.4: kompakte Glas-Taste (Entwurf „أ“ vom Nutzer), Symbol im Farbquadrat neben dem Text. */
@Composable
fun GlassBigButton(
    text: String,
    subText: String?,
    icon: ImageVector,
    tint: GlassTint,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by
        animateFloatAsState(
            if (pressed) .94f else 1f,
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
            label = "bigScale",
        )
    val g = rememberGlassColors()
    val shape = RoundedCornerShape(20.dp)
    val view = LocalView.current
    val glassTop = if (g.isDark) Color.White.copy(alpha = .09f) else Color.White.copy(alpha = .82f)
    val glassBottom = if (g.isDark) Color.White.copy(alpha = .03f) else Color.White.copy(alpha = .55f)
    Row(
        modifier =
            modifier
                .scale(scale)
                .heightIn(min = 62.dp)
                .shadow(10.dp, shape, ambientColor = tint.c2.copy(alpha = .5f), spotColor = tint.c2.copy(alpha = .6f))
                .clip(shape)
                .background(Brush.linearGradient(listOf(glassTop, glassBottom)))
                .background(Brush.verticalGradient(listOf(tint.c1.copy(alpha = if (g.isDark) .10f else .12f), Color.Transparent)))
                .njGlassSheen(g.isDark)
                .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = if (g.isDark) .28f else .9f), tint.c2.copy(alpha = .25f))), shape)
                .njPressGlow(interaction, tint.c1)
                .clickable(interactionSource = interaction, indication = null, enabled = enabled) {
                    view.slightHapticFeedback()
                    onClick()
                }
                .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(40.dp)
                .shadow(6.dp, RoundedCornerShape(14.dp), ambientColor = tint.c2, spotColor = tint.c2)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(tint.c1, tint.c2)))
                .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .55f), Color.Transparent)), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f, fill = false)) {
            Text(text, color = g.ink, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 19.sp)
            if (subText != null)
                Text(subText, color = g.inkSoft, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, lineHeight = 13.sp)
        }
    }
}

/** Breite Aktionstaste (z. B. „Download starten“). */
@Composable
fun GlassPrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    tint: GlassTint = GlassTint.Navy,
    icon: ImageVector? = null,
    /** Symbol über dem Text – für mehrere schmale Knöpfe nebeneinander (3.3.5). */
    stacked: Boolean = false,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .94f else 1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "btnScale")
    val shape = RoundedCornerShape(20.dp)
    val onTint = if (tint == GlassTint.Gold) GlassPalette.Navy else Color.White
    val label: @Composable (Modifier) -> Unit = { m ->
        // Immer einzeilig – bei wenig Platz/großer Systemschrift wird die Schrift kleiner statt Wörter zu zerreißen (3.3.5)
        androidx.compose.foundation.text.BasicText(
            text,
            modifier = m,
            style = androidx.compose.ui.text.TextStyle(color = onTint, fontSize = if (stacked) 16.sp else 18.sp, fontWeight = FontWeight.ExtraBold),
            maxLines = 1,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = if (stacked) 16.sp else 18.sp, stepSize = 0.5.sp),
        )
    }
    val view = LocalView.current
    val dark = LocalGlassColors.current.isDark
    val brush =
        when {
            tint == GlassTint.Navy && dark -> Brush.linearGradient(listOf(Color(0xFF4A86F0), Color(0xFF1D4E9E)))
            tint == GlassTint.Navy -> Brush.linearGradient(listOf(Color(0xFF2F6FE0), Color(0xFF0F2A4A)))
            tint == GlassTint.Gold && dark -> Brush.linearGradient(listOf(Color(0xFFF8DC98), Color(0xFFF2C66D)))
            else -> Brush.linearGradient(listOf(tint.c1, tint.c2))
        }
    val base =
        modifier
            .scale(scale)
            .shadow(10.dp, shape)
            .clip(shape)
            .background(brush)
            .njPressGlow(interaction, if (tint == GlassTint.Gold) Color.White else Color(0xFFF2C66D))
            .clickable(interactionSource = interaction, indication = null) {
                view.slightHapticFeedback()
                onClick()
            }
    if (stacked) {
        androidx.compose.foundation.layout.Column(
            modifier = base.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (icon != null) {
                Icon(icon, null, tint = onTint, modifier = Modifier.size(24.dp))
                Spacer(Modifier.height(4.dp))
            }
            label(Modifier)
        }
    } else Row(
        modifier = base.padding(vertical = 15.dp, horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = onTint, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(6.dp))
        }
        label(Modifier.weight(1f, fill = false))
    }
}

/** Zeile in einer Glas-Gruppe: Icon, Titel, Untertitel, optional Schalter oder Wert. */
@Composable
fun GlassRow(
    icon: ImageVector,
    tint: GlassTint,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    value: String? = null,
    checked: Boolean? = null,
    onClick: (() -> Unit)? = null,
) {
    val tilesIn = LocalGlassTiles.current
    if (tilesIn != null && tilesIn === LocalView.current) {
        GlassTile(icon, tint, title, modifier, subtitle, value, checked, onClick)
        return
    }
    val c = LocalGlassColors.current
    val view = LocalView.current
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .then(
                    if (onClick != null)
                        Modifier.clickable {
                            view.slightHapticFeedback()
                            onClick()
                        }
                    else Modifier
                )
                .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlassIcon(icon, tint, size = 38.dp)
        Column(Modifier.weight(1f)) {
            Text(title, color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            if (subtitle != null)
                Text(
                    subtitle,
                    color = c.inkSoft,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
        }
        if (value != null)
            Text(value, color = c.inkSoft, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
        if (checked != null)
            Switch(
                checked = checked,
                onCheckedChange = { onClick?.invoke() },
                colors =
                    SwitchDefaults.colors(
                        checkedTrackColor = GlassPalette.Teal,
                        checkedThumbColor = Color.White,
                        checkedBorderColor = Color.Transparent,
                    ),
            )
    }
}

/**
 * 4.20.0 (Entwurf „أ“): Einstellungen als Schalter-Kacheln wie die Schnelleinstellungen des Handys – alle Optionen eines
 * Bereichs auf einem Bildschirm. Antippen schaltet, lange drücken zeigt die Erklärung. Innerhalb von [GlassTileGrid] wird jede
 * [GlassRow] automatisch zur Kachel.
 */
// hält das Fenster (View) des Rasters – Dialoge/Blätter haben ein eigenes Fenster und zeigen normale Zeilen
val LocalGlassTiles = staticCompositionLocalOf<android.view.View?> { null }

/** Erklärung einer Kachel (lange drücken) – wird von [GlassTileGrid] als kleines Blatt gezeigt. */
val LocalGlassTileHelp = staticCompositionLocalOf<((String, String) -> Unit)?> { null }

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun GlassTile(
    icon: ImageVector,
    tint: GlassTint,
    title: String,
    modifier: Modifier,
    subtitle: String?,
    value: String?,
    checked: Boolean?,
    onClick: (() -> Unit)?,
) {
    val c = LocalGlassColors.current
    val view = LocalView.current
    val help = LocalGlassTileHelp.current
    val on = checked == true
    val shape = RoundedCornerShape(18.dp)
    // kein Wortbruch: Schrift wird kleiner, bis das längste Wort in die Kachel passt (z. B. „Werbeeinblendungen“)
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val avail = with(density) { (LocalGlassTileWidth.current - 51.dp).roundToPx() }
    val baseStyle = LocalTextStyle.current
    val fit = remember(title, avail, density.fontScale) {
        val words = title.split(' ', '\u00A0', '/').filter { it.isNotBlank() }
        var sz = 13.5f
        fun tooWide(z: Float) = words.any { measurer.measure(it, baseStyle.merge(androidx.compose.ui.text.TextStyle(fontSize = z.sp, fontWeight = FontWeight.Bold)), softWrap = false).size.width > avail - 2 }
        while (sz > 11f && tooWide(sz)) sz -= 0.5f
        // passt das längste Wort auch dann nicht: Kachel über die ganze Breite (statt Wortbruch)
        if (tooWide(sz)) 13.5f to false else sz to true
    }
    val size = fit.first
    val state =
        when (checked) {
            true -> androidx.compose.ui.res.stringResource(com.junkfood.seal.R.string.nj_tile_on)
            false -> androidx.compose.ui.res.stringResource(com.junkfood.seal.R.string.nj_off)
            null -> value ?: subtitle
        }
    Row(
        modifier =
            modifier
                .layoutId(if (fit.second) TILE_HALF else "nj_tile_full")
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(shape)
                .background(
                    if (on) Brush.linearGradient(listOf(GlassPalette.Gold.copy(alpha = .32f), GlassPalette.Gold.copy(alpha = .12f)))
                    else Brush.linearGradient(listOf(c.chip, c.chip))
                )
                .border(1.dp, if (on) GlassPalette.Gold.copy(alpha = .65f) else c.chip, shape)
                .combinedClickable(
                    onClick = {
                        view.slightHapticFeedback()
                        onClick?.invoke()
                    },
                    onLongClick = { if (subtitle != null) help?.invoke(title, subtitle) },
                )
                .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        GlassIcon(icon, tint, size = 28.dp)
        Column(Modifier.weight(1f)) {
            Text(title, color = c.ink, fontSize = size.sp, fontWeight = FontWeight.Bold, lineHeight = (size + 2.5f).sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (state != null)
                Text(
                    state,
                    color = if (on) (if (LocalDarkTheme.current.isDarkTheme()) GlassPalette.Gold else Color(0xFF8A5D12)) else c.inkSoft,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
        }
    }
}

/** Breite einer halben Kachel – für das Verkleinern langer Wörter (ohne Intrinsics-Probleme). */
val LocalGlassTileWidth = staticCompositionLocalOf { 160.dp }

private const val TILE_HALF = "nj_tile_half"

/**
 * Raster für [GlassRow]-Kacheln: je zwei Kacheln nebeneinander (gleich hoch), alles andere über die ganze Breite.
 * Bleibt eine Kachel allein, nimmt sie die ganze Breite – keine Löcher.
 */
@Composable
fun GlassTileGrid(modifier: Modifier = Modifier, gap: Dp = 8.dp, content: @Composable () -> Unit) {
    var help by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Pair<String, String>?>(null) }
    androidx.compose.foundation.layout.BoxWithConstraints(modifier) {
    val tileW = (maxWidth - gap) / 2
    CompositionLocalProvider(LocalGlassTiles provides LocalView.current, LocalGlassTileHelp provides { t, d -> help = t to d }, LocalGlassTileWidth provides tileW) {
        androidx.compose.ui.layout.Layout(content = content, modifier = Modifier.fillMaxWidth()) { ms, cons ->
            val w = cons.maxWidth
            val g = gap.roundToPx()
            val half = (w - g) / 2
            // Zeilen bilden
            val rows = mutableListOf<List<androidx.compose.ui.layout.Measurable>>()
            var i = 0
            while (i < ms.size) {
                val m = ms[i]
                if (m.layoutId == TILE_HALF && i + 1 < ms.size && ms[i + 1].layoutId == TILE_HALF) {
                    rows += listOf(m, ms[i + 1]); i += 2
                } else { rows += listOf(m); i++ }
            }
            val placed = rows.map { r ->
                if (r.size == 2) {
                    val h = maxOf(r[0].minIntrinsicHeight(half), r[1].minIntrinsicHeight(half))
                    r.map { it.measure(androidx.compose.ui.unit.Constraints.fixed(half, h)) }
                } else listOf(r[0].measure(cons.copy(minWidth = w, maxWidth = w, minHeight = 0)))
            }
            val height = placed.sumOf { p -> p.maxOf { it.height } } + g * (placed.size - 1).coerceAtLeast(0)
            layout(w, height) {
                var y = 0
                val rtl = layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl
                placed.forEach { p ->
                    if (p.size == 2) {
                        p[0].place(if (rtl) w - half else 0, y)
                        p[1].place(if (rtl) 0 else half + g, y)
                    } else p[0].place(0, y)
                    y += p.maxOf { it.height } + g
                }
            }
        }
    }
    }
    help?.let { (t, d) ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { help = null },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { help = null }) { Text(androidx.compose.ui.res.stringResource(com.junkfood.seal.R.string.confirm)) } },
            title = { Text(t, fontWeight = FontWeight.ExtraBold) },
            text = { Text(d, fontSize = 15.sp) },
        )
    }
}

@Composable
fun GlassSectionTitle(text: String, modifier: Modifier = Modifier) {
    val c = LocalGlassColors.current
    Text(
        text,
        modifier = modifier.padding(horizontal = 6.dp),
        color = c.inkSoft,
        fontSize = 14.sp,
        fontWeight = FontWeight.ExtraBold,
    )
}

@Composable
fun GlassPageTitle(text: String, modifier: Modifier = Modifier) {
    val c = LocalGlassColors.current
    Text(
        text,
        modifier = modifier,
        color = c.ink,
        fontSize = 28.sp,
        fontWeight = FontWeight.ExtraBold,
    )
}

/** Auswahl-Chip (z. B. Qualität 360p/720p/1080p). */
@Composable
fun GlassChoice(
    title: String,
    subtitle: String?,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val c = LocalGlassColors.current
    val shape = RoundedCornerShape(18.dp)
    val view = LocalView.current
    val scale by animateFloatAsState(if (selected) 1.04f else 1f, label = "choice")
    Column(
        modifier =
            modifier
                .scale(scale)
                .clip(shape)
                .background(if (selected) GlassPalette.Gold.copy(alpha = .22f) else c.chip)
                .border(2.dp, if (selected) GlassPalette.Gold else Color.Transparent, shape)
                .clickable {
                    view.slightHapticFeedback()
                    onClick()
                }
                .padding(vertical = 14.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, color = c.ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        if (subtitle != null)
            Text(subtitle, color = c.inkSoft, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

data class GlassNavItem(val route: String, val label: String, val icon: ImageVector)

/** Untere Leiste mit vier Icons; das aktive Icon sitzt in einer goldenen Glas-Pille. */
@Composable
fun GlassBottomBar(
    items: List<GlassNavItem>,
    currentRoute: String?,
    modifier: Modifier = Modifier,
    large: Boolean = false, // 4.16.0: Einfacher Modus – größere Symbole und Beschriftung
    onSelect: (String) -> Unit,
) {
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val barScale = minOf(fontScale, 1.15f) / fontScale
    val c = rememberGlassColors()
    val shape = RoundedCornerShape(30.dp)
    val view = LocalView.current
    val reduced = com.junkfood.seal.ui.page.nj.rememberNjReducedMotion()
    val hPad = if (items.size > 4) 12.dp else if (large) 22.dp else 16.dp
    val vPad = if (large) 8.dp else 6.dp
    val iconSize = if (large) 30.dp else 24.dp
    val pillW = iconSize + hPad * 2
    val pillH = iconSize + vPad * 2
    val sel = items.indexOfFirst { it.route == currentRoute }
    // 4.24.0 (Entwurf 4): eine goldene Pille gleitet zwischen den Tasten, mit Lichtspur und Punkt
    val pos by animateFloatAsState(
        sel.coerceAtLeast(0).toFloat(),
        if (reduced) androidx.compose.animation.core.snap() else spring(dampingRatio = .72f, stiffness = 260f),
        label = "pillPos",
    )
    val trail by animateFloatAsState(
        sel.coerceAtLeast(0).toFloat(),
        if (reduced) androidx.compose.animation.core.snap() else spring(dampingRatio = 1f, stiffness = 90f),
        label = "pillTrail",
    )
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier =
            modifier
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .fillMaxWidth()
                .shadow(18.dp, shape, ambientColor = c.shadow, spotColor = c.shadow)
                .clip(shape)
                .njBarGlass(c)
                .njGlassSheen(c.isDark)
                .then(if (c.isDark) Modifier.border(1.dp, GlassGoldHairline, shape) else Modifier.border(1.dp, c.stroke, shape))
                .padding(vertical = 8.dp, horizontal = 4.dp)
    ) {
        val slot = maxWidth / items.size.coerceAtLeast(1)
        if (sel >= 0) {
            val lo = minOf(pos, trail); val hi = maxOf(pos, trail)
            // Lichtspur zwischen alter und neuer Position
            if (hi - lo > .02f)
                Box(
                    Modifier.offset(x = slot * lo + (slot - pillW) / 2, y = 2.dp)
                        .width(slot * (hi - lo) + pillW)
                        .height(pillH)
                        .clip(RoundedCornerShape(pillH / 2))
                        .background(GlassTint.Gold.c1.copy(alpha = .22f))
                )
            Box(
                Modifier.offset(x = slot * pos + (slot - pillW) / 2, y = 2.dp)
                    .size(pillW, pillH)
                    .shadow(8.dp, RoundedCornerShape(16.dp), ambientColor = GlassTint.Gold.c2, spotColor = GlassTint.Gold.c2)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(GlassTint.Gold.c1, GlassTint.Gold.c2)))
            )
            Box(
                Modifier.align(Alignment.BottomStart)
                    .offset(x = slot * pos + slot / 2 - 2.5.dp, y = 6.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(GlassTint.Gold.c1)
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            items.forEach { item ->
                val selected = item.route == currentRoute
                val iconScale by animateFloatAsState(if (selected) 1.08f else 1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "ic")
                Column(
                    modifier =
                        Modifier.weight(1f)
                            // kleiner Radius: 18 dp schnitt unten die letzten Buchstaben an („Meine Musik“, „Einstellungen“)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                view.slightHapticFeedback()
                                onSelect(item.route)
                            }
                            .padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(pillW, pillH),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            item.icon,
                            contentDescription = item.label,
                            tint = if (selected) Color.White else c.inkSoft,
                            modifier = Modifier.size(iconSize).scale(iconScale),
                        )
                    }
                    // 4.8.0: bei großer Schrift verkleinern statt „Meine …“ abzuschneiden
                    com.junkfood.seal.ui.page.nj.NjAutoText(
                        item.label,
                        if (selected) c.ink else c.inkSoft,
                        // Leiste wächst mit großer Schrift höchstens auf 115 % (wie Android-Systemleisten) – sonst passt „Einstellungen“ nicht
                        ((if (large) 15f else if (items.size > 4) 10.5f else 11.5f) * barScale).sp,
                        fontWeight = FontWeight.Bold,
                        minSize = (6.5f * barScale).sp,
                        modifier = Modifier.padding(horizontal = 1.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** Kleiner pulsierender Punkt (z. B. für „Link erkannt“ oder „Update verfügbar“). */
@Composable
fun GlassDot(color: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(9.dp).clip(CircleShape).background(color))
}

/** Fängt alle Berührungen ab (für Vollbild-Ebenen wie Sperre und Kindermodus). */
@Composable
fun Modifier.blockTouches(): Modifier =
    this.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}


/**
 * 4.0: Glas-Hülle für die übernommenen Seal-Seiten (erweiterte Einstellungen, Formate …).
 * Hintergrund und Flächen werden durchsichtig, damit der Glas-Verlauf durchscheint;
 * Dialoge und Blätter (surfaceContainerLow/High/Highest) bleiben deckend und gut lesbar.
 */
@Composable
fun NjSealSkin(content: @Composable () -> Unit) {
    val cs = androidx.compose.material3.MaterialTheme.colorScheme
    GlassBackground {
        val c = LocalGlassColors.current
        val bar = if (c.isDark) Color(0xFF0E1B2E).copy(alpha = .86f) else Color.White.copy(alpha = .78f)
        androidx.compose.material3.MaterialTheme(
            colorScheme = cs.copy(background = Color.Transparent, surface = Color.Transparent, surfaceContainer = bar),
            typography = androidx.compose.material3.MaterialTheme.typography,
            shapes = androidx.compose.material3.MaterialTheme.shapes,
        ) {
            content()
        }
    }
}


/**
 * 4.26.0 (Entwurf د): Tagesfarben für den Hintergrund – Fajr golden, Tag klares Blau, Abend orange/violett,
 * Nacht Marine. Weich interpoliert, damit der Wechsel nur als Stimmung wahrgenommen wird.
 */
object NjDayTone {
    /** Für Tests: feste Stunde (0–24). */
    @Volatile var fixedHour: Float? = null

    private class Tone(val l1: Long, val l2: Long, val d1: Long, val d2: Long)

    private val Night = Tone(0xFFCCD6F2, 0xFFD3CCEB, 0xFF0B1526, 0xFF101C3A)
    private val Dawn = Tone(0xFFFFE6BC, 0xFFF8D2C2, 0xFF2A2236, 0xFF2E2440)
    private val Day = Tone(0xFFD8EAFF, 0xFFD3F1EA, 0xFF0E2140, 0xFF12305A)
    private val Dusk = Tone(0xFFFFD0A0, 0xFFDDC4F0, 0xFF2C1E34, 0xFF2A1F46)

    private val anchors = listOf(
        0f to Night, 4.5f to Night, 6.5f to Dawn, 9.5f to Day, 16f to Day, 18.5f to Dusk, 20.5f to Night, 24f to Night,
    )

    fun now(): Float =
        fixedHour ?: java.util.Calendar.getInstance().let { it.get(java.util.Calendar.HOUR_OF_DAY) + it.get(java.util.Calendar.MINUTE) / 60f }

    fun at(hour: Float, dark: Boolean): Pair<Color, Color> {
        val h = ((hour % 24f) + 24f) % 24f
        val i = anchors.indexOfLast { it.first <= h }.coerceIn(0, anchors.size - 2)
        val (h0, a) = anchors[i]
        val (h1, b) = anchors[i + 1]
        val t = if (h1 > h0) ((h - h0) / (h1 - h0)).coerceIn(0f, 1f) else 0f
        val e = t * t * (3 - 2 * t)
        fun mix(x: Long, y: Long) = androidx.compose.ui.graphics.lerp(Color(x), Color(y), e)
        return if (dark) mix(a.d1, b.d1) to mix(a.d2, b.d2) else mix(a.l1, b.l1) to mix(a.l2, b.l2)
    }
}

/** Aktuelle Stunde; wird beim Zurückkehren in die App aufgefrischt (keine Dauer-Schleife). */
@Composable
fun rememberNjHour(): Float {
    var hour by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(NjDayTone.now()) }
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, ev ->
            if (ev == androidx.lifecycle.Lifecycle.Event.ON_RESUME) hour = NjDayTone.now()
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    return hour
}
