package com.junkfood.seal.ui.page.nj

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.rounded.Home
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.dp

/**
 * 4.25.0 „الحركة الحية“ (Entwürfe 1 und 3, vom Nutzer genehmigt):
 * gemeinsamer Übergang Vorschaubild → Player und runde Ecken beim Seitenwechsel / Zurück-Wischen.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalNjShared = compositionLocalOf<SharedTransitionScope?> { null }
val LocalNjNavScope = compositionLocalOf<AnimatedVisibilityScope?> { null }
/** Gemeinsame Übergänge nur, wenn beide Seiten im selben NavHost liegen (Tests/Vorschau: aus). */
val LocalNjHaze = compositionLocalOf<dev.chrisbanes.haze.HazeState?> { null }

/** Vorschaubild und Player-Bild teilen sich diesen Schlüssel – das Bild „wächst“ in den Player. */
fun njMediaKey(path: String) = "nj-media:$path"

@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.njShared(key: String, corner: androidx.compose.ui.unit.Dp = 16.dp): Modifier = composed {
    val shared = LocalNjShared.current
    val nav = LocalNjNavScope.current
    if (shared == null || nav == null || rememberNjReducedMotion()) return@composed this
    with(shared) {
        this@composed.sharedBounds(
            rememberSharedContentState(key),
            animatedVisibilityScope = nav,
            boundsTransform = { _, _ -> spring(dampingRatio = .86f, stiffness = 320f) },
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(corner)),
        )
    }
}

/** Seite mit runden Ecken und feiner Goldkante, solange sie hinein- oder hinausgleitet (auch beim Zurück-Wischen). */
@Composable
fun AnimatedVisibilityScope.NjPageFrame(content: @Composable () -> Unit) {
    if (rememberNjReducedMotion()) { content(); return }
    val corner by transition.animateDp(transitionSpec = { spring(stiffness = Spring.StiffnessMediumLow) }, label = "pageCorner") {
        if (it == EnterExitState.Visible) 0.dp else 30.dp
    }
    val edge by transition.animateFloat(label = "pageEdge") { if (it == EnterExitState.Visible) 0f else 1f }
    val shape = RoundedCornerShape(corner)
    val g = com.junkfood.seal.ui.glass.LocalGlassColors.current
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { clip = corner > 0.5.dp; this.shape = shape }
            // während des Wechsels eine eigene Fläche, damit die Seite wie eine Karte über der vorigen liegt
            .then(if (edge > .01f) Modifier.background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(g.bg1.copy(alpha = edge), g.bg2.copy(alpha = edge)))) else Modifier)
            .then(if (edge > .01f) Modifier.border(1.dp, Color(0xFFF2C66D).copy(alpha = .55f * edge), shape) else Modifier)
    ) { content() }
}

/**
 * 4.25.0 (Entwurf 6): rollende Ziffern – jede geänderte Ziffer gleitet wie ein Zählwerk nach oben.
 * Andere Zeichen bleiben stehen; bei „Animationen aus“ ganz normaler Text.
 */
@Composable
fun NjRollingText(
    text: String,
    color: Color,
    fontSize: androidx.compose.ui.unit.TextUnit,
    fontWeight: androidx.compose.ui.text.font.FontWeight? = null,
    modifier: Modifier = Modifier,
) {
    if (rememberNjReducedMotion()) {
        androidx.compose.material3.Text(text, color = color, fontSize = fontSize, fontWeight = fontWeight, maxLines = 1, modifier = modifier)
        return
    }
    // Ziffern immer von links nach rechts (sonst würde „37%“ im Arabischen zu „%73“)
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
    androidx.compose.foundation.layout.Row(modifier) {
        text.forEachIndexed { i, ch ->
            androidx.compose.runtime.key(text.length - i) {
                androidx.compose.animation.AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        val up = initialState.isDigit() && targetState.isDigit() && targetState > initialState
                        val dir = if (up || !initialState.isDigit()) 1 else -1
                        (androidx.compose.animation.slideInVertically(spring(dampingRatio = .8f, stiffness = 420f)) { it * dir } +
                            androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(160))) togetherWith
                            (androidx.compose.animation.slideOutVertically(spring(dampingRatio = .8f, stiffness = 420f)) { -it * dir } +
                                androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)))
                    },
                    label = "roll",
                ) { c ->
                    androidx.compose.material3.Text(c.toString(), color = color, fontSize = fontSize, fontWeight = fontWeight, maxLines = 1)
                }
            }
        }
    }
    }
}

/**
 * 4.25.0 (Entwurf 7): feine Neigung – Glanz, Sterne und Wetterbild wandern beim Kippen des Handys
 * um wenige dp (Tiefe). Kartenhöhe bleibt gleich; nur sichtbar, solange die Seite offen ist.
 */
@Composable
fun rememberNjTilt(): androidx.compose.runtime.State<androidx.compose.ui.geometry.Offset> {
    val state = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    if (rememberNjReducedMotion()) return state
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.DisposableEffect(Unit) {
        val sm = context.getSystemService(android.content.Context.SENSOR_SERVICE) as? android.hardware.SensorManager
        val sensor = sm?.getDefaultSensor(android.hardware.Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sm?.getDefaultSensor(android.hardware.Sensor.TYPE_ROTATION_VECTOR)
        var base: FloatArray? = null
        val rot = FloatArray(9); val ori = FloatArray(3)
        val l = object : android.hardware.SensorEventListener {
            override fun onSensorChanged(e: android.hardware.SensorEvent) {
                android.hardware.SensorManager.getRotationMatrixFromVector(rot, e.values)
                android.hardware.SensorManager.getOrientation(rot, ori)
                val b = base ?: ori.copyOf().also { base = it }
                // Neigung relativ zur Startlage, sanft begrenzt (±1) und geglättet
                val x = ((ori[2] - b[2]) / 0.35f).coerceIn(-1f, 1f)
                val y = ((ori[1] - b[1]) / 0.35f).coerceIn(-1f, 1f)
                val o = state.value
                state.value = androidx.compose.ui.geometry.Offset(o.x + (x - o.x) * .12f, o.y + (y - o.y) * .12f)
            }
            override fun onAccuracyChanged(s: android.hardware.Sensor?, a: Int) {}
        }
        if (sensor != null) sm?.registerListener(l, sensor, android.hardware.SensorManager.SENSOR_DELAY_UI)
        onDispose { sm?.unregisterListener(l) }
    }
    return state
}

/** Verschiebt eine Ebene um bis zu [depth] je nach Neigung (Tiefe = unterschiedliche Stärke je Ebene). */
fun Modifier.njParallax(tilt: androidx.compose.runtime.State<androidx.compose.ui.geometry.Offset>, depth: androidx.compose.ui.unit.Dp): Modifier =
    this.graphicsLayer {
        val t = tilt.value
        translationX = t.x * depth.toPx()
        translationY = t.y * depth.toPx()
    }

/**
 * 4.25.0 (Entwurf 5): Leitfarbe eines Vorschaubilds – die kräftigste helle Farbe, ohne Bibliothek.
 * Ergebnis wird je Bild gemerkt; zu graue Bilder ergeben Gold.
 */
object NjTint {
    private val cache = android.util.LruCache<Int, Int>(64)

    fun of(bmp: android.graphics.Bitmap?): Color? {
        if (bmp == null) return null
        val id = System.identityHashCode(bmp)
        cache.get(id)?.let { return Color(it) }
        val c = runCatching {
            val soft = if (bmp.config == android.graphics.Bitmap.Config.HARDWARE) bmp.copy(android.graphics.Bitmap.Config.ARGB_8888, false) else bmp
            val small = android.graphics.Bitmap.createScaledBitmap(soft, 24, 24, true)
            var best = 0f; var r = 0f; var g = 0f; var b = 0f; var n = 0f
            val hsv = FloatArray(3)
            for (y in 0 until 24) for (x in 0 until 24) {
                val p = small.getPixel(x, y)
                android.graphics.Color.colorToHSV(p, hsv)
                val score = hsv[1] * (0.35f + hsv[2]) * (if (hsv[2] < .18f) 0f else 1f)
                if (score > .18f) {
                    r += android.graphics.Color.red(p) * score; g += android.graphics.Color.green(p) * score; b += android.graphics.Color.blue(p) * score
                    n += score; if (score > best) best = score
                }
            }
            if (n < 1f) 0xFFF2C66D.toInt()
            else {
                val avg = android.graphics.Color.rgb((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
                android.graphics.Color.colorToHSV(avg, hsv)
                hsv[1] = hsv[1].coerceIn(.45f, .9f); hsv[2] = hsv[2].coerceIn(.7f, 1f)   // leuchtend, nie matschig
                android.graphics.Color.HSVToColor(hsv)
            }
        }.getOrNull() ?: return null
        cache.put(id, c)
        return Color(c)
    }
}

/** Weicher farbiger Schein um ein Bild (zeichnet über die eigenen Grenzen hinaus, hinter dem Inhalt). */
fun Modifier.njAmbientGlow(color: Color?, alpha: Float = .55f, spread: androidx.compose.ui.unit.Dp = 22.dp): Modifier =
    if (color == null) this else this.drawBehind {
        val s = spread.toPx()
        drawRoundRect(
            Brush.radialGradient(
                listOf(color.copy(alpha = alpha), color.copy(alpha = alpha * .35f), Color.Transparent),
                center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height * .6f),
                radius = size.maxDimension * .62f + s,
            ),
            topLeft = androidx.compose.ui.geometry.Offset(-s, -s * .4f),
            size = androidx.compose.ui.geometry.Size(size.width + 2 * s, size.height + s * 1.6f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 2f),
        )
    }

/**
 * 4.25.0 (Entwurf 8): schöner leerer Zustand – Symbol schwebt in einem Glaskreis, zwei Goldfunken kreisen,
 * warmer Satz und auf Wunsch ein Knopf. Kompakt (keine Scrollfläche nötig).
 */
@Composable
fun NjEmptyState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: com.junkfood.seal.ui.glass.GlassTint,
    title: String,
    body: String?,
    action: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val c = com.junkfood.seal.ui.glass.LocalGlassColors.current
    val reduced = rememberNjReducedMotion()
    val inf = androidx.compose.animation.core.rememberInfiniteTransition(label = "empty")
    val t by inf.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(3600, easing = androidx.compose.animation.core.LinearEasing)), label = "t")
    val enter = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(if (reduced) 1f else 0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) { enter.animateTo(1f, spring(dampingRatio = .75f, stiffness = 260f)) }
    com.junkfood.seal.ui.glass.GlassCard(modifier.fillMaxWidth().graphicsLayer { alpha = enter.value.coerceIn(0f, 1f); translationY = (1f - enter.value) * 24.dp.toPx() }) {
        androidx.compose.foundation.layout.Column(
            Modifier.fillMaxWidth().androidxPadding(),
            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.androidxSize(96.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                val gold = com.junkfood.seal.ui.glass.GlassPalette.Gold
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2f
                    drawCircle(Brush.radialGradient(listOf(tint.c1.copy(alpha = .30f), Color.Transparent)), radius = r)
                    drawCircle(gold.copy(alpha = .35f), radius = r * .78f, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                    if (!reduced) for (k in 0..1) {
                        val a = (t + k * .5f) * 2f * Math.PI.toFloat()
                        val p = androidx.compose.ui.geometry.Offset(center.x + kotlin.math.cos(a) * r * .78f, center.y + kotlin.math.sin(a) * r * .78f)
                        drawCircle(gold.copy(alpha = .35f), radius = 6.dp.toPx(), center = p)
                        drawCircle(Color(0xFFFFF1C9), radius = 2.6.dp.toPx(), center = p)
                    }
                }
                val bob = if (reduced) 0f else kotlin.math.sin(t * 2f * Math.PI.toFloat() * 2f) * 4f
                Box(Modifier.graphicsLayer { translationY = bob.dp.toPx() }) { com.junkfood.seal.ui.glass.GlassIcon(icon, tint, size = 52.dp) }
            }
            androidx.compose.material3.Text(title, color = c.ink, fontSize = 17.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            if (!body.isNullOrBlank())
                androidx.compose.material3.Text(body, color = c.inkSoft, fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            if (action != null && onAction != null)
                com.junkfood.seal.ui.glass.GlassPrimaryButton(action, modifier = Modifier.androidxPaddingTop(), tint = com.junkfood.seal.ui.glass.GlassTint.Gold, icon = androidx.compose.material.icons.Icons.Rounded.Home, onClick = onAction)
        }
    }
}

private fun Modifier.androidxPadding() = this.then(Modifier.padding(horizontal = 20.dp, vertical = 16.dp))
private fun Modifier.androidxPaddingTop() = this.then(Modifier.padding(top = 4.dp))
private fun Modifier.androidxSize(d: androidx.compose.ui.unit.Dp) = this.then(Modifier.size(d))

/**
 * 4.25.0: feine Haptik – kurzer „Tick“ und weiche „Bestätigung“ (Android 11+), sonst sanfter Klick.
 * Respektiert die Systemeinstellung „Vibration bei Berührung“.
 */
object NjHaptic {
    fun tick(view: android.view.View) {
        view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
    }

    fun confirm(view: android.view.View) {
        view.performHapticFeedback(
            if (android.os.Build.VERSION.SDK_INT >= 30) android.view.HapticFeedbackConstants.CONFIRM
            else android.view.HapticFeedbackConstants.VIRTUAL_KEY
        )
    }
}
