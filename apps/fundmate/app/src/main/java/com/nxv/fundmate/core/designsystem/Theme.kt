@file:Suppress("MatchingDeclarationName")

package com.nxv.fundmate.core.designsystem

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalContext

/** Access point for the brand colours that are not part of Material's ColorScheme. */
object FundMateTheme {
    val colors: FundMateColors
        @Composable
        @ReadOnlyComposable
        get() = LocalFundMateColors.current
}

@Composable
fun FundMateTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColors

        else -> LightColors
    }
    CompositionLocalProvider(LocalFundMateColors provides if (darkTheme) DarkFundMateColors else LightFundMateColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FundMateTypography,
            shapes = FundMateShapes,
            content = content
        )
    }
}
