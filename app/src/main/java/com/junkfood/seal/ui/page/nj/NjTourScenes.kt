package com.junkfood.seal.ui.page.nj

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * 4.15.0 – Jede Seite der Tour bekommt ihre eigene Bewegungsidee (Wunsch des Nutzers: „راقية وجميلة لكن كلها متشابهة كفكرة“).
 * Alle Szenen 250×250 dp, eine Endlosschleife `t` (0…1); bei reduzierter Bewegung ein ruhiges Standbild.
 */
enum class TourScene { Orbit, Paste, Morph, Share, Stack, Vinyl, Cut, Sky, Confetti, Gift, Grow, Cinema }

private val TAU = (2 * PI).toFloat()

@Composable
fun TourSceneView(scene: TourScene, icon: ImageVector, tint: GlassTint, live: Boolean, chips: List<String>, iconSize: Dp) {
    val tr = rememberInfiniteTransition(label = "scene")
    val loop by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(3600, easing = LinearEasing)), label = "t")
    val t = if (live) loop else 0.62f
    Box(Modifier.size(250.dp), contentAlignment = Alignment.Center) {
        // gemeinsamer weicher Lichthof in Seitenfarbe
        Canvas(Modifier.size(236.dp)) {
            val r = size.minDimension / 2f
            drawCircle(Brush.radialGradient(listOf(tint.c1.copy(alpha = .36f), tint.c1.copy(alpha = .06f), Color.Transparent), center, r), r)
        }
        when (scene) {
            TourScene.Paste -> ScenePaste(t, tint)
            TourScene.Morph -> SceneMorph(t, tint)
            TourScene.Share -> SceneShare(t, tint)
            TourScene.Stack -> SceneStack(t, tint, chips)
            TourScene.Vinyl -> SceneVinyl(t, tint)
            TourScene.Cut -> SceneCut(t, tint)
            TourScene.Sky -> SceneSky(t)
            TourScene.Confetti -> SceneConfetti(t, icon, tint, iconSize)
            TourScene.Gift -> SceneGift(t, icon, tint, iconSize)
            TourScene.Grow -> SceneGrow(t)
            TourScene.Cinema -> SceneCinema(t)
            TourScene.Orbit -> GlassBadge(icon, tint, iconSize)
        }
    }
}

/** Gläsernes Symbolfeld (wie bisher, aber ohne Umlaufbahn). */
@Composable
private fun GlassBadge(icon: ImageVector, tint: GlassTint, s: Dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(s * 0.3f)
    Box(
        modifier.size(s)
            .shadow(16.dp, shape, ambientColor = tint.c2, spotColor = tint.c2)
            .clip(shape)
            .background(Brush.linearGradient(listOf(tint.c1, tint.c2)))
            .border(1.5.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .7f), Color.Transparent)), shape),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(s).background(Brush.verticalGradient(0f to Color.White.copy(alpha = .28f), .5f to Color.Transparent)))
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(s * 0.48f))
    }
}

private fun ease(x: Float): Float { val v = x.coerceIn(0f, 1f); return v * v * (3 - 2 * v) }
private fun seg(t: Float, a: Float, b: Float) = ease((t - a) / (b - a))

/** 1 · Link fliegt ins Feld → Pfeil fällt → Ring füllt sich → Haken. */
@Composable
private fun ScenePaste(t: Float, tint: GlassTint) {
    val c = LocalGlassColors.current
    val fly = seg(t, 0f, .25f)
    val drop = seg(t, .28f, .42f)
    val fill = seg(t, .42f, .82f)
    val done = seg(t, .82f, .9f)
    val fade = 1f - seg(t, .94f, 1f)
    // Eingabefeld
    Box(
        Modifier.offset(y = (-58).dp).size(190.dp, 46.dp).clip(RoundedCornerShape(23.dp))
            .background(Brush.linearGradient(listOf(c.glassStrong, c.glass)))
            .border(1.dp, Color.White.copy(alpha = if (c.isDark) .25f else .9f), RoundedCornerShape(23.dp)),
        contentAlignment = Alignment.CenterStart,
    ) {
        Canvas(Modifier.size(190.dp, 46.dp)) {
            val w = size.width * (.18f + .62f * fly)
            drawRoundRect(tint.c1.copy(alpha = .55f * fly), Offset(size.width * .1f, size.height * .42f), Size(w, size.height * .16f), CornerRadius(8f))
        }
    }
    // fliegender Link-Chip
    Box(Modifier.graphicsLayer {
        translationX = (1f - fly) * 110.dp.toPx(); translationY = -58.dp.toPx() - (1f - fly) * 60.dp.toPx()
        alpha = (1f - seg(t, .22f, .3f)); rotationZ = (1f - fly) * 25f
    }) { GlassBadge(Icons.Outlined.Link, tint, 40.dp) }
    // Ring + Pfeil
    Canvas(Modifier.offset(y = 38.dp).size(110.dp)) {
        val r = size.minDimension / 2f - 6.dp.toPx()
        drawCircle(Color.White.copy(alpha = if (c.isDark) .12f else .5f), r, style = Stroke(7.dp.toPx()))
        drawArc(Brush.sweepGradient(listOf(GlassPalette.Gold, tint.c1, GlassPalette.Gold)), -90f, 360f * fill, false,
            Offset(center.x - r, center.y - r), Size(r * 2, r * 2), alpha = fade, style = Stroke(7.dp.toPx(), cap = StrokeCap.Round))
        if (done > 0f) {
            val p = Path().apply { moveTo(center.x - r * .38f, center.y); lineTo(center.x - r * .08f, center.y + r * .3f); lineTo(center.x + r * .42f, center.y - r * .3f) }
            drawPath(p, GlassPalette.Gold.copy(alpha = done * fade), style = Stroke(6.dp.toPx(), cap = StrokeCap.Round))
        }
    }
    Icon(Icons.Outlined.Download, null, tint = tint.c1,
        modifier = Modifier.offset(y = 38.dp).size(42.dp).graphicsLayer { translationY = (drop - 1f) * 60.dp.toPx(); alpha = drop * (1f - done) })
}

/** 2 · Ein Glasfeld verwandelt sich: Filmstreifen ↔ Schallwellen, Qualitäts-Chips tauschen. */
@Composable
private fun SceneMorph(t: Float, tint: GlassTint) {
    val m = (sin(t * TAU - PI.toFloat() / 2) + 1f) / 2f // 0 Video … 1 Audio
    Canvas(Modifier.size(200.dp)) {
        val w = size.width; val h = size.height
        val box = Size(w * .78f, h * .52f)
        val tl = Offset((w - box.width) / 2, (h - box.height) / 2)
        drawRoundRect(Brush.linearGradient(listOf(tint.c1, GlassTint.Violet.c2), tl, tl + Offset(box.width, box.height)), tl, box, CornerRadius(26.dp.toPx()))
        drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = .3f), Color.Transparent), tl.y, tl.y + box.height / 2), tl, box, CornerRadius(26.dp.toPx()))
        // Filmlöcher (Video)
        val a = 1f - m
        for (k in 0 until 6) {
            val x = tl.x + box.width * (.1f + k * .16f)
            drawRoundRect(Color.White.copy(alpha = .8f * a), Offset(x, tl.y + 10.dp.toPx()), Size(10.dp.toPx(), 7.dp.toPx()), CornerRadius(3f))
            drawRoundRect(Color.White.copy(alpha = .8f * a), Offset(x, tl.y + box.height - 17.dp.toPx()), Size(10.dp.toPx(), 7.dp.toPx()), CornerRadius(3f))
        }
        // Play-Dreieck (Video)
        val cx = w / 2; val cy = h / 2
        val tri = Path().apply { moveTo(cx - 12.dp.toPx(), cy - 16.dp.toPx()); lineTo(cx + 18.dp.toPx(), cy); lineTo(cx - 12.dp.toPx(), cy + 16.dp.toPx()); close() }
        drawPath(tri, Color.White.copy(alpha = a))
        // Schallwellen (Audio)
        for (k in 0 until 9) {
            val ph = sin((t * 3f + k * .13f) * TAU)
            val bh = box.height * (.18f + .26f * abs(ph)) * m
            val x = cx + (k - 4) * 13.dp.toPx()
            drawLine(Color.White.copy(alpha = m), Offset(x, cy - bh / 2), Offset(x, cy + bh / 2), 6.dp.toPx(), StrokeCap.Round)
        }
    }
    val labels = listOf("MP4 · 1080p" to "MP3 · 320k")
    QualityChip(labels[0].first, tint, 1f - m, (-70).dp)
    QualityChip(labels[0].second, GlassTint.Gold, m, 70.dp)
}

@Composable
private fun QualityChip(text: String, tint: GlassTint, a: Float, y: Dp) {
    val c = LocalGlassColors.current
    Text(text, color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
        modifier = Modifier.offset(y = y).graphicsLayer { alpha = .25f + .75f * a; scaleX = .9f + .1f * a; scaleY = .9f + .1f * a }
            .clip(RoundedCornerShape(50)).background(Brush.linearGradient(listOf(c.glassStrong, c.glass)))
            .border(1.dp, tint.c1.copy(alpha = .6f * a + .1f), RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 5.dp))
}

/** 3 · Teilen: drei App-Punkte senden Lichtbögen zur Mitte, dort pulsiert NJ. */
@Composable
private fun SceneShare(t: Float, tint: GlassTint) {
    val apps = listOf(Color(0xFFFF4D4D), Color(0xFF1877F2), Color(0xFF25D366))
    Canvas(Modifier.size(230.dp)) {
        val r = size.minDimension * .4f
        apps.forEachIndexed { i, col ->
            val a = -PI.toFloat() / 2 + i * TAU / 3
            val p = Offset(center.x + cos(a) * r, center.y + sin(a) * r)
            drawCircle(col.copy(alpha = .9f), 17.dp.toPx(), p)
            drawCircle(Color.White.copy(alpha = .5f), 17.dp.toPx(), p, style = Stroke(1.5.dp.toPx()))
            // Lichtpunkt wandert auf geschwungener Bahn zur Mitte
            val k = ((t + i / 3f) % 1f)
            val ctrl = Offset(center.x + cos(a + .9f) * r * .8f, center.y + sin(a + .9f) * r * .8f)
            val bx = (1 - k) * (1 - k) * p.x + 2 * (1 - k) * k * ctrl.x + k * k * center.x
            val by = (1 - k) * (1 - k) * p.y + 2 * (1 - k) * k * ctrl.y + k * k * center.y
            val path = Path().apply { moveTo(p.x, p.y); quadraticBezierTo(ctrl.x, ctrl.y, center.x, center.y) }
            drawPath(path, col.copy(alpha = .25f), style = Stroke(2.dp.toPx()))
            drawCircle(Brush.radialGradient(listOf(Color.White, col.copy(alpha = 0f)), Offset(bx, by), 9.dp.toPx()), 9.dp.toPx(), Offset(bx, by))
        }
        // Wellen um die Mitte
        for (w in 0 until 2) {
            val f = (t * 2 + w * .5f) % 1f
            drawCircle(tint.c1.copy(alpha = (1 - f) * .5f), 34.dp.toPx() + f * 40.dp.toPx(), center, style = Stroke(2.dp.toPx()))
        }
    }
    GlassBadge(Icons.Outlined.Share, tint, 66.dp, Modifier.graphicsLayer { val s = 1f + .06f * sin(t * TAU * 2); scaleX = s; scaleY = s })
}

/** 4 · Status: ein Fächer aus Karten blättert auf, die vorderste wird „gespeichert“. */
@Composable
private fun SceneStack(t: Float, tint: GlassTint, chips: List<String>) {
    val cols = listOf(Color(0xFF25D366), Color(0xFFE1306C), Color(0xFF1877F2))
    val open = seg(t, 0f, .35f) * (1f - seg(t, .85f, 1f))
    val save = seg(t, .45f, .65f)
    cols.forEachIndexed { i, col ->
        val ang = (i - 1) * 16f * open
        val dx = (i - 1) * 34f * open
        Box(
            Modifier.offset(x = dx.dp, y = (abs(i - 1) * 8f * open).dp).graphicsLayer { rotationZ = ang }
                .size(92.dp, 150.dp).shadow(12.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp))
                .background(Brush.verticalGradient(listOf(col, col.copy(alpha = .7f), Color(0xFF0B1526)))),
        ) {
            Canvas(Modifier.size(92.dp, 150.dp)) {
                drawRoundRect(Color.White.copy(alpha = .8f), Offset(10.dp.toPx(), 8.dp.toPx()), Size(size.width - 20.dp.toPx(), 3.dp.toPx()), CornerRadius(4f))
                drawCircle(Color.White.copy(alpha = .9f), 9.dp.toPx(), Offset(20.dp.toPx(), 26.dp.toPx()))
            }
            if (i == 1)
                Text(chips.getOrElse(0) { "" }, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.align(Alignment.BottomCenter).offset(y = (-10).dp))
        }
    }
    // Speichern-Haken springt aus der mittleren Karte
    Box(Modifier.offset(x = 46.dp, y = (-62).dp).graphicsLayer { alpha = save; scaleX = .5f + .5f * save; scaleY = .5f + .5f * save }) {
        GlassBadge(Icons.Outlined.Download, GlassTint.Gold, 44.dp)
    }
}

/**
 * 4.25.0 „الحركة الحية“: kleines Vorschaubild wächst mit Farbschein zum Player (▶), Fortschritt rollt,
 * dann gleitet es zurück an seinen Platz.
 */
@Composable
private fun SceneGrow(t: Float) {
    val grow = seg(t, .12f, .42f) * (1f - seg(t, .78f, .95f))
    val play = seg(t, .42f, .55f) * (1f - seg(t, .72f, .8f))
    val glowC = Color(0xFFE86A5C)
    val w = 70f + 150f * grow
    val h = w * 9f / 16f
    // Farbschein in der Leitfarbe des Bilds
    Box(
        Modifier.size((w + 60).dp, (h + 50).dp).graphicsLayer { alpha = .25f + .55f * grow }
            .background(Brush.radialGradient(listOf(glowC.copy(alpha = .55f), Color.Transparent)))
    )
    Box(
        Modifier.offset(x = (-50f * (1f - grow)).dp, y = (30f * (1f - grow)).dp).size(w.dp, h.dp)
            .shadow((6 + 12 * grow).dp, RoundedCornerShape((10 + 8 * grow).dp)).clip(RoundedCornerShape((10 + 8 * grow).dp))
            .background(Brush.linearGradient(listOf(Color(0xFFF7A35C), glowC, Color(0xFF6A2C70)))),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(w.dp, h.dp)) {
            // Berge + Sonne als „Vorschaubild“
            drawCircle(Color(0xFFFFE6A3), size.height * .12f, Offset(size.width * .74f, size.height * .3f))
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, size.height); lineTo(size.width * .35f, size.height * .45f); lineTo(size.width * .55f, size.height * .7f)
                lineTo(size.width * .75f, size.height * .5f); lineTo(size.width, size.height); close()
            }
            drawPath(path, Color(0xFF2B1B3D).copy(alpha = .8f))
            // Fortschritt unten
            drawRect(Color.White.copy(alpha = .3f * grow), Offset(0f, size.height - 4.dp.toPx()), Size(size.width, 4.dp.toPx()))
            drawRect(Color(0xFFF2C66D).copy(alpha = grow), Offset(0f, size.height - 4.dp.toPx()), Size(size.width * seg(t, .45f, .75f), 4.dp.toPx()))
        }
        Box(
            Modifier.graphicsLayer { alpha = play; scaleX = .6f + .4f * play; scaleY = .6f + .4f * play }
                .size(42.dp).clip(RoundedCornerShape(21.dp)).background(Color.Black.copy(alpha = .45f)),
            contentAlignment = Alignment.Center,
        ) { Text("▶", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black) }
    }
}

/**
 * 4.26.0 „وضع السينما“: dunkle Leinwand, Licht in den Farben des Bildes wechselt (Sonnenuntergang → Meer),
 * dann gleitet der Finger über die Zeitleiste und das Vorschaubild erscheint darüber.
 */
@Composable
private fun SceneCinema(t: Float) {
    val sea = seg(t, .25f, .45f) * (1f - seg(t, .85f, 1f))
    val warm = listOf(Color(0xFFF7A35C), Color(0xFFE86A5C), Color(0xFF8E3A8A))
    val cool = listOf(Color(0xFF3FB6E8), Color(0xFF2BB3A9), Color(0xFF3D5BD9))
    val cols = warm.indices.map { androidx.compose.ui.graphics.lerp(warm[it], cool[it], sea) }
    val scrub = seg(t, .5f, .62f) * (1f - seg(t, .9f, .97f))
    val pos = .3f + .4f * seg(t, .55f, .85f)
    Box(Modifier.size(230.dp, 200.dp).clip(RoundedCornerShape(26.dp)).background(Color(0xFF05070C)), contentAlignment = Alignment.TopCenter) {
        Canvas(Modifier.fillMaxSize()) {
            fun light(c: Color, x: Float, y: Float, r: Float) =
                drawCircle(Brush.radialGradient(listOf(c.copy(alpha = .6f), Color.Transparent), Offset(x, y), r), r, Offset(x, y))
            light(cols[1], size.width * .5f, size.height * .32f, size.width * .75f)
            light(cols[0], 0f, size.height * .25f, size.width * .55f)
            light(cols[2], size.width, size.height * .25f, size.width * .55f)
        }
        // Bild
        Box(
            Modifier.padding(top = 26.dp).size(180.dp, 101.dp).shadow(18.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(cols)),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(Color(0xFFFFE6A3).copy(alpha = 1f - sea * .6f), size.height * .13f, Offset(size.width * .72f, size.height * .32f))
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(0f, size.height); lineTo(size.width * .3f, size.height * .55f); lineTo(size.width * .5f, size.height * .75f)
                    lineTo(size.width * .72f, size.height * .5f); lineTo(size.width, size.height); close()
                }
                drawPath(path, Color(0xFF14102A).copy(alpha = .75f))
            }
        }
        // Zeitleiste + Vorschau
        Canvas(Modifier.padding(top = 172.dp).size(180.dp, 6.dp)) {
            drawRoundRect(Color.White.copy(alpha = .25f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
            drawRoundRect(GlassPalette.Gold, size = Size(size.width * pos, size.height), cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
            drawCircle(Color.White, 6.dp.toPx() * (1f + .3f * scrub), Offset(size.width * pos, size.height / 2))
        }
        Box(
            Modifier.offset(x = ((pos - .5f) * 180f).dp, y = 128.dp)
                .graphicsLayer { alpha = scrub; scaleX = .7f + .3f * scrub; scaleY = .7f + .3f * scrub; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.5f, 1f) }
                .size(64.dp, 36.dp).clip(RoundedCornerShape(8.dp)).background(Brush.linearGradient(cols.reversed()))
                .border(1.5.dp, GlassPalette.Gold, RoundedCornerShape(8.dp)),
        )
    }
}

/** 5 · Musik: drehende Schallplatte, Tonarm senkt sich, Noten steigen auf. */
@Composable
private fun SceneVinyl(t: Float, tint: GlassTint) {
    Canvas(Modifier.size(200.dp).graphicsLayer { rotationZ = t * 360f * 2 }) {
        val r = size.minDimension / 2f * .86f
        drawCircle(Brush.radialGradient(listOf(Color(0xFF2A2F45), Color(0xFF0E1222)), center, r), r)
        for (k in 1..6) drawCircle(Color.White.copy(alpha = .06f), r * (.35f + k * .1f), style = Stroke(1.dp.toPx()))
        rotate(35f) { drawArc(Color.White.copy(alpha = .16f), -30f, 50f, false, Offset(center.x - r * .9f, center.y - r * .9f), Size(r * 1.8f, r * 1.8f), style = Stroke(5.dp.toPx())) }
        drawCircle(Brush.linearGradient(listOf(tint.c1, tint.c2)), r * .3f)
        drawCircle(Color(0xFF0E1222), r * .05f)
    }
    // Tonarm
    Canvas(Modifier.size(220.dp)) {
        val piv = Offset(size.width * .88f, size.height * .12f)
        // Arm senkt sich von außen auf die Platte (Winkel nach links unten)
        val ang = (100f + 22f * seg(t, 0f, .15f)) * PI.toFloat() / 180f
        val end = Offset(piv.x + cos(ang) * size.width * .5f, piv.y + sin(ang) * size.width * .5f)
        drawLine(Color(0xFFD9DEE8), piv, end, 4.dp.toPx(), StrokeCap.Round)
        drawCircle(GlassPalette.Gold, 8.dp.toPx(), piv)
    }
    // Noten steigen
    for (k in 0 until 3) {
        val f = (t * 1.5f + k / 3f) % 1f
        Icon(Icons.Outlined.MusicNote, null, tint = if (k == 1) GlassPalette.Gold else tint.c1,
            modifier = Modifier.offset(x = (-70 + k * 50).dp, y = (60 - f * 140).dp).size((22 + k * 4).dp)
                .graphicsLayer { alpha = sin(f * PI.toFloat()); rotationZ = (k - 1) * 15f })
    }
}

/** 6 · Werkzeuge: Filmstreifen läuft, Schere schneidet, ein Abschnitt hebt sich als Clip heraus. */
@Composable
private fun SceneCut(t: Float, tint: GlassTint) {
    val cut = seg(t, .3f, .45f)
    val lift = seg(t, .45f, .7f) * (1f - seg(t, .9f, 1f))
    Canvas(Modifier.size(240.dp, 120.dp)) {
        val h = size.height * .55f
        val y = (size.height - h) / 2
        val shift = (t * 60.dp.toPx()) % (30.dp.toPx())
        drawRoundRect(Color(0xFF1C2238), Offset(0f, y), Size(size.width, h), CornerRadius(10f))
        var x = -shift
        while (x < size.width) {
            drawRoundRect(Color.White.copy(alpha = .55f), Offset(x + 6.dp.toPx(), y + 5.dp.toPx()), Size(12.dp.toPx(), 6.dp.toPx()), CornerRadius(3f))
            drawRoundRect(Color.White.copy(alpha = .55f), Offset(x + 6.dp.toPx(), y + h - 11.dp.toPx()), Size(12.dp.toPx(), 6.dp.toPx()), CornerRadius(3f))
            x += 30.dp.toPx()
        }
        // Schnittlinien
        val cx1 = size.width * .35f; val cx2 = size.width * .65f
        drawLine(GlassPalette.Gold.copy(alpha = cut), Offset(cx1, y - 8.dp.toPx()), Offset(cx1, y + h + 8.dp.toPx()), 2.dp.toPx())
        drawLine(GlassPalette.Gold.copy(alpha = cut), Offset(cx2, y - 8.dp.toPx()), Offset(cx2, y + h + 8.dp.toPx()), 2.dp.toPx())
    }
    // herausgehobener Clip
    Box(
        Modifier.graphicsLayer { translationY = -lift * 70.dp.toPx(); rotationZ = -6f * lift; alpha = cut; val s = 1f + .12f * lift; scaleX = s; scaleY = s }
            .size(72.dp, 66.dp).shadow((12 * lift).dp, RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp))
            .background(Brush.linearGradient(listOf(tint.c1, tint.c2))),
        contentAlignment = Alignment.Center,
    ) { Text("GIF", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold) }
    Text("✂️", fontSize = 30.sp, modifier = Modifier.graphicsLayer {
        translationX = (-90f + 180f * seg(t, .15f, .5f)).dp.toPx(); translationY = (-46).dp.toPx(); rotationZ = 90f + 12f * sin(t * TAU * 6)
    })
}

/** 7 · Himmel: Sonne wandert im Bogen, Wolken ziehen, kurzer Regen, Temperatur zählt. */
@Composable
private fun SceneSky(t: Float) {
    val c = LocalGlassColors.current
    Canvas(Modifier.size(230.dp, 200.dp)) {
        val arcR = size.width * .42f
        val base = Offset(size.width / 2, size.height * .78f)
        drawArc(Color.White.copy(alpha = if (c.isDark) .15f else .5f), 180f, 180f, false, Offset(base.x - arcR, base.y - arcR), Size(arcR * 2, arcR * 2),
            style = Stroke(1.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 10f))))
        val a = PI.toFloat() * (1f - t)
        val sun = Offset(base.x + cos(a) * arcR, base.y - sin(a) * arcR)
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE08A).copy(alpha = .8f), Color.Transparent), sun, 46.dp.toPx()), 46.dp.toPx(), sun)
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF4C2), Color(0xFFF5B83D)), sun, 18.dp.toPx()), 18.dp.toPx(), sun)
        fun cloud(x: Float, y: Float, s: Float, al: Float) {
            drawCircle(Color.White.copy(alpha = al), 16.dp.toPx() * s, Offset(x, y))
            drawCircle(Color.White.copy(alpha = al), 22.dp.toPx() * s, Offset(x + 20.dp.toPx() * s, y - 8.dp.toPx() * s))
            drawCircle(Color.White.copy(alpha = al), 15.dp.toPx() * s, Offset(x + 42.dp.toPx() * s, y))
            drawRoundRect(Color.White.copy(alpha = al), Offset(x, y - 2.dp.toPx() * s), Size(42.dp.toPx() * s, 16.dp.toPx() * s), CornerRadius(8f))
        }
        val cx = ((t * 1.0f) % 1f) * (size.width + 120.dp.toPx()) - 80.dp.toPx()
        cloud(cx, size.height * .3f, 1f, .92f)
        cloud(((t + .5f) % 1f) * (size.width + 120.dp.toPx()) - 80.dp.toPx(), size.height * .52f, .7f, .7f)
        // Regen unter der ersten Wolke (Mitte der Schleife)
        val rain = seg(t, .35f, .45f) * (1f - seg(t, .65f, .75f))
        for (k in 0 until 6) {
            val ry = (t * 8f + k * .17f) % 1f
            val x = cx + (6 + k * 7).dp.toPx()
            val y = size.height * .36f + ry * 60.dp.toPx()
            drawLine(Color(0xFF7FB8FF).copy(alpha = rain * (1f - ry)), Offset(x, y), Offset(x - 3.dp.toPx(), y + 9.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
        }
    }
    val temp = (4 + 8 * sin(t * PI.toFloat())).toInt()
    Text("$temp°", color = c.ink, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.offset(y = 82.dp))
}

/** Ende: Symbol mit Konfetti-Ausbruch in Gold und Seitenfarben. */
@Composable
private fun SceneConfetti(t: Float, icon: ImageVector, tint: GlassTint, s: Dp) {
    val cols = listOf(GlassPalette.Gold, tint.c1, Color(0xFF7FB8FF), Color(0xFFF58BB0), Color(0xFF6EE7B7))
    Canvas(Modifier.size(240.dp)) {
        for (k in 0 until 26) {
            val ang = k * TAU / 26 + k * .37f
            val f = (t + (k % 5) * .07f) % 1f
            val d = 30.dp.toPx() + f * 95.dp.toPx()
            val p = Offset(center.x + cos(ang) * d, center.y + sin(ang) * d + f * f * 30.dp.toPx())
            rotate(f * 540f + k * 20f, p) {
                drawRoundRect(cols[k % cols.size].copy(alpha = 1f - f), Offset(p.x - 4.dp.toPx(), p.y - 2.dp.toPx()), Size(8.dp.toPx(), 4.dp.toPx()), CornerRadius(2f))
            }
        }
    }
    GlassBadge(icon, tint, s * .9f, Modifier.graphicsLayer { val k = 1f + .08f * (1f - seg(t, 0f, .15f)); scaleX = k; scaleY = k })
}

/** Neu in Version: Geschenk öffnet sich, Lichtstrahlen und Funken steigen auf. */
@Composable
private fun SceneGift(t: Float, icon: ImageVector, tint: GlassTint, s: Dp) {
    val open = seg(t, .1f, .35f) * (1f - seg(t, .9f, 1f))
    Canvas(Modifier.size(240.dp)) {
        rotate(t * 40f) {
            for (k in 0 until 12) {
                val a = k * TAU / 12
                val r1 = 50.dp.toPx(); val r2 = (80 + 30 * open).dp.toPx()
                drawLine(GlassPalette.Gold.copy(alpha = .35f * open), Offset(center.x + cos(a) * r1, center.y + sin(a) * r1),
                    Offset(center.x + cos(a) * r2, center.y + sin(a) * r2), (if (k % 2 == 0) 3f else 1.5f).dp.toPx(), StrokeCap.Round)
            }
        }
        for (k in 0 until 10) {
            val f = (t * 1.3f + k * .1f) % 1f
            val x = center.x + sin(k * 2.1f + f * 4f) * 60.dp.toPx()
            val y = center.y + 40.dp.toPx() - f * 140.dp.toPx()
            drawCircle(Color.White.copy(alpha = open * (1f - f)), (1.5f + k % 3).dp.toPx(), Offset(x, y))
        }
    }
    GlassBadge(icon, tint, s, Modifier.graphicsLayer { translationY = -open * 10.dp.toPx(); rotationZ = -4f * open; val k = .92f + .1f * open; scaleX = k; scaleY = k })
}
