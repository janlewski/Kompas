package app.kompas.ui.theme

import kotlin.math.pow

/**
 * Colour roles for Kompas.
 *
 * Roles named in DESIGN §1.1 use that table's hexes. Every other Material 3 role is the
 * Material Theme Builder "Tonal Spot" scheme for seed `#4C56C3` (material-color-utilities 0.4.0,
 * spec year 2021, contrast level 0). [ArgbScheme.surfaceTint] follows the overridden primary.
 * The `error` role is the named Material default (`#BA1A1A` / `#FFB4AB`).
 *
 * Alpha bytes are the opacity in the design table, rounded half up.
 */
internal data class ArgbScheme(
    val primary: Long,
    val onPrimary: Long,
    val primaryContainer: Long,
    val onPrimaryContainer: Long,
    val inversePrimary: Long,
    val secondary: Long,
    val onSecondary: Long,
    val secondaryContainer: Long,
    val onSecondaryContainer: Long,
    val tertiary: Long,
    val onTertiary: Long,
    val tertiaryContainer: Long,
    val onTertiaryContainer: Long,
    val background: Long,
    val onBackground: Long,
    val surface: Long,
    val onSurface: Long,
    val surfaceVariant: Long,
    val onSurfaceVariant: Long,
    val surfaceTint: Long,
    val inverseSurface: Long,
    val inverseOnSurface: Long,
    val error: Long,
    val onError: Long,
    val errorContainer: Long,
    val onErrorContainer: Long,
    val outline: Long,
    val outlineVariant: Long,
    val scrim: Long,
    val surfaceBright: Long,
    val surfaceDim: Long,
    val surfaceContainer: Long,
    val surfaceContainerHigh: Long,
    val surfaceContainerHighest: Long,
    val surfaceContainerLow: Long,
    val surfaceContainerLowest: Long,
    val primaryFixed: Long,
    val primaryFixedDim: Long,
    val onPrimaryFixed: Long,
    val onPrimaryFixedVariant: Long,
    val secondaryFixed: Long,
    val secondaryFixedDim: Long,
    val onSecondaryFixed: Long,
    val onSecondaryFixedVariant: Long,
    val tertiaryFixed: Long,
    val tertiaryFixedDim: Long,
    val onTertiaryFixed: Long,
    val onTertiaryFixedVariant: Long,
)

internal data class KompasGlass(
    val glassFill: Long,
    val glassRim: Long,
    val ambientA: Long,
    val ambientB: Long,
)

internal object KompasPalette {
    const val BODY_TEXT_CONTRAST = 4.5
    const val UI_COMPONENT_CONTRAST = 3.0
    const val GLASS_FILL_OPACITY_FLOOR = 0.60

    val light = ArgbScheme(
        primary = 0xFF4C56C3L,
        onPrimary = 0xFFFFFFFFL,
        primaryContainer = 0xFFE0E0FFL,
        onPrimaryContainer = 0xFF0A0F6BL,
        inversePrimary = 0xFFBCC2FFL,
        secondary = 0xFF5C5D72L,
        onSecondary = 0xFFFFFFFFL,
        secondaryContainer = 0xFFE1E0F9L,
        onSecondaryContainer = 0xFF444559L,
        tertiary = 0xFF78536BL,
        onTertiary = 0xFFFFFFFFL,
        tertiaryContainer = 0xFFFFD7EEL,
        onTertiaryContainer = 0xFF5E3C53L,
        background = 0xFFFBF8FFL,
        onBackground = 0xFF1B1B21L,
        surface = 0xFFFBF8FFL,
        onSurface = 0xFF1B1B21L,
        surfaceVariant = 0xFFE3E1ECL,
        onSurfaceVariant = 0xFF46464FL,
        surfaceTint = 0xFF4C56C3L,
        inverseSurface = 0xFF303036L,
        inverseOnSurface = 0xFFF2EFF7L,
        error = 0xFFBA1A1AL,
        onError = 0xFFFFFFFFL,
        errorContainer = 0xFFFFDAD6L,
        onErrorContainer = 0xFF93000AL,
        outline = 0xFF777680L,
        outlineVariant = 0xFFC7C5D0L,
        scrim = 0xA30C0C18L,
        surfaceBright = 0xFFFBF8FFL,
        surfaceDim = 0xFFDBD9E0L,
        surfaceContainer = 0xFFEEECF7L,
        surfaceContainerHigh = 0xFFEAE7EFL,
        surfaceContainerHighest = 0xFFE4E2EEL,
        surfaceContainerLow = 0xFFF4F2FCL,
        surfaceContainerLowest = 0xFFFFFFFFL,
        primaryFixed = 0xFFE0E0FFL,
        primaryFixedDim = 0xFFBEC2FFL,
        onPrimaryFixed = 0xFF10144BL,
        onPrimaryFixedVariant = 0xFF3D4279L,
        secondaryFixed = 0xFFE1E0F9L,
        secondaryFixedDim = 0xFFC5C4DDL,
        onSecondaryFixed = 0xFF191A2CL,
        onSecondaryFixedVariant = 0xFF444559L,
        tertiaryFixed = 0xFFFFD7EEL,
        tertiaryFixedDim = 0xFFE7B9D5L,
        onTertiaryFixed = 0xFF2E1126L,
        onTertiaryFixedVariant = 0xFF5E3C53L,
    )

    val dark = ArgbScheme(
        primary = 0xFFBCC2FFL,
        onPrimary = 0xFF1B2394L,
        primaryContainer = 0xFF343DABL,
        onPrimaryContainer = 0xFFE0E0FFL,
        inversePrimary = 0xFF4C56C3L,
        secondary = 0xFFC5C4DDL,
        onSecondary = 0xFF2E2F42L,
        secondaryContainer = 0xFF444559L,
        onSecondaryContainer = 0xFFE1E0F9L,
        tertiary = 0xFFE7B9D5L,
        onTertiary = 0xFF45263CL,
        tertiaryContainer = 0xFF5E3C53L,
        onTertiaryContainer = 0xFFFFD7EEL,
        background = 0xFF131318L,
        onBackground = 0xFFE4E1E9L,
        surface = 0xFF131318L,
        onSurface = 0xFFE4E1E9L,
        surfaceVariant = 0xFF46464FL,
        onSurfaceVariant = 0xFFC7C5D0L,
        surfaceTint = 0xFFBCC2FFL,
        inverseSurface = 0xFFE4E1E9L,
        inverseOnSurface = 0xFF303036L,
        error = 0xFFFFB4ABL,
        onError = 0xFF690005L,
        errorContainer = 0xFF93000AL,
        onErrorContainer = 0xFFFFDAD6L,
        outline = 0xFF918F9AL,
        outlineVariant = 0xFF46464FL,
        scrim = 0xB8000000L,
        surfaceBright = 0xFF39393FL,
        surfaceDim = 0xFF131318L,
        surfaceContainer = 0xFF1F1F25L,
        surfaceContainerHigh = 0xFF2A292FL,
        surfaceContainerHighest = 0xFF2E2D34L,
        surfaceContainerLow = 0xFF1B1B21L,
        surfaceContainerLowest = 0xFF0E0E13L,
        primaryFixed = 0xFFE0E0FFL,
        primaryFixedDim = 0xFFBEC2FFL,
        onPrimaryFixed = 0xFF10144BL,
        onPrimaryFixedVariant = 0xFF3D4279L,
        secondaryFixed = 0xFFE1E0F9L,
        secondaryFixedDim = 0xFFC5C4DDL,
        onSecondaryFixed = 0xFF191A2CL,
        onSecondaryFixedVariant = 0xFF444559L,
        tertiaryFixed = 0xFFFFD7EEL,
        tertiaryFixedDim = 0xFFE7B9D5L,
        onTertiaryFixed = 0xFF2E1126L,
        onTertiaryFixedVariant = 0xFF5E3C53L,
    )

    val lightGlass = KompasGlass(
        glassFill = 0x9EFAF7FFL,
        glassRim = 0xD9FFFFFFL,
        ambientA = 0x4D4C56C3L,
        ambientB = 0x426096E6L,
    )

    val darkGlass = KompasGlass(
        glassFill = 0x9E1E1E26L,
        glassRim = 0x29FFFFFFL,
        ambientA = 0x4D828CFFL,
        ambientB = 0x3D5082DCL,
    )

    fun contrastRatio(foreground: Long, background: Long): Double {
        val lighter = maxOf(relativeLuminance(foreground), relativeLuminance(background))
        val darker = minOf(relativeLuminance(foreground), relativeLuminance(background))
        return (lighter + 0.05) / (darker + 0.05)
    }

    fun fillsAreDistinct(selectedFill: Long, unselectedFill: Long): Boolean =
        contrastRatio(selectedFill, unselectedFill) >= UI_COMPONENT_CONTRAST

    fun hsvHueDegrees(argb: Long): Double {
        val red = ((argb shr 16) and 0xFFL) / 255.0
        val green = ((argb shr 8) and 0xFFL) / 255.0
        val blue = (argb and 0xFFL) / 255.0
        val max = maxOf(red, green, blue)
        val min = minOf(red, green, blue)
        val delta = max - min
        if (delta == 0.0) return 0.0
        val sector = when (max) {
            red -> ((green - blue) / delta).mod(6.0)
            green -> ((blue - red) / delta) + 2.0
            else -> ((red - green) / delta) + 4.0
        }
        return (sector * 60.0).mod(360.0)
    }

    /** HSV hue. Red is 345°–15°, green is 90°–150°, matching DESIGN §1.1. */
    fun hueLooksRedOrGreen(hue: Double): Boolean {
        val wrapped = hue.mod(360.0)
        return wrapped >= 345.0 || wrapped <= 15.0 || wrapped in 90.0..150.0
    }

    fun wallpaperAccentLooksRedOrGreen(argb: Long): Boolean = hueLooksRedOrGreen(hsvHueDegrees(argb))

    fun alphaFraction(argb: Long): Double = ((argb ushr 24) and 0xFFL) / 255.0

    private fun relativeLuminance(argb: Long): Double {
        fun channel(component: Long): Double {
            val srgb = component / 255.0
            return if (srgb <= 0.04045) srgb / 12.92 else ((srgb + 0.055) / 1.055).pow(2.4)
        }
        val rgb = argb and 0xFFFFFFL
        return 0.2126 * channel((rgb shr 16) and 0xFFL) +
            0.7152 * channel((rgb shr 8) and 0xFFL) +
            0.0722 * channel(rgb and 0xFFL)
    }
}

internal fun ArgbScheme.withHighContrast(): ArgbScheme = copy(
    onSurfaceVariant = onSurface,
    outlineVariant = outline,
)
