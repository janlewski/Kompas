package app.kompas.ui.trends

import app.kompas.domain.analytics.DayPoint
import app.kompas.domain.analytics.TileKind
import app.kompas.domain.analytics.WeekRelation
import app.kompas.domain.analytics.WeeklySummary
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class TrendsWeekTest {
    @Test fun comparesWeeksAcrossYearBoundaryWithoutMixingYears() {
        val today = LocalDate.of(2025, 1, 5)
        val points =
            (0L..13L).map { DayPoint(today.minusDays(it), if (it < 7) 4.0 else 2.0) } +
                DayPoint(LocalDate.of(2024, 1, 5), 1.0)
        val (current, previous) = weekValues(points, today)
        assertEquals(7, current.size)
        assertEquals(7, previous.size)
        assertEquals(WeekRelation.BETTER, WeeklySummary.summarize(TileKind.PHYSICAL, current, previous).relation)
    }
}
