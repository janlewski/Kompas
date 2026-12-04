package app.kompas.ui.trends

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
        compose.setContent { MaterialTheme { TrendCard(TileKind.PHYSICAL, points, today, 14) } }
        compose.onNodeWithText("Show as a table").performClick()
        compose.onNodeWithText("Hide table").assertExists()
        compose.onAllNodesWithText("No entry", substring = true).assertCountEquals(13)
        compose.onNodeWithText("4.0", substring = true).assertExists()
    }
}
