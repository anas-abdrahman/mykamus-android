package com.mynasmah.mykamus.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** The header look of every screen: a blue gradient, rounded at the bottom, with two faint rings for depth. */
@Composable
fun Modifier.heroBackground(): Modifier {
    val colors = MyKamusTheme.extended
    return this
        .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
        .background(Brush.linearGradient(listOf(colors.heroStart, colors.heroEnd)))
        .drawBehind {
            drawCircle(Color.White.copy(alpha = 0.07f), radius = size.width * 0.45f, center = Offset(size.width * 0.95f, size.height * 0.05f))
            drawCircle(Color.White.copy(alpha = 0.05f), radius = size.width * 0.32f, center = Offset(size.width * 0.05f, size.height * 0.95f))
        }
}
