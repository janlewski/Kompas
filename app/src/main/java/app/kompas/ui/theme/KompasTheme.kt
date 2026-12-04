package app.kompas.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import app.kompas.domain.model.ThemePref
import app.kompas.ui.material.KompasMaterial
import app.kompas.ui.material.MaterialChoice
import app.kompas.ui.material.LocalKompasMaterial
import app.kompas.ui.material.rememberIncreasedContrast
import app.kompas.ui.material.rememberResolvedMaterial

/**
 * @param dynamicColor Wallpaper colours. Off unless a caller turns them on, and only on API 31+.
 * @param highContrast Maps `onSurfaceVariant` to `onSurface` and `outlineVariant` to `outline`.
 * System increased contrast (`UiModeManager.getContrast() > 0` on API 34+) does the same.
 * @param material Forces glass or solid. Null follows [rememberResolvedMaterial].
 */
@Composable
fun KompasTheme(
    theme: ThemePref,
    dynamicColor: Boolean = false,
    highContrast: Boolean = false,
    material: KompasMaterial? = null,
    materialChoice: MaterialChoice = MaterialChoice.Auto,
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
    val increasedContrast = rememberIncreasedContrast(highContrast)
    val scheme = if (increasedContrast) base.withHighContrast() else base
    val resolvedMaterial = material ?: rememberResolvedMaterial(
        choice = materialChoice,
        contrastOverride = if (increasedContrast) 1f else 0f,
    )
    val kompasColors = if (dark) kompasDarkColors else kompasLightColors
    CompositionLocalProvider(
        LocalKompasColors provides kompasColors,
        LocalKompasMaterial provides resolvedMaterial,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = KompasTypography,
            shapes = KompasShapes,
        ) {
            CompositionLocalProvider(LocalContentColor provides scheme.onSurface, content = content)
        }
    }
}
