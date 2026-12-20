package com.junkfood.seal.ui.page.nj

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.junkfood.seal.R
import com.junkfood.seal.util.FileUtil.getFileProvider
import java.io.File

/**
 * 4.16.0 – „Kalimat Nawras als Bild teilen“ (Entwurf „أ · ليلي ذهبي“ vom Nutzer):
 * 1080×1920 (Status/Story), Nachtblau mit Goldrahmen, Foto (Kopf + Schultern, ohne Medaillenring/Flagge,
 * `nj_share_face.webp`) mit Lichtschein, Wort, goldene Linie, Unterschrift, „NJ Video“.
 */
object NjNoteCard {
    const val W = 1080
    const val H = 1920
    private val GOLD = 0xFFF2C66D.toInt()
    private val GOLD_LIGHT = 0xFFF8DC98.toInt()

    private fun font(context: Context, bold: Boolean): Typeface {
        val base = runCatching { ResourcesCompat.getFont(context, R.font.cairo) }.getOrNull() ?: Typeface.DEFAULT
        return Typeface.create(base, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun layout(text: CharSequence, paint: TextPaint, width: Int, spacing: Float): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, spacing)
            .setIncludePad(false)
            .build()

    fun render(context: Context, message: String, signature: String): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Hintergrund: Nachtblau mit Licht von oben
        p.shader = RadialGradient(W / 2f, 0f, H * 0.75f, intArrayOf(0xFF22457A.toInt(), 0xFF13284A.toInt(), 0xFF0B1526.toInt()), floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, W.toFloat(), H.toFloat(), p)
        p.shader = null

        // feiner Goldrahmen
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3f
        p.shader = LinearGradient(0f, 0f, W.toFloat(), H.toFloat(), intArrayOf(GOLD, 0x33F2C66D, GOLD), null, Shader.TileMode.CLAMP)
        cv.drawRoundRect(RectF(44f, 44f, W - 44f, H - 44f), 54f, 54f, p)
        p.shader = null
        p.style = Paint.Style.FILL

        // Foto mit Lichtschein und Goldring
        val cx = W / 2f
        val cy = 500f
        val r = 225f
        p.shader = RadialGradient(cx, cy, r * 1.9f, intArrayOf(0x73F2C66D, 0x00F2C66D), null, Shader.TileMode.CLAMP)
        cv.drawCircle(cx, cy, r * 1.9f, p)
        p.shader = null
        runCatching {
            val face = BitmapFactory.decodeResource(context.resources, R.drawable.nj_share_face)
            val m = android.graphics.Matrix().apply {
                val s = 2 * r / minOf(face.width, face.height)
                setScale(s, s)
                postTranslate(cx - face.width * s / 2, cy - face.height * s / 2)
            }
            p.shader = BitmapShader(face, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(m) }
            p.isFilterBitmap = true
            cv.drawCircle(cx, cy, r, p)
            p.shader = null
        }
        p.style = Paint.Style.STROKE
        p.strokeWidth = 9f
        p.shader = LinearGradient(cx - r, cy - r, cx + r, cy + r, intArrayOf(GOLD_LIGHT, GOLD, 0xFFC8922E.toInt()), null, Shader.TileMode.CLAMP)
        cv.drawCircle(cx, cy, r + 4f, p)
        p.shader = null
        p.style = Paint.Style.FILL

        // Text-Block (Anführungszeichen, Wort, Linie, Unterschrift) – senkrecht zwischen Foto und Fuß zentriert
        val quote = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD; textSize = 150f; typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD); textAlign = Paint.Align.CENTER }
        val body = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); typeface = font(context, true) }
        val textWidth = W - 2 * 120
        var size = 72f
        var msg: StaticLayout
        do {
            body.textSize = size
            msg = layout(message, body, textWidth, 1.12f)
            size -= 4f
        } while (msg.height > 640 && size > 38f)
        val sign = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD; textSize = 54f; typeface = font(context, true); textAlign = Paint.Align.CENTER }

        val quoteH = 120f
        val gap1 = 34f
        val gap2 = 64f
        val lineToSign = 80f
        val blockH = quoteH + gap1 + msg.height + gap2 + lineToSign + 20f
        val top = cy + r + 70f
        val bottom = H - 190f
        var y = top + maxOf(0f, (bottom - top - blockH) / 2f)

        cv.drawText("❝", cx, y + quoteH, quote)
        y += quoteH + gap1
        cv.save()
        cv.translate(120f, y)
        msg.draw(cv)
        cv.restore()
        y += msg.height + gap2
        p.shader = LinearGradient(cx - 90f, 0f, cx + 90f, 0f, intArrayOf(0x00F2C66D, GOLD, 0x00F2C66D), null, Shader.TileMode.CLAMP)
        cv.drawRect(cx - 90f, y - 2f, cx + 90f, y + 2f, p)
        p.shader = null
        y += lineToSign
        cv.drawText(signature, cx, y, sign)

        // Fuß
        val foot = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x8CFFFFFF.toInt(); textSize = 34f; typeface = font(context, false); textAlign = Paint.Align.CENTER; letterSpacing = .08f }
        cv.drawText("NJ Video", cx, H - 110f, foot)
        return bmp
    }

    /** Bild erzeugen und über das Teilen-Menü (WhatsApp-Status, Instagram …) teilen. */
    suspend fun share(context: Context, message: String, signature: String) {
        val uri = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val bmp = render(context, message, signature)
                val dir = File(context.cacheDir, "share").apply { mkdirs() }
                val file = File(dir, "nj_word.png")
                file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                FileProvider.getUriForFile(context, context.getFileProvider(), file)
            }.getOrNull()
        }
        runCatching {
            uri ?: error("no image")
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(send, context.getString(R.string.nj_note_share)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { com.junkfood.seal.util.ToastUtil.makeToast(context.getString(R.string.nj_note_share_failed)) }
    }
}
