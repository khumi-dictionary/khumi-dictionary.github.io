package org.khumi.dictionary.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp

private val Green = Color(0xFF1F6F5C)

@Composable
fun DictionaryTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme(primary = Color(0xFF8BD5BF))
        else -> lightColorScheme(primary = Green)
    }

    // Burmese letters stack vowel signs above and below the line, so lines need
    // more height than the Material defaults or the marks get clipped.
    val base = Typography()
    val typography = base.copy(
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
