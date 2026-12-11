package com.mynasmah.mykamus.ui.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/*
 * MyKamus design tokens for Compose. The values mirror res/values/colors.xml and values-night/colors.xml,
 * so a Compose screen and a View screen look the same while the app is migrated one screen at a time.
 * When the last XML screen is gone, these become the only source and colors.xml can be deleted.
 */

internal val LightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF1265C8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9EDFF),
    onPrimaryContainer = Color(0xFF092B55),
    secondary = Color(0xFF092B55),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCEBFB),
    onSecondaryContainer = Color(0xFF092B55),
    tertiary = Color(0xFF16865A),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDDF3EA),
    onTertiaryContainer = Color(0xFF0B4D36),
    background = Color(0xFFF7FAFF),
    onBackground = Color(0xFF092B55),
    surface = Color(0xFFF7FAFF),
    onSurface = Color(0xFF092B55),
    surfaceVariant = Color(0xFFEEF4FC),
    onSurfaceVariant = Color(0xFF4A607C),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F7FE),
    surfaceContainer = Color(0xFFEEF4FC),
    surfaceContainerHigh = Color(0xFFE6EFFA),
    surfaceContainerHighest = Color(0xFFDDE9F7),
    outline = Color(0xFF7C93AE),
    outlineVariant = Color(0xFFD3E2F2),
    error = Color(0xFFD32F2F),
    onError = Color(0xFFFFFFFF),
)

internal val DarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFF7DB9F5),
    onPrimary = Color(0xFF062A55),
    primaryContainer = Color(0xFF0F3D73),
    onPrimaryContainer = Color(0xFFD9EDFF),
    secondary = Color(0xFFA9CCFA),
    onSecondary = Color(0xFF062A55),
    secondaryContainer = Color(0xFF14406D),
    onSecondaryContainer = Color(0xFFD9EDFF),
    tertiary = Color(0xFF3FCFAB),
    onTertiary = Color(0xFF062A21),
    tertiaryContainer = Color(0xFF0E3B2C),
    onTertiaryContainer = Color(0xFFBFEBD7),
    background = Color(0xFF06182F),
    onBackground = Color(0xFFEAF3FF),
    surface = Color(0xFF06182F),
    onSurface = Color(0xFFEAF3FF),
    surfaceVariant = Color(0xFF103258),
    onSurfaceVariant = Color(0xFFA9C1DD),
    surfaceContainerLowest = Color(0xFF041225),
    surfaceContainerLow = Color(0xFF0A2140),
    surfaceContainer = Color(0xFF0B2748),
    surfaceContainerHigh = Color(0xFF103258),
    surfaceContainerHighest = Color(0xFF14406D),
    outline = Color(0xFF5F7FA4),
    outlineVariant = Color(0xFF234A78),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF3B0A07),
)

/** One accent per language, so a word's language is recognisable at a glance (never the only cue: the label is always shown too). */
@Immutable
data class LanguageAccent(val container: Color, val onContainer: Color, val accent: Color)

/** Colours Material 3 has no role for: the three languages, search highlight and status colours. */
@Immutable
data class ExtendedColors(
    val arabic: LanguageAccent,
    val malay: LanguageAccent,
    val english: LanguageAccent,
    /** The part of a word that matches the query. */
    val searchMatch: Color,
    val success: Color,
    val warning: Color,
    val favorite: Color,
    /** The header of every screen: a soft vertical wash from [heroStart] to [heroEnd], with [onHero] text on it. */
    val heroStart: Color,
    val heroEnd: Color,
    val onHero: Color,
    /** The bottom of the page wash: the page fades from [heroStart] through [heroEnd] to this, so white cards stand out on it. */
    val pageBottom: Color,
)

internal val LightExtendedColors = ExtendedColors(
    arabic = LanguageAccent(Color(0xFFDDF3EA), Color(0xFF0B4D36), Color(0xFF16865A)),
    malay = LanguageAccent(Color(0xFFD9EDFF), Color(0xFF092B55), Color(0xFF1265C8)),
    english = LanguageAccent(Color(0xFFFCE9D2), Color(0xFF5C3300), Color(0xFFB45309)),
    searchMatch = Color(0xFFC62828),
    success = Color(0xFF23A58A),
    warning = Color(0xFFB45309),
    favorite = Color(0xFFD93B4C),
    heroStart = Color(0xFFD9EDFF),
    heroEnd = Color(0xFFF7FAFF),
    onHero = Color(0xFF092B55),
    pageBottom = Color(0xFFAECDF0),
)

internal val DarkExtendedColors = ExtendedColors(
    arabic = LanguageAccent(Color(0xFF0E3B2C), Color(0xFFBFEBD7), Color(0xFF3FCFAB)),
    malay = LanguageAccent(Color(0xFF0F3D73), Color(0xFFD9EDFF), Color(0xFF7DB9F5)),
    english = LanguageAccent(Color(0xFF4A2B07), Color(0xFFFCE0BD), Color(0xFFF5A623)),
    searchMatch = Color(0xFFFF8A80),
    success = Color(0xFF3FCFAB),
    warning = Color(0xFFF5A623),
    favorite = Color(0xFFFF7A80),
    heroStart = Color(0xFF0F3D73),
    heroEnd = Color(0xFF06182F),
    onHero = Color(0xFFEAF3FF),
    pageBottom = Color(0xFF0B2A52),
)
