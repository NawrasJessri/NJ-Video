package com.junkfood.seal.ui.page.nj

import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.getLong
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.PreferenceUtil.updateLong
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateString
import java.security.MessageDigest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private const val NJ_FAVORITES = "nj_favorites"
private const val NJ_PIN_HASH = "nj_pin_hash"
private const val NJ_PIN_FAILS = "nj_pin_fails"
private const val NJ_PIN_LOCK_UNTIL = "nj_pin_lock_until"
const val NJ_LOCK_ENABLED = "nj_lock_enabled"
const val NJ_LOCK_BIOMETRIC = "nj_lock_biometric"
const val NJ_KIDS_MODE = "nj_kids_mode"

/** Favoritenlisten: Name der Liste → IDs aus dem Download-Verlauf. */
object NjFavorites {
    const val DEFAULT = "★"
    private val json = Json { ignoreUnknownKeys = true }

    private val state = MutableStateFlow(load())
    val lists: StateFlow<Map<String, List<Int>>> = state.asStateFlow()

    private fun load(): Map<String, List<Int>> =
        runCatching {
                json.decodeFromString<Map<String, List<Int>>>(NJ_FAVORITES.getString("{}"))
            }
            .getOrDefault(emptyMap())
            .ifEmpty { mapOf(DEFAULT to emptyList()) }

    private fun save(map: Map<String, List<Int>>) {
        state.value = map
        NJ_FAVORITES.updateString(json.encodeToString(map))
    }

    fun isFavorite(id: Int) = state.value.values.any { id in it }

    fun listsOf(id: Int) = state.value.filterValues { id in it }.keys

    fun setMembership(id: Int, list: String, member: Boolean) {
        val map = state.value.toMutableMap()
        val cur = map[list].orEmpty()
        map[list] = if (member) (cur - id) + id else cur - id
        save(map)
    }

    fun toggleDefault(id: Int) {
        if (isFavorite(id)) listsOf(id).forEach { setMembership(id, it, false) }
        else setMembership(id, DEFAULT, true)
    }

    fun addList(name: String) {
        if (name.isBlank() || state.value.containsKey(name)) return
        save(state.value + (name.trim() to emptyList()))
    }

    fun removeList(name: String) {
        val map = state.value - name
        save(map.ifEmpty { mapOf(DEFAULT to emptyList()) })
    }

    fun removeEverywhere(id: Int) {
        save(state.value.mapValues { it.value - id })
    }
}

/** Sperre per PIN (als SHA-256 gespeichert) und optional Fingerabdruck. */
object NjLock {
    private val unlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = unlocked.asStateFlow()
    private var lastBackground = 0L

    private fun hash(pin: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(("nj-video:" + pin).toByteArray())
            .joinToString("") { "%02x".format(it) }

    fun hasPin() = NJ_PIN_HASH.getString().isNotEmpty()

    fun setPin(pin: String) {
        NJ_PIN_HASH.updateString(hash(pin))
        NJ_PIN_FAILS.updateInt(0)
        NJ_PIN_LOCK_UNTIL.updateLong(0L)
    }

    /** Verbleibende Sperrzeit in Sekunden nach zu vielen Fehlversuchen (0 = frei). */
    fun lockoutSeconds(): Long =
        ((NJ_PIN_LOCK_UNTIL.getLong(0L) - System.currentTimeMillis()).coerceAtLeast(0L) + 999) / 1000

    /**
     * Prüft die PIN. Nach 5 Fehlversuchen wird gesperrt (30 s, danach jeweils doppelt so lange,
     * höchstens 30 min). Die Sperre bleibt auch nach Neustart der App bestehen.
     */
    fun check(pin: String): Boolean {
        if (!hasPin() || lockoutSeconds() > 0) return false
        if (hash(pin) == NJ_PIN_HASH.getString()) {
            NJ_PIN_FAILS.updateInt(0)
            return true
        }
        val fails = NJ_PIN_FAILS.getInt(0) + 1
        NJ_PIN_FAILS.updateInt(fails)
        if (fails >= 5) {
            val seconds = (30L shl (fails - 5).coerceAtMost(6)).coerceAtMost(1800L)
            NJ_PIN_LOCK_UNTIL.updateLong(System.currentTimeMillis() + seconds * 1000)
        }
        return false
    }

    fun lockEnabled() = NJ_LOCK_ENABLED.getBoolean() && hasPin()

    fun setLockEnabled(v: Boolean) = NJ_LOCK_ENABLED.updateBoolean(v)

    fun unlock() {
        unlocked.value = true
    }

    /** Beim Verlassen der App merken; nach 30 Sekunden im Hintergrund wieder sperren. */
    fun onBackground() {
        lastBackground = System.currentTimeMillis()
    }

    fun onForeground() {
        if (lastBackground != 0L && System.currentTimeMillis() - lastBackground > 30_000)
            unlocked.value = false
    }
}

object NjKids {
    private const val TIMER = "nj_kids_timer_min"
    private const val START = "nj_kids_start"
    val enabled = MutableStateFlow(NJ_KIDS_MODE.getBoolean())

    fun set(v: Boolean) {
        NJ_KIDS_MODE.updateBoolean(v)
        if (v) resetTimer()
        enabled.value = v
    }

    /** Erlaubte Minuten im Kindermodus (0 = unbegrenzt). */
    var timerMinutes: Int
        get() = com.junkfood.seal.util.PreferenceUtil.run { TIMER.getInt(0) }
        set(v) = com.junkfood.seal.util.PreferenceUtil.run { TIMER.updateInt(v) }

    /** Startzeit wird gespeichert, damit ein Neustart der App die Zeit nicht zurücksetzt. */
    fun resetTimer() = com.junkfood.seal.util.PreferenceUtil.run { START.updateLong(System.currentTimeMillis()) }

    fun isTimeUp(): Boolean {
        val min = timerMinutes
        if (min <= 0) return false
        val start = com.junkfood.seal.util.PreferenceUtil.run { START.getLong(0L) }
        if (start == 0L) {
            resetTimer()
            return false
        }
        return System.currentTimeMillis() - start > min * 60_000L
    }
}

/** Nutzungsbedingungen: müssen beim ersten Start (und nach neuen Bedingungen) bestätigt werden. */
object NjDisclaimer {
    private const val OLD_KEY = "nj_disclaimer_accepted"
    private const val KEY = "nj_consent_v2"
    private const val DATE = "nj_consent_date"
    val accepted = MutableStateFlow(KEY.getBoolean())

    fun accept() {
        // Auch bei der Erstinstallation erscheint danach einmal „Was ist neu“ als kurze Vorstellung der Funktionen
        OLD_KEY.updateBoolean(true)
        KEY.updateBoolean(true)
        DATE.updateString(
            java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT)
                .format(java.util.Date())
        )
        accepted.value = true
    }

    fun acceptedAt(): String? = DATE.getString().ifEmpty { null }
}

/** „Was ist neu“: erscheint nach einem Update einmal (nicht bei der Erstinstallation). */
object NjWhatsNew {
    private const val KEY = "nj_last_seen_version"

    fun shouldShow(current: String): Boolean {
        val last = KEY.getString()
        if (!NjDisclaimer.accepted.value) return false // Erstinstallation: erst Haftungsausschluss
        return last != current
    }

    fun markSeen(current: String) = KEY.updateString(current)
}

/** Gewählte App-Sprache („ar“, „de“, „en“ oder leer = Gerätesprache) – eigene Kopie, sofort beim Start verfügbar. */
object NjAppLanguage {
    private const val KEY = "nj_app_lang"

    fun set(tag: String) = KEY.updateString(tag)

    fun tag(): String {
        // maßgeblich ist die Sprache, die Android/AppCompat für die App führt (auch wenn sie in den System-Einstellungen gewählt wurde)
        val sys = runCatching { androidx.appcompat.app.AppCompatDelegate.getApplicationLocales()[0]?.language.orEmpty() }.getOrDefault("")
        if (sys.isNotEmpty()) {
            runCatching { set(sys) }
            return sys
        }
        // nur auf älteren Android-Versionen kurz nach dem Start leer → gespeicherte Wahl verwenden
        return if (android.os.Build.VERSION.SDK_INT < 33) runCatching { KEY.getString() }.getOrDefault("") else ""
    }
}

/** Zeigt [content] sicher in der App-Sprache (auch im ersten Moment nach dem Start, bevor Android sie anwendet). */
@androidx.compose.runtime.Composable
fun NjInAppLanguage(content: @androidx.compose.runtime.Composable () -> Unit) {
    val base = androidx.compose.ui.platform.LocalContext.current
    val tag = androidx.compose.runtime.remember { NjAppLanguage.tag() }
    val current = base.resources.configuration.locales[0]?.language.orEmpty()
    if (tag.isEmpty() || tag == current) return content()
    val locale = java.util.Locale(tag)
    val cfg = android.content.res.Configuration(base.resources.configuration).apply { setLocale(locale); setLayoutDirection(locale) }
    val res = androidx.compose.runtime.remember(tag) { base.createConfigurationContext(cfg).resources }
    val ctx = androidx.compose.runtime.remember(tag) {
        object : android.content.ContextWrapper(base) {
            override fun getResources(): android.content.res.Resources = res
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalContext provides ctx,
        androidx.compose.ui.platform.LocalConfiguration provides cfg,
        androidx.compose.ui.platform.LocalLayoutDirection provides
            if (android.text.TextUtils.getLayoutDirectionFromLocale(locale) == android.view.View.LAYOUT_DIRECTION_RTL)
                androidx.compose.ui.unit.LayoutDirection.Rtl
            else androidx.compose.ui.unit.LayoutDirection.Ltr,
        content = content,
    )
}
