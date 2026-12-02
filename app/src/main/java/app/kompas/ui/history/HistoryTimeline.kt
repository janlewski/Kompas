package app.kompas.ui.history

import app.kompas.domain.medication.DoseOutcomeResolver
import app.kompas.domain.model.CheckIn
import app.kompas.domain.model.DoseEvent
import app.kompas.domain.model.DoseOccurrence
import app.kompas.domain.model.DoseOccurrenceState
import app.kompas.domain.model.DoseOutcome
import app.kompas.domain.model.DoseOutcomeKind
import app.kompas.domain.model.SleepRecord
import java.time.Instant
import java.time.LocalDate

/** Values are grouped by their capture/schedule date, not the current device time zone. */
sealed class HistoryEntry {
    abstract val date: LocalDate
    abstract val sortAt: Instant
    abstract val key: String

    data class Check(
        val value: CheckIn,
    ) : HistoryEntry() {
        override val date = value.localDate
        override val sortAt = value.experiencedAtUtc
        override val key = "check:${value.id}"
    }

    data class Sleep(
        val value: SleepRecord,
    ) : HistoryEntry() {
        override val date = value.wakeDate
        override val sortAt = value.recordedAtUtc
        override val key = "sleep:${value.id}"
    }

    data class Dose(
        val occurrence: DoseOccurrence?,
        val outcome: DoseOutcome,
        val medicationId: String,
        override val date: LocalDate,
        override val sortAt: Instant,
        override val key: String,
    ) : HistoryEntry()
}

data class HistoryDay(
    val date: LocalDate,
    val entries: List<HistoryEntry>,
)

/** Resolves corrections before grouping, and never labels an unrecorded dose as missed. */
fun historyDays(
    checkIns: List<CheckIn>,
    sleep: List<SleepRecord>,
    occurrences: List<DoseOccurrence>,
    events: List<DoseEvent>,
    now: Instant,
): List<HistoryDay> {
    val byOccurrence = events.filter { it.occurrenceId != null }.groupBy { it.occurrenceId }
    val scheduled =
        occurrences.mapNotNull { occurrence ->
            val outcome = DoseOutcomeResolver.resolve(byOccurrence[occurrence.id].orEmpty())
            if (occurrence.scheduledAtUtc > now && outcome.kind == DoseOutcomeKind.NO_RECORD) return@mapNotNull null
            if (occurrence.state != DoseOccurrenceState.PLANNED &&
                outcome.kind == DoseOutcomeKind.NO_RECORD
            ) {
                return@mapNotNull null
            }
            HistoryEntry.Dose(
                occurrence = occurrence,
                outcome = outcome,
                medicationId = occurrence.medicationId,
                date = occurrence.localDate,
                sortAt = occurrence.scheduledAtUtc,
                key = "occurrence:${occurrence.id}",
            )
        }
    val standalone = events.filter { it.occurrenceId == null }
    val byId = standalone.associateBy { it.id }

    fun root(event: DoseEvent): String {
        var current = event
        val seen = mutableSetOf<String>()
        while (seen.add(current.id)) {
            current = byId[current.supersedesEventId] ?: return current.id
        }
        return seen.minOrNull() ?: event.id
    }
    val independent =
        standalone.groupBy(::root).mapNotNull { (id, chain) ->
            val outcome = DoseOutcomeResolver.resolve(chain)
            val event = outcome.event ?: return@mapNotNull null
            val anchor = byId[id] ?: event
            val at = anchor.actualAtUtc ?: anchor.recordedAtUtc
            HistoryEntry.Dose(
                occurrence = null,
                outcome = outcome,
                medicationId = event.medicationId,
                date = at.atZone(anchor.zoneId).toLocalDate(),
                sortAt = at,
                key = "event:$id",
            )
        }
    return (checkIns.map(HistoryEntry::Check) + sleep.map(HistoryEntry::Sleep) + scheduled + independent)
        .groupBy { it.date }
        .toSortedMap(reverseOrder())
        .map { (date, entries) ->
            HistoryDay(date, entries.sortedWith(compareByDescending<HistoryEntry> { it.sortAt }.thenBy { it.key }))
        }
}
