package org.khumi.dictionary.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp

/** Dictionary colours: deep Chin red headwords, indigo-black header band, marigold accent. */
val Red = Color(0xFF9B1C2C)
val RedLight = Color(0xFFFF8D96)
val Band = Color(0xFF23263A)
val Gold = Color(0xFFE2A82B)

@Composable
fun DictionaryTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val colors = if (dark) {
        darkColorScheme(primary = RedLight, secondary = Gold, surfaceVariant = Color(0xFF22232B))
    } else {
        lightColorScheme(primary = Red, secondary = Gold, surfaceVariant = Color(0xFFF7F3F4), background = Color.White, surface = Color.White)
    }

    // Burmese and Thai letters stack marks above and below the line, so lines
    // need more height than the Material defaults or the marks get clipped.
    val base = Typography()
    val typography = base.copy(
        headlineLarge = base.headlineLarge.copy(lineHeight = 50.sp),
        headlineSmall = base.headlineSmall.copy(lineHeight = 42.sp),
        titleLarge = base.titleLarge.copy(lineHeight = 38.sp),
        titleMedium = base.titleMedium.copy(lineHeight = 30.sp),
        bodyLarge = base.bodyLarge.copy(lineHeight = 30.sp),
        bodyMedium = base.bodyMedium.copy(lineHeight = 26.sp),
        bodySmall = base.bodySmall.copy(lineHeight = 22.sp),
        labelLarge = base.labelLarge.copy(lineHeight = 24.sp),
        labelMedium = base.labelMedium.copy(lineHeight = 22.sp),
    )

    MaterialTheme(colorScheme = colors, typography = typography, content = content)
}
