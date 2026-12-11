package com.junkfood.seal

import org.robolectric.RuntimeEnvironment

/**
 * 4.3.0: Sprache für Screenshot-Tests, die fest auf Arabisch stehen (für Erklärvideos in de/uk).
 * `NJ_SHOT_LANG=de|en ./gradlew testGenericDebugUnitTest --tests "*ShotTest*"` → Dateien mit Präfix `de_`/`en_`.
 */
object NjShotLang {
    val lang: String = System.getenv("NJ_SHOT_LANG")?.takeIf { it == "de" || it == "en" } ?: "ar"

    /** Vor dem Start der Activity aufrufen. */
    fun apply() { if (lang != "ar") RuntimeEnvironment.setQualifiers("+$lang-ldltr") }

    fun n(name: String) = if (lang == "ar") name else "${lang}_$name"

    fun t(ar: String, de: String, en: String) = when (lang) { "de" -> de; "en" -> en; else -> ar }
}
