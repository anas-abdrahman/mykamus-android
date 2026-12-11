package com.mynasmah.mykamus.ui.designsystem

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

internal val MyKamusTypography = Typography(
    displaySmall = TextStyle(fontSize = 36.sp, lineHeight = 44.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold),
    headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.15.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp),
)

/**
 * Text styles that depend on the script, not on the role. Arabic needs a taller line (diacritics sit above and below
 * the line) and a larger size to be as readable as Latin text of the same nominal size.
 */
@Immutable
data class ScriptTextStyles(
    /** The headword of an Arabic entry. */
    val arabicHeadword: TextStyle,
    /** Arabic running text: meanings, examples. */
    val arabicBody: TextStyle,
    /** The headword of a Malay or English entry. */
    val latinHeadword: TextStyle,
)

internal val DefaultScriptTextStyles = ScriptTextStyles(
    arabicHeadword = TextStyle(fontFamily = FontFamily.Serif, fontSize = 34.sp, lineHeight = 56.sp, fontWeight = FontWeight.Bold),
    arabicBody = TextStyle(fontFamily = FontFamily.Serif, fontSize = 20.sp, lineHeight = 36.sp),
    latinHeadword = TextStyle(fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold),
)
