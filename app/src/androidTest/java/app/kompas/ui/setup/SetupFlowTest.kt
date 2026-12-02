package app.kompas.ui.setup

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.kompas.App
import app.kompas.R
import app.kompas.domain.model.ALL_TILES
import app.kompas.domain.model.AgeBand
import app.kompas.domain.model.ThemePref
import app.kompas.ui.KompasApp
import app.kompas.ui.material.KompasMaterial
import app.kompas.ui.theme.KompasTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SetupFlowTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val container get() = (context.applicationContext as App).container
    private fun text(id: Int) = context.getString(id)

    @Before fun reset() = runBlocking {
        container.ensureOpen()
        container.prefs.clear()
        val settings = container.settings.get()
        container.settings.save(settings.copy(enabledTilesMask = ALL_TILES, ageBand = AgeBand.UNSPECIFIED))
        container.reminders.delete(java.util.UUID.nameUUIDFromBytes("kompas-setup-reminder".toByteArray()).toString())
    }

    private fun show(material: KompasMaterial = KompasMaterial.Solid, fontScale: Float = 1f, denyPermission: Boolean = false) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                KompasTheme(theme = ThemePref.LIGHT, material = material) { KompasApp(container, if (denyPermission) ({ result -> result(false) }) else null) }
            }
        }
        compose.waitUntil(10000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag("setup_forward")).fetchSemanticsNodes().isNotEmpty() }
        compose.mainClock.advanceTimeBy(800)
    }

    @Test fun doubleTapCannotSkipTiles() {
        show()
        compose.onNodeWithTag("setup_forward").performTouchInput { doubleClick() }
        compose.mainClock.advanceTimeBy(400)
        compose.onNodeWithText(text(R.string.setup_tiles_title)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.setup_reminder_title)).assertDoesNotExist()
    }


    @Test fun largeTextAndHelpWorkInSolid() = largeTextAndHelp(KompasMaterial.Solid)
    @Test fun largeTextAndHelpWorkInGlass() = largeTextAndHelp(KompasMaterial.Glass)

    private fun largeTextAndHelp(material: KompasMaterial) {
        show(material, fontScale = 2f)
        assertProgressAligned()
        val firstButtonY = compose.onNodeWithTag("setup_forward").fetchSemanticsNode().boundsInRoot.center.y
        compose.onNodeWithText(text(R.string.welcome_help_numbers)).performScrollTo().performClick()
        compose.onNodeWithText(text(R.string.help_112)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.action_back)).performClick()
        compose.mainClock.advanceTimeBy(800)
        compose.onNodeWithTag("setup_forward").performClick()
        compose.mainClock.advanceTimeBy(800)
        assertProgressAligned()
        assertEquals(firstButtonY, compose.onNodeWithTag("setup_forward").fetchSemanticsNode().boundsInRoot.center.y, 1f)
        compose.onNodeWithText(text(R.string.tile_notes)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("setup_forward").performClick()
        compose.mainClock.advanceTimeBy(800)
        assertProgressAligned()
        assertEquals(firstButtonY, compose.onNodeWithTag("setup_forward").fetchSemanticsNode().boundsInRoot.center.y, 1f)
        compose.onNodeWithText(text(R.string.setup_reminder_question)).assertIsDisplayed()
    }

    private fun assertProgressAligned() {
        val progress = compose.onNodeWithTag("setup_progress_area").fetchSemanticsNode().boundsInRoot
        val button = compose.onNodeWithTag("setup_forward").fetchSemanticsNode().boundsInRoot
        assertEquals(button.center.y, progress.center.y, 1f)
    }

    @Test fun denialShowsTodaySnackbar() {
        show(denyPermission = true)
        compose.onNodeWithTag("setup_forward").performClick()
        compose.mainClock.advanceTimeBy(800)
        compose.onNodeWithTag("setup_forward").performClick()
        compose.mainClock.advanceTimeBy(800)
        compose.onNodeWithText(text(R.string.action_yes)).performClick()
        compose.onNodeWithText("09:00").performClick()
        compose.onNodeWithText(text(R.string.setup_notif_rationale)).assertIsDisplayed()
        compose.onNodeWithTag("setup_forward").performClick()
        compose.waitUntil(10000) { compose.onAllNodes(androidx.compose.ui.test.hasText(text(R.string.notif_denied_snackbar))).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(text(R.string.notif_denied_snackbar)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.menu_status)).assertIsDisplayed()
    }
}
