package com.junkfood.seal.ui.page.nj

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * 4.9.0: zentrale Bewegungs-Tokens. Alle neuen Animationen nutzen diese Federn und fragen [reduced] –
 * bei „Animationen aus“ (Entwickleroptionen/Barrierefreiheit) oder Energiesparmodus bleibt alles ruhig.
 */
object NjMotion {
    /** Antippen, Umschalter, kleine Rückmeldungen. */
    fun <T> responsive(): SpringSpec<T> = spring(dampingRatio = 0.85f, stiffness = 800f)

    /** Morphende Knöpfe, Kapsel, Karten, die sich öffnen. */
    fun <T> expressive(): SpringSpec<T> = spring(dampingRatio = 0.72f, stiffness = 380f)

    /** Große Flächen, Hintergründe, Kurven. */
    fun <T> gentle(): SpringSpec<T> = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 200f)

    /** Testhilfe: Bewegung erzwingen/abschalten. */
    var forcedReduced: Boolean? = null

    fun reduced(context: Context): Boolean {
        forcedReduced?.let { return it }
        val scale = runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }.getOrDefault(1f)
        // 4.23.0: Energiesparmodus schaltet die Bewegung NICHT mehr ab (Nutzer: „Motion verschwunden“) –
        // nur „Animationen entfernen“ in den Android-Einstellungen zählt.
        return scale == 0f
    }
}

@Composable
fun rememberNjReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember { NjMotion.reduced(context) }
}
