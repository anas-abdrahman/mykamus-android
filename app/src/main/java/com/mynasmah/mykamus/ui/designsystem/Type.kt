package com.mynasmah.mykamus.ui.designsystem

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.mynasmah.mykamus.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Poppins for Latin text (headings are geometric and friendly, like the logo's lettering) and Amiri for Arabic. Both are OFL-licensed. */
internal val Poppins = FontFamily(
    Font(R.font.poppins_medium, FontWeight.Normal),
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.poppins_semibold, FontWeight.SemiBold),
    Font(R.font.poppins_bold, FontWeight.Bold),
)

internal val Amiri = FontFamily(
    Font(R.font.amiri_regular, FontWeight.Normal),
    Font(R.font.amiri_bold, FontWeight.Bold),
)

internal val MyKamusTypography = Typography(
    displaySmall = TextStyle(fontFamily = Poppins, fontSize = 34.sp, lineHeight = 42.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontFamily = Poppins, fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold),
    headlineSmall = TextStyle(fontFamily = Poppins, fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontFamily = Poppins, fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontFamily = Poppins, fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontFamily = Poppins, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontFamily = Poppins, fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontFamily = Poppins, fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontFamily = Poppins, fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontFamily = Poppins, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontFamily = Poppins, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp),
    labelSmall = TextStyle(fontFamily = Poppins, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp),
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
    arabicHeadword = TextStyle(fontFamily = Amiri, fontSize = 34.sp, lineHeight = 52.sp, fontWeight = FontWeight.Bold),
    arabicBody = TextStyle(fontFamily = Amiri, fontSize = 22.sp, lineHeight = 38.sp),
    latinHeadword = TextStyle(fontFamily = Poppins, fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold),
)
