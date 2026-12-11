package com.mynasmah.mykamus.ui.designsystem

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

private val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }
private val LocalScriptTextStyles = staticCompositionLocalOf { DefaultScriptTextStyles }

/** Access to what Material 3 does not cover: `MyKamusTheme.extended`, `MyKamusTheme.script`. */
object MyKamusTheme {
    val extended: ExtendedColors
        @Composable @ReadOnlyComposable get() = LocalExtendedColors.current
    val script: ScriptTextStyles
        @Composable @ReadOnlyComposable get() = LocalScriptTextStyles.current
}

/**
 * The app theme for Compose screens.
 *
 * @param dynamicColor Material You colours from the wallpaper (Android 12+). Off by default so the brand blue stays;
 * it is meant to become a switch in Settings > Appearance. The language accents are not affected by it.
 */
@Composable
fun MyKamusTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    CompositionLocalProvider(
        LocalExtendedColors provides if (darkTheme) DarkExtendedColors else LightExtendedColors,
        LocalScriptTextStyles provides DefaultScriptTextStyles,
    ) {
        MaterialTheme(colorScheme = colorScheme, typography = MyKamusTypography, shapes = MyKamusShapes, content = content)
    }
}
