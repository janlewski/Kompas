package app.kompas.ui.reminders

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.kompas.App
import app.kompas.R
import app.kompas.domain.model.ThemePref
import app.kompas.ui.material.KompasMaterial
import app.kompas.ui.theme.KompasTheme
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RemindersScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val container get() = (context.applicationContext as App).container

    @Test fun formsRemainUsableAtLargeFontInBothMaterials() {
        runBlocking { container.ensureOpen() }
        val material = mutableStateOf(KompasMaterial.Solid)
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, 2f)) {
                KompasTheme(theme = ThemePref.LIGHT, material = material.value) { RemindersScreen(container) }
            }
        }
        compose.waitUntil(15000) { compose.onAllNodesWithText(context.getString(R.string.add_reminder)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(context.getString(R.string.add_reminder)).performScrollTo().performClick()
        compose.onNodeWithText(context.getString(R.string.reminders_label)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.action_save)).performScrollTo().assertHeightIsAtLeast(48.dp)
        compose.runOnIdle { material.value = KompasMaterial.Glass }
        compose.onNodeWithText(context.getString(R.string.action_cancel)).performScrollTo().performClick()
        compose.onNodeWithText(context.getString(R.string.reminders_edit_quiet)).performScrollTo().performClick()
        compose.onNodeWithText(context.getString(R.string.reminders_med_unshifted)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.action_save)).performScrollTo().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText(context.getString(R.string.action_cancel)).performScrollTo().performClick()
        compose.onNodeWithText(context.getString(R.string.reminders_show_med_settings)).performScrollTo().performClick()
        compose.onNodeWithText(context.getString(R.string.snooze_minutes)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.reminders_show_tests)).performScrollTo().performClick()
        compose.onNodeWithText(context.getString(R.string.reminders_test_channel, context.getString(R.string.channel_checkin))).performScrollTo().assertIsDisplayed()
    }
    @Test fun addEditDisableAndDeleteReminder() {
        runBlocking { container.ensureOpen() }
        val label = "Reminder test ${java.util.UUID.randomUUID()}"
        try {
            compose.setContent { KompasTheme(theme = ThemePref.LIGHT) { RemindersScreen(container) } }
            compose.waitUntil(15000) { compose.onAllNodesWithText(context.getString(R.string.add_reminder)).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText(context.getString(R.string.add_reminder)).performScrollTo().performClick()
            compose.onNodeWithText(context.getString(R.string.reminders_label)).performTextInput(label)
            compose.onNodeWithText(context.getString(R.string.action_save)).performScrollTo().performClick()
            compose.waitUntil(15000) { runBlocking { container.reminders.all().any { it.label == label } } }
            compose.waitUntil(15000) { compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
            val id = runBlocking { container.reminders.all().single { it.label == label }.id }
            val card = hasAnyAncestor(hasTestTag("reminder-$id"))
            compose.onAllNodes(card and hasText(context.getString(R.string.action_edit))).onFirst().performScrollTo().performClick()
            compose.onNodeWithText(context.getString(R.string.reminders_label)).performTextReplacement("$label edited")
            compose.onNodeWithText(context.getString(R.string.action_save)).performScrollTo().performClick()
            compose.waitUntil(15000) { runBlocking { container.reminders.all().any { it.label == "$label edited" } } }
            compose.waitUntil(15000) { compose.onAllNodesWithText("$label edited").fetchSemanticsNodes().isNotEmpty() }
            val editedCard = hasAnyAncestor(hasTestTag("reminder-$id"))
            compose.onAllNodes(editedCard and hasClickAction() and isToggleable()).onFirst().performScrollTo().performClick()
            compose.waitUntil(15000) { runBlocking { container.reminders.all().any { it.label == "$label edited" && !it.enabled } } }
            compose.waitUntil(15000) { compose.onAllNodes(editedCard and hasText(context.getString(R.string.action_delete)) and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
            compose.onAllNodes(editedCard and hasText(context.getString(R.string.action_delete))).onFirst().performScrollTo().performClick()
            compose.onNodeWithText(context.getString(R.string.reminders_delete_title)).assertIsDisplayed()
            compose.onNode(hasAnyAncestor(isDialog()) and hasText(context.getString(R.string.action_delete))).performClick()
            compose.waitUntil(15000) { runBlocking { container.reminders.all().none { it.label?.startsWith(label) == true } } }
        } finally {
            runBlocking { container.reminders.all().filter { it.label?.startsWith(label) == true }.forEach { container.reminders.delete(it.id) }; container.scheduler.reconcile("test-cleanup") }
        }
    }

}
