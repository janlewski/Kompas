package app.kompas.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

internal fun kompasColorScheme(dark: Boolean): ColorScheme {
    val argb = if (dark) KompasPalette.dark else KompasPalette.light
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = argb.primary.asColor(),
        onPrimary = argb.onPrimary.asColor(),
        primaryContainer = argb.primaryContainer.asColor(),
        onPrimaryContainer = argb.onPrimaryContainer.asColor(),
        inversePrimary = argb.inversePrimary.asColor(),
        secondary = argb.secondary.asColor(),
        onSecondary = argb.onSecondary.asColor(),
        secondaryContainer = argb.secondaryContainer.asColor(),
        onSecondaryContainer = argb.onSecondaryContainer.asColor(),
        tertiary = argb.tertiary.asColor(),
        onTertiary = argb.onTertiary.asColor(),
        tertiaryContainer = argb.tertiaryContainer.asColor(),
        onTertiaryContainer = argb.onTertiaryContainer.asColor(),
        background = argb.background.asColor(),
        onBackground = argb.onBackground.asColor(),
        surface = argb.surface.asColor(),
        onSurface = argb.onSurface.asColor(),
        surfaceVariant = argb.surfaceVariant.asColor(),
        onSurfaceVariant = argb.onSurfaceVariant.asColor(),
        surfaceTint = argb.surfaceTint.asColor(),
        inverseSurface = argb.inverseSurface.asColor(),
        inverseOnSurface = argb.inverseOnSurface.asColor(),
        error = argb.error.asColor(),
        onError = argb.onError.asColor(),
        errorContainer = argb.errorContainer.asColor(),
        onErrorContainer = argb.onErrorContainer.asColor(),
        outline = argb.outline.asColor(),
        outlineVariant = argb.outlineVariant.asColor(),
        scrim = argb.scrim.asColor(),
        surfaceBright = argb.surfaceBright.asColor(),
        surfaceDim = argb.surfaceDim.asColor(),
        surfaceContainer = argb.surfaceContainer.asColor(),
        surfaceContainerHigh = argb.surfaceContainerHigh.asColor(),
        surfaceContainerHighest = argb.surfaceContainerHighest.asColor(),
        surfaceContainerLow = argb.surfaceContainerLow.asColor(),
        surfaceContainerLowest = argb.surfaceContainerLowest.asColor(),
        primaryFixed = argb.primaryFixed.asColor(),
        primaryFixedDim = argb.primaryFixedDim.asColor(),
        onPrimaryFixed = argb.onPrimaryFixed.asColor(),
        onPrimaryFixedVariant = argb.onPrimaryFixedVariant.asColor(),
        secondaryFixed = argb.secondaryFixed.asColor(),
        secondaryFixedDim = argb.secondaryFixedDim.asColor(),
        onSecondaryFixed = argb.onSecondaryFixed.asColor(),
        onSecondaryFixedVariant = argb.onSecondaryFixedVariant.asColor(),
        tertiaryFixed = argb.tertiaryFixed.asColor(),
        tertiaryFixedDim = argb.tertiaryFixedDim.asColor(),
        onTertiaryFixed = argb.onTertiaryFixed.asColor(),
        onTertiaryFixedVariant = argb.onTertiaryFixedVariant.asColor(),
    )
}

internal fun ColorScheme.withHighContrast(): ColorScheme = copy(
    onSurfaceVariant = onSurface,
    outlineVariant = outline,
)

/**
 * Wallpaper colours may be used for every role. A selected choice still has to read
 * against the unselected fill, so a primary that falls under 3:1 is replaced with
 * the Kompas primary.
 */
internal fun ColorScheme.ensureSelectionDistinct(fallback: ColorScheme): ColorScheme {
    if (KompasPalette.fillsAreDistinct(primary.packedArgb(), surfaceContainerHighest.packedArgb())) {
        return this
    }
    return copy(
        primary = fallback.primary,
        onPrimary = fallback.onPrimary,
        surfaceTint = fallback.primary,
    )
}

internal fun Color.packedArgb(): Long = toArgb().toLong() and 0xFFFFFFFFL

private fun Long.asColor(): Color = Color(this)
