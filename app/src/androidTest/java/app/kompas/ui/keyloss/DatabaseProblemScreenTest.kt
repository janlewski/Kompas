package app.kompas.ui.keyloss

import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.kompas.R
import app.kompas.StatusRow
import app.kompas.core.result.AppError
import app.kompas.core.result.DbOpenCause
import app.kompas.domain.model.ThemePref
import app.kompas.ui.theme.KompasTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseProblemScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun keyLossDeletesOnlyAfterTheWordAndTheSheet() {
        var started = 0
        val word = text(R.string.delete_word)
        compose.setContent {
            KompasTheme(theme = ThemePref.LIGHT) {
                DatabaseProblemScreen(
                    error = AppError.KeyLost,
                    statusRows = emptyList(),
                    onRetry = {},
                    onStartOver = { started += 1 },
                    onOpenFix = {},
                )
            }
        }
        compose.onNodeWithText(text(R.string.key_loss_start_over)).performClick()
        assertEquals(0, started)
        compose.onNodeWithText(text(R.string.action_retry)).assertDoesNotExist()
        compose.onNode(hasSetTextAction()).performTextInput("nope")
        compose.onNodeWithText(text(R.string.action_continue)).assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performTextReplacement(word)
        compose.onNodeWithText(text(R.string.action_continue)).performClick()
        assertEquals(0, started)
        compose.onNodeWithText(text(R.string.delete_all)).performClick()
        assertEquals(1, started)
    }

    @Test
    fun openFailureOffersRetryAndStatusWithoutDeleting() {
        var retried = 0
        compose.setContent {
            KompasTheme(theme = ThemePref.LIGHT) {
                DatabaseProblemScreen(
                    error = AppError.DbOpenFailed(DbOpenCause.IO),
                    statusRows = listOf(StatusRow(R.string.status_notifications, enabled = false, fix = null)),
                    onRetry = { retried += 1 },
                    onStartOver = { error("start over") },
                    onOpenFix = {},
                )
            }
        }
        compose.onNodeWithText(text(R.string.key_loss_start_over)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.action_retry)).performClick()
        assertEquals(1, retried)
        compose.onNodeWithText(text(R.string.menu_status)).performClick()
        compose.onNodeWithText(text(R.string.db_open_cause_io)).assertIsDisplayed()
        compose
            .onNodeWithText(
                text(
                    R.string.status_value,
                    text(R.string.status_notifications),
                    text(R.string.status_off),
                ),
            ).assertIsDisplayed()
    }

    private fun text(
        @StringRes id: Int,
        vararg args: Any,
    ): String = context.getString(id, *args)
}
