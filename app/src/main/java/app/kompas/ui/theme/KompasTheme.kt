package app.kompas.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import app.kompas.domain.model.ThemePref

/**
 * @param dynamicColor Wallpaper colours. Off unless a caller turns them on, and only on API 31+.
 * @param highContrast Maps `onSurfaceVariant` to `onSurface` and `outlineVariant` to `outline`.
 * Reading the system high-contrast setting is Task 9; this flag is the mapping itself.
 */
@Composable
fun KompasTheme(
    theme: ThemePref,
    dynamicColor: Boolean = false,
    highContrast: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = when (theme) {
        ThemePref.DARK -> true
        ThemePref.LIGHT -> false
        ThemePref.SYSTEM -> isSystemInDarkTheme()
    }
    val static = kompasColorScheme(dark)
    val useWallpaper = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val base = if (useWallpaper) {
        val context = LocalContext.current
        val wallpaper = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        wallpaper.ensureSelectionDistinct(static)
    } else {
        static
    }
    val scheme = if (highContrast) base.withHighContrast() else base
    val kompasColors = if (dark) kompasDarkColors else kompasLightColors
    CompositionLocalProvider(LocalKompasColors provides kompasColors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = KompasTypography,
            shapes = KompasShapes,
            content = content,
        )
    }
}
