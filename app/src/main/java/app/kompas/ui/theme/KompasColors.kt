package app.kompas.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class KompasColors(
    val glassFill: Color,
    val glassRim: Color,
    val ambientA: Color,
    val ambientB: Color,
)

val LocalKompasColors = staticCompositionLocalOf { kompasLightColors }

internal val kompasLightColors = KompasPalette.lightGlass.toColors()

internal val kompasDarkColors = KompasPalette.darkGlass.toColors()

private fun KompasGlass.toColors(): KompasColors = KompasColors(
    glassFill = Color(glassFill),
    glassRim = Color(glassRim),
    ambientA = Color(ambientA),
    ambientB = Color(ambientB),
)
