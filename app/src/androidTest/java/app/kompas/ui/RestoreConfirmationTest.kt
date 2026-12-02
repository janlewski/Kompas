package app.kompas.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import app.kompas.R
import androidx.test.platform.app.InstrumentationRegistry

@RunWith(AndroidJUnit4::class)
class RestoreConfirmationTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun replacementRequiresTheExactLocalizedWord() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val label = context.getString(R.string.import_confirmation)
        val action = context.getString(R.string.import_replace)
        val word = context.getString(R.string.import_word)
        var value by mutableStateOf("")
        var confirmed = 0
        compose.setContent { Column { RestoreConfirmation(value, { value = it }, false) { confirmed++ } } }
        compose.onNodeWithText(action).assertIsNotEnabled()
        compose.onNodeWithText(label).performTextInput(word)
        compose.onNodeWithText(action).assertIsEnabled().performClick()
        assertEquals(1, confirmed)
    }
}
