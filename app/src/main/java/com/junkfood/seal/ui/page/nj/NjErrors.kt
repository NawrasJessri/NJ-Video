package com.junkfood.seal.ui.page.nj

import com.junkfood.seal.R

/** Übersetzt technische yt-dlp-Fehler in Ursache + nächsten Schritt (3.1.0). */
enum class NjError(val reason: Int, val fix: Int, val canUpdateTool: Boolean = false) {
    Network(R.string.nj_err_network, R.string.nj_fix_network),
    Private(R.string.nj_err_private, R.string.nj_fix_private),
    Age(R.string.nj_err_age, R.string.nj_fix_age),
    Bot(R.string.nj_err_bot, R.string.nj_fix_bot, true),
    Removed(R.string.nj_err_removed, R.string.nj_fix_removed),
    Geo(R.string.nj_err_geo, R.string.nj_fix_geo),
    Unsupported(R.string.nj_err_unsupported, R.string.nj_fix_unsupported),
    Telegram(R.string.nj_err_telegram, R.string.nj_fix_telegram),
    Storage(R.string.nj_err_storage, R.string.nj_fix_storage),
    Permission(R.string.nj_err_permission, R.string.nj_fix_permission),
    Outdated(R.string.nj_err_outdated, R.string.nj_fix_outdated, true),
    Unknown(R.string.nj_err_unknown, R.string.nj_fix_unknown, true);

    companion object {
        fun of(t: Throwable?): NjError {
            val m = buildString {
                var e = t
                var depth = 0
                while (e != null && depth < 5) {
                    append(e.javaClass.simpleName).append(' ').append(e.message.orEmpty()).append('\n')
                    e = e.cause
                    depth++
                }
            }.lowercase()
            fun has(vararg k: String) = k.any { m.contains(it) }
            return when {
                has(NjRescue.TG_MARK) -> Telegram
                has("unknownhost", "unable to resolve host", "network is unreachable", "timed out", "timeout",
                    "connection reset", "connection refused", "failed to establish", "no address associated",
                    "temporary failure in name resolution", "getaddrinfo") -> Network
                has("no space left", "enospc", "disk full") -> Storage
                has("permission denied", "eacces", "eperm", "read-only file system") -> Permission
                has("confirm your age", "age-restricted", "age restricted", "inappropriate for some users") -> Age
                has("not a bot", "rate-limit", "rate limit", "too many requests", "http error 429") -> Bot
                has("private video", "video is private", "login required", "log in", "sign in", "requires authentication",
                    "use --cookies", "cookies", "members-only", "join this channel") -> Private
                has("not available in your country", "geo restrict", "geo-restrict", "georestrict", "from your location") -> Geo
                has("unsupported url") -> Unsupported
                has("video unavailable", "has been removed", "no longer available", "does not exist", "http error 404",
                    "account has been terminated", "deleted", "content isn't available", "not found") -> Removed
                has("http error 403", "requested format is not available", "nsig", "signature", "unable to extract",
                    "unable to download webpage", "please report this issue", "extractor") -> Outdated
                else -> Unknown
            }
        }
    }
}
