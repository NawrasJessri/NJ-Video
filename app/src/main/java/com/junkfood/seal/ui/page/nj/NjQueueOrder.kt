package com.junkfood.seal.ui.page.nj

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

/**
 * 4.25.0 (Entwurf 13): Reihenfolge der wartenden Downloads.
 * Gemerkt nur im Speicher (die Warteschlange lebt auch nur so lange); der Downloader fragt [rank].
 */
object NjQueueOrder {
    private val order = mutableStateListOf<String>()

    fun rank(id: String): Int = order.indexOf(id).let { if (it < 0) Int.MAX_VALUE else it }

    /** Wartende Aufgaben in gewünschter Reihenfolge (neue hinten, wie gewohnt nach Zeit). */
    fun <T> sort(items: List<T>, id: (T) -> String, created: (T) -> Long): List<T> =
        items.sortedWith(compareBy<T>({ rank(id(it)) }, { created(it) }))

    fun set(ids: List<String>) {
        order.clear(); order.addAll(ids)
    }
}

/**
 * Liste, deren Einträge man lange drückt und verschiebt: Eintrag hebt sich (Schatten, Goldrand, Haptik),
 * die anderen gleiten weich zur Seite. Ohne Scrollen innerhalb – die Seite selbst scrollt wie bisher.
 */
@Composable
fun <T> NjReorderColumn(
    items: List<T>,
    key: (T) -> String,
    onMove: (List<T>) -> Unit,
    spacing: androidx.compose.ui.unit.Dp = 10.dp,
    content: @Composable (T, Boolean) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val spacePx = with(density) { spacing.toPx() }
    var dragKey by remember { mutableStateOf<String?>(null) }
    var dragDy by remember { mutableFloatStateOf(0f) }
    val heights = remember { mutableMapOf<String, Int>() }
    var work by remember(items) { mutableStateOf(items) }
    val reduced = rememberNjReducedMotion()

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing)) {
        work.forEach { item ->
            val k = key(item)
            key(k) {
                val dragging = dragKey == k
                val lift by animateFloatAsState(if (dragging) 1f else 0f, spring(dampingRatio = .7f, stiffness = 500f), label = "lift")
                val edge by animateDpAsState(if (dragging) 1.5.dp else 0.dp, label = "edge")
                val shape = RoundedCornerShape(22.dp)
                Box(
                    Modifier.fillMaxWidth()
                        .onSizeChanged { heights[k] = it.height }
                        .zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer {
                            if (dragging) translationY = dragDy
                            val sc = 1f + .03f * lift
                            scaleX = sc; scaleY = sc
                            shadowElevation = 18f * lift * density.density
                            this.shape = shape
                            clip = false
                        }
                        .then(if (lift > .01f) Modifier.border(edge, Color(0xFFF2C66D).copy(alpha = lift), shape) else Modifier)
                        .pointerInput(k, work.size) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    dragKey = k; dragDy = 0f
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onDragEnd = { dragKey = null; dragDy = 0f; onMove(work) },
                                onDragCancel = { dragKey = null; dragDy = 0f },
                                onDrag = { ch, amount ->
                                    ch.consume()
                                    dragDy += amount.y
                                    val i = work.indexOfFirst { key(it) == k }
                                    // Nachbar überholen, sobald der Eintrag über die Hälfte des Nachbarn gezogen ist
                                    if (dragDy > 0 && i < work.lastIndex) {
                                        val h = (heights[key(work[i + 1])] ?: 0) + spacePx
                                        if (dragDy > h / 2f) {
                                            work = work.toMutableList().also { l -> l.add(i + 1, l.removeAt(i)) }
                                            dragDy -= h
                                            if (!reduced) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    } else if (dragDy < 0 && i > 0) {
                                        val h = (heights[key(work[i - 1])] ?: 0) + spacePx
                                        if (-dragDy > h / 2f) {
                                            work = work.toMutableList().also { l -> l.add(i - 1, l.removeAt(i)) }
                                            dragDy += h
                                            if (!reduced) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                },
                            )
                        }
                ) { content(item, dragging) }
            }
        }
    }
}
