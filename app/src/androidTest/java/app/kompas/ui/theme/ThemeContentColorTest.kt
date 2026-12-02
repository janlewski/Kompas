package app.kompas.ui.theme

import androidx.activity.ComponentActivity
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kompas.domain.model.ThemePref
import app.kompas.ui.material.KompasMaterial
import app.kompas.ui.material.KompasSurface
import app.kompas.ui.material.KompasSurfaceKind
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ThemeContentColorTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun textColorTracksThemeAndMaterialsWithoutOverridingNestedSurfaces() {
        var theme by mutableStateOf(ThemePref.DARK)
        var material by mutableStateOf(KompasMaterial.Glass)
        var pageColor = Color.Unspecified
        var barColor = Color.Unspecified
        var primaryColor = Color.Unspecified
        var expectedPage = Color.Unspecified
        var expectedPrimary = Color.Unspecified
        compose.setContent {
            KompasTheme(theme = theme, material = material) {
                pageColor = LocalContentColor.current
                expectedPage = MaterialTheme.colorScheme.onSurface
                expectedPrimary = MaterialTheme.colorScheme.onPrimaryContainer
                KompasSurface(kind = KompasSurfaceKind.Bar) { barColor = LocalContentColor.current }
                Surface(color = MaterialTheme.colorScheme.primaryContainer) {
                    primaryColor = LocalContentColor.current
                }
            }
        }
        fun assertColors() {
            compose.runOnIdle {
                assertEquals(expectedPage, pageColor)
                assertEquals(expectedPage, barColor)
                assertEquals(expectedPrimary, primaryColor)
            }
        }
        assertColors()
        compose.runOnIdle { material = KompasMaterial.Solid }
        assertColors()
        compose.runOnIdle { theme = ThemePref.LIGHT }
        assertColors()
        compose.runOnIdle { material = KompasMaterial.Glass }
        assertColors()
        compose.runOnIdle { theme = ThemePref.DARK }
        assertColors()
    }
}
