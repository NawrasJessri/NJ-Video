package com.junkfood.seal.ui.page.nj

import android.content.Context
import android.net.Uri
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.util.CELLULAR_DOWNLOAD
import com.junkfood.seal.util.DARK_THEME_VALUE
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.NOTIFICATION
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateString
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateInt
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Sicherung von Verlauf, Favoritenlisten und NJ-Einstellungen als JSON-Datei. */
object NjBackup {
    @Serializable
    data class FavItem(val path: String, val url: String)

    @Serializable
    data class Data(
        val version: Int = 1,
        val history: List<DownloadedVideoInfo> = emptyList(),
        val favorites: Map<String, List<FavItem>> = emptyMap(),
        val bools: Map<String, Boolean> = emptyMap(),
        val ints: Map<String, Int> = emptyMap(),
        // 4.0: Musik-Listen, Hör-Statistik, Liedtexte-Einstellungen
        val playlists: List<NjPlaylist> = emptyList(),
        val plays: Map<String, NjPlay> = emptyMap(),
        val strings: Map<String, String> = emptyMap(),
    )

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }
    private val boolKeys =
        listOf(
            NJ_SUBTITLES, NJ_AUTO_FOLDERS, CELLULAR_DOWNLOAD, NOTIFICATION, NJ_LOCK_BIOMETRIC,
            NJ_CLEAN_AUDIO, NJ_NUMBERING, NJ_AUTO_RESUME, "nj_sub_box", "nj_sub_on",
        )
    private val intKeys = listOf(NJ_LAST_QUALITY, DARK_THEME_VALUE, "nj_music_fade", "nj_sub_size")
    private val stringKeys = listOf("nj_app_lang")

    suspend fun export(context: Context, uri: Uri): Int {
        val history = DatabaseUtil.getDownloadHistoryFlow().first()
        val byId = history.associateBy { it.id }
        val favs =
            NjFavorites.lists.value.mapValues { (_, ids) ->
                ids.mapNotNull { byId[it] }.map { FavItem(it.videoPath, it.videoUrl) }
            }
        val data =
            Data(
                history = history,
                favorites = favs,
                bools = boolKeys.associateWith { it.getBoolean() },
                ints = intKeys.associateWith { it.getInt() } + ("kids_timer" to NjKids.timerMinutes),
                playlists = NjPlaylists.load(),
                plays = NjPlays.all(),
                strings = stringKeys.associateWith { it.getString() },
                version = 2,
            )
        context.contentResolver.openOutputStream(uri, "wt")!!.use {
            it.write(json.encodeToString(data).toByteArray())
        }
        return history.size
    }

    /** @return Anzahl neu übernommener Einträge im Verlauf */
    suspend fun import(context: Context, uri: Uri): Int {
        val text = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
        val data = json.decodeFromString<Data>(text)
        val existing = DatabaseUtil.getDownloadHistoryFlow().first()
        val known = existing.map { it.videoPath }.toSet()
        val fresh = data.history.filter { it.videoPath !in known }.map { it.copy(id = 0) }
        if (fresh.isNotEmpty()) DatabaseUtil.insertInfo(*fresh.toTypedArray())
        // kurz warten, bis die neuen Einträge IDs haben
        var all = existing
        repeat(20) {
            all = DatabaseUtil.getDownloadHistoryFlow().first()
            if (all.size >= existing.size + fresh.size) return@repeat
            kotlinx.coroutines.delay(100)
        }
        val byPath = all.associateBy { it.videoPath }
        data.favorites.forEach { (list, items) ->
            NjFavorites.addList(list)
            items.mapNotNull { byPath[it.path] }.forEach { NjFavorites.setMembership(it.id, list, true) }
        }
        data.bools.forEach { (k, v) -> if (k in boolKeys) k.updateBoolean(v) }
        data.ints.forEach { (k, v) ->
            when (k) {
                "kids_timer" -> NjKids.timerMinutes = v
                DARK_THEME_VALUE -> PreferenceUtil.modifyDarkThemePreference(darkThemeValue = v)
                in intKeys -> k.updateInt(v)
            }
        }
        if (data.playlists.isNotEmpty()) NjPlaylists.merge(data.playlists)
        if (data.plays.isNotEmpty()) NjPlays.merge(data.plays)
        data.strings.forEach { (k, v) -> if (k in stringKeys && k != "nj_app_lang") k.updateString(v) }
        return fresh.size
    }
}
