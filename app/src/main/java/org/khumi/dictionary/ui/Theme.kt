package org.khumi.dictionary.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.khumi.dictionary.R

/** Dictionary colours: deep Chin red headwords, indigo-black header band, marigold accent. */
val Red = Color(0xFF9B1C2C)
val RedLight = Color(0xFFFF8D96)
val Band = Color(0xFF23263A)
val Gold = Color(0xFFE2A82B)

/**
 * Times New Roman look: Tinos is a free font with the same shapes and widths as
 * Times New Roman (which cannot be shipped in an app). Burmese, Thai and other
 * scripts that Tinos lacks fall back to the phone's own fonts automatically.
 */
val Times = FontFamily(
    Font(R.font.tinos_regular, FontWeight.Normal),
    Font(R.font.tinos_bold, FontWeight.Bold),
    Font(R.font.tinos_italic, FontWeight.Normal, FontStyle.Italic),
    Font(R.font.tinos_bold_italic, FontWeight.Bold, FontStyle.Italic),
)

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
        headlineLarge = base.headlineLarge.copy(fontFamily = Times, lineHeight = 50.sp),
        headlineSmall = base.headlineSmall.copy(fontFamily = Times, lineHeight = 42.sp),
        titleLarge = base.titleLarge.copy(fontFamily = Times, lineHeight = 38.sp),
        titleMedium = base.titleMedium.copy(fontFamily = Times, lineHeight = 30.sp),
        bodyLarge = base.bodyLarge.copy(fontFamily = Times, lineHeight = 30.sp),
        bodyMedium = base.bodyMedium.copy(fontFamily = Times, lineHeight = 26.sp),
        bodySmall = base.bodySmall.copy(fontFamily = Times, lineHeight = 22.sp),
        labelLarge = base.labelLarge.copy(fontFamily = Times, lineHeight = 24.sp),
        labelMedium = base.labelMedium.copy(fontFamily = Times, lineHeight = 22.sp),
        displayLarge = base.displayLarge.copy(fontFamily = Times),
        displayMedium = base.displayMedium.copy(fontFamily = Times),
        displaySmall = base.displaySmall.copy(fontFamily = Times),
        headlineMedium = base.headlineMedium.copy(fontFamily = Times),
        titleSmall = base.titleSmall.copy(fontFamily = Times),
        labelSmall = base.labelSmall.copy(fontFamily = Times),
    )

    MaterialTheme(colorScheme = colors, typography = typography, content = content)
}
