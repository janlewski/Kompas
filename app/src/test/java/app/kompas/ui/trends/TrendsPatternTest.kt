package app.kompas.ui.trends

import app.kompas.domain.analytics.SleepSpearman
import app.kompas.domain.analytics.SpearmanGate
import app.kompas.domain.analytics.SpearmanResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TrendsPatternTest {
    private val start = LocalDate.of(2026, 1, 1)

    @Test fun fullWindowSupportsSparsePairsBeyond28Days() {
        val dates = (0 until 60).map { start.plusDays((it * 2).toLong()) }
        val ratings = dates.indices.map { (it % 5 + 1).toDouble() }
        val sleep = ratings.map { 300.0 + it * 60 }
        val result = SleepSpearman.evaluate(sleep, ratings, dates)
        assertTrue(result is SpearmanResult.Pattern)
        assertEquals(60, (result as SpearmanResult.Pattern).shown.pairs)
        assertEquals(118L, result.shown.spanDays)
    }

    @Test fun reportsEachInsufficientGate() {
        val dates = (0 until 40).map { start.plusDays((it * 2).toLong()) }
        val variedSleep = dates.indices.map { 300.0 + (it % 5) * 60 }
        val variedRatings = dates.indices.map { (it % 5 + 1).toDouble() }
        fun gate(sleep: List<Double>, ratings: List<Double>, days: List<LocalDate>) =
            (SleepSpearman.evaluate(sleep, ratings, days) as SpearmanResult.Insufficient).gate
        assertEquals(SpearmanGate.TOO_FEW, gate(variedSleep.take(29), variedRatings.take(29), dates.take(29)))
        assertEquals(SpearmanGate.SPAN, gate(variedSleep, variedRatings, dates.indices.map { start.plusDays(it.toLong()) }))
        assertEquals(SpearmanGate.SLEEP_IQR, gate(List(40) { 400.0 }, variedRatings, dates))
        assertEquals(SpearmanGate.FEW_LEVELS, gate(variedSleep, List(40) { if (it % 2 == 0) 1.0 else 2.0 }, dates))
        assertEquals(SpearmanGate.DOMINANT_LEVEL, gate(variedSleep, List(40) { if (it < 34) 1.0 else if (it < 37) 2.0 else 3.0 }, dates))
    }
}
