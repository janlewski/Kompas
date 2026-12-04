package app.kompas.ui.nav

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.kompas.R
import app.kompas.domain.model.ThemePref
import app.kompas.ui.components.KompasSheet
import app.kompas.ui.material.KompasMaterial
import app.kompas.ui.theme.KompasTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppShellTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun navLabelsStayVisibleAtTwiceTheFontSize() {
        setShell(fontScale = 2f)
        AppDestination.tabs.forEach { destination ->
            val copies = if (destination == AppDestination.Today) 2 else 1
            compose.onAllNodesWithText(text(destination.label)).assertCountEquals(copies)
            compose.onNodeWithTag(ShellTags.tab(destination))
                .assertHeightIsAtLeast(48.dp)
                .assertWidthIsAtLeast(48.dp)
        }
        compose.onNodeWithText(text(R.string.today_last_checkin_none)).assertIsDisplayed()
        compose.onNodeWithTag(ShellTags.MENU)
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
    }

    @Test
    fun menuTargetsAreAtLeast48DpAndBackLeavesASubScreen() {
        setShell(fontScale = 2f)
        compose.onNodeWithTag(ShellTags.MENU).performClick()
        listOf(
            AppDestination.Reminders,
            AppDestination.Status,
            AppDestination.Backup,
            AppDestination.Settings,
            AppDestination.Help,
        ).forEach { destination ->
            compose.onNodeWithText(text(destination.label)).assertIsDisplayed()
            compose.onNodeWithTag(ShellTags.menu(destination))
                .assertHeightIsAtLeast(48.dp)
                .assertWidthIsAtLeast(48.dp)
        }
        compose.onNodeWithTag(ShellTags.menu(AppDestination.Settings)).performClick()
        compose.onNodeWithTag("settings-screen").assertIsDisplayed()
        compose.onNodeWithTag(ShellTags.tab(AppDestination.Today)).assertDoesNotExist()
        compose.onNodeWithTag(ShellTags.BACK)
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
        compose.runOnUiThread {
            compose.activity.onBackPressedDispatcher.onBackPressed()
        }
        compose.onNodeWithTag("today-screen").assertIsDisplayed()
        compose.onNodeWithTag(ShellTags.tab(AppDestination.Today)).assertIsDisplayed()
    }

    @Test
    fun glassAndSolidKeepTheSameChromePositions() {
        val material = mutableStateOf(KompasMaterial.Glass)
        compose.setContent {
            val current = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(current.density, fontScale = 1f)) {
                KompasTheme(theme = ThemePref.LIGHT, material = material.value) {
                    shellContent()
                }
            }
        }
        compose.waitForIdle()
        val glass = chromeBounds()
        material.value = KompasMaterial.Solid
        compose.waitForIdle()
        val solid = chromeBounds()
        glass.keys.forEach { tag ->
            assertEquals(tag, glass.getValue(tag), solid.getValue(tag))
        }
    }

    @Test
    fun sheetActionsAreAtLeast48Dp() {
        compose.setContent {
            KompasTheme(theme = ThemePref.LIGHT) {
                KompasSheet(
                    visible = true,
                    title = text(R.string.menu_settings),
                    body = text(R.string.about_statement),
                    primaryLabel = text(R.string.action_save),
                    secondaryLabel = text(R.string.action_cancel),
                    onPrimary = {},
                    onSecondary = {},
                    onDismiss = {},
                )
            }
        }
        compose.onNodeWithTag(ShellTags.SHEET_PRIMARY)
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
        compose.onNodeWithTag(ShellTags.SHEET_SECONDARY)
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
    }

    private fun chromeBounds(): Map<String, androidx.compose.ui.geometry.Rect> {
        val tags = listOf(ShellTags.TOP_BAR, ShellTags.MENU) + AppDestination.tabs.map(ShellTags::tab)
        return tags.associateWith { tag ->
            compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
        }
    }

    private fun setShell(fontScale: Float) {
        compose.setContent {
            val current = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(current.density, fontScale = fontScale)) {
                KompasTheme(theme = ThemePref.LIGHT) {
                    shellContent()
                }
            }
        }
    }

    @Composable
    private fun shellContent() {
        AppNavHost(
            dateLine = context.getString(R.string.today_label, context.getString(R.string.app_name)),
            checkInLine = text(R.string.today_last_checkin_none),
            today = { ScreenMarker("today-screen") },
            history = { ScreenMarker("history-screen") },
            trends = { ScreenMarker("trends-screen") },
            meds = { ScreenMarker("meds-screen") },
            reminders = { ScreenMarker("reminders-screen") },
            status = { ScreenMarker("status-screen") },
            backup = { ScreenMarker("backup-screen") },
            settings = { _, _, _ -> ScreenMarker("settings-screen") },
            help = { ScreenMarker("help-screen") },
        )
    }

    private fun text(id: Int): String = context.getString(id)
}

@Composable
private fun ScreenMarker(tag: String) {
    Box(Modifier.size(48.dp).testTag(tag))
}
