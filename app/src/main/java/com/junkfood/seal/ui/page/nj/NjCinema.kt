package com.junkfood.seal.ui.page.nj

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.ui.glass.GlassPalette
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * 4.26.0: Einzelbilder aus der lokalen Videodatei (für Kinomodus-Farben und die Vorschau auf der Zeitleiste).
 * Ein Retriever je Video, Zugriffe nacheinander; Fehler ergeben einfach null.
 */
class NjFrameGrab(private val context: Context, private val path: String) {
    private val lock = Mutex()
    private var mmr: MediaMetadataRetriever? = null
    private var failed = false

    private fun open(): MediaMetadataRetriever? {
        if (failed) return null
        mmr?.let { return it }
        return runCatching {
            MediaMetadataRetriever().apply {
                if (path.startsWith("content://")) setDataSource(context, Uri.parse(path)) else setDataSource(File(path).absolutePath)
            }
        }.onFailure { failed = true }.getOrNull()?.also { mmr = it }
    }

    suspend fun frame(ms: Long, w: Int, h: Int, exact: Boolean = false): Bitmap? = withContext(Dispatchers.IO) {
        lock.withLock {
            val r = open() ?: return@withLock null
            val opt = if (exact) MediaMetadataRetriever.OPTION_CLOSEST else MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            runCatching {
                if (Build.VERSION.SDK_INT >= 27) r.getScaledFrameAtTime(ms * 1000, opt, w, h)
                else r.getFrameAtTime(ms * 1000, opt)?.let { Bitmap.createScaledBitmap(it, w, h, true) }
            }.getOrNull()
        }
    }

    fun release() {
        runCatching { mmr?.release() }
        mmr = null
    }
}

/** 4.26.0 (Entwurf أ): drei Lichtfarben (links, Mitte, rechts) aus einem Bild, leuchtend gemacht. */
object NjCinema {
    fun colors(bmp: Bitmap?): List<Color>? {
        bmp ?: return null
        val s = runCatching { Bitmap.createScaledBitmap(bmp, 18, 10, true) }.getOrNull() ?: return null
        val thirds = (0 until 3).map { part ->
            var r = 0L; var g = 0L; var b = 0L; var n = 0
            for (x in part * 6 until part * 6 + 6) for (y in 0 until 10) {
                val p = s.getPixel(x, y)
                r += (p shr 16) and 0xFF; g += (p shr 8) and 0xFF; b += p and 0xFF; n++
            }
            vivid((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
        }
        if (s != bmp) s.recycle()
        return thirds
    }

    internal fun vivid(r: Int, g: Int, b: Int): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.RGBToHSV(r, g, b, hsv)
        if (hsv[1] < .12f) return GlassPalette.Gold.copy(alpha = 1f).let { lerpGray(it, hsv[2]) }
        hsv[1] = (hsv[1] * 1.25f).coerceIn(.45f, .95f)
        hsv[2] = hsv[2].coerceIn(.55f, .95f)
        return Color(android.graphics.Color.HSVToColor(hsv))
    }

    // Graue Szenen: warmes, gedämpftes Gold statt kaltem Grau
    private fun lerpGray(c: Color, v: Float) = androidx.compose.ui.graphics.lerp(Color(0xFF6B6F7A), c, (.35f + v * .4f))
}

/** Dunkler Kinohintergrund mit weichem Licht in den Farben des laufenden Bildes. */
@Composable
fun NjCinemaBackdrop(colors: List<Color>?, glow: Float, modifier: Modifier = Modifier) {
    val base = colors ?: listOf(GlassPalette.Gold, GlassPalette.Gold, GlassPalette.Teal)
    val c0 by animateColorAsState(base[0], tween(1800), label = "c0")
    val c1 by animateColorAsState(base[1], tween(1800), label = "c1")
    val c2 by animateColorAsState(base[2], tween(1800), label = "c2")
    Canvas(modifier.fillMaxSize().background(Color(0xFF05070C))) {
        if (glow <= 0f) return@Canvas
        val w = size.width
        val h = size.height
        fun light(c: Color, x: Float, y: Float, r: Float, a: Float) =
            drawCircle(Brush.radialGradient(listOf(c.copy(alpha = a * glow), Color.Transparent), Offset(x, y), r), r, Offset(x, y))
        light(c1, w * .5f, h * .2f, w * 1.05f, .55f)
        light(c0, w * .05f, h * .14f, w * .8f, .5f)
        light(c2, w * .95f, h * .14f, w * .8f, .5f)
        // sanfter Ausklang nach unten
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF05070C).copy(alpha = .85f)), h * .35f, h))
    }
}

/** 4.26.0 (Entwurf ج): Bild der Stelle über dem Finger beim Ziehen der Zeitleiste. */
@Composable
fun NjSeekPreview(frame: ImageBitmap?, time: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(132.dp, 74.dp)
                .shadow(14.dp, RoundedCornerShape(14.dp))
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF101826))
                .border(2.dp, GlassPalette.Gold, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (frame != null) Image(frame, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Box(
            Modifier.padding(top = 4.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = .62f))
                .padding(horizontal = 8.dp, vertical = 1.dp)
        ) { Text(time, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold) }
        Canvas(Modifier.size(14.dp, 7.dp)) {
            drawPath(Path().apply { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2, size.height); close() }, GlassPalette.Gold)
        }
    }
}
