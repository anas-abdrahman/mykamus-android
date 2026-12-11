package com.mynasmah.mykamus.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.ui.designsystem.Motion
import com.mynasmah.mykamus.ui.designsystem.MyKamusTheme
import com.mynasmah.mykamus.ui.designsystem.Spacing
import kotlinx.coroutines.launch

private class Slide(val icon: Int, val text: Int)

private val slides = listOf(
    Slide(R.drawable.ic_ui_book, R.string.intro_text_1),
    Slide(R.drawable.ic_ui_apps, R.string.intro_text_2),
    Slide(R.drawable.ic_ui_search, R.string.intro_text_3),
    Slide(R.drawable.ic_ui_favorite_filled, R.string.intro_text_4),
)

/** The first-run introduction: four slides on the brand gradient, with dots, Skip and Next (Done on the last slide). */
@Composable
fun IntroScreen(onFinished: () -> Unit) {
    val colors = MyKamusTheme.extended
    val pager = rememberPagerState { slides.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == slides.lastIndex

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(colors.heroStart, colors.heroEnd)))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = Spacing.sm), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            if (!last) TextButton(onClick = onFinished) { Text(stringResource(R.string.intro_skip), color = colors.onHero) }
        }
        HorizontalPager(pager, Modifier.weight(1f)) { page ->
            Column(
                Modifier.fillMaxSize().padding(horizontal = Spacing.xxl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(Modifier.size(140.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                    Icon(painterResource(slides[page].icon), null, tint = colors.onHero, modifier = Modifier.size(72.dp))
                }
                Text(
                    stringResource(slides[page].text),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onHero,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = Spacing.xxl),
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(Spacing.xl), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                repeat(slides.size) { index ->
                    val selected = index == pager.currentPage
                    val width = animateDpAsState(if (selected) 24.dp else 8.dp, Motion.smooth(), label = "dot")
                    val color = animateColorAsState(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), Motion.enter(), label = "dotColor")
                    Box(Modifier.height(8.dp).size(width.value, 8.dp).clip(CircleShape).background(color.value))
                }
            }
            Button(
                onClick = { if (last) onFinished() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                colors = ButtonDefaults.buttonColors(),
            ) { Text(stringResource(if (last) R.string.intro_done else R.string.intro_next)) }
        }
    }
}
