package app.kompas.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KompasPaletteTest {
    @Test
    fun lightRolesMatchTheDesignTable() {
        val light = KompasPalette.light
        assertEquals(0xFF4C56C3L, light.primary)
        assertEquals(0xFFFFFFFFL, light.onPrimary)
        assertEquals(0xFFE0E0FFL, light.primaryContainer)
        assertEquals(0xFF0A0F6BL, light.onPrimaryContainer)
        assertEquals(0xFFBCC2FFL, light.inversePrimary)
        assertEquals(0xFFFBF8FFL, light.surface)
        assertEquals(0xFFF4F2FCL, light.surfaceContainerLow)
        assertEquals(0xFFEEECF7L, light.surfaceContainer)
        assertEquals(0xFFE4E2EEL, light.surfaceContainerHighest)
        assertEquals(0xFF1B1B21L, light.onSurface)
        assertEquals(0xFF46464FL, light.onSurfaceVariant)
        assertEquals(0xFF777680L, light.outline)
        assertEquals(0xFFC7C5D0L, light.outlineVariant)
        assertEquals(0xFF303036L, light.inverseSurface)
        assertEquals(0xFFF2EFF7L, light.inverseOnSurface)
        assertEquals(0xFFBA1A1AL, light.error)
        assertEquals(0xA30C0C18L, light.scrim)
        assertEquals(light.primary, light.surfaceTint)
    }

    @Test
    fun darkRolesMatchTheDesignTable() {
        val dark = KompasPalette.dark
        assertEquals(0xFFBCC2FFL, dark.primary)
        assertEquals(0xFF1B2394L, dark.onPrimary)
        assertEquals(0xFF343DABL, dark.primaryContainer)
        assertEquals(0xFFE0E0FFL, dark.onPrimaryContainer)
        assertEquals(0xFF4C56C3L, dark.inversePrimary)
        assertEquals(0xFF131318L, dark.surface)
        assertEquals(0xFF1B1B21L, dark.surfaceContainerLow)
        assertEquals(0xFF1F1F25L, dark.surfaceContainer)
        assertEquals(0xFF2E2D34L, dark.surfaceContainerHighest)
        assertEquals(0xFFE4E1E9L, dark.onSurface)
        assertEquals(0xFFC7C5D0L, dark.onSurfaceVariant)
        assertEquals(0xFF918F9AL, dark.outline)
        assertEquals(0xFF46464FL, dark.outlineVariant)
        assertEquals(0xFFE4E1E9L, dark.inverseSurface)
        assertEquals(0xFF303036L, dark.inverseOnSurface)
        assertEquals(0xFFFFB4ABL, dark.error)
        assertEquals(0xB8000000L, dark.scrim)
        assertEquals(dark.primary, dark.surfaceTint)
    }

    @Test
    fun generatedRolesStayOnTheTonalSpotScheme() {
        assertEquals(0xFF5C5D72L, KompasPalette.light.secondary)
        assertEquals(0xFF78536BL, KompasPalette.light.tertiary)
        assertEquals(0xFFFFFFFFL, KompasPalette.light.onError)
        assertEquals(0xFFEAE7EFL, KompasPalette.light.surfaceContainerHigh)
        assertEquals(0xFFC5C4DDL, KompasPalette.dark.secondary)
        assertEquals(0xFFE7B9D5L, KompasPalette.dark.tertiary)
        assertEquals(0xFF690005L, KompasPalette.dark.onError)
        assertEquals(0xFF0E0E13L, KompasPalette.dark.surfaceContainerLowest)
    }

    @Test
    fun whiteOnIndigoIsAboutSixToOne() {
        val ratio = KompasPalette.contrastRatio(0xFFFFFFFFL, KompasPalette.light.primary)
        assertEquals(6.13, ratio, 0.02)
        assertTrue(ratio >= KompasPalette.BODY_TEXT_CONTRAST)
    }

    @Test
    fun textPairsClearBodyContrastInBothThemes() {
        listOf(KompasPalette.light, KompasPalette.dark).forEach { scheme ->
            textPairs(scheme).forEach { (name, foreground, background) ->
                val ratio = KompasPalette.contrastRatio(foreground, background)
                assertTrue("$name was $ratio", ratio >= KompasPalette.BODY_TEXT_CONTRAST)
            }
        }
    }

    @Test
    fun highContrastKeepsBodyTextAndRemapsTheTwoRoles() {
        listOf(KompasPalette.light, KompasPalette.dark).forEach { scheme ->
            val contrasted = scheme.withHighContrast()
            assertEquals(contrasted.onSurface, contrasted.onSurfaceVariant)
            assertEquals(contrasted.outline, contrasted.outlineVariant)
            assertEquals(scheme.primary, contrasted.primary)
            textPairs(contrasted).forEach { (name, foreground, background) ->
                val ratio = KompasPalette.contrastRatio(foreground, background)
                assertTrue("$name was $ratio", ratio >= KompasPalette.BODY_TEXT_CONTRAST)
            }
        }
    }

    @Test
    fun choiceFillsAndBordersClearTheUiContrastFloor() {
        listOf(KompasPalette.light, KompasPalette.dark).forEach { scheme ->
            assertTrue(
                KompasPalette.fillsAreDistinct(scheme.primary, scheme.surfaceContainerHighest),
            )
            val border = KompasPalette.contrastRatio(scheme.outline, scheme.surface)
            assertTrue("outline on surface was $border", border >= KompasPalette.UI_COMPONENT_CONTRAST)
        }
        assertFalse(KompasPalette.fillsAreDistinct(0xFFFFFFFFL, 0xFFFFFFFFL))
    }

    @Test
    fun glassFillStaysAboveTheOpacityFloor() {
        listOf(KompasPalette.lightGlass, KompasPalette.darkGlass).forEach { glass ->
            assertTrue(KompasPalette.alphaFraction(glass.glassFill) >= KompasPalette.GLASS_FILL_OPACITY_FLOOR)
        }
        assertEquals(0x9EFAF7FFL, KompasPalette.lightGlass.glassFill)
        assertEquals(0x9E1E1E26L, KompasPalette.darkGlass.glassFill)
        assertEquals(0xD9FFFFFFL, KompasPalette.lightGlass.glassRim)
        assertEquals(0x29FFFFFFL, KompasPalette.darkGlass.glassRim)
        assertEquals(0x4D4C56C3L, KompasPalette.lightGlass.ambientA)
        assertEquals(0x4D828CFFL, KompasPalette.darkGlass.ambientA)
        assertEquals(0x426096E6L, KompasPalette.lightGlass.ambientB)
        assertEquals(0x3D5082DCL, KompasPalette.darkGlass.ambientB)
    }

    @Test
    fun wallpaperHueFlagsRedAndGreenOnly() {
        assertEquals(0.0, KompasPalette.hsvHueDegrees(0xFFFF0000L), 0.001)
        assertEquals(120.0, KompasPalette.hsvHueDegrees(0xFF00FF00L), 0.001)
        assertEquals(240.0, KompasPalette.hsvHueDegrees(0xFF0000FFL), 0.001)
        assertEquals(60.0, KompasPalette.hsvHueDegrees(0xFFFFFF00L), 0.001)
        assertTrue(KompasPalette.wallpaperAccentLooksRedOrGreen(0xFFFF0000L))
        assertTrue(KompasPalette.wallpaperAccentLooksRedOrGreen(0xFF00FF00L))
        assertFalse(KompasPalette.wallpaperAccentLooksRedOrGreen(0xFF0000FFL))
        assertFalse(KompasPalette.wallpaperAccentLooksRedOrGreen(0xFFFFFF00L))
        assertFalse(KompasPalette.wallpaperAccentLooksRedOrGreen(KompasPalette.light.primary))
        assertTrue(KompasPalette.hueLooksRedOrGreen(0.0))
        assertTrue(KompasPalette.hueLooksRedOrGreen(15.0))
        assertFalse(KompasPalette.hueLooksRedOrGreen(15.01))
        assertTrue(KompasPalette.hueLooksRedOrGreen(345.0))
        assertFalse(KompasPalette.hueLooksRedOrGreen(344.99))
        assertTrue(KompasPalette.hueLooksRedOrGreen(90.0))
        assertTrue(KompasPalette.hueLooksRedOrGreen(150.0))
        assertFalse(KompasPalette.hueLooksRedOrGreen(150.01))
        assertTrue(KompasPalette.hueLooksRedOrGreen(360.0))
    }

    private fun textPairs(scheme: ArgbScheme): List<Triple<String, Long, Long>> = listOf(
        Triple("onPrimary on primary", scheme.onPrimary, scheme.primary),
        Triple("onPrimaryContainer on primaryContainer", scheme.onPrimaryContainer, scheme.primaryContainer),
        Triple("onSurface on surface", scheme.onSurface, scheme.surface),
        Triple("onSurface on surfaceContainerLow", scheme.onSurface, scheme.surfaceContainerLow),
        Triple("onSurface on surfaceContainer", scheme.onSurface, scheme.surfaceContainer),
        Triple("onSurface on surfaceContainerHighest", scheme.onSurface, scheme.surfaceContainerHighest),
        Triple("onSurfaceVariant on surface", scheme.onSurfaceVariant, scheme.surface),
        Triple("onSurfaceVariant on surfaceContainerLow", scheme.onSurfaceVariant, scheme.surfaceContainerLow),
        Triple("onSurfaceVariant on surfaceContainer", scheme.onSurfaceVariant, scheme.surfaceContainer),
        Triple(
            "onSurfaceVariant on surfaceContainerHighest",
            scheme.onSurfaceVariant,
            scheme.surfaceContainerHighest,
        ),
        Triple("inverseOnSurface on inverseSurface", scheme.inverseOnSurface, scheme.inverseSurface),
        Triple("inversePrimary on inverseSurface", scheme.inversePrimary, scheme.inverseSurface),
        Triple("primary on surface", scheme.primary, scheme.surface),
        Triple("primary on surfaceContainer", scheme.primary, scheme.surfaceContainer),
        Triple("primary on surfaceContainerLow", scheme.primary, scheme.surfaceContainerLow),
        Triple("error on surface", scheme.error, scheme.surface),
        Triple("onError on error", scheme.onError, scheme.error),
    )
}
