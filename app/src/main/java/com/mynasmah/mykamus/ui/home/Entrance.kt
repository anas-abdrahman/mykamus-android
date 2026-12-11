package com.mynasmah.mykamus.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.mynasmah.mykamus.ui.designsystem.Motion
import kotlinx.coroutines.delay

/** How many cards of a new list animate in, one after the other; the rest (below the fold) just appear. */
private const val STAGGERED_CARDS = 8
private const val STAGGER_STEP_MS = 45L

/** A card rises and fades in [STAGGER_STEP_MS] after the one above it. Only the first cards do it, and only when they first appear. */
fun Modifier.staggeredEntrance(index: Int): Modifier = composed {
    val animate = index < STAGGERED_CARDS
    var shown by remember { mutableStateOf(!animate) }
    LaunchedEffect(Unit) {
        if (animate) {
            delay(index * STAGGER_STEP_MS)
            shown = true
        }
    }
    val progress by animateFloatAsState(if (shown) 1f else 0f, Motion.enter(), label = "entrance")
    graphicsLayer {
        alpha = progress
        translationY = (1f - progress) * 24.dp.toPx()
    }
}
