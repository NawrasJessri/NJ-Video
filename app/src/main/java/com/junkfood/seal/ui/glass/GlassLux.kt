package com.junkfood.seal.ui.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.junkfood.seal.ui.page.nj.rememberNjReducedMotion
import kotlinx.coroutines.launch
import dev.chrisbanes.haze.hazeEffect

/**
 * 4.24.0 „Lüks-Schliff“ (Entwurf vom Nutzer genehmigt, Punkte 1 und 5):
 * goldene Welle ab der Fingerstelle und Glas-Schliff (Körnung, Lichtkante, feine Goldkante).
 */

/** Goldene Welle, die sich beim Drücken von der Fingerstelle aus ausbreitet. */
fun Modifier.njPressGlow(interaction: InteractionSource, color: Color = Color(0xFFF2C66D)): Modifier = composed {
    if (rememberNjReducedMotion()) return@composed this
    var center by remember { mutableStateOf(Offset.Unspecified) }
    val r = remember { Animatable(0f) }
    val a = remember { Animatable(0f) }
    LaunchedEffect(interaction) {
        interaction.interactions.collect { i ->
            if (i is PressInteraction.Press) {
                center = i.pressPosition
                launch { r.snapTo(0f); r.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) }
                launch { a.snapTo(.34f); a.animateTo(0f, tween(620, delayMillis = 120)) }
            }
        }
    }
    drawWithContent {
        drawContent()
        if (a.value > 0f && center != Offset.Unspecified) {
            val max = maxOf(size.width, size.height) * 1.1f
            drawCircle(
                Brush.radialGradient(listOf(color.copy(alpha = a.value), color.copy(alpha = a.value * .4f), Color.Transparent), center, max * r.value + 1f),
                radius = max * r.value + 1f,
                center = center,
            )
        }
    }
}

/** Feine Körnung (einmal erzeugt, als Kachel wiederholt). */
private val grain: ImageBitmap by lazy {
    val n = 96
    val rnd = java.util.Random(7)
    val px = IntArray(n * n) { val v = rnd.nextInt(256); val al = 10 + rnd.nextInt(16); (al shl 24) or (v shl 16) or (v shl 8) or v }
    android.graphics.Bitmap.createBitmap(px, n, n, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** Glas-Schliff: Körnung, Lichtkante oben und eine kaum sichtbare Goldkante. */
fun Modifier.njGlassSheen(dark: Boolean): Modifier = drawBehind {
    runCatching { drawRect(ShaderBrush(ImageShader(grain, TileMode.Repeated, TileMode.Repeated)), alpha = if (dark) .55f else .35f) }
    // Lichtkante oben
    val h = 1.4.dp.toPx()
    drawRect(
        Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = if (dark) .42f else .95f), Color.Transparent)),
        topLeft = Offset(size.width * .08f, h * .6f),
        size = androidx.compose.ui.geometry.Size(size.width * .84f, h),
    )
    // weiches Licht im oberen Drittel
    drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (dark) .06f else .18f), Color.Transparent), endY = size.height * .45f))
}

/** Kaum sichtbare Goldkante unten (nur dunkel), gibt Tiefe. */
val GlassGoldHairline = Brush.verticalGradient(listOf(Color.White.copy(alpha = .16f), Color(0xFFF2C66D).copy(alpha = .16f)))

/**
 * 4.25.0 (Entwurf 2): echter Weichzeichner hinter der Leiste – Inhalte scheinen farbig durch.
 * Android 12+: Haze-Unschärfe; älter, Tests oder „Animationen aus“: wie bisher fast deckendes Glas.
 */
fun Modifier.njBarGlass(c: GlassColors): Modifier = composed {
    val haze = com.junkfood.seal.ui.page.nj.LocalNjHaze.current
    if (haze == null || android.os.Build.VERSION.SDK_INT < 31) return@composed this.then(Modifier.androidxBackground(c.glassStrong))
    this.hazeEffect(haze) {
        blurRadius = 26.dp
            backgroundColor = if (c.isDark) Color(0xFF0B1526) else Color.White
            tints = listOf(dev.chrisbanes.haze.HazeTint(if (c.isDark) Color(0xFF13284A).copy(alpha = .62f) else Color.White.copy(alpha = .62f)))
            noiseFactor = 0f
        }
}

private fun Modifier.androidxBackground(color: Color) = this.then(androidx.compose.ui.Modifier.background(color))
