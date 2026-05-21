package com.madirwx.underbyte.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = UnderByteGreen,
    secondary = UnderByteGreenDark,
    background = UnderByteBackgroundDark,
    surface = UnderByteSurfaceDark,
    onPrimary = Color.Black,
    onSecondary = Color.Black,
    onBackground = UnderByteTextPrimaryDark,
    onSurface = UnderByteTextPrimaryDark,
)

private val LightColorScheme = lightColorScheme(
    primary = UnderByteGreen,
    secondary = UnderByteGreenDark,
    background = UnderByteBackgroundLight,
    surface = UnderByteSurfaceLight,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = UnderByteTextPrimaryLight,
    onSurface = UnderByteTextPrimaryLight,
)

@Composable
fun UnderByteTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is available on Android 12+
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}