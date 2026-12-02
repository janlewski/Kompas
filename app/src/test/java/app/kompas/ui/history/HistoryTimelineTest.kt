package app.kompas.ui.history

import app.kompas.core.time.DstResolution
import app.kompas.domain.model.DoseEvent
import app.kompas.domain.model.DoseOccurrence
import app.kompas.domain.model.DoseOccurrenceState
import app.kompas.domain.model.DoseOutcomeKind
import app.kompas.domain.model.DoseSource
import app.kompas.domain.model.DoseStatus
import app.kompas.domain.model.SleepRecord
import app.kompas.domain.model.SleepSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class HistoryTimelineTest {
    private val zone = ZoneId.of("Europe/Warsaw")
    private val now = Instant.parse("2026-03-29T12:00:00Z")
    private val date = LocalDate.of(2026, 3, 29)

    private fun occurrence(
        id: String,
        at: Instant,
        state: DoseOccurrenceState = DoseOccurrenceState.PLANNED,
    ) = DoseOccurrence(
        id,
        "med",
        "version",
        date,
        LocalTime.of(3, 30),
        zone,
        at,
        DstResolution.GAP_SHIFTED_FORWARD,
        null,
        null,
        state,
    )

    private fun event(
        id: String,
        occurrence: String?,
        status: DoseStatus,
        supersedes: String? = null,
    ) = DoseEvent(
        id,
        "action-$id",
        occurrence,
        "med",
        status,
        now,
        now.plusSeconds(if (supersedes == null) 0 else 1),
        zone,
        null,
        null,
        null,
        DoseSource.APP,
        supersedes,
    )

    @Test
    fun correctionsAreResolvedAndUnrecordedFutureAndCancelledOccurrencesAreExcluded() {
        val past = occurrence("past", now.minusSeconds(3600))
        val noRecord = occurrence("empty", now.minusSeconds(1800))
        val future = occurrence("future", now.plusSeconds(1800))
        val cancelled = occurrence("cancelled", now.minusSeconds(7200), DoseOccurrenceState.CANCELLED_BY_NEW_VERSION)
        val days =
            historyDays(
                emptyList(),
                emptyList(),
                listOf(past, noRecord, future, cancelled),
                listOf(event("first", "past", DoseStatus.TAKEN), event("second", "past", DoseStatus.SKIPPED, "first")),
                now,
            )
        assertEquals(1, days.size)
        assertEquals(date, days.single().date)
        val rows = days.single().entries.filterIsInstance<HistoryEntry.Dose>()
        assertEquals(2, rows.size)
        assertEquals(DoseOutcomeKind.SKIPPED, rows.single { it.occurrence?.id == "past" }.outcome.kind)
        assertEquals(DoseOutcomeKind.NO_RECORD, rows.single { it.occurrence?.id == "empty" }.outcome.kind)
    }

    @Test
    fun standaloneCorrectionIsOneEntryAndDaysAreNewestFirst() {
        val sleep =
            SleepRecord(
                "s",
                date.minusDays(1),
                420,
                source = SleepSource.MANUAL,
                zoneId = zone,
                recordedAtUtc = now.minusSeconds(86400),
                updatedAtUtc = null,
            )
        val days =
            historyDays(
                emptyList(),
                listOf(sleep),
                emptyList(),
                listOf(event("one", null, DoseStatus.TAKEN), event("two", null, DoseStatus.UNKNOWN, "one")),
                now,
            )
        assertEquals(listOf(date, date.minusDays(1)), days.map { it.date })
        assertEquals(DoseOutcomeKind.UNKNOWN, (days[0].entries.single() as HistoryEntry.Dose).outcome.kind)
        assertTrue(days[1].entries.single() is HistoryEntry.Sleep)
    }

    @Test
    fun correctingAnOlderStandaloneDoseKeepsItsOriginalDay() {
        val first =
            event("one", null, DoseStatus.TAKEN).copy(
                actualAtUtc = now.minusSeconds(86400),
                recordedAtUtc = now.minusSeconds(86400),
            )
        val corrected = event("two", null, DoseStatus.SKIPPED, "one").copy(actualAtUtc = null)
        val day = historyDays(emptyList(), emptyList(), emptyList(), listOf(first, corrected), now).single()
        assertEquals(first.actualAtUtc!!.atZone(zone).toLocalDate(), day.date)
        assertEquals(DoseOutcomeKind.SKIPPED, (day.entries.single() as HistoryEntry.Dose).outcome.kind)
    }
}
