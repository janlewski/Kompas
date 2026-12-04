package app.kompas.ui.tour

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.kompas.R
import app.kompas.domain.model.ThemePref
import app.kompas.ui.material.KompasMaterial
import app.kompas.ui.nav.AppNavHost
import app.kompas.ui.nav.AppDestination
import app.kompas.ui.nav.ShellTags
import app.kompas.ui.theme.KompasTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TourTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(id: Int) = context.getString(id)

    @Test fun offerAndReplayWithHiddenTargetsAtLargeText() {
        val offered = mutableStateOf<Boolean?>(false)
        val material = mutableStateOf(KompasMaterial.Glass)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                KompasTheme(theme = ThemePref.LIGHT, material = material.value) {
                    AppNavHost(
                        tourOffered = offered.value,
                        onTourOffered = { offered.value = true },
                        dateLine = "", checkInLine = "",
                        today = { FakeToday() }, history = {}, trends = {}, meds = {}, reminders = {},
                        status = {}, backup = {}, settings = { _, replay, _ -> TextButtonReplay(replay) }, help = {},
                    )
                }
            }
        }
        compose.onNodeWithText(text(R.string.tour_show_me)).performClick()
        compose.onNodeWithText(context.getString(R.string.tour_step_counter, 1, 3)).assertIsDisplayed()
        assertTrue(offered.value == true)
        compose.onNodeWithText(text(R.string.action_next)).performClick()
        compose.onNodeWithText(context.getString(R.string.tour_step_counter, 2, 3)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.action_back)).performClick()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText(text(R.string.tour_show_me)).assertDoesNotExist()
        material.value = KompasMaterial.Solid
        compose.onNodeWithTag(ShellTags.MENU).performClick()
        compose.onNodeWithTag(ShellTags.menu(AppDestination.Help)).performClick()
        compose.onNodeWithText(context.getString(R.string.tour_step_counter, 1, 3)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.tour_skip)).performClick()
        compose.onNodeWithTag(ShellTags.MENU).performClick()
        compose.onNodeWithTag(ShellTags.menu(AppDestination.Settings)).performClick()
        compose.onNodeWithText(text(R.string.tour_replay)).performClick()
        compose.onNodeWithText(context.getString(R.string.tour_step_counter, 1, 3)).assertIsDisplayed()
    }

    @Composable private fun FakeToday() {
        val tour = LocalTour.current!!
        LaunchedEffect(tour) { tour.targets = listOf(TourTarget.Notes, TourTarget.Save, TourTarget.Nav) }
        Box(Modifier.size(80.dp).tourTarget(TourTarget.Notes))
        Box(Modifier.size(80.dp).tourTarget(TourTarget.Save))
    }
    @Composable private fun TextButtonReplay(replay: () -> Unit) {
        androidx.compose.material3.TextButton(onClick = replay) { Text(text(R.string.tour_replay)) }
    }
}
