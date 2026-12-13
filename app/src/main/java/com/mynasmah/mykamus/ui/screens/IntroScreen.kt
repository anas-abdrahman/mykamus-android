package com.mynasmah.mykamus.ui.screens

import android.app.Activity
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.ui.designsystem.Motion
import com.mynasmah.mykamus.ui.designsystem.MyKamusTheme
import com.mynasmah.mykamus.ui.designsystem.Spacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.absoluteValue
import kotlin.math.cos
import kotlin.math.sin

private class Slide(val title: Int, val text: Int)

private val slides = listOf(
    Slide(R.string.intro_title_1, R.string.intro_text_1),
    Slide(R.string.intro_title_2, R.string.intro_text_2),
    Slide(R.string.intro_title_3, R.string.intro_text_3),
)

// The intro keeps its own deep blue look in both themes: it is the first thing a new user sees.
private val SkyTops = listOf(Color(0xFF1A7BE8), Color(0xFF0F62C9), Color(0xFF2A55C4))
private val SkyBottoms = listOf(Color(0xFF062553), Color(0xFF041C45), Color(0xFF130F4A))
private val Ink = Color(0xFF092B55)
private val Muted = Color(0xFF5B7090)
private val ArabicBlue = Color(0xFF1265C8)
private val MalayGreen = Color(0xFF16865A)
private val EnglishOrange = Color(0xFFD9730D)
private val HeartRed = Color(0xFFE8374F)
private val Sun = Color(0xFFFFC94A)

/** The size every illustration is drawn at, before it is scaled down to fit a short screen. */
private val ArtSize = 320.dp

/** The first-run introduction: three animated slides with dots, Skip and Next ("Get started" on the last slide). */
@Composable
fun IntroScreen(onFinished: () -> Unit) {
    val pager = rememberPagerState { slides.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == slides.lastIndex
    val animate = rememberAnimationsEnabled()
    LightSystemBarIcons()

    // 0 -> 1 once, when the screen opens: everything rises into place.
    val entrance = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(Unit) { entrance.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }

    Box(Modifier.fillMaxSize()) {
        Backdrop(pager, animate)
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = Spacing.sm), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                AnimatedVisibility(!last, enter = fadeIn(), exit = fadeOut()) {
                    TextButton(onClick = onFinished) { Text(stringResource(R.string.intro_skip), color = Color.White.copy(alpha = 0.85f)) }
                }
            }
            HorizontalPager(pager, Modifier.weight(1f), beyondViewportPageCount = 1) { page ->
                // How far this page is from the middle of the screen: 0 when it is the one being read.
                fun away() = (pager.currentPage - page) + pager.currentPageOffsetFraction
                val current = pager.settledPage == page
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        val fit = minOf(1f, maxHeight / ArtSize, maxWidth / ArtSize)
                        Box(
                            Modifier.requiredSize(ArtSize).graphicsLayer {
                                val distance = away().absoluteValue.coerceAtMost(1f)
                                val grow = fit * (1f - 0.25f * distance) * (0.85f + 0.15f * entrance.value)
                                scaleX = grow
                                scaleY = grow
                                rotationZ = away() * -8f
                                alpha = (1f - distance) * entrance.value
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            when (page) {
                                0 -> WelcomeArt(animate)
                                1 -> SearchArt(active = current, animate = animate)
                                else -> KeepArt(active = current, animate = animate)
                            }
                        }
                    }
                    // The words move faster than the art, which gives the swipe some depth.
                    Text(
                        stringResource(slides[page].title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = Spacing.xl).graphicsLayer {
                            translationX = -away() * 120.dp.toPx()
                            translationY = (1f - entrance.value) * 40.dp.toPx()
                            alpha = (1f - away().absoluteValue * 1.6f).coerceIn(0f, 1f) * entrance.value
                        },
                    )
                    Text(
                        stringResource(slides[page].text),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(start = Spacing.xxl, end = Spacing.xxl, top = Spacing.sm).graphicsLayer {
                            translationX = -away() * 220.dp.toPx()
                            translationY = (1f - entrance.value) * 70.dp.toPx()
                            alpha = (1f - away().absoluteValue * 1.8f).coerceIn(0f, 1f) * entrance.value
                        },
                    )
                }
            }
            Footer(
                selected = pager.currentPage,
                last = last,
                animate = animate,
                onNext = { if (last) onFinished() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1, animationSpec = tween(650, easing = Motion.Emphasized)) } },
            )
        }
    }
}

@Composable
private fun Footer(selected: Int, last: Boolean, animate: Boolean, onNext: () -> Unit) {
    val pulse = rememberInfiniteTransition(label = "pulse").animateFloat(
        0f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse",
    )
    Column(Modifier.fillMaxWidth().padding(Spacing.xl), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            repeat(slides.size) { index ->
                val width by animateDpAsState(if (index == selected) 28.dp else 8.dp, Motion.bouncy(), label = "dot")
                val color by animateColorAsState(if (index == selected) Color.White else Color.White.copy(alpha = 0.35f), Motion.enter(), label = "dotColor")
                Box(Modifier.height(8.dp).width(width.coerceAtLeast(8.dp)).clip(CircleShape).background(color))
            }
        }
        val buttonColor by animateColorAsState(if (last) Sun else Color.White, tween(400), label = "button")
        Button(
            onClick = onNext,
            colors = ButtonDefaults.buttonColors(containerColor = buttonColor, contentColor = Ink),
            shape = CircleShape,
            modifier = Modifier.padding(top = Spacing.xl).fillMaxWidth().height(56.dp).graphicsLayer {
                if (last && animate) {
                    scaleX = 1f + 0.025f * pulse.value
                    scaleY = 1f + 0.05f * pulse.value
                }
            },
        ) {
            AnimatedContent(last, transitionSpec = { (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut()) }, label = "label") { done ->
                Text(stringResource(if (done) R.string.intro_done else R.string.intro_next), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** A word drifting behind everything: where it starts (fractions of the screen), its size and how deep it sits. */
private class Drift(val word: String, val x: Float, val y: Float, val size: Int, val depth: Float)

private val drifts = listOf(
    Drift("عِلْم", 0.08f, 0.13f, 34, 0.5f),
    Drift("buku", 0.74f, 0.10f, 20, 1.0f),
    Drift("light", 0.80f, 0.30f, 16, 0.7f),
    Drift("نُور", 0.84f, 0.52f, 30, 1.2f),
    Drift("ilmu", 0.07f, 0.47f, 18, 0.9f),
    Drift("read", 0.10f, 0.57f, 16, 1.3f),
    Drift("قَلَم", 0.72f, 0.60f, 26, 0.6f),
)

/** The gradient sky, two soft glows and the drifting words. It shifts colour and slides as the pages are swiped. */
@Composable
private fun Backdrop(pager: PagerState, animate: Boolean) {
    val float = rememberInfiniteTransition(label = "float").animateFloat(
        0f, (2 * PI).toFloat(), infiniteRepeatable(tween(7000, easing = LinearEasing)), label = "float",
    )
    fun position() = (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, slides.lastIndex.toFloat())
    fun blend(colors: List<Color>): Color {
        val at = position()
        val from = at.toInt().coerceAtMost(colors.lastIndex - 1)
        return lerp(colors[from], colors[from + 1], at - from)
    }

    Canvas(Modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(blend(SkyTops), blend(SkyBottoms))))
        val wave = if (animate) float.value else 0f
        fun glow(x: Float, y: Float, radius: Float, color: Color) {
            drawCircle(Brush.radialGradient(listOf(color, Color.Transparent), Offset(x, y), radius), radius, Offset(x, y))
        }
        glow(size.width * (0.9f - 0.3f * position()), size.height * 0.18f + sin(wave) * 30f, size.width * 0.7f, Color(0x5545C6FF))
        glow(size.width * (0.1f + 0.35f * position()), size.height * 0.78f + cos(wave) * 30f, size.width * 0.8f, Color(0x447B5CFF))
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        drifts.forEachIndexed { index, drift ->
            Text(
                drift.word,
                color = Color.White.copy(alpha = 0.16f),
                fontSize = drift.size.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.offset(maxWidth * drift.x, maxHeight * drift.y).graphicsLayer {
                    val wave = if (animate) float.value + index * 0.9f else 0f
                    translationY = sin(wave) * 14.dp.toPx()
                    translationX = cos(wave) * 8.dp.toPx() - position() * drift.depth * 46.dp.toPx()
                },
            )
        }
    }
}

/** Slide 1: the logo pops in, rings ripple out of it and the three languages circle around it. */
@Composable
private fun WelcomeArt(animate: Boolean) {
    val pop = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(Unit) {
        delay(150)
        pop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow))
    }
    val loop = rememberInfiniteTransition(label = "welcome")
    val ripple = loop.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "ripple")
    val orbit = loop.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(14000, easing = LinearEasing)), label = "orbit")
    val bob = loop.animateFloat(-1f, 1f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob")

    Canvas(Modifier.fillMaxSize()) {
        repeat(3) { ring ->
            val phase = ((if (animate) ripple.value else 0.4f) + ring / 3f) % 1f
            drawCircle(Color.White.copy(alpha = 0.35f * (1f - phase) * pop.value.coerceIn(0f, 1f)), radius = size.minDimension * (0.24f + 0.26f * phase), style = Stroke(2.dp.toPx()))
        }
    }
    Image(
        painterResource(R.drawable.brand_tile),
        contentDescription = null,
        modifier = Modifier
            .size(172.dp)
            .graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
                rotationZ = (1f - pop.value) * -30f
                translationY = if (animate) bob.value * 6.dp.toPx() else 0f
            }
            .shadow(24.dp, RoundedCornerShape(40.dp)),
    )
    listOf("العربية" to ArabicBlue, "Melayu" to MalayGreen, "English" to EnglishOrange).forEachIndexed { index, (label, color) ->
        Chip(
            label, color,
            Modifier.graphicsLayer {
                val angle = (if (animate) orbit.value else 0f) + index * (2 * PI / 3).toFloat() - (PI / 2).toFloat()
                translationX = cos(angle) * 122.dp.toPx() * pop.value
                translationY = sin(angle) * 132.dp.toPx() * pop.value
                alpha = pop.value.coerceIn(0f, 1f)
            },
        )
    }
}

/** A dictionary entry shown by the demo: what is typed, and the answer in the three languages. */
private class Demo(val typed: String, val arabic: String, val malay: String, val english: String)

private val demos = listOf(
    Demo("كتاب", "كِتَاب", "Buku", "Book"),
    Demo("pena", "قَلَم", "Pena", "Pen"),
    Demo("flag", "عَلَم", "Bendera", "Flag"),
)

/** Slide 2: a search box types by itself, in each language in turn, and the answer springs up. */
@Composable
private fun SearchArt(active: Boolean, animate: Boolean) {
    var index by remember { mutableIntStateOf(0) }
    var typed by remember { mutableStateOf(if (animate) "" else demos[0].typed) }
    var answered by remember { mutableStateOf(!animate) }

    LaunchedEffect(active) {
        if (!active || !animate) return@LaunchedEffect
        while (true) {
            val demo = demos[index]
            answered = false
            typed = ""
            delay(350)
            for (length in 1..demo.typed.length) {
                typed = demo.typed.take(length)
                delay(150)
            }
            delay(200)
            answered = true
            delay(2000)
            index = (index + 1) % demos.size
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(shape = CircleShape, color = Color.White, shadowElevation = 14.dp, modifier = Modifier.fillMaxWidth().height(60.dp)) {
            Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_ui_search), null, tint = ArabicBlue, modifier = Modifier.size(26.dp))
                Text(typed, color = Ink, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = Spacing.md))
                Box(Modifier.padding(start = 3.dp).size(2.dp, 24.dp).background(ArabicBlue))
            }
        }
        Spacer(Modifier.height(18.dp))
        AnimatedVisibility(
            visible = answered,
            enter = slideInVertically(spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)) { it / 2 } + fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut(tween(150)),
        ) {
            val demo = demos[index]
            Surface(shape = RoundedCornerShape(26.dp), color = Color.White, shadowElevation = 14.dp, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 22.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(demo.arabic, style = MyKamusTheme.script.arabicHeadword.copy(fontSize = 40.sp, lineHeight = 60.sp), color = Ink)
                    Meaning("Melayu", demo.malay, MalayGreen)
                    Spacer(Modifier.height(Spacing.sm))
                    Meaning("English", demo.english, EnglishOrange)
                }
            }
        }
    }
}

@Composable
private fun Meaning(language: String, word: String, color: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Chip(language, color)
        Spacer(Modifier.weight(1f))
        Text(word, style = MaterialTheme.typography.titleLarge, color = Ink)
    }
}

/** Slide 3: a heart is tapped, bursts, and the saved words stack up underneath. */
@Composable
private fun KeepArt(active: Boolean, animate: Boolean) {
    var saved by remember { mutableStateOf(!animate) }
    var shown by remember { mutableIntStateOf(if (animate) 0 else 2) }
    val burst = remember { Animatable(0f) }
    val beat = remember { Animatable(1f) }

    LaunchedEffect(active) {
        if (!animate) return@LaunchedEffect
        if (!active) {
            saved = false
            shown = 0
            return@LaunchedEffect
        }
        delay(600)
        saved = true
        launch {
            burst.snapTo(0f)
            burst.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        }
        beat.snapTo(0.4f)
        beat.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessLow))
        for (count in 1..2) {
            shown = count
            delay(220)
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(shape = RoundedCornerShape(26.dp), color = Color.White, shadowElevation = 14.dp, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(horizontal = 22.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("نُور", style = MyKamusTheme.script.arabicHeadword.copy(fontSize = 40.sp, lineHeight = 60.sp), color = Ink)
                    Text("Cahaya · Light", style = MaterialTheme.typography.bodyLarge, color = Muted)
                }
                Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val progress = burst.value
                        if (progress > 0f && progress < 1f) {
                            repeat(10) { spark ->
                                val angle = spark * (2 * PI / 10).toFloat()
                                val reach = size.minDimension * (0.3f + 0.6f * progress)
                                drawCircle(
                                    if (spark % 2 == 0) HeartRed else Sun,
                                    radius = 4.dp.toPx() * (1f - progress),
                                    center = center + Offset(cos(angle) * reach, sin(angle) * reach),
                                )
                            }
                        }
                    }
                    Icon(
                        painterResource(R.drawable.ic_ui_favorite_filled),
                        contentDescription = null,
                        tint = if (saved) HeartRed else Color(0xFFD3E2F2),
                        modifier = Modifier.size(40.dp).graphicsLayer {
                            scaleX = beat.value
                            scaleY = beat.value
                        },
                    )
                }
            }
        }
        SavedRow(shown >= 1, "عِلْم", "Ilmu · Knowledge", fromRight = false)
        SavedRow(shown >= 2, "قَلَم", "Pena · Pen", fromRight = true)
    }
}

@Composable
private fun SavedRow(visible: Boolean, arabic: String, meaning: String, fromRight: Boolean) {
    val away by animateDpAsState(if (visible) 0.dp else if (fromRight) 200.dp else (-200).dp, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow), label = "row")
    val alpha = remember { Animatable(if (visible) 1f else 0f) }
    LaunchedEffect(visible) { alpha.animateTo(if (visible) 1f else 0f, tween(300)) }
    Row(
        Modifier
            .padding(top = 14.dp)
            .offset(x = away)
            .graphicsLayer { this.alpha = alpha.value }
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.16f))
            .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(arabic, style = MyKamusTheme.script.arabicBody.copy(fontSize = 26.sp, lineHeight = 46.sp), color = Color.White)
        Spacer(Modifier.weight(1f))
        Text(meaning, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f))
    }
}

@Composable
private fun Chip(label: String, color: Color, modifier: Modifier = Modifier) {
    Surface(shape = CircleShape, color = Color.White, shadowElevation = 6.dp, modifier = modifier) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(color))
            Text(label, color = color, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 6.dp))
        }
    }
}

/** False when the person turned animations off in the system settings: the slides then show their finished pictures. */
@Composable
private fun rememberAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    return remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f }
}

/** White status and navigation bar icons while the dark intro is on screen. */
@Composable
private fun LightSystemBarIcons() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {}
    }
}
