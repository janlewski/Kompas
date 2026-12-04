package app.kompas.ui.trends

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.kompas.R
import app.kompas.domain.analytics.DayPoint
import app.kompas.domain.analytics.TileKind
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class TrendCardTest {
    @get:Rule val compose = createComposeRule()

    @Test fun tableExpandsAndShowsMissingAndObservedDays() {
        val today = LocalDate.of(2026, 12, 4)
        val points = (0L..27L).reversed().map { DayPoint(today.minusDays(it), if (it == 0L) 4.0 else null) }
        var show = ""
        var hide = ""
        var missing = ""
        var number = ""
        compose.setContent {
            show = stringResource(R.string.show_table)
            hide = stringResource(R.string.trends_hide_table)
            missing = stringResource(R.string.trends_missing)
            number = String.format(LocalConfiguration.current.locales[0], "%.1f", 4.0)
            MaterialTheme { TrendCard(TileKind.PHYSICAL, points, today, 14) }
        }
        compose.waitForIdle()
        compose.onNodeWithText(show).performClick()
        compose.onNodeWithText(hide).assertExists()
        compose.onAllNodesWithText(missing, substring = true).assertCountEquals(13)
        compose.onNodeWithText(number, substring = true).assertExists()
    }
}
