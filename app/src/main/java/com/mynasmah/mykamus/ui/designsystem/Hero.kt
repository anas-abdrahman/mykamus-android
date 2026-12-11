package com.mynasmah.mykamus.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush

/** The header look of every screen: a soft blue wash that fades into the page, so the content below feels like one surface. */
@Composable
fun Modifier.heroBackground(): Modifier {
    val colors = MyKamusTheme.extended
    return this.background(Brush.verticalGradient(listOf(colors.heroStart, colors.heroEnd)))
}
