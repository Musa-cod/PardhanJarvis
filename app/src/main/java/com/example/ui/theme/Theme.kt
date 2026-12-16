package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val JarvisDarkColorScheme = darkColorScheme(
    primary = JarvisCyan,
    onPrimary = JarvisDeepSpace,
    primaryContainer = JarvisDeepBlue,
    onPrimaryContainer = JarvisCyanSoft,
    secondary = JarvisElectricBlue,
    onSecondary = JarvisTextPrimary,
    secondaryContainer = JarvisSurfaceVariant,
    onSecondaryContainer = JarvisTextPrimary,
    tertiary = JarvisCyanSoft,
    onTertiary = JarvisDeepSpace,
    background = JarvisDeepSpace,
    onBackground = JarvisTextPrimary,
    surface = JarvisMidnight,
    onSurface = JarvisTextPrimary,
    surfaceVariant = JarvisSurface,
    onSurfaceVariant = JarvisTextSecondary,
    outline = JarvisBorderCyan,
    error = JarvisAlertRed,
    onError = JarvisTextPrimary,
)

@Composable
fun PardhanJarvisTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = JarvisDarkColorScheme,
        typography = Typography,
        content = content,
    )
}
