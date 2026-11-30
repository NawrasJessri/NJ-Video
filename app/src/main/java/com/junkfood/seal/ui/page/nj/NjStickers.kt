package com.junkfood.seal.ui.page.nj

import android.app.Activity
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.UriMatcher
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.junkfood.seal.BuildConfig
import com.junkfood.seal.R
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.updateInt
import java.io.File

/**
 * Eigene Sticker-Pakete für WhatsApp (animiert, 512×512 WebP). WhatsApp verlangt mindestens 3 und höchstens
 * 30 Sticker pro Paket; volle Pakete werden automatisch fortgesetzt („NJ Video 2“ …).
 */
object NjStickers {
    const val MIN = 3
    const val MAX = 30
    private const val VERSION_KEY = "nj_sticker_version"
    val authority = BuildConfig.APPLICATION_ID + ".stickers"

    fun root(context: Context) = File(context.filesDir, "stickers").apply { mkdirs() }

    fun packs(context: Context): List<File> =
        root(context).listFiles { f -> f.isDirectory }.orEmpty().sortedBy { it.name.removePrefix("nj_video_").toIntOrNull() ?: 0 }

    fun stickers(pack: File): List<File> = pack.listFiles { f -> f.extension == "webp" }.orEmpty().sortedBy { it.name }

    /** Paket, in das der nächste Sticker kommt. */
    fun currentPack(context: Context): File {
        val last = packs(context).lastOrNull()
        if (last != null && stickers(last).size < MAX) return last
        val n = (last?.name?.removePrefix("nj_video_")?.toIntOrNull() ?: 0) + 1
        return File(root(context), "nj_video_$n").apply { mkdirs() }
    }

    fun newStickerFile(context: Context): File = File(currentPack(context), "s_${System.currentTimeMillis()}.webp")

    fun onStickerAdded(context: Context, pack: File) {
        VERSION_KEY.updateInt(VERSION_KEY.getInt(0) + 1)
        ensureTray(context, pack)
    }

    fun dataVersion() = VERSION_KEY.getInt(0).toString()

    fun packName(pack: File) = "NJ Video " + pack.name.removePrefix("nj_video_")

    /** Symbol des Pakets: 96×96 PNG aus dem Profilfoto. */
    private fun ensureTray(context: Context, pack: File) {
        val tray = File(pack, "tray.png")
        if (tray.exists()) return
        runCatching {
            val src = BitmapFactory.decodeResource(context.resources, R.drawable.nj_profile)
            val scaled = Bitmap.createScaledBitmap(src, 96, 96, true)
            tray.outputStream().use { scaled.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    fun whatsappPackages(context: Context): List<String> =
        listOf("com.whatsapp", "com.whatsapp.w4b").filter {
            runCatching { context.packageManager.getPackageInfo(it, 0) }.isSuccess
        }

    /** Öffnet WhatsApp mit der Frage „Zu WhatsApp hinzufügen?“. */
    fun addToWhatsApp(activity: Activity, pack: File): Boolean {
        val intent =
            Intent("com.whatsapp.intent.action.ENABLE_STICKER_PACK").apply {
                putExtra("sticker_pack_id", pack.name)
                putExtra("sticker_pack_authority", authority)
                putExtra("sticker_pack_name", packName(pack))
            }
        val pkgs = whatsappPackages(activity)
        if (pkgs.size == 1) intent.setPackage(pkgs.first())
        return runCatching {
                @Suppress("DEPRECATION")
                activity.startActivityForResult(
                    if (pkgs.size > 1) Intent.createChooser(intent, packName(pack)) else intent,
                    4711,
                )
            }
            .isSuccess
    }
}

/** ContentProvider nach der Vorgabe von WhatsApp (Lesen nur mit der WhatsApp-Berechtigung). */
class NjStickerProvider : ContentProvider() {
    private val matcher = UriMatcher(UriMatcher.NO_MATCH)

    override fun onCreate(): Boolean {
        val a = NjStickers.authority
        matcher.addURI(a, "metadata", 1)
        matcher.addURI(a, "metadata/*", 2)
        matcher.addURI(a, "stickers/*", 3)
        matcher.addURI(a, "stickers_asset/*/*", 4)
        return true
    }

    private fun ctx() = requireNotNull(context)

    private fun packRow(c: MatrixCursor, pack: File) {
        c.addRow(
            arrayOf<Any>(
                pack.name,
                NjStickers.packName(pack),
                "Nawras Jessri",
                "tray.png",
                "",
                "",
                "",
                "https://github.com/NawrasJessri/NJ-Video",
                "",
                "",
                NjStickers.dataVersion(),
                0,
                1,
            )
        )
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, sort: String?): Cursor? {
        val cols =
            arrayOf(
                "sticker_pack_identifier",
                "sticker_pack_name",
                "sticker_pack_publisher",
                "sticker_pack_icon",
                "android_play_store_link",
                "ios_app_download_link",
                "sticker_pack_publisher_email",
                "sticker_pack_publisher_website",
                "sticker_pack_privacy_policy_website",
                "sticker_pack_license_agreement_website",
                "image_data_version",
                "whatsapp_will_not_cache_stickers",
                "animated_sticker_pack",
            )
        return when (matcher.match(uri)) {
            1 -> MatrixCursor(cols).also { c -> NjStickers.packs(ctx()).filter { NjStickers.stickers(it).size >= NjStickers.MIN }.forEach { packRow(c, it) } }
            2 -> MatrixCursor(cols).also { c -> packFor(uri.lastPathSegment)?.let { packRow(c, it) } }
            3 ->
                MatrixCursor(arrayOf("sticker_file_name", "sticker_emoji", "sticker_accessibility_text")).also { c ->
                    packFor(uri.lastPathSegment)?.let { p -> NjStickers.stickers(p).forEach { c.addRow(arrayOf<Any>(it.name, "😀", "NJ Video")) } }
                }
            else -> null
        }?.apply { setNotificationUri(ctx().contentResolver, uri) }
    }

    private fun packFor(id: String?): File? =
        id?.takeIf { it.matches(Regex("[A-Za-z0-9_]+")) }?.let { File(NjStickers.root(ctx()), it) }?.takeIf { it.isDirectory }

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? {
        if (matcher.match(uri) != 4) return null
        val seg = uri.pathSegments
        val pack = packFor(seg.getOrNull(seg.size - 2)) ?: return null
        val name = seg.last().takeIf { it.matches(Regex("[A-Za-z0-9_.]+")) } ?: return null
        val f = File(pack, name).takeIf { it.isFile } ?: return null
        return AssetFileDescriptor(ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY), 0, f.length())
    }

    override fun getType(uri: Uri): String? =
        when (matcher.match(uri)) {
            1 -> "vnd.android.cursor.dir/vnd.${NjStickers.authority}.metadata"
            2 -> "vnd.android.cursor.item/vnd.${NjStickers.authority}.metadata"
            3 -> "vnd.android.cursor.dir/vnd.${NjStickers.authority}.stickers"
            4 -> if (uri.lastPathSegment?.endsWith(".png") == true) "image/png" else "image/webp"
            else -> null
        }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, args: Array<out String>?) = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0
}
