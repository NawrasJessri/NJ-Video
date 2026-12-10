package com.junkfood.seal.ui.common

object Route {

    const val HOME = "home"
    const val NJ_DOWNLOADS = "nj_downloads"
    const val NJ_FAVORITES = "nj_favorites"
    const val NJ_STATUS = "nj_status"
    const val NJ_LIBRARY = "nj_library"
    const val NJ_VAULT = "nj_vault"
    const val NJ_CLEAN = "nj_clean"
    const val NJ_RECAP = "nj_recap"
    const val NJ_SETTINGS = "nj_settings"
    const val CLASSIC_HOME = "classic_home"
    const val NJ_HISTORY = "nj_history"
    const val NJ_PLAYER = "nj_player"
    const val NJ_STORAGE = "nj_storage"
    const val NJ_ABOUT = "nj_about"
    const val DOWNLOADS = "download_history"
    const val PLAYLIST = "playlist"
    const val SETTINGS = "settings"
    const val FORMAT_SELECTION = "format"
    const val TASK_LIST = "task_list"
    const val TASK_LOG = "task_log"

    const val SETTINGS_PAGE = "settings_page"

    const val APPEARANCE = "appearance"
    const val INTERACTION = "interaction"
    const val GENERAL_DOWNLOAD_PREFERENCES = "general_download_preferences"
    const val ABOUT = "about"
    const val DOWNLOAD_DIRECTORY = "download_directory"
    const val CREDITS = "credits"
    const val LANGUAGES = "languages"
    const val TEMPLATE = "template"
    const val TEMPLATE_EDIT = "template_edit"
    const val DARK_THEME = "dark_theme"
    const val DOWNLOAD_QUEUE = "queue"
    const val DOWNLOAD_FORMAT = "download_format"
    const val NETWORK_PREFERENCES = "network_preferences"
    const val COOKIE_PROFILE = "cookie_profile"
    const val COOKIE_GENERATOR_WEBVIEW = "cookie_webview"
    const val SUBTITLE_PREFERENCES = "subtitle_preferences"
    const val AUTO_UPDATE = "auto_update"
    const val DONATE = "donate"
    const val TROUBLESHOOTING = "troubleshooting"

    const val TASK_HASHCODE = "task_hashcode"
    const val TEMPLATE_ID = "template_id"
}

infix fun String.arg(arg: String) = "$this/{$arg}"

infix fun String.id(id: Int) = "$this/$id"
